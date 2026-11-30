"""Generates the Sangramento (bleeding) effect icon (18x18, like the vanilla mob_effect icons).

A blood drop with a dark outline, a highlight on the upper left and a small droplet falling next
to it.

Run from the project root:  python tools/textures/bleeding.py [preview.png]
"""
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "betterpvp", "textures", "mob_effect")

OUTLINE = (58, 6, 6, 255)
DARK = (120, 12, 12, 255)
MID = (170, 20, 20, 255)
LIGHT = (214, 52, 44, 255)
HIGH = (255, 150, 140, 255)

# Half-widths of the big drop per row (centre column 8.5), from the tip down.
DROP_ROWS = {2: 0.5, 3: 0.5, 4: 1.5, 5: 1.5, 6: 2.5, 7: 3.5, 8: 3.5, 9: 4.5, 10: 4.5, 11: 4.5, 12: 4.5, 13: 3.5, 14: 2.5}
CENTRE = 8.5


def icon():
    img = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    inside = set()
    for y, half in DROP_ROWS.items():
        for x in range(18):
            if abs(x - CENTRE) <= half:
                inside.add((x, y))
    for (x, y) in inside:
        # Shade from the upper left (light) to the lower right (dark).
        t = (x - CENTRE) * 0.6 + (y - 9)
        img.putpixel((x, y), LIGHT if t < -2 else MID if t < 2.5 else DARK)
    for (x, y) in inside:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = (x + dx, y + dy)
            if n not in inside and 0 <= n[0] < 18 and 0 <= n[1] < 18:
                img.putpixel(n, OUTLINE)
    for p in ((6, 9), (6, 10), (7, 8)):
        img.putpixel(p, HIGH)

    # A droplet falling to the right of the drop.
    for p in ((16, 13), (16, 14)):
        img.putpixel(p, MID)
    for p in ((16, 12), (15, 13), (17, 13), (15, 14), (17, 14), (16, 15)):
        img.putpixel(p, OUTLINE)
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    img = icon()
    img.save(os.path.join(OUT, "bleeding.png"))
    if len(sys.argv) > 1:
        img.resize((18 * 16, 18 * 16), Image.NEAREST).save(sys.argv[1])


if __name__ == "__main__":
    main()
