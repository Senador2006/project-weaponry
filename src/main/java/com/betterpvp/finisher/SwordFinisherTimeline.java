package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Script of the sword finisher cutscene, shared by server and client so both place the actors
 * identically. Everything is relative to the anchor A (the attacker's feet at the start) and
 * the forward direction f (attacker → target).
 *
 * <pre>
 * Scene 1  0-18  wide side shot: both face each other, the enemy steps in
 * Scene 2 18-32  low angle: the enemy leaps at the player, sword up
 * Scene 3 32-46  enemy's eyes: the sword hits the ground, nobody there
 * Scene 4 46-68  close-up on the enemy's face, the player's torso behind it; the enemy starts to turn
 * Scene 5 68-78  black screen, only the slash is heard (kill at 70)
 * then back to the game: the normal death animation
 * </pre>
 */
public final class SwordFinisherTimeline implements FinisherTimeline {
    public static final int SCENE_2 = 18;
    public static final int SCENE_3 = 32;
    public static final int STRIKE = 38;
    public static final int SCENE_4 = 46;
    public static final int CONFUSED = 50;
    public static final int TURN = 58;
    public static final int BLACK = 68;
    public static final int SLASH_1 = 70;
    public static final int SLASH_2 = 73;
    public static final int KILL = 70;
    /** The blade clicks home in its sheath, in the dark. */
    public static final int SHEATHE = 76;
    public static final int END = 78;
    /** The overlay fades back from black over these ticks after the end. */
    public static final int FADE_OUT = 6;

    private static final double START_DISTANCE = 4.6;
    private static final double LEAP_FROM = 4.0;
    private static final double LAND_AT = 0.6;
    private static final double LEAP_HEIGHT = 2.4;
    /** Where the attacker reappears: behind the enemy, a bit to the side so the torso shows. */
    private static final double BEHIND_FORWARD = 2.0;
    private static final double BEHIND_SIDE = 0.45;

    private final Vec3 anchor;
    private final Vec3 forward;
    private final Vec3 right;
    private final float forwardYaw;

    public SwordFinisherTimeline(Vec3 anchor, float forwardYaw) {
        this.anchor = anchor;
        this.forwardYaw = forwardYaw;
        double yaw = Math.toRadians(forwardYaw);
        this.forward = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
        this.right = new Vec3(-forward.z, 0.0, forward.x);
    }

    private Vec3 at(double fwd, double side, double up) {
        return anchor.add(forward.scale(fwd)).add(right.scale(side)).add(0.0, up, 0.0);
    }

    private float backYaw() {
        return Mth.wrapDegrees(forwardYaw + 180.0F);
    }

    // ------------------------------------------------------------------ actors

    @Override
    public int kill() {
        return KILL;
    }

    @Override
    public int end() {
        return END;
    }

    @Override
    public boolean isBlack(float t) {
        return t >= BLACK;
    }

    @Override
    public int fadeOutTicks() {
        return FADE_OUT;
    }

    /** Iaido: in the dark, two thin white cuts across the screen; the enemy's own miss in its POV. */
    @Override
    public List<ScreenFx> screenFx(float t) {
        List<ScreenFx> fx = new ArrayList<>();
        float miss = FinisherTimeline.fxProgress(t, STRIKE - 1, 7);
        if (miss >= 0.0F) {
            fx.add(ScreenFx.slash(miss, 78.0F, 0x8A8F99)); // its blade coming down on nothing
        }
        float one = FinisherTimeline.fxProgress(t, SLASH_1, 9);
        if (one >= 0.0F) {
            fx.add(ScreenFx.slash(one, -9.0F, 0xD8E6FF));
        }
        float two = FinisherTimeline.fxProgress(t, SLASH_2, 9);
        if (two >= 0.0F) {
            fx.add(ScreenFx.slash(two, 23.0F, 0xD8E6FF));
        }
        return fx;
    }

    /** Scene 3 is seen through the enemy's eyes. */
    @Override
    public boolean hideTarget(float t) {
        return t >= SCENE_3 && t < SCENE_4;
    }

    @Override
    public Pose attacker(float t) {
        if (t < SCENE_3) {
            return new Pose(anchor, forwardYaw, forwardYaw, 0.0F);
        }
        // Dodged under the leap: now behind the enemy, facing its back.
        return new Pose(at(BEHIND_FORWARD, BEHIND_SIDE, 0.0), backYaw(), backYaw(), 10.0F);
    }

    @Override
    public Pose target(float t) {
        float yaw = backYaw();
        if (t < SCENE_2) {
            double s = Mth.clamp(t / SCENE_2, 0.0, 1.0);
            return new Pose(at(Mth.lerp(s, START_DISTANCE, LEAP_FROM), 0.0, 0.0), yaw, yaw, 0.0F);
        }
        if (t < SCENE_3) {
            double s = Mth.clamp((t - SCENE_2) / (SCENE_3 - SCENE_2), 0.0, 1.0);
            double height = LEAP_HEIGHT * 4.0 * s * (1.0 - s);
            return new Pose(at(Mth.lerp(s, LEAP_FROM, LAND_AT), 0.0, height), yaw, yaw, -20.0F);
        }
        float headYaw = yaw;
        float pitch = t < SCENE_4 ? 45.0F : 0.0F; // looking at the ground after the strike
        if (t >= TURN) {
            // Starts to turn toward the player behind it... then black.
            float s = Mth.clamp((t - TURN) / (BLACK - TURN), 0.0F, 1.0F);
            headYaw = yaw + 75.0F * s * s;
        }
        return new Pose(at(LAND_AT, 0.0, 0.0), yaw, headYaw, pitch);
    }

    // ------------------------------------------------------------------ camera

    /** @param targetEye the enemy's eye height (zombie, player, villager...). */
    @Override
    public CameraShot camera(float t, double targetEye) {

        if (t < SCENE_2) {
            // 1: over the player's right shoulder, low; the enemy on the left third, the shoulder a
            // dark shape in the foreground; a slow creep in.
            float s = Cinema.ease(Cinema.progress(t, 0, SCENE_2));
            Vec3 pos = at(-0.95 + 0.25 * s, 0.75 - 0.1 * s, 1.55);
            Vec3 enemy = target(t).pos().add(0.0, targetEye * 0.9, 0.0);
            return Cinema.handheld(Cinema.frame(pos, enemy, 50.0F - 6.0F * s, 1, -0.3F, 0.05F), t, 0.35F);
        }
        if (t < SCENE_3) {
            // 2: worm's eye next to the player's feet, the enemy flying over; the horizon tilts.
            float s = Cinema.ease(Cinema.progress(t, SCENE_2, SCENE_3));
            Vec3 enemy = target(t).pos().add(0.0, targetEye * 0.8, 0.0);
            CameraShot shot = Cinema.frame(at(0.2, -1.4, 0.2), enemy, Mth.lerp(s, 82.0F, 70.0F), 2, 0.0F, 0.2F);
            return Cinema.handheld(Cinema.dutch(shot, -8.0F * s), t, 0.6F);
        }
        if (t < SCENE_4) {
            // 3: through the enemy's eyes: the sword comes down on empty ground.
            Vec3 eye = at(LAND_AT - 0.1, 0.0, targetEye);
            float pitch = Mth.lerp(Cinema.easeIn(Cinema.progress(t, SCENE_3, STRIKE)), 15.0F, 62.0F);
            CameraShot shot = new CameraShot(eye, backYaw(), pitch, 80.0F, 3);
            return Cinema.handheld(Cinema.shake(shot, t, STRIKE, 4.0F, 6.0F), t, 0.5F);
        }
        // 4 and 5: close-up on the enemy's face (left third), the player's torso behind it on the
        // right; a slow push in.
        float s = Cinema.ease(Cinema.progress(t, SCENE_4, BLACK));
        Vec3 face = at(LAND_AT, 0.0, targetEye);
        Vec3 pos = at(LAND_AT - Mth.lerp(s, 1.25, 0.9), 0.3, targetEye - 0.12);
        return Cinema.handheld(Cinema.frame(pos, face, 50.0F, t < BLACK ? 4 : 5, -0.22F, 0.05F), t, 0.25F);
    }
}
