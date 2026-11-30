"""Besta Sônica (v0.4.0): 3D item models (every crossbow state) and one shared texture.

Designed standing up (diag.py: stock along Y, the bow on top, the top of the crossbow toward +Z),
then turned onto the vanilla crossbow sprite's diagonal (bow at the top left), so it is held and
loaded exactly like the vanilla crossbow (its display and its item definition with the pull and
charge states):

  stock    deepslate-dark sculk wood, a bone-white rail on top with a glowing cyan groove, a grip
           and trigger underneath, a wide butt;
  emitter  at the front, a sculk-catalyst-like block whose mouth glows cyan (the sonic wave comes
           out of it);
  limbs    curved, teal with glowing sculk spots, bone tips;
  string   glowing cyan, straight at rest and drawn back into a V while loading;
  ammo     an arrow or a firework rocket lying on the rail when charged.

  sonic_crossbow            at rest
  sonic_crossbow_pulling_N  loading, N = 0..2
  sonic_crossbow_arrow      charged with an arrow
  sonic_crossbow_firework   charged with a firework

Run from the project root:  python tools/textures/sonic_crossbow.py [preview.png]
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from forge import ASSETS, CLEAR, El, bar, build, grain, model_json, noise, preview, rgb, write_json  # noqa: E402
from diag import design_point, framed, hands, place  # noqa: E402

NAME = "sonic_crossbow"
PPU = 4
TURN = 45.0  # design +Y (the bow) -> the sprite's top left

STOCK = [rgb(0x08151A), rgb(0x0D2128), rgb(0x132D36), rgb(0x1B3C47)]
BONE = [rgb(0x7E7A6C), rgb(0xA8A391), rgb(0xCBC6B2), rgb(0xE6E2CF)]
DEEPSLATE = [rgb(0x24242A), rgb(0x33333B), rgb(0x45454E), rgb(0x585862)]
LIMB = [rgb(0x0C262C), rgb(0x123740), rgb(0x1A4A55), rgb(0x24606C)]
GLOW = [rgb(0x0B6A74), rgb(0x1CB2BD), rgb(0x6CEFEF), rgb(0xD8FFFF)]
METAL = [rgb(0x3A424C), rgb(0x56606C), rgb(0x78838F), rgb(0xA3AEBA)]
ARROW = [rgb(0x5A3D22), rgb(0x7A5532), rgb(0x9A6E42)]
FLETCH = [rgb(0xC9C9C9), rgb(0xEDEDED)]
FIREWORK = [rgb(0x7A1A1E), rgb(0xA8262B), rgb(0xD23C3C), rgb(0xE8DCC0)]

LIMB_PTS = [(9.3, 13.2), (11.6, 12.85), (13.6, 12.05), (14.85, 10.85)]
TIP_R = (15.1, 10.55)
TIP_L = (16 - TIP_R[0], TIP_R[1])
STRING_Z = (8.85, 9.05)
NUT_Y = {"rest": None, "pulling_0": 9.4, "pulling_1": 7.7, "pulling_2": 6.2, "arrow": 6.2, "firework": 6.2}


def common():
    els = [
        # stock
        El("butt", "stock", (6.6, -2.8, 6.9), (9.4, 0.4, 9.0)),
        El("butt_plate", "deepslate", (6.5, -3.15, 6.8), (9.5, -2.8, 9.1)),
        El("stock", "stock", (7.1, 0.4, 7.0), (8.9, 13.0, 8.85)),
        El("rail", "bone", (7.45, 3.8, 8.85), (8.55, 14.4, 9.25)),
        El("groove", "groove", (7.82, 4.0, 9.26), (8.18, 14.2, 9.26), glow=11, faces=("south",)),
        El("grip", "deepslate", (7.35, 1.3, 5.9), (8.65, 4.0, 7.0)),
        El("trigger", "metal", (7.8, 4.3, 6.35), (8.2, 5.3, 7.0)),
        El("nut", "metal", (7.3, 5.6, 8.85), (8.7, 6.3, 9.4)),
        # the sonic emitter at the front
        El("emitter", "deepslate", (6.55, 13.0, 6.75), (9.45, 15.1, 9.55)),
        El("emitter_rim", "bone", (6.75, 15.1, 6.95), (9.25, 15.45, 9.35)),
        El("mouth", "mouth", (7.15, 15.46, 7.35), (8.85, 15.46, 8.95), glow=15, faces=("up",)),
        El("emitter_eye_s", "eye", (7.4, 13.5, 9.56), (8.6, 14.6, 9.56), glow=13, faces=("south",)),
    ]
    # limbs: a curve on each side, then a bone tip
    for sign, nm in ((1, "r"), (-1, "l")):
        pts = [(8 + (x - 8) * sign, y) for x, y in LIMB_PTS]
        widths = (0.55, 0.5, 0.42)
        for k, (a, b) in enumerate(zip(pts, pts[1:])):
            p0, p1 = (a, b) if sign > 0 else (b, a)
            els.append(bar(f"limb_{nm}{k}", "limb", p0, p1, widths[k], widths[k], 7.55, 9.05 if k == 2 else 8.95))
        tip = TIP_R if sign > 0 else TIP_L
        els.append(El(f"tip_{nm}", "bone", (tip[0] - 0.35, tip[1] - 0.45, 7.6), (tip[0] + 0.35, tip[1] + 0.45, 9.1)))
    return els


def string(state):
    nut = NUT_Y[state]
    if nut is None:
        return [bar(f"string_{state}", "string", TIP_L, TIP_R, 0.12, 0.12, *STRING_Z, glow=11)]
    return [bar(f"string_{state}_l", "string", TIP_L, (8.0, nut), 0.12, 0.12, *STRING_Z, glow=11),
            bar(f"string_{state}_r", "string", (8.0, nut), TIP_R, 0.12, 0.12, *STRING_Z, glow=11)]


def ammo(state):
    if state == "arrow":
        return [El("arrow_shaft", "arrow", (7.86, 6.3, 9.3), (8.14, 14.6, 9.58)),
                El("arrow_head", "metal", (7.6, 14.6, 9.25), (8.4, 15.8, 9.63)),
                El("arrow_fletch", "fletch", (7.45, 6.3, 9.32), (8.55, 7.7, 9.56))]
    if state == "firework":
        return [El("rocket", "firework", (7.35, 6.4, 9.28), (8.65, 11.8, 10.58)),
                El("rocket_cone", "firework", (7.6, 11.8, 9.53), (8.4, 12.6, 10.33)),
                El("rocket_fuse", "arrow", (7.9, 5.7, 9.85), (8.1, 6.4, 10.05))]
    return []


STATES = ("rest", "pulling_0", "pulling_1", "pulling_2", "arrow", "firework")


def shader(c):
    p = design_point(c.p, TURN)
    m = c.mat
    g = grain(p, 21, PPU)
    if m == "stock":
        n = noise((p[0] * 3, p[1] * 0.7, p[2] * 3), 1.0, 2)
        k = 1 + int(n * 2.4)
        if c.side and c.edge == 0:
            k += 1
        # sculk veins creeping along the stock
        if c.side and abs(math.sin(p[1] * 1.7 + p[0] * 2.0)) < 0.12 and g > 0.3:
            return GLOW[0]
        return STOCK[max(0, min(3, k))] if g > 0.06 else STOCK[0]
    if m == "deepslate":
        k = 1 + (1 if g > 0.55 else 0) + (1 if c.face == "up" else 0)
        if c.side and c.edge == 0:
            k = 3
        return DEEPSLATE[min(3, k)]
    if m == "bone":
        k = 2 + (1 if g > 0.7 else 0) - (1 if g < 0.15 else 0)
        if c.side and c.j == c.h - 1:
            k = 0
        if c.el.name == "rail":
            k -= 1  # the long rail stays a little darker, so it doesn't outshine the rest
        return BONE[max(0, min(3, k))]
    if m == "groove":
        return GLOW[3] if abs(p[0] - 8.0) < 0.06 else GLOW[2] if (p[1] * 2) % 1.0 > 0.25 else GLOW[1]
    if m == "mouth":
        r = math.hypot(c.u - 0.5, c.v - 0.5)
        return GLOW[3] if r < 0.15 else GLOW[2] if r < 0.3 else GLOW[1] if r < 0.42 else GLOW[0]
    if m == "eye":
        r = math.hypot(c.u - 0.5, c.v - 0.5)
        return GLOW[3] if r < 0.12 else GLOW[1] if r < 0.32 else CLEAR
    if m == "limb":
        n = noise(p, 0.7, 4)
        if n > 0.72 and c.face in ("north", "south"):
            return GLOW[2] if n > 0.82 else GLOW[1]  # glowing sculk spots
        k = 1 + (1 if n > 0.45 else 0) + (1 if c.face == "up" else 0)
        return LIMB[min(3, k)]
    if m == "string":
        return GLOW[2] if g > 0.25 else GLOW[3]
    if m == "metal":
        k = 3 if c.j == 0 and c.side else 2 if g > 0.4 else 1
        return METAL[k]
    if m == "arrow":
        return ARROW[1] if g > 0.3 else ARROW[0]
    if m == "fletch":
        return FLETCH[1] if (p[1] * 4) % 1.0 > 0.4 else FLETCH[0]
    if m == "firework":
        if c.el.name == "rocket" and c.side and (p[1] * 1.5) % 1.0 < 0.18:
            return FIREWORK[3]
        return FIREWORK[2] if g > 0.6 else FIREWORK[1]
    raise ValueError(m)


def model_name(state):
    return NAME if state == "rest" else f"{NAME}_{state}"


def main():
    base = common()
    union = list(base)
    owner = {}  # element index -> the state it belongs to (None: every state)
    for i in range(len(base)):
        owner[i] = None
    for state in STATES:
        for el in string(state) + ammo(state):
            owner[len(union)] = state
            union.append(el)
    placed = place(union, TURN)
    atlas, uv, size = build(placed, shader, PPU)
    atlas.save(os.path.join(ASSETS, "textures", "item", NAME + ".png"))

    display = hands("item/crossbow")
    for state in STATES:
        keep = [i for i in range(len(placed)) if owner[i] in (None, state)]
        els = [placed[i] for i in keep]
        sub_uv = {(keep.index(ei), face): r for (ei, face), r in uv.items() if ei in keep}
        d = dict(display)
        d["gui"] = framed(els, (0, 0, 0), 15.5)
        d["fixed"] = framed(els, (0, 180, 0), 15.0)
        d["ground"] = framed(els, (0, 0, 0), 9.0, lift=2.0)
        model = model_json(els, sub_uv, size, NAME, d)
        write_json(os.path.join(ASSETS, "models", "item", model_name(state) + ".json"), model)
        if len(sys.argv) > 1 and state in ("rest", "pulling_2", "arrow", "firework"):
            root, ext = os.path.splitext(sys.argv[1])
            preview(model, atlas, f"{root}_{state}{ext}", model_name(state))
    # the old 2D sprites, one per state
    for state in ("standby", "pulling_0", "pulling_1", "pulling_2", "arrow", "firework"):
        stale = os.path.join(ASSETS, "textures", "item", f"{NAME}_{state}.png")
        if os.path.exists(stale):
            os.remove(stale)
    print(f"{NAME}: {len(union)} elements in all, atlas {size}x{size}")


if __name__ == "__main__":
    main()
