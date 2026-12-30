"""Vara Orbital (Canhão Orbital, v1.4.0): the rod the ability lends, at rest and with the line out.

A dark shaft bound in amethyst, a golden reel by the hand and a red lens at the tip; at rest the
hook, a small red charge, hangs from it. Run from the project root:  python tools/textures/orbital_rod.py
"""
import os

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "betterpvp", "textures", "item")
PAL = {
    "k": 0x17101F, "d": 0x2C2038, "m": 0x47345C, "l": 0x6C5488,      # the shaft
    "a": 0x7B3FC4, "A": 0xB887F2, "W": 0xEBD6FF,                      # amethyst
    "g": 0x9A6A1E, "G": 0xF2C14E,                                     # the reel
    "r": 0x8E0F1C, "R": 0xFF3B45, "w": 0xFFD9D2,                      # the lens and the charge
    "s": 0xC9B8DC,                                                    # the line
}
ROD = [
    "............rRR.",
    "...........kRwR.",
    "..........kaRRr.",
    ".........kAak...",
    "........kmak....",
    ".......kldk.....",
    "......kldk......",
    ".....kAak.......",
    "....kmak........",
    "...kldkGG.......",
    "..kldkGgG.......",
    ".kldk.gGg.......",
    ".kdkGg..........",
    "kAak............",
    "kak.............",
    ".k..............",
]
# the line hanging from the tip down to the charge
LINE = [(14, 3), (14, 4), (14, 5), (14, 6), (13, 7), (13, 8), (13, 9)]
CHARGE = {(12, 10): "r", (13, 10): "R", (14, 10): "r", (12, 11): "R", (13, 11): "w", (14, 11): "R", (12, 12): "r", (13, 12): "R", (14, 12): "r"}


def draw(cast):
    img = Image.new("RGBA", (16, 16))

    def put(x, y, c):
        v = PAL[c]
        img.putpixel((x, y), (v >> 16 & 255, v >> 8 & 255, v & 255, 255))

    for y, row in enumerate(ROD):
        for x, c in enumerate(row):
            if c != ".":
                put(x, y, c)
    if not cast:
        for x, y in LINE:
            put(x, y, "s")
        for (x, y), c in CHARGE.items():
            put(x, y, c)
    return img


if __name__ == "__main__":
    draw(False).save(os.path.join(OUT, "orbital_rod.png"))
    draw(True).save(os.path.join(OUT, "orbital_rod_cast.png"))
    print("ok")
