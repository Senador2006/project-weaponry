package com.betterpvp.config;

import java.util.EnumMap;
import java.util.Map;

import com.betterpvp.combo.ComboType;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Combo values, one section per combo (combos.sword, combos.mace, ...). Built into {@link ServerConfig}. */
public final class ComboConfig {
    public enum Targets {
        BOTH,
        PLAYERS_ONLY,
        MOBS_ONLY
    }

    public record Entry(ModConfigSpec.IntValue hits, ModConfigSpec.IntValue window, ModConfigSpec.IntValue perkTicks,
                        ModConfigSpec.IntValue perkCharges, ModConfigSpec.IntValue reload) {}

    private static final Map<ComboType, Entry> ENTRIES = new EnumMap<>(ComboType.class);
    static ModConfigSpec.EnumValue<Targets> targets;
    static ModConfigSpec.DoubleValue maceDiveSpeed;
    static ModConfigSpec.DoubleValue maceDiveDamageCap;
    static ModConfigSpec.DoubleValue daggerStrikeBack;
    static ModConfigSpec.DoubleValue daggerStrikeFront;
    static ModConfigSpec.DoubleValue daggerStrikeBossCap;

    static void build(ModConfigSpec.Builder builder) {
        builder.comment("Combos: land N hits to activate a perk, then wait the Reload Time. Times are in ticks.").push("combos");
        targets = builder.comment("Which hits count toward combos").defineEnum("countHitsOn", Targets.BOTH);
        maceDiveSpeed = builder.comment("Mace perk: downward speed of the sneak dive, in blocks per tick")
                .defineInRange("maceDiveSpeed", 2.5, 0.5, 10.0);
        maceDiveDamageCap = builder.comment("Mace perk: max damage of one mace hit while the perk is active (10 hearts = 20)")
                .defineInRange("maceDiveDamageCap", 20.0, 1.0, 1000.0);
        daggerStrikeBack = builder.comment("Dagger perk (Golpe Mortal): fraction of the target's CURRENT health the strike takes in the back")
                .defineInRange("daggerStrikeBack", 0.5, 0.0, 0.99);
        daggerStrikeFront = builder.comment("Dagger perk: the same from the front")
                .defineInRange("daggerStrikeFront", 0.33, 0.0, 0.99);
        daggerStrikeBossCap = builder.comment("Dagger perk: max damage of the strike on mobs with more than 100 max health")
                .defineInRange("daggerStrikeBossCap", 20.0, 1.0, 1000.0);
        for (ComboType type : ComboType.VALUES) {
            builder.push(type.configName);
            ModConfigSpec.IntValue hits = builder.comment("Hits needed to activate the perk")
                    .defineInRange("hits", type.defaultHits, 1, 100);
            ModConfigSpec.IntValue window = builder.comment(type.interruptible
                            ? "Max ticks between hits (taking damage also resets this combo)"
                            : "Max ticks between hits (taking damage does NOT reset this combo)")
                    .defineInRange("windowTicks", type.defaultWindow, 1, 6000);
            ModConfigSpec.IntValue perk = builder.comment(type.defaultPerkCharges > 0
                            ? "Max ticks the perk waits to be used"
                            : "How long the perk lasts")
                    .defineInRange("perkTicks", type.defaultPerkTicks, 1, 72000);
            ModConfigSpec.IntValue charges = builder.comment("Uses of the perk (0 = timed perk)")
                    .defineInRange("perkCharges", type.defaultPerkCharges, 0, 100);
            ModConfigSpec.IntValue reload = builder.comment("Reload Time after the perk ends")
                    .defineInRange("reloadTicks", type.defaultReload, 0, 72000);
            builder.pop();
            ENTRIES.put(type, new Entry(hits, window, perk, charges, reload));
        }
        builder.pop();
    }

    public static Entry get(ComboType type) {
        return ENTRIES.get(type);
    }

    public static Targets targets() {
        return targets.get();
    }

    public static double maceDiveSpeed() {
        return maceDiveSpeed.get();
    }

    public static double maceDiveDamageCap() {
        return maceDiveDamageCap.get();
    }

    public static double daggerStrikeBack() {
        return daggerStrikeBack.get();
    }

    public static double daggerStrikeFront() {
        return daggerStrikeFront.get();
    }

    public static double daggerStrikeBossCap() {
        return daggerStrikeBossCap.get();
    }

    private ComboConfig() {}
}
