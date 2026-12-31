package com.betterpvp.movement;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import com.betterpvp.registry.ModEnchantments;
import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.network.MovementActionPayload;
import com.betterpvp.registry.ModAttachments;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server side of the movement abilities. The client moves the player itself (movement is
 * client-authoritative in Minecraft); the server validates cooldowns and applies the parts
 * it owns: fall distance, food exhaustion, the slide hitbox, and effects other players see.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class ServerMovement {

    public static void handleAction(MovementActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        MovementState state = player.getData(ModAttachments.MOVEMENT);
        long now = player.level().getGameTime();

        switch (payload.action()) {
            case DASH -> {
                if (MovementRules.canWingDash(player, state, MovementRules.SERVER_GRACE_TICKS)) {
                    state.dashReadyAt = now + MovementRules.dashCooldown(player);
                    player.causeFoodExhaustion(ServerConfig.DASH_EXHAUSTION.get().floatValue());
                    effects(player, ParticleTypes.REVERSE_PORTAL, 20, SoundEvents.ENDER_DRAGON_FLAP, 1.0F, 1.2F);
                    return;
                }
                if (!MovementRules.canDash(player, state, MovementRules.SERVER_GRACE_TICKS)) {
                    return;
                }
                state.dashReadyAt = now + MovementRules.dashCooldown(player);
                if (!player.onGround()) {
                    state.airDashUsed = true;
                }
                player.causeFoodExhaustion(ServerConfig.DASH_EXHAUSTION.get().floatValue());
                effects(player, ParticleTypes.POOF, 6, SoundEvents.ENDER_DRAGON_FLAP, 0.4F, 1.6F);
            }
            case DOUBLE_JUMP -> {
                if (!MovementRules.canDoubleJump(player, state)) {
                    return;
                }
                state.doubleJumpUsed = true;
                player.resetFallDistance();
                effects(player, ParticleTypes.CLOUD, 8, SoundEvents.BREEZE_JUMP, 0.6F, 1.2F);
            }
            case GRAPPLE_END -> {
                // The client finished a grapple pull: no fall damage from the flight.
                if (now <= state.grappleAllowedUntil) {
                    state.grappleAllowedUntil = 0;
                    player.resetFallDistance();
                    com.betterpvp.combat.ServerCombat.broadcastAnimation(player, null, false);
                    // Quick Swap "Abordagem" (crossbow -> axe): arriving opens the window.
                    com.betterpvp.swap.Swaps.open(player, com.betterpvp.swap.SwapPair.BOARDING, 1.0F, null);
                }
            }
            case SLIDE -> {
                if (!MovementRules.canSlide(player, state, MovementRules.SERVER_GRACE_TICKS)) {
                    return;
                }
                int duration = MovementRules.slideDuration(player);
                state.slideTicks = duration;
                state.slideDuration = duration;
                state.slideLaunched.clear();
                state.slideReadyAt = now + duration + MovementRules.slideCooldown(player);
                // Shrink the hitbox now, before the next movement packets are validated.
                player.setForcedPose(Pose.SWIMMING);
                player.setPose(Pose.SWIMMING);
                player.setData(ModAttachments.SLIDING, Boolean.TRUE);
                effects(player, ParticleTypes.POOF, 4, SoundEvents.BREEZE_SLIDE, 0.6F, 1.0F);
            }
        }
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) {
            return;
        }
        MovementState state = player.getData(ModAttachments.MOVEMENT);
        if (player.onGround()) {
            state.doubleJumpUsed = false;
            state.airDashUsed = false;
        }
        if (state.slideTicks > 0) {
            launchMobsInSlidePath(player, state);
        }
        if (state.slideTicks > 0 && --state.slideTicks == 0) {
            // Vanilla picks crawling on its own if the player ended under a 1-block ceiling.
            player.setForcedPose(null);
            player.setData(ModAttachments.SLIDING, Boolean.FALSE);
        }
    }

    /** Slide enchantment: mobs right in front of the sliding player get launched upward, once each. */
    private static void launchMobsInSlidePath(Player player, MovementState state) {
        int level = ModEnchantments.level(player, ModEnchantments.SLIDE, EquipmentSlot.LEGS);
        if (level <= 0) {
            return;
        }
        double yaw = Math.toRadians(player.getYRot());
        Vec3 forward = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
        AABB area = player.getBoundingBox().expandTowards(forward).inflate(0.3, 0.6, 0.3);
        double launch = 0.2 + 0.2 * level; // 0.4 / 0.6 / 0.8
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, area,
                e -> e != player && e.isAlive() && !e.isSpectator())) {
            if (state.slideLaunched.add(target.getId())) {
                target.setDeltaMovement(target.getDeltaMovement().x, launch, target.getDeltaMovement().z);
                target.hurtMarked = true;
            }
        }
    }

    private static void effects(ServerPlayer player, SimpleParticleType particle, int count,
                                SoundEvent sound, float volume, float pitch) {
        ServerLevel level = player.level();
        level.sendParticles(particle, player.getX(), player.getY() + 0.1, player.getZ(), count, 0.25, 0.05, 0.25, 0.02);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    private ServerMovement() {}
}
