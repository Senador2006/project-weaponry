package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Crossbow finisher, "three bolts" (the perk's three homing bolts): the player crouches and
 * takes the enemy down piece by piece: a bolt in the leg (it drops to a knee), a quick reload, a
 * bolt in the shoulder (it's thrown back), and the last one through the sights, in the head.
 * Both actors stay where they are.
 *
 * <pre>
 * Scene 1  0-14  low, beside the crouching player loading the crossbow
 * Scene 2 14-26  low, next to the enemy: bolt 1 in the leg (20), it drops to a knee
 * Scene 3 26-36  close-ups of the reload (three quick cuts)
 * Scene 4 36-46  over the enemy's shoulder toward the player: bolt 2 in the shoulder (40)
 * Scene 5 46-60  through the sights: zoom in, heartbeat, shot (56), bolt 3 in the head (kill at 60)
 * Scene 6 60-68  side shot: the enemy falls
 * Scene 7 68-76  the player stands up and lowers the crossbow; hard cut back
 * </pre>
 */
public final class CrossbowFinisherTimeline implements FinisherTimeline {
    public static final int LOAD_1 = 2;
    public static final int LOAD_2 = 6;
    public static final int LOAD_3 = 10;
    public static final int SHOT_1 = 14;
    public static final int HIT_1 = 20;
    public static final int RELOAD = 26;
    public static final int RELOAD_2 = 30;
    public static final int RELOAD_3 = 33;
    public static final int SHOT_2 = 36;
    public static final int HIT_2 = 40;
    public static final int SCOPE = 46;
    public static final int HEARTBEAT = 48;
    public static final int SHOT_3 = 56;
    public static final int HIT_3 = 60;
    public static final int KILL = 60;
    public static final int STAND = 68;
    public static final int END = 76;

    /** How far the enemy sinks when it drops to a knee. */
    private static final float KNEEL_SINK = 0.4F;
    private static final float KNEEL_LEAN = 12.0F;
    private static final float THROWN_BACK_LEAN = -22.0F;

    private static final int[] SHOTS = {SHOT_1, SHOT_2, SHOT_3};
    private static final int[] HITS = {HIT_1, HIT_2, HIT_3};
    /** Hit heights on the (upright) body: leg, shoulder, head; and a sideways offset. */
    private static final double[] HEIGHTS = {0.5, 1.35, 1.6};
    private static final double[] SIDES = {0.15, -0.25, 0.0};

    private final Vec3 anchor;
    private final Vec3 targetPos;
    private final Vec3 forward;
    private final Vec3 right;
    private final float forwardYaw;
    private final double distance;
    private final Vec3 crossbow;
    private final Vec3 sights;

    public CrossbowFinisherTimeline(Vec3 anchor, float forwardYaw, Vec3 targetPos) {
        this.anchor = anchor;
        this.targetPos = targetPos;
        this.forwardYaw = forwardYaw;
        this.forward = FinisherTimeline.forward(forwardYaw);
        this.right = new Vec3(-forward.z, 0.0, forward.x);
        this.distance = Math.max(2.0, targetPos.subtract(anchor).horizontalDistance());
        this.crossbow = anchor.add(0.0, 1.15, 0.0).add(forward.scale(0.6)).add(right.scale(0.1));
        this.sights = anchor.add(0.0, 1.27, 0.0).add(forward.scale(0.2));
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

    /** A punch on each bolt; the headshot gets the full impact frame. */
    @Override
    public List<ScreenFx> screenFx(float t) {
        List<ScreenFx> fx = new ArrayList<>();
        for (int hit : new int[] {HIT_1, HIT_2}) {
            float k = FinisherTimeline.fxProgress(t, hit, 5);
            if (k >= 0.0F) {
                fx.add(ScreenFx.burst(k, 0xFFE0C0));
            }
        }
        float head = FinisherTimeline.fxProgress(t, HIT_3, 8);
        if (head >= 0.0F) {
            fx.add(ScreenFx.burst(head, 0xFF5A4A));
        }
        if (t >= SHOT_3 && t < HIT_3) {
            fx.add(ScreenFx.speedLines(0.7F, 0xFFFFFF));
        }
        return fx;
    }

    @Override
    public int flash(float t) {
        if (t >= HIT_3 && t < HIT_3 + 1) {
            return FLASH_WHITE;
        }
        return t >= HIT_3 + 1 && t < HIT_3 + 3 ? FLASH_INVERT : FLASH_NONE;
    }

    @Override
    public int fadeOutTicks() {
        return 0;
    }

    @Override
    public Vec3 deathLaunch() {
        return forward.scale(0.35).add(0.0, 0.15, 0.0);
    }

    @Override
    public boolean attackerCrouching(float t) {
        return t < STAND;
    }

    @Override
    public boolean scope(float t) {
        return t >= SCOPE && t < HIT_3;
    }

    /** Through the sights the camera is at the player's eyes. */
    @Override
    public boolean hideAttacker(float t) {
        return scope(t);
    }

    // ------------------------------------------------------------------ the enemy's body

    private static float smooth(float s) {
        s = Mth.clamp(s, 0.0F, 1.0F);
        return s * s * (3.0F - 2.0F * s);
    }

    @Override
    public float targetSink(float t) {
        return KNEEL_SINK * smooth((t - HIT_1) / 3.0F);
    }

    @Override
    public float targetLean(float t) {
        if (t < HIT_2) {
            return KNEEL_LEAN * smooth((t - HIT_1) / 3.0F);
        }
        return Mth.lerp(smooth((t - HIT_2) / 3.0F), KNEEL_LEAN, THROWN_BACK_LEAN);
    }

    /** A point at {@code height} on the enemy's body (as if upright), following its kneel and lean. */
    private Vec3 bodyPoint(double height, double side, float t) {
        double lean = Math.toRadians(targetLean(t));
        // The enemy faces the player (-forward); leaning forward moves its upper body that way.
        return targetPos.subtract(forward.scale(height * Math.sin(lean)))
                .add(0.0, height * Math.cos(lean) - targetSink(t), 0.0)
                .add(right.scale(side));
    }

    // ------------------------------------------------------------------ bolts

    @Override
    public List<Prop> props(float t) {
        List<Prop> bolts = new ArrayList<>(3);
        for (int i = 0; i < 3; i++) {
            if (t < SHOTS[i]) {
                continue;
            }
            Vec3 from = i == 2 ? sights.add(forward.scale(0.5)).subtract(0.0, 0.1, 0.0) : crossbow;
            Vec3 hit = bodyPoint(HEIGHTS[i], SIDES[i], HITS[i]);
            Vec3 dir = hit.subtract(from).normalize();
            Vec3 pos;
            if (t < HITS[i]) {
                pos = from.add(hit.subtract(from).scale((t - SHOTS[i]) / (HITS[i] - SHOTS[i])));
            } else {
                pos = bodyPoint(HEIGHTS[i], SIDES[i], Math.min(t, KILL)).subtract(dir.scale(0.2)); // stuck in the body
            }
            bolts.add(new Prop(i, PropKind.ARROW, pos, FinisherTimeline.arrowYaw(dir), FinisherTimeline.arrowPitch(dir), false));
        }
        return bolts;
    }

    // ------------------------------------------------------------------ actors

    @Override
    public Pose attacker(float t) {
        float pitch = t < STAND ? FinisherTimeline.pitchTo(sights, bodyPoint(1.2, 0.0, t)) : 10.0F;
        return new Pose(anchor, forwardYaw, forwardYaw, pitch);
    }

    @Override
    public Pose target(float t) {
        float yaw = Mth.wrapDegrees(forwardYaw + 180.0F);
        float pitch = t < HIT_1 ? 0.0F : t < HIT_2 ? 25.0F : -20.0F; // looks at its leg, then thrown back
        return new Pose(targetPos, yaw, yaw, pitch);
    }

    // ------------------------------------------------------------------ camera

    private float telephoto(double halfSize) {
        return (float) Mth.clamp(Math.toDegrees(2.0 * Math.atan(halfSize / distance)), 6.0, 60.0);
    }

    @Override
    public CameraShot camera(float t, double targetEye) {

        if (t < SHOT_1) {
            // 1: low, beside the crouching player loading the crossbow; a slow push in.
            float s = Cinema.ease(Cinema.progress(t, 0, SHOT_1));
            Vec3 pos = anchor.add(right.scale(Mth.lerp(s, 1.4, 1.1))).add(forward.scale(0.9)).add(0.0, 0.75, 0.0);
            CameraShot shot = Cinema.frame(pos, anchor.add(forward.scale(0.25)).add(0.0, 1.0, 0.0), 55.0F, 1, 0.15F, 0.0F);
            return Cinema.handheld(shot, t, 0.35F);
        }
        if (t < RELOAD) {
            // 2: low, next to the enemy: the bolt in the leg, it drops to a knee.
            CameraShot shot = Cinema.frame(targetPos.add(right.scale(2.4)).subtract(forward.scale(0.6)).add(0.0, 0.6, 0.0),
                    targetPos.add(0.0, 0.7, 0.0), 60.0F, 2, -0.1F, 0.0F);
            return Cinema.handheld(Cinema.shake(shot, t, HIT_1, 3.0F, 5.0F), t, 0.4F);
        }
        if (t < RELOAD_2) {
            // 3: reload close-ups, three quick cuts.
            Vec3 pos = anchor.add(right.scale(0.7)).add(forward.scale(0.9)).add(0.0, 1.7, 0.0);
            return Cinema.handheld(FinisherTimeline.look(pos, crossbow.subtract(forward.scale(0.15)), 50.0F, 3), t, 0.5F);
        }
        if (t < RELOAD_3) {
            Vec3 pos = anchor.subtract(right.scale(0.9)).add(forward.scale(0.8)).add(0.0, 1.3, 0.0);
            return Cinema.handheld(FinisherTimeline.look(pos, crossbow, 48.0F, 31), t, 0.5F);
        }
        if (t < SHOT_2) {
            Vec3 pos = anchor.add(forward.scale(1.6)).add(right.scale(0.3)).add(0.0, 1.0, 0.0);
            return Cinema.handheld(FinisherTimeline.look(pos, sights, 45.0F, 32), t, 0.5F);
        }
        if (t < SCOPE) {
            // 4: over the enemy's shoulder toward the player (telephoto); the bolt flies at the camera.
            Vec3 pos = targetPos.add(forward.scale(1.4)).add(right.scale(0.55)).add(0.0, 1.6, 0.0);
            CameraShot shot = Cinema.frame(pos, anchor.add(0.0, 1.0, 0.0), telephoto(2.4), 4, 0.15F, 0.0F);
            return Cinema.handheld(Cinema.shake(shot, t, HIT_2, 3.0F, 5.0F), t, 0.3F);
        }
        if (t < HIT_3) {
            // 5: through the sights: zoom in, a little breathing sway, recoil on the shot.
            Vec3 head = bodyPoint(HEIGHTS[2], 0.0, t);
            CameraShot look = FinisherTimeline.look(sights, head, 50.0F, 5);
            float zoom = Mth.lerp(Cinema.ease(Cinema.progress(t, SCOPE, SCOPE + 6)), 50.0F, telephoto(1.2));
            float yaw = look.yaw() + 0.5F * Mth.sin(t * 0.23F);
            float pitch = look.pitch() + 0.35F * Mth.sin(t * 0.31F);
            if (t >= SHOT_3) {
                pitch -= 3.0F * Math.max(0.0F, 1.0F - (t - SHOT_3) / 3.0F); // recoil
            }
            return new CameraShot(sights, yaw, pitch, zoom, 5, 0.0F);
        }
        if (t < STAND) {
            // 6: side shot, the enemy falls back.
            CameraShot shot = Cinema.frame(targetPos.add(right.scale(3.4)).subtract(forward.scale(1.0)).add(0.0, 1.1, 0.0),
                    targetPos.add(0.0, 0.6, 0.0), 60.0F, 6, 0.0F, 0.0F);
            return Cinema.handheld(Cinema.shake(shot, t, HIT_3, 2.0F, 5.0F), t, 0.3F);
        }
        // 7: low front shot of the player standing up, lowering the crossbow.
        float s = Cinema.ease(Cinema.progress(t, STAND, END));
        Vec3 pos = anchor.add(forward.scale(Mth.lerp(s, 2.8, 2.3))).add(right.scale(-0.7)).add(0.0, 0.6, 0.0);
        return Cinema.handheld(Cinema.frame(pos, anchor.add(0.0, 1.3, 0.0), 55.0F, 7, -0.2F, 0.05F), t, 0.25F);
    }
}
