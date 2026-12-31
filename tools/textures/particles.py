"""Sprites for the mod's own particles (drawn by client/particle/*):

  blood_0..3          8x8   drops of blood (Sangramento, finishers, the special weapons, altars)
  reaper_soul_0..7    16x16 a violet soul wisp burning out (Ceifadora)
  abyss_sweep_0..6    64x64 a black-and-crimson crescent around the wielder (Lâmina do Abismo)
  abyss_mote_0..5     8x8   a flake of black fire (Lâmina do Abismo: the arc and the Fúria)
  amber_ember_0..3    8x8   an amber ember cooling down (Rompe-Terra)
  impact_ring_0..6    32x32 a golden shock ring with sparks (the finishers' blows)
  reaper_slash_0..3   64x64 the Corte Ceifador's crescent, tips trailing back (Ceifadora)
  atomic_cut_0..5     64x64 a white-and-cyan line of a cut (Katana Atômica)
  atomic_circle_0     128   the Átomo's circle on the ground, with its orbits (Katana Atômica)
  atomic_spark_0..3   8x8   a cyan star (Katana Atômica)
  dragon_flame_0..7   16x16 violet dragon fire (Alabarda do Dragão)
  thunder_arc_0..7    16x16 a jagged electric arc (Martelo do Trovão)
  sonic_ring_0..4     32x32 a ring of the wave (Besta Sônica)
  crown_glint_0..5    8x8   a golden twinkle (Coroa)
  quake_crack_0..4    128   the cracked ground, glowing and cooling down (Rompe-Terra)
  shock_ring_0..7     64x64 a ring opening on the ground, grey: each use tints it

The trim abilities' (trim_*) are in trim_particles.py. blood_stream and soul_stream reuse the blood and reaper_soul sprites. And their particles/<name>.json. Run from the project root:  python tools/textures/particles.py [sheet.png]
"""
import json
import math
import os
import random
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import trim_particles  # noqa: E402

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


def crescent(frame, frames, half_arc, pal, thick, tears):
    """One frame of a sweep seen from above: the wielder is the centre, up is ahead, the blade goes
    from right to left. Thick near the blade, thin at its tail; torn from the tail on at the end."""
    img = Image.new("RGBA", (64, 64))
    t = (frame + 1) / frames
    head = -half_arc + 2 * half_arc * min(1, t * 2.1)       # where the blade is
    tail = -half_arc + 2 * half_arc * max(0, (t - 0.45) * 1.25)
    fade = max(0, t - 0.5) / 0.6
    for y in range(64):
        for x in range(64):
            dx, dy = x + 0.5 - 32, 32 - (y + 0.5)
            r, a = math.hypot(dx, dy), -math.degrees(math.atan2(dx, dy))
            if not tail <= a <= head:
                continue
            k = (a - tail) / max(1, head - tail)             # 0 tail .. 1 blade
            w = thick * (1 - 0.55 * fade) * math.sin(math.pi * min(1, 0.04 + k * 0.96) ** 0.55 * 0.93)
            out = 31.2 - 1.2 * (1 - k)
            if w <= 0.6 or not out - w <= r <= out:
                continue
            v = (r - (out - w)) / w                          # 0 inner edge .. 1 outer edge
            streak = math.sin(r * 2.1 + a * 0.03)
            if fade > 0 and (x * 7 + y * 13 + frame * 5) % 11 < tears * fade * (1.3 - k):
                continue
            if v < 0.45 and streak > 0.55 - fade and k < 0.8:
                continue                                     # motion streaks in the shadow
            i = 4 if v > 0.9 and k > 0.25 else 3 if v > 0.74 else 2 if v > 0.56 else 1 if v > 0.3 else 0
            img.putpixel((x, y), pal[max(0, i - int(fade * 1.6))])
    return img


def abyss_sweep():
    pal = [rgb(0x0A0204), rgb(0x2A0308), rgb(0x7A0A12), rgb(0xD01C24), rgb(0xFF8A6A)]
    return [crescent(f, 7, 95, pal, 15, 9) for f in range(7)]


