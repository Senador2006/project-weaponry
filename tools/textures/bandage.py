"""Generates the Bandagem item texture (16x16, v0.3.0): a roll of cloth bandage with a loose end
trailing off, and a small red cross on the roll.

Run from the project root:  python tools/textures/bandage.py [preview.png]
"""
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "betterpvp", "textures", "item")

COLORS = {
    "o": (70, 62, 56),      # outline
    "w": (238, 232, 218),   # cloth
    "h": (255, 252, 244),   # cloth highlight
    "s": (198, 188, 170),   # cloth shade
    "d": (160, 148, 128),   # cloth deep shade / roll layers
    "c": (150, 130, 110),   # roll core
    "r": (196, 36, 36),     # red cross
    "R": (150, 22, 22),     # red cross shade
}

PIXELS = [
    "................",
    "................",
    "....oooooo......",
    "...ohhwwwwo.....",
    "..ohwwwrwwso....",
    "..owwwrrrwso....",
    "..owwwwrRwso....",
    "..owdddwwwsoooo.",
    "..odcccdwwsowwso",
    "..odcocdwsowwso.",
    "..odcccdssowso..",
    "...oddddsoowso..",
    "....ooooo.owso..",
    "..........oso...",
    "...........o....",
    "................",
]


def bandage():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(PIXELS):
        for x, ch in enumerate(row):
            if ch in COLORS:
                img.putpixel((x, y), COLORS[ch] + (255,))
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    img = bandage()
    img.save(os.path.join(OUT, "bandage.png"))
    if len(sys.argv) > 1:
        bg = Image.new("RGBA", img.size, (198, 198, 198, 255))
        bg.alpha_composite(img)
        bg.resize((img.width * 16, img.height * 16), Image.NEAREST).save(sys.argv[1])


if __name__ == "__main__":
    main()
