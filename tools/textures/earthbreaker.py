"""Generates the Rompe-Terra (v0.4.0, two-handed great axe) 3D item model and its texture.

  models/item/earthbreaker.json   Blockbench-compatible (open it there to tweak), 1 unit = 2 texels
  textures/item/earthbreaker.png  the UV atlas, painted below
  items/earthbreaker.json         the item model definition

The axe stands on the Y axis like the Lâmina do Abismo: bronze pommel at y 0, a leather grip for
two hands, a long dark-oak haft, and on top a heavy head of dark earth-steel:

  +X  a stepped crescent blade with a polished edge and two horns curling back to the haft,
      split by glowing amber fissures (the earth cracking open);
  -X  a granite hammer poll with bronze rim and studs, the face that slams the ground (Terremoto);
  the socket holds an amber earth-core on both sides (light_emission, glows in the dark).

The edge faces +X, so the vanilla-axe display (blade forward, Y rotation 90) applies.

Run from the project root:  python tools/textures/earthbreaker.py [preview.png]
"""
import io
import json
import math
import os
import random
import sys

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "betterpvp")
NAME = "earthbreaker"
TEX = 128         # atlas size in texels
PPU = 2           # texels per model unit


def rgb(h):
    return (h >> 16 & 255, h >> 8 & 255, h & 255, 255)


# ------------------------------------------------------------------ palettes (dark -> light)
WOOD = [rgb(0x2E1D10), rgb(0x3D2716), rgb(0x4C321C), rgb(0x5C3D22)]
LEATHER = [rgb(0x24150D), rgb(0x3A2316), rgb(0x52331F), rgb(0x6B4529)]
BRONZE = [rgb(0x5A3515), rgb(0x8A5524), rgb(0xB97A34), rgb(0xE3A651)]
STEEL = [rgb(0x26282D), rgb(0x34373D), rgb(0x43474E), rgb(0x555A62)]   # dark earth-steel
EDGE = [rgb(0x5B6068), rgb(0x8A9098), rgb(0xB8BEC6), rgb(0xE6EAEE)]
GRANITE = [rgb(0x3A3634), rgb(0x4B4644), rgb(0x5D5754), rgb(0x706965)]
AMBER = [rgb(0x7A2E04), rgb(0xC45A0A), rgb(0xF2921C), rgb(0xFFD36A)]


