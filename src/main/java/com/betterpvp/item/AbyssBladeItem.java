package com.betterpvp.item;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import com.betterpvp.BetterPvP;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.Weapon;

/**
 * Lâmina do Abismo (v0.4.0): a two-handed greatsword. Made at the Altar de Sangue from a netherite
 * sword (its enchantments carry over). Takes the melee weapon enchantments but not Sweeping Edge
 * (it isn't in {@code #minecraft:enchantable/sweeping}): every swing already sweeps at full damage.
 *
 * <p>13 damage (netherite sword 8), 0.7 attacks/s, 3.5 blocks of reach, -10% movement speed while
 * held, 2500 durability. Right click guards with the flat of the blade ({@link #guard}). The rest
 * (180° sweep, off hand locked, low-health bonus, the Giro on {@code G}, the Massacre combo and the
 * Fúria) lives in {@link com.betterpvp.combat.AbyssBlade}.
 */
public class AbyssBladeItem extends Item {
    public static final int DURABILITY = 2500;
    public static final float DAMAGE = 13.0F;
    public static final float SPEED = 0.7F;
    public static final float REACH = 3.5F;
    public static final float MOVE_PENALTY = 0.10F;
    /** Share of a frontal hit the guard blocks (projectiles: all of it). */
    public static final float GUARD_REDUCTION = 0.6F;

    public static final Identifier REACH_ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "abyss_blade_reach");
    public static final Identifier SLOW_ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "abyss_blade_weight");

    public AbyssBladeItem(Item.Properties properties) {
        super(properties);
    }

    /** The registered properties: everything but the name. */
    public static Item.Properties properties(Item.Properties properties) {
        return guard(properties.rarity(Rarity.EPIC)
                .durability(DURABILITY)
                .attributes(attributes())
                .component(DataComponents.WEAPON, new Weapon(1))
                .enchantable(15)
                .fireResistant());
    }

    public static ItemAttributeModifiers attributes() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, DAMAGE - 1.0F, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED,
                        new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, SPEED - 4.0F, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ENTITY_INTERACTION_RANGE,
                        new AttributeModifier(REACH_ID, REACH - 3.0F, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.MOVEMENT_SPEED,
                        new AttributeModifier(SLOW_ID, -MOVE_PENALTY, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }

    /**
     * Guarda: blocks 60% of the damage from the front and all of it from arrows and other
     * projectiles (0.6 + 0.4). Axes can't disable it (cooldown scale 0); each blocked hit wears the
     * blade like a shield. Whatever gets through a shield gets through it too.
     */
    private static Item.Properties guard(Item.Properties properties) {
        return properties.delayedComponent(DataComponents.BLOCKS_ATTACKS, context -> new BlocksAttacks(
                0.0F,
                0.0F,
                List.of(new BlocksAttacks.DamageReduction(90.0F, Optional.empty(), 0.0F, GUARD_REDUCTION),
                        new BlocksAttacks.DamageReduction(90.0F, Optional.of(context.getOrThrow(DamageTypeTags.IS_PROJECTILE)),
                                0.0F, 1.0F - GUARD_REDUCTION)),
                new BlocksAttacks.ItemDamageFunction(3.0F, 1.0F, 1.0F),
                Optional.of(context.getOrThrow(DamageTypeTags.BYPASSES_SHIELD)),
                Optional.of(SoundEvents.SHIELD_BLOCK),
                Optional.empty()));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.betterpvp.abyss_blade.desc").withStyle(ChatFormatting.DARK_GRAY));
        builder.accept(Component.translatable("item.betterpvp.abyss_blade.two_handed").withStyle(ChatFormatting.GRAY));
    }
}
