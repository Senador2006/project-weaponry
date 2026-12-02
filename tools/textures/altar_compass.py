"""Bússola do Altar: the rim overlay and the item models/definition.

The compass itself is the vanilla one (its 32 needle frames, minecraft:item/compass_XX). On top of
it goes one layer of our own, the rim, drawn here in light grey so the item tint
(betterpvp:altar_compass, the altar's colour) paints it.

Writes:
  src/main/resources/assets/betterpvp/textures/item/altar_compass_rim.png
  src/main/resources/assets/betterpvp/models/item/altar_compass_XX.json   (32: vanilla frame + rim)
  src/main/resources/assets/betterpvp/items/altar_compass.json            (needle from the lodestone target)

Run from the repository root: python tools/textures/altar_compass.py
"""
import json
import os

from PIL import Image

ASSETS = 'src/main/resources/assets/betterpvp'

# The vanilla compass silhouette (same in all 32 frames): '#' = a pixel of the compass.
SILHOUETTE = [
    '................',
    '................',
    '.....######.....',
    '...##########...',
    '..############..',
    '.##############.',
    '.##############.',
    '.##############.',
    '.##############.',
    '.##############.',
    '.##############.',
    '..############..',
    '...##########...',
    '.....######.....',
    '................',
    '................',
]

# The rim: the silhouette's edge, plus a jewel at the top (the altar's mark).
RIM_SHADE = (235, 235, 235, 255)
EDGE_SHADE = (175, 175, 175, 255)
JEWEL = [(7, 2, (255, 255, 255, 255)), (8, 2, (215, 215, 215, 255))]


def inside(x, y):
    return 0 <= x < 16 and 0 <= y < 16 and SILHOUETTE[y][x] == '#'


def rim():
    image = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            if not inside(x, y):
                continue
            neighbours = [inside(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))]
            if not all(neighbours):
                # lit from the top-left, like the vanilla items
                shade = RIM_SHADE if (not inside(x, y - 1) or not inside(x - 1, y)) else EDGE_SHADE
                image.putpixel((x, y), shade)
    for x, y, colour in JEWEL:
        image.putpixel((x, y), colour)
    return image


def main():
    os.makedirs(f'{ASSETS}/textures/item', exist_ok=True)
    rim().save(f'{ASSETS}/textures/item/altar_compass_rim.png')

    os.makedirs(f'{ASSETS}/models/item', exist_ok=True)
    for frame in range(32):
        model = {
            'parent': 'minecraft:item/generated',
            'textures': {
                'layer0': f'minecraft:item/compass_{frame:02d}',
                'layer1': 'betterpvp:item/altar_compass_rim',
            },
        }
        with open(f'{ASSETS}/models/item/altar_compass_{frame:02d}.json', 'w', encoding='utf-8', newline='\n') as f:
            json.dump(model, f, indent=2)
            f.write('\n')

    # Same frame order as the vanilla compass: threshold 0 is frame 16 (pointing ahead).
    tints = [{'type': 'minecraft:constant', 'value': 0xFFFFFF}, {'type': 'betterpvp:altar_compass'}]

    def frame_model(frame):
        return {'type': 'minecraft:model', 'model': f'betterpvp:item/altar_compass_{frame:02d}', 'tints': tints}

    entries = [{'threshold': 0.0, 'model': frame_model(16)}]
    for i in range(1, 32):
        entries.append({'threshold': i - 0.5, 'model': frame_model((16 + i) % 32)})
    entries.append({'threshold': 31.5, 'model': frame_model(16)})
    definition = {
        'model': {
            'type': 'minecraft:range_dispatch',
            'property': 'minecraft:compass',
            'target': 'lodestone',
            'scale': 32.0,
            'entries': entries,
        }
    }
    os.makedirs(f'{ASSETS}/items', exist_ok=True)
    with open(f'{ASSETS}/items/altar_compass.json', 'w', encoding='utf-8', newline='\n') as f:
        json.dump(definition, f, indent=2)
        f.write('\n')
    print('altar_compass: rim texture, 32 models and the item definition written')


if __name__ == '__main__':
    main()
