"""Lâmina do Abismo (v0.4.0): 3D item model and texture.

Rebuilds the old hand-made Blockbench greatsword in the same space (pommel at y 0, guard at
y 5-6.3, chisel tip at y 20.6, 6 units wide), so the display transforms and the animation rig
(tools/animations/rig.py ITEMS["abyss_blade"]) stay valid:

  pommel  a heavy iron pommel with a blood gem;
  grip    black leather crossed by a crimson cord;
  guard   a thick iron crossguard with down-curved quillons and a glowing blood gem;
  blade   a slab of hammered dark iron: raised central ridge, riveted ricasso, polished but chipped
          edges (the chips are real holes), and crimson veins climbing the ridge from the guard
          that glow in the dark (zero-thickness overlays with light_emission).

Run from the project root:  python tools/textures/abyss_blade.py [preview.png]
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from forge import CLEAR, El, bar, build, grain, mix, noise, old_display, path_dist, post, preview, rgb, write

NAME = "abyss_blade"
PPU = 4

IRON = [rgb(0x17181C), rgb(0x22242A), rgb(0x2E3037), rgb(0x3B3E46), rgb(0x4B4F58), rgb(0x5E626C)]
EDGE = [rgb(0x6C717B), rgb(0x8D939D), rgb(0xB3B8C1), rgb(0xD8DCE2), rgb(0xF2F4F7)]
LEATHER = [rgb(0x0E0B0B), rgb(0x1A1414), rgb(0x261D1C), rgb(0x332726)]
CORD = [rgb(0x4A0A0E), rgb(0x7A1218), rgb(0xA61E22)]
BLOOD = [rgb(0x5E0408), rgb(0x9B0B12), rgb(0xD8222A), rgb(0xFF6A5C)]
RUST = rgb(0x3A1A16)

ZB = (7.7, 8.3)       # blade flats
ZR = (7.56, 8.44)     # ridge
ZE = (7.86, 8.14)     # edges


def elements():
    els = [
        # pommel
        El("pommel_cap", "iron_dark", (7.45, -0.45, 7.45), (8.55, 0.05, 8.55)),
        El("pommel", "iron", (6.95, 0.0, 6.95), (9.05, 1.0, 9.05)),
        El("pommel_gem_s", "gem", (7.6, 0.2, 9.05), (8.4, 0.8, 9.2), glow=10, faces=("south", "east", "west", "up", "down")),
        El("pommel_gem_n", "gem", (7.6, 0.2, 6.8), (8.4, 0.8, 6.95), glow=10, faces=("north", "east", "west", "up", "down")),
        # grip
        El("grip", "leather", (7.55, 1.0, 7.55), (8.45, 5.0, 8.45)),
        El("grip_ring", "iron", (7.4, 4.55, 7.4), (8.6, 5.0, 8.6)),
        # guard
        El("guard", "iron", (6.55, 5.0, 7.3), (9.45, 6.35, 8.7)),
        El("guard_gem", "gem", (7.55, 5.25, 7.15), (8.45, 6.1, 8.85), glow=12),
        bar("quillon_l", "iron", (6.7, 5.75), (5.05, 5.45), 0.4, 0.4, 7.4, 8.6),
        post("quillon_l_tip", "iron_edge", (5.25, 5.5), (4.55, 4.35), 0.32, 7.5, 8.5),
        bar("quillon_r", "iron", (9.3, 5.75), (10.95, 5.45), 0.4, 0.4, 7.4, 8.6),
        post("quillon_r_tip", "iron_edge", (10.75, 5.5), (11.45, 4.35), 0.32, 7.5, 8.5),
        # blade
        El("ricasso", "ricasso", (6.05, 6.35, 7.62), (9.95, 8.2, 8.38)),
        El("blade", "blade", (5.6, 6.35, ZB[0]), (10.4, 18.45, ZB[1])),
        El("ridge", "ridge", (7.35, 6.35, ZR[0]), (8.65, 17.7, ZR[1])),
        El("edge_l", "edge", (5.0, 6.75, ZE[0]), (5.6, 18.45, ZE[1])),
        El("edge_r", "edge", (10.4, 6.75, ZE[0]), (11.0, 18.45, ZE[1])),
        El("edge_heel_l", "edge", (5.2, 6.35, ZE[0]), (5.6, 6.75, ZE[1])),
        El("edge_heel_r", "edge", (10.4, 6.35, ZE[0]), (10.8, 6.75, ZE[1])),
        # chisel tip
        bar("tip_l", "blade", (5.6, 18.4), (8.0, 20.15), 1.7, 0.0, *ZB),
        bar("tip_r", "blade", (8.0, 20.15), (10.4, 18.4), 1.7, 0.0, *ZB),
        bar("tip_edge_l", "edge", (5.0, 18.4), (8.0, 20.6), 0.6, 0.02, *ZE),
        bar("tip_edge_r", "edge", (8.0, 20.6), (11.0, 18.4), 0.6, 0.02, *ZE),
        El("ridge_tip", "ridge", (7.6, 17.3, ZR[0] + 0.04), (8.4, 18.1, ZR[1] - 0.04), rot=("z", 45, (8.0, 17.7, 8.0))),
        # glowing veins (both faces)
        El("veins_s", "veins", (5.6, 6.35, ZR[1] + 0.02), (10.4, 18.0, ZR[1] + 0.02), glow=10, faces=("south",)),
        El("veins_n", "veins", (5.6, 6.35, ZR[0] - 0.02), (10.4, 18.0, ZR[0] - 0.02), glow=10, faces=("north",)),
    ]
    return els


# crimson veins climbing from the guard, mostly along the ridge (model x, y)
VEINS = [
    [(8.0, 6.35), (7.9, 7.6), (8.15, 8.9), (7.95, 10.3), (8.1, 11.8), (7.85, 13.0), (8.05, 14.1)],
    [(7.9, 7.6), (7.45, 8.3), (7.0, 8.6), (6.6, 9.4)],
    [(8.15, 8.9), (8.6, 9.6), (9.1, 9.9), (9.4, 10.8)],
    [(7.95, 10.3), (7.5, 11.0), (7.1, 11.3)],
    [(8.1, 11.8), (8.5, 12.4)],
    [(6.6, 9.4), (6.3, 9.9)],
]
# chips knocked out of the edges: (side, y, depth in units, half height)
CHIPS = [("l", 9.3, 0.45, 0.3), ("l", 13.7, 0.35, 0.22), ("l", 16.2, 0.5, 0.25),
         ("r", 7.9, 0.3, 0.22), ("r", 11.6, 0.5, 0.32), ("r", 15.1, 0.3, 0.2)]


def chipped(p):
    for side, y, depth, hh in CHIPS:
        if abs(p[1] - y) <= hh - abs(p[1] - y) * 0.2:
            if side == "l" and p[0] < 5.0 + depth * (1 - abs(p[1] - y) / hh):
                return True
            if side == "r" and p[0] > 11.0 - depth * (1 - abs(p[1] - y) / hh):
                return True
    return False


def hammered(p, g, base=2):
    n = noise(p, 0.9, 5)
    k = base + (1 if n > 0.62 else 0) - (1 if n < 0.3 else 0)
    if g > 0.94:
        k += 1
    elif g < 0.05:
        k -= 1
    return IRON[max(0, min(5, k))]


def scratch(p):
    """Thin diagonal scratches across the flat."""
    for x0, y0, L in ((6.2, 9.0, 2.2), (8.9, 12.2, 1.6), (6.0, 15.0, 1.4), (9.0, 16.4, 1.1)):
        t = (p[0] - x0)
        if 0 <= t <= L and abs((p[1] - y0) - t * 0.55) < 0.13:
            return True
    return False


def shader(c):
    p, m = c.p, c.mat
    g = grain(p, 3, PPU)
    flat = c.face in ("north", "south")
    if m in ("iron", "iron_dark", "iron_edge"):
        col = hammered(p, g, 1 if m == "iron_dark" else 3)
        if c.side and c.edge == 0 and c.h > 2:
            col = IRON[5] if c.j == 0 else IRON[1] if c.j == c.h - 1 else col
        if m == "iron_edge" and c.face in ("west", "east", "down"):
            col = EDGE[1]
        return col
    if m == "gem":
        d = c.u + c.v
        return BLOOD[3] if d < 0.6 else BLOOD[2] if d < 1.1 else BLOOD[1] if d < 1.6 else BLOOD[0]
    if m == "leather":
        if not c.side:
            return LEATHER[1]
        k = (p[1] * PPU + c.u * 3) % 3            # leather strap wound around
        cord = (p[1] * PPU - c.u * 4) % 6          # a crimson cord crossing it
        if cord < 1.0:
            return CORD[2] if c.u > 0.5 else CORD[1]
        return LEATHER[0] if k < 0.8 else LEATHER[3] if k < 1.6 else LEATHER[2]
    if m == "ricasso":
        col = hammered(p, g, 1)
        if flat and any(abs(p[0] - rx) < 0.26 and abs(p[1] - 7.25) < 0.26 for rx in (6.6, 9.4)):
            col = EDGE[2] if p[1] > 7.25 else EDGE[0]
        if flat and abs(p[1] - 8.1) < 0.12:
            col = IRON[0]
        return col
    if m == "blade":
        col = hammered(p, g, 2)
        if flat:
            if scratch(p):
                col = IRON[4]
            # old blood near the base and toward the edges
            r = noise(p, 1.4, 9)
            if r > 0.72 - max(0, 9.5 - p[1]) * 0.05:
                col = mix(col, RUST, 0.7)
            # bevel line where the flat meets the edge
            if p[0] < 5.85 or p[0] > 10.15:
                col = IRON[4]
        return col
    if m == "ridge":
        if c.face in ("east", "west"):
            return IRON[4]
        col = hammered(p, g, 3)
        if flat and (abs(p[0] - 7.45) < 0.12):
            col = IRON[5]
        if flat and (abs(p[0] - 8.55) < 0.12):
            col = IRON[1]
        return col
    if m == "edge":
        if chipped(p):
            return CLEAR
        if flat:
            # brightest at the very edge
            out = (5.0 - p[0]) if p[0] < 8 else (p[0] - 11.0)
            if c.el.name.startswith("tip_edge"):
                k = 3 if c.v < 0.5 else 2
            else:
                k = 4 if abs(out) < 0.2 else 3 if abs(out) < 0.4 else 2
            if g < 0.08:
                k -= 1
            return EDGE[k]
        return EDGE[4] if c.face in ("east", "west", "up") else EDGE[2]
    if m == "veins":
        d = path_dist(p, VEINS)
        thick = 0.2 if p[1] < 11 else 0.14
        if d < thick:
            return BLOOD[3] if d < thick * 0.4 and p[1] < 9 else BLOOD[2]
        return CLEAR
    raise ValueError(m)


def main():
    els = elements()
    atlas, uv, size = build(els, shader, PPU)
    model = write(NAME, els, atlas, uv, size, old_display(NAME))
    print(f"{NAME}: {len(els)} elements, atlas {size}x{size}")
    if len(sys.argv) > 1:
        preview(model, atlas, sys.argv[1], NAME)


if __name__ == "__main__":
    main()
