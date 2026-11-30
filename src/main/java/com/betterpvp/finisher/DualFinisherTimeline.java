package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Dual-wield finisher: the player coils, explodes into a weaving dash and arrives in a full spin
 * that opens a 16-hit barrage (every move different, the rhythm speeding up from 3 ticks to 2 to
 * a frenzy of 1), circling the enemy and spinning again mid-combo. Then, through the enemy's own
 * eyes, the player crosses both blades high and cuts an X through it: the X tears across the
 * screen, white flash, inverted frames; the enemy's view falls to the ground and darkens while
 * the player flicks the blades clean and turns away.
 *
 * <pre>
 * Scene 1  0-14  low tracking shot: coil (0-3), dash (3-9), spin (9-14)
 * Scene 2 14-26  over the enemy's shoulder: the barrage starts
 * Scene 3 26-40  orbit around both, horizon rolling: second spin (32-34)
 * Scene 4 40-46  tight on the frenzy (a hit every tick)
 * Scene 5 46-68  the enemy's eyes: blades crossed (46-49), the X (kill at 50), the fall (50-58),
 *                the player flicks the blades (56) and turns away (58-64), vision fades out
 * </pre>
 *
 * The hit ticks in {@link #HITS} must match tools/animations/dual.py.
 */
public final class DualFinisherTimeline implements FinisherTimeline {
    public static final int BURST = 3;
    public static final int SPIN = 9;
    public static final int BARRAGE_START = 14;
    public static final int ORBIT = 26;
    public static final int FRENZY = 40;
    public static final int CROSS = 46;
    public static final int KILL = 50;
    public static final int FLICK = 56;
    public static final int TURN = 58;
    public static final int END = 68;

    /** Ticks of the 16 barrage hits: every 3 ticks, then every 2, then every tick. */
    public static final int[] HITS = {14, 17, 20, 23, 26, 28, 30, 32, 34, 36, 38, 40, 41, 42, 43, 44};
    /** Second spin: a full turn finishing on the hit at 34. */
    public static final int SPIN_2 = 31;
    private static final int SPIN_2_TO = 34;

    /** One barrage hit: which hand(s), the angle of the cut as seen by the enemy (0 = level, 90 = vertical), a thrust or a cut. */
    public record Strike(boolean right, boolean left, float angle, boolean thrust) {}

    /** Matches the strike sequence of tools/animations/dual.py. */
    private static final Strike[] STRIKES = {
            new Strike(true, false, 8, false),     // spin slash, flat
            new Strike(false, true, -38, false),   // rising diagonal
            new Strike(true, false, 42, false),    // diagonal down
            new Strike(true, true, 0, false),      // scissor, both flat
            new Strike(true, false, 0, true),      // thrust
            new Strike(false, true, -6, false),    // backhand flat
            new Strike(true, false, 84, false),    // rising vertical
            new Strike(false, true, 90, false),    // overhead
            new Strike(true, false, 10, false),    // spinning backhand
            new Strike(false, true, 0, true),      // thrust
            new Strike(true, false, 48, false),    // diagonal down
            new Strike(false, true, 20, true),     // frenzy jabs
            new Strike(true, false, -20, true),
            new Strike(false, true, 30, true),
            new Strike(true, false, -30, true),
            new Strike(true, true, 0, true),       // double thrust
    };

    private static final double TARGET_AT = 3.5;
    private static final double RUSH_TO = 2.35;
    /** Where the player stands around the enemy on each hit (blocks to the side; + = right). */
    private static final double[] SIDE = {0.0, 0.35, -0.3, 0.0, 0.1, -0.45, -0.2, 0.4, 0.15, -0.25, 0.3, 0.1, -0.1, 0.1, -0.1, 0.0};

    private final Vec3 anchor;
    private final Vec3 forward;
    private final Vec3 right;
    private final float forwardYaw;

    public DualFinisherTimeline(Vec3 anchor, float forwardYaw) {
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

    /** Index of the barrage hit landing at {@code tick}, or -1. */
    public static int hitIndex(int tick) {
        for (int i = 0; i < HITS.length; i++) {
            if (HITS[i] == tick) {
                return i;
            }
        }
        return -1;
    }

    public static Strike strike(int index) {
        return STRIKES[index];
    }

    /** Last hit at or before {@code t}, or -1. */
    private static int lastHit(float t) {
        int last = -1;
        for (int i = 0; i < HITS.length && HITS[i] <= t; i++) {
            last = i;
        }
        return last;
    }

    // ------------------------------------------------------------------ actors

    /** Lateral offset of the player during the barrage: glides between the spots of each hit. */
    private static double barrageSide(float t) {
        int i = lastHit(t);
        if (i < 0) {
            return 0.0;
        }
        if (i == HITS.length - 1) {
            return SIDE[i];
        }
        float s = Cinema.ease(Cinema.progress(t, HITS[i], HITS[i + 1]));
        return Mth.lerp(s, SIDE[i], SIDE[i + 1]);
    }

    /** Step in on thrusts, settle back between hits. */
    private static double barrageLunge(float t) {
        int i = lastHit(t);
        if (i < 0) {
            return 0.0;
        }
        float since = t - HITS[i];
        float k = Math.max(0.0F, 1.0F - since / 3.0F);
        return (STRIKES[i].thrust() ? 0.25 : 0.08) * k * k;
    }

    @Override
    public Pose attacker(float t) {
        Vec3 enemy = target(t).pos();
        Vec3 pos;
        float spin = 0.0F;
        if (t < BURST) {
            pos = at(-0.1 * Cinema.ease(t / BURST), 0.0, 0.0); // sinks back into the coil
        } else if (t < SPIN) {
            // The burst: very fast at first, weaving left then right.
            float s = Cinema.easeOut(Cinema.progress(t, BURST, SPIN));
            double side = 0.55 * Math.sin(s * Math.PI * 2.0) * (1.0 - s);
            pos = at(Mth.lerp(s, -0.1, RUSH_TO - 0.25), side, 0.0);
        } else if (t < BARRAGE_START) {
            // Arrives spinning: one full turn, landing the first hit.
            float s = Cinema.progress(t, SPIN, BARRAGE_START);
            pos = at(Mth.lerp(Cinema.easeOut(s), RUSH_TO - 0.25, RUSH_TO), 0.0, 0.0);
            spin = 360.0F * Cinema.ease(s);
        } else if (t < CROSS) {
            pos = at(RUSH_TO + barrageLunge(t), barrageSide(t), 0.0);
            if (t >= SPIN_2 && t < SPIN_2_TO) {
                spin = -360.0F * Cinema.ease(Cinema.progress(t, SPIN_2, SPIN_2_TO));
            }
        } else if (t < KILL) {
            // Plants for the cross, then the cut drives in.
            pos = at(RUSH_TO + 0.2 * Cinema.easeIn(Cinema.progress(t, CROSS + 3, KILL)), 0.0, 0.0);
        } else {
            pos = at(RUSH_TO + 0.2, 0.0, 0.0);
        }
        float face = FinisherTimeline.yawOf(enemy.subtract(pos));
        if (t >= TURN) {
            // Turns its back on the fallen enemy.
            face += 180.0F * Cinema.ease(Cinema.progress(t, TURN, TURN + 6));
        }
        float yaw = face + spin;
        return new Pose(pos, yaw, yaw, t >= BARRAGE_START && t < KILL ? 6.0F : 0.0F);
    }

    @Override
    public Pose target(float t) {
        float yaw = Mth.wrapDegrees(forwardYaw + 180.0F);
        if (t < BARRAGE_START) {
            return new Pose(at(TARGET_AT, 0.0, 0.0), yaw, yaw, 0.0F);
        }
        // Rocked back by every hit and pushed back over the whole barrage.
        int i = lastHit(t);
        double recoil = 0.0;
        if (i >= 0 && t < CROSS) {
            float since = t - HITS[i];
            recoil = (STRIKES[i].thrust() ? 0.16 : 0.1) * Math.max(0.0F, 1.0F - since / 2.5F);
        }
        double pushed = 0.3 * Cinema.progress(t, BARRAGE_START, CROSS);
        float pitch = t < CROSS ? -12.0F : 0.0F;
        return new Pose(at(TARGET_AT + pushed + recoil, 0.0, 0.0), yaw, yaw, pitch);
    }

    /** Through the enemy's eyes from the cross on. */
    @Override
    public boolean hideTarget(float t) {
        return t >= CROSS;
    }

    /** The X: one white frame, inverted frames, a white blink. */
    @Override
    public int flash(float t) {
        if (t < KILL || t >= KILL + 4) {
            return FLASH_NONE;
        }
        float k = t - KILL;
        if (k < 1.0F || k >= 2.5F && k < 3.0F) {
            return FLASH_WHITE;
        }
        return FLASH_INVERT;
    }

    /** The enemy's vision: a red pulse on the cut, then darkening to black as it dies. */
    @Override
    public int tint(float t) {
        if (t >= KILL + 4 && t < KILL + 10) {
            int alpha = Math.round(110 * (1.0F - (t - KILL - 4) / 6.0F));
            return alpha << 24 | 0x8A0000;
        }
        if (t >= TURN) {
            float s = Cinema.progress(t, TURN, END);
            return Math.round(240 * s * s) << 24;
        }
        return 0;
    }

    /** The X tears across the screen, one cut then the other; speed lines on the dash and the frenzy. */
    @Override
    public List<ScreenFx> screenFx(float t) {
        List<ScreenFx> fx = new ArrayList<>();
        float a = FinisherTimeline.fxProgress(t, KILL - 1, 10);
        if (a >= 0.0F) {
            fx.add(ScreenFx.slash(a, -29.0F, 0x5EC4FF));
        }
        float b = FinisherTimeline.fxProgress(t, KILL - 0.2F, 10);
        if (b >= 0.0F) {
            fx.add(ScreenFx.slash(b, 29.0F, 0x5EC4FF));
        }
        float burst = FinisherTimeline.fxProgress(t, KILL, 6);
        if (burst >= 0.0F) {
            fx.add(ScreenFx.burst(burst, 0xBFE8FF));
        }
        if (t >= BURST && t < SPIN) {
            fx.add(ScreenFx.speedLines(1.0F - Cinema.progress(t, BURST, SPIN), 0xFFFFFF));
        }
        if (t >= FRENZY && t < CROSS) {
            fx.add(ScreenFx.speedLines(0.6F, 0xBFE8FF));
        }
        return fx;
    }

    @Override
    public Vec3 deathLaunch() {
        return forward.scale(0.35).add(0.0, 0.15, 0.0);
    }

    // ------------------------------------------------------------------ camera

    @Override
    public CameraShot camera(float t, double targetEye) {
        Vec3 attacker = attacker(t).pos();
        if (t < BARRAGE_START) {
            // 1: low tracking shot alongside; the lens punches wide on the burst.
            float s = Cinema.progress(t, 0, BARRAGE_START);
            Vec3 pos = attacker.add(right.scale(2.3)).add(forward.scale(1.4 - 0.9 * s)).add(0.0, 0.45, 0.0);
            float punch = t < BURST ? 0.0F : 18.0F * (1.0F - Cinema.easeOut(Cinema.progress(t, BURST, SPIN + 2)));
            CameraShot shot = Cinema.frame(pos, attacker.add(0.0, 0.95, 0.0), 70.0F + punch, 1, 0.12F, 0.1F);
            shot = Cinema.shake(shot, t, BURST, 2.5F, 4.0F);
            return Cinema.handheld(shot, t, 0.9F);
        }
        if (t < ORBIT) {
            // 2: over the enemy's shoulder: the player's face while slashing, a kick on every hit.
            Vec3 enemy = target(t).pos();
            Vec3 pos = enemy.add(forward.scale(0.85)).add(right.scale(-0.6)).add(0.0, 1.75, 0.0);
            CameraShot shot = Cinema.frame(pos, attacker.add(0.0, 1.4, 0.0), 60.0F, 2, 0.28F, 0.05F);
            return Cinema.handheld(hitShake(shot, t, 1.8F), t, 0.6F);
        }
        if (t < FRENZY) {
            // 3: low orbit around both, the horizon rolling over.
            float s = Cinema.ease(Cinema.progress(t, ORBIT, FRENZY));
            double angle = Math.toRadians(-70.0 + 170.0 * s);
            Vec3 center = at((RUSH_TO + TARGET_AT) / 2.0 + 0.15, 0.0, 0.0);
            Vec3 pos = center.add(right.scale(Math.cos(angle) * 2.5)).add(forward.scale(Math.sin(angle) * 2.5)).add(0.0, 0.5, 0.0);
            CameraShot shot = Cinema.frame(pos, center.add(0.0, 1.15, 0.0), 78.0F, 3, 0.0F, 0.12F);
            shot = Cinema.dutch(shot, Mth.lerp(s, -8.0F, 12.0F));
            return Cinema.handheld(hitShake(shot, t, 1.4F), t, 0.5F);
        }
        if (t < CROSS) {
            // 4: tight side shot on the frenzy, the lens creeping in on every hit.
            float s = Cinema.progress(t, FRENZY, CROSS);
            Vec3 mid = at((RUSH_TO + TARGET_AT) / 2.0 + 0.15, 0.0, 1.25);
            Vec3 pos = mid.add(right.scale(-1.45)).add(forward.scale(-0.25)).add(0.0, -0.1, 0.0);
            CameraShot shot = Cinema.frame(pos, mid, 62.0F - 14.0F * s, 4, 0.0F, 0.0F);
            return Cinema.handheld(hitShake(shot, t, 2.4F), t, 0.4F);
        }
        // 5: the enemy's eyes.
        Vec3 enemy = target(t).pos();
        Vec3 eye = enemy.add(0.0, targetEye, 0.0);
        Vec3 look = attacker.add(0.0, 1.25, 0.0);
        if (t < KILL) {
            // Watching the blades go up, a slow push toward the player.
            float s = Cinema.ease(Cinema.progress(t, CROSS, KILL));
            Vec3 pos = Cinema.lerp(eye, eye.add(forward.scale(-0.1)), s);
            CameraShot shot = Cinema.frame(pos, look.add(0.0, 0.2 * s, 0.0), 66.0F - 8.0F * s, 5, 0.0F, 0.05F);
            return Cinema.handheld(shot, t, 0.8F);
        }
        // The cut: a hard jolt, then the view falls backward and to the side, ending on the
        // ground looking up at the player.
        float fall = Cinema.easeIn(Cinema.progress(t, KILL + 1, KILL + 9));
        Vec3 ground = enemy.add(forward.scale(0.9)).add(right.scale(0.35)).add(0.0, 0.25, 0.0);
        Vec3 pos = Cinema.lerp(eye, ground, fall);
        CameraShot shot = Cinema.frame(pos, look.add(0.0, 0.2 - 0.4 * fall, 0.0), 58.0F + 14.0F * fall, 5, 0.0F, -0.1F * fall);
        shot = Cinema.dutch(shot, 78.0F * fall);
        shot = Cinema.shake(shot, t, KILL, 9.0F, 7.0F);
        shot = Cinema.shake(shot, t, KILL + 9, 3.0F, 4.0F); // hits the ground
        return Cinema.handheld(shot, t, 0.5F + 0.6F * fall);
    }

    /** A kick on every barrage hit (stronger on thrusts). */
    private static CameraShot hitShake(CameraShot shot, float t, float strength) {
        int i = lastHit(t);
        if (i < 0 || t >= CROSS) {
            return shot;
        }
        float gap = i + 1 < HITS.length ? HITS[i + 1] - HITS[i] : 2;
        return Cinema.shake(shot, t, HITS[i], strength * (STRIKES[i].thrust() ? 1.4F : 1.0F), Math.max(gap, 2.0F));
    }
}
