package com.betterpvp.combat;

import com.betterpvp.config.ServerConfig;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * "Está nas costas" (v0.3.0, Etapa A): the attacker is in the target's back when it stands inside
 * a cone behind the target ({@code weapons.backstabAngle}, 120° by default). Uses the target's
 * body rotation, not the head, so turning only the camera doesn't protect a player.
 */
public final class Backstab {
    /** Slack so a position right on the cone's edge still counts despite rounding. */
    private static final double EDGE_SLACK = 1.0E-3;

    public static boolean isBehind(Entity target, Entity attacker) {
        if (isReapHit(target, attacker)) {
            return true; // Ceifa: the uppercut left it hanging in the air, back exposed
        }
        return isBehind(target, attacker, ServerConfig.SPEC.isLoaded() ? ServerConfig.BACKSTAB_ANGLE.getAsInt() : 120);
    }

    /** Whether {@code attacker} is inside the {@code coneDegrees}-wide cone behind {@code target}. */
    public static boolean isBehind(Entity target, Entity attacker, double coneDegrees) {
        double dx = attacker.getX() - target.getX();
        double dz = attacker.getZ() - target.getZ();
        if (dx * dx + dz * dz < 1.0E-6) {
            return false; // same spot: no direction to judge by
        }
        float yaw = target instanceof LivingEntity living ? living.yBodyRot : target.getYRot();
        // Where the target faces (Minecraft yaw: 0 = +Z, 90 = -X), and the attacker's direction.
        double facing = Math.toDegrees(Math.atan2(-Mth.sin(yaw * Mth.DEG_TO_RAD), Mth.cos(yaw * Mth.DEG_TO_RAD)));
        double toAttacker = Math.toDegrees(Math.atan2(dx, dz));
        // 180 = straight behind; inside the cone when within half its width of that.
        double offFacing = Math.abs(Mth.wrapDegrees(toAttacker - facing));
        return 180.0 - offFacing <= coneDegrees / 2.0 + EDGE_SLACK;
    }

    /** The Ceifa swap hit (scythe uppercut, then the dagger) on {@code target} this tick. */
    public static boolean isReapHit(Entity target, Entity attacker) {
        if (!(attacker instanceof net.minecraft.world.entity.player.Player player)) {
            return false;
        }
        CombatState state = player.getData(com.betterpvp.registry.ModAttachments.COMBAT);
        return state.reapTarget == target.getId() && state.reapTick == player.level().getGameTime();
    }

    private Backstab() {}
}
