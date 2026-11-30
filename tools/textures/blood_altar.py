"""Generates the Altar de Sangue block textures (16x16) and the v0.4.0 effect icons (18x18).

Block: dark polished-blackstone-like bricks with blood running down the cracks; the top is a stone
rim around a pool of blood. Icons: a dark cracked heart (hearts_stolen) and a bright heart with a
drop of blood (hearts_gained), three bloody claw slashes (fury, the Lâmina do Abismo perk), a
cracked shield (vulnerability) and a lead weight with a down arrow (leaden_feet), the Ceifadora's
inverted debuffs.

Run from the project root:  python tools/textures/blood_altar.py [preview.png]
"""
import os
import random
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "betterpvp", "textures")

STONE = [(38, 30, 36, 255), (46, 36, 43, 255), (55, 44, 52, 255), (64, 52, 60, 255)]
MORTAR = (22, 16, 20, 255)
BLOOD_DARK = (92, 6, 12, 255)
BLOOD = (150, 14, 22, 255)
BLOOD_LIGHT = (205, 36, 40, 255)
BLOOD_SHINE = (255, 120, 110, 255)


def stone(rng):
    return STONE[rng.randrange(1, 4)] if rng.random() < 0.85 else STONE[0]


def bricks(rng, rows=((0, 4, 0), (4, 8, 4), (8, 12, 0), (12, 16, 4))):
    img = Image.new("RGBA", (16, 16))
    for y0, y1, shift in rows:
        for y in range(y0, y1):
            for x in range(16):
                edge = y == y0 or (x + shift) % 8 == 0
                img.putpixel((x, y), MORTAR if edge else stone(rng))
    return img


def side():
    rng = random.Random(41)
    img = bricks(rng)
    # Blood running down from the top along two cracks.
    for x, length in ((3, 9), (11, 6)):
        for y in range(length):
            img.putpixel((x, y), BLOOD if y < length - 2 else BLOOD_DARK)
            if y < 2:
                img.putpixel((x + 1, y), BLOOD_DARK)
        img.putpixel((x, 0), BLOOD_LIGHT)
    # A drip about to fall.
    img.putpixel((11, 7), BLOOD_DARK)
    return img


def top():
    rng = random.Random(7)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            rim = x < 2 or x > 13 or y < 2 or y > 13
            img.putpixel((x, y), stone(rng) if rim else MORTAR)
    for y in range(3, 13):
        for x in range(3, 13):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d < 5.2:
                img.putpixel((x, y), BLOOD_LIGHT if d < 1.5 else BLOOD if d < 3.8 else BLOOD_DARK)
    for p in ((6, 5), (5, 6)):
        img.putpixel(p, BLOOD_SHINE)
    return img


def bottom():
    rng = random.Random(3)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), STONE[rng.randrange(0, 3)])
    return img


# 18x18 heart: rows of (start, end) inclusive, centre at 8.5.
HEART = {3: [(3, 6), (11, 14)], 4: [(2, 7), (10, 15)], 5: [(2, 15)], 6: [(2, 15)], 7: [(2, 15)], 8: [(3, 14)],
         9: [(4, 13)], 10: [(5, 12)], 11: [(6, 11)], 12: [(7, 10)], 13: [(8, 9)]}
OUTLINE = (40, 4, 8, 255)


def heart(fill, shade, shine, crack=False):
    img = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    inside = set()
    for y, spans in HEART.items():
        for a, b in spans:
            for x in range(a, b + 1):
                inside.add((x, y))
    for (x, y) in inside:
        img.putpixel((x, y), shade if x + y > 18 else fill)
    for (x, y) in inside:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = (x + dx, y + dy)
            if n not in inside and 0 <= n[0] < 18 and 0 <= n[1] < 18:
                img.putpixel(n, OUTLINE)
    for p in ((4, 4), (4, 5), (5, 4)):
        img.putpixel(p, shine)
    if crack:
        for p in ((9, 4), (8, 5), (9, 6), (10, 7), (9, 8), (8, 9), (9, 10), (9, 11)):
            if p in inside:
                img.putpixel(p, OUTLINE)
    return img


