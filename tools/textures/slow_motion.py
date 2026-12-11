"""Generates the Câmera Lenta (slow motion) effect icon (18x18, like the vanilla mob_effect icons).

An emerald clock face with a dark outline, a highlight on the upper left, its two hands, and three
fading "afterimage" ticks trailing to the left, as if the clock were moving in slow motion.

Run from the project root:  python tools/textures/slow_motion.py [preview.png]
"""
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "betterpvp", "textures", "mob_effect")

OUTLINE = (10, 52, 30, 255)
DARK = (26, 120, 66, 255)
MID = (52, 176, 98, 255)
LIGHT = (118, 226, 150, 255)
FACE = (214, 246, 222, 255)
HAND = (16, 60, 34, 255)
TRAIL = ((63, 207, 122, 150), (63, 207, 122, 95), (63, 207, 122, 50))

CX, CY, R = 10.0, 9.0, 6.6


def icon():
    img = Image.new("RGBA", (18, 18), (0, 0, 0, 0))

    # Afterimages: arcs of the rim trailing to the left, fainter the further they are.
    for i, colour in enumerate(TRAIL):
        ox = -(i + 1) * 1.6
        for y in range(18):
            for x in range(18):
                d = ((x + 0.5 - (CX + ox)) ** 2 + (y + 0.5 - CY) ** 2) ** 0.5
                if R - 0.7 <= d <= R + 0.4 and x + 0.5 < CX + ox - 2.0:
                    img.putpixel((x, y), colour)

    inside = set()
    for y in range(18):
        for x in range(18):
            if ((x + 0.5 - CX) ** 2 + (y + 0.5 - CY) ** 2) ** 0.5 <= R:
                inside.add((x, y))
    for (x, y) in inside:
        d = ((x + 0.5 - CX) ** 2 + (y + 0.5 - CY) ** 2) ** 0.5
        if d > R - 1.6:
            # The rim, shaded from the upper left (light) to the lower right (dark).
            t = (x + 0.5 - CX) + (y + 0.5 - CY)
            img.putpixel((x, y), LIGHT if t < -3 else MID if t < 3 else DARK)
        else:
            img.putpixel((x, y), FACE)
    for (x, y) in inside:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = (x + dx, y + dy)
            if n not in inside and 0 <= n[0] < 18 and 0 <= n[1] < 18:
                img.putpixel(n, OUTLINE)

    # The hour marks at 12, 3, 6 and 9, the hands (to 12 and to 4) and the centre.
    for p in ((9, 4), (14, 8), (9, 13), (5, 8)):
        img.putpixel(p, MID)
    for p in ((9, 5), (9, 6), (9, 7), (10, 9), (11, 9), (12, 10)):
        img.putpixel(p, HAND)
    img.putpixel((9, 8), HAND)
    img.putpixel((7, 5), (255, 255, 255, 255))
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    img = icon()
    img.save(os.path.join(OUT, "slow_motion.png"))
    if len(sys.argv) > 1:
        img.resize((18 * 16, 18 * 16), Image.NEAREST).save(sys.argv[1])


if __name__ == "__main__":
    main()
