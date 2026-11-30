package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Trident finisher (started by a thrown trident hitting the target): the enemy is dazed, gets hit
 * by the trident and is pulled toward the player very fast; the player, hand stretched out as if
 * pulling the trident back, steps aside and lets the enemy (trident and all) fly past. Behind the
 * player's back the enemy crashes out of sight, and the trident comes back into the player's hand
 * without them even turning around.
 *
 * <pre>
 * Scene 1  0-20  close-up on the dazed enemy (wobbly camera, darkening vision)
 * Scene 2 20-32  side shot: the trident comes in and hits (24), a beat, then the enemy is yanked
 *                toward the player (26) and flies out of the frame
 * Scene 3 32-42  beside the player, hand stretched out pulling; the enemy comes flying in, the
 *                player steps aside and lets it pass (40)
 * Scene 4 42-66  in front of the player: the enemy disappears behind them and crashes far away
 *                (kill at 48); the trident flies back into the player's hand (58)
 * </pre>
 */
public final class TridentFinisherTimeline implements FinisherTimeline {
    public static final int HIT_SCENE = 20;
    public static final int THROWN_IN = 20;
    public static final int HIT = 24;
    public static final int PULL = 26;
    public static final int REACH = 28;
    public static final int SCENE_3 = 32;
    public static final int DODGE = 37;
    public static final int PASS = 40;
    public static final int SCENE_4 = 42;
    public static final int GONE = 46;
    public static final int KILL = 48;
    public static final int RETURN = 50;
    public static final int CATCH = 58;
    public static final int END = 66;

    private static final double CHEST = 1.1;

    private final Vec3 anchor;
    private final Vec3 targetPos;
    private final Vec3 forward;
    private final Vec3 right;
    private final float forwardYaw;
    private final double distance;
    /** Where the enemy flies by the player (their right side, the player dodges to the left). */
    private final Vec3 passPoint;
    /** Where the enemy crashes, behind the player's back. */
    private final Vec3 crashPoint;
    private final Vec3 dodged;

