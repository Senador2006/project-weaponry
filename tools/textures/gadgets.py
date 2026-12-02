"""Battle Gadgets (v1.1.0): item icons, entity textures and item models.

Drawn in the vanilla style, from the vanilla palettes (arrow shaft and fletching, flint), so the
gadgets sit next to the vanilla items without looking out of place.

  flint_dart   item icon (a short arrow with a flint head) and the entity texture of the thrown
               dart, in the vanilla arrow layout (the model is the vanilla arrow, drawn smaller)
  web_ball     item icon (also what the thrown ball looks like: thrown gadgets are drawn as their item)
  ink_pouch, glow_ink_pouch   the same paper pouch with the ink or the glow ink soaking through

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
    print('gadgets: flint_dart, web_ball, ink_pouch, glow_ink_pouch')


if __name__ == '__main__':
    main()
