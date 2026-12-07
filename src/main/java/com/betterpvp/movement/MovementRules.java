package com.betterpvp.movement;

import net.minecraft.world.entity.EquipmentSlot;
import com.betterpvp.registry.ModEnchantments;
import com.betterpvp.config.ServerConfig;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Conditions shared by the client (prediction) and the server (validation).
 * Ground/sprint checks that depend on precise timing are done only on the client,
 * because the server's view of them can lag a tick behind.
 */
public final class MovementRules {
    /** Server tolerance for cooldowns, since client and server game time can drift by a tick or two. */
    public static final long SERVER_GRACE_TICKS = 2;

    public static boolean isEnabled() {
        return ServerConfig.SPEC.isLoaded() && ServerConfig.MOVEMENT_ENABLED.getAsBoolean();
    }

    /** Whether nothing holds the player (Stunned, Entangled, Sticky...): also checked by the trim abilities that move it (v1.3.0). */
    public static boolean canUseAbilities(Player player) {
        return isEnabled()
                && !com.betterpvp.gadget.Entangle.isEntangled(player) // Novelo de Teia
                && !com.betterpvp.gadget.HoneyPuddle.isSticky(player) // Frasco de Mel
                && !com.betterpvp.combat.AtomicKatana.inOwnZone(player) // Átomo: the owner can't leave its circle
                && !(ServerConfig.STUN_BLOCKS_MOVEMENT.getAsBoolean() && com.betterpvp.combat.Stun.isStunned(player))
                && !player.isSpectator()
                && !player.isPassenger()
                && !player.isSleeping()
                && !player.isFallFlying()
                && !player.getAbilities().flying
                && !player.isInWater()
                && !player.isInLava();
    }

    public static boolean canDash(Player player, MovementState state, long grace) {
        return canUseAbilities(player)
                && !state.isSliding()
                && player.level().getGameTime() + grace >= state.dashReadyAt
                && (player.onGround() || !state.airDashUsed);
    }

    public static boolean canDoubleJump(Player player, MovementState state) {
        return canUseAbilities(player)
                && !player.getAbilities().mayfly // creative: double tap jump toggles flight instead
                && !player.onClimbable()
                && !state.doubleJumpUsed;
    }

    public static boolean canSlide(Player player, MovementState state, long grace) {
        return canUseAbilities(player)
                && !state.isSliding()
                && !state.isDashing()
                && player.level().getGameTime() + grace >= state.slideReadyAt;
    }

    /** Slide length in ticks: config + 5 ticks (0.25 s) per level of the Slide enchantment on the leggings. */
    public static int slideDuration(Player player) {
        return ServerConfig.SLIDE_DURATION.getAsInt()
                + 5 * ModEnchantments.level(player, ModEnchantments.SLIDE, EquipmentSlot.LEGS);
    }

    /**
     * Ticks between two dashes: the config's, times {@code earthbreaker.dashCooldownMultiplier} with the
     * Rompe-Terra in hand, times {@code dragonHalberd.chargeMovesCooldownMultiplier} in a Carga do Dragão.
     */
    public static int dashCooldown(Player player) {
        int ticks = ServerConfig.DASH_COOLDOWN.getAsInt();
        if (com.betterpvp.combat.Earthbreaker.holds(player)) {
            return (int) Math.round(ticks * ServerConfig.EARTHBREAKER_DASH_COOLDOWN_MULTIPLIER.get());
        }
        return com.betterpvp.combat.DragonHalberd.boosted(player)
                ? (int) Math.round(ticks * ServerConfig.DRAGON_CHARGE_MOVES_COOLDOWN.get())
                : ticks;
    }

    /** Dash distance: config + 1.5 blocks per level of Dash on the boots; longer in a Carga do Dragão. */
    public static double dashDistance(Player player) {
        double distance = ServerConfig.DASH_DISTANCE.get() + 1.5 * ModEnchantments.level(player, ModEnchantments.DASH, EquipmentSlot.FEET);
        return com.betterpvp.combat.DragonHalberd.boosted(player) ? distance * ServerConfig.DRAGON_CHARGE_MOVES.get() : distance;
    }

    /** Slide speed multiplier: faster in a Carga do Dragão. */
    public static double slideSpeedMultiplier(Player player) {
        return com.betterpvp.combat.DragonHalberd.boosted(player) ? ServerConfig.DRAGON_CHARGE_MOVES.get() : 1.0;
    }

    /** Ticks between the end of a slide and the next: shorter in a Carga do Dragão. */
    public static int slideCooldown(Player player) {
        int ticks = ServerConfig.SLIDE_COOLDOWN.getAsInt();
        return com.betterpvp.combat.DragonHalberd.boosted(player)
                ? (int) Math.round(ticks * ServerConfig.DRAGON_CHARGE_MOVES_COOLDOWN.get())
                : ticks;
    }

    /**
     * Asas do Dragão (the Alabarda's perk): the Dash also works while gliding, and shoots the player
     * forward where they look ({@code dragonHalberd.wingsDashSpeed}). Same cooldown as the Dash.
     */
    public static boolean canWingDash(Player player, MovementState state, long grace) {
        return isEnabled()
                && player.isFallFlying()
                && com.betterpvp.combat.DragonHalberd.hasWings(player)
                && player.level().getGameTime() + grace >= state.dashReadyAt;
    }

    /** Double jump strength multiplier: config, +25% per level of Double Jump on the boots. */
    public static double doubleJumpStrength(Player player) {
        return ServerConfig.DOUBLE_JUMP_STRENGTH.get()
                * (1.0 + 0.25 * ModEnchantments.level(player, ModEnchantments.DOUBLE_JUMP, EquipmentSlot.FEET));
    }

    /**
     * World-space horizontal direction from movement input (strafe = x, forward = z),
     * falling back to the look direction when there is no input.
     */
    public static Vec3 horizontalDirection(Player player, float strafe, float forward) {
        double yaw = Math.toRadians(player.getYRot());
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        if (Math.abs(strafe) < 1.0E-4F && Math.abs(forward) < 1.0E-4F) {
            forward = 1.0F;
        }
        Vec3 dir = new Vec3(strafe * cos - forward * sin, 0.0, forward * cos + strafe * sin);
        return dir.lengthSqr() < 1.0E-6 ? Vec3.ZERO : dir.normalize();
    }

    private MovementRules() {}
}
