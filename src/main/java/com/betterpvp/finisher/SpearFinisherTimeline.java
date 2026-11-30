package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Spear finisher: the player vanishes; the camera locks onto the enemy's face and follows its
 * gaze as it looks left and right for them; then, seen past the enemy's shoulder, the player
 * charges in from behind and runs it through, lifting it on the spear; cut to the player posing in
 * front of the enemy as it falls.
 *
 * <pre>
 * Scene 1  0-30  close on the enemy's face, the camera following where it looks (player hidden)
 * Scene 2 30-44  from in front of the enemy, past its shoulder: the player charges from behind
 *                (30), pierces it (38) and lifts it
 * Scene 3 44-70  past the enemy, the player slides to a stop in a deep lunge with the spear still
 *                thrust forward (front foot plants at 52) while the enemy falls behind (kill at 44)
 * </pre>
 */
public final class SpearFinisherTimeline implements FinisherTimeline {
    public static final int CHARGE = 30;
    public static final int IMPACT = 38;
    public static final int KILL = 44;
    public static final int PLANT = 52;
    public static final int END = 70;

    /** How far behind the enemy the player charges from. */
    private static final double CHARGE_FROM = 7.0;
    /** Where the player stops: right behind the enemy. */
    private static final double BEHIND = 0.8;
    /** Where the player poses: in front of the enemy. */
    private static final double POSE_AT = 1.7;
    /** How far the player slides (toward the camera) before the front foot plants. */
    private static final double SLIDE = 1.0;
    private static final float LIFT = 0.35F;
    private static final float ARCH = -20.0F;

    private final Vec3 anchor;
    private final Vec3 targetPos;
    private final Vec3 forward;
    private final Vec3 right;
    private final float forwardYaw;

    public SpearFinisherTimeline(Vec3 anchor, float forwardYaw, Vec3 targetPos) {
        this.anchor = anchor;
        this.targetPos = targetPos;
        this.forwardYaw = forwardYaw;
        this.forward = FinisherTimeline.forward(forwardYaw);
        this.right = new Vec3(-forward.z, 0.0, forward.x);
    }

    private float backYaw() {
        return Mth.wrapDegrees(forwardYaw + 180.0F);
    }

    /** Where the player was when they vanished. */
    public Vec3 vanishPoint() {
        return anchor;
    }

    public Vec3 chargeFrom() {
        return targetPos.add(forward.scale(CHARGE_FROM));
    }

