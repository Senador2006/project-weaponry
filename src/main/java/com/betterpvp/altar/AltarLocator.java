package com.betterpvp.altar;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Finds the nearest altar for the Bússola do Altar <b>without freezing the server</b>.
 * <p>
 * The vanilla {@code /locate} (and the explorer maps) does all of it in one go on the server thread,
 * and for each candidate spot <i>waits</i> for the chunk to be read from disk (measured: 5 to 300 ms
 * a spot when the disk thread is busy saving) and generates the chunks that could hold one. Here a
 * search is a job that walks the same rings of the same placement grid, in two steps per ring:
 * <ol>
 * <li><b>disk, asynchronous:</b> every spot of the ring asks the disk thread what was saved there
 *     (the saved structure starts), all at once, and the tick doesn't wait for the answers;</li>
 * <li><b>CPU, within {@link #BUDGET_NANOS} a tick:</b> a spot saved with the altar is a hit; one
 *     saved without it is not (chunks generated before the altar existed stay without one); one
 *     never generated runs the structure's own test ({@code findValidGenerationPoint}: biome and
 *     ground), which is exactly what generating it would decide, without generating anything.</li>
 * </ol>
 * The answer is the nearest altar of the first ring that has one (vanilla takes the first it meets
 * in that ring). Answers are cached per dimension, altar and region (the grid cell the player is in)
 * for {@link #CACHE_TICKS}: asking again from the same area costs nothing.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class AltarLocator {
    /** CPU time per tick for all the searches together, so a search never makes a tick noticeably longer. */
    static final long BUDGET_NANOS = 2_000_000L;
    /** How long an answer (found or not) is reused for the same region: 5 minutes. */
    static final long CACHE_TICKS = 20L * 60 * 5;

    /** How a search ended. */
    public enum Outcome { FOUND, NOT_FOUND, WRONG_DIMENSION }

    /** The answer: {@code pos} is null unless {@code FOUND}. */
    public record Result(Outcome outcome, @Nullable GlobalPos pos) {}

    private record CacheKey(ResourceKey<Level> dimension, AltarBlock.Kind kind, int cellX, int cellZ) {}

    private record CacheEntry(@Nullable GlobalPos pos, long expires) {}

    private static final ArrayDeque<Job> JOBS = new ArrayDeque<>();
    private static final Map<CacheKey, CacheEntry> CACHE = new HashMap<>();

    /**
     * Starts a search for the {@code kind} altar nearest to {@code from}; {@code done} runs on the
     * server thread with the answer (right away when it is cached or can't exist here). A player has
     * at most one search per altar kind: asking again while it runs just waits for the same answer.
     */
    public static void locate(ServerLevel level, BlockPos from, AltarBlock.Kind kind, @Nullable UUID owner, Consumer<Result> done) {
        Holder<Structure> structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(kind.structure()).orElse(null);
        if (structure == null) {
            done.accept(new Result(Outcome.NOT_FOUND, null));
            return;
        }
        RandomSpreadStructurePlacement placement = null;
        for (StructurePlacement p : level.getChunkSource().getGeneratorState().getPlacementsForStructure(structure)) {
            if (p instanceof RandomSpreadStructurePlacement random) {
                placement = random;
                break;
            }
        }
        if (placement == null || !level.getServer().getWorldGenSettings().options().generateStructures()) {
            // Its biomes don't exist in this dimension (or structures are off): nothing to look for.
            done.accept(new Result(Outcome.WRONG_DIMENSION, null));
            return;
        }
        int chunkX = SectionPos.blockToSectionCoord(from.getX());
        int chunkZ = SectionPos.blockToSectionCoord(from.getZ());
        CacheKey key = new CacheKey(level.dimension(), kind, Math.floorDiv(chunkX, placement.spacing()),
                Math.floorDiv(chunkZ, placement.spacing()));
        CacheEntry cached = CACHE.get(key);
        if (cached != null && cached.expires > level.getGameTime()) {
            done.accept(cached.pos != null ? new Result(Outcome.FOUND, cached.pos) : new Result(Outcome.NOT_FOUND, null));
            return;
        }
        for (Job job : JOBS) {
            if (job.key.equals(key)) {
                job.callbacks.add(done); // someone is already searching this region: answer both
                return;
            }
        }
        if (owner != null) {
            // a search of this player for this kind elsewhere (another region or dimension) isn't wanted any more
            JOBS.removeIf(job -> owner.equals(job.owner) && job.key.kind() == kind);
        }
        JOBS.add(new Job(level, structure, placement, chunkX, chunkZ, from, key, owner, done,
                ServerConfig.SPEC.isLoaded() ? ServerConfig.ALTAR_COMPASS_RADIUS.getAsInt() : 12));
    }

    /** Searches still running (for the GameTests). */
    public static int running() {
        return JOBS.size();
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (JOBS.isEmpty()) {
            return;
        }
        // Each job gets an equal share of the time left. Only the first job of the tick may overrun
        // its share (by one structure test); the first place rotates, so every search keeps moving.
        long start = System.nanoTime();
        long end = start + BUDGET_NANOS;
        int left = JOBS.size();
        boolean first = true;
        List<Job> finished = new ArrayList<>();
        for (Iterator<Job> it = JOBS.iterator(); it.hasNext();) {
            Job job = it.next();
            long now = System.nanoTime();
            first &= !job.step(now + Math.max(0L, (end - now) / left--), first);
            if (job.done) {
                it.remove();
                finished.add(job);
            }
        }
        if (JOBS.size() > 1) {
            JOBS.addLast(JOBS.pollFirst());
        }
        for (Job job : finished) {
            job.finish();
        }
        // Old answers out, so the cache can't grow forever on a busy server.
        if (event.getServer().getTickCount() % 1200 == 0) {
            long now = event.getServer().overworld().getGameTime();
            CACHE.values().removeIf(entry -> entry.expires <= now);
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        JOBS.clear();
        CACHE.clear();
    }

    /** One spot of the grid: its disk read, then its verdict. */
    private static final class Candidate {
        final ChunkPos chunk;
        final CollectFields saved = new CollectFields(new FieldSelector("structures", CompoundTag.TYPE, "starts"));
        final CompletableFuture<Void> read;

        Candidate(ChunkPos chunk, ServerLevel level) {
            this.chunk = chunk;
            this.read = level.getChunkSource().chunkScanner().scanChunk(chunk, saved);
        }
    }

    /** One search, walking ring by ring over the placement grid around the player. */
    private static final class Job {
        private final ServerLevel level;
        private final Holder<Structure> structure;
        private final String structureId;
        private final RandomSpreadStructurePlacement placement;
        private final int originX;
        private final int originZ;
        private final BlockPos from;
        final CacheKey key;
        final @Nullable UUID owner;
        final List<Consumer<Result>> callbacks = new ArrayList<>(2);
        private final int maxRadius;
        private final long structureSeed;
        private final long worldSeed;
        private final List<Candidate> ring = new ArrayList<>();
        private int radius = -1;
        private @Nullable BlockPos best;
        private double bestDistance = Double.MAX_VALUE;
        boolean done;

        Job(ServerLevel level, Holder<Structure> structure, RandomSpreadStructurePlacement placement, int originX, int originZ,
            BlockPos from, CacheKey key, @Nullable UUID owner, Consumer<Result> callback, int maxRadius) {
            this.level = level;
            this.structure = structure;
            this.structureId = structure.unwrapKey().map(k -> k.identifier().toString()).orElse("");
            this.placement = placement;
            this.originX = originX;
            this.originZ = originZ;
            this.from = from;
            this.key = key;
            this.owner = owner;
            this.callbacks.add(callback);
            this.maxRadius = maxRadius;
            this.structureSeed = level.getChunkSource().getGeneratorState().getLevelSeed();
            this.worldSeed = level.getSeed();
            nextRing();
        }

        /** Starts the disk reads of the next ring (or ends the search). */
        private void nextRing() {
            if (best != null || radius >= maxRadius) {
                done = true;
                return;
            }
            radius++;
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.abs(x) != radius && Math.abs(z) != radius) {
                        continue; // only the ring's edge: the inside was the earlier rings
                    }
                    ChunkPos chunk = placement.getPotentialStructureChunk(structureSeed,
                            originX + placement.spacing() * x, originZ + placement.spacing() * z);
                    // the frequency roll, before asking the disk anything (it can't hold one)
                    if (placement.applyAdditionalChunkRestrictions(chunk.x(), chunk.z(), worldSeed)) {
                        ring.add(new Candidate(chunk, level));
                    }
                }
            }
            if (ring.isEmpty()) {
                nextRing();
            }
        }

        /**
         * Judges the spots whose disk read is back, until {@code deadline} (one structure test past it
         * if {@code mayOverrun}); returns whether it ran a structure test.
         */
        boolean step(long deadline, boolean mayOverrun) {
            boolean tested = false;
            for (Iterator<Candidate> it = ring.iterator(); it.hasNext() && !done;) {
                Candidate candidate = it.next();
                if (!candidate.read.isDone()) {
                    continue; // the disk thread hasn't answered yet: next tick
                }
                Boolean saved = savedVerdict(candidate);
                boolean hit;
                if (saved != null) {
                    hit = saved;
                } else {
                    if (System.nanoTime() >= deadline && !(mayOverrun && !tested)) {
                        break; // out of time this tick
                    }
                    hit = wouldGenerate(candidate.chunk);
                    tested = true;
                }
                it.remove();
                if (hit) {
                    BlockPos pos = placement.getLocatePos(candidate.chunk);
                    double distance = pos.distSqr(from);
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = pos;
                    }
                }
            }
            if (!done && ring.isEmpty()) {
                nextRing();
            }
            return tested;
        }

        /** From what the chunk saved: true/false when it was generated, null when it never was. */
        private @Nullable Boolean savedVerdict(Candidate candidate) {
            if (candidate.read.isCompletedExceptionally() || !(candidate.saved.getResult() instanceof CompoundTag tag)) {
                return null;
            }
            var starts = tag.getCompound("structures").flatMap(structures -> structures.getCompound("starts"));
            if (starts.isEmpty()) {
                return null; // saved before structure starts (a proto-chunk): not decided yet
            }
            return starts.get().getCompound(structureId)
                    .map(start -> !"INVALID".equals(start.getStringOr("id", "")))
                    .orElse(false);
        }

        /** The structure's own test for a never generated chunk: what generating it would decide. */
        private boolean wouldGenerate(ChunkPos chunk) {
            var generator = level.getChunkSource().getGenerator();
            return structure.value().findValidGenerationPoint(new Structure.GenerationContext(level.registryAccess(), generator,
                    generator.getBiomeSource(), level.getChunkSource().randomState(), level.getServer().getStructureManager(),
                    worldSeed, chunk, level, structure.value().biomes()::contains)).isPresent();
        }

        void finish() {
            GlobalPos pos = best != null ? GlobalPos.of(level.dimension(), best) : null;
            CACHE.put(key, new CacheEntry(pos, level.getGameTime() + CACHE_TICKS));
            Result result = pos != null ? new Result(Outcome.FOUND, pos) : new Result(Outcome.NOT_FOUND, null);
            BetterPvP.LOGGER.debug("Altar compass: {} from {} -> {}", key.kind(), from, result);
            for (Consumer<Result> callback : callbacks) {
                callback.accept(result);
            }
        }
    }

    private AltarLocator() {}
}
