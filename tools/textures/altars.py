"""Generates the textures of the specialised altars (16x16, v0.4.0). Each one uses the Altar de Sangue's
shape (block model parent) with its own side, top and bottom:

  reaper_altar  Altar do Ceifador (Ceifadora): deepslate tiles with glowing sculk veins climbing the
                sides; the basin holds a pool of sculk with soul lights.
  abyss_altar   Altar do Abismo (Lâmina do Abismo): blackstone bricks split by glowing ember cracks;
                the basin is a black void ringed in red.
  royal_altar   Altar Real (Coroa): white quartz bricks with gold mortar and a gold band; the basin is
                a gold rim around a diamond.
  earth_altar   Altar da Terra (Rompe-Terra): tuff bricks split by amber fissures under a copper band;
                the basin is a glowing amber pool with copper rivets.
  thunder_altar Altar do Trovão (Martelo do Trovão): polished andesite veined with oxidized copper; the
                basin is a copper bowl crackling with blue sparks.
  echo_altar    Altar do Eco (Besta Sônica): polished deepslate with sculk-cyan sound rings; the basin is
                a sculk catalyst eye pulsing cyan.
  dragon_altar  Altar do Dragão (Alabarda do Dragão): end stone bricks under a purpur band with magenta
                glints; the basin is a void pool with an egg-shaped glint.
  wind_altar    Altar do Vento (Katana Atômica, v1.2.0): bamboo mosaic with jade wind swirls and a
                lacquered red band; the basin is a pale green vortex with cherry petals.

(The Altar de Sangue itself, the Tridente de Sangue's, is in blood_altar.py.)

Run from the project root:  python tools/textures/altars.py [preview.png]
"""
import os
import random
import sys

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
BLOCKS = os.path.join(ROOT, "src", "main", "resources", "assets", "betterpvp", "textures", "block")


def rgba(*c):
    return (*c, 255)


def pick(rng, palette):
    return palette[rng.randrange(1, len(palette))] if rng.random() < 0.85 else palette[0]


def bricks(rng, palette, mortar, rows=((0, 4, 0), (4, 8, 4), (8, 12, 0), (12, 16, 4)), width=8):
    img = Image.new("RGBA", (16, 16))
    for y0, y1, shift in rows:
        for y in range(y0, y1):
            for x in range(16):
                edge = y == y0 or (x + shift) % width == 0
                img.putpixel((x, y), mortar if edge else pick(rng, palette))
    return img


def basin(rng, palette, mortar, pool):
    """Stone rim (2 px) around a round pool; pool(d) gives the colour at distance d from the centre."""
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            rim = x < 2 or x > 13 or y < 2 or y > 13
            img.putpixel((x, y), pick(rng, palette) if rim else mortar)
    for y in range(3, 13):
        for x in range(3, 13):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d < 5.2:
                img.putpixel((x, y), pool(d, x, y))
    return img


def plain(rng, palette):
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), palette[rng.randrange(0, len(palette) - 1)])
    return img


def vein(img, path, colors):
    """Draws a crack along path (list of (x, y)); colors = (dark, mid, bright), brighter in the middle."""
    n = len(path)
    for i, p in enumerate(path):
        if 0 <= p[0] < 16 and 0 <= p[1] < 16:
            t = i / max(1, n - 1)
            img.putpixel(p, colors[2] if 0.3 < t < 0.7 else colors[1])
    for p in path[:1] + path[-1:]:
        if 0 <= p[0] < 16 and 0 <= p[1] < 16:
            img.putpixel(p, colors[0])


# ------------------------------------------------------------------ Altar do Ceifador
DEEPSLATE = [rgba(30, 32, 38), rgba(40, 43, 50), rgba(50, 54, 62), rgba(60, 64, 74)]
DEEP_MORTAR = rgba(16, 17, 22)
SCULK = (rgba(10, 60, 70), rgba(20, 130, 140), rgba(90, 235, 230))


def reaper_side():
    rng = random.Random(11)
    # Deepslate tiles: square 4x4 tiles.
    img = bricks(rng, DEEPSLATE, DEEP_MORTAR, rows=((0, 4, 0), (4, 8, 0), (8, 12, 0), (12, 16, 0)), width=4)
    vein(img, [(2, 15), (2, 14), (3, 13), (3, 12), (3, 11), (4, 10), (4, 9), (5, 8), (5, 7)], SCULK)
    vein(img, [(12, 15), (12, 14), (11, 13), (11, 12), (12, 11), (12, 10), (13, 9)], SCULK)
    vein(img, [(8, 3), (8, 2), (9, 1), (9, 0)], SCULK)
    return img