    public Vec3 posePoint() {
        return targetPos.subtract(forward.scale(POSE_AT));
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

    /** Speed lines on the charge, an impact burst when the spear goes through. */
    @Override
    public List<ScreenFx> screenFx(float t) {
        List<ScreenFx> fx = new ArrayList<>();
        if (t >= CHARGE && t < IMPACT) {
            fx.add(ScreenFx.speedLines(0.4F + 0.6F * Cinema.progress(t, CHARGE, IMPACT), 0xFFFFFF));
        }
        float burst = FinisherTimeline.fxProgress(t, IMPACT, 7);
        if (burst >= 0.0F) {
            fx.add(ScreenFx.burst(burst, 0xFFD2B4));
        }
        float slide = FinisherTimeline.fxProgress(t, KILL, PLANT - KILL);
        if (slide >= 0.0F) {
            fx.add(ScreenFx.speedLines(0.55F * (1.0F - slide), 0xFFFFFF));
        }
        return fx;
    }

    /** Impact frame on the run-through. */
    @Override
    public int flash(float t) {
        if (t >= IMPACT && t < IMPACT + 1) {
            return FLASH_WHITE;
        }
        return t >= IMPACT + 1 && t < IMPACT + 2.5F ? FLASH_INVERT : FLASH_NONE;
    }

    /** Gone while the enemy looks for them. */
    @Override
    public boolean hideAttacker(float t) {
        return t < CHARGE;
    }

    /** Falls forward on its face (it was run through from behind). */
    @Override
    public Vec3 deathLaunch() {
        return forward.scale(-0.25).add(0.0, 0.1, 0.0);
    }

    // ------------------------------------------------------------------ the enemy

    /** Where the enemy's head is turned while it looks for the player (degrees, relative). */
    private static float searchYaw(float t) {
        if (t < 6) {
            return -65.0F * Cinema.ease(t / 6.0F);
        }
        if (t < 14) {
            return Mth.lerp(Cinema.ease((t - 6) / 8.0F), -65.0F, 60.0F);
        }
        if (t < 22) {
            return Mth.lerp(Cinema.ease((t - 14) / 8.0F), 60.0F, -30.0F);
        }
        return Mth.lerp(Cinema.ease((t - 22) / 8.0F), -30.0F, 0.0F);
    }

    private static float searchPitch(float t) {
        return 4.0F * Mth.sin(t * 0.4F);
    }

    /** Raised on the spear after the hit (negative sink = up), until it dies. */
    @Override
    public float targetSink(float t) {
        if (t < IMPACT || t >= KILL) {
            return 0.0F;
        }
        return -LIFT * Cinema.easeOut(Cinema.progress(t, IMPACT, IMPACT + 4));
    }

    /** Arches back when the spear goes in. */
    @Override
    public float targetLean(float t) {
        if (t < IMPACT || t >= KILL) {
            return 0.0F;
        }
        return ARCH * Cinema.easeOut(Cinema.progress(t, IMPACT, IMPACT + 3));
    }

    @Override
    public Pose target(float t) {
        float yaw = backYaw();
        if (t < CHARGE) {
            return new Pose(targetPos, yaw, yaw + searchYaw(t), searchPitch(t));
        }
        // Still looking ahead, then thrown back by the hit.
        return new Pose(targetPos, yaw, yaw, t < IMPACT ? 0.0F : -25.0F);
    }

    // ------------------------------------------------------------------ the player

    @Override
    public Pose attacker(float t) {
        float yaw = backYaw(); // toward the enemy's back, and later away from it toward the camera
        if (t < CHARGE) {
            return new Pose(chargeFrom(), yaw, yaw, 0.0F);
        }
        if (t < KILL) {
            Vec3 stop = targetPos.add(forward.scale(BEHIND));
            float s = Cinema.easeIn(Cinema.progress(t, CHARGE, IMPACT));
            return new Pose(Cinema.lerp(chargeFrom(), stop, s), yaw, yaw, 10.0F);
        }
        // Came out the other side still at full speed: slides to a stop in a deep lunge, the spear
        // still thrust forward, and plants the front foot (PLANT).
        float s = Cinema.easeOut(Cinema.progress(t, KILL, PLANT));
        Vec3 from = posePoint().add(forward.scale(SLIDE));
        return new Pose(Cinema.lerp(from, posePoint(), s), yaw, yaw, -5.0F);
    }

    // ------------------------------------------------------------------ camera

    @Override
    public CameraShot camera(float t, double targetEye) {
        Vec3 eye = targetPos.add(0.0, targetEye, 0.0);
        if (t < CHARGE) {
            // 1: in front of the enemy's face, swinging with its gaze.
            Vec3 gaze = FinisherTimeline.forward(backYaw() + searchYaw(t));
            Vec3 side = new Vec3(-gaze.z, 0.0, gaze.x);
            Vec3 pos = eye.add(gaze.scale(1.15)).add(side.scale(0.12)).add(0.0, -0.05, 0.0);
            CameraShot shot = Cinema.frame(pos, eye.add(0.0, -0.05, 0.0), 48.0F, 1, 0.0F, 0.0F);
            return Cinema.handheld(shot, t, 0.6F);
        }
        if (t < KILL) {
            // 2: in front of the enemy, past its shoulder: the player charges in from the depth
            // behind it and runs it through toward the camera.
            Vec3 pos = targetPos.subtract(forward.scale(1.6)).add(right.scale(0.9)).add(0.0, targetEye - 0.25, 0.0);
            Vec3 aim = targetPos.add(forward.scale(3.0)).add(0.0, 1.1, 0.0);
            CameraShot shot = Cinema.frame(pos, aim, 58.0F, 2, 0.12F, 0.0F);
            shot = Cinema.shake(shot, t, IMPACT, 4.5F, 7.0F);
            return Cinema.handheld(shot, t, 0.35F);
        }
        // 3: low hero shot: the player posing in front, the enemy falling behind; slow push in.
        float s = Cinema.ease(Cinema.progress(t, KILL, END));
        Vec3 player = posePoint();
        Vec3 pos = player.subtract(forward.scale(Mth.lerp(s, 2.7, 2.2))).add(right.scale(0.9)).add(0.0, 0.7, 0.0);
        CameraShot shot = Cinema.frame(pos, player.add(0.0, 1.3, 0.0), 50.0F, 3, -0.22F, 0.08F);
        return Cinema.handheld(shot, t, 0.25F);
    }
}
