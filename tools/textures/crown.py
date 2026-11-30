"""Coroa (v0.4.0): 3D item model and texture.

Rebuilds the old hand-made Blockbench crown in the same space (a 12x12 ring from x/z 2 to 14,
standing on y 0), so the head display (translation 12, scale 1.3) stays valid. Each of the four
sides is the same piece turned around the centre:

  band     a gold band between a beaded lower rim and a narrow upper rim, engraved with a vine, a
           big gem in the middle (ruby, sapphire, emerald, amethyst: one per side) and two small
           ones, the inside lined with crimson velvet;
  points   a fleur in the middle (stem, two leaves curling out, a lozenge and a pearl on top), two
           small spikes with pearls, and a taller post with a gold ball at the corner.

Run from the project root:  python tools/textures/crown.py [preview.png]
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from forge import El, build, grain, mix, noise, old_display, post, preview, rgb, write

NAME = "crown"
PPU = 4

GOLD = [rgb(0x5C3A0A), rgb(0x8A5A12), rgb(0xB8821E), rgb(0xE0AE34), rgb(0xF6D45E), rgb(0xFFF0A8)]
VELVET = [rgb(0x3A0610), rgb(0x520A18), rgb(0x6C1020)]
PEARL = [rgb(0xB9B2C2), rgb(0xDCD6E2), rgb(0xF6F2FA), rgb(0xFFFFFF)]
GEMS = {
    "ruby": [rgb(0x5A0410), rgb(0x9E0C22), rgb(0xE0263C), rgb(0xFF8A96)],
    "sapphire": [rgb(0x0A1A5A), rgb(0x1736A8), rgb(0x3A6CF0), rgb(0x9EC4FF)],
    "emerald": [rgb(0x064A22), rgb(0x0C8A3E), rgb(0x1FCB62), rgb(0x9CF7BE)],
    "amethyst": [rgb(0x34105A), rgb(0x5E22A0), rgb(0x9A52E6), rgb(0xD6B2FF)],
}
SIDES = [("north", "ruby", "sapphire"), ("east", "sapphire", "emerald"),
         ("south", "emerald", "amethyst"), ("west", "amethyst", "ruby")]


def turn(p, k):
    """Model point turned k quarter turns around the crown's vertical axis (x, z = 8, 8)."""
    x, y, z = p
    for _ in range(k):
        x, z = 16 - z, x
    return (x, y, z)


FACE_TURN = {"north": "east", "east": "south", "south": "west", "west": "north", "up": "up", "down": "down"}


def turned(el, k):
    """A copy of a north-side element turned k quarter turns (Z rotations become X rotations)."""
    a, b = turn(el.f, k), turn(el.t, k)
    f = tuple(min(a[i], b[i]) for i in range(3))
    t = tuple(max(a[i], b[i]) for i in range(3))
    faces = el.faces
    for _ in range(k):
        faces = tuple(FACE_TURN[x] for x in faces)
    rot = None
    if el.rot:
        axis, ang, o = el.rot
        axis2 = "x" if (axis == "z" and k % 2) else axis
        # pick the sign whose corners land where the turned original corners are
        want = sorted(tuple(round(v, 3) for v in turn(el.world(q), k)) for q in _box(el.f, el.t))
        for sign in (1, -1):
            cand = El("", el.mat, f, t, rot=(axis2, ang * sign, turn(o, k)))
            got = sorted(tuple(round(v, 3) for v in cand.world(q)) for q in _box(f, t))
            if got == want:
                rot = (axis2, ang * sign, turn(o, k))
                break
        assert rot, el.name
    return El(f"{el.name}_{k}", el.mat, f, t, rot=rot, glow=el.glow, faces=faces, **el.data)


def _box(f, t):
    return [(x, y, z) for x in (f[0], t[0]) for y in (f[1], t[1]) for z in (f[2], t[2])]


