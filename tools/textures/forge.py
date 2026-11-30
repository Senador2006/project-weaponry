"""Shared toolkit for the special weapons' 3D item models (v0.4.0+).

A weapon script lists its geometry as `El`ements (boxes, optionally rotated about one axis) and a
`shader(ctx) -> RGBA` that paints every texel from where it sits on the model: `ctx.p` is the texel
centre in model units (element rotation applied), so patterns (runes, cracks, gradients) run across
neighbouring elements without seams, and coplanar overlaps of rotated segments get the same colour
(no visible z-fighting). `build()` packs the faces into one atlas and `write()` saves the
Blockbench-compatible model JSON, the texture and the item definition.

Glow overlays: an `El` with `faces=("south",)` and zero thickness, painted transparent except the
glowing lines, plus `glow=N` (light_emission) makes runes/fissures shine in the dark.

    from forge import El, bar, build, write, preview
"""
import io
import json
import math
import os
import random

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "betterpvp")
FACES = ("north", "east", "south", "west", "up", "down")
NORMALS = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0),
           "up": (0, 1, 0), "down": (0, -1, 0)}
CLEAR = (0, 0, 0, 0)


# ------------------------------------------------------------------ colour helpers
def rgb(h, a=255):
    return (h >> 16 & 255, h >> 8 & 255, h & 255, a)


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3)) + (max(a[3], b[3]) if len(a) > 3 else 255,)


def mul(c, k):
    return tuple(max(0, min(255, int(round(c[i] * k)))) for i in range(3)) + (c[3] if len(c) > 3 else 255,)


def ramp(pal, t):
    """Palette lookup, t in 0..1 (dark -> light), no blending (keeps the pixel-art look)."""
    return pal[max(0, min(len(pal) - 1, int(t * len(pal))))]


def _hash(*v):
    h = 2166136261
    for x in v:
        h = ((h ^ (int(x) & 0xFFFFFFFF)) * 16777619) & 0xFFFFFFFF
    h ^= h >> 13
    h = (h * 0x5BD1E995) & 0xFFFFFFFF
    return (h ^ (h >> 15)) / 0xFFFFFFFF


def noise(p, cell=1.0, seed=0):
    """Smooth value noise 0..1 in model space."""
    x, y, z = (p[i] / cell for i in range(3))
    xi, yi, zi = math.floor(x), math.floor(y), math.floor(z)
    fx, fy, fz = x - xi, y - yi, z - zi
    sx, sy, sz = (f * f * (3 - 2 * f) for f in (fx, fy, fz))
    out = 0.0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = (sx if dx else 1 - sx) * (sy if dy else 1 - sy) * (sz if dz else 1 - sz)
                out += w * _hash(xi + dx, yi + dy, zi + dz, seed)
    return out


def grain(p, seed=0, ppu=4):
    """Per-texel white noise 0..1 that is stable for a model-space point (texel quantised)."""
    return _hash(round(p[0] * ppu), round(p[1] * ppu), round(p[2] * ppu), seed)


def seg_dist(p, a, b):
    ax, ay = b[0] - a[0], b[1] - a[1]
    L = ax * ax + ay * ay
    k = 0.0 if L == 0 else max(0.0, min(1.0, ((p[0] - a[0]) * ax + (p[1] - a[1]) * ay) / L))
    return math.hypot(p[0] - a[0] - k * ax, p[1] - a[1] - k * ay)


def path_dist(p, paths):
    return min(seg_dist(p, a, b) for path in paths for a, b in zip(path, path[1:]))


