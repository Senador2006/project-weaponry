package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Bow finisher, a "kill cam": both actors stay where they are (it's started by an arrow hit, so
 * they can be far apart) and the camera follows a slow-motion arrow from the bow to the target.
 *
 * <pre>
 * Scene 1  0-16  over the shoulder, zooming in on the far target while the bow is drawn
 * Scene 2 16-24  close profile of the player's face aiming; release at 24
 * Scene 3 24-48  arrow cam: following the arrow in slow motion, circling around it
 * Scene 4 48-54  side close shot of the hit (kill at 48)
 * Scene 5 54-70  reverse: from beside the falling target, the player far away lowering the bow
 * </pre>
 */
public final class BowFinisherTimeline implements FinisherTimeline {
    public static final int CLOSE = 16;
    public static final int RELEASE = 24;
    public static final int WHOOSH = 30;
    public static final int IMPACT = 48;
    public static final int KILL = 48;
    public static final int REVERSE = 54;
    public static final int END = 70;
    /** The arrow stays stuck in the target this many ticks after the hit. */
    private static final int ARROW_STAYS = 4;

    /** Height of the hit on the target (chest of a player/zombie). */
    private static final double HIT_HEIGHT = 1.15;

    private final Vec3 anchor;
    private final Vec3 targetPos;
    private final Vec3 forward;
    private final Vec3 right;
    private final float forwardYaw;
    private final double distance;
    private final Vec3 arrowStart;
    private final Vec3 hitPoint;