    public TridentFinisherTimeline(Vec3 anchor, float forwardYaw, Vec3 targetPos) {
        this.anchor = anchor;
        this.targetPos = targetPos;
        this.forwardYaw = forwardYaw;
        this.forward = FinisherTimeline.forward(forwardYaw);
        this.right = new Vec3(-forward.z, 0.0, forward.x);
        this.distance = Math.max(2.0, targetPos.subtract(anchor).horizontalDistance());
        this.passPoint = anchor.add(right.scale(0.9)).add(0.0, 0.5, 0.0);
        // Keep the speed after the pass about the same as when it arrives.
        double behind = Mth.clamp(distance * 6.0 / 7.0, 8.0, 24.0);
        this.crashPoint = anchor.subtract(forward.scale(behind)).add(right.scale(0.9));
        this.dodged = anchor.subtract(right.scale(0.5));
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
    public int itemReturnTick() {
        return CATCH;
    }

    @Override
    public Vec3 deathLaunch() {
        return forward.scale(-0.3).add(0.0, 0.15, 0.0);
    }

    /** Dazed: the vision darkening in waves until the hit. */
    /** Speed lines while the enemy is yanked in, a crackling burst when the trident comes home. */
    @Override
    public List<ScreenFx> screenFx(float t) {
        List<ScreenFx> fx = new ArrayList<>();
        if (t >= PULL && t < GONE) {
            fx.add(ScreenFx.speedLines(t < PASS ? 0.5F + 0.5F * Cinema.progress(t, PULL, PASS) : 1.0F - Cinema.progress(t, PASS, GONE), 0xCFEFFF));
        }
        float bolt = FinisherTimeline.fxProgress(t, KILL, 5);
        if (bolt >= 0.0F) {
            fx.add(ScreenFx.burst(bolt, 0xD9F2FF));
        }
        float catchFx = FinisherTimeline.fxProgress(t, CATCH, 7);
        if (catchFx >= 0.0F) {
            fx.add(ScreenFx.burst(catchFx, 0x7FD8FF));
        }
        return fx;
    }

    @Override
    public int tint(float t) {
        if (t >= HIT) {
            return 0;
        }
        float fadeOut = t > HIT_SCENE ? 1.0F - (t - HIT_SCENE) / (HIT - HIT_SCENE) : 1.0F;
        float wave = 0.5F + 0.5F * Mth.sin(t * 0.45F);
        return Math.round((30 + 70 * wave * wave) * fadeOut) << 24;
    }

    // ------------------------------------------------------------------ the enemy's flight

    public Vec3 enemyAt(float t) {
        if (t < PULL) {
            return targetPos;
        }
        if (t < PASS) {
            double s = (t - PULL) / (PASS - PULL);
            double lift = 0.5 * Math.min(1.0, (t - PULL) / 3.0);
            Vec3 start = targetPos.add(0.0, lift, 0.0);
            return start.add(passPoint.subtract(start).scale(s * s)); // accelerating
        }
        if (t < GONE) {
            double s = (t - PASS) / (GONE - PASS);
            return passPoint.add(crashPoint.add(0.0, 0.5, 0.0).subtract(passPoint).scale(s));
        }
        double s = Mth.clamp((t - GONE) / (KILL - GONE), 0.0, 1.0);
        return crashPoint.add(0.0, 0.5 * (1.0 - s), 0.0);
    }

    // ------------------------------------------------------------------ the trident

    private Vec3 handAt() {
        return dodged.add(0.0, 1.35, 0.0).add(right.scale(0.35)).subtract(forward.scale(0.1));
    }

    @Override
    public List<Prop> props(float t) {
        if (t < THROWN_IN || t >= CATCH) {
            return List.of();
        }
        Vec3 pos;
        Vec3 dir;
        if (t < HIT) {
            // Thrown in from the player's side.
            Vec3 from = targetPos.subtract(forward.scale(7.0)).add(0.0, 1.4, 0.0);
            Vec3 to = targetPos.add(0.0, CHEST, 0.0).subtract(forward.scale(0.3));
            pos = from.add(to.subtract(from).scale((t - THROWN_IN) / (HIT - THROWN_IN)));
            dir = to.subtract(from).normalize();
        } else if (t < RETURN) {
            // Stuck in the enemy's chest, handle toward the player (it's what pulls it).
            dir = forward;
            pos = enemyAt(Math.min(t, KILL)).add(0.0, CHEST, 0.0).subtract(forward.scale(0.3));
        } else {
            // Loyalty: back into the player's hand, from behind them.
            Vec3 from = crashPoint.add(0.0, CHEST, 0.0).subtract(forward.scale(0.3));
            double s = (t - RETURN) / (CATCH - RETURN);
            Vec3 hand = handAt();
            pos = from.add(hand.subtract(from).scale(s)).add(0.0, 1.2 * Math.sin(Math.PI * s), 0.0);
            dir = hand.subtract(from).normalize();
        }
        return List.of(new Prop(0, PropKind.TRIDENT, pos, FinisherTimeline.arrowYaw(dir), FinisherTimeline.arrowPitch(dir), false));
    }

    // ------------------------------------------------------------------ actors

    @Override
    public Pose attacker(float t) {
        Vec3 pos = anchor;
        if (t >= DODGE) {
            float s = Mth.clamp((t - DODGE) / (PASS - DODGE), 0.0F, 1.0F);
            pos = anchor.add(dodged.subtract(anchor).scale(s * (2.0F - s)));
        }
        return new Pose(pos, forwardYaw, forwardYaw, 0.0F);
    }

    @Override
    public Pose target(float t) {
        float yaw = Mth.wrapDegrees(forwardYaw + 180.0F);
        if (t < HIT) {
            // Dazed: head lolling.
            return new Pose(targetPos, yaw, yaw + 25.0F * Mth.sin(t * 0.32F), 15.0F + 8.0F * Mth.sin(t * 0.55F));
        }
        // Hit and yanked: head thrown back.
        return new Pose(enemyAt(t), yaw, yaw, t < PULL ? 0.0F : -30.0F);
    }

    // ------------------------------------------------------------------ camera

    @Override
    public CameraShot camera(float t, double targetEye) {

        if (t < HIT_SCENE) {
            // 1: close-up on the dazed face, the camera drunk with it.
            Vec3 face = targetPos.add(0.0, targetEye - 0.05, 0.0);
            Vec3 pos = face.subtract(forward.scale(0.95)).add(right.scale(0.3));
            CameraShot shot = Cinema.dutch(Cinema.frame(pos, face, 52.0F, 1, -0.15F, 0.0F), 7.0F * Mth.sin(t * 0.27F));
            return Cinema.handheld(shot, t, 2.2F);
        }
        if (t < SCENE_3) {
            // 2: side shot: the trident hits, then the enemy is yanked out of the frame (a late pan).
            Vec3 pos = targetPos.add(right.scale(3.2)).subtract(forward.scale(0.6)).add(0.0, 1.1, 0.0);
            Vec3 aim = targetPos.add(0.0, 1.0, 0.0);
            float s = Cinema.easeIn(Cinema.progress(t, PULL, SCENE_3));
            aim = aim.add(enemyAt(t).add(0.0, 1.0, 0.0).subtract(aim).scale(0.35 * s));
            CameraShot shot = Cinema.frame(pos, aim, 60.0F, 2, 0.1F, 0.0F);
            return Cinema.handheld(Cinema.shake(shot, t, HIT, 3.0F, 5.0F), t, 0.4F);
        }
        if (t < SCENE_4) {
            // 3: behind the player's left shoulder: the stretched hand in the foreground, the enemy
            // flying in from the depth and whooshing past on the right.
            Vec3 pos = anchor.subtract(forward.scale(1.5)).subtract(right.scale(0.75)).add(0.0, 1.55, 0.0);
            CameraShot shot = Cinema.frame(pos, anchor.add(forward.scale(6.0)).add(0.0, 1.3, 0.0), 64.0F, 3, -0.1F, 0.0F);
            return Cinema.handheld(Cinema.shake(shot, t, PASS, 2.5F, 5.0F), t, 0.4F);
        }
        // 4: in front of the player, a slow push in; the enemy vanishes behind them, the trident comes back.
        float s = Cinema.ease(Cinema.progress(t, SCENE_4, CATCH));
        Vec3 pos = dodged.add(forward.scale(Mth.lerp(s, 3.6, 2.4))).add(right.scale(0.4)).add(0.0, 1.4, 0.0);
        CameraShot shot = Cinema.frame(pos, dodged.add(0.0, 1.35, 0.0), 56.0F, 4, -0.18F, 0.0F);
        return Cinema.handheld(Cinema.shake(shot, t, KILL, 0.8F, 5.0F), t, 0.25F);
    }
}
