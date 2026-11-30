"""Alabarda do Dragão (v0.4.0): 3D item models and texture.

Designed standing up (diag.py), then turned onto the vanilla spear sprites' diagonals, so it is held
and shown exactly like the spear:

  dragon_halberd          inventory, ground and item frame (point to the top right, like
                          netherite_spear.png);
  dragon_halberd_in_hand  in the hands (point to the top left, like netherite_spear_in_hand.png,
                          with the vanilla spear_in_hand display);
  both share one texture.

  butt    a black dragon claw clutching the end of the shaft;
  shaft   obsidian-dark wood with a magenta spiral inlay, a purple leather grip, purpur rings;
  collar  purpur with the Dragon Egg set in it on both sides (glows in the dark);
  head    a long dragonsteel spear point with a glowing magenta fuller, a crescent axe blade on one
          side (polished magenta edge) and a curved dragon horn on the other.

Run from the project root:  python tools/textures/dragon_halberd.py [preview.png]
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from forge import CLEAR, El, bar, build, grain, model_json, noise, post, preview, rgb, write_json, ASSETS  # noqa: E402
from diag import design_point, framed, hands, place  # noqa: E402

NAME = "dragon_halberd"
PPU = 4
GUI_TURN = -45.0   # design +Y -> top right (inventory sprite)
HAND_TURN = 45.0   # design +Y -> top left (in-hand sprite)

SHAFT = [rgb(0x0C0712), rgb(0x160D20), rgb(0x22142F), rgb(0x2F1C40)]
INLAY = [rgb(0xA42BD0), rgb(0xD45CF2)]
PURPUR = [rgb(0x4F3260), rgb(0x734D88), rgb(0x9B6DB0), rgb(0xC294D4)]
LEATHER = [rgb(0x1E0E24), rgb(0x2D1636), rgb(0x3D1F49), rgb(0x502A5D)]
BLADE = [rgb(0x170D20), rgb(0x251633), rgb(0x362249), rgb(0x4A3062), rgb(0x61417E)]
EDGE = [rgb(0x8E36AA), rgb(0xBD58D6), rgb(0xE18FF2), rgb(0xFFD0FF)]
GLOW = [rgb(0x9A1ECB), rgb(0xD04CFF), rgb(0xF29CFF), rgb(0xFFE6FF)]
CLAW = [rgb(0x1E1519), rgb(0x30242A), rgb(0x48393F), rgb(0x66545A)]
EGG = [rgb(0x0B0610), rgb(0x170C21), rgb(0x24123A)]

Z0, Z1 = 7.72, 8.28  # blade thickness


def elements():
    els = [
        # butt: a claw gripping the shaft end
        El("claw_tip", "claw", (7.6, -3.3, 7.6), (8.4, -2.7, 8.4)),
        El("claw", "claw", (7.15, -2.7, 7.15), (8.85, -1.3, 8.85)),
        El("claw_knuckle", "purpur", (7.3, -1.3, 7.3), (8.7, -0.9, 8.7)),
    ]
    for k, (x, z) in enumerate(((6.85, 8.0), (9.15, 8.0), (8.0, 6.85), (8.0, 9.15))):
        els.append(El(f"talon_{k}", "claw", (x - 0.2, -2.5, z - 0.2), (x + 0.2, -0.6, z + 0.2)))
    els += [
        # shaft
        El("shaft", "shaft", (7.58, -0.9, 7.58), (8.42, 12.0, 8.42)),
        El("grip", "leather", (7.45, 3.0, 7.45), (8.55, 7.8, 8.55)),
        El("ring_0", "purpur", (7.38, 2.6, 7.38), (8.62, 3.0, 8.62)),
        El("ring_1", "purpur", (7.38, 7.8, 7.38), (8.62, 8.2, 8.62)),
        El("ring_2", "purpur", (7.4, 11.4, 7.4), (8.6, 11.8, 8.6)),
        # collar and the egg
        El("collar", "purpur", (6.95, 11.8, 7.0), (9.05, 13.3, 9.0)),
        El("egg_s", "egg", (7.4, 12.0, 9.0), (8.6, 13.25, 9.35), glow=10),
        El("egg_n", "egg", (7.4, 12.0, 6.65), (8.6, 13.25, 7.0), glow=10),
        # spear point
        El("point_0", "blade", (7.05, 13.3, Z0), (8.95, 15.4, Z1)),
        El("point_1", "blade", (7.3, 15.4, Z0 + 0.02), (8.7, 17.1, Z1 - 0.02)),
        El("point_2", "blade", (7.55, 17.1, Z0 + 0.04), (8.45, 18.4, Z1 - 0.04)),
        El("point_tip", "edge", (7.8, 18.4, Z0 + 0.06), (8.2, 19.25, Z1 - 0.06)),
        El("fuller_s", "fuller", (7.82, 13.5, Z1 + 0.01), (8.18, 17.6, Z1 + 0.01), glow=12, faces=("south",)),
        El("fuller_n", "fuller", (7.82, 13.5, Z0 - 0.01), (8.18, 17.6, Z0 - 0.01), glow=12, faces=("north",)),
        # axe blade (+X): neck, body columns, then the crescent edge
        El("axe_neck", "blade", (9.05, 11.9, Z0 - 0.05), (9.9, 13.4, Z1 + 0.05)),
        El("axe_0", "blade", (9.9, 11.3, Z0), (10.9, 14.1, Z1)),
        El("axe_1", "blade", (10.9, 10.6, Z0), (11.8, 14.9, Z1)),
        El("axe_2", "blade", (11.8, 10.1, Z0 + 0.03), (12.4, 15.5, Z1 - 0.03)),
        El("axe_edge", "edge", (12.4, 10.0, Z0 + 0.06), (12.8, 15.7, Z1 - 0.06)),
        El("axe_horn_lo", "edge", (11.9, 9.5, Z0 + 0.06), (12.5, 10.1, Z1 - 0.06)),
        El("axe_horn_hi", "edge", (11.9, 15.5, Z0 + 0.06), (12.5, 16.1, Z1 - 0.06)),
    ]
    # the dragon horn (-X): curving up and out, tapering
    pts = [(7.0, 12.3), (5.9, 12.9), (5.0, 14.0), (4.5, 15.4), (4.4, 16.6)]
    halves = (0.42, 0.36, 0.3, 0.22)
    for k, (a, b) in enumerate(zip(pts, pts[1:])):
        els.append(post(f"horn_{k}", "claw" if k < 2 else "horn", a, b, halves[k], Z0 + 0.02 * k, Z1 - 0.02 * k))
    return els


def shader_for(turn):
    def shader(c):
        p = design_point(c.p, turn)
        m = c.mat
        g = grain(p, 11, PPU)
        flat = c.face in ("north", "south")
        if m == "shaft":
            if not c.side:
                return SHAFT[2]
            a = (c.u + {"south": 0, "east": 1, "north": 2, "west": 3}[c.face]) / 4
            k = (p[1] * 0.6 - a) % 1.0
            if k < 0.09:
                return INLAY[1] if k < 0.045 else INLAY[0]
            n = noise((p[0] * 4, p[1] * 0.5, p[2] * 4), 1.0, 4)
            return SHAFT[1 + int(n * 2.6)] if g > 0.08 else SHAFT[0]
        if m == "leather":
            if not c.side:
                return LEATHER[1]
            k = (p[1] * PPU + c.u * 3) % 3
            return LEATHER[0] if k < 0.8 else LEATHER[3] if k < 1.5 else LEATHER[2]
        if m == "purpur":
            if c.side:
                k = 3 if c.j == 0 else 0 if c.j == c.h - 1 else (2 if g > 0.45 else 1)
                if c.el.name == "collar" and flat and c.edge == 1:
                    k = 0
                return PURPUR[k]
            return PURPUR[2]
        if m == "egg":
            # the Dragon Egg: black with purple specks that glow
            r = math.hypot(c.u - 0.45, c.v - 0.4)
            if r < 0.16:
                return GLOW[3]
            if g > 0.82:
                return GLOW[1]
            return EGG[2] if r < 0.35 else EGG[1] if r < 0.55 else EGG[0]
        if m == "blade":
            n = noise(p, 1.0, 6)
            k = 2 + (1 if n > 0.62 else 0) - (1 if n < 0.32 else 0)
            if flat:
                # scale pattern: rows of little arcs
                sx, sy = (p[0] * 2.2) % 1.0, (p[1] * 2.2 + (0.5 if int(p[0] * 2.2) % 2 else 0)) % 1.0
                if abs(math.hypot(sx - 0.5, sy) - 0.5) < 0.09:
                    k += 1
            elif c.face == "up":
                k += 2
            # the axe blade brightens toward its edge
            if c.el.name.startswith("axe") and p[0] > 11.0:
                k += 1
            return BLADE[max(0, min(4, k))]
        if m == "edge":
            if flat:
                k = 3 if c.u > 0.5 else 2
                if c.edge == 0:
                    k = 3
                return EDGE[k if g > 0.1 else k - 1]
            return EDGE[3] if c.face in ("up", "east") else EDGE[1]
        if m == "fuller":
            if abs(p[0] - 8.0) < 0.1:
                return GLOW[3]
            return GLOW[2] if (p[1] * 2.5) % 1.0 > 0.3 else GLOW[1]
        if m == "claw":
            n = noise(p, 0.8, 9)
            k = 1 + (1 if n > 0.55 else 0) + (1 if c.face == "up" else 0)
            return CLAW[min(3, k)] if g > 0.06 else CLAW[0]
        if m == "horn":
            # black at the base, fading to bone at the tip
            t = (p[1] - 13.5) / 3.0
            return CLAW[3] if t > 0.66 else CLAW[2] if t > 0.33 else CLAW[1]
        raise ValueError(m)
    return shader


def main():
    design = elements()
    gui = place(design, GUI_TURN)
    hand = place(design, HAND_TURN)
    # one atlas, painted from the GUI placement; the in-hand model reuses its UVs (same elements,
    # same faces, the shader paints in design space so the texture is the same either way)
    atlas, uv, size = build(gui, shader_for(GUI_TURN), PPU)
    atlas.save(os.path.join(ASSETS, "textures", "item", NAME + ".png"))
    gui_display = {
        "gui": framed(gui, (0, 0, 0), 15.5),
        "fixed": framed(gui, (0, 180, 0), 15.0),
        "ground": framed(gui, (0, 0, 0), 9.0, lift=2.0),
    }
    write_json(os.path.join(ASSETS, "models", "item", NAME + ".json"), model_json(gui, uv, size, NAME, gui_display))
    hand_model = model_json(hand, uv, size, NAME, hands("item/spear_in_hand"), texture=f"betterpvp:item/{NAME}")
    write_json(os.path.join(ASSETS, "models", "item", NAME + "_in_hand.json"), hand_model)
    stale = os.path.join(ASSETS, "textures", "item", NAME + "_in_hand.png")
    if os.path.exists(stale):
        os.remove(stale)  # the old 2D in-hand sprite
    print(f"{NAME}: {len(design)} elements, atlas {size}x{size}")
    if len(sys.argv) > 1:
        gui_model = model_json(gui, uv, size, NAME, gui_display)
        preview(gui_model, atlas, sys.argv[1], NAME + " (gui)")
        root, ext = os.path.splitext(sys.argv[1])
        hand_model["display"]["gui"] = {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}
        preview(hand_model, atlas, root + "_hand" + ext, NAME + " (in hand)")


if __name__ == "__main__":
    main()
