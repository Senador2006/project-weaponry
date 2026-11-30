package com.betterpvp.item;

import java.util.function.Consumer;

import com.betterpvp.combat.BloodThrownTrident;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Position;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

/**
 * Tridente de Sangue (v0.4.0): a trident in everything (throw, Riptide, Loyalty, Channeling,
 * Impaling, Pull, the same enchantments), a bit stronger, with its own combo instead of the
 * trident's and no finisher. Made at the Altar de Sangue (see {@code AltarRituals}).
 *
 * <p>Melee: 10 damage (trident 9), same swing (1.1/s). Thrown: 8 + {@code bloodTrident.thrownDamageBonus}
 * (default 10, trident 8). 500 durability (trident 250).
 */
public class BloodTridentItem extends TridentItem {
    /** Melee damage on top of the player's 1 (10 in all; the trident has 8, so 9). */
    public static final double ATTACK_DAMAGE = 9.0;
    public static final int DURABILITY = 500;

    public BloodTridentItem(Item.Properties properties) {
        super(properties);
    }

    public static ItemAttributeModifiers createAttributes() {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, ATTACK_DAMAGE, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, -2.9F, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }

    /** The vanilla trident's release, spawning the blood trident's own entity. */
    @Override
    public boolean releaseUsing(ItemStack itemStack, Level level, LivingEntity entity, int remainingTime) {
        if (!(entity instanceof Player player) || this.getUseDuration(itemStack, entity) - remainingTime < THROW_THRESHOLD_TIME) {
            return false;
        }
        float riptide = EnchantmentHelper.getTridentSpinAttackStrength(itemStack, player);
        if (riptide > 0.0F) {
            return super.releaseUsing(itemStack, level, entity, remainingTime); // Riptide: no entity, vanilla as is
        }
        if (itemStack.nextDamageWillBreak()) {
            return false;
        }
        Holder<SoundEvent> sound = EnchantmentHelper.pickHighestLevel(itemStack, EnchantmentEffectComponents.TRIDENT_SOUND)
                .orElse(SoundEvents.TRIDENT_THROW);
        player.awardStat(Stats.ITEM_USED.get(this));
        if (level instanceof ServerLevel serverLevel) {
            itemStack.hurtWithoutBreaking(1, player);
            ItemStack thrown = itemStack.consumeAndReturn(1, player);
            BloodThrownTrident trident = Projectile.spawnProjectileFromRotation(
                    (lvl, owner, stack) -> new BloodThrownTrident(lvl, owner, stack), serverLevel, thrown, player, 0.0F, PROJECTILE_SHOOT_POWER, 1.0F);
            if (player.hasInfiniteMaterials()) {
                trident.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            }
            level.playSound(null, trident, sound.value(), SoundSource.PLAYERS, 1.0F, 0.8F);
        }
        return true;
    }

    @Override
    public Projectile asProjectile(Level level, Position position, ItemStack itemStack, Direction direction) {
        BloodThrownTrident trident = new BloodThrownTrident(level, position.x(), position.y(), position.z(), itemStack.copyWithCount(1));
        trident.pickup = AbstractArrow.Pickup.ALLOWED;
        return trident;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.betterpvp.blood_trident.desc").withStyle(ChatFormatting.DARK_RED));
    }
}
