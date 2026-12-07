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
 * Katana Atômica (v1.2.0, Etapa J): the altar katana, made at the Altar do Vento (Torre do Vento)
 * from a netherite katana; its enchantments carry over, but not the Corte (the double slash already
 * is the weapon). One-handed, no lasting slowness: the cost is in the slash and in the perk.
 *
 * <p>8 damage, 1.6 attacks/s, 3 blocks of reach, 2200 durability ({@code weapons.atomic.*}). Right
 * click: the Corte Duplo; combo Átomo. Everything else is in {@link com.betterpvp.combat.AtomicKatana}.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public class AtomicKatanaItem extends Item {
    public static final int DURABILITY = 2200;
    public static final float DAMAGE = 8.0F;
    public static final float SPEED = 1.6F;
    public static final float REACH = 3.0F;
    public static final Identifier REACH_ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "atomic_katana_reach");

    public AtomicKatanaItem(Item.Properties properties) {
        super(properties);
    }

    /** The registered properties: everything but the name. */
    public static Item.Properties properties(Item.Properties properties) {
        return properties.rarity(Rarity.EPIC)
                .durability(DURABILITY)
                .attributes(attributes(DAMAGE, SPEED))
                .component(DataComponents.WEAPON, new Weapon(1))
                .enchantable(15)
                .fireResistant();
    }

    static ItemAttributeModifiers attributes(float damage, float speed) {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, damage - 1.0F, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED,
                        new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, speed - 4.0F, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ENTITY_INTERACTION_RANGE,
                        new AttributeModifier(REACH_ID, REACH - 3.0F, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }

    /** The server config's damage and speed, when they differ from the defaults (the config is synced, so tooltips match). */
    @SubscribeEvent
    static void onAttributes(ItemAttributeModifierEvent event) {
        if (!(event.getItemStack().getItem() instanceof AtomicKatanaItem) || !ServerConfig.SPEC.isLoaded()) {
            return;
        }
        float damage = ServerConfig.ATOMIC_DAMAGE.get().floatValue();
        float speed = ServerConfig.ATOMIC_ATTACK_SPEED.get().floatValue();
        if (damage == DAMAGE && speed == SPEED) {
            return;
        }
        for (ItemAttributeModifiers.Entry entry : attributes(damage, speed).modifiers()) {
            event.replaceModifier(entry.attribute(), entry.modifier(), entry.slot());
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.betterpvp.atomic_katana.desc").withStyle(ChatFormatting.DARK_GRAY));
    }
}