def flame(size, count, pal, height, width, seed):
    """A tongue of fire burning out."""
    frames, k = [], size / 16
    for f in range(count):
        img = Image.new("RGBA", (size, size))
        life = 1 - f / count
        h, w = (height * (0.55 + 0.45 * life)) * k, (width * (0.35 + 0.65 * life)) * k
        base = size - 3.5 * k - (1 - life) * 3 * k
        for y in range(size):
            for x in range(size):
                py = base - (y + 0.5)
                if not -2.4 * k <= py <= h:
                    continue
                q = max(0, py / h)
                half = w * (1 - q ** 1.25) if py >= 0 else w * math.sqrt(max(0, 1 - (py / (2.4 * k)) ** 2))
                bend = math.sin(f * 1.7 + seed + q * 3.2) * 1.7 * k * q
                d = abs((x + 0.5) - (size / 2 + bend))
                if d > half or half < 0.35:
                    continue
                v = (1 - d / half) * 0.75 + (1 - q) * 0.35 - (1 - life) * 0.55
                if life < 0.4 and (x * 5 + y * 3 + f) % 4 == 0:
                    continue
                img.putpixel((x, y), pal[max(0, min(len(pal) - 1, int(v * len(pal))))])
        frames.append(img)
    return frames


def abyss_mote():
    return flame(8, 6, [rgb(0x0A0204), rgb(0x2A0308), rgb(0x8E0C14), rgb(0xE0282A)], 11, 5, 0.4)


def dragon_flame():
    return flame(16, 8, [rgb(0x2A1140), rgb(0x5E1F9A), rgb(0xA83BDC), rgb(0xEE7CFF), rgb(0xFFE2FF)], 12, 4.6, 1.1)


def reaper_slash():
    black, dark, mid, light, hot = rgb(0x12041E), rgb(0x3A1468), rgb(0x7A2BD0), rgb(0xB57BFF), rgb(0xF2E6FF)
    frames = []
    for f in range(4):
        img = Image.new("RGBA", (64, 64))
        for y in range(64):
            for x in range(64):
                dx, dy = x + 0.5 - 32, y + 0.5
                outer = 4 + 30 * (1 - math.sqrt(max(0, 1 - (dx / 31.5) ** 2)))      # the front edge
                if abs(dx) > 31.4 or dy < outer:
                    continue
                w = 17 * (1 - (abs(dx) / 31.5) ** 1.7)
                w += 4.5 * math.sin(dx * 0.62 + f * 2.1) * (1 - abs(dx) / 32)       # smoke tearing off its back
                v = (dy - outer) / max(0.5, w)
                if v > 1 or w < 0.7:
                    continue
                if v > 0.55 and (x * 3 + y * 5 + f * 7) % 5 == 0:
                    continue
                img.putpixel((x, y), hot if v < 0.12 else light if v < 0.25 else mid if v < 0.45 else dark if v < 0.75 else black)
        frames.append(img)
    return frames


def atomic_cut():
    white, pale, cyan, blue = rgb(0xFFFFFF), rgb(0xDDFBFF), rgb(0x45C8F5), rgb(0x6B4EAE)
    frames = []
    for f, (start, end, half) in enumerate(((0, .55, 1.6), (0, 1, 3.4), (0, 1, 2.6), (.12, 1, 1.7), (.4, 1, 1.1), (.72, 1, .7))):
        img = Image.new("RGBA", (64, 64))
        for x in range(64):
            u = (x + 0.5) / 64
            if not start <= u <= end:
                continue
            q = (u - start) / (end - start)
            h = half * math.sin(math.pi * min(1, 0.03 + q * 0.94)) ** 0.7
            bow = 31.5 - 3.5 * math.sin(math.pi * u)                      # the slightest curve
            for y in range(64):
                d = abs(y + 0.5 - bow)
                if d > h:
                    continue
                v = d / max(0.5, h)
                img.putpixel((x, y), white if v < 0.4 else pale if v < 0.62 else cyan if v < 0.86 else blue)
        if f in (1, 2, 3):                                               # splinters of light off the line
            for i in range(7):
                x = (i * 9 + f * 4 + 5) % 62
                y = int(31.5 - 3.5 * math.sin(math.pi * x / 64) + (-1) ** i * (half + 1 + f * (1 + i % 3)))
                img.putpixel((x, y), pale if i % 2 else cyan)
                img.putpixel((x + 1, y), cyan)
        frames.append(img)
    return frames


