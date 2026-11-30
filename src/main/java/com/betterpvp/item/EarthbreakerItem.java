package com.betterpvp.item;

import java.util.function.Consumer;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.Weapon;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

/**
 * Rompe-Terra (v0.4.0): a two-handed great axe. Made at the Altar da Terra from a netherite axe (its
 * weapon enchantments carry over). Takes Sharpness, Smite, Bane, Knockback, Looting, Unbreaking,
 * Mending and Heavy Slash; it isn't an axe for the game (no axe combo, no Muralha, no axe finisher),
 * but its hits disable shields like one.
 *
 * <p>12 damage (netherite axe 10), 0.8 attacks/s (axe 1.0), {@code earthbreaker.speedPenalty} less
 * movement speed while held, 2500 durability. The rest (two hands, armor ignore, the Terremoto on
 * {@code G}, the Tremor combo and the Abalo) lives in {@link com.betterpvp.combat.Earthbreaker}.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public class EarthbreakerItem extends Item {
    public static final int DURABILITY = 2500;
    public static final float DAMAGE = 12.0F;
    public static final float SPEED = 0.8F;
    /** Like an axe: a hit on a raised shield disables it this long. */
    public static final float SHIELD_DISABLE_SECONDS = 5.0F;
    public static final double DEFAULT_MOVE_PENALTY = 0.15;

    public static final Identifier WEIGHT_ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "earthbreaker_weight");

    public EarthbreakerItem(Item.Properties properties) {
        super(properties);
    }

    /** The registered properties: everything but the name. */
    public static Item.Properties properties(Item.Properties properties) {
        return properties.rarity(Rarity.EPIC)
                .durability(DURABILITY)
                .attributes(attributes(DEFAULT_MOVE_PENALTY))
                .component(DataComponents.WEAPON, new Weapon(1, SHIELD_DISABLE_SECONDS))
                .enchantable(15)
                .fireResistant();
    }

    public static ItemAttributeModifiers attributes(double movePenalty) {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, DAMAGE - 1.0F, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED,
                        new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, SPEED - 4.0F, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.MOVEMENT_SPEED,
                        new AttributeModifier(WEIGHT_ID, -movePenalty, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }

    /** The weight from the config, when it isn't the default. */
    @SubscribeEvent
    static void onAttributes(ItemAttributeModifierEvent event) {
        if (!(event.getItemStack().getItem() instanceof EarthbreakerItem) || !ServerConfig.SPEC.isLoaded()) {
            return;
        }
        double penalty = ServerConfig.EARTHBREAKER_SPEED_PENALTY.get();
        if (penalty != DEFAULT_MOVE_PENALTY) {
            event.replaceModifier(Attributes.MOVEMENT_SPEED,
                    new AttributeModifier(WEIGHT_ID, -penalty, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
                    EquipmentSlotGroup.MAINHAND);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.betterpvp.earthbreaker.desc").withStyle(ChatFormatting.DARK_GRAY));
        builder.accept(Component.translatable("item.betterpvp.earthbreaker.quake").withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("item.betterpvp.earthbreaker.two_handed").withStyle(ChatFormatting.GRAY));
    }
}
