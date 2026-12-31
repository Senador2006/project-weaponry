"""Sprites of the trim abilities' particles (v1.4.0), written by particles.py with the others.

Most are greys: each use tints them with the colour of its trim or its ability.

  trim_circle_0      128   the magic circle under whoever casts
  trim_target_0      128   the Canhão Orbital's mark
  trim_clock_0       128   the clock face on the ground (Olho do Tempo)
  trim_dash_0        16    one tile of the edge of an area
  trim_hex_0..1      32    a plate of a shield (Protetor, Guarda Perfeita)
  trim_wind_0..3     64    gusts around a centre: the game spins them (Duna, Fluxo, Nevasca...)
  trim_ray_0..1      16    a slice of a beam: its glow and its white core
  trim_mote_0..3     8     a glowing speck
  trim_flame_0..7    16    fire
  trim_symbol_NN     16    the symbol over the head, one per kind of ability (trim/TrimSymbol, same order)
  trim_wave_0..3     64    the Costa's wall of water, seen from the front
  trim_leaf_0..3, trim_snow_0..2, trim_confetti_0..2, trim_water_0..2, trim_heart_0   small pieces, in their colours
"""
import math
import random

from PIL import Image


def rgb(h, a=255):
    return (h >> 16 & 255, h >> 8 & 255, h & 255, a)


def grey(v, a=255):
    return (v, v, v, a)


def plot(n, fn):
    img = Image.new("RGBA", (n, n))
    for y in range(n):
        for x in range(n):
            c = fn(x, y, x + 0.5 - n / 2, y + 0.5 - n / 2)
            if c:
                img.putpixel((x, y), c)
    return img


def segment(dx, dy, x0, y0, x1, y1):
    """How far (dx, dy) is from the segment."""
    vx, vy = x1 - x0, y1 - y0
    t = max(0, min(1, ((dx - x0) * vx + (dy - y0) * vy) / (vx * vx + vy * vy)))
    return math.hypot(dx - x0 - vx * t, dy - y0 - vy * t)


