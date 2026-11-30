package com.betterpvp.item;

import com.betterpvp.config.ServerConfig;
import com.betterpvp.registry.ModEffects;
import com.betterpvp.registry.ModSounds;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Bandagem (v0.3.0): the answer to Sangramento. Wrapping it takes {@code bandage.useTicks} (2 s)
 * standing still; moving cancels it. Then it stops the bleeding and heals
 * {@code bandage.heal} (2 hearts). One per use.
 */
public class BandageItem extends Item {
    /** Horizontal speed (blocks/tick) above which the player counts as moving. */
    private static final double STILL = 0.03;

    public BandageItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        if (!level.isClientSide()) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.BANDAGE_USE.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return useTicks();
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BRUSH;
    }

    /** Moving (not just turning) interrupts the wrapping. */
    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int ticksRemaining) {
        if (!level.isClientSide() && isMoving(entity)) {
            entity.stopUsingItem();
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (level instanceof ServerLevel serverLevel) {
            apply(serverLevel, entity);
            if (!(entity instanceof Player player && player.getAbilities().instabuild)) {
                stack.shrink(1);
            }
        }
        return stack;
    }

    /** Stops the bleeding and heals. */
    public static void apply(ServerLevel level, LivingEntity entity) {
        entity.removeEffect(ModEffects.BLEEDING);
        entity.heal(ServerConfig.BANDAGE_HEAL.get().floatValue());
        level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), ModSounds.BANDAGE_USE.get(), SoundSource.PLAYERS, 1.0F, 1.3F);
    }

    public static int useTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.BANDAGE_USE_TICKS.getAsInt() : 40;
    }

    private static boolean isMoving(LivingEntity entity) {
        Vec3 delta = entity.position().subtract(entity.xo, entity.yo, entity.zo);
        return delta.horizontalDistance() > STILL;
    }
}
