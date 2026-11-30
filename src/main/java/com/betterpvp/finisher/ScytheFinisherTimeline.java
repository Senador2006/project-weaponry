package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Scythe finisher (v0.3.0, design §1.2): the player strides in, hooks the scythe under the enemy
 * and hoists it up high on the blade; then swings it over in a full arc and smashes it into the
 * ground.
 *
 * <pre>
 * Scene 1  0-16  wide, both in shot: the player strides in
 * Scene 2 16-40  low, looking up: the hook from below (18), the enemy hoisted up on the blade
 * Scene 3 40-60  pulled back, from the side: the arc over the top and the smash (kill at 44)
 * </pre>
 */
public final class ScytheFinisherTimeline implements FinisherTimeline {
    public static final int HOOK_SWING = 14;
    public static final int HOOK = 18;
    public static final int RAISED = 28;
    public static final int LOW_ANGLE = 16;
    public static final int ARC = 40;
    public static final int SLAM_SWING = 38;
    public static final int SLAM = 44;
    public static final int KILL = SLAM;
    public static final int END = 60;

    /** Where the player stops: the scythe's reach from the enemy. */
    private static final double STRIKE_FROM = 1.8;
    /** How high the enemy hangs on the blade. */
    private static final double LIFT = 2.3;

    private final Vec3 anchor;
    private final Vec3 targetPos;
    private final Vec3 forward;
    private final Vec3 right;
    private final float forwardYaw;

    public ScytheFinisherTimeline(Vec3 anchor, float forwardYaw, Vec3 targetPos) {
        this.anchor = anchor;
        this.targetPos = targetPos;
        this.forwardYaw = forwardYaw;
        this.forward = FinisherTimeline.forward(forwardYaw);
        this.right = new Vec3(-forward.z, 0.0, forward.x);
    }

    /** Where the player plants their feet for the hook and the smash. */
    public Vec3 strikePoint() {
        Vec3 flatTarget = new Vec3(targetPos.x, anchor.y, targetPos.z);
        Vec3 point = flatTarget.subtract(forward.scale(STRIKE_FROM));
        // Don't walk backwards if the fight started closer than the scythe's reach.
        return anchor.distanceToSqr(flatTarget) < STRIKE_FROM * STRIKE_FROM ? anchor : point;
    }

