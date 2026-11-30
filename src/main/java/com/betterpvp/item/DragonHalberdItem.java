package com.betterpvp.item;

import java.util.function.Consumer;

import com.betterpvp.registry.ModTags;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.DamageResistant;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Alabarda do Dragão (v0.4.0): a spear in everything (the jab, the charge on the right click, Lunge
 * and the spear's enchantments), stronger than any vanilla spear, and the only special weapon made
 * with the Dragon Egg (one per world in vanilla), at the Altar do Dragão from a netherite spear.
 * It isn't a spear for the mod: no Perfuração or Lunge combos, no spear finisher.
 *
 * <p>10 damage on the jab (netherite spear 5), 1 jab/s, a harder charge (damage per speed 1.6,
 * netherite 1.2, and it keeps dealing damage longer), 3000 durability. It doesn't burn, blow up nor
 * break on cactus or lightning, and the item never despawns nor gets lost in the void
 * ({@link com.betterpvp.combat.DragonHalberd}).
 */
public class DragonHalberdItem extends Item {
    public static final int DURABILITY = 3000;
    public static final float DAMAGE = 10.0F;
    /** Seconds per jab. */
    public static final float ATTACK_DURATION = 1.0F;

    public DragonHalberdItem(Item.Properties properties) {
        super(properties);
    }

    /** The registered properties: everything but the name. */
    public static Item.Properties properties(Item.Properties properties) {
        // The netherite spear's numbers, except: faster jab (1.15 s), damage per speed 1.6 (1.2) and
        // a longer damage window on the charge (10 s, 8.75 s).
        return properties.spear(ToolMaterial.NETHERITE, ATTACK_DURATION, 1.6F, 0.4F, 2.5F, 9.0F, 5.5F, 5.1F, 10.0F, 4.6F)
                .rarity(Rarity.EPIC)
                .durability(DURABILITY)
                .attributes(attributes())
                .delayedComponent(DataComponents.DAMAGE_RESISTANT, context -> new DamageResistant(context.getOrThrow(ModTags.DRAGON_HALBERD_RESISTS)));
    }

    public static ItemAttributeModifiers attributes() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(BASE_ATTACK_DAMAGE_ID, DAMAGE - 1.0F, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED,
                        new AttributeModifier(BASE_ATTACK_SPEED_ID, 1.0F / ATTACK_DURATION - 4.0F, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.betterpvp.dragon_halberd.desc").withStyle(ChatFormatting.DARK_GRAY));
        builder.accept(Component.translatable("item.betterpvp.dragon_halberd.charge").withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("item.betterpvp.dragon_halberd.egg").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
