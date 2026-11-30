package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Mace finisher: a blow leaves the enemy dazed, the player launches out of sight, the enemy looks
 * around for them, and the player comes falling from the sky onto its head (impact frame).
 *
 * <pre>
 * Scene 1  0-24  close-up on the enemy's face, dazed (wobbly camera); the player launches at 10
 * Scene 2 24-44  enemy's eyes: looking around for the player, nobody there; looks up at the end
 * Scene 3 44-56  close on the player falling with the mace raised (camera falls with them)
 * Scene 4 56-76  impact: white flash + inverted frames (kill at 56), shake, slow pull back
 * </pre>
 */
public final class MaceFinisherTimeline implements FinisherTimeline {
    public static final int LAUNCH = 10;
    public static final int APEX = 22;
    public static final int POV = 24;
    public static final int LOOK_UP = 39;
    public static final int FALL = 44;
    public static final int SLAM_POSE = 53;
    public static final int IMPACT = 56;
    public static final int KILL = 56;
    public static final int SHAKE = 61;
    public static final int END = 76;

    private static final double TARGET_AT = 2.0;
    /** The enemy staggers back from the dazing blow. */
    private static final double STAGGER = 0.35;
    /** Where the player lands: right in front of the enemy, the mace on its head. */
    private static final double LAND_AT = TARGET_AT + STAGGER - 0.75;
    private static final double HEIGHT = 12.0;

    private final Vec3 anchor;
    private final Vec3 forward;
    private final Vec3 right;
    private final float forwardYaw;

    public MaceFinisherTimeline(Vec3 anchor, float forwardYaw) {
        this.anchor = anchor;
        this.forwardYaw = forwardYaw;
        this.forward = FinisherTimeline.forward(forwardYaw);
        this.right = new Vec3(-forward.z, 0.0, forward.x);
    }

    private Vec3 at(double fwd, double side, double up) {
        return anchor.add(forward.scale(fwd)).add(right.scale(side)).add(0.0, up, 0.0);
    }

