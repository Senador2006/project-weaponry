package com.betterpvp.client.codex;

import java.util.function.Supplier;

import com.betterpvp.registry.ModItems;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The tabs of the {@link CodexScreen}, in order; {@link #NEW} gathers what the current version added or changed. */
public enum CodexCategory {
    NEW("new", 0xFF55D57A, () -> new ItemStack(Items.NETHER_STAR)),
    MOVEMENT("movement", 0xFF6FC3FF, () -> new ItemStack(Items.FEATHER)),
    COMBAT("combat", 0xFFFF6B5A, () -> new ItemStack(Items.IRON_SWORD)),
    WEAPONS("weapons", 0xFFE8C170, () -> new ItemStack(ModItems.IRON_KATANA.get())),
    GADGETS("gadgets", 0xFFB58BFF, () -> new ItemStack(ModItems.COMBAT_BAG.get())),
    LEGENDARY("legendary", 0xFFFF9A3C, () -> new ItemStack(ModItems.WIND_ALTAR.get())),
    TRIMS("trims", 0xFF4FE0D2, () -> new ItemStack(Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE)),
    COMBOS("combos", 0xFFE070E0, () -> new ItemStack(Items.AMETHYST_SHARD)),
    SERVER("server", 0xFFB0B8C4, () -> new ItemStack(Items.COMMAND_BLOCK));

    private final String key;
    private final int color;
    private final Supplier<ItemStack> icon;

    CodexCategory(String key, int color, Supplier<ItemStack> icon) {
        this.key = key;
        this.color = color;
        this.icon = icon;
    }

    public String key() {
        return key;
    }

    /** Its accent color (ARGB): the tab, the list marker and the page's stripe. */
    public int color() {
        return color;
    }

    public ItemStack icon() {
        return icon.get();
    }

    public Component title() {
        return Component.translatable("guide.betterpvp.cat." + key);
    }
}
