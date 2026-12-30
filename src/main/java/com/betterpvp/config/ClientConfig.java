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

    static {
        BUILDER.push("animations");
    }

    public static final ModConfigSpec.BooleanValue ANIMATED_ATTACKS = BUILDER
            .comment("Each weapon has its own left-click swings instead of vanilla's")
            .define("animatedAttacks", true);

    public static final ModConfigSpec.BooleanValue ANIMATED_ATTACKS_FIRST_PERSON = BUILDER
            .comment("Show those swings in your own first person too (off = vanilla's first-person hands)")
            .define("animatedAttacksFirstPerson", true);

    static {
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    public static BackSlotShow backSlotShow() {
        return SPEC.isLoaded() ? BACKSLOT_SHOW.get() : BackSlotShow.ALL;
    }

    public static boolean showBlood() {
        return !SPEC.isLoaded() || SHOW_BLOOD.getAsBoolean();
    }

    public static boolean animatedAttacks() {
        return !SPEC.isLoaded() || ANIMATED_ATTACKS.getAsBoolean();
    }

    public static boolean animatedAttacksFirstPerson() {
        return !SPEC.isLoaded() || ANIMATED_ATTACKS_FIRST_PERSON.getAsBoolean();
    }

    private ClientConfig() {}
}
