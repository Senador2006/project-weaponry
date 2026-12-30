package com.betterpvp.registry;

import com.betterpvp.BetterPvP;
import com.betterpvp.particle.PlaneParticleOptions;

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

    /** Lâmina do Abismo: a black-and-crimson crescent around the wielder (Massacre and the spin). Vector: x = delay in ticks. */
    public static final DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> ABYSS_SWEEP = plane("abyss_sweep");

    /** Lâmina do Abismo: a flake of black fire (the arc's wake and the Fúria). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ABYSS_MOTE = simple("abyss_mote");

    /** Rompe-Terra: an amber ember thrown up by the Terremoto. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> AMBER_EMBER = PARTICLES.register("amber_ember",
            () -> new SimpleParticleType(false));

    /** The finishers' blows (v1.4.0): a golden shock ring opening at the point of impact. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> IMPACT_RING = PARTICLES.register("impact_ring",
            () -> new SimpleParticleType(true));

    // The legendaries' own effects (v1.4.0).

    /** Ceifadora: the Corte Ceifador's crescent. Vector: its velocity. */
    public static final DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> REAPER_SLASH = plane("reaper_slash");
    /** Ceifadora: a soul torn off someone. Vector: the way to whoever takes it. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SOUL_STREAM = simple("soul_stream");
    /** Tridente de Sangue: blood drained from someone. Vector: the way to whoever drinks it. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BLOOD_STREAM = simple("blood_stream");
    /** Katana Atômica: the line of a cut, facing the camera. Vector: x = its angle (radians), y = delay in ticks. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ATOMIC_CUT = PARTICLES.register("atomic_cut",
            () -> new SimpleParticleType(true));
    /** Katana Atômica: a cyan star. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ATOMIC_SPARK = simple("atomic_spark");
    /** Katana Atômica: the Átomo's circle on the ground; fades in and out, so one every half life looks still. */
    public static final DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> ATOMIC_CIRCLE = plane("atomic_circle");
    /** Alabarda do Dragão: violet dragon fire. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> DRAGON_FLAME = simple("dragon_flame");
    /** Martelo do Trovão: a jagged arc. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> THUNDER_ARC = simple("thunder_arc");
    /** Besta Sônica: a ring of the wave, across its path. Vector: x = delay in ticks, y = its share of the size. */
    public static final DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> SONIC_RING = plane("sonic_ring");
    /** Coroa: a golden twinkle. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CROWN_GLINT = simple("crown_glint");
    /** Rompe-Terra: the cracked ground, glowing. */
    public static final DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> QUAKE_CRACK = plane("quake_crack");
    /** A ring opening on the ground, in any colour. Vector: x = delay in ticks. */
    public static final DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> SHOCK_RING = plane("shock_ring");

    // The trim abilities' effects (v1.4.0), drawn through particle/TrimVisuals. Greys, tinted by their options, but the last five.

    /** The magic circle under whoever casts. */
    public static final DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> TRIM_CIRCLE = plane("trim_circle");
    /** The Canhão Orbital's mark; fades in and out, so one every half life looks still. */
    public static final DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> TRIM_TARGET = plane("trim_target");
    /** The Olho do Tempo's clock; as the target. */
    public static final DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> TRIM_CLOCK = plane("trim_clock");
    /** A piece of an area's edge; as the target. Vector: the way it points (towards the middle). */
    public static final DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> TRIM_DASH = plane("trim_dash");
    /** Gusts turning around their middle. Vector: x = delay in ticks, y = radians per tick. */
    public static final DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> TRIM_WIND = plane("trim_wind");
    /** A plate of a shield. Vector: the way it faces; roll = how many ticks it lasts. */
    public static final DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> TRIM_HEX = plane("trim_hex");
    /** The front of a wave. Vector: its velocity. */
    public static final DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> TRIM_WAVE = plane("trim_wave");
    /** A beam of light. Vector: the way to its other end; size = its width, roll = how many ticks it lasts. */
    public static final DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> TRIM_RAY = plane("trim_ray");
    /** A glowing speck, facing the camera like the ones below. */
    public static final DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> TRIM_MOTE = speck("trim_mote");
    /** Fire of any colour. */
    public static final DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> TRIM_FLAME = speck("trim_flame");
    /** A symbol over someone's head. Vector: x = which ({@link com.betterpvp.trim.TrimSymbol}). */
    public static final DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> TRIM_SYMBOL = plane("trim_symbol");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TRIM_LEAF = simple("trim_leaf");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TRIM_SNOW = simple("trim_snow");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TRIM_CONFETTI = simple("trim_confetti");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TRIM_WATER = simple("trim_water");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TRIM_HEART = simple("trim_heart");

    private static DeferredHolder<ParticleType<?>, SimpleParticleType> simple(String name) {
        return PARTICLES.register(name, () -> new SimpleParticleType(false));
    }

    private static DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> plane(String name) {
        return PARTICLES.register(name, () -> new PlaneParticleOptions.Type(true));
    }

    /** Small ones that come by the dozen, with a size and a colour. */
    private static DeferredHolder<ParticleType<?>, PlaneParticleOptions.Type> speck(String name) {
        return PARTICLES.register(name, () -> new PlaneParticleOptions.Type(false));
    }

    public static void register(IEventBus modBus) {
        PARTICLES.register(modBus);
    }

    private ModParticles() {}
}