def reaper_top():
    rng = random.Random(12)

    def pool(d, x, y):
        if (x, y) in ((6, 6), (9, 8), (7, 10)):
            return SCULK[2]  # soul lights
        return SCULK[1] if d < 2.0 else rgba(14, 44, 52) if d < 4.0 else SCULK[0]
    return basin(rng, DEEPSLATE, DEEP_MORTAR, pool)


def reaper_bottom():
    return plain(random.Random(13), DEEPSLATE)


# ------------------------------------------------------------------ Altar do Abismo
BLACKSTONE = [rgba(28, 22, 26), rgba(36, 28, 34), rgba(44, 35, 42), rgba(52, 42, 50)]
BLACK_MORTAR = rgba(12, 8, 10)
EMBER = (rgba(110, 10, 10), rgba(200, 40, 12), rgba(255, 120, 30))


def abyss_side():
    rng = random.Random(21)
    img = bricks(rng, BLACKSTONE, BLACK_MORTAR)
    vein(img, [(5, 0), (5, 1), (6, 2), (6, 3), (5, 4), (5, 5), (6, 6), (7, 7), (7, 8)], EMBER)
    vein(img, [(11, 8), (12, 9), (12, 10), (11, 11), (11, 12), (12, 13), (13, 14), (13, 15)], EMBER)
    vein(img, [(1, 10), (2, 11), (2, 12)], EMBER)
    return img


def abyss_top():
    rng = random.Random(22)

    def pool(d, x, y):
        if (x, y) in ((5, 8), (10, 6), (9, 10)):
            return EMBER[1]  # embers sinking into the dark
        return rgba(4, 2, 6) if d < 3.5 else rgba(30, 4, 6) if d < 4.4 else EMBER[0]
    return basin(rng, BLACKSTONE, BLACK_MORTAR, pool)


def abyss_bottom():
    return plain(random.Random(23), BLACKSTONE)


# ------------------------------------------------------------------ Altar Real
QUARTZ = [rgba(206, 198, 188), rgba(222, 216, 207), rgba(234, 229, 222), rgba(245, 242, 237)]
GOLD = (rgba(170, 118, 22), rgba(230, 186, 56), rgba(252, 226, 110))
DIAMOND = (rgba(30, 140, 150), rgba(90, 220, 220), rgba(200, 255, 250))


def royal_side():
    rng = random.Random(31)
    img = bricks(rng, QUARTZ, GOLD[0])
    for x in range(16):  # gold band across the middle (the column and the base show it too)
        img.putpixel((x, 7), GOLD[1] if x % 4 else GOLD[2])
        img.putpixel((x, 8), GOLD[0])
    for x in range(16):  # gold lip under the basin
        img.putpixel((x, 3), GOLD[1])
    return img


def royal_top():
    rng = random.Random(32)

    def pool(d, x, y):
        diamond = abs(x - 7.5) + abs(y - 7.5)
        if diamond < 2.1:
            return DIAMOND[2] if x < 8 and y < 8 else DIAMOND[1]
        if diamond < 3.1:
            return DIAMOND[0]
        return GOLD[1] if d < 4.4 else GOLD[0]
    img = basin(rng, QUARTZ, GOLD[0], pool)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):  # gold studs on the rim corners
        img.putpixel((x, y), GOLD[2])
    return img


def royal_bottom():
    return plain(random.Random(33), QUARTZ)


# ------------------------------------------------------------------ Altar da Terra
TUFF = [rgba(70, 72, 64), rgba(86, 88, 79), rgba(100, 102, 92), rgba(116, 118, 107)]
TUFF_MORTAR = rgba(46, 46, 41)
COPPER = (rgba(120, 60, 34), rgba(184, 101, 62), rgba(226, 146, 96))
AMBER = (rgba(122, 46, 4), rgba(242, 146, 28), rgba(255, 211, 106))


def earth_side():
    rng = random.Random(41)
    img = bricks(rng, TUFF, TUFF_MORTAR)
    for x in range(16):  # copper band under the basin
        img.putpixel((x, 3), COPPER[1] if x % 5 else COPPER[2])
    # amber fissures splitting the stone, from the base up
    vein(img, [(3, 15), (3, 14), (4, 13), (4, 12), (3, 11), (4, 10), (5, 9), (5, 8)], AMBER)
    vein(img, [(11, 15), (12, 14), (12, 13), (11, 12), (11, 11), (12, 10)], AMBER)
    vein(img, [(8, 7), (9, 6), (9, 5), (8, 4)], AMBER)
    return img


