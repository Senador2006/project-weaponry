package com.betterpvp.trim;

import java.util.HashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.betterpvp.config.ServerConfig;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;

/**
 * Which pattern has which ability (v1.3.0). A pattern without one (another mod's, or one not made
 * yet) does nothing: no HUD, no tooltip line, the key is ignored.
 */
public final class TrimAbilities {
    private static final Map<ResourceKey<TrimPattern>, TrimAbility> ABILITIES = new HashMap<>();

    static {
        // Tier I — Comum
        register(TrimPatterns.COAST, new CoastAbility());
        register(TrimPatterns.SENTRY, new SentryAbility());
        register(TrimPatterns.WILD, new WildAbility());
        register(TrimPatterns.DUNE, new DuneAbility());
        // Tier II — Incomum
        register(TrimPatterns.VEX, new VexAbility());
        register(TrimPatterns.EYE, new EyeAbility());
        register(TrimPatterns.WAYFINDER, new WayfinderAbility());
        register(TrimPatterns.SHAPER, new ShaperAbility());
        register(TrimPatterns.RAISER, new RaiserAbility());
        register(TrimPatterns.HOST, new HostAbility());
        // Tier III — Raro
        register(TrimPatterns.TIDE, new TideAbility());
        register(TrimPatterns.SNOUT, new SnoutAbility());
        register(TrimPatterns.RIB, new RibAbility());
        register(TrimPatterns.BOLT, new BoltAbility());
        register(TrimPatterns.FLOW, new FlowAbility());
        // Tier IV — Épico
        register(TrimPatterns.WARD, new WardAbility());
        register(TrimPatterns.SPIRE, new SpireAbility());
        // Tier V — Lendário
        register(TrimPatterns.SILENCE, new SilenceAbility());
    }

    public static void register(ResourceKey<TrimPattern> pattern, TrimAbility ability) {
        ABILITIES.put(pattern, ability);
    }

    /** Every pattern with an ability (the guide lists them), unordered and read-only. */
    public static Map<ResourceKey<TrimPattern>, TrimAbility> all() {
        return java.util.Collections.unmodifiableMap(ABILITIES);
    }

    public static @Nullable TrimAbility get(@Nullable ResourceKey<TrimPattern> pattern) {
        return pattern == null ? null : ABILITIES.get(pattern);
    }

    /** The ability whose pattern id ("minecraft:coast") or combination id ("betterpvp:inferno") is {@code id}, or null. */
    public static @Nullable TrimAbility byId(String id) {
        for (Map.Entry<ResourceKey<TrimPattern>, TrimAbility> entry : ABILITIES.entrySet()) {
            if (entry.getKey().identifier().toString().equals(id)) {
                return entry.getValue();
            }
        }
        TrimCombo combo = TrimCombos.byId(id);
        return combo == null ? null : combo.ability();
    }

    /** The general switch, {@code trims.trimAbilitiesEnabled}. */
    public static boolean isEnabled() {
        return !ServerConfig.SPEC.isLoaded() || ServerConfig.TRIMS_ENABLED.getAsBoolean();
    }

    public static int warmupTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.TRIM_WARMUP.getAsInt() : 200;
    }

    private TrimAbilities() {}
}
