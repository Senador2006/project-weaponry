"""Samurai e Ninjas (v1.2.0): item textures, models and item definitions.

  <tier>_katana            a slender curved blade (the edge top-left, the side that leads in the hand,
                           its middle a pixel toward the edge), a diamond-wrapped hilt, an oval guard and a brass collar; the wooden
                           one is a bokken
  <tier>_katana_sheathed   the same in its black lacquer scabbard (tier mouth and end cap), shown on the
                           waist (the back slot draws items without a display context; see items/<tier>_katana.json)
  <tier>_staff             a bamboo bo staff: tier ferrules on both ends, nodes, a leather grip in the middle
  <tier>_staff_in_hand     the same at 32x32 with the tip at the top-left, as the vanilla spears' in-hand
                           textures (models/item/<tier>_staff_in_hand = minecraft:item/spear_in_hand)
  kunai, shuriken          the throwing weapons
  explosive_paper, ink_paper, web_paper   ofuda strips
  guide                    the Project Weaponry guide (written book look)

The Atomic Katana is a 3D model: tools/textures/atomic_katana.py.
The swords and the kunai are hand-placed templates (tools/textures/diagonal.py); handle bottom-left,
tip top-right (the rigs in tools/animations/rig.py assume it).

Run from the project root:  python tools/textures/samurai.py [preview.png]
"""
import json
import math
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import diagonal as dg  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "betterpvp")
TEXTURES = os.path.join(ASSETS, "textures", "item")
MODELS = os.path.join(ASSETS, "models", "item")
ITEMS = os.path.join(ASSETS, "items")

# outline, dark, mid, light, highlight (the vanilla sword palettes, as in daggers.py)
TIERS = {
    "wooden": [(32, 24, 10), (71, 54, 20), (89, 67, 25), (117, 88, 33), (134, 101, 38)],
    "stone": [(33, 33, 33), (73, 73, 73), (120, 119, 119), (149, 145, 141), (179, 177, 175)],
    "copper": [(66, 28, 17), (128, 57, 33), (156, 78, 49), (227, 130, 108), (253, 212, 203)],
    "iron": [(24, 24, 24), (107, 107, 107), (150, 150, 150), (216, 216, 216), (255, 255, 255)],
    "golden": [(63, 46, 14), (220, 150, 19), (233, 177, 21), (234, 238, 87), (255, 255, 255)],
    "diamond": [(8, 37, 32), (21, 99, 85), (30, 138, 119), (51, 235, 203), (164, 253, 240)],
    "netherite": [(35, 16, 18), (74, 41, 64), (81, 68, 78), (112, 103, 112), (134, 123, 134)],
}
ATOMIC = [(10, 14, 30), (30, 32, 52), (52, 56, 84), (120, 236, 255), (230, 255, 255)]

BAMBOO = [(92, 78, 30), (150, 132, 52), (196, 178, 78), (224, 208, 108)]
LEATHER = (92, 56, 30)
LEATHER_LIGHT = (124, 80, 44)


def a(c):
    return tuple(c) + (255,) if len(c) == 3 else tuple(c)


def draw(filled, outline):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for (x, y), c in filled.items():
        img.putpixel((x, y), a(c))
    if outline is not None:
        for (x, y) in list(filled):
            for ox, oy in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
                if 0 <= ox < 16 and 0 <= oy < 16 and (ox, oy) not in filled:
                    img.putpixel((ox, oy), a(outline))
    return img


