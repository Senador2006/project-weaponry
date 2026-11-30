"""Software preview of any Blockbench / vanilla item model JSON (orthographic, z-buffered).

    python tools/textures/model_preview.py <model name> [<model name> ...] [-o sheet.png] [--tex <png>]

Model names are relative to assets/betterpvp/models/item (e.g. "grim_reaper"). Each row of the
sheet shows: front, back, two three-quarter views, edge on, the GUI slot as the game draws it, and
the texture atlas. Element rotations, per-face UV rotation, `rescale` and `light_emission` are honoured.
"""
import argparse
import json
import math
import os

import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "betterpvp")
FACES = ("north", "east", "south", "west", "up", "down")
SHADE = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.6, "west": 0.6}


def rot_mat(axis, deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    return np.array({"x": ((1, 0, 0), (0, c, -s), (0, s, c)),
                     "y": ((c, 0, s), (0, 1, 0), (-s, 0, c)),
                     "z": ((c, -s, 0), (s, c, 0), (0, 0, 1))}[axis], dtype=float)


def corners(f, t, face):
    """(top-left, top-right, bottom-right, bottom-left) of a face as seen from outside."""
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


def load_model(name):
    path = os.path.join(ASSETS, "models", "item", name + ".json")
    m = json.load(open(path, encoding="utf-8"))
    if "elements" not in m and "parent" in m:
        parent = load_model(m["parent"].split("item/")[-1])
        parent.setdefault("display", {}).update(m.get("display", {}))
        if "textures" in m:
            parent["textures"].update(m["textures"])
        return parent
    return m


def load_texture(model, override=None):
    if override:
        return Image.open(override).convert("RGBA")
    ref = model["textures"].get("0") or next(v for k, v in model["textures"].items() if k != "particle")
    ns, path = ref.split(":") if ":" in ref else ("minecraft", ref)
    return Image.open(os.path.join(ASSETS, "textures", path + ".png")).convert("RGBA")


def element_quads(model):
    """Yield (points[4] in model units, uv rect (u0,v0,u1,v1) 0..16, uv rotation, face, glow)."""
    for e in model["elements"]:
        f, t = e["from"], e["to"]
        r = e.get("rotation")
        m = None
        if r and r.get("angle", 0):
            m = rot_mat(r["axis"], r["angle"])
            o = np.array(r["origin"], dtype=float)
            if r.get("rescale"):
                k = 1 / math.cos(math.radians(abs(r["angle"])))
                sc = np.ones(3)
                for i, ax in enumerate("xyz"):
                    if ax != r["axis"]:
                        sc[i] = k
                m = m @ np.diag(sc)
        for face, fd in e["faces"].items():
            pts = np.array(corners(f, t, face), dtype=float)
            if m is not None:
                pts = (pts - o) @ m.T + o
            yield pts, fd.get("uv"), fd.get("rotation", 0), face, e.get("light_emission", 0), (f, t)


def default_uv(face, f, t):
    x0, y0, z0 = f
    x1, y1, z1 = t
    return {"north": (16 - x1, 16 - y1, 16 - x0, 16 - y0), "south": (x0, 16 - y1, x1, 16 - y0),
            "east": (16 - z1, 16 - y1, 16 - z0, 16 - y0), "west": (z0, 16 - y1, z1, 16 - y0),
            "up": (x0, z0, x1, z1), "down": (x0, 16 - z1, x1, 16 - z0)}[face]


def render(model, tex, view, size=256, zoom=7.0, center=(8, 8, 8), shift=(0, 0), bg=(34, 38, 46),
           light=True):
    """view: list of (axis, degrees) applied in order; camera looks down -Z."""
    T = np.asarray(tex, dtype=float)
    th, tw = T.shape[:2]
    zbuf = np.full((size, size), -1e9)
    out = np.zeros((size, size, 3))
    out[:] = bg
    V = np.eye(3)
    for axis, ang in view:
        V = rot_mat(axis, ang) @ V
    c = np.array(center, dtype=float)
    for pts, uv, uvrot, face, glow, ft in element_quads(model):
        if uv is None:
            uv = default_uv(face, *ft)
        P = (pts - c) @ V.T
        # screen coords
        S = np.stack([size / 2 + shift[0] + P[:, 0] * zoom, size / 2 - shift[1] - P[:, 1] * zoom], 1)
        e1, e2 = S[1] - S[0], S[3] - S[0]
        det = e1[0] * e2[1] - e1[1] * e2[0]
        if det <= 1e-9:            # back-facing (or edge-on)
            continue
        x0, y0 = np.floor(S.min(0)).astype(int)
        x1, y1 = np.ceil(S.max(0)).astype(int)
        x0, y0, x1, y1 = max(0, x0), max(0, y0), min(size, x1), min(size, y1)
        if x0 >= x1 or y0 >= y1:
            continue
        gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
        dx, dy = gx - S[0, 0], gy - S[0, 1]
        a = (dx * e2[1] - dy * e2[0]) / det          # along top edge (u)
        b = (e1[0] * dy - e1[1] * dx) / det          # down the side (v)
        inside = (a >= 0) & (a < 1) & (b >= 0) & (b < 1)
        if not inside.any():
            continue
        z = P[0, 2] + a * (P[1, 2] - P[0, 2]) + b * (P[3, 2] - P[0, 2])
        # uv rotation rotates the texture on the face in 90 degree steps
        aa, bb = a, b
        for _ in range((uvrot // 90) % 4):
            aa, bb = bb, 1 - aa
        u = uv[0] + (uv[2] - uv[0]) * aa
        v = uv[1] + (uv[3] - uv[1]) * bb
        tx = np.clip((u / 16 * tw).astype(int), 0, tw - 1)
        ty = np.clip((v / 16 * th).astype(int), 0, th - 1)
        col = T[ty, tx]
        ok = inside & (col[..., 3] > 25) & (z > zbuf[y0:y1, x0:x1])
        k = 1.0 if (glow or not light) else SHADE[face]
        zb = zbuf[y0:y1, x0:x1]
        ob = out[y0:y1, x0:x1]
        zb[ok] = z[ok]
        ob[ok] = col[ok][:, :3] * k
    return Image.fromarray(out.clip(0, 255).astype(np.uint8))


def bounds(model):
    pts = np.concatenate([q[0] for q in element_quads(model)])
    return pts.min(0), pts.max(0)


def gui_view(model, size=256):
    d = model.get("display", {}).get("gui")
    if not d:
        return Image.new("RGB", (size, size), (60, 60, 60))
    r = d.get("rotation", [0, 0, 0])
    s = d.get("scale", [1, 1, 1])[0]
    tr = d.get("translation", [0, 0, 0])
    px = size / 16
    view = [("z", r[2]), ("y", r[1]), ("x", r[0])]
    img = render(model, load_texture(model), view, size=size, zoom=s * px, shift=(tr[0] * px, tr[1] * px),
                 bg=(139, 139, 139))
    return img


def sheet_row(name, tex_override=None, size=256):
    model = load_model(name)
    tex = load_texture(model, tex_override)
    lo, hi = bounds(model)
    centre = (lo + hi) / 2
    span = max(hi - lo)
    zoom = size * 0.9 / span
    views = [[], [("y", 180)], [("y", 35), ("x", 20)], [("y", -145), ("x", 20)], [("y", 90)], [("x", 90)]]
    tiles = [render(model, tex, v, size=size, zoom=zoom, center=centre) for v in views]
    tiles.append(gui_view(model, size))
    tiles.append(tex.resize((size, size), Image.NEAREST).convert("RGB"))
    row = Image.new("RGB", (size * len(tiles), size + 18), (20, 20, 24))
    for i, t in enumerate(tiles):
        row.paste(t, (i * size, 18))
    ImageDraw.Draw(row).text((4, 3), name, fill=(230, 230, 230))
    return row


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("names", nargs="+")
    ap.add_argument("-o", "--out", default="preview.png")
    ap.add_argument("--tex")
    ap.add_argument("--size", type=int, default=256)
    a = ap.parse_args()
    rows = [sheet_row(n, a.tex, a.size) for n in a.names]
    sheet = Image.new("RGB", (max(r.width for r in rows), sum(r.height for r in rows)), (20, 20, 24))
    y = 0
    for r in rows:
        sheet.paste(r, (0, y))
        y += r.height
    sheet.save(a.out)
    print(a.out)


if __name__ == "__main__":
    main()
