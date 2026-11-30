package com.betterpvp.item;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.Weapon;

/**
 * Martelo do Trovão (v0.4.0): a mace in everything the vanilla one does (the smash attack that grows
 * with the fall, Density, Breach, Wind Burst, the same enchantments), a bit stronger. It isn't a
 * mace for the mod: no chain, no mace combo (the Mergulho), no mace finisher. Made at the Altar do
 * Trovão from a mace, during a thunderstorm (its enchantments carry over).
 *
 * <p>8 damage (mace 6), 0.6 attacks/s (same), 2200 durability, fireproof. The Raio on the right
 * click, the Tempestade combo and the Ira do Trovão live in {@link com.betterpvp.combat.ThunderHammer}.
 */
public class ThunderHammerItem extends MaceItem {
    public static final int DURABILITY = 2200;
    public static final float DAMAGE = 8.0F;
    public static final float SPEED = 0.6F;

    public ThunderHammerItem(Item.Properties properties) {
        super(properties);
    }

    /** The registered properties: everything but the name. */
    public static Item.Properties properties(Item.Properties properties) {
        return properties.rarity(Rarity.EPIC)
                .durability(DURABILITY)
                .component(DataComponents.TOOL, MaceItem.createToolProperties())
                .repairable(Items.BREEZE_ROD)
                .attributes(attributes())
                .enchantable(15)
                .component(DataComponents.WEAPON, new Weapon(1))
                .fireResistant();
    }

    public static ItemAttributeModifiers attributes() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(BASE_ATTACK_DAMAGE_ID, DAMAGE - 1.0F, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED,
                        new AttributeModifier(BASE_ATTACK_SPEED_ID, SPEED - 4.0F, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.betterpvp.thunder_hammer.desc").withStyle(ChatFormatting.DARK_GRAY));
        builder.accept(Component.translatable("item.betterpvp.thunder_hammer.strike").withStyle(ChatFormatting.GRAY));
    }
}