def north_side(gem, small):
    """The north side (outer face at z 2), x 2..14."""
    els = [
        El("band", "band", (2.0, 0.9, 2.0), (14.0, 3.6, 3.0)),
        El("rim_lo", "rim", (1.55, 0.0, 1.55), (14.45, 0.95, 3.0)),
        El("rim_hi", "rim_hi", (1.75, 3.6, 1.75), (14.25, 4.15, 2.95)),
        # centre fleur
        El("stem", "gold", (7.35, 4.15, 2.15), (8.65, 7.1, 2.85)),
        post("leaf_l", "gold", (7.5, 4.5), (6.15, 6.25), 0.38, 2.25, 2.75),
        post("leaf_l_tip", "gold_hi", (6.25, 6.1), (6.45, 7.0), 0.28, 2.3, 2.7),
        post("leaf_r", "gold", (8.5, 4.5), (9.85, 6.25), 0.38, 2.25, 2.75),
        post("leaf_r_tip", "gold_hi", (9.75, 6.1), (9.55, 7.0), 0.28, 2.3, 2.7),
        El("lozenge", "gold_hi", (7.4, 7.05, 2.2), (8.6, 8.25, 2.8), rot=("z", 45, (8.0, 7.65, 2.5))),
        El("pearl", "pearl", (7.65, 8.35, 2.15), (8.35, 9.05, 2.85)),
        # small spikes with pearls
        El("spike_l", "gold", (4.3, 4.15, 2.2), (5.0, 6.1, 2.8)),
        El("spike_l_top", "gold_hi", (4.45, 6.1, 2.3), (4.85, 6.6, 2.7)),
        El("pearl_l", "pearl", (4.3, 6.6, 2.15), (5.0, 7.3, 2.85)),
        El("spike_r", "gold", (11.0, 4.15, 2.2), (11.7, 6.1, 2.8)),
        El("spike_r_top", "gold_hi", (11.15, 6.1, 2.3), (11.55, 6.6, 2.7)),
        El("pearl_r", "pearl", (11.0, 6.6, 2.15), (11.7, 7.3, 2.85)),
        # corner post (the side's left corner; the other one belongs to the next side)
        El("corner", "gold", (1.9, 4.15, 1.9), (3.1, 7.3, 3.1)),
        El("corner_ball", "gold_hi", (1.75, 7.3, 1.75), (3.25, 8.4, 3.25)),
        El("corner_tip", "gold_hi", (2.25, 8.4, 2.25), (2.75, 9.2, 2.75)),
        # gems set in the band
        El("gem", "gem", (7.15, 1.3, 1.72), (8.85, 3.2, 2.0), glow=6, faces=("north", "east", "west", "up", "down"), gem=gem),
        El("gem_l", "gem", (4.2, 1.75, 1.8), (5.1, 2.75, 2.0), glow=4, faces=("north", "east", "west", "up", "down"), gem=small),
        El("gem_r", "gem", (10.9, 1.75, 1.8), (11.8, 2.75, 2.0), glow=4, faces=("north", "east", "west", "up", "down"), gem=small),
    ]
    return els


def elements():
    out = []
    for k, (_, gem, small) in enumerate(SIDES):
        out += [turned(e, k) for e in north_side(gem, small)]
    return out


def inward(c):
    """True for faces looking into the crown."""
    n, p = c.n, c.p
    return n[0] * (8 - p[0]) + n[2] * (8 - p[2]) > 0.3 and abs(n[1]) < 0.5


def along(c):
    """Position along the side (0..12) and which side it is, from the face's outer direction."""
    p = c.p
    return p[0] - 2 if abs(c.n[2]) > 0.5 else p[2] - 2


def shader(c):
    p, m = c.p, c.mat
    g = grain(p, 21, PPU)
    if m in ("band", "rim", "rim_hi") and inward(c):
        return VELVET[1 if g > 0.3 else 0] if m == "band" else GOLD[1]
    if m == "band":
        if c.face in ("up", "down"):
            return GOLD[1]
        y = p[1]
        a = along(c)
        col = GOLD[3] if g > 0.15 else GOLD[2]
        if y > 3.35:
            col = GOLD[4]
        # engraved vine between the gems
        vine = 2.25 + 0.55 * math.sin(a * 2.2)
        if abs(y - vine) < 0.14 and not (4.0 < a < 8.0 + 2.2 and 4.8 < a < 7.4):
            col = GOLD[1]
        # gem settings: a darker bezel around each gem
        for gx, gy, hw, hh in ((6.0, 2.25, 1.05, 1.15), (2.65, 2.25, 0.65, 0.7), (9.35, 2.25, 0.65, 0.7)):
            if abs(a - gx) < hw and abs(y - gy) < hh:
                col = GOLD[1] if (abs(a - gx) > hw - 0.3 or abs(y - gy) > hh - 0.3) else GOLD[2]
        return col
    if m == "rim":
        if c.side:
            # beading: alternating bright beads
            a = along(c)
            bead = (a * 2.0) % 1.0
            if 0.2 < p[1] < 0.75:
                return GOLD[5] if bead < 0.35 else GOLD[3] if bead < 0.6 else GOLD[1]
            return GOLD[2]
        return GOLD[3]
    if m == "rim_hi":
        return GOLD[4] if c.face == "up" or c.j == 0 else GOLD[2]
    if m == "gold":
        if c.side:
            if c.j == 0:
                return GOLD[5]
            n = noise(p, 0.7, 8)
            return GOLD[4] if n > 0.6 else GOLD[3] if n > 0.25 else GOLD[2]
        return GOLD[4] if c.face == "up" else GOLD[1]
    if m == "gold_hi":
        d = c.u + c.v
        return GOLD[5] if d < 0.55 else GOLD[4] if d < 1.2 else GOLD[3]
    if m == "pearl":
        d = math.hypot(c.u - 0.35, c.v - 0.35)
        return PEARL[3] if d < 0.2 else PEARL[2] if d < 0.45 else PEARL[1] if d < 0.7 else PEARL[0]
    if m == "gem":
        pal = GEMS[c.data["gem"]]
        if c.face in ("east", "west", "up", "down"):
            return pal[1]
        # cut gem: bright facet top-left, a sparkle, deep bottom-right
        d = c.u + c.v
        if c.i == 1 and c.j == 1:
            return rgb(0xFFFFFF)
        return pal[3] if d < 0.55 else pal[2] if d < 1.05 else pal[1] if d < 1.55 else pal[0]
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