# ------------------------------------------------------------------ geometry
def rot_mat(axis, deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    return {"x": ((1, 0, 0), (0, c, -s), (0, s, c)),
            "y": ((c, 0, s), (0, 1, 0), (-s, 0, c)),
            "z": ((c, -s, 0), (s, c, 0), (0, 0, 1))}[axis]


def apply(m, v):
    return tuple(sum(m[i][j] * v[j] for j in range(3)) for i in range(3))


class El:
    """One cuboid. rot = (axis, angle, origin) or None. data: free-form dict for the shader."""

    def __init__(self, name, mat, f, t, rot=None, glow=0, faces=FACES, shade=True, **data):
        self.name, self.mat = name, mat
        self.f = tuple(round(v, 4) for v in f)
        self.t = tuple(round(v, 4) for v in t)
        self.rot = None if not rot or not rot[1] else (rot[0], round(rot[1], 3), tuple(round(v, 4) for v in rot[2]))
        self.glow, self.faces, self.shade, self.data = glow, tuple(faces), shade, data

    def world(self, p):
        if not self.rot:
            return p
        axis, ang, o = self.rot
        q = apply(rot_mat(axis, ang), tuple(p[k] - o[k] for k in range(3)))
        return tuple(q[k] + o[k] for k in range(3))

    def normal(self, face):
        n = NORMALS[face]
        return apply(rot_mat(self.rot[0], self.rot[1]), n) if self.rot else n


def bar(name, mat, p0, p1, below, above, z0, z1, **kw):
    """A box along the 2D segment p0 -> p1 (XY plane), reaching `below`/`above` to each side of it
    (sides as seen walking p0 -> p1 with +Z toward the viewer: `above` is the left side), z0..z1 deep.
    Rotated about Z around p0 (kept within +-90 degrees for Blockbench)."""
    dx, dy = p1[0] - p0[0], p1[1] - p0[1]
    ang = math.degrees(math.atan2(dy, dx))
    if ang > 90 or ang < -90:          # walk it the other way round
        p0, p1 = p1, p0
        below, above = above, below
        dx, dy = -dx, -dy
        ang = math.degrees(math.atan2(dy, dx))
    L = math.hypot(dx, dy)
    return El(name, mat, (p0[0], p0[1] - below, z0), (p0[0] + L, p0[1] + above, z1),
              ("z", ang, (p0[0], p0[1], (z0 + z1) / 2)), **kw)


def post(name, mat, p0, p1, half, z0, z1, **kw):
    """A box standing along p0 -> p1 (mostly vertical), `half` wide each side, rotated about Z at p0."""
    dx, dy = p1[0] - p0[0], p1[1] - p0[1]
    ang = -math.degrees(math.atan2(dx, dy))
    L = math.hypot(dx, dy)
    return El(name, mat, (p0[0] - half, p0[1], z0), (p0[0] + half, p0[1] + L, z1),
              ("z", ang, (p0[0], p0[1], (z0 + z1) / 2)), **kw)


def face_size(f, t, face):
    dx, dy, dz = (t[i] - f[i] for i in range(3))
    return {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy),
            "up": (dx, dz), "down": (dx, dz)}[face]


def corners(f, t, face):
    """Face corners (top-left, top-right, bottom-right, bottom-left) as seen from outside, matching
    the vanilla default UV orientation."""
    x0, y0, z0 = f
    x1, y1, z1 = t
    return {
        "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
        "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
        "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
        "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
        "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
        "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
    }[face]


class Ctx:
    """What the shader knows about a texel."""
    __slots__ = ("el", "mat", "face", "i", "j", "w", "h", "u", "v", "local", "p", "n", "rng", "side",
                 "edge", "data")


def _texel_ctx(el, face, w, h, rng):
    tl, tr, br, bl = corners(el.f, el.t, face)
    n = el.normal(face)
    for j in range(h):
        for i in range(w):
            c = Ctx()
            c.el, c.mat, c.face, c.i, c.j, c.w, c.h = el, el.mat, face, i, j, w, h
            c.u, c.v = (i + 0.5) / w, (j + 0.5) / h
            c.local = tuple(tl[k] + (tr[k] - tl[k]) * c.u + (bl[k] - tl[k]) * c.v for k in range(3))
            c.p = el.world(c.local)
            c.n = n
            c.rng = rng
            c.side = face in ("north", "south", "east", "west")
            c.edge = min(i, w - 1 - i, j, h - 1 - j)      # texels to the face border
            c.data = el.data
            yield c


# ------------------------------------------------------------------ atlas
def build(elements, shader, ppu, seed=1337, min_size=32):
    """Pack and paint every face. Returns (atlas, uv, size)."""
    rects = []
    for ei, el in enumerate(elements):
        for face in el.faces:
            fw, fh = face_size(el.f, el.t, face)
            if (fw <= 0 or fh <= 0):
                continue
            rects.append((max(1, round(fh * ppu)), max(1, round(fw * ppu)), ei, face))
    rects.sort(key=lambda r: (-r[0], -r[1], r[2], FACES.index(r[3])))
    size = min_size
    while True:
        placed = _pack(rects, size)
        if placed is not None:
            break
        size *= 2
    rng = random.Random(seed)
    atlas = Image.new("RGBA", (size, size), CLEAR)
    px = atlas.load()
    for (h, w, ei, face), (x, y) in placed.items():
        el = elements[ei]
        for c in _texel_ctx(el, face, w, h, rng):
            col = shader(c)
            if len(col) == 3:
                col = col + (255,)
            px[x + c.i, y + c.j] = col
    uv = {(ei, face): (x, y, w, h) for (h, w, ei, face), (x, y) in placed.items()}
    return atlas, uv, size