    public Vec3 targetPos() {
        return targetPos;
    }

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
        return false;
    }

    @Override
    public int fadeOutTicks() {
        return 0;
    }

    @Override
    public Vec3 deathLaunch() {
        return forward.scale(0.05).add(0.0, -0.2, 0.0);
    }

    // ------------------------------------------------------------------ effects

    @Override
    public List<ScreenFx> screenFx(float t) {
        List<ScreenFx> fx = new ArrayList<>();
        float hook = FinisherTimeline.fxProgress(t, HOOK, 8);
        if (hook >= 0.0F) {
            fx.add(ScreenFx.slash(hook, 62.0F, 0xC81E1E)); // the blade rising through
        }
        if (t >= SLAM_SWING + 2 && t < SLAM) {
            fx.add(ScreenFx.speedLines(Cinema.progress(t, SLAM_SWING + 2, SLAM), 0xFFFFFF));
        }
        float slam = FinisherTimeline.fxProgress(t, SLAM, 7);
        if (slam >= 0.0F) {
            fx.add(ScreenFx.burst(slam, 0xE8D8B0));
        }
        return fx;
    }

    @Override
    public int flash(float t) {
        if (t >= SLAM && t < SLAM + 1) {
            return FLASH_WHITE;
        }
        return t >= SLAM + 1 && t < SLAM + 2.5F ? FLASH_INVERT : FLASH_NONE;
    }

    @Override
    public int tint(float t) {
        float k = t < HOOK || t > HOOK + 6 ? 0.0F : 1.0F - (t - HOOK) / 6.0F;
        return k <= 0.0F ? 0 : Math.round(110 * k) << 24 | 0x5A0000;
    }

    // ------------------------------------------------------------------ the enemy

    /** Height above the ground: hoisted on the blade, then smashed down. */
    private float height(float t) {
        if (t < HOOK) {
            return 0.0F;
        }
        if (t < RAISED) {
            return (float) (LIFT * Cinema.easeOut(Cinema.progress(t, HOOK, RAISED)));
        }
        if (t < SLAM_SWING + 2) {
            return (float) (LIFT + 0.08 * Mth.sin((t - RAISED) * 0.5F)); // hanging, twitching
        }
        if (t < SLAM) {
            return (float) (LIFT * (1.0F - Cinema.easeIn(Cinema.progress(t, SLAM_SWING + 2, SLAM))));
        }
        return 0.0F;
    }

    /** Arched back on the blade; folded forward by the smash. */
    @Override
    public float targetLean(float t) {
        if (t < HOOK || t >= KILL) {
            return 0.0F;
        }
        if (t < SLAM_SWING + 2) {
            return -28.0F * Cinema.easeOut(Cinema.progress(t, HOOK, HOOK + 4));
        }
        return 30.0F * Cinema.progress(t, SLAM_SWING + 2, SLAM);
    }

    @Override
    public Pose target(float t) {
        float yaw = Mth.wrapDegrees(forwardYaw + 180.0F); // facing the player
        // The blade hooks it a little toward the player as it rises.
        Vec3 pos = targetPos.add(0.0, height(t), 0.0);
        if (t >= HOOK && t < SLAM) {
            double pull = 0.4 * Cinema.easeOut(Cinema.progress(t, HOOK, RAISED));
            pos = pos.subtract(forward.scale(pull));
        }
        return new Pose(pos, yaw, yaw, t < HOOK ? 0.0F : -35.0F);
    }

    // ------------------------------------------------------------------ the player

    @Override
    public Pose attacker(float t) {
        Vec3 strike = strikePoint();
        float s = Cinema.ease(Cinema.progress(t, 0, HOOK_SWING));
        float pitch = t < HOOK ? 10.0F : t < SLAM ? -40.0F : 25.0F; // looks up at it, then down at the smash
        return new Pose(Cinema.lerp(anchor, strike, s), forwardYaw, forwardYaw, pitch);
    }

    // ------------------------------------------------------------------ camera

    @Override
    public CameraShot camera(float t, double targetEye) {
        Vec3 strike = strikePoint();
        Vec3 middle = Cinema.lerp(strike, targetPos, 0.5);
        if (t < LOW_ANGLE) {
            // 1: wide, from the side and a bit behind the player: both in shot as the player strides in.
            Vec3 pos = middle.add(right.scale(5.2)).subtract(forward.scale(1.5)).add(0.0, 1.9, 0.0);
            CameraShot shot = Cinema.frame(pos, middle.add(0.0, 1.0, 0.0), 58.0F, 1, 0.0F, -0.05F);
            return Cinema.handheld(shot, t, 0.3F);
        }
        if (t < ARC) {
            // 2: low by the player's feet looking up past them at the enemy on the blade.
            float s = Cinema.ease(Cinema.progress(t, LOW_ANGLE, ARC));
            Vec3 pos = strike.subtract(forward.scale(1.1)).add(right.scale(Mth.lerp(s, 1.3, 1.0))).add(0.0, 0.25, 0.0);
            Vec3 aim = targetPos.add(0.0, Mth.lerp(s, 1.6, 2.6), 0.0);
            CameraShot shot = Cinema.frame(pos, aim, 66.0F, 2, 0.0F, 0.1F);
            shot = Cinema.shake(shot, t, HOOK, 4.0F, 6.0F);
            return Cinema.handheld(shot, t, 0.35F);
        }
        // 3: pulled back to the side: the arc over the top and the smash into the ground.
        float s = Cinema.ease(Cinema.progress(t, ARC, END));
        Vec3 pos = middle.add(right.scale(Mth.lerp(s, 4.6, 5.4))).add(0.0, 1.4, 0.0);
        CameraShot shot = Cinema.frame(pos, middle.add(0.0, 1.0, 0.0), 60.0F, 3, 0.0F, 0.0F);
        shot = Cinema.shake(shot, t, SLAM, 6.0F, 9.0F);
        return Cinema.handheld(shot, t, 0.25F);
    }
}
