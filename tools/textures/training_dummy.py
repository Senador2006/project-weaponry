"""Generates the training dummy textures (entity 64x64 + item 16x16).

The entity texture uses the vanilla humanoid (zombie) UV layout: a burlap sack with stitched
eyes, a red-and-white target on the chest, a rope belt and wooden-pole legs. Everything the
humanoid model doesn't use (the hat layer, overlays) stays transparent.

Run from the project root:  python tools/textures/training_dummy.py
Running it again writes the same files (fixed random seed).
"""
import os
import random

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
TEX = os.path.join(ROOT, "src", "main", "resources", "assets", "betterpvp", "textures")

BURLAP = (196, 160, 104)
BURLAP_DARK = (150, 118, 72)
STITCH = (74, 52, 30)
ROPE = (120, 96, 58)
WOOD = (132, 98, 58)
WOOD_DARK = (96, 70, 40)
RED = (190, 40, 40)
WHITE = (236, 228, 210)


def noisy(rng, color, amount=14):
    d = rng.randint(-amount, amount)
    return tuple(max(0, min(255, c + d)) for c in color) + (255,)


def fill(img, rng, x0, y0, x1, y1, color, amount=14):
    for y in range(y0, y1):
        for x in range(x0, x1):
            img.putpixel((x, y), noisy(rng, color, amount))


def box(img, rng, u, v, w, h, d, color, amount=14):
    """Paints every face of a model box at texture offset (u, v) with size (w, h, d)."""
    fill(img, rng, u + d, v, u + d + 2 * w, v + d, color, amount)  # top + bottom
    fill(img, rng, u, v + d, u + 2 * d + 2 * w, v + d + h, color, amount)  # sides, front, back


def burlap_weave(img, rng, x0, y0, x1, y1):
    for y in range(y0, y1):
        for x in range(x0, x1):
            if (x + y) % 3 == 0 and rng.random() < 0.5:
                img.putpixel((x, y), noisy(rng, BURLAP_DARK, 8))


def entity():
    rng = random.Random(26)
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))

    # Head (0,0) 8x8x8, body (16,16) 8x12x4, arms (40,16) / (32,48), legs (0,16) / (16,48).
    box(img, rng, 0, 0, 8, 8, 8, BURLAP)
    burlap_weave(img, rng, 0, 0, 32, 16)
    box(img, rng, 16, 16, 8, 12, 4, BURLAP)
    burlap_weave(img, rng, 16, 16, 40, 32)
    for u, v in ((40, 16), (32, 48)):
        box(img, rng, u, v, 4, 12, 4, BURLAP)
        burlap_weave(img, rng, u, v, u + 16, v + 16)
        fill(img, rng, u, v + 4 + 10, u + 16, v + 16, BURLAP_DARK, 8)  # tied-off hands
    for u, v in ((0, 16), (16, 48)):
        box(img, rng, u, v, 4, 12, 4, WOOD, 10)
        for y in range(v + 4, v + 16):
            for x in range(u, u + 16):
                if x % 4 == 1:
                    img.putpixel((x, y), noisy(rng, WOOD_DARK, 6))  # grain

    # Face (front of the head: 8..16, 8..16): stitched X eyes and a stitched mouth.
    for cx, cy in ((10, 11), (13, 11)):
        for dx, dy in ((-1, -1), (0, 0), (1, 1), (-1, 1), (1, -1)):
            if 8 <= cx + dx < 16:
                img.putpixel((cx + dx, cy + dy), STITCH + (255,))
    for x in range(10, 14):
        img.putpixel((x, 14), STITCH + (255,))
    for x in (10, 12):
        img.putpixel((x, 13), STITCH + (255,))
        img.putpixel((x + 1, 15), STITCH + (255,))

    # Target on the chest (front of the body: 20..28, 20..32), centered at (24, 24).
    for y in range(20, 30):
        for x in range(20, 28):
            r = ((x + 0.5 - 24) ** 2 + (y + 0.5 - 24) ** 2) ** 0.5
            if r <= 3.6:
                ring = int(r / 1.2)
                img.putpixel((x, y), (RED if ring % 2 == 0 else WHITE) + (255,))

    # Rope belt across the body (row v + 4 + 9 on every face).
    for x in range(16, 40):
        img.putpixel((x, 29), noisy(rng, ROPE, 10))
        if x % 2 == 0:
            img.putpixel((x, 30), noisy(rng, ROPE, 10))

    path = os.path.join(TEX, "entity", "training_dummy.png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    return path


def item():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.putpixel

    def rect(x0, y0, x1, y1, color):
        for y in range(y0, y1):
            for x in range(x0, x1):
                px((x, y), color + (255,))

    rect(7, 9, 9, 15, WOOD)            # pole
    rect(4, 14, 12, 16, (120, 120, 120))  # stone base
    rect(4, 5, 12, 10, BURLAP)        # body
    rect(2, 6, 4, 8, BURLAP)          # arms
    rect(12, 6, 14, 8, BURLAP)
    rect(5, 0, 11, 5, BURLAP)         # head
    rect(6, 6, 10, 9, WHITE)          # target
    rect(7, 7, 9, 8, RED)
    px((6, 2), STITCH + (255,))       # eyes
    px((9, 2), STITCH + (255,))
    rect(4, 9, 12, 10, ROPE)          # belt
    # outline
    outline = (60, 44, 26, 255)
    src = img.copy()
    for y in range(16):
        for x in range(16):
            if src.getpixel((x, y))[3] == 0 and any(
                0 <= x + dx < 16 and 0 <= y + dy < 16 and src.getpixel((x + dx, y + dy))[3] > 0
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))
            ):
                px((x, y), outline)

    path = os.path.join(TEX, "item", "training_dummy.png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    return path


if __name__ == "__main__":
    print(entity())
    print(item())
