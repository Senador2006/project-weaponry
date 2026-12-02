"""Battle Gadgets (v1.1.0): item icons, entity textures and item models.

Drawn in the vanilla style, from the vanilla palettes (arrow shaft and fletching, flint), so the
gadgets sit next to the vanilla items without looking out of place.

  flint_dart   item icon (a short arrow with a flint head) and the entity texture of the thrown
               dart, in the vanilla arrow layout (the model is the vanilla arrow, drawn smaller)
  web_ball     item icon (also what the thrown ball looks like: thrown gadgets are drawn as their item)
  ink_pouch, glow_ink_pouch   the same paper pouch with the ink or the glow ink soaking through
  *_coating                   an ointment jar with the coating's paste (4 palettes)
  dripstone_shards            three broken dripstone tips (the field on the ground is drawn with the
                              vanilla pointed_dripstone item, not with this)
  honey_flask                 a round flask of honey, corked, with a band of gunpowder paper at the neck
                              (the puddle on the ground is drawn with the vanilla honey block)
  whetstone                   a sandstone bar with a flint streak, lying across
  combat_bag                  a leather pouch with an iron buckle and a drawstring

Writes into src/main/resources/assets/betterpvp/ (textures/item, textures/entity/projectiles,
models/item, items). Run from the repository root: python tools/textures/gadgets.py
"""
import json
import os

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'betterpvp')


def hexa(h):
    return (h >> 16 & 255, h >> 8 & 255, h & 255, 255)


