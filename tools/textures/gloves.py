"""Generates the glove textures (v0.3.0), one pair per tier:

- <tier>_glove.png        the inventory icon: a padded fighting glove with a leather cuff.
- <tier>_glove_worn.png   the skin of the 3D glove worn on each fist (models/item/glove_worn.json):
                          fist sides (0,0)-(5,5), knuckles (5,0)-(10,5), thumb (10,0)-(12,2),
                          cuff sides (0,6)-(4.5,8.5), cuff end (5,6)-(9.5,10.5).

The fist is in the tier's colors (the vanilla sword palettes, like the daggers and scythes), the cuff
is leather.

Run from the project root:  python tools/textures/gloves.py [preview.png]
"""
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from daggers import TIERS  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "betterpvp", "textures", "item")

LEATHER = (130, 82, 46)
LEATHER_DARK = (92, 56, 30)
LEATHER_LIGHT = (160, 106, 62)
STITCH = (226, 214, 190)

# Icon, drawn by hand. o = outline, d/m/l/h = tier dark/mid/light/highlight, k = knuckle line
# (tier dark), c/C/e = leather cuff (mid/dark/light), s = stitching.
ICON = [
    "................",
    "................",
    "......oooooo....",
    ".....ohllllmo...",
    "....ohlllllmmo..",
    "...oollmkmkmdo..",
    "..olmmlllllmdo..",
    "..olllmmmmmmdo..",
    "..oomlmmmmmddo..",
    "...ommmmmmddo...",
    "...oosdddddo....",
    "...occCcCcco....",
    "...oecsscsco....",
    "...occCcCcco....",
    "....oooooooo....",
    "................",
]


def rgba(c):
    return c + (255,)


def icon(pal):
    outline, dark, mid, light, high = [rgba(c) for c in pal]
    colors = {"o": outline, "d": dark, "m": mid, "l": light, "h": high, "k": dark,
              "c": rgba(LEATHER), "C": rgba(LEATHER_DARK), "e": rgba(LEATHER_LIGHT), "s": rgba(STITCH)}
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(ICON):
        for x, ch in enumerate(row):
            if ch in colors:
                img.putpixel((x, y), colors[ch])
    return img


def worn(pal):
    outline, dark, mid, light, high = [rgba(c) for c in pal]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))

    def fill(x0, y0, x1, y1, c):
        for y in range(y0, y1):
            for x in range(x0, x1):
                img.putpixel((x, y), c)

    # Fist sides: mid with a lighter top edge and a darker bottom edge.
    fill(0, 0, 5, 5, mid)
    fill(0, 0, 5, 1, light)
    fill(0, 4, 5, 5, dark)
    img.putpixel((1, 1), high)
    # Knuckles: light, with the finger lines.
    fill(5, 0, 10, 5, light)
    for x in (6, 8):
        for y in range(1, 4):
            img.putpixel((x, y), mid)
    fill(5, 4, 10, 5, mid)
    # Thumb.
    fill(10, 0, 12, 2, mid)
    img.putpixel((10, 0), light)
    # Cuff: leather with a stitched band.
    fill(0, 6, 5, 9, rgba(LEATHER))
    fill(0, 6, 5, 7, rgba(LEATHER_LIGHT))
    for x in range(0, 5, 2):
        img.putpixel((x, 7), rgba(STITCH))
    fill(0, 8, 5, 9, rgba(LEATHER_DARK))
    # Cuff end (toward the elbow): dark opening ring.
    fill(5, 6, 10, 11, rgba(LEATHER_DARK))
    fill(6, 7, 9, 10, rgba((40, 24, 12)))
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    sheet = Image.new("RGBA", (16 * len(TIERS), 32), (0, 0, 0, 0))
    for i, (tier, pal) in enumerate(TIERS.items()):
        a = icon(pal)
        b = worn(pal)
        a.save(os.path.join(OUT, f"{tier}_glove.png"))
        b.save(os.path.join(OUT, f"{tier}_glove_worn.png"))
        sheet.paste(a, (16 * i, 0))
        sheet.paste(b, (16 * i, 16))
    if len(sys.argv) > 1:
        bg = Image.new("RGBA", sheet.size, (198, 198, 198, 255))
        bg.alpha_composite(sheet)
        bg.resize((sheet.width * 10, sheet.height * 10), Image.NEAREST).save(sys.argv[1])


if __name__ == "__main__":
    main()
