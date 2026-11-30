package com.betterpvp.config;

import java.util.EnumMap;
import java.util.Map;

import com.betterpvp.swap.SwapPair;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Quick Swap values (swaps.*), one section per pair. Built into {@link ServerConfig}. */
public final class SwapConfig {
    /** What happens to vanilla's same-tick "attribute swap" (MC-28289). */
    public enum VanillaSwap {
        /** The mod's pairs work; any other same-tick swap loses the charge (like Paper). */
        REPLACE,
        /** Vanilla is left alone; the mod's pairs work on top. */
        VANILLA,
        /** No carried charge at all (not even in the pairs); only the swap effects. */
        BLOCK
    }

    public record Entry(ModConfigSpec.BooleanValue enabled, ModConfigSpec.IntValue window, ModConfigSpec.IntValue reload) {}

    private static final Map<SwapPair, Entry> ENTRIES = new EnumMap<>(SwapPair.class);
    static ModConfigSpec.BooleanValue enabled;
    static ModConfigSpec.EnumValue<VanillaSwap> vanillaSwap;
    static ModConfigSpec.IntValue minTicksBetweenEffects;
    static ModConfigSpec.BooleanValue bypassOpeningIframes;
    static ModConfigSpec.IntValue comboBonus;
    static ModConfigSpec.DoubleValue ruptureArmorIgnore;
    static ModConfigSpec.DoubleValue ruptureMinCharge;
    static ModConfigSpec.IntValue guardBreakStun;
    static ModConfigSpec.IntValue guardBreakExtraDisable;
    static ModConfigSpec.DoubleValue meteorFallPerLevel;
    static ModConfigSpec.DoubleValue meteorMaxFall;
    static ModConfigSpec.DoubleValue meteorChargeFall;
    static ModConfigSpec.DoubleValue reachBonus;

    static void build(ModConfigSpec.Builder builder) {
        builder.comment("Quick Swap: weapon A opens a short window, a hit with weapon B inside it carries A's attack charge",
                "and triggers the pair's effect (then the pair's Reload Time). Times are in ticks (20 ticks = 1 second).").push("swaps");
        enabled = builder.comment("Enable Quick Swap").define("enabled", true);
        vanillaSwap = builder.comment("Vanilla same-tick attribute swap: REPLACE (only the mod's pairs carry the charge),",
                        "VANILLA (leave vanilla alone) or BLOCK (no carried charge at all, only the effects)")
                .defineEnum("vanillaAttributeSwap", VanillaSwap.REPLACE);
        minTicksBetweenEffects = builder.comment("Minimum ticks between two swap effects (any pairs)")
                .defineInRange("minTicksBetweenEffects", 20, 0, 1200);
        bypassOpeningIframes = builder.comment("The swap hit ignores the invulnerability ticks left by the opening hit")
                .define("bypassOpeningIframes", true);
        comboBonus = builder.comment("How much a swap hit (with its effect) adds to weapon B's combo")
                .defineInRange("comboBonus", 2, 1, 10);
        for (SwapPair pair : SwapPair.VALUES) {
            builder.push(pair.configName);
            ModConfigSpec.BooleanValue on = builder.comment("Enable this pair").define("enabled", true);
            ModConfigSpec.IntValue window = builder.comment("Ticks after the opening to swap to weapon B and hit")
                    .defineInRange("windowTicks", pair.defaultWindow, 1, 200);
            ModConfigSpec.IntValue reload = builder.comment("Reload Time of this pair's effect")
                    .defineInRange("reloadTicks", pair.defaultReload, 0, 72000);
            switch (pair) {
                case RUPTURE -> {
                    ruptureMinCharge = builder.comment("Sword attack charge (0-1) needed to open the window")
                            .defineInRange("minCharge", 0.9, 0.0, 1.0);
                    ruptureArmorIgnore = builder.comment("Fraction of the armor reduction the mace hit ignores, on top of Breach",
                                    "(the window only closes with a mace that has Breach)")
                            .defineInRange("armorIgnore", 0.3, 0.0, 1.0);
                }
                case GUARD_BREAK -> {
                    guardBreakStun = builder.comment("How long the mace hit stuns (no jumping, no blocking, very slow)")
                            .defineInRange("stunTicks", 20, 0, 200);
                    guardBreakExtraDisable = builder.comment("Extra ticks the target's shield stays disabled")
                            .defineInRange("extraDisableTicks", 40, 0, 400);
                }
                case METEOR -> {
                    meteorFallPerLevel = builder.comment("Blocks of fall the lunge is worth for the mace smash: 1.5 + this per Lunge level")
                            .defineInRange("fallPerLungeLevel", 1.25, 0.0, 10.0);
                    meteorChargeFall = builder.comment("Blocks of fall a spear charge that lands is worth (the charge also opens Meteoro)")
                            .defineInRange("chargeFallBlocks", 3.0, 1.5, 30.0);
                    meteorMaxFall = builder.comment("Max blocks of fall the opening is worth")
                            .defineInRange("maxFallBlocks", 4.0, 1.5, 30.0);
                }
                case REACH -> reachBonus = builder.comment("Extra reach of the sword hit, in blocks (about the spear's reach)")
                        .defineInRange("reachBonus", 1.5, 0.0, 5.0);
                case BOARDING, REAP -> { }
            }
            builder.pop();
            ENTRIES.put(pair, new Entry(on, window, reload));
        }
        builder.pop();
    }

    public static boolean enabled() {
        return ServerConfig.SPEC.isLoaded() && enabled.getAsBoolean();
    }

    public static boolean enabled(SwapPair pair) {
        return enabled() && ENTRIES.get(pair).enabled().getAsBoolean();
    }

    public static int window(SwapPair pair) {
        return ENTRIES.get(pair).window().getAsInt();
    }

    public static int reload(SwapPair pair) {
        return ENTRIES.get(pair).reload().getAsInt();
    }

    public static Entry get(SwapPair pair) {
        return ENTRIES.get(pair);
    }

    public static VanillaSwap vanillaSwap() {
        return vanillaSwap.get();
    }

    public static int minTicksBetweenEffects() {
        return minTicksBetweenEffects.getAsInt();
    }

    public static boolean bypassOpeningIframes() {
        return bypassOpeningIframes.getAsBoolean();
    }

    public static int comboBonus() {
        return comboBonus.getAsInt();
    }

    public static double ruptureArmorIgnore() {
        return ruptureArmorIgnore.get();
    }

    public static double ruptureMinCharge() {
        return ruptureMinCharge.get();
    }

    public static int guardBreakStun() {
        return guardBreakStun.getAsInt();
    }

    public static int guardBreakExtraDisable() {
        return guardBreakExtraDisable.getAsInt();
    }

    public static double meteorFallPerLevel() {
        return meteorFallPerLevel.get();
    }

    public static double meteorMaxFall() {
        return meteorMaxFall.get();
    }

    /** Meteoro opened by a lunge: 1.5 + fallPerLungeLevel per Lunge level, in blocks of fall. */
    public static double meteorLungeFall(int lungeLevel) {
        return 1.5 + meteorFallPerLevel() * lungeLevel;
    }

    /** Meteoro opened by a spear charge, in blocks of fall. */
    public static double meteorChargeFall() {
        return meteorChargeFall.get();
    }

    public static double reachBonus() {
        return reachBonus.get();
    }

    private SwapConfig() {}
}