# ------------------------------------------------------------------ katana
# Hand-placed (tools/textures/diagonal.template), letters are colour roles. Pommel bottom-left, tip
# top-right on the same diagonal as the vanilla swords. The edge is the top-left side: held like a
# vanilla sword, that's the side facing down and leading the cuts (the bottom-right one faces up). The
# blade's middle sits one pixel toward the edge, the katana's curve, and the edge curves up into the
# point at the spine's line.
KATANA = [
    "................",
    "............ET..",
    "..........HES...",
    ".........ESS....",
    "........ES......",
    ".......HS.......",
    "......ES........",
    "...G.BS.........",
    "...ggb..........",
    "...Wgg..........",
    "..ww.t..........",
    ".WW.............",
    ".w..............",
    "kW..............",
    "K...............",
    "................",
]
# the scabbard: lacquer (s lit, d shadow, z gloss), the mouth and the end cap (m, n) in the tier's
# metal, a band of the cord (c, C) wound near the mouth
SHEATHED = [
    "................",
    "............nn..",
    "..........ddm...",
    ".........dsz....",
    "........ds......",
    ".......Cz.......",
    "......dc........",
    "...G.ns.........",
    "...ggm..........",
    "...Wgg..........",
    "..ww.t..........",
    ".WW.............",
    ".w..............",
    "kW..............",
    "K...............",
    "................",
]
WRAP = [(40, 38, 54), (226, 218, 196)]  # black silk cord, pale ray skin
TSUBA = [(86, 76, 62), (56, 48, 40), (176, 146, 88)]  # dark iron, its shade, brass rim
BRASS = [(196, 156, 64), (240, 206, 112)]
LACQUER = [(14, 10, 14), (40, 28, 36), (74, 52, 66), (126, 96, 114)]  # outline, shadow, lit, gloss
CORD = [(64, 60, 150), (110, 106, 204)]


def edge(pal):
    """The two outline colours: the lit top-left side and the shadowed bottom-right one, as vanilla."""
    return dg.mix(pal[0], pal[1], 0.45), pal[0]


def hilt_colors(pal, wooden=False):
    outline, dark, mid, light, high = pal
    return {"K": mid, "k": dark, "w": WRAP[1], "W": WRAP[0],
            "g": TSUBA[0] if not wooden else (30, 28, 30), "G": TSUBA[1] if not wooden else (30, 28, 30),
            "t": TSUBA[2] if not wooden else (64, 60, 62)}


def katana(pal, wooden=False):
    outline, dark, mid, light, high = pal
    c = hilt_colors(pal, wooden)
    c.update({"S": mid, "E": light, "H": high, "T": high,
              "b": BRASS[1] if not wooden else light, "B": BRASS[0] if not wooden else mid})
    return dg.template(KATANA, c, edge(pal))


def sheathed(pal, wooden=False):
    outline, dark, mid, light, high = pal
    c = hilt_colors(pal, wooden)
    c.update({"s": LACQUER[2], "d": LACQUER[1], "z": LACQUER[3], "m": light, "n": mid,
              "c": CORD[1], "C": CORD[0]})
    return dg.template(SHEATHED, c, (dg.mix(LACQUER[0], LACQUER[2], 0.5), LACQUER[0]))


# ------------------------------------------------------------------ staff
def row(l):
    """0 = the top-left row, 1 = the bottom-right one, None = off the 2-pixel shaft."""
    return 0 if -1.5 <= l < -0.5 else 1 if -0.5 <= l < 0.5 else None


def staff(pal, size=16):
    """A bamboo bo: tier ferrules on both ends, a node every few pixels, a leather grip in the middle.
    size 16 is the inventory sprite (tip top-right); size 32 the in-hand one, mirrored so the tip is at
    the top-left like the vanilla spears' in-hand textures (models/item/<tier>_staff_in_hand)."""
    outline, dark, mid, light, high = pal
    n = size - 1
    step = n / 15.0
    nodes = [n * t for t in (0.24, 0.36, 0.64, 0.76)]

    def mat(t, l):
        r = row(l)
        if r is None or t < 0.5 * step or t > n - 0.5 * step:
            return None
        end = min(t, n - t)
        if end < 1.5 * step:  # ferrules
            if end < 0.75 * step:
                return mid if r == 0 else dark
            return high if r == 0 else light
        if 0.43 * n <= t <= 0.57 * n:  # leather grip
            k = int(round(t * 2 / step))
            return LEATHER_LIGHT if (k + r) % 3 == 0 else LEATHER
        for nd in nodes:
            if abs(t - nd) < 0.3 * step:
                return BAMBOO[3] if r == 0 else BAMBOO[2]
            if 0 < nd - t < 0.8 * step:  # the shadow under each node
                return BAMBOO[1] if r == 0 else BAMBOO[0]
        return BAMBOO[2] if r == 0 else BAMBOO[1]

    out = edge(pal) if pal is not TIERS["wooden"] else (BAMBOO[0], dg.mix(BAMBOO[0], (0, 0, 0), 0.4))
    return dg.render(size, mat, None, out, mirror=size > 16)


