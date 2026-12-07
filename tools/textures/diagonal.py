"""Pixel art along the item diagonal (v1.2.0), for long weapons drawn like the vanilla swords.

A weapon is described in "diagonal" coordinates instead of x/y, so its rows come out as clean
staircases like the vanilla sprites:

  a  how far along the diagonal, 0 at the bottom-left corner to size-1 at the top-right (the pixels
     of every other row fall on half steps);
  l  which row across the weapon: 0 is the main diagonal, negative toward the top-left side (the lit
     side in vanilla), positive toward the bottom-right (the shadow side).

`render(size, material, bend)` asks `material(a, l)` for each pixel (None = empty), with l measured
from the weapon's own centre line `bend(a)` (a curve, for the katana), then outlines everything:
the top-left border in the lighter outline colour, the bottom-right one in the darker, as vanilla does.
"""
from PIL import Image, ImageOps


def rgba(c):
    return tuple(c) + (255,) if len(c) == 3 else tuple(c)


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def coords(size, x, y, bend=None):
    a = (x - y + size - 1) / 2.0
    l = (x + y) - (size - 1)
    if bend is not None:
        l -= bend(a)
    return a, l


def render(size, material, bend=None, outline=((68, 68, 68), (24, 24, 24)), mirror=False):
    filled = {}
    for y in range(size):
        for x in range(size):
            a, l = coords(size, x, y, bend)
            c = material(a, l)
            if c is not None:
                filled[(x, y)] = c
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    for (x, y), c in filled.items():
        img.putpixel((x, y), rgba(c))
    if outline is not None:
        light, dark = outline
        for (x, y) in list(filled):
            for ox, oy in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
                if 0 <= ox < size and 0 <= oy < size and (ox, oy) not in filled:
                    # which side of the weapon this border pixel is on
                    top_left = (ox + oy) < (x + y)
                    img.putpixel((ox, oy), rgba(light if top_left else dark))
    if mirror:
        img = ImageOps.mirror(img)
    return img


def template(rows, colors, outline=((68, 68, 68), (24, 24, 24))):
    """A hand-placed sprite: one string per row, each letter a key of `colors`, '.' empty and '_' a hole
    kept clear of the outline (the kunai's ring). The outline is added as in render()."""
    size = len(rows)
    filled, holes = {}, set()
    for y, line in enumerate(rows):
        for x, ch in enumerate(line):
            if ch == "_":
                holes.add((x, y))
            elif ch != ".":
                filled[(x, y)] = colors[ch]
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    for (x, y), c in filled.items():
        img.putpixel((x, y), rgba(c))
    light, dark = outline
    for (x, y) in list(filled):
        for ox, oy in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
            if 0 <= ox < size and 0 <= oy < size and (ox, oy) not in filled and (ox, oy) not in holes:
                img.putpixel((ox, oy), rgba(light if (ox + oy) < (x + y) else dark))
    return img