# ------------------------------------------------------------------ geometry
# (name, material, from, to, rotation or None) ; rotation = (axis, angle, origin)
ELEMENTS = [
    # haft
    ("pommel_spike", "steel", (7.5, -1.5, 7.5), (8.5, 0, 8.5), None),
    ("pommel", "bronze", (6.75, 0, 6.75), (9.25, 1.5, 9.25), None),
    ("haft", "wood", (7.25, 1.5, 7.25), (8.75, 15.5, 8.75), None),
    ("grip", "leather", (7, 2, 7), (9, 8.5, 9), None),
    ("grip_band", "bronze", (6.75, 8.5, 6.75), (9.25, 9.5, 9.25), None),
    ("haft_band", "bronze", (7, 12.5, 7), (9, 13, 9), None),
    # head
    ("collar", "bronze", (6.25, 15.5, 6.5), (9.75, 16.5, 9.5), None),
    ("socket", "steel", (6.5, 16.5, 6.75), (9.5, 21.5, 9.25), None),
    ("cap", "bronze", (6.25, 21.5, 6.5), (9.75, 22.5, 9.5), None),
    ("crown", "steel", (7.25, 22.5, 7.25), (8.75, 24, 8.75), None),
    ("crown_spike", "edge", (7.5, 24, 7.5), (8.5, 26, 8.5), None),
    ("core", "amber", (7.25, 18.25, 6.5), (8.75, 19.75, 9.5), None),
    # blade (+X): a stepped crescent, wider at each step
    # (3 texels thick at the socket, 2 in the body, 1 at the edge)
    ("neck", "blade", (9.5, 16.5, 7.25), (11, 21.5, 8.75), None),
    ("blade_inner", "blade", (11, 15, 7.5), (12.5, 23, 8.5), None),
    ("blade_mid", "blade", (12.5, 13.5, 7.5), (14.5, 24.5, 8.5), None),
    ("blade_outer", "blade", (14.5, 12, 7.5), (16, 26, 8.5), None),
    ("edge", "edge", (16, 11, 7.75), (17.5, 27, 8.25), None),
    ("horn_top", "edge", (15.5, 26, 7.75), (17.5, 29.5, 8.25), ("z", 35, (16.5, 27, 8))),
    ("horn_bottom", "edge", (15.5, 8, 7.75), (17.5, 12, 8.25), ("z", -35, (16.5, 11, 8))),
    # hammer poll (-X)
    ("poll_neck", "steel", (5, 17, 7), (6.5, 21, 9), None),
    ("poll", "granite", (3.5, 16.5, 6.5), (5, 21.5, 9.5), None),
    ("poll_rim", "bronze", (3, 16.25, 6.25), (3.5, 21.75, 9.75), None),
    ("stud_1", "steel", (2.5, 16.75, 6.75), (3, 17.75, 7.75), None),
    ("stud_2", "steel", (2.5, 16.75, 8.25), (3, 17.75, 9.25), None),
    ("stud_3", "steel", (2.5, 20.25, 6.75), (3, 21.25, 7.75), None),
    ("stud_4", "steel", (2.5, 20.25, 8.25), (3, 21.25, 9.25), None),
    ("stud_5", "steel", (2.5, 18.5, 7.5), (3, 19.5, 8.5), None),
]
# Glowing fissures: zero-thickness overlays just off both sides of the blade, transparent except the
# bright core of each crack (light_emission makes them shine in the dark).
for _n in ("neck", "blade_inner", "blade_mid", "blade_outer"):
    _f, _t = next((e[2], e[3]) for e in ELEMENTS if e[0] == _n)
    ELEMENTS.append((_n + "_glow_s", "fissure_glow", (_f[0], _f[1], _t[2] + 0.02), (_t[0], _t[1], _t[2] + 0.02), None))
    ELEMENTS.append((_n + "_glow_n", "fissure_glow", (_f[0], _f[1], _f[2] - 0.02), (_t[0], _t[1], _f[2] - 0.02), None))
GLOW = {"core": 12, **{e[0]: 11 for e in ELEMENTS if e[1] == "fissure_glow"}}


def faces_of(name, mat):
    if mat == "fissure_glow":
        return ("south",) if name.endswith("_s") else ("north",)
    return FACES

FACES = ("north", "east", "south", "west", "up", "down")


def face_size(f, t, face):
    """(width, height) of a face in model units, as seen from outside."""
    dx, dy, dz = (t[i] - f[i] for i in range(3))
    return {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy),
            "up": (dx, dz), "down": (dx, dz)}[face]


# ------------------------------------------------------------------ painting
def pick(rng, pal, lo=0, hi=None):
    hi = len(pal) - 1 if hi is None else hi
    return pal[rng.randint(lo, hi)]


