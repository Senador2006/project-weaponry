package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Staff finisher (v1.2.0, Etapa H), three beats and no waiting (the wait is the katana's): a short
 * run of strikes on the body, then a sweep that sends the enemy away on the killing blow.
 *
 * <pre>
 * Scene 1  0-10  wide: the player sets the staff, closing to its reach
 * Scene 2 10-32  low and close, dutch: four strikes on the body, the enemy driven back a step each
 * Scene 3 32-58  pulled back to the side: the sweep (kill at 40) and the enemy flying off
 * </pre>
 */
public final class StaffFinisherTimeline implements FinisherTimeline {
    public static final int[] STRIKES = {12, 17, 22, 27};
    public static final int STRIKES_ANIM = 9;
    public static final int SWEEP_ANIM = 33;
    public static final int SWEEP = 40;
    public static final int KILL = SWEEP;
    public static final int END = 58;

    private static final double STRIKE_FROM = 2.6;
    private static final double DRIVEN_BACK = 0.2;

    private final Vec3 anchor;
    private final Vec3 targetPos;
    private final Vec3 forward;
    private final Vec3 right;
    private final float forwardYaw;

    public StaffFinisherTimeline(Vec3 anchor, float forwardYaw, Vec3 targetPos) {
        this.anchor = anchor;
        this.forwardYaw = forwardYaw;
        this.forward = FinisherTimeline.forward(forwardYaw);
        this.right = new Vec3(-forward.z, 0.0, forward.x);
        this.targetPos = new Vec3(targetPos.x, anchor.y, targetPos.z);
    }

    public static boolean isStrike(int tick) {
        for (int strike : STRIKES) {
            if (strike == tick) {
                return true;
            }
        }
        return false;
    }

    public Vec3 strikePoint() {
        Vec3 point = targetPos.subtract(forward.scale(STRIKE_FROM));
        return anchor.distanceToSqr(targetPos) < STRIKE_FROM * STRIKE_FROM ? anchor : point;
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
        return forward.scale(1.3).add(right.scale(-0.4)).add(0.0, 0.15, 0.0); // swept away, low
    }

    private int strikesBy(float t) {
        int n = 0;
        for (int strike : STRIKES) {
            if (t >= strike) {
                n++;
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ effects

    @Override
    public List<ScreenFx> screenFx(float t) {
        List<ScreenFx> fx = new ArrayList<>();
        for (int strike : STRIKES) {
            float p = FinisherTimeline.fxProgress(t, strike, 4);
            if (p >= 0.0F) {
                fx.add(ScreenFx.burst(p * 0.6F, 0xE8D8B0));
            }
        }
        float sweep = FinisherTimeline.fxProgress(t, SWEEP, 8);
        if (sweep >= 0.0F) {
            fx.add(ScreenFx.slash(sweep, 8.0F, 0x9CC76A));
            fx.add(ScreenFx.burst(sweep, 0xFFFFFF));
        }
        if (t >= SWEEP_ANIM + 3 && t < SWEEP) {
            fx.add(ScreenFx.speedLines(Cinema.progress(t, SWEEP_ANIM + 3, SWEEP), 0xFFFFFF));
        }
        return fx;
    }

    @Override
    public int flash(float t) {
        return t >= SWEEP && t < SWEEP + 1 ? FLASH_WHITE : FLASH_NONE;
    }

    // ------------------------------------------------------------------ actors

    @Override
    public Pose target(float t) {
        float yaw = Mth.wrapDegrees(forwardYaw + 180.0F);
        Vec3 pos = targetPos.add(forward.scale(DRIVEN_BACK * strikesBy(t)));
        return new Pose(pos, yaw, yaw, 0.0F);
    }

    @Override
    public float targetLean(float t) {
        int n = strikesBy(t);
        if (n == 0 || t >= KILL) {
            return 0.0F;
        }
        return -8.0F - 3.0F * n; // rocked back by each strike
    }

    @Override
    public Pose attacker(float t) {
        float s = Cinema.ease(Cinema.progress(t, 0, STRIKES_ANIM));
        Vec3 pos = Cinema.lerp(anchor, strikePoint(), s).add(forward.scale(DRIVEN_BACK * strikesBy(t)));
        return new Pose(pos, forwardYaw, forwardYaw, 5.0F);
    }

    @Override
    public CameraShot camera(float t, double targetEye) {
        Vec3 strike = strikePoint();
        Vec3 middle = Cinema.lerp(strike, targetPos, 0.5);
        if (t < 10) {
            Vec3 pos = middle.add(right.scale(5.0)).subtract(forward.scale(1.0)).add(0.0, 1.7, 0.0);
            return Cinema.handheld(Cinema.frame(pos, middle.add(0.0, 1.0, 0.0), 58.0F, 1, 0.0F, 0.0F), t, 0.25F);
        }
        if (t < 32) {
            Vec3 pos = strike.add(right.scale(1.4)).add(forward.scale(0.4)).add(0.0, 0.7, 0.0);
            CameraShot shot = Cinema.frame(pos, targetPos.add(0.0, 1.1, 0.0), 62.0F, 2, 0.15F, 0.05F);
            shot = Cinema.dutch(shot, 8.0F);
            shot = Cinema.rhythmShake(shot, t, STRIKES[0], STRIKES[STRIKES.length - 1], 5, 2.5F);
            return Cinema.handheld(shot, t, 0.3F);
        }
        float s = Cinema.ease(Cinema.progress(t, 32, END));
        Vec3 pos = middle.add(right.scale(Mth.lerp(s, 5.0, 6.5))).subtract(forward.scale(0.5)).add(0.0, 1.5, 0.0);
        Vec3 aim = middle.add(forward.scale(1.5 * s)).add(0.0, 0.9, 0.0);
        CameraShot shot = Cinema.frame(pos, aim, 62.0F, 3, 0.0F, 0.0F);
        shot = Cinema.shake(shot, t, SWEEP, 5.0F, 8.0F);
        return Cinema.handheld(shot, t, 0.25F);
    }
}