# ------------------------------------------------------------------ throwing weapons
STEEL = [(22, 22, 28), (58, 60, 68), (92, 96, 106), (150, 156, 168), (210, 216, 226)]
KUNAI_CORD = [(56, 20, 20), (132, 34, 34)]


KUNAI = [
    "................",
    "..............T.",
    ".............HM.",
    "............HM..",
    "..........LHM...",
    ".........LHMD...",
    "........LHMD....",
    ".......LHMD.....",
    "......LHMD......",
    "......HD........",
    ".....cC.........",
    "....Cc..........",
    "..RcC...........",
    ".R_r............",
    "..r.............",
    "................",
]


def kunai():
    """A leaf blade with a centre ridge, widest near the base; a cord-wrapped handle and a ring pommel."""
    outline, dark, mid, light, high = STEEL
    return dg.template(KUNAI, {"T": high, "H": high, "L": light, "M": mid, "D": dark,
                               "c": KUNAI_CORD[1], "C": KUNAI_CORD[0], "R": light, "r": mid},
                       ((50, 52, 60), outline))


def shuriken():
    outline, dark, mid, light, high = STEEL
    filled = {}
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            near, far = min(abs(dx), abs(dy)), max(abs(dx), abs(dy))
            if far <= 6.6 and near <= (6.6 - far) * 0.42 + 0.6 and dx * dx + dy * dy > 1.2:
                # a 4-point star, the hole in the middle; lit from the top-left
                filled[(x, y)] = light if dx + dy < -2 else mid if dx + dy < 2 else dark
    for p in ((7, 1), (14, 7), (8, 14), (1, 8)):
        if p in filled:
            filled[p] = high
    return draw(filled, outline)


# ------------------------------------------------------------------ papers
PAPER = [(118, 100, 74), (214, 204, 178), (236, 228, 206), (248, 244, 232)]


def paper(mark):
    filled = {}
    for y in range(2, 15):
        for x in range(5, 11):
            filled[(x, y)] = PAPER[3] if x == 5 else PAPER[1] if x == 10 or y == 14 else PAPER[2]
    mark(filled)
    return draw(filled, PAPER[0])


def explosive_mark(f):
    red, dark = (196, 30, 30), (120, 14, 14)
    for p in ((7, 5), (8, 5), (6, 6), (9, 6), (6, 7), (9, 7), (7, 8), (8, 8)):
        f[p] = red  # the seal
    f[(7, 6)] = f[(8, 7)] = dark
    for y in (10, 12):
        for x in (6, 7, 8, 9):
            f[(x, y)] = dark if x % 2 else red
    f[(8, 1)] = (40, 30, 24)  # the fuse
    f[(9, 0)] = (255, 170, 40)


def ink_mark(f):
    ink = (20, 20, 30)
    for p in ((7, 4), (8, 4), (8, 5), (7, 6), (6, 7), (7, 7), (8, 7), (9, 7), (8, 9), (7, 10), (8, 11), (7, 12), (6, 12)):
        f[p] = ink
    f[(9, 12)] = (60, 60, 90)


def web_mark(f):
    web = (150, 150, 160)
    for y in range(3, 14):
        f[(7 + (y % 2), y)] = web if y % 3 else (110, 110, 120)
    for p in ((6, 5), (9, 5), (6, 9), (9, 9), (6, 12), (9, 12), (6, 7), (9, 11)):
        f[p] = web


