package com.betterpvp.item;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Besta Sônica (v0.4.0): a crossbow in everything (loading, Multishot, Piercing, Quick Charge,
 * fireworks, the mod's Grappling Hook and Double Arrow), but every so often its shot is a sonic
 * wave instead of an arrow ({@link com.betterpvp.combat.SonicCrossbow}). Made at the Altar do Eco
 * from a crossbow (its enchantments carry over). 1200 durability (crossbow 465), fireproof.
 */
public class SonicCrossbowItem extends CrossbowItem {
    public static final int DURABILITY = 1200;

    public SonicCrossbowItem(Item.Properties properties) {
        super(properties);
    }

    /** The registered properties: everything but the name. */
    public static Item.Properties properties(Item.Properties properties) {
        return properties.rarity(Rarity.EPIC)
                .stacksTo(1)
                .durability(DURABILITY)
                .component(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY)
                .enchantable(1)
                .fireResistant();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.betterpvp.sonic_crossbow.desc").withStyle(ChatFormatting.DARK_GRAY));
        builder.accept(Component.translatable("item.betterpvp.sonic_crossbow.wave").withStyle(ChatFormatting.GRAY));
    }
}