def _pack(rects, size):
    sky = [0] * size
    out = {}
    for r in rects:
        h, w = r[0], r[1]
        if w > size:
            return None
        best = None
        for x in range(size - w + 1):
            y = max(sky[x:x + w])
            if best is None or y < best[1]:
                best = (x, y)
        x, y = best
        if y + h > size:
            return None
        sky[x:x + w] = [y + h] * w
        out[r] = (x, y)
    return out


def model_json(elements, uv, size, name, display, texture=None):
    s = 16 / size
    out = []
    for ei, el in enumerate(elements):
        e = {"name": el.name, "from": list(el.f), "to": list(el.t)}
        if el.rot:
            axis, ang, o = el.rot
            e["rotation"] = {"angle": ang, "axis": axis, "origin": list(o)}
        if el.glow:
            e["light_emission"] = el.glow
        if not el.shade:
            e["shade"] = False
        e["faces"] = {}
        for face in el.faces:
            if (ei, face) not in uv:
                continue
            x, y, w, h = uv[(ei, face)]
            e["faces"][face] = {"uv": [round(x * s, 4), round(y * s, 4), round((x + w) * s, 4), round((y + h) * s, 4)],
                                "texture": "#0"}
        out.append(e)
    tex = texture or f"betterpvp:item/{name}"
    return {
        "credit": "Made with Blockbench",
        "texture_size": [size, size],
        "textures": {"0": tex, "particle": tex},
        "elements": out,
        "display": display,
        "groups": [{"name": name, "origin": [8, 8, 8], "color": 0, "children": list(range(len(out)))}],
    }


def write_json(path, obj, indent="\t"):
    io.open(path, "w", encoding="utf-8", newline="\n").write(json.dumps(obj, indent=indent) + "\n")


def write(name, elements, atlas, uv, size, display, item_def=True):
    atlas.save(os.path.join(ASSETS, "textures", "item", name + ".png"))
    model = model_json(elements, uv, size, name, display)
    write_json(os.path.join(ASSETS, "models", "item", name + ".json"), model)
    if item_def:
        write_json(os.path.join(ASSETS, "items", name + ".json"),
                   {"model": {"type": "minecraft:model", "model": f"betterpvp:item/{name}"}}, indent=2)
    return model


def old_display(name):
    """The display block of the model currently on disk (keeps hand/GUI tuning between rebuilds)."""
    path = os.path.join(ASSETS, "models", "item", name + ".json")
    return json.load(open(path, encoding="utf-8"))["display"]


def preview(model, atlas, out_path, label):
    import model_preview as mp
    from PIL import ImageDraw
    size = 256
    lo, hi = mp.bounds(model)
    centre = (lo + hi) / 2
    zoom = size * 0.9 / max(hi - lo)
    views = [[], [("y", 180)], [("y", 35), ("x", 20)], [("y", -145), ("x", 20)], [("y", 90)], [("x", 90)]]
    tiles = [mp.render(model, atlas, v, size=size, zoom=zoom, center=centre) for v in views]
    d = model["display"].get("gui", {})
    r, sc, tr = d.get("rotation", [0, 0, 0]), d.get("scale", [1, 1, 1])[0], d.get("translation", [0, 0, 0])
    k = size / 16
    tiles.append(mp.render(model, atlas, [("z", r[2]), ("y", r[1]), ("x", r[0])], size=size, zoom=sc * k,
                           shift=(tr[0] * k, tr[1] * k), bg=(139, 139, 139)))
    # the slot at its real size (16 px), enlarged with nearest neighbour
    small = mp.render(model, atlas, [("z", r[2]), ("y", r[1]), ("x", r[0])], size=32, zoom=sc * 2,
                      shift=(tr[0] * 2, tr[1] * 2), bg=(139, 139, 139))
    tiles.append(small.resize((size, size), Image.NEAREST))
    tiles.append(atlas.resize((size, size), Image.NEAREST).convert("RGB"))
    sheet = Image.new("RGB", (size * len(tiles), size + 18), (20, 20, 24))
    for i, t in enumerate(tiles):
        sheet.paste(t, (i * size, 18))
    ImageDraw.Draw(sheet).text((4, 3), label, fill=(230, 230, 230))
    sheet.save(out_path)
    return out_path