def fury():
    """Three diagonal slashes, bright in the middle, with a dark outline."""
    img = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    inside = {}
    for offset in (-5, 0, 5):
        for t in range(12):
            x, y = 3 + t + offset // 2, 14 - t + offset
            if 0 < x < 17 and 0 < y < 17:
                inside[(x, y)] = BLOOD_LIGHT if 3 <= t <= 8 else BLOOD
                if 0 < y + 1 < 17:
                    inside.setdefault((x, y + 1), BLOOD_DARK)
    for (x, y) in inside:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = (x + dx, y + dy)
            if n not in inside and 0 <= n[0] < 18 and 0 <= n[1] < 18:
                img.putpixel(n, OUTLINE)
    for p, c in inside.items():
        img.putpixel(p, c)
    return img


def outlined(inside):
    img = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    for (x, y) in inside:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = (x + dx, y + dy)
            if n not in inside and 0 <= n[0] < 18 and 0 <= n[1] < 18:
                img.putpixel(n, OUTLINE)
    for pos, c in inside.items():
        img.putpixel(pos, c)
    return img


def vulnerability():
    """A purple shield split by a crack (the opposite of Resistance)."""
    fill, shade, shine, crack = (122, 74, 140, 255), (84, 46, 100, 255), (176, 132, 196, 255), (30, 14, 36, 255)
    inside = {}
    for y in range(2, 16):
        half = 6 if y < 9 else max(0, 6 - (y - 8))
        for x in range(9 - half, 9 + half):
            inside[(x, y)] = shine if (y < 5 and x < 8) else (fill if x < 10 else shade)
    for i, (x, y) in enumerate(((9, 2), (9, 3), (8, 4), (8, 5), (9, 6), (10, 7), (10, 8), (9, 9), (8, 10), (8, 11), (9, 12), (9, 13))):
        if (x, y) in inside:
            inside[(x, y)] = crack
    return outlined(inside)


def leaden_feet():
    """A grey weight with a ring on top and an arrow pointing down (the opposite of Jump Boost)."""
    lead, shade, shine = (98, 104, 116, 255), (66, 70, 80, 255), (150, 156, 168, 255)
    arrow = (205, 60, 60, 255)
    inside = {}
    for x in (7, 8, 9, 10):  # ring
        inside[(x, 2)] = shade
    for y in (3, 4):
        inside[(6, y)] = shade
        inside[(11, y)] = shade
    for y in range(5, 12):
        half = 4 + (y - 5) // 2
        for x in range(9 - half, 9 + half):
            inside[(x, y)] = shine if (x < 7 and y < 8) else (lead if x < 11 else shade)
    for y, half in ((12, 0), (13, 2), (14, 1), (15, 0)):  # arrow under the weight: stem, then the head
        for x in range(8 - half, 10 + half):
            inside[(x, y)] = arrow
    return outlined(inside)


def main():
    blocks = os.path.join(ASSETS, "block")
    effects = os.path.join(ASSETS, "mob_effect")
    os.makedirs(blocks, exist_ok=True)
    os.makedirs(effects, exist_ok=True)
    out = {
        os.path.join(blocks, "blood_altar_side.png"): side(),
        os.path.join(blocks, "blood_altar_top.png"): top(),
        os.path.join(blocks, "blood_altar_bottom.png"): bottom(),
        os.path.join(effects, "hearts_stolen.png"): heart((70, 22, 30, 255), (48, 14, 20, 255), (120, 60, 66, 255), crack=True),
        os.path.join(effects, "hearts_gained.png"): heart((214, 30, 44, 255), (150, 14, 26, 255), (255, 150, 150, 255)),
        os.path.join(effects, "fury.png"): fury(),
        os.path.join(effects, "vulnerability.png"): vulnerability(),
        os.path.join(effects, "leaden_feet.png"): leaden_feet(),
    }
    for path, img in out.items():
        img.save(path)
    if len(sys.argv) > 1:
        sheet = Image.new("RGBA", (20 * len(out), 18), (0, 0, 0, 0))
        for i, img in enumerate(out.values()):
            sheet.paste(img, (i * 20, 0))
        sheet.resize((sheet.width * 12, sheet.height * 12), Image.NEAREST).save(sys.argv[1])


if __name__ == "__main__":
    main()