def atomic_circle():
    n, c = 128, 64
    img = Image.new("RGBA", (n, n))
    pale, cyan, deep, violet = 0xDDFBFF, 0x45C8F5, 0x2A7FC0, 0xB58CFF
    for y in range(n):
        for x in range(n):
            dx, dy = x + 0.5 - c, y + 0.5 - c
            r, a = math.hypot(dx, dy), math.degrees(math.atan2(dy, dx)) % 360
            if 61.5 <= r <= 63.6:
                img.putpixel((x, y), rgb(pale if 62.2 <= r <= 63.2 else cyan, 255))
            elif 57.6 <= r <= 58.9 and a % 45 > 7:
                img.putpixel((x, y), rgb(cyan, 210))
            elif 58.9 < r < 61.5 and a % 15 < 1.6:
                img.putpixel((x, y), rgb(cyan, 230))
            elif r < 57.6:                                               # the three orbits and the nucleus
                for i in range(3):
                    t = math.radians(i * 60 + 30)
                    u, v = dx * math.cos(t) + dy * math.sin(t), -dx * math.sin(t) + dy * math.cos(t)
                    e = math.hypot(u / 55, v / 19)
                    if abs(e - 1) < 0.026 + 0.03 * abs(v) / 19:
                        img.putpixel((x, y), rgb(violet if i == 1 else cyan, 150))
                if r < 4.2:
                    img.putpixel((x, y), rgb(pale if r < 2.4 else deep, 200))
    for i in range(3):                                                   # an electron on each orbit
        t, s = math.radians(i * 60 + 30), math.radians(40 + i * 115)
        u, v = 55 * math.cos(s), 19 * math.sin(s)
        ex, ey = c + u * math.cos(t) - v * math.sin(t), c + u * math.sin(t) + v * math.cos(t)
        for y in range(int(ey) - 3, int(ey) + 4):
            for x in range(int(ex) - 3, int(ex) + 4):
                d = math.hypot(x + 0.5 - ex, y + 0.5 - ey)
                if d <= 2.9:
                    img.putpixel((x, y), rgb(pale if d < 1.7 else cyan, 255))
    return [img]


def star(pal, radii):
    """A four-point twinkle, one frame per radius."""
    frames = []
    for r in radii:
        img = Image.new("RGBA", (8, 8))
        for y in range(8):
            for x in range(8):
                dx, dy = abs(x + 0.5 - 4), abs(y + 0.5 - 4)
                d = min(dx, dy) * 2.6 + max(dx, dy)
                if d <= r + 1.4:
                    v = d / (r + 1.4)
                    img.putpixel((x, y), pal[0] if v < 0.55 else pal[1] if v < 0.8 else pal[2])
        frames.append(img)
    return frames


def atomic_spark():
    return star([rgb(0xFFFFFF), rgb(0x8EE9FF), rgb(0x45C8F5)], (3.4, 2.7, 1.9, 1.0))


def crown_glint():
    return star([rgb(0xFFFBE0), rgb(0xF6D45E), rgb(0xE0AE34)], (1.0, 2.2, 3.5, 2.8, 1.9, 0.9))


def thunder_arc():
    white, pale, cyan, blue = rgb(0xFFFFFF), rgb(0xD6F6FF), rgb(0x57D6FF), rgb(0x2C7BE0)
    rnd = random.Random(7)
    frames = []
    for f in range(8):
        img = Image.new("RGBA", (16, 16))
        core = []

        def bolt(x, y, dx, steps):
            for _ in range(steps):
                nx, ny = x + dx * rnd.uniform(0.2, 1) * rnd.choice((-1, 1, 1)) * 2.6, y + rnd.uniform(1.8, 3.2)
                n = int(max(abs(nx - x), abs(ny - y)) * 2) + 1
                core.extend((int(x + (nx - x) * i / n), int(y + (ny - y) * i / n)) for i in range(n))
                x, y = nx, ny
            return x, y

        side = 1 if f % 2 else -1
        mx, my = bolt(8 - side * 3, 1, side, 3)
        bolt(mx, my, side, 3)
        bolt(mx, my, -side, 2)
        core = [(x, y) for x, y in core if 0 <= x < 16 and 0 <= y < 16]
        for x, y in core:
            for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                p = (x + ox, y + oy)
                if 0 <= p[0] < 16 and 0 <= p[1] < 16 and p not in core:
                    img.putpixel(p, cyan if (p[0] + p[1]) % 3 else blue)
        for x, y in core:
            img.putpixel((x, y), white if y < 11 else pale)
        frames.append(img)
    return frames


