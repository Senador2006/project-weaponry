"""Removes leftovers that a structure block saves along with a build, from every altar NBT.

  * The SAVE-mode structure block itself (when it was inside the saved area). The jigsaw placement
    ignores structure blocks, so in the world that spot kept whatever terrain was there: a lone block
    of stone (or a hole) in a corner of the cleared area. It becomes air, like its neighbours.
  * Palette entries no block uses any more (indices are remapped).

Edits src/main/resources/data/betterpvp/structure/ and docs/Altar Structures/ in place. Safe to run
again (a clean file is left as it is). Run from the repository root:
python tools/structures/clean_structures.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import nbt  # noqa: E402

FOLDERS = ['src/main/resources/data/betterpvp/structure', 'docs/Altar Structures']
LEFTOVERS = {'minecraft:structure_block'}


def clean(root):
    palette = root['palette'][1][1]
    blocks = root['blocks'][1][1]
    names = [state['Name'][1] for state in palette]
    air = names.index('minecraft:air') if 'minecraft:air' in names else None
    changed = 0
    for block in blocks:
        if names[block['state'][1]] in LEFTOVERS:
            if air is None:
                palette.append({'Name': (nbt.STRING, 'minecraft:air')})
                names.append('minecraft:air')
                air = len(palette) - 1
            block['state'] = (nbt.INT, air)
            block.pop('nbt', None)
            changed += 1
    used = sorted({block['state'][1] for block in blocks})
    if len(used) != len(palette):
        remap = {old: new for new, old in enumerate(used)}
        root['palette'] = (root['palette'][0], (nbt.COMPOUND, [palette[i] for i in used]))
        for block in blocks:
            block['state'] = (nbt.INT, remap[block['state'][1]])
        changed += 1
    return changed


def main():
    for folder in FOLDERS:
        for file in sorted(os.listdir(folder)):
            if not file.endswith('.nbt'):
                continue
            path = os.path.join(folder, file)
            name, root = nbt.load(path)
            if clean(root):
                nbt.save(path, name, root)
                print('cleaned', path)


if __name__ == '__main__':
    main()
