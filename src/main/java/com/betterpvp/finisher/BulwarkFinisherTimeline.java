package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Muralha finisher (axe + shield), "Aríete": a shield charge that sends the enemy flying onto its
 * back, then the player walks up and splits the ground with one chop.
 *
 * <pre>
 * Scene 1  0-16  low tracking shot beside the player: the charge builds up (speed lines)
 * Scene 2 16-30  wide side shot: the shield hits (16), the enemy flies back and lands on its back (28)
 * Scene 3 30-46  high angle over the fallen enemy: the player walks up (30-40) and raises the axe (40)
 * Scene 4 46-70  ground level, looking up: the chop (48, kill), the ground cracks
 * </pre>
 */
public final class BulwarkFinisherTimeline implements FinisherTimeline {
    public static final int IMPACT = 16;
    public static final int LANDED = 28;
    public static final int ABOVE = 30;
    public static final int RAISE = 40;
    public static final int LOW = 46;
    public static final int CHOP = 48;
    public static final int KILL = 48;
    public static final int END = 70;

    private static final double TARGET_AT = 5.0;
    /** Where the shield meets the enemy. */
    private static final double HIT_AT = TARGET_AT - 0.8;
    /** Where the enemy lands (its feet; it lies on its back, head away from the player). */
    private static final double LANDS_AT = TARGET_AT + 3.0;
    private static final double FLIGHT_HEIGHT = 1.3;
    /** Where the player stands for the chop: at the enemy's feet. */
    private static final double CHOP_AT = LANDS_AT - 0.35;
    /** Flat on its back. */
    private static final float FALLEN = -88.0F;

    private final Vec3 anchor;
    private final Vec3 forward;
    private final Vec3 right;
    private final float forwardYaw;

    public BulwarkFinisherTimeline(Vec3 anchor, float forwardYaw) {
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

    @Override
    public int flash(float t) {
        if (t >= IMPACT && t < IMPACT + 1) {
            return FLASH_WHITE;
        }
        return t >= CHOP && t < CHOP + 2 ? FLASH_INVERT : FLASH_NONE;
    }

    @Override
    public List<ScreenFx> screenFx(float t) {
        List<ScreenFx> fx = new ArrayList<>();
        if (t >= 6 && t < IMPACT) {
            fx.add(ScreenFx.speedLines(Cinema.progress(t, 6, IMPACT), 0xFFFFFF));
        }
        float hit = FinisherTimeline.fxProgress(t, IMPACT, 7);
        if (hit >= 0.0F) {
            fx.add(ScreenFx.burst(hit, 0xFFD27A));
        }
        float chop = FinisherTimeline.fxProgress(t, CHOP, 8);
        if (chop >= 0.0F) {
            fx.add(ScreenFx.burst(chop, 0xFF8A3A));
        }
        return fx;
    }

    /** Knocked flat on its back by the shield, and kept there (also while dying). */
    @Override
    public float targetLean(float t) {
        if (t < IMPACT) {
            return 0.0F;
        }
        return FALLEN * Cinema.easeIn(Cinema.progress(t, IMPACT, LANDED));
    }

    /** Pressed into the ground a little by the chop. */
    @Override
    public float targetSink(float t) {
        return 0.2F * Cinema.easeOut(Cinema.progress(t, CHOP, CHOP + 2));
    }

    // ------------------------------------------------------------------ actors

    private Vec3 enemyAt(float t) {
        if (t < IMPACT) {
            return at(TARGET_AT, 0.0, 0.0);
        }
        float s = Cinema.progress(t, IMPACT, LANDED);
        double fwd = Mth.lerp(Cinema.easeOut(s), TARGET_AT, LANDS_AT);
        double up = FLIGHT_HEIGHT * 4.0 * s * (1.0 - s); // a parabola back down to the ground
        return at(fwd, 0.0, up);
    }

    private double attackerFwd(float t) {
        if (t < IMPACT) {
            // The charge: a quick start that keeps accelerating into the hit.
            return Mth.lerp(Cinema.easeIn(Cinema.progress(t, 0, IMPACT)), 0.0, HIT_AT);
        }
        if (t < ABOVE) {
            return Mth.lerp(Cinema.easeOut(Cinema.progress(t, IMPACT, IMPACT + 4)), HIT_AT, HIT_AT + 0.4); // skids to a stop
        }
        return Mth.lerp(Cinema.ease(Cinema.progress(t, ABOVE, RAISE)), HIT_AT + 0.4, CHOP_AT); // walks up
    }

    @Override
    public Pose attacker(float t) {
        float pitch = t >= RAISE ? 30.0F : 0.0F; // looking down at the enemy for the chop
        return new Pose(at(attackerFwd(t), 0.0, 0.0), forwardYaw, forwardYaw, pitch);
    }

    @Override
    public Pose target(float t) {
        float yaw = Mth.wrapDegrees(forwardYaw + 180.0F);
        return new Pose(enemyAt(t), yaw, yaw, t >= IMPACT ? -20.0F : 0.0F);
    }

    // ------------------------------------------------------------------ camera

    @Override
    public CameraShot camera(float t, double targetEye) {
        if (t < IMPACT) {
            // 1: low tracking shot just ahead of the player's side, racing along with the charge.
            Vec3 player = at(attackerFwd(t), 0.0, 0.0);
            Vec3 pos = player.add(right.scale(1.6)).add(forward.scale(0.9)).add(0.0, 0.5, 0.0);
            CameraShot shot = Cinema.frame(pos, player.add(0.0, 1.1, 0.0), 70.0F, 1, 0.0F, 0.0F);
            return Cinema.dutch(Cinema.handheld(shot, t, 0.6F), -6.0F * Cinema.progress(t, 0, IMPACT));
        }
        if (t < ABOVE) {
            // 2: wide side shot: the hit, the flight and the landing.
            Vec3 middle = at((HIT_AT + LANDS_AT) / 2.0, 0.0, 1.0);
            Vec3 pos = middle.add(right.scale(6.0)).add(0.0, 0.4, 0.0);
            CameraShot shot = Cinema.frame(pos, middle, 62.0F, 2, 0.0F, 0.0F);
            return Cinema.handheld(Cinema.shake(Cinema.shake(shot, t, IMPACT, 8.0F, 7.0F), t, LANDED, 4.0F, 5.0F), t, 0.3F);
        }
        Vec3 chest = at(LANDS_AT + 0.9, 0.0, 0.3);
        if (t < LOW) {
            // 3: high angle over the fallen enemy: the player walks up and raises the axe.
            float s = Cinema.ease(Cinema.progress(t, ABOVE, LOW));
            Vec3 pos = chest.add(forward.scale(1.4)).add(right.scale(-1.2)).add(0.0, 4.2 - 0.6 * s, 0.0);
            return Cinema.handheld(Cinema.frame(pos, at(CHOP_AT, 0.0, 0.6), 60.0F, 3, 0.0F, 0.0F), t, 0.2F);
        }
        // 4: on the ground beside the enemy's head, looking up at the player: the chop.
        float s = Cinema.ease(Cinema.progress(t, LOW, END));
        Vec3 pos = chest.add(forward.scale(1.0)).add(right.scale(1.3 + 0.3 * s)).add(0.0, 0.05, 0.0);
        CameraShot shot = Cinema.frame(pos, at(CHOP_AT, 0.0, 1.3), 66.0F, 4, 0.05F, 0.1F);
        return Cinema.handheld(Cinema.shake(shot, t, CHOP, 9.0F, 8.0F), t, 0.25F);
    }
}
