package com.betterpvp.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client-side config (this player's own preferences; visual only). */
public final class ClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    /** Whose weapons are drawn on the body. */
    public enum BackSlotShow { ALL, SELF, OFF }

    static {
        BUILDER.push("backslot");
    }

    public static final ModConfigSpec.EnumValue<BackSlotShow> BACKSLOT_SHOW = BUILDER
            .comment("Weapons from the hotbar shown on the body (back and waist): ALL players, only SELF, or OFF")
            .defineEnum("show", BackSlotShow.ALL);

    static {
        BUILDER.pop();
    }

    public static final ModConfigSpec.BooleanValue SHOW_BLOOD = BUILDER
            .comment("Show the red particles of Sangramento (bleeding) and of the finishers")
            .define("showBlood", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    public static BackSlotShow backSlotShow() {
        return SPEC.isLoaded() ? BACKSLOT_SHOW.get() : BackSlotShow.ALL;
    }

    public static boolean showBlood() {
        return !SPEC.isLoaded() || SHOW_BLOOD.getAsBoolean();
    }

    private ClientConfig() {}
}
