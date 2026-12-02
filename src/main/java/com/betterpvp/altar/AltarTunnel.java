package com.betterpvp.altar;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * The way in to the underground altars (v1.1.0). The Altar do Ceifador (deep dark) and the Altar do
 * Eco (dripstone caves) are open chambers placed deep in the rock, and some came out sealed: no
 * cave touched them. This feature runs in those biomes right after the altars are placed: in the
 * chunk where an altar starts, it looks for the nearest real cave around the chamber and digs a
 * 2 × 3 tunnel from the chamber's side to it. Nothing happens in chunks without an altar.
 */
public class AltarTunnel extends Feature<NoneFeatureConfiguration> {
    /** Where the tunnel is dug: the world while it generates, or a plain map in the GameTest. */
    public interface Blocks {
        BlockState get(BlockPos pos);

        void set(BlockPos pos, BlockState state);

        static Blocks of(LevelAccessor level) {
            return new Blocks() {
                @Override
                public BlockState get(BlockPos pos) {
                    return level.getBlockState(pos);
                }

                @Override
                public void set(BlockPos pos, BlockState state) {
                    level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                }
            };
        }
    }

    /** The altars that are placed underground. */
    static final List<ResourceKey<Structure>> UNDERGROUND = List.of(structure("reaper_altar"), structure("echo_altar"));
    /** How far (blocks, sideways) from the chamber it looks for a cave. */
    static final int REACH = 20;
    /** Air right around the chamber may be the terrain smoothing of the structure, not a cave. */
    private static final int MARGIN = 3;
    /** Air blocks a 5 × 3 × 5 around a spot needs for it to count as a cave (not a little pocket). */
    private static final int CAVE_AIR = 30;

    public AltarTunnel() {
        super(NoneFeatureConfiguration.CODEC);
    }

    private static ResourceKey<Structure> structure(String name) {
        return ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(BetterPvP.MODID, name));
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        ChunkPos chunk = ChunkPos.containing(context.origin());
        ChunkAccess access = level.getChunk(chunk.x(), chunk.z());
        var structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        // a feature may only write in its chunk and the ones around it
        BoundingBox writable = new BoundingBox(chunk.getMinBlockX() - 16, level.getMinY(), chunk.getMinBlockZ() - 16,
                chunk.getMaxBlockX() + 16, level.getMaxY() - 1, chunk.getMaxBlockZ() + 16);
        boolean dug = false;
        for (ResourceKey<Structure> key : UNDERGROUND) {
            Structure structure = structures.getValue(key);
            StructureStart start = structure != null ? access.getStartForStructure(structure) : null;
            if (start != null && start.isValid()) {
                dug |= dig(Blocks.of(level), start.getBoundingBox(), writable);
            }
        }
        return dug;
    }

    /**
     * Digs from the {@code chamber} to the nearest cave inside {@code writable}. False when there is
     * no cave within {@link #REACH}. Never touches the chamber itself, fluids, bedrock or blocks
     * with block entities.
     */
    public static boolean dig(Blocks level, BoundingBox chamber, BoundingBox writable) {
        BlockPos cave = nearestCave(level, chamber, writable);
        if (cave == null) {
            return false;
        }
        int floor = chamber.minY() + 1; // the chamber's floor is its bottom layer; you walk one above
        BlockPos from = new BlockPos(Mth.clamp(cave.getX(), chamber.minX(), chamber.maxX()), floor,
                Mth.clamp(cave.getZ(), chamber.minZ(), chamber.maxZ()));
        int dx = cave.getX() - from.getX();
        int dy = cave.getY() - from.getY();
        int dz = cave.getZ() - from.getZ();
        int steps = Math.max(Math.max(Math.abs(dx), Math.abs(dz)), Math.abs(dy));
        // the tunnel is 2 wide: the second column goes sideways to the way it runs
        boolean alongX = Math.abs(dx) >= Math.abs(dz);
        for (int i = 0; i <= steps; i++) {
            BlockPos at = new BlockPos(from.getX() + Math.round(dx * (float) i / Math.max(1, steps)),
                    from.getY() + Math.round(dy * (float) i / Math.max(1, steps)),
                    from.getZ() + Math.round(dz * (float) i / Math.max(1, steps)));
            BlockPos side = alongX ? at.south() : at.east();
            for (int up = 0; up < 3; up++) {
                clear(level, chamber, writable, at.above(up));
                clear(level, chamber, writable, side.above(up));
            }
        }
        return true;
    }

    /** The nearest roomy air around the chamber (sideways first: going up or down costs double). */
    static @Nullable BlockPos nearestCave(Blocks level, BoundingBox chamber, BoundingBox writable) {
        BoundingBox near = chamber.inflatedBy(MARGIN);
        int floor = chamber.minY() + 1;
        BlockPos best = null;
        double bestCost = Double.MAX_VALUE;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int minY = Math.max(floor - 6, writable.minY() + 1);
        int maxY = Math.min(floor + 12, writable.maxY() - 2);
        for (int x = Math.max(chamber.minX() - REACH, writable.minX() + 2); x <= Math.min(chamber.maxX() + REACH, writable.maxX() - 2); x++) {
            for (int z = Math.max(chamber.minZ() - REACH, writable.minZ() + 2); z <= Math.min(chamber.maxZ() + REACH, writable.maxZ() - 2); z++) {
                for (int y = minY; y <= maxY; y++) {
                    if (near.isInside(x, y, z)) {
                        continue;
                    }
                    int sideways = Math.max(Math.abs(x - Mth.clamp(x, chamber.minX(), chamber.maxX())),
                            Math.abs(z - Mth.clamp(z, chamber.minZ(), chamber.maxZ())));
                    int vertical = Math.abs(y - floor);
                    if (vertical > sideways) {
                        continue; // steeper than a staircase: you couldn't walk it
                    }
                    double cost = sideways + 2.0 * vertical;
                    if (cost >= bestCost || !isAir(level, pos.set(x, y, z)) || !isAir(level, pos.set(x, y + 1, z))
                            || !isCave(level, x, y, z)) {
                        continue;
                    }
                    best = new BlockPos(x, y, z);
                    bestCost = cost;
                }
            }
        }
        return best;
    }

    private static boolean isCave(Blocks level, int cx, int cy, int cz) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int air = 0;
        for (int x = cx - 2; x <= cx + 2; x++) {
            for (int y = cy; y <= cy + 2; y++) {
                for (int z = cz - 2; z <= cz + 2; z++) {
                    if (isAir(level, pos.set(x, y, z)) && ++air >= CAVE_AIR) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isAir(Blocks level, BlockPos pos) {
        return level.get(pos).isAir();
    }

    private static void clear(Blocks level, BoundingBox chamber, BoundingBox writable, BlockPos pos) {
        if (chamber.isInside(pos) || !writable.isInside(pos)) {
            return;
        }
        BlockState state = level.get(pos);
        // never fluids, bedrock and the other unbreakable blocks (reinforced deepslate), or chests and spawners
        if (state.isAir() || !state.getFluidState().isEmpty() || state.hasBlockEntity() || state.getBlock().defaultDestroyTime() < 0.0F) {
            return;
        }
        level.set(pos, net.minecraft.world.level.block.Blocks.CAVE_AIR.defaultBlockState());
    }
}
