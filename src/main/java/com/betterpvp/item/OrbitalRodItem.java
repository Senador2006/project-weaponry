package com.betterpvp.item;

import com.betterpvp.trim.OrbitalCannonAbility;
import com.betterpvp.trim.OrbitalHook;

import org.jspecify.annotations.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Vara Orbital (v1.4.0): what the Canhão Orbital puts in the player's hand. It is cast like a fishing
 * rod, only farther and straighter; reeling it in calls the strike down on the hook. It belongs to the
 * ability ({@link OrbitalCannonAbility}): one that isn't waiting for its strike is gone.
 */
public class OrbitalRodItem extends FishingRodItem {
    public OrbitalRodItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer owner && !OrbitalCannonAbility.isWaiting(owner)) {
            if (!OrbitalCannonAbility.keepsRod(owner)) {
                owner.setItemInHand(hand, ItemStack.EMPTY);
            }
            return InteractionResult.FAIL;
        }
        boolean reeling = player.fishing != null;
        level.playSound(null, player.getX(), player.getY(), player.getZ(), reeling ? SoundEvents.FISHING_BOBBER_RETRIEVE : SoundEvents.FISHING_BOBBER_THROW,
                SoundSource.PLAYERS, 1.0F, reeling ? 0.7F : 0.5F);
        if (player instanceof ServerPlayer owner) {
            if (reeling) {
                OrbitalCannonAbility.reel(owner);
            } else {
                OrbitalHook.cast(owner);
            }
        }
        return InteractionResult.CONSUME; // the ability's animations instead of vanilla's swing
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (!(owner instanceof ServerPlayer player) || !OrbitalCannonAbility.keepsRod(player)) {
            stack.setCount(0); // left over: taken back out of a chest, a player that logged out holding it...
        }
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
