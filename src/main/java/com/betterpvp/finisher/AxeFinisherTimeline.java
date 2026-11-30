package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Axe finisher: the player crouches, leaps into the air in slow motion with the axe raised,
 * then comes down and buries the enemy's head in the ground with one chop.
 *
 * <pre>
 * Scene 1  0-12  wide side shot: crouch, wind-up
 * Scene 2 12-40  low angle next to the enemy, looking up: slow-motion leap, hang at the top
 * Scene 3 40-46  side close shot: the slam (impact + kill at 44), camera shake
 * Scene 4 46-62  pull back: the enemy face-down with its head in the ground; hard cut back
 * </pre>
 */
public final class AxeFinisherTimeline implements FinisherTimeline {
    public static final int LEAP = 12;
    public static final int SLOW = 20;
    public static final int HEARTBEAT = 24;
    public static final int SLOW_END = 36;
    public static final int DIVE = 40;
    public static final int IMPACT = 44;
    public static final int KILL = 44;
    public static final int AFTERMATH = 46;
    public static final int END = 62;

    private static final double TARGET_AT = 2.5;
    /** Where the player lands: right in front of the enemy. */
    private static final double LAND_AT = TARGET_AT - 0.7;
    private static final double LEAP_HEIGHT = 4.2;
    /** How deep the enemy's head goes into the ground (visual only). */
    public static final float BURY_DEPTH = 0.35F;
    /** How far forward the enemy is bent (face down), in degrees (visual only). */
    public static final float BURY_TILT = 75.0F;

    private final Vec3 anchor;
    private final Vec3 forward;
    private final Vec3 right;
    private final float forwardYaw;

    public AxeFinisherTimeline(Vec3 anchor, float forwardYaw) {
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

    /** Speed lines on the dive, an impact burst on the slam. */
    @Override
    public List<ScreenFx> screenFx(float t) {
        List<ScreenFx> fx = new ArrayList<>();
        if (t >= DIVE && t < IMPACT) {
            fx.add(ScreenFx.speedLines(Cinema.progress(t, DIVE - 1, IMPACT), 0xFFFFFF));
        }
        float burst = FinisherTimeline.fxProgress(t, IMPACT, 7);
        if (burst >= 0.0F) {
            fx.add(ScreenFx.burst(burst, 0xFFB45A));
        }
        return fx;
    }

    /** Impact frame: one white frame, then two inverted. */
    @Override
    public int flash(float t) {
        if (t >= IMPACT && t < IMPACT + 1) {
            return FLASH_WHITE;
        }
        return t >= IMPACT + 1 && t < IMPACT + 3 ? FLASH_INVERT : FLASH_NONE;
    }

    @Override
    public int fadeOutTicks() {
        return 0;
    }

    /**
     * Progress along the leap (0 = take-off, 1 = landing), with slow motion around the top:
     * fast rise, long hang near the apex, then a fast dive.
     */
    private static double leapProgress(float t) {
        if (t <= LEAP) {
            return 0.0;
        }
        if (t <= SLOW) {
            return Mth.lerp((t - LEAP) / (SLOW - LEAP), 0.0, 0.42);
        }
        if (t <= SLOW_END) {
            return Mth.lerp((t - SLOW) / (SLOW_END - SLOW), 0.42, 0.58);
        }
        if (t <= DIVE) {
            return Mth.lerp((t - SLOW_END) / (DIVE - SLOW_END), 0.58, 0.72);
        }
        if (t <= IMPACT) {
            double s = (t - DIVE) / (IMPACT - DIVE);
            return Mth.lerp(s * s, 0.72, 1.0); // accelerating dive
        }
        return 1.0;
    }

    /** 0 before the impact, 1 once the enemy's head is in the ground (eased over 2 ticks). */
    public static float buryAmount(float t) {
        return Mth.clamp((t - (IMPACT - 2)) / 2.0F, 0.0F, 1.0F);
    }

    // ------------------------------------------------------------------ actors

    @Override
    public Pose attacker(float t) {
        double s = leapProgress(t);
        double height = LEAP_HEIGHT * Math.sin(Math.PI * s);
        float pitch = (float) Mth.lerp(s, 0.0, 50.0); // looks down at the enemy while coming down
        return new Pose(at(Mth.lerp(s, 0.0, LAND_AT), 0.0, height), forwardYaw, forwardYaw, pitch);
    }

    @Override
    public Pose target(float t) {
        float yaw = Mth.wrapDegrees(forwardYaw + 180.0F);
        // Looks up at the player in the air, then gets slammed down.
        float pitch = t >= LEAP && t < IMPACT ? -35.0F : 0.0F;
        return new Pose(at(TARGET_AT, 0.0, 0.0), yaw, yaw, pitch);
    }

    // ------------------------------------------------------------------ camera

    @Override
    public CameraShot camera(float t, double targetEye) {

        Vec3 player = attacker(t).pos();
        Vec3 enemy = at(TARGET_AT, 0.0, 0.0);
        if (t < LEAP) {
            // 1: low, from beside the enemy: the player crouched, winding up (right third); slow push in.
            float s = Cinema.ease(Cinema.progress(t, 0, LEAP));
            Vec3 pos = at(TARGET_AT - 0.3 - 0.4 * s, -1.1, 0.35);
            return Cinema.handheld(Cinema.frame(pos, at(0.0, 0.0, 1.0), 55.0F, 1, 0.25F, 0.05F), t, 0.4F);
        }
        if (t < DIVE) {
            // 2: low next to the enemy looking up, slowly circling; the zoom closes and the horizon
            // tilts as time slows down; the player hangs on the upper third.
            float s = Cinema.ease(Cinema.progress(t, LEAP, DIVE));
            double angle = Math.toRadians(Mth.lerp(s, 20.0, 65.0));
            Vec3 offset = right.scale(Math.cos(angle) * 2.2).add(forward.scale(Math.sin(angle) * 1.2 - 0.4));
            CameraShot shot = Cinema.frame(enemy.add(offset).add(0.0, 0.35, 0.0), player.add(0.0, 1.0, 0.0),
                    Mth.lerp(s, 80.0F, 55.0F), 2, 0.0F, 0.18F);
            return Cinema.handheld(Cinema.dutch(shot, -12.0F * s), t, 0.4F);
        }
        if (t < AFTERMATH) {
            // 3: at ground level, wide, right by the enemy's head: the slam, a heavy shake.
            CameraShot shot = Cinema.frame(enemy.add(right.scale(1.5)).subtract(forward.scale(0.5)).add(0.0, 0.22, 0.0),
                    enemy.add(0.0, 0.7, 0.0), 84.0F, 3, 0.0F, 0.1F);
            return Cinema.shake(shot, t, IMPACT, 5.0F, 9.0F);
        }
        // 4: craning up and back: the enemy face-down (a high angle), the player standing over it.
        float s = Cinema.ease(Cinema.progress(t, AFTERMATH, END));
        Vec3 pos = enemy.add(right.scale(Mth.lerp(s, 2.2, 3.8))).add(forward.scale(Mth.lerp(s, 1.4, 2.6)))
                .add(0.0, Mth.lerp(s, 1.4, 3.4), 0.0);
        CameraShot shot = Cinema.frame(pos, at((TARGET_AT + LAND_AT) / 2.0, 0.0, 0.5), 62.0F, 4, 0.0F, -0.1F);
        return Cinema.handheld(Cinema.shake(shot, t, IMPACT, 5.0F, 9.0F), t, 0.25F);
    }
}
