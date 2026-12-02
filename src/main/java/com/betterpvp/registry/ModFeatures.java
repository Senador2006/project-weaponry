package com.betterpvp.registry;

import com.betterpvp.BetterPvP;
import com.betterpvp.altar.AltarTunnel;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The mod's world generation features. */
public final class ModFeatures {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, BetterPvP.MODID);

    /** The tunnel from the underground altars to the nearest cave (v1.1.0). Added to their biomes by a biome modifier. */
    public static final DeferredHolder<Feature<?>, Feature<NoneFeatureConfiguration>> ALTAR_TUNNEL =
            FEATURES.register("altar_tunnel", AltarTunnel::new);

    public static void register(IEventBus modBus) {
        FEATURES.register(modBus);
    }

    private ModFeatures() {}
}