def earth_top():
    rng = random.Random(42)

    def pool(d, x, y):
        if (x, y) in ((6, 7), (9, 9), (8, 5)):
            return AMBER[2]  # the earth's light bubbling up
        return AMBER[1] if d < 2.4 else rgba(196, 96, 14) if d < 4.0 else COPPER[0]
    img = basin(rng, TUFF, TUFF_MORTAR, pool)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):  # copper rivets on the rim
        img.putpixel((x, y), COPPER[2])
    return img


def earth_bottom():
    return plain(random.Random(43), TUFF)


# ------------------------------------------------------------------ Altar do Trovão
ANDESITE = (rgba(118, 120, 122), rgba(132, 134, 136), rgba(146, 148, 150), rgba(124, 126, 129), rgba(160, 162, 164))
ANDESITE_MORTAR = rgba(92, 94, 97)
VERDIGRIS = (rgba(38, 96, 84), rgba(72, 160, 136), rgba(110, 206, 178))
SPARK = (rgba(70, 120, 210), rgba(140, 200, 255), rgba(235, 248, 255))


def thunder_side():
    rng = random.Random(51)
    img = bricks(rng, ANDESITE, ANDESITE_MORTAR)
    for x in range(16):  # oxidized copper band under the basin
        img.putpixel((x, 3), VERDIGRIS[1] if x % 4 else VERDIGRIS[2])
    # copper veins, zig-zag like a bolt
    vein(img, [(4, 15), (5, 14), (4, 13), (5, 12), (6, 11), (5, 10), (6, 9)], VERDIGRIS)
    vein(img, [(11, 14), (10, 13), (11, 12), (12, 11), (11, 10), (12, 9), (11, 8)], VERDIGRIS)
    img.putpixel((6, 9), SPARK[2])
    img.putpixel((11, 8), SPARK[2])
    return img


def thunder_top():
    rng = random.Random(52)

    def pool(d, x, y):
        if (x, y) in ((6, 6), (9, 8), (7, 10), (8, 7)):
            return SPARK[2]  # sparks crackling in the bowl
        return SPARK[1] if d < 2.0 else VERDIGRIS[1] if d < 3.6 else VERDIGRIS[0]
    img = basin(rng, ANDESITE, ANDESITE_MORTAR, pool)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        img.putpixel((x, y), VERDIGRIS[2])
    return img


def thunder_bottom():
    return plain(random.Random(53), ANDESITE)


# ------------------------------------------------------------------ Altar do Eco
DEEPSLATE = (rgba(60, 60, 66), rgba(72, 72, 78), rgba(80, 80, 86), rgba(66, 66, 72), rgba(92, 92, 98))
DEEPSLATE_MORTAR = rgba(40, 40, 46)
ECHO = (rgba(6, 58, 70), rgba(20, 150, 160), rgba(120, 240, 230))


def echo_side():
    rng = random.Random(61)
    img = bricks(rng, DEEPSLATE, DEEPSLATE_MORTAR, rows=((0, 5, 0), (5, 10, 4), (10, 16, 0)))
    # concentric sound rings around a sculk eye in the middle of the side
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 10.0) ** 2) ** 0.5
            if 3.6 < d < 4.3 or 5.8 < d < 6.3:
                img.putpixel((x, y), ECHO[1] if d < 5 else ECHO[0])
            elif d < 1.6:
                img.putpixel((x, y), ECHO[2])
    for x in range(16):
        img.putpixel((x, 3), ECHO[0])
    return img


def echo_top():
    rng = random.Random(62)

    def pool(d, x, y):
        return ECHO[2] if d < 1.4 else ECHO[1] if d < 2.6 else rgba(10, 30, 36) if d < 4.0 else ECHO[0]
    return basin(rng, DEEPSLATE, DEEPSLATE_MORTAR, pool)


def echo_bottom():
    return plain(random.Random(63), DEEPSLATE)


# ------------------------------------------------------------------ Altar do Dragão
ENDSTONE = (rgba(214, 216, 160), rgba(222, 224, 168), rgba(230, 232, 176), rgba(206, 208, 152), rgba(238, 240, 186))
ENDSTONE_MORTAR = rgba(172, 172, 120)
PURPUR = (rgba(110, 70, 110), rgba(166, 120, 166), rgba(196, 150, 196))
DRAGON = (rgba(40, 6, 52), rgba(196, 64, 220), rgba(255, 170, 255))


