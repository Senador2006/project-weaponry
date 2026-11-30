package com.betterpvp.registry;

import com.betterpvp.BetterPvP;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The mod's particle types (drawn by client/particle/ModParticleProviders). */
public final class ModParticles {
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, BetterPvP.MODID);

    /**
     * Blood: a dark red dust speck (Sangramento and the finishers). Its own type so each client can
     * turn it off ({@code showBlood} in the client config).
     */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLOOD = PARTICLES.register("blood",
            () -> new SimpleParticleType(false));

    /** Ceifadora: a violet soul wisp (the Corte Ceifador and the reaped target). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> REAPER_SOUL = PARTICLES.register("reaper_soul",
            () -> new SimpleParticleType(false));

    /** Lâmina do Abismo: a black-and-crimson sweep (Massacre and the spin). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ABYSS_SWEEP = PARTICLES.register("abyss_sweep",
            () -> new SimpleParticleType(true));

    /** Rompe-Terra: an amber ember thrown up by the Terremoto. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> AMBER_EMBER = PARTICLES.register("amber_ember",
            () -> new SimpleParticleType(false));

    public static void register(IEventBus modBus) {
        PARTICLES.register(modBus);
    }

    private ModParticles() {}
}
