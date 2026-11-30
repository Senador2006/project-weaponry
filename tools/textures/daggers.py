"""Generates the dagger item textures (16x16, one per tier) for v0.3.0.

The dagger is drawn like the vanilla swords (handle bottom-left, tip top-right), but short: a
6 px blade, a small crossguard, a leather-wrapped grip and a pommel. The tier colors come from the
vanilla sword palettes so the daggers sit next to the swords without looking out of place.

The item model holds it in a reversed grip (see models/item/*_dagger.json and DAGGER in
tools/animations/rig.py); the pixel positions below are what that model's grip is tuned for:
grip centre at pixel (4, 11), butt (2, 13), tip (13, 2).

Run from the project root:  python tools/textures/daggers.py [preview.png]
"""
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "betterpvp", "textures", "item")

# outline, dark, mid, light, highlight (from the vanilla <tier>_sword.png blades)
TIERS = {
    "wooden": [(32, 24, 10), (71, 54, 20), (89, 67, 25), (117, 88, 33), (134, 101, 38)],
    "stone": [(33, 33, 33), (73, 73, 73), (120, 119, 119), (149, 145, 141), (179, 177, 175)],
    "copper": [(66, 28, 17), (128, 57, 33), (156, 78, 49), (227, 130, 108), (253, 212, 203)],
    "iron": [(24, 24, 24), (107, 107, 107), (150, 150, 150), (216, 216, 216), (255, 255, 255)],
    "golden": [(63, 46, 14), (220, 150, 19), (233, 177, 21), (234, 238, 87), (255, 255, 255)],
    "diamond": [(8, 37, 32), (21, 99, 85), (30, 138, 119), (51, 235, 203), (164, 253, 240)],
    "netherite": [(35, 16, 18), (74, 41, 64), (81, 68, 78), (112, 103, 112), (134, 123, 134)],
}

OUTLINE_HANDLE = (40, 24, 12)
LEATHER = (92, 56, 30)
LEATHER_LIGHT = (124, 80, 44)


def dagger(pal):
    outline, dark, mid, light, high = [c + (255,) for c in pal]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    filled = {}

    # Blade along the diagonal x + y = 15, from the guard to the tip (13, 2): a mid-tone spine,
    # a light edge on the upper-left side, a dark edge on the lower-right, tapering at the tip.
    for x in range(7, 13):
        filled[(x, 15 - x)] = mid
        if x < 12:
            filled[(x, 14 - x)] = light if x > 7 else mid
            filled[(x + 1, 15 - x)] = dark
    filled[(12, 2)] = light
    filled[(13, 2)] = high

    # Crossguard across the blade at (6, 9).
    for i, (gx, gy) in enumerate(((4, 7), (5, 8), (6, 9), (7, 10), (8, 11))):
        filled[(gx, gy)] = light if i == 0 else dark if i == 4 else mid

    # Leather grip and the pommel.
    filled[(5, 10)] = LEATHER_LIGHT + (255,)
    filled[(4, 11)] = LEATHER + (255,)
    filled[(3, 12)] = LEATHER_LIGHT + (255,)
    filled[(2, 13)] = light

    for (x, y), c in filled.items():
        img.putpixel((x, y), c)
    # 1 px outline around everything (4-neighbourhood).
    for (x, y) in list(filled):
        for ox, oy in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
            if 0 <= ox < 16 and 0 <= oy < 16 and (ox, oy) not in filled:
                img.putpixel((ox, oy), outline)
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    sheet = Image.new("RGBA", (16 * len(TIERS), 16), (0, 0, 0, 0))
    for i, (tier, pal) in enumerate(TIERS.items()):
        img = dagger(pal)
        img.save(os.path.join(OUT, f"{tier}_dagger.png"))
        sheet.paste(img, (16 * i, 0))
    if len(sys.argv) > 1:
        bg = Image.new("RGBA", sheet.size, (198, 198, 198, 255))
        bg.alpha_composite(sheet)
        bg.resize((sheet.width * 12, sheet.height * 12), Image.NEAREST).save(sys.argv[1])


if __name__ == "__main__":
    main()
