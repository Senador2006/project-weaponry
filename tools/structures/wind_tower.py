"""Builds the Torre do Vento (v1.2.0, Etapa I): data/betterpvp/structure/wind_tower.nbt.

A bamboo pagoda on a 15 x 15 clearing, generated from code so it can be changed and built again:

    python -I tools/structures/wind_tower.py

- Ground (y 0): the clearing, packed mud and mud bricks with a stone path to the door; nothing
  bamboo or a tree can grow on. Everything above it inside the 15 x 15 is air, so the structure
  clears the bamboo where it lands.
- The tower: 9 x 9 (x/z 3..11), four floors 5 blocks apart (floors at y 0, 5, 10, 15), the
  terrace at y 20 open to the sky, a fence parapet around it. Bamboo block pillars at the corners,
  bamboo plank walls, mosaic floors, a slab eave sticking out at every floor (the pagoda look).
- A ladder in the north-east corner from the ground to the terrace.
- Floors 2, 3 and 4: one chest each (betterpvp:chests/wind_tower_floor). Terrace: the Altar do
  Vento in the middle, a chest (betterpvp:chests/wind_tower_terrace) and a lectern with the guide.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import nbt  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "src", "main", "resources", "data", "betterpvp", "structure", "wind_tower.nbt")
DATA_VERSION = 4903  # same as the altars' NBT

SIZE = 15
LO, HI = 3, 11          # the tower's walls (inclusive)
FLOORS = [0, 5, 10, 15]  # floor levels; walls go 4 blocks up from each
TERRACE = 20
TOP = TERRACE + 3        # air above the parapet, then the template ends
LADDER = (10, 4)         # x, z: inside the north-east corner

palette = []
index = {}
blocks = {}


def state(name, **props):
    key = (name, tuple(sorted(props.items())))
    if key not in index:
        entry = {"Name": (nbt.STRING, name)}
        if props:
            entry["Properties"] = (nbt.COMPOUND, {k: (nbt.STRING, str(v).lower()) for k, v in props.items()})
        index[key] = len(palette)
        palette.append(entry)
    return index[key]


def put(x, y, z, name, nbt_data=None, **props):
    blocks[(x, y, z)] = (state(name, **props), nbt_data)


def tower_cell(x, z):
    return LO <= x <= HI and LO <= z <= HI


def wall(x, z):
    return tower_cell(x, z) and (x in (LO, HI) or z in (LO, HI))


def corner(x, z):
    return x in (LO, HI) and z in (LO, HI)


def item(name, count=1):
    return (nbt.COMPOUND, {"id": (nbt.STRING, name), "count": (nbt.INT, count)})


def chest(x, y, z, facing, loot):
    put(x, y, z, "minecraft:chest", {
        "id": (nbt.STRING, "minecraft:chest"),
        "LootTable": (nbt.STRING, loot),
    }, facing=facing, type="single", waterlogged="false")


def build():
    # ------------------------------------------------------------ everything air, then the ground
    for x in range(SIZE):
        for z in range(SIZE):
            for y in range(1, TOP + 1):
                put(x, y, z, "minecraft:air")
            edge = min(x, z, SIZE - 1 - x, SIZE - 1 - z)
            if tower_cell(x, z):
                ground = "minecraft:mud_bricks"
            elif x == 7 and z > HI:
                ground = "minecraft:cobblestone"  # the path to the door
            elif edge == 0 and (x * 7 + z * 3) % 4 == 0:
                ground = "minecraft:mossy_cobblestone"
            else:
                ground = "minecraft:packed_mud"
            put(x, 0, z, ground)

    # ------------------------------------------------------------ the tower
    for base in FLOORS:
        for x in range(LO, HI + 1):
            for z in range(LO, HI + 1):
                if base > 0:
                    put(x, base, z, "minecraft:bamboo_mosaic")
                for y in range(base + 1, base + 5):
                    if corner(x, z):
                        put(x, y, z, "minecraft:bamboo_block", axis="y")
                    elif wall(x, z):
                        put(x, y, z, "minecraft:bamboo_planks")
        # windows: a 1 x 2 opening in the middle of each wall (floors above the ground one)
        if base > 0:
            for y in (base + 2, base + 3):
                for x, z in ((7, LO), (7, HI), (LO, 7), (HI, 7)):
                    put(x, y, z, "minecraft:air")
        # the eave: slabs one block out, at the floor above
        eave = base + 5
        for x in range(LO - 1, HI + 2):
            for z in range(LO - 1, HI + 2):
                if not tower_cell(x, z):
                    put(x, eave, z, "minecraft:bamboo_mosaic_slab", type="bottom", waterlogged="false")
        # a lantern under the ceiling
        put(7, base + 4, 7, "minecraft:lantern", hanging="true", waterlogged="false")

    # the door: south wall, ground floor
    for y in (1, 2):
        put(7, y, HI, "minecraft:air")

    # terrace floor and parapet
    for x in range(LO, HI + 1):
        for z in range(LO, HI + 1):
            put(x, TERRACE, z, "minecraft:bamboo_mosaic")
            if wall(x, z):
                north = wall(x, z - 1) and (x in (LO, HI))
                south = wall(x, z + 1) and (x in (LO, HI))
                west = wall(x - 1, z) and (z in (LO, HI))
                east = wall(x + 1, z) and (z in (LO, HI))
                put(x, TERRACE + 1, z, "minecraft:bamboo_fence", north=north, south=south, east=east, west=west,
                    waterlogged="false")
    for x, z in ((LO, LO), (LO, HI), (HI, LO), (HI, HI)):
        put(x, TERRACE + 2, z, "minecraft:lantern", hanging="false", waterlogged="false")
        put(x, TERRACE + 1, z, "minecraft:bamboo_block", axis="y")

    # ------------------------------------------------------------ the ladder, ground to terrace
    lx, lz = LADDER
    for y in range(1, TERRACE + 1):
        put(lx, y, lz, "minecraft:ladder", facing="south", waterlogged="false")

    # ------------------------------------------------------------ chests, altar, lectern
    chest(5, 6, 9, "east", "betterpvp:chests/wind_tower_floor")
    chest(9, 11, 9, "west", "betterpvp:chests/wind_tower_floor")
    chest(5, 16, 5, "south", "betterpvp:chests/wind_tower_floor")
    put(7, TERRACE + 1, 7, "betterpvp:wind_altar")
    chest(4, TERRACE + 1, 10, "north", "betterpvp:chests/wind_tower_terrace")
    put(7, TERRACE + 1, 10, "minecraft:lectern", {
        "id": (nbt.STRING, "minecraft:lectern"),
        "Book": item("betterpvp:guide"),
        "Page": (nbt.INT, 0),
    }, facing="north", has_book="true", powered="false")
    # some life on the ground floor
    put(4, 1, 9, "minecraft:barrel", facing="up", open="false")
    put(10, 1, 9, "minecraft:bamboo_mosaic_stairs", facing="west", half="bottom", shape="straight", waterlogged="false")
    put(4, 1, 5, "minecraft:potted_bamboo")


def main():
    build()
    entries = []
    for (x, y, z), (st, data) in sorted(blocks.items(), key=lambda kv: (kv[0][1], kv[0][2], kv[0][0])):
        entry = {"pos": (nbt.LIST, (nbt.INT, [x, y, z])), "state": (nbt.INT, st)}
        if data is not None:
            entry["nbt"] = (nbt.COMPOUND, data)
        entries.append(entry)
    root = {
        "DataVersion": (nbt.INT, DATA_VERSION),
        "size": (nbt.LIST, (nbt.INT, [SIZE, TOP + 1, SIZE])),
        "palette": (nbt.LIST, (nbt.COMPOUND, palette)),
        "blocks": (nbt.LIST, (nbt.COMPOUND, entries)),
        "entities": (nbt.LIST, (nbt.END, [])),
    }
    nbt.save(OUT, "", root)
    print(f"{OUT}: {SIZE} x {TOP + 1} x {SIZE}, {len(entries)} blocks, {len(palette)} states")


if __name__ == "__main__":
    main()
