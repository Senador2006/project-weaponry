"""Martelo do Trovão (v0.4.0): 3D item model and texture.

Designed standing up (diag.py), then turned onto the vanilla mace sprite's diagonal (handle bottom
left, head top right), so it is held exactly like the mace:

  loop    a leather wrist strap hanging from the pommel;
  pommel  a silver knot with a small spike;
  handle  dark ash wood, the lower half wrapped in criss-crossed leather, two steel bands;
  head    a heavy block of dark storm-steel: polished striking faces at both ends, bevelled ridges
          top and bottom, steel straps around it; on both flat sides a frame of runes and a
          lightning bolt that glow blue in the dark (light_emission overlays).

Run from the project root:  python tools/textures/thunder_hammer.py [preview.png]
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from forge import CLEAR, El, build, grain, mix, noise, path_dist, preview, rgb, write  # noqa: E402
from diag import design_point, framed, hands, place  # noqa: E402

NAME = "thunder_hammer"
PPU = 4
TURN = -45.0  # design +Y -> the sprite's top right

IRON = [rgb(0x15181F), rgb(0x1F242D), rgb(0x2B313C), rgb(0x39404D), rgb(0x4B5463), rgb(0x606B7C)]
FACE = [rgb(0x4E5763), rgb(0x6F7986), rgb(0x95A0AD), rgb(0xBFC8D2), rgb(0xE6ECF2)]
STEEL = [rgb(0x464C56), rgb(0x666E7A), rgb(0x8C95A1), rgb(0xB9C1CB)]
WOOD = [rgb(0x24160D), rgb(0x332013), rgb(0x432B19), rgb(0x553720)]
LEATHER = [rgb(0x34200F), rgb(0x4D2F17), rgb(0x684020), rgb(0x83542B)]
RUNE = [rgb(0x1A5FC8), rgb(0x3F95FF), rgb(0x8FD0FF), rgb(0xE6F7FF)]

# head box in design space
HX0, HX1, HY0, HY1, HZ0, HZ1 = 3.7, 12.3, 13.9, 18.9, 5.7, 10.3


def elements():
    els = [
        # wrist strap
        El("loop_l", "strap", (6.9, -3.0, 7.8), (7.3, -0.8, 8.2)),
        El("loop_r", "strap", (8.7, -3.0, 7.8), (9.1, -0.8, 8.2)),
        El("loop_b", "strap", (6.9, -3.3, 7.8), (9.1, -2.9, 8.2)),
        # pommel
        El("pommel_spike", "steel", (7.55, -1.25, 7.55), (8.45, -0.85, 8.45)),
        El("pommel", "steel", (7.0, -0.9, 7.0), (9.0, 0.6, 9.0)),
        # handle
        El("handle", "wood", (7.35, 0.6, 7.35), (8.65, 13.0, 8.65)),
        El("grip", "leather", (7.2, 1.0, 7.2), (8.8, 8.4, 8.8)),
        El("band_lo", "steel", (7.05, 8.4, 7.05), (8.95, 9.0, 8.95)),
        El("band_hi", "steel", (7.1, 11.6, 7.1), (8.9, 12.1, 8.9)),
        El("collar", "steel", (6.8, 12.9, 6.8), (9.2, 13.9, 9.2)),
        # head
        El("head", "iron", (HX0, HY0, HZ0), (HX1, HY1, HZ1)),
        El("face_l", "face", (HX0 - 0.5, HY0 + 0.4, HZ0 + 0.4), (HX0, HY1 - 0.4, HZ1 - 0.4)),
        El("face_r", "face", (HX1, HY0 + 0.4, HZ0 + 0.4), (HX1 + 0.5, HY1 - 0.4, HZ1 - 0.4)),
        El("ridge_top", "steel", (HX0 + 1.3, HY1, HZ0 + 0.9), (HX1 - 1.3, HY1 + 0.4, HZ1 - 0.9)),
        El("ridge_bottom", "steel", (HX0 + 1.3, HY0 - 0.4, HZ0 + 0.9), (HX1 - 1.3, HY0, HZ1 - 0.9)),
        El("strap_l", "steel", (5.3, HY0 - 0.1, HZ0 - 0.1), (5.8, HY1 + 0.1, HZ1 + 0.1)),
        El("strap_r", "steel", (10.2, HY0 - 0.1, HZ0 - 0.1), (10.7, HY1 + 0.1, HZ1 + 0.1)),
        El("rivet", "steel", (7.55, HY1 + 0.4, 7.55), (8.45, HY1 + 0.75, 8.45)),
        # the runes on both flat sides (glow overlays, between the straps)
        El("runes_s", "rune", (5.8, HY0 + 0.3, HZ1 + 0.12), (10.2, HY1 - 0.3, HZ1 + 0.12), glow=12, faces=("south",)),
        El("runes_n", "rune", (5.8, HY0 + 0.3, HZ0 - 0.12), (10.2, HY1 - 0.3, HZ0 - 0.12), glow=12, faces=("north",)),
        El("runes_sl", "rune", (HX0 + 0.25, HY0 + 0.5, HZ1 + 0.12), (5.3, HY1 - 0.5, HZ1 + 0.12), glow=12, faces=("south",)),
        El("runes_sr", "rune", (10.7, HY0 + 0.5, HZ1 + 0.12), (HX1 - 0.25, HY1 - 0.5, HZ1 + 0.12), glow=12, faces=("south",)),
        El("runes_nl", "rune", (HX0 + 0.25, HY0 + 0.5, HZ0 - 0.12), (5.3, HY1 - 0.5, HZ0 - 0.12), glow=12, faces=("north",)),
        El("runes_nr", "rune", (10.7, HY0 + 0.5, HZ0 - 0.12), (HX1 - 0.25, HY1 - 0.5, HZ0 - 0.12), glow=12, faces=("north",)),
    ]
    return els


# A lightning bolt down the middle of the head (design x, y).
BOLT = [[(8.9, 18.25), (7.3, 16.45), (8.55, 16.45), (7.05, 14.5)]]


def rune_lit(x, y, name):
    """Is design point (x, y) on a glowing line of the rune overlays?"""
    if name in ("runes_s", "runes_n"):
        if path_dist((x, y), BOLT) < 0.28:
            return 2 if path_dist((x, y), BOLT) < 0.14 else 1
        return 0
    # the side panels: a short rune stave every half unit, like engraved writing
    cy = (y - HY0) % 1.25
    stave = 0.25 < cy < 1.0 and abs(x - (HX0 + 0.8 if x < 8 else HX1 - 0.8)) < 0.12
    tick = abs(cy - 0.62) < 0.1 and abs(x - (HX0 + 0.8 if x < 8 else HX1 - 0.8)) < 0.45
    return 1 if stave or tick else 0


def shader(c):
    p = design_point(c.p, TURN)
    m = c.mat
    g = grain(p, 7, PPU)
    if m == "iron":
        n = noise(p, 1.3, 3)
        k = 2 + (1 if n > 0.62 else 0) - (1 if n < 0.3 else 0) + (1 if g > 0.95 else 0)
        if c.side and c.edge == 0:
            k += 1  # bevelled edges catch the light
        if c.face == "up":
            k += 1
        return IRON[max(0, min(5, k))]
    if m == "face":
        r = math.hypot(c.u - 0.5, c.v - 0.5)
        k = 3 if r < 0.22 else 2 if r < 0.42 else 1
        if c.edge == 0:
            k = 0
        return FACE[k if g > 0.1 else max(0, k - 1)]
    if m == "steel":
        if c.side:
            k = 3 if c.j == 0 else 0 if c.j == c.h - 1 else (2 if g > 0.4 else 1)
            return STEEL[k]
        return STEEL[2]
    if m == "wood":
        # long grain lines along the handle
        n = noise((p[0] * 6, p[1] * 0.35, p[2] * 6), 1.0, 5)
        return WOOD[1 + min(2, int(n * 3.0))]
    if m == "leather":
        if not c.side:
            return LEATHER[1]
        # criss-cross wrap: two diagonal strap sets
        a = (c.u + {"south": 0, "east": 1, "north": 2, "west": 3}[c.face]) * 1.6
        s1 = (p[1] * 1.6 + a) % 1.0
        s2 = (p[1] * 1.6 - a) % 1.0
        if s1 < 0.18 or s2 < 0.18:
            return LEATHER[0]
        return LEATHER[3] if s1 < 0.4 else LEATHER[2]
    if m == "strap":
        return LEATHER[2] if (p[1] * 4) % 2 < 1.4 else LEATHER[1]
    if m == "rune":
        lit = rune_lit(p[0], p[1], c.el.name)
        if lit == 2:
            return RUNE[3]
        if lit == 1:
            return RUNE[2] if g > 0.3 else RUNE[1]
        return CLEAR
    raise ValueError(m)


def main():
    design = elements()
    els = place(design, TURN)
    atlas, uv, size = build(els, shader, PPU)
    display = hands("item/handheld_mace")
    display["gui"] = framed(els, (0, 0, 0), 15.5)
    display["fixed"] = framed(els, (0, 180, 0), 15.0)
    display["ground"] = framed(els, (0, 0, 0), 9.0, lift=2.0)
    model = write(NAME, els, atlas, uv, size, display)
    print(f"{NAME}: {len(els)} elements, atlas {size}x{size}")
    if len(sys.argv) > 1:
        preview(model, atlas, sys.argv[1], NAME)


if __name__ == "__main__":
    main()
