package com.betterpvp.movement;

import net.minecraft.world.phys.Vec3;

/**
 * Per-player movement state. Lives on both sides as a non-serialized attachment:
 * the client uses it to predict movement, the server to validate and apply side effects.
 * Cooldowns are stored as the game time at which the ability is ready again.
 */
public final class MovementState {
    public long dashReadyAt;
    public long slideReadyAt;
    public boolean airDashUsed;
    public boolean doubleJumpUsed;

    /** Ticks left in the current dash (client: includes one final braking tick). */
    public int dashTicks;
    public Vec3 dashVelocity = Vec3.ZERO;

    /** Ticks left in the current slide, and its total length (the Slide enchantment makes it longer). */
    public int slideTicks;
    public int slideDuration = 1;
    /** Server: mobs already launched by this slide (Slide enchantment), so each one is hit once. */
    public final java.util.Set<Integer> slideLaunched = new java.util.HashSet<>();
    public Vec3 slideDirection = Vec3.ZERO;

    // ---- grappling hook ----
    /** Client: where the hook pulls the player, and ticks left (0 = not grappling). */
    public Vec3 grappleTarget = Vec3.ZERO;
    public int grappleTicks;
    /** Server: until when a "grapple ended" message is accepted (resets fall damage). */
    public long grappleAllowedUntil;

    // ---- client-only visuals (any player, including remote ones) ----
    /** 0 = standing, 1 = full slide pose. Eased each tick; previous value kept for partial-tick lerp. */
    public float slideVisual;
    public float slideVisualOld;
    /** Whether the slide animation layer is currently playing for this player. */
    public boolean slideAnimationPlaying;

    public boolean isDashing() {
        return dashTicks > 0;
    }

    public boolean isSliding() {
        return slideTicks > 0;
    }
}
