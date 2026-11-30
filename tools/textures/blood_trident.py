"""Tridente de Sangue (v0.4.0): 3D item model and texture.

Rebuilds the old hand-made Blockbench trident in the same space (butt at y 0, shaft on the Y axis
at x/z 8, prong tips at y ~27-30), so the held, throwing (blood_trident_throwing.json, a child of
this model) and thrown (BloodTridentRenderer) transforms stay valid:

  butt    a gold ferrule and a blood-iron spike;
  shaft   blood-iron with a gold spiral inlay, a red leather grip between two gold rings;
  head    a gold collar with a glowing blood gem; two barbed side prongs curving out and up; a
          serrated centre blade with a blood channel that glows in the dark.

Run from the project root:  python tools/textures/blood_trident.py [preview.png]
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from forge import CLEAR, El, bar, build, grain, mix, noise, old_display, post, preview, rgb, write

NAME = "blood_trident"
PPU = 4

IRON = [rgb(0x12070A), rgb(0x1E0B0F), rgb(0x2B1015), rgb(0x3B161C), rgb(0x4E1D24), rgb(0x642630)]
EDGE = [rgb(0x7E141C), rgb(0xA81E26), rgb(0xD23A3A), rgb(0xF07A6E), rgb(0xFFC2B2)]
GOLD = [rgb(0x4A2C0C), rgb(0x7A4E16), rgb(0xAE7A26), rgb(0xDDAA42), rgb(0xFFDC7A)]
LEATHER = [rgb(0x2A0608), rgb(0x45090E), rgb(0x620E14), rgb(0x80161B)]
BLOOD = [rgb(0x6A0308), rgb(0xA00A12), rgb(0xDE1F26), rgb(0xFF6B5E)]

Z = (7.55, 8.45)


def side_prong(sign):
    """Points of a side prong for sign -1 (left, -X) or +1 (right)."""
    pts = [(7.3, 19.7), (5.7, 20.35), (4.75, 21.5), (4.45, 23.4), (4.55, 25.4), (4.4, 27.6)]
    return [(8 + (x - 8) * -sign, y) for x, y in pts]


def elements():
    els = [
        El("butt_spike", "iron", (7.82, -0.9, 7.82), (8.18, 0.0, 8.18)),
        El("butt", "gold", (7.62, 0.0, 7.62), (8.38, 0.9, 8.38)),
        El("butt_ring", "gold", (7.45, 0.9, 7.45), (8.55, 1.45, 8.55)),
        El("shaft", "shaft", (7.64, 1.45, 7.64), (8.36, 18.6, 8.36)),
        El("grip", "leather", (7.53, 8.1, 7.53), (8.47, 12.6, 8.47)),
        El("ring_lo", "gold", (7.45, 7.75, 7.45), (8.55, 8.15, 8.55)),
        El("ring_hi", "gold", (7.45, 12.55, 7.45), (8.55, 12.95, 8.55)),
        El("ring_top", "gold", (7.48, 17.6, 7.48), (8.52, 18.0, 8.52)),
        # head
        El("collar", "gold", (7.15, 18.4, 7.3), (8.85, 20.1, 8.7)),
        El("collar_cap", "iron", (7.4, 20.1, 7.45), (8.6, 20.5, 8.55)),
        El("gem", "gem", (7.6, 18.85, 7.15), (8.4, 19.65, 8.85), glow=12),
        # centre blade
        El("prong", "iron", (7.3, 20.3, 7.7), (8.7, 27.4, 8.3)),
        El("prong_core", "iron", (7.7, 20.3, 7.6), (8.3, 27.8, 8.4)),
        bar("prong_tip_l", "edge", (7.3, 27.35), (8.0, 30.1), 0.0, 0.55, 7.78, 8.22),
        bar("prong_tip_r", "edge", (8.0, 30.1), (8.7, 27.35), 0.0, 0.55, 7.78, 8.22),
        El("channel_s", "channel", (7.8, 20.3, 8.42), (8.2, 28.6, 8.42), glow=12, faces=("south",)),
        El("channel_n", "channel", (7.8, 20.3, 7.58), (8.2, 28.6, 7.58), glow=12, faces=("north",)),
    ]
    # serrations: little diamonds on alternating sides of the centre blade
    for k, y in enumerate((21.3, 22.5, 23.7, 24.9, 26.1)):
        x = 7.3 if k % 2 == 0 else 8.7
        els.append(El(f"serration_{k}", "edge", (x - 0.4, y - 0.4, 7.8), (x + 0.4, y + 0.4, 8.2), rot=("z", 45, (x, y, 8))))
    # side prongs, tapering
    for sign, nm in ((-1, "l"), (1, "r")):
        pts = side_prong(sign)
        halves = (0.55, 0.5, 0.45, 0.4, 0.33)
        for k, (a, b) in enumerate(zip(pts, pts[1:])):
            mat = "edge" if k == len(pts) - 2 else "iron"
            els.append(post(f"prong_{nm}_{k}", mat, a, b, halves[k], Z[0] + 0.05 * k, Z[1] - 0.05 * k))
        tip = pts[-1]
        els.append(post(f"prong_{nm}_tip", "edge", tip, (tip[0] + 0.15 * -sign, tip[1] + 1.0), 0.18, 7.85, 8.15))
        # barb pointing out and down
        bx, by = pts[4]
        els.append(post(f"barb_{nm}", "edge", (bx, by - 0.2), (bx + 1.15 * sign, by - 1.25), 0.22, 7.8, 8.2))
    return els


def shader(c):
    p, m = c.p, c.mat
    g = grain(p, 13, PPU)
    flat = c.face in ("north", "south")
    if m == "iron":
        n = noise(p, 1.0, 2)
        k = 2 + (1 if n > 0.6 else 0) - (1 if n < 0.32 else 0) + (1 if g > 0.93 else 0)
        if c.side and c.j == 0 and c.h > 2:
            k += 2
        # the prongs redden toward their tips
        if p[1] > 23.5 and c.el.name.startswith("prong_"):
            return mix(IRON[min(5, k + 1)], EDGE[1], (p[1] - 23.5) / 4)
        return IRON[max(0, min(5, k))]
    if m == "shaft":
        if not c.side:
            return IRON[3]
        # a gold spiral inlay winding up the shaft
        a = (c.u + {"south": 0, "east": 1, "north": 2, "west": 3}[c.face]) / 4
        k = (p[1] * 0.55 - a) % 1.0
        if k < 0.1:
            return GOLD[3] if k < 0.05 else GOLD[2]
        n = noise((p[0] * 4, p[1] * 0.5, p[2] * 4), 1.0, 4)
        return IRON[2 + int(n * 2.5)] if g > 0.1 else IRON[1]
    if m == "leather":
        if not c.side:
            return LEATHER[1]
        k = (p[1] * PPU + c.u * 3) % 3
        return LEATHER[0] if k < 0.8 else LEATHER[3] if k < 1.5 else LEATHER[2]
    if m == "gold":
        if c.side:
            k = 4 if c.j == 0 else 1 if c.j == c.h - 1 else (3 if g > 0.45 else 2)
            if c.el.name == "collar" and flat and c.edge == 1:
                k = 1
            return GOLD[k]
        return GOLD[2]
    if m == "gem":
        d = c.u + c.v
        return BLOOD[3] if d < 0.6 else BLOOD[2] if d < 1.1 else BLOOD[1] if d < 1.6 else BLOOD[0]
    if m == "edge":
        if flat:
            k = 3 if c.u < 0.5 else 2
            if c.j == 0:
                k = 4
            return EDGE[k if g > 0.08 else k - 1]
        return EDGE[3] if c.face in ("up", "east") else EDGE[1]
    if m == "channel":
        # a thin blood line with drops gathering in it
        y = p[1]
        if abs(p[0] - 8.0) < 0.13:
            return BLOOD[2] if (y * 1.7) % 1.0 > 0.25 else BLOOD[3]
        drop = math.fmod(y + 0.3, 2.3) < 0.55 and y < 26.5
        if drop and abs(p[0] - 8.0) < 0.2:
            return BLOOD[1]
        return CLEAR
    raise ValueError(m)


def main():
    els = elements()
    atlas, uv, size = build(els, shader, PPU)
    old = old_display(NAME)
    model = write(NAME, els, atlas, uv, size, old, item_def=False)
    print(f"{NAME}: {len(els)} elements, atlas {size}x{size}")
    if len(sys.argv) > 1:
        preview(model, atlas, sys.argv[1], NAME)


if __name__ == "__main__":
    main()
