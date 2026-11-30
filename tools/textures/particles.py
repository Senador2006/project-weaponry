"""Sprites for the mod's own particles (drawn by client/particle/*):

  blood_0..3          8x8   drops of blood (Sangramento, finishers, the special weapons, altars)
  reaper_soul_0..7    16x16 a violet soul wisp burning out (Ceifadora)
  abyss_sweep_0..7    32x32 a black-and-crimson sweep (Lâmina do Abismo)
  amber_ember_0..3    8x8   an amber ember cooling down (Rompe-Terra)

and their particles/<name>.json. Run from the project root:  python tools/textures/particles.py [sheet.png]
"""
import json
import math
import os
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
A = os.path.join(ROOT, "src", "main", "resources", "assets", "betterpvp")
TEX = os.path.join(A, "textures", "particle")


def rgb(h, a=255):
    return (h >> 16 & 255, h >> 8 & 255, h & 255, a)


def blood():
    dark, mid, light, shine = rgb(0x4E0207), rgb(0x8A0A10), rgb(0xB8141A), rgb(0xF0675E)
    shapes = [
        # round drop
        ["..####..", ".######.", "########", "########", "########", "########", ".######.", "..####.."],
        # falling drop (pointed top)
        ["...##...", "...##...", "..####..", "..####..", ".######.", ".######.", ".######.", "..####.."],
        # small drop
        ["........", "........", "...##...", "..####..", "..####..", "...##...", "........", "........"],
        # splat
        ["#.....#.", ".#.##...", "..####.#", ".######.", "#######.", ".#####..", "..#..#..", ".#....#."],
    ]
    out = []
    for s in shapes:
        img = Image.new("RGBA", (8, 8))
        cells = [(x, y) for y in range(8) for x in range(8) if s[y][x] == "#"]
        ys = [y for _, y in cells]
        y0, y1 = min(ys), max(ys)
        for x, y in cells:
            t = (y - y0) / max(1, y1 - y0)
            c = light if t < 0.35 else mid if t < 0.75 else dark
            img.putpixel((x, y), c)
        # a shine on the upper left of the drop
        top = min(cells, key=lambda p: (p[1], p[0]))
        for p in ((top[0], top[1] + 1), (top[0] - 1, top[1] + 2)):
            if p in cells:
                img.putpixel(p, shine)
        out.append(img)
    return out


def reaper_soul():
    pal = [rgb(0x3E107A), rgb(0x6A2FD0), rgb(0x9C5CFF), rgb(0xC8A2FF), rgb(0xF4ECFF)]
    frames = []
    for f in range(8):
        img = Image.new("RGBA", (16, 16))
        life = 1 - f / 8               # 1 -> burning, 0 -> gone
        h = 5 + 7 * life               # flame height
        w = 2.2 + 2.6 * life           # half width at the base
        cy = 11.5
        sway = math.sin(f * 1.3) * 1.2
        for y in range(16):
            for x in range(16):
                py = cy - (y + 0.5)    # height above the base centre
                if py < -3 or py > h:
                    continue
                k = py / h if py > 0 else 0
                half = w * (1 - k ** 1.6) if py >= 0 else w * math.sqrt(max(0, 1 - (py / 3) ** 2))
                dx = (x + 0.5) - (8 + sway * k)
                if abs(dx) > half:
                    continue
                core = 1 - abs(dx) / max(0.01, half)
                v = core * 0.7 + (1 - k) * 0.35 + life * 0.15
                if f >= 6 and (x + y + f) % 3 == 0:
                    continue           # breaking apart
                img.putpixel((x, y), pal[max(0, min(4, int(v * 4.2)))])
        # the face of the soul: two dark eyes while it's whole
        if f < 4:
            for ex in (7, 9):
                img.putpixel((ex, 10), pal[0])
        frames.append(img)
    return frames


def abyss_sweep():
    black, dark, mid, red, hot = rgb(0x0A0204), rgb(0x3A0408), rgb(0x7A0A12), rgb(0xC81A22), rgb(0xFF6A50)
    frames = []
    for f in range(8):
        img = Image.new("RGBA", (32, 32))
        head = min(105, -60 + 230 * (f + 1) / 8)   # leading angle of the arc (degrees, 0 = up)
        tail = max(-105, head - 110 - f * 8) if f < 5 else -105 + (f - 4) * 40
        r_out, r_in = 15.0, 15.0 - (7.5 - f * 0.7)
        for y in range(32):
            for x in range(32):
                dx, dy = x + 0.5 - 16, 25 - (y + 0.5)
                r = math.hypot(dx, dy)
                if not r_in <= r <= r_out:
                    continue
                a = math.degrees(math.atan2(dx, dy))   # 0 = up, +90 = right
                if not tail <= a <= head:
                    continue
                t = (a - tail) / max(1, head - tail)   # 0 trailing .. 1 leading
                rr = (r - r_in) / max(0.5, r_out - r_in)
                if f >= 5 and (x * 7 + y * 3 + f) % 4 == 0 and t < 0.5:
                    continue                           # the trail tearing up
                if t > 0.88:
                    c = hot if rr > 0.4 else red
                elif rr > 0.75:
                    c = red if t > 0.35 else mid
                elif rr > 0.4:
                    c = mid if t > 0.25 else dark
                else:
                    c = dark if t > 0.3 else black
                img.putpixel((x, y), c)
        frames.append(img)
    return frames


def amber_ember():
    pal = [rgb(0x7A2E04), rgb(0xC45A0A), rgb(0xF2921C), rgb(0xFFD36A), rgb(0xFFF6D0)]
    frames = []
    for f, r in enumerate((3.2, 2.6, 1.9, 1.2)):
        img = Image.new("RGBA", (8, 8))
        for y in range(8):
            for x in range(8):
                d = math.hypot(x + 0.5 - 4, y + 0.5 - 4)
                if d <= r:
                    k = 1 - d / r
                    v = k * 4.2 - f * 0.6
                    img.putpixel((x, y), pal[max(0, min(4, int(v)))])
        # a cross-shaped twinkle on the first frames
        if f < 2:
            for p in ((4, 0), (4, 7), (0, 4), (7, 4)):
                img.putpixel(p, pal[2])
        frames.append(img)
    return frames


SETS = {"blood": blood, "reaper_soul": reaper_soul, "abyss_sweep": abyss_sweep, "amber_ember": amber_ember}


def main():
    os.makedirs(TEX, exist_ok=True)
    sheet_parts = []
    for name, fn in SETS.items():
        frames = fn()
        names = []
        for i, img in enumerate(frames):
            img.save(os.path.join(TEX, f"{name}_{i}.png"))
            names.append(f"betterpvp:{name}_{i}")
        with open(os.path.join(A, "particles", name + ".json"), "w", encoding="utf-8", newline="\n") as fh:
            fh.write(json.dumps({"textures": names}, indent=2) + "\n")
        sheet_parts.append(frames)
    if len(sys.argv) > 1:
        cell = 96
        sheet = Image.new("RGBA", (cell * 8, cell * len(sheet_parts)), (40, 44, 52, 255))
        for r, frames in enumerate(sheet_parts):
            for c, img in enumerate(frames):
                sheet.alpha_composite(img.resize((cell - 8, cell - 8), Image.NEAREST), (c * cell + 4, r * cell + 4))
        sheet.save(sys.argv[1])
    print("ok")


if __name__ == "__main__":
    main()