def draw(rows, palette, size=None):
    width = size[0] if size else max(len(r) for r in rows)
    height = size[1] if size else len(rows)
    image = Image.new('RGBA', (width, height), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != '.':
                image.putpixel((x, y), hexa(palette[ch]))
    return image


# Vanilla palettes: arrow shaft (wood), fletching (white/grey), flint (near black to grey).
WOOD = {'w': 0x896727, 'W': 0x281E0B}
FLETCH = {'f': 0xE0E0E0, 'F': 0xC6C6C6, 'g': 0x3F3F3F}
FLINT = {'k': 0x0E0E0E, 'a': 0x222020, 'b': 0x3D3C3C, 'e': 0x565656, 'l': 0x7F7F7F, 'h': 0xA8A8A8}

# Item icon: the vanilla arrow's shape (fletching bottom-left, head top-right) two steps shorter,
# with the arrowhead in flint colours.
DART_ICON = [
    '................',
    '................',
    '................',
    '................',
    '..........ehb...',
    '........elleb...',
    '........bwlb....',
    '........wWeb....',
    '.......wW.b.....',
    '......wW........',
    '.....wW.........',
    '...fFW..........',
    '..fFfg..........',
    '..gfg...........',
    '...g............',
    '................',
]

# Entity texture, 32x32 in the vanilla arrow layout: rows 0-4 are the two side views of the shaft
# (each 16 px: fletching at the left, head at the right, the second one mirrored), rows 5-9 the
# back cross. Same geometry as vanilla, shorter-looking because the model is drawn at 3/4.
DART_ENTITY = [
    'fFf.........................fFf',
    '.fFf.........ek..ke.........fFf.',
    'wwWwwwwwwwwwwalhhlawwwwwwwwwwWww',
    '.fFf.........bb..bb.........fFf.',
    'fFf.........................fFf',
    '..f....f',
    '..F....F',
    'fFwFffFwFf',
    '..F....F',
    '..f....f',
]


# Web Ball: a ball of string (the vanilla string's off-white) wound around a slime ball whose
# green shows between the strands. Outline: dark grey; strands: crossing lighter and darker lines.
STRING = {'o': 0x24343C, 's': 0xF4F4F4, 'S': 0xC8CDD0, 'd': 0x6E7E86, 'g': 0x7EBF6E, 'G': 0x4F8F45}
WEB_BALL_ICON = [
    '................',
    '................',
    '.....oooooo.....',
    '....osssSdso....',
    '...osdSssdSso...',
    '..osSddssdgGso..',
    '..osgSsddsSdso..',
    '..odsSdGssdsSo..',
    '..osdssdSsddso..',
    '..oSsdgGsdsSdo..',
    '...osSdssSgdo...',
    '....osdSdsso.o..',
    '.....oooooo.osd.',
    '...........osd..',
    '............o...',
    '................',
]


# Ink pouches: a twist of paper (the vanilla paper's palette) tied at the neck with string, the
# ink soaking through it from the bottom. Same drawing, two palettes: 'i'/'I'/'j' are the ink.
POUCH = [
    '................',
    '................',
    '.......tt.......',
    '......t..t......',
    '.......tt.......',
    '......osso......',
    '.....oPppPo.....',
    '....oPppppPo....',
    '...oPppjpppPo...',
    '...oppjIjpppo...',
    '...oPjIiIjpPo...',
    '...ojIiiiIjjo...',
    '....oIiIiiIo....',
    '.....oooooo.....',
    '................',
    '................',
]
PAPER = {'o': 0x5E5E5E, 'p': 0xFCFCF2, 'P': 0xD6D6D6, 's': 0x878787, 't': 0x4A4A55}
INK = {'i': 0x181B32, 'I': 0x353451, 'j': 0x636373}
GLOW_INK = {'i': 0x157374, 'I': 0x3AB5B2, 'j': 0x80FFC0}


# Dripstone shards: three broken tips of pointed dripstone standing in a cluster, the tall one in
# the middle. The vanilla pointed_dripstone palette, darker on the left of each tip and lighter on
# the right (like the vanilla icon), with a dark outline.
DRIPSTONE = [0x735450, 0x836356, 0x927965, 0xA08D71]
DRIPSTONE_OUTLINE = 0x3B2C29
# (centre x, base y, height, half width at the base), drawn back to front
SHARD_TIPS = [(4.0, 13, 7, 1.7), (11.5, 13, 8, 1.8), (7.5, 14, 12, 2.3)]


def shards_icon():
    owner = {}
    for index, (cx, base, height, half) in enumerate(SHARD_TIPS):
        top = base - height
        for y in range(top, base + 1):
            width = half * (y - top + 0.6) / height
            for x in range(16):
                if abs(x + 0.5 - cx) <= width:
                    owner[(x, y)] = (index, (x + 0.5 - cx) / max(width, 0.5))
    image = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for (x, y), (index, side) in owner.items():
        # side: -1 left edge .. +1 right edge -> darker to lighter; a band across every few rows
        shade = int(round((side + 1.0) * 1.5))
        if (y + index) % 4 == 0:
            shade = max(0, shade - 1)
        image.putpixel((x, y), hexa(DRIPSTONE[max(0, min(3, shade))]))
    for (x, y) in list(owner):
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx, ny = x + dx, y + dy
            if 0 <= nx < 16 and 0 <= ny < 16 and (nx, ny) not in owner and image.getpixel((nx, ny))[3] == 0:
                image.putpixel((nx, ny), hexa(DRIPSTONE_OUTLINE))
    # where two tips overlap, a dark line keeps them apart
    for (x, y), (index, side) in owner.items():
        left = owner.get((x - 1, y))
        if left is not None and left[0] != index:
            image.putpixel((x, y), hexa(DRIPSTONE_OUTLINE))
    return image


# Blade coatings: a small ointment jar (glass body, leather lid tied with string) holding the
# paste, so they don't look like potions. Same drawing, one palette per coating ('c' paste,
# 'C' its shine, 'd' its shadow; 'k' bits in it: cactus spines, ice).
JAR = [
    '................',
    '................',
    '................',
    '......oooo......',
    '.....oLLLLo.....',
    '.....oLlLLo.....',
    '....osssssso....',
    '....ogGGGGgo....',
    '...ogcCcckcgo...',
    '...ogCccccdgo...',
    '...ogckcccdgo...',
    '...ogdccckdgo...',
    '....ogddddgo....',
    '.....oooooo.....',
    '................',
    '................',
]
JAR_BASE = {'o': 0x2A2A35, 'g': 0xB7D6E0, 'G': 0xFFFFFF, 'L': 0x8B5A2B, 'l': 0xA8743F, 's': 0xD8D8D8}
COATINGS = {
    'incendiary_coating': {'c': 0xF08A24, 'C': 0xFFD34E, 'd': 0xB84A12, 'k': 0xFFF0A0},  # blaze powder
    'venomous_coating': {'c': 0x5E9E3A, 'C': 0x9FD26A, 'd': 0x355F22, 'k': 0x8A3A4A},  # fermented spider eye bits
    'frost_coating': {'c': 0x9CD8F0, 'C': 0xEAF8FF, 'd': 0x5A9FC8, 'k': 0xFFFFFF},  # snow and packed ice
    'serrated_coating': {'c': 0x9E2A2A, 'C': 0xD0504A, 'd': 0x5E1414, 'k': 0x4F8A3A},  # blood and cactus spines
}


# Frasco de Mel: a round glass flask (the honey bottle's honey colours), a cork, and a band of
# gunpowder-grey paper tied at the neck (it breaks like a splash potion).
HONEY_FLASK = [
    '................',
    '.......cc.......',
    '......occo......',
    '......oggo......',
    '......ogGo......',
    '.....osssso.....',
    '....ogghhggo....',
    '...oghHHhhhgo...',
    '..oghHhhhhhdgo..',
    '..ohHhhhhhhhdo..',
    '..ohhhhhhhhddo..',
    '..ohdhhhhhhddo..',
    '...ohddhhddddo..',
    '....ogddddddo...',
    '.....oooooooo...',
    '................',
]
HONEY = {'o': 0x2A2A35, 'g': 0xB7D6E0, 'G': 0xFFFFFF, 'c': 0x8B5A2B, 's': 0x5A5A5A,
         'h': 0xF2B12B, 'H': 0xFFE07A, 'd': 0xC7781B}

# Pedra de Amolar: a sandstone bar (vanilla sandstone palette) lying across, a flint streak on it.
WHETSTONE = [
    '................',
    '................',
    '................',
    '................',
    '.........ooooo..',
    '.......ooSSSSSo.',
    '.....ooSSsssssdo',
    '...ooSSssFFsssdo',
    '.ooSSssFFffssddo',
    'oSSssFFffsssddo.',
    'osssffsssssddo..',
    'osssssssdddo....',
    'oddddddddoo.....',
    '.ooooooooo......',
    '................',
    '................',
]
SANDSTONE = {'o': 0x4A3F2A, 'S': 0xE3DBB0, 's': 0xD1C48F, 'd': 0xA8975E, 'f': 0x3D3C3C, 'F': 0x7F7F7F}

# Bolsa de Combate: a leather pouch (vanilla leather browns) closed with a flap and an iron buckle,
# a drawstring on top.
COMBAT_BAG = [
    '................',
    '.....t....t.....',
    '......t..t......',
    '....oooooooo....',
    '...oLllllllLo...',
    '..oDLLLLLLLLDo..',
    '..oLllllllllLo..',
    '..oDLLLiiLLLDo..',
    '..oDLLiIIiLLDo..',
    '..oLlLLiiLLlLo..',
    '..oLllllllllLo..',
    '..oDLllllllLDo..',
    '..oDDLLLLLLDDo..',
    '...oDDDDDDDDo...',
    '....oooooooo....',
    '................',
]
LEATHER = {'o': 0x3A1E0E, 'L': 0xA0522D, 'l': 0xC0703F, 'D': 0x6B3418, 'i': 0xD8D8D8, 'I': 0x8A8A8A, 't': 0xE8E8E8}


def save(image, *path):
    full = os.path.join(ASSETS, *path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    image.save(full)


def item_model(name):
    path = os.path.join(ASSETS, 'models', 'item', name + '.json')
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': f'betterpvp:item/{name}'}}, f, indent=2)
        f.write('\n')
    path = os.path.join(ASSETS, 'items', name + '.json')
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump({'model': {'type': 'minecraft:model', 'model': f'betterpvp:item/{name}'}}, f, indent=2)
        f.write('\n')


def main():
    palette = {**WOOD, **FLETCH, **FLINT}
    save(draw(DART_ICON, palette), 'textures', 'item', 'flint_dart.png')
    save(draw(DART_ENTITY, palette, size=(32, 32)), 'textures', 'entity', 'projectiles', 'flint_dart.png')
    item_model('flint_dart')
    save(draw(WEB_BALL_ICON, STRING), 'textures', 'item', 'web_ball.png')
    item_model('web_ball')
    save(draw(POUCH, {**PAPER, **INK}), 'textures', 'item', 'ink_pouch.png')
    item_model('ink_pouch')
    save(draw(POUCH, {**PAPER, **GLOW_INK}), 'textures', 'item', 'glow_ink_pouch.png')
    item_model('glow_ink_pouch')
    save(shards_icon(), 'textures', 'item', 'dripstone_shards.png')
    item_model('dripstone_shards')
    for name, paste in COATINGS.items():
        save(draw(JAR, {**JAR_BASE, **paste}), 'textures', 'item', name + '.png')
        item_model(name)
    save(draw(HONEY_FLASK, HONEY), 'textures', 'item', 'honey_flask.png')
    item_model('honey_flask')
    save(draw(WHETSTONE, SANDSTONE), 'textures', 'item', 'whetstone.png')
    item_model('whetstone')
    save(draw(COMBAT_BAG, LEATHER), 'textures', 'item', 'combat_bag.png')
    item_model('combat_bag')
    print('gadgets: flint_dart, web_ball, ink_pouch, glow_ink_pouch, dripstone_shards, 4 coatings, honey_flask, whetstone, combat_bag')


if __name__ == '__main__':
    main()