def trim_circle():
    star = [(math.cos(math.radians(a)) * 44, math.sin(math.radians(a)) * 44) for a in range(-90, 270, 60)]
    lines = [(*star[i], *star[(i + 2) % 6]) for i in range(6)]

    def at(x, y, dx, dy):
        r, a = math.hypot(dx, dy), math.degrees(math.atan2(dy, dx)) % 360
        if 61 <= r <= 63.6:
            return grey(255)
        if 56.6 <= r <= 58 or 44 <= r <= 45.4:
            return grey(225, 235)
        if 46.6 <= r < 55.6:                                     # the runes: 24 cells, each its own strokes
            cell, u = int(a // 15), a % 15
            seed = cell * 7919 % 101
            v = (r - 46.6) / 9
            if 3.4 < u < 11.6 and 0.12 < v < 0.9:
                stem = 3.4 < u < 5.4 if seed % 2 else 6.4 < u < 8.6
                bar = abs(v - (0.25 + 0.5 * (seed % 5) / 4)) < 0.11
                tick = seed % 3 == 0 and u > 9.6 and v > 0.5
                if stem or bar or tick:
                    return grey(255, 230)
            return None
        if r < 44:
            if min(segment(dx, dy, *ln) for ln in lines) < 0.95:
                return grey(240, 220)
            if 11.5 <= r <= 13 or r < 3:
                return grey(255, 220)
            if r < 11.5 and (abs(dx) < 0.8 or abs(dy) < 0.8):
                return grey(210, 170)
        return None
    return [plot(128, at)]


def trim_target():
    def at(x, y, dx, dy):
        r, a = math.hypot(dx, dy), math.degrees(math.atan2(dy, dx)) % 360
        q = min(a % 90, 90 - a % 90)                              # 0 on the axes
        if 58 <= r <= 63.4:
            return grey(255) if q > 9 else None
        if 52 <= r <= 53.8:
            return grey(215, 220)
        if 34 <= r <= 37.4 and a % 30 > 6:
            return grey(255, 240)
        if 46 <= r <= 52 and a % 10 < 2:
            return grey(230, 220)
        side = min(abs(dx), abs(dy))
        if side < 1.4 and 12 < r < 62:
            return grey(255)
        if 40 < r < 58 and q < 9 and side < (58 - r) * 0.42:      # arrows pointing in
            return grey(255)
        if 14 <= r <= 16.6:
            return grey(255)
        if r < 4.4:
            return grey(255)
        return None
    return [plot(128, at)]


def trim_clock():
    def at(x, y, dx, dy):
        r, a = math.hypot(dx, dy), math.degrees(math.atan2(dx, -dy)) % 360
        if 61 <= r <= 63.6 or 57 <= r <= 58.2:
            return grey(255)
        hour = min(a % 30, 30 - a % 30)
        off = abs(math.sin(math.radians(hour)) * r)
        if 46 <= r <= 57:
            wide = 2.6 if round(a / 30) % 3 == 0 else 1.1
            if off < wide:
                return grey(255)
        if 54 <= r <= 57 and min(a % 6, 6 - a % 6) < 0.9:
            return grey(210, 200)
        if segment(dx, dy, 0, 0, 0, -42) < 1.5 or segment(dx, dy, 0, 0, 24, 14) < 2.1:
            return grey(255)
        if r < 4.4:
            return grey(255)
        if 27 <= r <= 28.2:
            return grey(200, 170)
        teeth = 20 + (2.4 if a % 36 < 18 else 0)                  # a cog behind the hands
        if teeth - 1.5 <= r <= teeth:
            return grey(205, 170)
        return None
    return [plot(128, at)]


def trim_dash():
    return [plot(16, lambda x, y, dx, dy: grey(255) if abs(dy) < 1.1 and abs(dx) < 7.2 else
                 grey(205, 200) if 1.1 <= abs(dy) < 2 and abs(dx) < 6 else
                 grey(255, 230) if -5 < dy < -2 and abs(dx) < (dy + 5.4) * 0.8 else None)]


def trim_hex():
    def plate(fill):
        def at(x, y, dx, dy):
            d = max(abs(dx), abs(dx) * 0.5 + abs(dy) * 0.866)
            if d > 15.4:
                return None
            if d > 13.4:
                return grey(255)
            if 10 < d <= 11.2:
                return grey(215, 170 if fill else 90)
            shine = (dx + dy) % 13
            return grey(255, 100 if fill else 60) if shine < 3 else grey(190, 62 if fill else 26)
        return at
    return [plot(32, plate(True)), plot(32, plate(False))]


def trim_wind():
    frames = []
    for f in range(4):
        rnd = random.Random(40 + f)
        arcs = []
        for i in range(9):
            r = 30.5 - i * 2.9 - rnd.random()
            arcs.append((r, rnd.uniform(0, 360), rnd.uniform(70, 160) * (0.65 + 0.35 * r / 30), rnd.uniform(1.0, 2.3)))

        def at(x, y, dx, dy):
            r, a = math.hypot(dx, dy), math.degrees(math.atan2(dy, dx)) % 360
            best = 0
            for rr, start, length, w in arcs:
                k = ((a - start) % 360) / length                   # 0 tail .. 1 head
                if k > 1:
                    continue
                half = w * math.sin(math.pi * k ** 1.4) ** 0.8
                d = abs(r - (rr + 1.2 * k))
                if half > 0.35 and d < half:
                    best = max(best, (1 - d / half) * 0.4 + 0.6 * k)
            return grey(int(190 + 65 * best), int(90 + 150 * best)) if best > 0.06 else None
        frames.append(plot(64, at))
    return frames


def trim_ray():
    glow = plot(16, lambda x, y, dx, dy: grey(255, int(235 * max(0, 1 - abs(dx) / 7.6) ** 1.7)) if abs(dx) < 7.5 else None)
    core = plot(16, lambda x, y, dx, dy: grey(255, 255 if abs(dx) < 1 else 120) if abs(dx) < 2 else None)
    return [glow, core]


def trim_mote():
    out = []
    for r in (3.4, 2.8, 2.0, 1.2):
        out.append(plot(8, lambda x, y, dx, dy, r=r: grey(255) if math.hypot(dx, dy) < r * 0.5 else
                        grey(225, 220) if math.hypot(dx, dy) < r * 0.8 else grey(200, 110) if math.hypot(dx, dy) < r + 0.25 else None))
    return out


def trim_flame(flame):
    return flame(16, 8, [grey(95), grey(140), grey(190), grey(232), grey(255)], 12.5, 4.8, 2.3)


# '#' white, '+' light, 'o' dark; a six-wide drawing is mirrored. The outline is added around it.
SYMBOLS = {
    "star": ["......", ".....#", ".....#", "....##", "....#+", "######", ".###++", "..##++", "..##++", ".###+#", ".##..+", ".#...."],
    "wave": ["............", "....####....", "..###++##...", ".##+...+##..", ".#+.....+#..", "##...##..#..", "#+..#++.##..", "#+..#+......",
             "##..##......", "+##..####..#", ".+###++++###", "..++######++"],
    "eye": ["......", "......", "...###", "..##++", ".##+.o", "##+.oo", "##+.oo", ".##+.o", "..##++", "...###", "......", "......"],
    "paw": ["......", "...##.", "...##.", "##.##.", "##.##.", "+#....", "...###", "..####", ".#####", ".#####", ".###++", "..#+.."],
    "spiral": ["............", "...######...", "..##++++##..", ".##.....+##.", ".#..####.+#.", ".#.##++#..#.", ".#.#+.##..#.", ".#.##....+#.",
               ".##.#####+..", "..##++++....", "...#######..", "............"],
    "ghost": ["....##", "..####", ".#####", ".##oo#", "##ooo#", "##oo##", "######", "####oo", "#####o", "######", "#+##+#", "#..#.."],
    "compass": [".....#", "....##", "....##", "...###", "...###", "+.####", "+.###o", "...+++", "...+++", "....++", "....++", ".....+"],
    "tower": ["##.##.", "##.##.", "######", ".+####", "..####", "..###o", "..###o", "..####", "..#+##", "..####", ".#####", "######"],
    "arrow": [".....#", "....##", "...###", "..####", ".##.##", ".#..##", "....##", "....##", "....+#", "....+#", "..+.++", "..+..+"],
    "heart": ["......", ".###..", "#####.", "##+###", "#+####", "######", "######", ".#####", "..####", "...###", "....##", ".....#"],
    "drop": [".....#", ".....#", "....##", "....##", "...###", "..####", "..####", ".##+##", ".#+###", ".#+###", "..####", "...###"],
    "tusk": ["#.....", "##....", ".##...", ".###..", ".####.", "..####", "..##o#", "..####", "...###", "...#o#", "...###", "....##"],
    "skull": ["...###", ".#####", "######", "######", "#ooo##", "#ooo##", "#oo##o", ".####o", "..####", "..#o#o", "..#o#o", "...+.+"],
    "bolt": [".......####.", "......####..", ".....####...", "....####....", "...########.", "..########..", "......###...", ".....###....",
             "....###.....", "...###......", "..##........", ".#.........."],
    "shield": ["#..###", "######", "##++##", "##+###", "##+###", "##+###", "######", ".#####", ".#####", "..####", "...###", ".....#"],
    "moon": ["....####....", "..#####.....", ".####.......", ".###........", "####......+.", "###......+#+", "###.......+.", "####........",
             ".###........", ".#####....#.", "..#########.", "....#####..."],
    "flame": ["......#.....", ".....##.....", "....###.....", "...####..#..", "..#####.##..", "..########..", ".#########..", ".####++####.",
              ".###++++###.", ".###+oo+###.", "..##+oo+##..", "...######..."],
    "scales": [".....#", ".....#", ".#####", "##...#", "#.#..#", "#.#..#", "#..#.#", "####.#", ".##..#", ".....#", "...###", "..####"],
    "hourglass": [".#####", ".#####", "..#...", "..#+++", "..##++", "...##+", "....##", "...##.", "..##.+", "..#.++", ".#####", ".#####"],
    "snowflake": [".....#", "...#.#", "....##", ".#...#", ".##..#", "...###", "...###", ".##..#", ".#...#", "....##", "...#.#", ".....#"],
    "target": ["...+##", ".##..#", ".#...#", "#.....", "#...##", "###.#.", "###.#.", "#...##", "#.....", ".#...#", ".##..#", "...+##"],
    "swords": ["##....", "###...", ".###..", "..###.", "...###", "....##", "....##", ".#.###", ".####.", "..##..", ".####.", "##..#."],
    "fist": ["............", ".##.##.##...", "########.##.", "#+##+##+###.", "#+##+##+####", "############", "##########+#", "#########++#",
             ".########+#.", "..########..", "..#######...", "..#######..."],
    "mask": ["##....", "######", "######", "#ooo##", "#oooo#", "##oo##", "######", "#o####", "#ooooo", "##oooo", ".###oo", "...###"],
    "horseshoe": ["...###", ".#####", ".##o##", "##o##.", "####..", "#o#...", "###...", "#o#...", "###...", ".#o#..", ".####.", "+###+."],
}


def trim_symbol():
    tones = {"#": grey(255), "+": grey(205), "o": grey(38)}
    out = []
    for name, rows in SYMBOLS.items():
        rows = [r + r[::-1] if len(r) == 6 else r for r in rows]
        assert len(rows) == 12 and all(len(r) == 12 for r in rows), name
        img = Image.new("RGBA", (16, 16))
        cells = {(x + 2, y + 2): tones[c] for y, r in enumerate(rows) for x, c in enumerate(r) if c != "."}
        for x, y in cells:
            for ox in (-1, 0, 1):
                for oy in (-1, 0, 1):
                    if (x + ox, y + oy) not in cells:
                        img.putpixel((x + ox, y + oy), grey(26, 235))
        for p, c in cells.items():
            img.putpixel(p, c)
        out.append(img)
    return out


def trim_wave():
    foam, pale, light, mid, deep = rgb(0xFFFFFF, 245), rgb(0xC9F1FF, 235), rgb(0x6CC7F2, 215), rgb(0x2F86D8, 200), rgb(0x1B52A8, 190)
    frames = []
    for f in range(4):
        def at(x, y, dx, dy, f=f):
            u = dx / 32
            top = 10 + 13 * u * u + 2.2 * math.sin(x * 0.42 + f * 1.6) + 1.2 * math.sin(x * 0.9 - f * 2.1)
            if y < top:
                return foam if y > top - 4 and (x * 7 + y * 11 + f * 5) % 13 == 0 else None    # spray
            v = (y - top) / (64 - top)
            curl = 3.2 + 1.6 * math.sin(x * 0.55 + f)
            if y - top < curl:
                return foam
            if y - top < curl + 2:
                return pale
            streak = math.sin(x * 0.8 + math.sin(y * 0.22 + f * 1.4) * 1.7)
            if streak > 0.86 and v < 0.85:
                return pale if v < 0.4 else light
            if v > 0.88 and (x * 5 + y * 3 + f * 7) % 6 < 3:
                return foam
            return light if v < 0.24 else mid if v < 0.62 else deep
        frames.append(plot(64, at))
    return frames


def pieces(palette, *drawings):
    out = []
    for rows in drawings:
        img = Image.new("RGBA", (8, 8))
        for y, row in enumerate(rows):
            for x, c in enumerate(row):
                if c != ".":
                    img.putpixel((x, y), rgb(palette[c]))
        out.append(img)
    return out


def trim_leaf():
    leaf = ["......#.", "...###o.", "..##o##.", ".##o###.", ".#o###..", ".o###...", "o.......", "........"]
    slim = ["........", ".....##.", "...##o#.", "..#oo#..", ".#o##...", ".o#.....", "o.......", "........"]
    return (pieces({"#": 0x5DB83A, "o": 0x2E6B1E}, leaf) + pieces({"#": 0x86D24F, "o": 0x3F8A2A}, slim)
            + pieces({"#": 0x3C8F36, "o": 0x1E5520}, leaf) + pieces({"#": 0xB9D94A, "o": 0x6B8A24}, slim))


def trim_snow():
    p = {"#": 0xFFFFFF, "+": 0xBFE8FF, "o": 0x86C6F0}
    return pieces(p, ["...+....", ".#.#.#..", "..###...", "+##o##+.", "..###...", ".#.#.#..", "...+....", "........"],
                  ["........", "..+.+...", "...#....", ".+###+..", "...#....", "..+.+...", "........", "........"],
                  ["........", "........", "...#....", "..#+#...", "...#....", "........", "........", "........"])


def trim_confetti():
    p = {"#": 0xFFFFFF, "+": 0xC8C8C8}
    return pieces(p, ["........", ".#####..", ".#####..", ".+++++..", "........", "........", "........", "........"],
                  ["........", "..##....", "..###...", "...##+..", "....#+..", "........", "........", "........"],
                  ["........", "...##...", "..####..", "..###+..", "...+....", "........", "........", "........"])


def trim_water():
    p = {"#": 0x8FDCFF, "+": 0x3F9BE8, "o": 0x2466C0, "w": 0xFFFFFF}
    return pieces(p, ["...#....", "...#....", "..##+...", "..#++...", ".w##+o..", ".w#++o..", ".##++o..", "..++o..."],
                  ["........", "........", "...#....", "..w#+...", "..#++...", "...+....", "........", "........"],
                  ["........", "...##...", "..w#+...", ".w##++..", ".##++o..", "..++o...", "........", "........"])


def trim_heart():
    return pieces({"#": 0xFF5A4A, "+": 0xD02A2E, "w": 0xFFE9A8, "o": 0xF6B53E},
                  [".oo.oo..", "o##o##o.", "ow####o.", "o#####o.", ".o###o..", "..o+o...", "...o....", "........"])


ALL = (trim_circle, trim_target, trim_clock, trim_dash, trim_hex, trim_wind, trim_ray, trim_mote, trim_symbol, trim_wave,
       trim_leaf, trim_snow, trim_confetti, trim_water, trim_heart)