    public BowFinisherTimeline(Vec3 anchor, float forwardYaw, Vec3 targetPos) {
        this.anchor = anchor;
        this.targetPos = targetPos;
        this.forwardYaw = forwardYaw;
        this.forward = FinisherTimeline.forward(forwardYaw);
        this.right = new Vec3(-forward.z, 0.0, forward.x);
        this.distance = Math.max(1.0, targetPos.subtract(anchor).horizontalDistance());
        this.arrowStart = anchor.add(0.0, 1.5, 0.0).add(forward.scale(0.6));
        this.hitPoint = targetPos.add(0.0, HIT_HEIGHT, 0.0);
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

    /** Bullet time on the arrow cam: speed lines, a cold tint; an impact frame on the hit. */
    @Override
    public List<ScreenFx> screenFx(float t) {
        List<ScreenFx> fx = new ArrayList<>();
        if (t >= RELEASE && t < IMPACT) {
            fx.add(ScreenFx.speedLines(t < RELEASE + 4 ? 1.0F : 0.45F, 0xFFFFFF));
        }
        float burst = FinisherTimeline.fxProgress(t, IMPACT, 7);
        if (burst >= 0.0F) {
            fx.add(ScreenFx.burst(burst, 0xFFE6C0));
        }
        return fx;
    }

    @Override
    public int tint(float t) {
        if (t >= RELEASE && t < IMPACT) {
            float k = Math.min(1.0F, Math.min(t - RELEASE, IMPACT - t) / 3.0F);
            return Math.round(45 * k) << 24 | 0x1C2E4A;
        }
        return 0;
    }

    @Override
    public int flash(float t) {
        if (t >= IMPACT && t < IMPACT + 1) {
            return FLASH_WHITE;
        }
        return t >= IMPACT + 1 && t < IMPACT + 2.5F ? FLASH_INVERT : FLASH_NONE;
    }

    @Override
    public int fadeOutTicks() {
        return 0;
    }

    @Override
    public Vec3 deathLaunch() {
        return forward.scale(0.5).add(0.0, 0.25, 0.0);
    }

    // ------------------------------------------------------------------ the arrow

    /** 0..1 along the flight; quick off the string, slow in the middle (bullet time), quick at the end. */
    private static double flight(float t) {
        double u = Mth.clamp((t - RELEASE) / (IMPACT - RELEASE), 0.0, 1.0);
        return u + 0.6 * Math.sin(2.0 * Math.PI * u) / (2.0 * Math.PI); // speed 1.6 → 0.4 → 1.6
    }

    private Vec3 arrowAt(double s) {
        double arc = Math.min(1.5, distance * 0.04) * 4.0 * s * (1.0 - s);
        return arrowStart.add(hitPoint.subtract(arrowStart).scale(s)).add(0.0, arc, 0.0);
    }

    private Vec3 arrowDirection(double s) {
        double a = Math.min(s, 0.98);
        return arrowAt(a + 0.02).subtract(arrowAt(a)).normalize();
    }

    @Override
    public List<Prop> props(float t) {
        if (t < RELEASE || t >= IMPACT + ARROW_STAYS) {
            return List.of();
        }
        double s = flight(t);
        Vec3 dir = arrowDirection(s);
        Vec3 pos = t >= IMPACT ? hitPoint.subtract(dir.scale(0.25)) : arrowAt(s);
        return List.of(new Prop(0, PropKind.ARROW, pos, FinisherTimeline.arrowYaw(dir), FinisherTimeline.arrowPitch(dir), false));
    }

    // ------------------------------------------------------------------ actors

    @Override
    public Pose attacker(float t) {
        float pitch = FinisherTimeline.pitchTo(anchor.add(0.0, 1.62, 0.0), hitPoint);
        return new Pose(anchor, forwardYaw, forwardYaw, pitch);
    }

    @Override
    public Pose target(float t) {
        float yaw = Mth.wrapDegrees(forwardYaw + 180.0F);
        return new Pose(targetPos, yaw, yaw, 0.0F);
    }

    // ------------------------------------------------------------------ camera

    @Override
    public CameraShot camera(float t, double targetEye) {

        if (t < CLOSE) {
            // 1: over the right shoulder, zooming in on the far target while the bow is drawn; the
            // camera steadies as the aim does.
            float s = Cinema.ease(Cinema.progress(t, 0, CLOSE));
            Vec3 pos = anchor.add(forward.scale(-1.25 + 0.45 * s)).add(right.scale(0.62)).add(0.0, 1.82, 0.0);
            float zoom = (float) Mth.clamp(70.0 - distance * 1.3, 25.0, 60.0);
            CameraShot shot = Cinema.frame(pos, hitPoint, Mth.lerp(s, 70.0F, zoom), 1, -0.12F, 0.0F);
            return Cinema.handheld(shot, t, 0.4F - 0.3F * s);
        }
        if (t < RELEASE) {
            // 2: tight profile of the player's face aiming, a slow push in.
            float s = Cinema.ease(Cinema.progress(t, CLOSE, RELEASE));
            Vec3 face = anchor.add(0.0, 1.55, 0.0).add(forward.scale(0.15));
            Vec3 pos = anchor.add(right.scale(Mth.lerp(s, 1.05, 0.8))).add(forward.scale(0.6)).add(0.0, 1.58, 0.0);
            return Cinema.handheld(Cinema.frame(pos, face, 42.0F, 2, 0.15F, 0.0F), t, 0.15F);
        }
        if (t < IMPACT) {
            // 3: arrow cam, circling around the arrow as it flies.
            double s = flight(t);
            Vec3 arrow = arrowAt(s);
            Vec3 dir = arrowDirection(s);
            Vec3 side = new Vec3(-dir.z, 0.0, dir.x).normalize();
            double angle = Math.toRadians(Mth.lerp(Cinema.ease(Cinema.progress(t, RELEASE, IMPACT)), -30.0, 200.0));
            Vec3 offset = side.scale(Math.cos(angle) * 0.45).add(0.0, Math.sin(angle) * 0.45, 0.0).subtract(dir.scale(0.9));
            return FinisherTimeline.look(arrow.add(offset), arrow.add(dir.scale(1.2)), 72.0F, 3);
        }
        if (t < REVERSE) {
            // 4: side close shot of the hit.
            Vec3 pos = hitPoint.add(right.scale(1.7)).subtract(forward.scale(0.5)).add(0.0, 0.1, 0.0);
            return Cinema.shake(Cinema.frame(pos, hitPoint, 55.0F, 4, 0.1F, 0.0F), t, IMPACT, 3.0F, 5.0F);
        }
        // 5: reverse from beside the target, the player far away (telephoto on long shots).
        float s = Cinema.ease(Cinema.progress(t, REVERSE, END));
        Vec3 pos = targetPos.add(forward.scale(1.2)).add(right.scale(1.1)).add(0.0, 1.7, 0.0);
        Vec3 player = anchor.add(0.0, 1.1, 0.0);
        float fov = (float) Mth.clamp(Math.toDegrees(2.0 * Math.atan(2.4 / distance)), 15.0, 60.0);
        return Cinema.handheld(FinisherTimeline.look(pos, player, fov * (1.0F - 0.1F * s), 5), t, 0.2F);
    }
}
