package com.betterpvp.combat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import com.betterpvp.BetterPvP;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

/**
 * What the Corte Ceifador (v0.4.0) steals and what it leaves in its place, loaded from
 * {@code data/<namespace>/reaper_inversion/*.json}:
 *
 * <pre>{@code
 * {
 *   "inversions": { "minecraft:strength": "minecraft:weakness", ... },  // stolen, the target gets the debuff
 *   "steal_only": [ "minecraft:absorption", ... ]                       // stolen, nothing in its place
 * }
 * }</pre>
 *
 * Every file adds to the table (files are read in id order; a later one wins for the same buff), so
 * a datapack can add the effects of other mods. Effects in neither list are left alone.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class ReaperInversions {
    private static final FileToIdConverter LISTER = FileToIdConverter.json("reaper_inversion");

    public record Entry(Map<Holder<MobEffect>, Holder<MobEffect>> inversions, List<Holder<MobEffect>> stealOnly) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.unboundedMap(MobEffect.CODEC, MobEffect.CODEC).optionalFieldOf("inversions", Map.of()).forGetter(Entry::inversions),
                MobEffect.CODEC.listOf().optionalFieldOf("steal_only", List.of()).forGetter(Entry::stealOnly)
        ).apply(instance, Entry::new));
    }

    /** Buff -> the debuff it turns into (empty: only stolen). Keyed by id: holders of one effect aren't always equal. */
    private static volatile Map<ResourceKey<MobEffect>, Optional<Holder<MobEffect>>> table = Map.of();

    /** Whether the Corte Ceifador steals {@code effect}. */
    public static boolean stealable(Holder<MobEffect> effect) {
        return effect.unwrapKey().map(table::containsKey).orElse(false);
    }

    /** The debuff {@code effect} turns into on the target, if any. */
    public static Optional<Holder<MobEffect>> inverse(Holder<MobEffect> effect) {
        return effect.unwrapKey().map(key -> table.getOrDefault(key, Optional.empty())).orElse(Optional.empty());
    }

    public static int size() {
        return table.size();
    }

    @SubscribeEvent
    static void onAddReloadListeners(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "reaper_inversions"), new Loader(event.getRegistryAccess()));
    }

    private static final class Loader extends SimplePreparableReloadListener<Map<Identifier, Entry>> {
        private final HolderLookup.Provider registries;

        Loader(HolderLookup.Provider registries) {
            this.registries = registries;
        }

        @Override
        protected Map<Identifier, Entry> prepare(ResourceManager manager, ProfilerFiller profiler) {
            Map<Identifier, Entry> result = new HashMap<>();
            SimpleJsonResourceReloadListener.scanDirectory(manager, LISTER, registries.createSerializationContext(JsonOps.INSTANCE),
                    Entry.CODEC, result);
            return result;
        }

        @Override
        protected void apply(Map<Identifier, Entry> loaded, ResourceManager manager, ProfilerFiller profiler) {
            Map<ResourceKey<MobEffect>, Optional<Holder<MobEffect>>> merged = new HashMap<>();
            for (Entry entry : new TreeMap<>(loaded).values()) {
                for (Holder<MobEffect> effect : entry.stealOnly()) {
                    effect.unwrapKey().ifPresent(key -> merged.put(key, Optional.empty()));
                }
                entry.inversions().forEach((buff, debuff) -> buff.unwrapKey().ifPresent(key -> merged.put(key, Optional.of(debuff))));
            }
            table = Map.copyOf(merged);
            BetterPvP.LOGGER.info("Loaded {} Corte Ceifador effects", merged.size());
        }
    }

    private ReaperInversions() {}
}
