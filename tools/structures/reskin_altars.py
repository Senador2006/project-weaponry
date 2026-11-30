"""Builds the NBTs of the newer altars by re-skinning an existing pavilion (same shape, new blocks).

  thunder_altar  Altar do Trovão: from the Altar da Terra; oxidized cut copper, chiseled copper
                 pillars, polished andesite base, pearlescent froglights.
  echo_altar     Altar do Eco: from the Altar do Ceifador (the underground chamber); polished deepslate,
                 sculk floor, a sculk catalyst under the altar.
  dragon_altar   Altar do Dragão: from the Altar da Terra; end stone bricks, purpur roof and pillars,
                 obsidian base with crying obsidian under the altar, pearlescent froglights.

Writes to src/main/resources/data/betterpvp/structure/ and docs/Altar Structures/. Run from the
repository root: python tools/structures/reskin_altars.py
To replace one with a real build, save it with a structure block and copy it over these files.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import nbt  # noqa: E402

SRC = 'src/main/resources/data/betterpvp/structure'
DOCS = 'docs/Altar Structures'

# source pavilion, then old block -> new block (properties are kept; None = keep the block)
SKINS = {
    'thunder_altar': ('earth_altar', {
        'minecraft:ochre_froglight': 'minecraft:pearlescent_froglight',
        'minecraft:tuff_bricks': 'minecraft:waxed_oxidized_cut_copper',
        'minecraft:chiseled_tuff_bricks': 'minecraft:waxed_oxidized_chiseled_copper',
        'minecraft:polished_tuff': 'minecraft:polished_andesite',
        'minecraft:waxed_copper_block': 'minecraft:waxed_copper_block',
        'minecraft:tuff_brick_stairs': 'minecraft:waxed_oxidized_cut_copper_stairs',
        'minecraft:tuff_brick_slab': 'minecraft:waxed_oxidized_cut_copper_slab',
        'betterpvp:earth_altar': 'betterpvp:thunder_altar',
    }),
    'echo_altar': ('reaper_altar', {
        'minecraft:deepslate_tiles': 'minecraft:polished_deepslate',
        'minecraft:chiseled_deepslate': 'minecraft:sculk_catalyst',
        'minecraft:deepslate_tile_stairs': 'minecraft:polished_deepslate_stairs',
        'minecraft:deepslate_tile_slab': 'minecraft:polished_deepslate_slab',
        'minecraft:deepslate_tile_wall': 'minecraft:polished_deepslate_wall',
        'betterpvp:reaper_altar': 'betterpvp:echo_altar',
    }),
    'dragon_altar': ('earth_altar', {
        'minecraft:ochre_froglight': 'minecraft:pearlescent_froglight',
        'minecraft:tuff_bricks': 'minecraft:end_stone_bricks',
        'minecraft:chiseled_tuff_bricks': ('minecraft:purpur_pillar', {'axis': 'y'}),
        'minecraft:polished_tuff': 'minecraft:obsidian',
        'minecraft:waxed_copper_block': 'minecraft:crying_obsidian',
        'minecraft:tuff_brick_stairs': 'minecraft:purpur_stairs',
        'minecraft:tuff_brick_slab': 'minecraft:purpur_slab',
        'betterpvp:earth_altar': 'betterpvp:dragon_altar',
    }),
}


def reskin(source, mapping):
    name, root = nbt.load(os.path.join(SRC, source + '.nbt'))
    for state in root['palette'][1][1]:
        old = state['Name'][1]
        new = mapping.get(old)
        if new is None:
            continue
        if isinstance(new, tuple):
            new, props = new
            state['Properties'] = (nbt.COMPOUND, {k: (nbt.STRING, v) for k, v in props.items()})
        state['Name'] = (nbt.STRING, new)
    return name, root


def main():
    for target, (source, mapping) in SKINS.items():
        name, root = reskin(source, mapping)
        for folder in (SRC, DOCS):
            nbt.save(os.path.join(folder, target + '.nbt'), name, root)
        print('wrote', target, 'from', source)


if __name__ == '__main__':
    main()
