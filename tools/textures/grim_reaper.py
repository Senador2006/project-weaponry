"""Ceifadora (v0.4.0): 3D item model, texture and the 8 eye variants.

Rebuilds what used to be the hand-made Blockbench model in the same space, so the display
transforms (third person, GUI, back slot) stay as they were:

  snath   an ebony snath curving up from a silver butt spike (y 0) to the head (y ~15), two violet
          leather grips with silver rings;
  head    a dark iron mask on top of the snath with the eye on both sides (north and south faces),
          a scowling brow, two horns curling back and a hook on the back (-X);
  blade   a long crescent toward +X that drops to the tip (x 21, y ~13.5): thick riveted spine on
          top, violet-black steel body, a glowing lilac edge underneath and soul runes that glow in
          the dark (zero-thickness overlays with light_emission).

The eye looks at the nearest enemy (client/ReaperEye, property betterpvp:reaper_eye): this script
paints the iris in 9 positions and writes textures/item/grim_reaper[_eye_<dir>].png, the variant
models and items/grim_reaper.json. If it looks the wrong way in game flip SIDE or LIFT.

Run from the project root:  python tools/textures/grim_reaper.py [preview.png]
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from forge import (ASSETS, CLEAR, El, bar, build, grain, mix, mul, noise, old_display, post, preview, rgb,
                   write, write_json)

NAME = "grim_reaper"
PPU = 4

# ------------------------------------------------------------------ palettes
EBONY = [rgb(0x140E18), rgb(0x1E1524), rgb(0x2A1E31), rgb(0x382940), rgb(0x463351)]
LEATHER = [rgb(0x1F0F2A), rgb(0x2F1840), rgb(0x432358), rgb(0x5A3172)]
SILVER = [rgb(0x4A4658), rgb(0x77728A), rgb(0xA9A4BC), rgb(0xD9D5E6), rgb(0xF4F1FF)]
IRON = [rgb(0x15121C), rgb(0x1E1A27), rgb(0x292435), rgb(0x363044), rgb(0x463E57)]
STEEL = [rgb(0x1A1026), rgb(0x251634), rgb(0x321E46), rgb(0x41285A), rgb(0x53346F), rgb(0x67428A)]
EDGE = [rgb(0x7B4FC0), rgb(0x9A6FE0), rgb(0xBE9CF5), rgb(0xE2D2FF), rgb(0xFFFFFF)]
SOUL = [rgb(0x6A2FD0), rgb(0x9C5CFF), rgb(0xC8A2FF), rgb(0xF0E4FF)]
EYE_SCLERA = [rgb(0xB989F2), rgb(0xD5B3FF), rgb(0xEEDCFF)]
EYE_IRIS = [rgb(0x4B127F), rgb(0x7A2BD8), rgb(0xA35CF2)]
EYE_LID = rgb(0x0C0812)

# ------------------------------------------------------------------ geometry
# Snath centre line, bottom -> top (the old model's curve).
SNATH = [(9.3, 0.0), (8.35, 1.9), (7.2, 3.8), (6.15, 5.8), (5.35, 7.9), (4.95, 10.1), (4.85, 12.3),
         (4.95, 14.6), (5.05, 16.2)]
GRIPS = [(0.9, 4.4), (9.2, 11.6)]          # y ranges of the leather wraps
RINGS = [0.75, 4.55, 9.05, 11.75, 14.3]    # silver rings (y)


def snath_at(y):
    """Point on the snath centre line at height y (and the local direction)."""
    for a, b in zip(SNATH, SNATH[1:]):
        if a[1] <= y <= b[1] or b is SNATH[-1]:
            k = (y - a[1]) / (b[1] - a[1])
            return (a[0] + (b[0] - a[0]) * k, y), (b[0] - a[0], b[1] - a[1])
    return SNATH[0], (SNATH[1][0] - SNATH[0][0], SNATH[1][1] - SNATH[0][1])


def snath_piece(name, mat, y0, y1, half, z0, z1, **kw):
    out = []
    ys = [y0]
    for _, py in SNATH[1:-1]:
        if y0 < py < y1:
            ys.append(py)
    ys.append(y1)
    for k, (a, b) in enumerate(zip(ys, ys[1:])):
        pa, _ = snath_at(a)
        pb, _ = snath_at(b)
        d = math.hypot(pb[0] - pa[0], pb[1] - pa[1])
        ext = 0.12 if (b - a) > 0.4 else 0.0
        ux, uy = (pb[0] - pa[0]) / d, (pb[1] - pa[1]) / d
        out.append(post(f"{name}_{k}", mat, (pa[0] - ux * ext, pa[1] - uy * ext), (pb[0] + ux * ext, pb[1] + uy * ext),
                        half, z0, z1, **kw))
    return out


# Blade: spine (top) curve and width, s = 0 at the head, 1 at the tip.
def spine(s):
    return 7.0 + 14.2 * s, 20.5 - 1.2 * s - 6.6 * s * s


def width(s):
    return 4.5 * (1 - s) ** 0.9 + 0.3


BLADE_N = 9
Z_BODY = (7.62, 8.38)


def blade():
    els = []
    for k in range(BLADE_N):
        s0, s1 = k / BLADE_N, (k + 1) / BLADE_N
        a, b = spine(s0), spine(s1)
        L = math.hypot(b[0] - a[0], b[1] - a[1])
        ux, uy = (b[0] - a[0]) / L, (b[1] - a[1]) / L
        a2 = (a[0] - ux * 0.15, a[1] - uy * 0.15)
        b2 = (b[0] + ux * 0.15, b[1] + uy * 0.15) if k < BLADE_N - 1 else b
        w = (width(s0) + width(s1)) / 2
        sp = min(0.85, w * 0.45)
        els.append(bar(f"spine_{k}", "spine", a2, b2, sp, 0.0, 7.36, 8.64))
        els.append(bar(f"blade_{k}", "blade", a2, b2, w - 0.45, -sp + 0.2, *Z_BODY))
        ew = min(0.7, w * 0.4)
        els.append(bar(f"edge_{k}", "edge", a2, b2, w, -(w - ew), 7.84, 8.16, glow=9))
        # glowing runes on both flats (only the rune pixels are opaque)
        if k < BLADE_N - 2:
            els.append(bar(f"runes_s_{k}", "runes", a2, b2, w - 0.45, -sp, Z_BODY[1] + 0.02, Z_BODY[1] + 0.02,
                           glow=13, faces=("south",)))
            els.append(bar(f"runes_n_{k}", "runes", a2, b2, w - 0.45, -sp, Z_BODY[0] - 0.02, Z_BODY[0] - 0.02,
                           glow=13, faces=("north",)))
    # the very tip: a thin needle curling down
    t = spine(1.0)
    els.append(bar("tip", "edge", (t[0] - 0.2, t[1]), (t[0] + 1.1, t[1] - 1.05), 0.5, 0.0, 7.88, 8.12, glow=9))
    return els


EYE = dict(x0=3.55, x1=6.55, y0=16.55, y1=18.95)


def elements():
    els = []
    # butt spike and ferrule
    p0, d0 = SNATH[0], (SNATH[1][0] - SNATH[0][0], SNATH[1][1] - SNATH[0][1])
    L0 = math.hypot(*d0)
    back = (p0[0] - d0[0] / L0 * 1.6, p0[1] - d0[1] / L0 * 1.6)
    els.append(post("butt_spike", "silver", p0, back, 0.38, 7.62, 8.38))
    els.append(post("butt_cap", "silver", (p0[0] - d0[0] / L0 * 0.5, p0[1] - d0[1] / L0 * 0.5),
                    (p0[0] + d0[0] / L0 * 0.45, p0[1] + d0[1] / L0 * 0.45), 0.78, 7.22, 8.78))
    els += snath_piece("snath", "ebony", 0.0, 16.2, 0.58, 7.42, 8.58)
    for gi, (a, b) in enumerate(GRIPS):
        els += snath_piece(f"grip{gi}", "leather", a, b, 0.7, 7.3, 8.7)
    for ri, y in enumerate(RINGS):
        els += snath_piece(f"ring{ri}", "silver", y - 0.22, y + 0.22, 0.78, 7.22, 8.78)

    # head: the iron mask
    els.append(El("head", "iron", (2.9, 15.0, 7.0), (7.4, 20.6, 9.0)))
    els.append(El("collar", "silver", (3.7, 14.3, 7.15), (6.3, 15.1, 8.85)))
    els.append(El("crest", "iron", (3.5, 20.6, 7.3), (6.9, 21.2, 8.7)))
    els.append(bar("brow", "iron_dark", (2.7, 19.75), (7.25, 19.15), 0.35, 0.35, 6.45, 9.55))
    for side, (z0, z1) in (("south", (9.0, 9.32)), ("north", (6.68, 7.0))):
        els.append(El(f"eye_{side}", "eye", (EYE["x0"], EYE["y0"], z0), (EYE["x1"], EYE["y1"], z1), glow=15,
                      faces=(side,)))
    # horns curling back over the top
    for hi, (z0, z1, k) in enumerate(((7.05, 7.85, 1.0), (8.15, 8.95, 0.8))):
        pts = [(4.4, 20.9), (3.5, 22.3), (2.4, 23.3), (1.1, 23.6)]
        pts = [(4.4 + (x - 4.4) * k, 20.9 + (y - 20.9) * k) for x, y in pts]
        for si, (a, b, hw) in enumerate(zip(pts, pts[1:], (0.55, 0.4, 0.26))):
            els.append(post(f"horn{hi}_{si}", "horn", a, b, hw, z0 + 0.1 * si, z1 - 0.1 * si))
    # back hook (-X)
    els.append(bar("hook", "iron", (3.0, 18.9), (0.1, 17.7), 0.55, 0.55, 7.45, 8.55))
    els.append(post("hook_mid", "iron", (0.5, 17.9), (-0.6, 16.4), 0.45, 7.55, 8.45))
    els.append(post("hook_tip", "hooktip", (-0.45, 16.6), (-1.1, 15.2), 0.28, 7.7, 8.3, glow=9))
    els += blade()
    return els


# ------------------------------------------------------------------ painting
EYE_OFF = {"south": (0, 0), "north": (0, 0)}

RUNES = [  # 3x5 glyphs, '#' = lit
    ["#.#", "###", "#.#", "..#", "..#"],
    ["###", "#..", "##.", "#..", "###"],
    [".#.", "#.#", ".#.", "#.#", ".#."],
    ["#..", "##.", "#.#", "##.", "#.."],
    ["###", ".#.", ".#.", "#.#", "###"],
    ["#.#", "#.#", ".#.", "#.#", "#.#"],
]
RUNE_S = [0.1, 0.2, 0.3, 0.41, 0.52, 0.63]


def blade_coords(p):
    """(s, depth) of a point on the blade: s along it, depth 0 at the spine, 1 at the edge."""
    s = max(0.0, min(1.0, (p[0] - 7.0) / 14.2))
    top = spine(s)[1]
    return s, (top - p[1]) / width(s)


def rune_lit(p):
    for gi, s in enumerate(RUNE_S):
        cx, top = spine(s)
        cy = top - width(s) * 0.5
        gx = math.floor((p[0] - cx) * PPU + 1.5)
        gy = math.floor((cy - p[1]) * PPU + 2.5)
        if 0 <= gx < 3 and 0 <= gy < 5:
            return RUNES[gi % len(RUNES)][gy][gx] == "#"
    return False


def shader(c):
    p, m = c.p, c.mat
    g = grain(p, 7, PPU)
    if m == "ebony":
        n = noise((p[0] * 3, p[1] * 0.4, p[2] * 3), 1.0, 3)
        col = EBONY[1 + int(n * 3.2)] if g > 0.12 else EBONY[0]
        if c.face in ("up", "down"):
            col = EBONY[2]
        return col
    if m == "leather":
        # diagonal wrap with a dark seam
        k = (p[1] * PPU + (p[0] + p[2]) * PPU * 0.5) % 4
        return LEATHER[0] if k < 1 else LEATHER[3] if k < 1.8 else LEATHER[2] if g > 0.3 else LEATHER[1]
    if m == "silver":
        if c.side:
            return SILVER[4] if c.j == 0 else SILVER[1] if c.j == c.h - 1 else SILVER[3 if g > 0.5 else 2]
        return SILVER[2]
    if m in ("iron", "iron_dark"):
        base = 1 if m == "iron_dark" else 2
        col = IRON[base + (1 if g > 0.82 else 0) - (1 if g < 0.12 else 0)]
        if c.el.name == "head" and c.side and c.edge == 0:
            col = IRON[4] if c.j == 0 else IRON[0]
        if c.el.name == "head" and c.face in ("north", "south"):
            # engraved soul-lines framing the eye
            x, y = p[0], p[1]
            if abs(y - 15.6) < 0.13 or (abs(x - 3.25) < 0.13 and y < 19) or (abs(x - 7.05) < 0.13 and y < 19):
                col = STEEL[4]
        return col
    if m == "hooktip":
        return EDGE[1] if p[1] > 16.0 else EDGE[3]
    if m == "horn":
        t = (p[1] - 20.8) / 2.8
        return mix(rgb(0x2B2236), rgb(0xCFC7DA), t) if g > 0.15 else rgb(0x1A1422)
    if m == "spine":
        s, d = blade_coords(p)
        col = STEEL[3] if g > 0.2 else STEEL[2]
        if c.face in ("north", "south") and c.j == 0:
            col = STEEL[5]
        if c.face == "up":
            col = STEEL[5] if g > 0.4 else STEEL[4]
        # rivets
        if c.face in ("north", "south"):
            for rs in (0.06, 0.2, 0.36, 0.52):
                rx, ry = spine(rs)
                if abs(p[0] - rx) < 0.26 and abs(p[1] - (ry - 0.42)) < 0.26:
                    col = SILVER[3]
        return col
    if m == "blade":
        s, d = blade_coords(p)
        n = noise((p[0], p[1], p[2]), 1.3, 11)
        t = 0.15 + d * 0.75 + (n - 0.5) * 0.3 + (g - 0.5) * 0.12
        col = STEEL[max(0, min(5, int(t * 6)))]
        # a polished bevel line before the edge
        if 0.72 < d < 0.8:
            col = STEEL[5]
        return col
    if m == "edge":
        if c.face in ("north", "south"):
            s, d = blade_coords(p)
            return EDGE[min(4, max(0, int((d - 0.75) / 0.25 * 5)))] if c.el.name.startswith("edge") else EDGE[2]
        return EDGE[3] if c.face == "down" else EDGE[1]
    if m == "runes":
        if rune_lit(p):
            return SOUL[2] if g > 0.25 else SOUL[3]
        return CLEAR
    if m == "eye":
        return eye(c)
    raise ValueError(m)


def eye(c):
    w, h = c.w, c.h
    x, y = c.i + 0.5, c.j + 0.5
    ex, ey = (x - w / 2) / (w / 2), (y - h / 2) / (h / 2 - 0.4)
    # almond: narrower toward the corners
    if ex * ex + (ey / (1 - 0.35 * ex * ex)) ** 2 > 1.0:
        return EYE_LID
    dx, dy = EYE_OFF[c.face]
    cx, cy = w / 2 + dx, h / 2 + dy
    r = math.hypot((x - cx) * 0.9, y - cy)
    if abs(x - cx) < 0.6 and abs(y - cy) < 2.4:
        return rgb(0x05020A)                                   # slit pupil
    if r < 3.0:
        return EYE_IRIS[2] if r < 1.6 else EYE_IRIS[1] if r < 2.4 else EYE_IRIS[0]
    d = math.hypot(ex, ey)
    return EYE_SCLERA[2] if d < 0.45 else EYE_SCLERA[1] if d < 0.8 else EYE_SCLERA[0]


# ------------------------------------------------------------------ eye variants
SIDE = 1   # +1: enemy on the holder's right moves the iris to the north face texture's right
LIFT = 1   # +1: enemy above moves the iris up
DX, DY = 3, 2
DIRECTIONS = {  # cell -> (name, column offset, row offset); see ReaperEye
    1: ("up_left", -1, -1), 2: ("left", -1, 0), 3: ("down_left", -1, 1),
    4: ("up", 0, -1), 6: ("down", 0, 1),
    7: ("up_right", 1, -1), 8: ("right", 1, 0), 9: ("down_right", 1, 1),
}


def set_eye(col, row):
    dx, dy = col * DX * SIDE, row * DY * LIFT
    EYE_OFF["north"] = (dx, dy)
    EYE_OFF["south"] = (-dx, dy)   # the south face's texture runs the other way along X


def main():
    els = elements()
    display = old_display(NAME)
    set_eye(0, 0)
    atlas, uv, size = build(els, shader, PPU)
    model = write(NAME, els, atlas, uv, size, display, item_def=False)
    entries = []
    for cell in range(1, 10):
        if cell == 5:
            entries.append({"threshold": 5, "model": {"type": "minecraft:model", "model": f"betterpvp:item/{NAME}"}})
            continue
        dname, col, row = DIRECTIONS[cell]
        tex = f"{NAME}_eye_{dname}"
        set_eye(col, row)
        variant, uv2, size2 = build(els, shader, PPU)
        assert uv2 == uv and size2 == size
        variant.save(os.path.join(ASSETS, "textures", "item", tex + ".png"))
        write_json(os.path.join(ASSETS, "models", "item", tex + ".json"), {
            "parent": f"betterpvp:item/{NAME}",
            "textures": {"0": "betterpvp:item/" + tex, "particle": f"betterpvp:item/{NAME}"},
        }, indent=2)
        entries.append({"threshold": cell, "model": {"type": "minecraft:model", "model": "betterpvp:item/" + tex}})
    write_json(os.path.join(ASSETS, "items", NAME + ".json"), {"model": {
        "type": "minecraft:range_dispatch",
        "property": "betterpvp:reaper_eye",
        "entries": entries,
        "fallback": {"type": "minecraft:model", "model": f"betterpvp:item/{NAME}"},
    }}, indent=2)
    print(f"{NAME}: {len(els)} elements, atlas {size}x{size}")
    if len(sys.argv) > 1:
        preview(model, atlas, sys.argv[1], NAME)


if __name__ == "__main__":
    main()