def dragon_side():
    rng = random.Random(71)
    img = bricks(rng, ENDSTONE, ENDSTONE_MORTAR)
    for y in (2, 3, 4):  # purpur band under the basin
        for x in range(16):
            img.putpixel((x, y), PURPUR[1] if (x + y) % 3 else PURPUR[2])
    for x, y in ((3, 9), (12, 12), (7, 14), (9, 7)):  # magenta glints
        img.putpixel((x, y), DRAGON[1])
    img.putpixel((9, 7), DRAGON[2])
    return img


def dragon_top():
    rng = random.Random(72)

    def pool(d, x, y):
        # an egg-shaped glint in a void pool
        e = ((x - 7.5) / 1.6) ** 2 + ((y - 7.0) / 2.2) ** 2
        if e < 1.0:
            return DRAGON[2] if (x, y) == (7, 6) else DRAGON[1]
        return DRAGON[0] if d < 4.2 else PURPUR[0]
    return basin(rng, ENDSTONE, ENDSTONE_MORTAR, pool)


def dragon_bottom():
    return plain(random.Random(73), ENDSTONE)


# ------------------------------------------------------------------ Altar do Vento (v1.2.0)
BAMBOO = (rgba(150, 132, 52), rgba(196, 178, 78), rgba(214, 196, 92), rgba(180, 162, 66), rgba(228, 212, 110))
BAMBOO_MORTAR = rgba(118, 100, 36)
JADE = (rgba(40, 110, 84), rgba(96, 196, 150), rgba(190, 248, 220))
LACQUER = (rgba(120, 22, 20), rgba(176, 40, 32))
PETAL = rgba(250, 186, 210)


def wind_side():
    rng = random.Random(81)
    img = bricks(rng, BAMBOO, BAMBOO_MORTAR, rows=((0, 4, 0), (4, 10, 2), (10, 16, 6)), width=4)
    for x in range(16):  # red lacquer band under the basin
        img.putpixel((x, 3), LACQUER[1] if x % 5 else LACQUER[0])
    # two wind swirls curling up the side
    vein(img, [(3, 14), (4, 13), (5, 13), (6, 12), (6, 11), (5, 10), (4, 10), (4, 11)], JADE)
    vein(img, [(13, 13), (12, 12), (11, 12), (10, 11), (10, 9), (11, 8), (12, 8), (12, 9)], JADE)
    return img


def wind_top():
    rng = random.Random(82)

    def pool(d, x, y):
        if (x, y) in ((6, 5), (10, 9), (5, 9)):
            return PETAL  # cherry petals caught in the wind
        import math
        a = math.atan2(y - 7.5, x - 7.5) + d * 0.9  # a spiral
        return JADE[2] if d < 1.5 else JADE[1] if math.sin(a * 2) > 0 else JADE[0]
    img = basin(rng, BAMBOO, BAMBOO_MORTAR, pool)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        img.putpixel((x, y), LACQUER[1])
    return img


def wind_bottom():
    return plain(random.Random(83), BAMBOO)


def main():
    os.makedirs(BLOCKS, exist_ok=True)
    out = {}
    for name, side, top, bottom in (("reaper_altar", reaper_side, reaper_top, reaper_bottom),
                                    ("abyss_altar", abyss_side, abyss_top, abyss_bottom),
                                    ("royal_altar", royal_side, royal_top, royal_bottom),
                                    ("earth_altar", earth_side, earth_top, earth_bottom),
                                    ("thunder_altar", thunder_side, thunder_top, thunder_bottom),
                                    ("echo_altar", echo_side, echo_top, echo_bottom),
                                    ("dragon_altar", dragon_side, dragon_top, dragon_bottom),
                                    ("wind_altar", wind_side, wind_top, wind_bottom)):
        out[name + "_side"] = side()
        out[name + "_top"] = top()
        out[name + "_bottom"] = bottom()
    for name, img in out.items():
        img.save(os.path.join(BLOCKS, name + ".png"))
    if len(sys.argv) > 1:
        sheet = Image.new("RGBA", (18 * len(out), 16), (0, 0, 0, 0))
        for i, img in enumerate(out.values()):
            sheet.paste(img, (i * 18, 0))
        sheet.resize((sheet.width * 10, sheet.height * 10), Image.NEAREST).save(sys.argv[1])


if __name__ == "__main__":
    main()