# ------------------------------------------------------------------ guide
def guide():
    cover, dark, gold, page = (130, 26, 28), (84, 14, 18), (232, 186, 70), (238, 232, 214)
    filled = {}
    for y in range(1, 15):
        for x in range(2, 14):
            filled[(x, y)] = dark if x == 2 else page if x == 13 and 1 < y < 14 else cover
    for p in ((3, 1), (12, 1), (3, 14), (12, 14)):
        filled[p] = gold
    # a small gold katana across the cover, under a line of title
    for x in range(5, 12):
        filled[(x, 12 - (x - 5) // 2 - 3)] = gold
    filled[(5, 10)] = filled[(6, 10)] = (40, 30, 24)
    for x in range(5, 11):
        filled[(x, 3)] = gold if x % 2 else cover
    return draw(filled, (50, 10, 12))


# ------------------------------------------------------------------ models
def write_json(path, data):
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def model(name, parent, texture=None):
    write_json(os.path.join(MODELS, name + ".json"),
               {"parent": parent, "textures": {"layer0": "betterpvp:item/" + (texture or name)}})


def plain_item(name):
    write_json(os.path.join(ITEMS, name + ".json"), {"model": {"type": "minecraft:model", "model": "betterpvp:item/" + name}})


def katana_item(name):
    """Drawn everywhere but in the "fixed" context (the back slot's waist), where it's sheathed."""
    model(name, "minecraft:item/handheld")
    model(name + "_sheathed", "minecraft:item/handheld")
    write_json(os.path.join(ITEMS, name + ".json"), {"model": {
        "type": "minecraft:select",
        "property": "minecraft:display_context",
        "cases": [{"when": ["fixed", "none"], "model": {"type": "minecraft:model", "model": "betterpvp:item/" + name + "_sheathed"}}],
        "fallback": {"type": "minecraft:model", "model": "betterpvp:item/" + name},
    }})


def staff_item(name):
    """Like the vanilla spear: flat in the inventory, the long in-hand model otherwise."""
    model(name, "minecraft:item/generated")
    model(name + "_in_hand", "minecraft:item/spear_in_hand", name + "_in_hand")
    write_json(os.path.join(ITEMS, name + ".json"), {
        "model": {
            "type": "minecraft:select",
            "property": "minecraft:display_context",
            "cases": [{"when": ["gui", "ground", "fixed", "on_shelf"],
                       "model": {"type": "minecraft:model", "model": "betterpvp:item/" + name}}],
            "fallback": {"type": "minecraft:model", "model": "betterpvp:item/" + name + "_in_hand"},
        },
        "swap_animation_scale": 1.95,
    })


def main():
    for d in (TEXTURES, MODELS, ITEMS):
        os.makedirs(d, exist_ok=True)
    images = {}
    for tier, pal in TIERS.items():
        images[f"{tier}_katana"] = katana(pal, tier == "wooden")
        images[f"{tier}_katana_sheathed"] = sheathed(pal, tier == "wooden")
        images[f"{tier}_staff"] = staff(pal)
        images[f"{tier}_staff_in_hand"] = staff(pal, 32)
        katana_item(f"{tier}_katana")
        staff_item(f"{tier}_staff")
    images["kunai"] = kunai()
    model("kunai", "minecraft:item/handheld")
    plain_item("kunai")
    images["shuriken"] = shuriken()
    model("shuriken", "minecraft:item/generated")
    plain_item("shuriken")
    for name, mark in (("explosive_paper", explosive_mark), ("ink_paper", ink_mark), ("web_paper", web_mark)):
        images[name] = paper(mark)
        model(name, "minecraft:item/generated")
        plain_item(name)
    images["guide"] = guide()
    model("guide", "minecraft:item/generated")
    plain_item("guide")
    for name, img in images.items():
        img.save(os.path.join(TEXTURES, name + ".png"))
    if len(sys.argv) > 1:
        cols = 8
        sheet = Image.new("RGBA", (34 * cols, 34 * ((len(images) + cols - 1) // cols)), (198, 198, 198, 255))
        for i, img in enumerate(images.values()):
            if img.width == 16:
                img = img.resize((32, 32), Image.NEAREST)
            sheet.alpha_composite(img, ((i % cols) * 34, (i // cols) * 34))
        sheet.resize((sheet.width * 4, sheet.height * 4), Image.NEAREST).save(sys.argv[1])
    print(len(images), "textures")


if __name__ == "__main__":
    main()