def sonic_ring():
    white, pale, teal, deep = rgb(0xFFFFFF), rgb(0xD8FFFF), rgb(0x6CEFEF), rgb(0x1A7F88)
    frames = []
    for f in range(5):
        img = Image.new("RGBA", (32, 32))
        r, thick = 7 + 8.2 * (f / 4) ** 0.7, 3.4 - f * 0.55
        for y in range(32):
            for x in range(32):
                dx, dy = x + 0.5 - 16, y + 0.5 - 16
                d, a = math.hypot(dx, dy), math.atan2(dy, dx)
                rr = r + math.sin(a * 8 + f * 1.4) * 0.55               # the ring trembles
                if f >= 3 and math.sin(a * 6 + f) > 1.5 - 0.45 * (f - 1.6):
                    continue
                v = (d - (rr - thick)) / thick
                if 0 <= v <= 1:
                    img.putpixel((x, y), (white if f < 2 else pale) if v > 0.72 else teal if v > 0.38 else deep)
                elif f >= 1 and abs(d - rr * 0.55) < 0.5 and math.sin(a * 6 + f * 2) > 0:
                    img.putpixel((x, y), deep)
        frames.append(img)
    return frames


def shock_ring():
    frames = []
    for f in range(8):
        img = Image.new("RGBA", (64, 64))
        t = (f + 1) / 8
        r, thick = 31.4 * (1 - (1 - t) ** 1.9), 8.5 * (1 - t) ** 0.8 + 1.2
        for y in range(64):
            for x in range(64):
                dx, dy = x + 0.5 - 32, y + 0.5 - 32
                d, a = math.hypot(dx, dy), math.atan2(dy, dx)
                w = thick * (0.72 + 0.28 * math.sin(a * 9 + 0.7) * math.sin(a * 4 + 2))   # an uneven tail
                v = (d - (r - w)) / w
                if not 0 <= v <= 1:
                    continue
                if t > 0.6 and math.sin(a * 7 + 1.1) * math.sin(a * 3) > 1.35 - t:
                    continue
                g = 255 if v > 0.75 else 205 if v > 0.45 else 145
                img.putpixel((x, y), (g, g, g, int((255 if v > 0.45 else 190) * (1 - 0.55 * max(0, t - 0.4)))))
        frames.append(img)
    return frames


def quake_crack():
    """Thin jagged cracks: a dark lip of broken ground with the glow inside, going out from the tips in."""
    n, c = 128, 64
    rnd = random.Random(23)
    dist = {}                                                            # pixel -> how far from the crack's middle (1 = its lip)

    def crack(x, y, a, length, w):
        gone, left = 0.0, rnd.uniform(4, 9)
        drift = a
        while gone < length:
            x, y, gone, left = x + math.cos(a) * 0.5, y + math.sin(a) * 0.5, gone + 0.5, left - 0.5
            if left <= 0:                                                # straight stretches with sharp corners
                a, left = drift + rnd.uniform(-0.75, 0.75), rnd.uniform(4, 10)
                if w > 1.4 and rnd.random() < 0.42:
                    crack(x, y, a + rnd.choice((-1, 1)) * rnd.uniform(0.7, 1.2), (length - gone) * 0.55, w * 0.62)
            ww = w * max(0, 1 - gone / length) ** 0.8 + 0.75
            for py in range(int(y - ww - 1), int(y + ww + 2)):
                for px in range(int(x - ww - 1), int(x + ww + 2)):
                    d = math.hypot(px + 0.5 - x, py + 0.5 - y) / ww
                    if d <= 1 and 0 <= px < n and 0 <= py < n:
                        dist[px, py] = min(dist.get((px, py), 9), d)

    for i in range(8):
        crack(c, c, i * math.tau / 8 + rnd.uniform(-0.22, 0.22), rnd.uniform(48, 66), 2.6)
    lip = (rgb(0x2B1608), rgb(0x3B2010))
    glow = [[0xFFE9A8, 0xF2921C], [0xFFC24A, 0xE07A12], [0xF2921C, 0xB04E08], [0xC45A0A, 0x7A2E04], [0x6A2A08, 0x3A1806]]
    frames = []
    for f, (hot, warm) in enumerate(glow):
        img = Image.new("RGBA", (n, n))
        for (x, y), d in dist.items():
            out = math.hypot(x - c, y - c) / c
            core = 0.62 - 0.07 * f - 0.28 * out
            img.putpixel((x, y), rgb(hot) if d < core * 0.5 else rgb(warm) if d < core else lip[(x * 3 + y * 5) % 4 == 0])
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