    private float backYaw() {
        return Mth.wrapDegrees(forwardYaw + 180.0F);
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

    /** Speed lines building through the fall, a burst on the impact. */
    @Override
    public List<ScreenFx> screenFx(float t) {
        List<ScreenFx> fx = new ArrayList<>();
        if (t >= FALL && t < IMPACT) {
            fx.add(ScreenFx.speedLines(0.3F + 0.7F * Cinema.progress(t, FALL, IMPACT), 0xFFFFFF));
        }
        float burst = FinisherTimeline.fxProgress(t, IMPACT, 8);
        if (burst >= 0.0F) {
            fx.add(ScreenFx.burst(burst, 0xFFE2A8));
        }
        return fx;
    }

    @Override
    public int fadeOutTicks() {
        return 0;
    }

    /** Through the enemy's eyes: don't draw the enemy itself. */
    @Override
    public boolean hideTarget(float t) {
        return t >= POV && t < FALL;
    }

    /** Impact frame: one white frame, then inverted frames with a white blink in between. */
    @Override
    public int flash(float t) {
        if (t < IMPACT || t >= IMPACT + 5) {
            return FLASH_NONE;
        }
        float k = t - IMPACT;
        if (k < 1.0F || k >= 3.0F && k < 3.5F) {
            return FLASH_WHITE;
        }
        return FLASH_INVERT;
    }

    /** Dazed: the blow's white flash, then the vision darkening in waves until the fall. */
    @Override
    public int tint(float t) {
        if (t < 4.0F) {
            int alpha = Math.round(200 * (1.0F - t / 4.0F));
            return alpha << 24 | 0xFFFFFF;
        }
        if (t < FALL) {
            float fadeOut = t > LOOK_UP ? 1.0F - (t - LOOK_UP) / (FALL - LOOK_UP) : 1.0F;
            float wave = 0.5F + 0.5F * Mth.sin(t * 0.45F);
            int alpha = Math.round((30 + 70 * wave * wave) * fadeOut);
            return alpha << 24;
        }
        return 0;
    }

    // ------------------------------------------------------------------ actors

    /** How high the player is (0..1 of {@link #HEIGHT}) and how far along toward the landing spot. */
    private static double airHeight(float t) {
        if (t < LAUNCH) {
            return 0.0;
        }
        if (t < APEX) {
            double s = (t - LAUNCH) / (APEX - LAUNCH);
            return 1.0 - (1.0 - s) * (1.0 - s); // fast launch, slowing down
        }
        if (t < FALL) {
            return 1.0;
        }
        if (t < IMPACT) {
            double s = (t - FALL) / (IMPACT - FALL);
            return 1.0 - s * s; // accelerating fall
        }
        return 0.0;
    }

    @Override
    public Pose attacker(float t) {
        double fwd = t < LAUNCH ? 0.0 : LAND_AT * Mth.clamp((t - LAUNCH) / (APEX - LAUNCH), 0.0, 1.0);
        float pitch = t >= FALL && t < IMPACT ? 55.0F : t >= IMPACT ? 30.0F : 0.0F;
        return new Pose(at(fwd, 0.0, HEIGHT * airHeight(t)), forwardYaw, forwardYaw, pitch);
    }

    private double targetForward(float t) {
        double s = Mth.clamp(t / 6.0F, 0.0F, 1.0F);
        return TARGET_AT + STAGGER * (1.0 - (1.0 - s) * (1.0 - s));
    }

    /** Where the enemy's head is turned while it looks for the player (degrees, relative). */
    private static float searchYaw(float t) {
        if (t < POV) {
            return 25.0F * Mth.sin(t * 0.32F); // head lolling around
        }
        if (t < POV + 6) {
            return -50.0F * smooth((t - POV) / 6.0F);
        }
        if (t < POV + 14) {
            return Mth.lerp(smooth((t - POV - 6) / 8.0F), -50.0F, 45.0F);
        }
        if (t < LOOK_UP) {
            return Mth.lerp(smooth((t - POV - 14) / (LOOK_UP - POV - 14)), 45.0F, 0.0F);
        }
        return 0.0F;
    }

    private static float searchPitch(float t) {
        float wobble = 4.0F * Mth.sin(t * 0.55F);
        if (t < POV) {
            return 15.0F + 2.0F * wobble; // head hanging
        }
        if (t < LOOK_UP) {
            return 6.0F + wobble;
        }
        float s = smooth(Mth.clamp((t - LOOK_UP) / (FALL - LOOK_UP), 0.0F, 1.0F));
        return Mth.lerp(s, 6.0F, -55.0F); // hears something above
    }

    private static float smooth(float s) {
        s = Mth.clamp(s, 0.0F, 1.0F);
        return s * s * (3.0F - 2.0F * s);
    }

    @Override
    public Pose target(float t) {
        float yaw = backYaw();
        if (t >= IMPACT) {
            return new Pose(at(targetForward(t), 0.0, 0.0), yaw, yaw, 0.0F);
        }
        float pitch = t >= FALL ? -55.0F : searchPitch(t);
        float headYaw = yaw + (t >= FALL ? 0.0F : searchYaw(t));
        return new Pose(at(targetForward(t), 0.0, 0.0), yaw, headYaw, pitch);
    }

    // ------------------------------------------------------------------ camera

    @Override
    public CameraShot camera(float t, double targetEye) {

        Vec3 enemy = at(targetForward(t), 0.0, 0.0);
        if (t < POV) {
            // 1: close-up on the dazed face; the camera itself drunk: big drift and a rolling horizon.
            Vec3 face = enemy.add(0.0, targetEye - 0.05, 0.0);
            Vec3 pos = face.add(forward.scale(-0.95)).add(right.scale(0.3)).add(0.0, -0.05, 0.0);
            CameraShot shot = Cinema.dutch(Cinema.frame(pos, face, 52.0F, 1, -0.15F, 0.0F), 7.0F * Mth.sin(t * 0.27F));
            return Cinema.handheld(shot, t, 2.2F);
        }
        if (t < FALL) {
            // 2: through the enemy's eyes, looking for the player.
            Vec3 eye = enemy.add(0.0, targetEye, 0.0);
            float yaw = backYaw() + searchYaw(t);
            float fov = 80.0F + 4.0F * Mth.sin(t * 0.3F);
            float settle = t < LOOK_UP ? 1.0F : 1.0F - Cinema.progress(t, LOOK_UP, FALL);
            CameraShot shot = new CameraShot(eye, yaw, searchPitch(t), fov, 2, 6.0F * Mth.sin(t * 0.35F) * settle);
            return Cinema.handheld(shot, t, 1.2F * settle);
        }
        if (t < IMPACT) {
            // 3: worm's eye under and beside the falling player, sky behind; the lens widens as
            // they speed up; the camera stops at the ground and they crash toward it.
            Vec3 player = attacker(t).pos();
            float s = Cinema.progress(t, FALL, IMPACT);
            Vec3 pos = player.add(right.scale(-1.3)).add(forward.scale(0.9)).add(0.0, -1.2, 0.0);
            pos = new Vec3(pos.x, Math.max(pos.y, anchor.y + 0.3), pos.z);
            CameraShot shot = Cinema.frame(pos, player.add(0.0, 1.2, 0.0), Mth.lerp(Cinema.easeIn(s), 78.0F, 96.0F), 3, 0.0F, 0.1F);
            return Cinema.handheld(Cinema.dutch(shot, 9.0F), t, 0.8F);
        }
        // 4: low side shot of the impact: frozen during the impact frame, then a heavy shake and a
        // slow pull back.
        Vec3 aim = at((LAND_AT + targetForward(t)) / 2.0, 0.0, 0.8);
        float s = Cinema.ease(Cinema.progress(t, SHAKE, END));
        Vec3 pos = aim.add(right.scale(Mth.lerp(s, 2.6, 4.2))).add(forward.scale(Mth.lerp(s, -0.4, -1.2)))
                .add(0.0, Mth.lerp(s, -0.45, 1.2), 0.0);
        CameraShot shot = Cinema.frame(pos, aim, 72.0F, 4, 0.0F, 0.0F);
        shot = Cinema.shake(shot, t, SHAKE, 5.0F, 10.0F);
        return t >= SHAKE ? Cinema.handheld(shot, t, 0.3F) : shot;
    }
}
