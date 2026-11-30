"""Generates the scythe item textures (16x16, one per tier) for v0.3.0.

A long wooden snath along the diagonal (bottom-left to top-right) and a crescent blade hanging off
its top, sweeping back to the left with the sharp edge on the inside. Tier colors are the same
vanilla-sword palettes as the daggers.

The in-hand model (models/item/scythe.json) holds it by the snath; the pixel positions below are
what rig.ITEMS["scythe"] uses: butt (1, 14), top of the snath (12, 3), blade tip (1, 7).

Run from the project root:  python tools/textures/scythes.py [preview.png]
"""
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from daggers import TIERS  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "betterpvp", "textures", "item")

WOOD_DARK = (73, 54, 21)
WOOD = (104, 78, 30)
WOOD_LIGHT = (137, 103, 39)


# The blade, drawn by hand: S = spine (dark), M = body (mid), L = light, E = honed edge (highlight),
# C = collar on the snath. It leaves the top of the snath and sweeps left, tapering to a point
# that dips down at the end.
BLADE = [
    "................",
    ".....SSSSSSS....",
    "...SSMMMMMMMSC..",
    "..SMMLLLLLLLMCC.",
    ".SMLEEEE...MC...",
    ".MLE............",
    ".LE.............",
    ".E..............",
]


def scythe(pal):
    outline, dark, mid, light, high = [c + (255,) for c in pal]
    colors = {"S": dark, "M": mid, "L": light, "E": high, "C": light}
    filled = {}

    # Snath: along x + y = 15 from the butt (1, 14) to (11, 4).
    for x in range(1, 12):
        y = 15 - x
        filled[(x, y)] = (WOOD_LIGHT if x % 3 else WOOD) + (255,)
        if x < 11:
            filled[(x + 1, y)] = WOOD_DARK + (255,)
    # Grip wrap halfway up (the nib a scythe has for the second hand).
    filled[(5, 10)] = dark
    filled[(6, 10)] = mid

    for y, row in enumerate(BLADE):
        for x, ch in enumerate(row):
            if ch in colors:
                filled[(x, y)] = colors[ch]

    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for (x, y), c in filled.items():
        img.putpixel((x, y), c)
    for (x, y) in list(filled):
        for ox, oy in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
            if 0 <= ox < 16 and 0 <= oy < 16 and (ox, oy) not in filled:
                img.putpixel((ox, oy), outline)
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    sheet = Image.new("RGBA", (16 * len(TIERS), 16), (0, 0, 0, 0))
    for i, (tier, pal) in enumerate(TIERS.items()):
        img = scythe(pal)
        img.save(os.path.join(OUT, f"{tier}_scythe.png"))
        sheet.paste(img, (16 * i, 0))
    if len(sys.argv) > 1:
        bg = Image.new("RGBA", sheet.size, (198, 198, 198, 255))
        bg.alpha_composite(sheet)
        bg.resize((sheet.width * 12, sheet.height * 12), Image.NEAREST).save(sys.argv[1])


if __name__ == "__main__":
    main()
