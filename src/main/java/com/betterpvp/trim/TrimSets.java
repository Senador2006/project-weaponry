package com.betterpvp.trim;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;

/**
 * Reads the trims on an entity's armor (v1.3.0): a <b>full set</b> is the 4 pieces (helmet,
 * chestplate, leggings, boots) with the <b>same pattern</b>. The material doesn't matter for the
 * set, only for the color of the particles. Cheap (4 component lookups), so it is read on demand.
 */
public final class TrimSets {
    public static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    /** Particle color when the chestplate's material has none (white-ish, like quartz). */
    private static final int DEFAULT_COLOR = 0xE3D4C4;

    /** The smithing template of each vanilla pattern: its icon in the HUD. */
    private static final Map<ResourceKey<TrimPattern>, Item> TEMPLATES = Map.ofEntries(
            Map.entry(TrimPatterns.SENTRY, Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE),
            Map.entry(TrimPatterns.DUNE, Items.DUNE_ARMOR_TRIM_SMITHING_TEMPLATE),
            Map.entry(TrimPatterns.COAST, Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE),
            Map.entry(TrimPatterns.WILD, Items.WILD_ARMOR_TRIM_SMITHING_TEMPLATE),
            Map.entry(TrimPatterns.WARD, Items.WARD_ARMOR_TRIM_SMITHING_TEMPLATE),
            Map.entry(TrimPatterns.EYE, Items.EYE_ARMOR_TRIM_SMITHING_TEMPLATE),
            Map.entry(TrimPatterns.VEX, Items.VEX_ARMOR_TRIM_SMITHING_TEMPLATE),
            Map.entry(TrimPatterns.TIDE, Items.TIDE_ARMOR_TRIM_SMITHING_TEMPLATE),
            Map.entry(TrimPatterns.SNOUT, Items.SNOUT_ARMOR_TRIM_SMITHING_TEMPLATE),
            Map.entry(TrimPatterns.RIB, Items.RIB_ARMOR_TRIM_SMITHING_TEMPLATE),
            Map.entry(TrimPatterns.SPIRE, Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE),
            Map.entry(TrimPatterns.WAYFINDER, Items.WAYFINDER_ARMOR_TRIM_SMITHING_TEMPLATE),
            Map.entry(TrimPatterns.SHAPER, Items.SHAPER_ARMOR_TRIM_SMITHING_TEMPLATE),
            Map.entry(TrimPatterns.SILENCE, Items.SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE),
            Map.entry(TrimPatterns.RAISER, Items.RAISER_ARMOR_TRIM_SMITHING_TEMPLATE),
            Map.entry(TrimPatterns.HOST, Items.HOST_ARMOR_TRIM_SMITHING_TEMPLATE),
            Map.entry(TrimPatterns.FLOW, Items.FLOW_ARMOR_TRIM_SMITHING_TEMPLATE),
            Map.entry(TrimPatterns.BOLT, Items.BOLT_ARMOR_TRIM_SMITHING_TEMPLATE));

    /** The trim on {@code stack}, or null. */
    public static @Nullable ArmorTrim trim(ItemStack stack) {
        return stack.isEmpty() ? null : stack.get(DataComponents.TRIM);
    }

    /** The pattern of the trim on {@code stack}, or null (no trim, or a pattern without a registry key). */
    public static @Nullable ResourceKey<TrimPattern> pattern(ItemStack stack) {
        ArmorTrim trim = trim(stack);
        return trim == null ? null : trim.pattern().unwrapKey().orElse(null);
    }

    /** The pattern all 4 armor pieces share, or null when the set isn't complete. */
    public static @Nullable ResourceKey<TrimPattern> fullSet(LivingEntity entity) {
        ResourceKey<TrimPattern> set = null;
        for (EquipmentSlot slot : ARMOR) {
            ResourceKey<TrimPattern> pattern = pattern(entity.getItemBySlot(slot));
            if (pattern == null || set != null && !set.equals(pattern)) {
                return null;
            }
            set = pattern;
        }
        return set;
    }

    /** How many of the 4 armor pieces {@code entity} wears with {@code pattern} (for the tooltip's "3/4"). */
    public static int count(LivingEntity entity, ResourceKey<TrimPattern> pattern) {
        int count = 0;
        for (EquipmentSlot slot : ARMOR) {
            if (pattern.equals(pattern(entity.getItemBySlot(slot)))) {
                count++;
            }
        }
        return count;
    }

    /** The color of the chestplate trim's material (amethyst = purple, gold = yellow...): the magic circle's color. */
    public static int color(LivingEntity entity) {
        ArmorTrim trim = trim(entity.getItemBySlot(EquipmentSlot.CHEST));
        if (trim == null) {
            return DEFAULT_COLOR;
        }
        TextColor color = trim.material().value().description().getStyle().getColor();
        return color == null ? DEFAULT_COLOR : color.getValue();
    }

    /** The smithing template of {@code pattern} (the HUD icon); a paper for a pattern of another mod. */
    public static Item template(ResourceKey<TrimPattern> pattern) {
        return TEMPLATES.getOrDefault(pattern, Items.PAPER);
    }

    /** {@code pattern}'s holder name as written in translation keys and the config: "coast", "sentry"... */
    public static String name(ResourceKey<TrimPattern> pattern) {
        return pattern.identifier().getPath();
    }

    private TrimSets() {}
}