def impact_ring():
    """White-hot core, then a gold ring opening and breaking up, with sparks flying past it."""
    white, pale, gold, deep = rgb(0xFFFFFF), rgb(0xFFF0B0), rgb(0xFFC23C), rgb(0xC8761A)
    frames = []
    for f in range(7):
        img = Image.new("RGBA", (32, 32))
        r, thick = 3.5 + 11.5 * (1 - (1 - f / 6) ** 2), 3.4 - 0.42 * f
        for y in range(32):
            for x in range(32):
                dx, dy = x + 0.5 - 16, y + 0.5 - 16
                d, a = math.hypot(dx, dy), math.atan2(dy, dx)
                if f >= 3 and math.sin(a * 5 + 1.3) > 1.35 - 0.3 * (f - 2):  # the ring breaking up
                    continue
                k = abs(d - r) / max(0.7, thick / 2)
                if k <= 1:
                    img.putpixel((x, y), (white if f < 2 else pale) if k < 0.4 else gold if k < 0.8 else deep)
                elif f < 2 and d < r:
                    img.putpixel((x, y), white if f == 0 else pale)
        if 0 < f < 6:  # sparks along eight rays, ahead of the ring
            for i in range(8):
                a = i * math.pi / 4 + 0.35
                for q in range(max(1, 4 - f // 2)):
                    d = r + 1.5 + q
                    x, y = int(16 + math.cos(a) * d), int(16 + math.sin(a) * d)
                    if 0 <= x < 32 and 0 <= y < 32:
                        img.putpixel((x, y), pale if q == 0 else gold)
        frames.append(img)
    return frames


SETS = {f.__name__: f for f in (blood, reaper_soul, abyss_sweep, abyss_mote, amber_ember, impact_ring, reaper_slash, atomic_cut,
                                atomic_circle, atomic_spark, dragon_flame, thunder_arc, sonic_ring, crown_glint, quake_crack, shock_ring)}
SETS.update({f.__name__: f for f in trim_particles.ALL})
SETS["trim_flame"] = lambda: trim_particles.trim_flame(flame)
# Particles that move in another way with the sprites of an existing one.
SHARED = {"blood_stream": "blood", "soul_stream": "reaper_soul"}


def main():
    os.makedirs(TEX, exist_ok=True)
    sheet_parts = []
    for name, fn in SETS.items():
        frames = fn()
        names = []
        for i, img in enumerate(frames):
            img.save(os.path.join(TEX, f"{name}_{i}.png"))
            names.append(f"betterpvp:{name}_{i}")
        for other in [name] + [k for k, v in SHARED.items() if v == name]:
            with open(os.path.join(A, "particles", other + ".json"), "w", encoding="utf-8", newline="\n") as fh:
                fh.write(json.dumps({"textures": names}, indent=2) + "\n")
        sheet_parts.append(frames)
    if len(sys.argv) > 1:
        cell = 96
        sheet = Image.new("RGBA", (cell * 8, cell * len(sheet_parts)), (40, 44, 52, 255))
        for r, frames in enumerate(sheet_parts):
            for c, img in enumerate(frames[:8]):
                sheet.alpha_composite(img.resize((cell - 8, cell - 8), Image.NEAREST), (c * cell + 4, r * cell + 4))
        sheet.save(sys.argv[1])
    print("ok")


if __name__ == "__main__":
    main()