def paint(material, face, w, h, rng, name, f, t):
    img = Image.new("RGBA", (w, h))
    px = img.load()
    side = face in ("north", "south", "east", "west")
    for y in range(h):
        for x in range(w):
            if material == "wood":
                # vertical grain on the sides, end grain rings on top/bottom
                c = WOOD[1 + (x * 7 + y // 3) % 3 if rng.random() < 0.7 else 0] if side else WOOD[2]
                if side and x == 0:
                    c = WOOD[0]
            elif material == "leather":
                # diagonal wrap: a dark seam every 3 texels
                c = LEATHER[0] if side and (x + y) % 3 == 0 else pick(rng, LEATHER, 1, 3)
                if side and (x + y) % 3 == 1:
                    c = LEATHER[3] if rng.random() < 0.5 else LEATHER[2]
            elif material == "bronze":
                c = BRONZE[3] if y == 0 and side else BRONZE[0] if y == h - 1 and side else pick(rng, BRONZE, 1, 2)
            elif material == "steel":
                c = STEEL[3] if (y == 0 and side) else pick(rng, STEEL, 0, 2)
            elif material == "blade":
                # earth-steel getting lighter toward the edge (+X)
                g = (x + 0.5) / w if face == "south" else 1 - (x + 0.5) / w if face == "north" else 0.5
                base = 1 + int(g * 2.2)
                c = STEEL[min(3, base)] if rng.random() < 0.8 else STEEL[max(0, base - 1)]
                if not side:
                    c = STEEL[1]
            elif material == "edge":
                if side:
                    # polished bevel: brightest at the outermost column
                    g = (x + 0.5) / w if face == "south" else 1 - (x + 0.5) / w if face == "north" else 1.0
                    c = EDGE[min(3, int(g * 3.6))] if face in ("north", "south") else EDGE[3]
                else:
                    c = EDGE[2]
            elif material == "granite":
                c = pick(rng, GRANITE)
                if rng.random() < 0.06:
                    c = rgb(0x8C8580)  # quartz flecks
            elif material == "fissure_glow":
                c = (0, 0, 0, 0)
            elif material == "amber":
                # a cut gem: bright facet top-left, deep bottom-right
                d = x / max(1, w - 1) + y / max(1, h - 1)
                c = AMBER[3] if d < 0.5 else AMBER[2] if d < 1.1 else AMBER[1] if d < 1.7 else AMBER[0]
            else:
                raise ValueError(material)
            px[x, y] = c
    if material in ("blade", "fissure_glow") and face in ("north", "south"):
        fissures(img, face, f, t, glow_only=material == "fissure_glow")
    if name == "socket" and face in ("north", "south"):
        for p in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):  # bronze rivets around the core
            px[p] = BRONZE[3]
    if material == "granite" and face == "west":
        # the slamming face, cracked from use
        crack(img, rng, [(1, 1), (2, 3), (2, 5), (3, 7), (2, 9), (3, 11)], (AMBER[0], AMBER[1], AMBER[2]))
    return img


def crack(img, rng, path, cols):
    w, h = img.size
    for i, (x, y) in enumerate(path):
        if 0 <= x < w and 0 <= y < h:
            img.putpixel((x, y), cols[2] if 0 < i < len(path) - 1 else cols[1])


# The fissures, in model units (x, y) on the blade's side: one crack network starting at the
# earth-core and splitting toward the edge. Both sides show the same cracks (it goes through).
FISSURES = [
    [(9.5, 19), (11, 19.25), (12.25, 18.5), (13.5, 19.5), (15, 19), (16, 19.5)],
    [(12.25, 18.5), (12.75, 16.75), (14, 15.25), (15.25, 13.25)],
    [(13.5, 19.5), (13.25, 21.25), (14.5, 22.75), (15.25, 25)],
    [(14, 15.25), (15.5, 15.75)],
    [(13.25, 21.25), (12, 22.25)],
    [(11, 19.25), (11.5, 17)],
]


def _seg_dist(p, a, b):
    ax, ay = b[0] - a[0], b[1] - a[1]
    k = max(0.0, min(1.0, ((p[0] - a[0]) * ax + (p[1] - a[1]) * ay) / (ax * ax + ay * ay)))
    return math.hypot(p[0] - a[0] - k * ax, p[1] - a[1] - k * ay)


def fissures(img, face, f, t, glow_only=False):
    w, h = img.size
    px = img.load()
    for j in range(h):
        for i in range(w):
            # texel centre in model units (north is seen from behind: x runs the other way)
            x = f[0] + (i + 0.5) / PPU if face == "south" else t[0] - (i + 0.5) / PPU
            y = t[1] - (j + 0.5) / PPU
            d = min(_seg_dist((x, y), a, b) for path in FISSURES for a, b in zip(path, path[1:]))
            if d < 0.3:
                px[i, j] = AMBER[3] if x < 12 else AMBER[2] if x < 14.5 else AMBER[1]
            elif glow_only:
                continue
            elif d < 0.62:
                px[i, j] = STEEL[0]


# ------------------------------------------------------------------ UV packing
def build():
    rng = random.Random(1337)
    atlas = Image.new("RGBA", (TEX, TEX), (0, 0, 0, 0))
    rects = []
    for ei, (name, mat, f, t, rot) in enumerate(ELEMENTS):
        for face in faces_of(name, mat):
            fw, fh = face_size(f, t, face)
            w, h = max(1, round(fw * PPU)), max(1, round(fh * PPU))
            rects.append((h, w, ei, face))
    # skyline packing, tallest first: each face goes where it ends up highest in the atlas
    rects.sort(key=lambda r: (-r[0], -r[1], r[2], FACES.index(r[3])))
    sky = [0] * TEX
    uv = {}
    for h, w, ei, face in rects:
        best = None
        for x in range(TEX - w + 1):
            y = max(sky[x:x + w])
            if best is None or y < best[1]:
                best = (x, y)
        x, y = best
        if y + h > TEX:
            raise SystemExit("atlas too small")
        sky[x:x + w] = [y + h] * w
        uv[(ei, face)] = (x, y, w, h)
        name, mat, f, t, rot = ELEMENTS[ei]
        atlas.paste(paint(mat, face, w, h, rng, name, f, t), (x, y))
    return atlas, uv


def vertices():
    """Every element corner, element rotations applied, in model units."""
    out = []
    for name, mat, f, t, rot in ELEMENTS:
        for x in (f[0], t[0]):
            for y in (f[1], t[1]):
                for z in (f[2], t[2]):
                    p = (x, y, z)
                    if rot:
                        axis, ang, o = rot
                        q = mul(rot_mat(axis, ang), tuple(p[k] - o[k] for k in range(3)))
                        p = tuple(q[k] + o[k] for k in range(3))
                    out.append(p)
    return out


def framed(rotation, size):
    """A display entry whose rotated model fits a size x size square, centred (GUI, item frame)."""
    view = [("z", rotation[2]), ("y", rotation[1]), ("x", rotation[0])]
    pts = []
    for p in vertices():
        p = tuple(p[k] - 8 for k in range(3))
        for axis, ang in view:
            p = mul(rot_mat(axis, ang), p)
        pts.append(p)
    xs, ys = [p[0] for p in pts], [p[1] for p in pts]
    scale = round(size / max(max(xs) - min(xs), max(ys) - min(ys)), 3)
    return {"rotation": list(rotation),
            "translation": [round(-(max(xs) + min(xs)) / 2 * scale, 2), round(-(max(ys) + min(ys)) / 2 * scale, 2), 0],
            "scale": [scale] * 3}


def model_json(uv):
    s = 16 / TEX
    elements = []
    for ei, (name, mat, f, t, rot) in enumerate(ELEMENTS):
        e = {"name": name, "from": list(f), "to": list(t)}
        if rot:
            axis, angle, origin = rot
            e["rotation"] = {"angle": angle, "axis": axis, "origin": list(origin)}
        if name in GLOW:
            e["light_emission"] = GLOW[name]
        e["faces"] = {}
        for face in faces_of(name, mat):
            x, y, w, h = uv[(ei, face)]
            e["faces"][face] = {"uv": [x * s, y * s, (x + w) * s, (y + h) * s], "texture": "#0"}
        elements.append(e)
    return {
        "credit": "Made with Blockbench",
        "texture_size": [TEX, TEX],
        "textures": {"0": f"betterpvp:item/{NAME}", "particle": f"betterpvp:item/{NAME}"},
        "elements": elements,
        "display": display(),
        "groups": [{"name": NAME, "origin": [8, 8, 8], "color": 0, "children": list(range(len(elements)))}],
    }


# Third person: like the Lâmina do Abismo (pointing out of the fist, blade forward). The rig puts
# the Lâmina's fist at model y 2.5 (item-frame y -2); this translation moves that point to y 6.5,
# the top of the leather grip (the left hand goes below it, toward the pommel, in the two-hand poses).
HAND_Y, SCALE_3P = 6.5, 0.9
GUI_ROTATION = (0, 180, 45)  # the vanilla axe's diagonal: head top-right, blade on its left


def display():
    hold = round(-2 - SCALE_3P * (HAND_Y - 8), 2)
    return {
        "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, hold, 1.75], "scale": [SCALE_3P] * 3},
        "thirdperson_lefthand": {"rotation": [0, -90, 0], "translation": [0, hold, 1.75], "scale": [SCALE_3P] * 3},
        "firstperson_righthand": {"rotation": [0, 90, 10], "translation": [-1, 0, 0], "scale": [0.95] * 3},
        "firstperson_lefthand": {"rotation": [0, -90, -10], "translation": [-1, 0, 0], "scale": [0.95] * 3},
        "ground": framed((0, 0, -45), 12),
        "gui": framed(GUI_ROTATION, 15.5),
        "fixed": framed(GUI_ROTATION, 15.5),
    }


def write_json(path, obj):
    io.open(path, "w", encoding="utf-8", newline="\n").write(json.dumps(obj, indent="\t") + "\n")


# ------------------------------------------------------------------ preview (software render)
def rot_mat(axis, deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    return {"x": ((1, 0, 0), (0, c, -s), (0, s, c)),
            "y": ((c, 0, s), (0, 1, 0), (-s, 0, c)),
            "z": ((c, -s, 0), (s, c, 0), (0, 0, 1))}[axis]


def mul(m, v):
    return tuple(sum(m[i][j] * v[j] for j in range(3)) for i in range(3))


def corners(f, t, face):
    """Face corners as (top-left, top-right, bottom-right, bottom-left) seen from outside."""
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


SHADE = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.6, "west": 0.6}


def render(atlas, uv, view, size=256, zoom=7.0, center=(8, 8, 8), shift=(0, 0)):
    """view = list of (axis, degrees) applied in order; camera looks down -Z (sees south faces)."""
    quads = []
    for ei, (name, mat, f, t, rot) in enumerate(ELEMENTS):
        for face in faces_of(name, mat):
            x, y, w, h = uv[(ei, face)]
            tl, tr, br, bl = corners(f, t, face)
            for j in range(h):
                for i in range(w):
                    c = atlas.getpixel((x + i, y + j))
                    if c[3] == 0:
                        continue
                    pts = []
                    for (u, v) in ((i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1)):
                        u, v = u / w, v / h
                        p = tuple(tl[k] + (tr[k] - tl[k]) * u + (bl[k] - tl[k]) * v for k in range(3))
                        if rot:
                            axis, ang, o = rot
                            q = mul(rot_mat(axis, ang), tuple(p[k] - o[k] for k in range(3)))
                            p = tuple(q[k] + o[k] for k in range(3))
                        p = tuple(p[k] - center[k] for k in range(3))
                        for axis, ang in view:
                            p = mul(rot_mat(axis, ang), p)
                        pts.append(p)
                    # back-face cull
                    a, b, cc = pts[0], pts[1], pts[3]
                    nz = (b[0] - a[0]) * (cc[1] - a[1]) - (b[1] - a[1]) * (cc[0] - a[0])
                    if nz >= 0:
                        continue
                    k = 1.0 if name in GLOW else SHADE[face]
                    col = tuple(int(c[n] * k) for n in range(3))
                    quads.append((sum(p[2] for p in pts) / 4, pts, col))
    quads.sort(key=lambda q: q[0])
    img = Image.new("RGB", (size, size), (34, 38, 46))
    dr = ImageDraw.Draw(img)
    for _, pts, col in quads:
        dr.polygon([(size / 2 + shift[0] + p[0] * zoom, size / 2 - shift[1] - p[1] * zoom) for p in pts], fill=col)
    return img


def main():
    atlas, uv = build()
    atlas.save(os.path.join(ASSETS, "textures", "item", NAME + ".png"))
    write_json(os.path.join(ASSETS, "models", "item", NAME + ".json"), model_json(uv))
    io.open(os.path.join(ASSETS, "items", NAME + ".json"), "w", encoding="utf-8", newline="\n").write(
        json.dumps({"model": {"type": "minecraft:model", "model": f"betterpvp:item/{NAME}"}}, indent=2) + "\n")
    if len(sys.argv) > 1:
        views = [
            [],                                   # front (south side)
            [("y", 180)],                         # back (north side)
            [("y", 35), ("x", 20)],               # three-quarter
            [("y", -35), ("x", 20)],
            [("y", 90)],                          # edge on
        ]
        tiles = [render(atlas, uv, v, center=(9.9, 14, 8), zoom=7.5) for v in views]
        # the inventory slot exactly as the GUI display draws it (256 px = one 16 px slot)
        g = display()["gui"]
        gui = render(atlas, uv, [("z", g["rotation"][2]), ("y", g["rotation"][1])], zoom=g["scale"][0] * 16,
                     shift=(g["translation"][0] * 16, g["translation"][1] * 16))
        sheet = Image.new("RGB", (256 * (len(tiles) + 2), 256), (20, 20, 24))
        for i, tile in enumerate(tiles):
            sheet.paste(tile, (i * 256, 0))
        sheet.paste(gui, (len(tiles) * 256, 0))
        sheet.paste(atlas.resize((256, 256), Image.NEAREST), ((len(tiles) + 1) * 256, 0))
        sheet.save(sys.argv[1])


if __name__ == "__main__":
    main()
