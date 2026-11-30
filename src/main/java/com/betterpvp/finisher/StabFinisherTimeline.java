package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Sword finisher started by a stab: the player calmly walks up and drives the sword into the
 * enemy's chest; a close two-shot of both faces; then from below, the player pulls the blade out
 * and walks on past while the enemy falls behind.
 *
 * <pre>
 * Scene 1  0-22  side shot: the player walks up (0-14) and plunges the sword in (16)
 * Scene 2 22-44  close two-shot of both faces, slow push in
 * Scene 3 44-72  low angle looking up: the sword is pulled out (46), the player walks on past,
 *                the enemy falls (kill at 48)
 * </pre>
 */
public final class StabFinisherTimeline implements FinisherTimeline {
    public static final int THRUST = 12;
    public static final int PLUNGE = 16;
    public static final int CLOSE_UP = 22;
    public static final int LOW_ANGLE = 44;
    public static final int PULL = 46;
    public static final int KILL = 48;
    /** finisher_stab_pull.json (0.8 s) ends on the first frame of the walk loop, which takes over here. */
    public static final int WALK_ON = PULL + 16;
    public static final int END = 72;

    private static final double TARGET_AT = 3.2;
    /** Where the player stops to stab: arm's length from the enemy. */
    private static final double STAB_AT = TARGET_AT - 0.95;
    /** Where the player walks on to, past the enemy's side. */
    private static final double WALK_TO = TARGET_AT + 2.6;
    private static final double PASS_SIDE = 0.75;

    private final Vec3 anchor;
    private final Vec3 forward;
    private final Vec3 right;
    private final float forwardYaw;

    public StabFinisherTimeline(Vec3 anchor, float forwardYaw) {
        this.anchor = anchor;
        this.forwardYaw = forwardYaw;
        this.forward = FinisherTimeline.forward(forwardYaw);
        this.right = new Vec3(-forward.z, 0.0, forward.x);
    }

    private Vec3 at(double fwd, double side, double up) {
        return anchor.add(forward.scale(fwd)).add(right.scale(side)).add(0.0, up, 0.0);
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

    /** Doubles over the blade (a little sunk, bent forward) until it dies. */
    @Override
    public float targetLean(float t) {
        if (t < PLUNGE || t >= KILL) {
            return 0.0F;
        }
        return 14.0F * Cinema.easeOut(Cinema.progress(t, PLUNGE, PLUNGE + 3));
    }

    @Override
    public float targetSink(float t) {
        if (t < PLUNGE || t >= KILL) {
            return 0.0F;
        }
        return 0.12F * Cinema.easeOut(Cinema.progress(t, PLUNGE, PLUNGE + 3));
    }

    /** The blade going in punches the screen; ripping it out tears a cut across it. */
    @Override
    public List<ScreenFx> screenFx(float t) {
        List<ScreenFx> fx = new ArrayList<>();
        float in = FinisherTimeline.fxProgress(t, PLUNGE, 6);
        if (in >= 0.0F) {
            fx.add(ScreenFx.burst(in, 0xFFD6C8));
        }
        float out = FinisherTimeline.fxProgress(t, PULL, 9);
        if (out >= 0.0F) {
            fx.add(ScreenFx.slash(out, -32.0F, 0xC81E1E));
        }
        return fx;
    }

    /** A dark red pulse when the blade goes in and when it comes out. */
    @Override
    public int tint(float t) {
        float k = Math.max(pulse(t, PLUNGE, 7), pulse(t, PULL, 6));
        return k <= 0.0F ? 0 : Math.round(120 * k) << 24 | 0x5A0000;
    }

    private static float pulse(float t, int at, int length) {
        return t < at || t > at + length ? 0.0F : 1.0F - (t - at) / length;
    }

    @Override
    public Vec3 deathLaunch() {
        return forward.scale(0.15).add(0.0, 0.05, 0.0);
    }

    // ------------------------------------------------------------------ actors

    @Override
    public Pose attacker(float t) {
        if (t < PULL) {
            // A calm walk that slows to a stop right as the sword goes in.
            double s = Cinema.easeOut(Cinema.progress(t, 0, PLUNGE));
            return new Pose(at(Mth.lerp(s, 0.0, STAB_AT), 0.0, 0.0), forwardYaw, forwardYaw, 8.0F);
        }
        // Pulls the blade out and walks on, stepping around the enemy's side.
        double s = Cinema.progress(t, PULL + 2, END);
        double fwd = Mth.lerp(s, STAB_AT, WALK_TO);
        double side = PASS_SIDE * Math.sin(Math.min(1.0, s * 1.6) * Math.PI / 2.0);
        return new Pose(at(fwd, side, 0.0), forwardYaw, forwardYaw, 0.0F);
    }

    @Override
    public Pose target(float t) {
        float yaw = Mth.wrapDegrees(forwardYaw + 180.0F);
        // Looks down at the blade, then up into the player's face during the close-up.
        float pitch = t < PLUNGE ? 0.0F : t < CLOSE_UP + 6 ? 30.0F : 8.0F;
        return new Pose(at(TARGET_AT, 0.0, 0.0), yaw, yaw, pitch);
    }

    // ------------------------------------------------------------------ camera

    @Override
    public CameraShot camera(float t, double targetEye) {
        if (t < CLOSE_UP) {
            // 1: side shot at chest height, creeping in as the player walks up and stabs.
            float s = Cinema.ease(Cinema.progress(t, 0, CLOSE_UP));
            Vec3 middle = at(Mth.lerp(s, TARGET_AT * 0.45, TARGET_AT - 0.5), 0.0, 1.1);
            Vec3 pos = middle.add(right.scale(Mth.lerp(s, 4.2, 3.4))).add(0.0, 0.1, 0.0);
            // The lens snaps in on the plunge.
            float snap = t < PLUNGE ? 0.0F : 10.0F * (1.0F - Cinema.easeOut(Cinema.progress(t, PLUNGE, CLOSE_UP)));
            CameraShot shot = Cinema.frame(pos, middle, 55.0F - snap, 1, 0.0F, 0.0F);
            return Cinema.handheld(Cinema.shake(shot, t, PLUNGE, 5.0F, 6.0F), t, 0.3F);
        }
        if (t < LOW_ANGLE) {
            // 2: close two-shot of both faces in profile, a slow push in.
            float s = Cinema.ease(Cinema.progress(t, CLOSE_UP, LOW_ANGLE));
            Vec3 faces = at((STAB_AT + TARGET_AT) / 2.0, 0.0, Math.min(1.62, targetEye) - 0.05);
            Vec3 pos = faces.add(right.scale(Mth.lerp(s, 1.6, 1.15))).add(0.0, -0.05, 0.0);
            return Cinema.handheld(Cinema.frame(pos, faces, 42.0F, 2, 0.0F, 0.0F), t, 0.2F);
        }
        // 3: low angle looking up at both: the blade comes out, the player walks on, the enemy falls.
        float s = Cinema.ease(Cinema.progress(t, LOW_ANGLE, END));
        Vec3 aim = at(TARGET_AT, 0.0, 1.2);
        Vec3 pos = at(TARGET_AT - 1.6, -1.4 - 0.4 * s, 0.25);
        CameraShot shot = Cinema.frame(pos, aim, 68.0F, 3, 0.1F, 0.15F);
        return Cinema.handheld(Cinema.shake(shot, t, PULL, 1.5F, 4.0F), t, 0.25F);
    }
}
