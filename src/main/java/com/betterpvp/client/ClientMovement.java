package com.betterpvp.client;

import com.betterpvp.client.finisher.FinisherClient;
import com.betterpvp.config.ComboConfig;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.combat.WeaponRules;
import com.betterpvp.BetterPvP;
import com.betterpvp.client.animation.ModAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.movement.MovementRules;
import com.betterpvp.movement.MovementState;
import com.betterpvp.network.MovementActionPayload;
import com.betterpvp.network.MovementActionPayload.Action;
import com.betterpvp.registry.ModAttachments;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Client side of the movement abilities: reads input, moves the local player right away
 * (so it feels instant even with ping) and tells the server, which validates it.
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class ClientMovement {
    /** Fraction of dash speed kept after the dash ends, so air dashes don't drift for blocks. */
    private static final double DASH_EXIT_SPEED = 0.25;
    /** Slide pose blends in/out over ~3 ticks. */
    private static final float SLIDE_VISUAL_STEP = 0.34F;
    private static final int SLIDE_FADE_TICKS = 3;
    /** Grappling Hook pull speed (blocks per tick), give-up time and arrival distance. */
    private static final double GRAPPLE_SPEED = 1.2;
    private static final int GRAPPLE_MAX_TICKS = 60;
    private static final double GRAPPLE_ARRIVE_DISTANCE = 1.3;

    private static boolean wasOnGround;
    private static boolean wasSprinting;
    private static boolean previousShift;

    @SubscribeEvent
    static void onClientTickPre(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            wasOnGround = player.onGround();
            wasSprinting = player.isSprinting();
        }
    }

    @SubscribeEvent
    static void onClientTickPost(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        KeyMapping jumpKey = minecraft.options.keyJump;
        if (player == null || !MovementRules.isEnabled() || FinisherClient.isLocalCinematic()) {
            previousShift = false;
            // Drop presses made while disabled so they don't fire later.
            while (ModKeyMappings.DASH.consumeClick()) { }
            while (jumpKey.consumeClick()) { }
            return;
        }
        MovementState state = player.getData(ModAttachments.MOVEMENT);
        boolean shift = player.input.keyPresses.shift();

        while (ModKeyMappings.DASH.consumeClick()) {
            tryDash(player, state);
        }
        // Count every jump key press (vanilla only polls isDown, so a quick second tap between
        // two ticks would otherwise be missed). Presses made while on the ground are the normal jump.
        boolean airborne = !wasOnGround && !player.onGround();
        while (jumpKey.consumeClick()) {
            if (airborne) {
                tryDoubleJump(player, state);
            }
        }
        // Sneak pressed while sprinting on the ground.
        if (shift && !previousShift && wasOnGround && wasSprinting) {
            trySlide(player, state);
        }
        // Mace combo perk: sneak in the air = dive straight down.
        if (shift && !previousShift && !wasOnGround && !player.onGround()
                && WeaponRules.isMace(player.getMainHandItem()) && Combos.isPerkActive(player, ComboType.MACE)) {
            Vec3 v = player.getDeltaMovement();
            player.setDeltaMovement(v.x * 0.5, -ComboConfig.maceDiveSpeed(), v.z * 0.5);
        }

        previousShift = shift;
    }

    /** Runs before the player moves each tick: applies dash/slide velocity and poses. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide()) {
            return;
        }
        boolean sliding;
        if (player instanceof LocalPlayer local) {
            tickLocalPlayer(local);
            sliding = local.getData(ModAttachments.MOVEMENT).isSliding();
        } else {
            // Other players: slide state comes from the synced flag.
            sliding = player.getData(ModAttachments.SLIDING);
            player.setForcedPose(sliding ? Pose.SWIMMING : null);
        }
        tickSlideVisual(player, sliding);
    }

    /** Eases the slide pose in/out and starts/stops the limb animation. */
    private static void tickSlideVisual(Player player, boolean sliding) {
        MovementState state = player.getData(ModAttachments.MOVEMENT);
        state.slideVisualOld = state.slideVisual;
        float target = sliding ? 1.0F : 0.0F;
        state.slideVisual = Mth.approach(state.slideVisual, target, SLIDE_VISUAL_STEP);

        if (sliding && !state.slideAnimationPlaying) {
            state.slideAnimationPlaying = true;
            ModAnimations.play(player, ModAnimations.SLIDE, SLIDE_FADE_TICKS);
        } else if (!sliding && state.slideAnimationPlaying) {
            state.slideAnimationPlaying = false;
            ModAnimations.stop(player);
        }
    }

    /** Grappling Hook: start pulling the local player toward {@code target}. */
    public static void startGrapple(Player player, Vec3 target) {
        MovementState state = player.getData(ModAttachments.MOVEMENT);
        state.grappleTarget = target;
        state.grappleTicks = GRAPPLE_MAX_TICKS;
        state.dashTicks = 0;
    }

    private static void tickGrapple(LocalPlayer player, MovementState state) {
        Vec3 toTarget = state.grappleTarget.subtract(player.position().add(0.0, 0.5, 0.0));
        double distance = toTarget.length();
        boolean blocked = state.grappleTicks < GRAPPLE_MAX_TICKS - 2 && (player.horizontalCollision || player.verticalCollisionBelow && toTarget.y < 0);
        if (--state.grappleTicks <= 0 || distance < GRAPPLE_ARRIVE_DISTANCE || blocked) {
            // Arrived or hit something on the way: stop, keeping a little momentum.
            state.grappleTicks = 0;
            player.setDeltaMovement(player.getDeltaMovement().scale(0.3));
            player.resetFallDistance();
            ClientPacketDistributor.sendToServer(new MovementActionPayload(Action.GRAPPLE_END));
            return;
        }
        player.setDeltaMovement(toTarget.scale(Math.min(GRAPPLE_SPEED, distance) / distance));
        player.resetFallDistance();
    }

    private static void tickLocalPlayer(LocalPlayer player) {
        MovementState state = player.getData(ModAttachments.MOVEMENT);
        if (state.grappleTicks > 0) {
            tickGrapple(player, state);
        }
        if (player.onGround()) {
            state.doubleJumpUsed = false;
            state.airDashUsed = false;
        }

        if (player.isFallFlying() && com.betterpvp.combat.DragonHalberd.hasWings(player)) {
            glideAssist(player);
        }
        if (state.dashTicks > 0) {
            state.dashTicks--;
            Vec3 v = state.dashVelocity;
            if (state.dashTicks > 0) {
                player.setDeltaMovement(v.x, 0.0, v.z); // no gravity during the dash
            } else {
                player.setDeltaMovement(v.x * DASH_EXIT_SPEED, player.getDeltaMovement().y, v.z * DASH_EXIT_SPEED);
            }
        }

        if (state.slideTicks > 0 && MovementRules.isEnabled()) {
            int duration = Math.max(1, state.slideDuration);
            float progress = 1.0F - (float) state.slideTicks / duration;
            double speed = Mth.lerp(progress, ServerConfig.SLIDE_START_SPEED.get(), ServerConfig.SLIDE_END_SPEED.get())
                    * MovementRules.slideSpeedMultiplier(player);
            Vec3 dir = state.slideDirection;
            player.setDeltaMovement(dir.x * speed, player.getDeltaMovement().y, dir.z * speed);
            player.setForcedPose(Pose.SWIMMING);
            if (--state.slideTicks == 0) {
                player.setForcedPose(null);
            }
        }
    }

    /**
     * Asas do Dragão: the glide barely loses speed: below the cruise speed it's pushed forward where
     * the player looks, and the air drag is mostly given back.
     */
    private static void glideAssist(LocalPlayer player) {
        double cruise = ServerConfig.DRAGON_WINGS_CRUISE.get();
        Vec3 v = player.getDeltaMovement();
        double speed = v.length();
        if (speed < cruise) {
            v = v.add(player.getLookAngle().scale(Math.min(0.06, cruise - speed)));
        } else if (speed < cruise * 2.5) {
            v = v.scale(1.006); // gives back most of the drag (0.99 a tick) without speeding up forever
        }
        player.setDeltaMovement(v);
    }

    private static void tryDash(LocalPlayer player, MovementState state) {
        if (MovementRules.canWingDash(player, state, 0)) {
            // Asas do Dragão: shoots forward where the player looks.
            player.setDeltaMovement(player.getLookAngle().scale(ServerConfig.DRAGON_WINGS_DASH.get()));
            state.dashReadyAt = player.level().getGameTime() + MovementRules.dashCooldown(player);
            ClientPacketDistributor.sendToServer(new MovementActionPayload(Action.DASH));
            return;
        }
        if (!MovementRules.canDash(player, state, 0)) {
            return;
        }
        Vec2 input = player.input.getMoveVector();
        Vec3 dir = MovementRules.horizontalDirection(player, input.x, input.y);
        int duration = ServerConfig.DASH_DURATION.getAsInt();
        double speed = MovementRules.dashDistance(player) / duration;

        state.dashVelocity = dir.scale(speed);
        state.dashTicks = duration + 1; // +1 braking tick
        state.dashReadyAt = player.level().getGameTime() + MovementRules.dashCooldown(player);
        if (!player.onGround()) {
            state.airDashUsed = true;
        }
        ClientPacketDistributor.sendToServer(new MovementActionPayload(Action.DASH));
    }

    private static void tryDoubleJump(LocalPlayer player, MovementState state) {
        if (!MovementRules.canDoubleJump(player, state)) {
            return;
        }
        state.doubleJumpUsed = true;
        double jump = player.getAttributeValue(Attributes.JUMP_STRENGTH) * MovementRules.doubleJumpStrength(player);
        Vec3 v = player.getDeltaMovement();
        // Replaces vertical speed instead of adding to it: cancels the fall.
        player.setDeltaMovement(v.x, jump, v.z);
        player.resetFallDistance();
        ClientPacketDistributor.sendToServer(new MovementActionPayload(Action.DOUBLE_JUMP));
    }

    private static void trySlide(LocalPlayer player, MovementState state) {
        if (!MovementRules.canSlide(player, state, 0)) {
            return;
        }
        Vec2 input = player.input.getMoveVector();
        int duration = MovementRules.slideDuration(player);
        state.slideDuration = duration;
        state.slideDirection = MovementRules.horizontalDirection(player, input.x, input.y);
        state.slideTicks = duration;
        state.slideReadyAt = player.level().getGameTime() + duration + MovementRules.slideCooldown(player);
        player.setForcedPose(Pose.SWIMMING);
        ClientPacketDistributor.sendToServer(new MovementActionPayload(Action.SLIDE));
    }

    private ClientMovement() {}
}
