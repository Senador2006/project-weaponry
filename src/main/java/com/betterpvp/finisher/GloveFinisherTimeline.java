package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Glove finisher (v0.3.0, design §1.3): a barrage of punches all over the enemy in slow motion; a
 * close-up as the player loads the last one; the punch to the face that sends it flying.
 *
 * <pre>
 * Scene 1  0-30  slow, orbiting both: the barrage (a punch every 3 ticks, 3-27)
 * Scene 2 30-44  close on the player: loading the final punch
 * Scene 3 44-64  wide, from the side: the punch to the face (46, kill), white + inverted frame,
 *                the enemy flies ~6 blocks back and drops
 * </pre>
 */
public final class GloveFinisherTimeline implements FinisherTimeline {
    public static final int FIRST_HIT = 3;
    public static final int HIT_EVERY = 3;
    public static final int LAST_HIT = 27;
    public static final int LOAD = 30;
    /** finisher_glove_final.json starts here; its punch lands 0.7 s in (tick 46). */
    public static final int FINAL_ANIM = 32;
    public static final int WIDE = 44;
    public static final int PUNCH = 46;
    public static final int KILL = PUNCH;
    public static final int LANDED = 58;
    public static final int END = 64;

    /** Boxing distance: the player stands this far from the enemy. */
    private static final double CLOSE = 1.15;

    private final Vec3 anchor;
    private final Vec3 targetPos;
    private final Vec3 forward;
    private final Vec3 right;
    private final float forwardYaw;

    public GloveFinisherTimeline(Vec3 anchor, float forwardYaw, Vec3 targetPos) {
        this.anchor = anchor;
        this.targetPos = targetPos;
        this.forwardYaw = forwardYaw;
        this.forward = FinisherTimeline.forward(forwardYaw);
        this.right = new Vec3(-forward.z, 0.0, forward.x);
    }

    /** Where the player plants their feet: at boxing distance from the enemy. */
    public Vec3 stance() {
        return new Vec3(targetPos.x, anchor.y, targetPos.z).subtract(forward.scale(CLOSE));
    }

    public Vec3 targetPos() {
        return targetPos;
    }

    /** Whether a barrage punch lands at {@code tick}. */
    public static boolean isBarrageHit(int tick) {
        return tick >= FIRST_HIT && tick <= LAST_HIT && (tick - FIRST_HIT) % HIT_EVERY == 0;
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

    /** Sent flying: about 6 blocks back. */
    @Override
    public Vec3 deathLaunch() {
        return forward.scale(0.6).add(0.0, 0.42, 0.0);
    }

    // ------------------------------------------------------------------ effects

    @Override
    public List<ScreenFx> screenFx(float t) {
        List<ScreenFx> fx = new ArrayList<>();
        if (t >= FIRST_HIT && t < LOAD) {
            fx.add(ScreenFx.speedLines(0.35F, 0xFFE8C8));
        }
        float burst = FinisherTimeline.fxProgress(t, PUNCH, 8);
        if (burst >= 0.0F) {
            fx.add(ScreenFx.burst(burst, 0xFFFFFF));
        }
        float trail = FinisherTimeline.fxProgress(t, PUNCH, LANDED - PUNCH);
        if (trail >= 0.0F) {
            fx.add(ScreenFx.speedLines(0.6F * (1.0F - trail), 0xFFFFFF));
        }
        return fx;
    }

    /** The parry's impact frame: white, then inverted colors. */
    @Override
    public int flash(float t) {
        if (t >= PUNCH && t < PUNCH + 1) {
            return FLASH_WHITE;
        }
        return t >= PUNCH + 1 && t < PUNCH + 3 ? FLASH_INVERT : FLASH_NONE;
    }

    // ------------------------------------------------------------------ the enemy

    /** Rocked back by every punch of the barrage, then reeling while the last one loads. */
    @Override
    public float targetLean(float t) {
        if (t >= KILL) {
            return 0.0F;
        }
        if (t < LOAD) {
            float since = (t - FIRST_HIT) % HIT_EVERY;
            return t < FIRST_HIT ? 0.0F : -12.0F * Math.max(0.0F, 1.0F - since / HIT_EVERY);
        }
        return -6.0F + 4.0F * Mth.sin(t * 0.5F); // reeling
    }

    @Override
    public Pose target(float t) {
        float yaw = Mth.wrapDegrees(forwardYaw + 180.0F); // facing the player
        // The head snaps left and right with the punches.
        float head = t < FIRST_HIT || t >= LOAD ? 0.0F : ((((int) t - FIRST_HIT) / HIT_EVERY) % 2 == 0 ? 14.0F : -14.0F);
        return new Pose(targetPos, yaw, yaw + head, t < LOAD ? 10.0F : -8.0F);
    }

    // ------------------------------------------------------------------ the player

    @Override
    public Pose attacker(float t) {
        float s = Cinema.ease(Cinema.progress(t, 0, FIRST_HIT));
        return new Pose(Cinema.lerp(anchor, stance(), s), forwardYaw, forwardYaw, 0.0F);
    }

    // ------------------------------------------------------------------ camera

    @Override
    public CameraShot camera(float t, double targetEye) {
        Vec3 middle = Cinema.lerp(stance(), targetPos, 0.5).add(0.0, 1.1, 0.0);
        if (t < LOAD) {
            // 1: slowly orbiting the two of them; a jolt on every punch.
            float s = Cinema.progress(t, 0, LOAD);
            Vec3 around = FinisherTimeline.forward(forwardYaw + 70.0F + 110.0F * s);
            Vec3 pos = middle.add(around.scale(3.2)).add(0.0, 0.35, 0.0);
            CameraShot shot = Cinema.frame(pos, middle, 52.0F, 1, 0.0F, 0.0F);
            shot = Cinema.rhythmShake(shot, t, FIRST_HIT, LAST_HIT, HIT_EVERY, 1.6F);
            return Cinema.handheld(shot, t, 0.3F);
        }
        if (t < WIDE) {
            // 2: close on the player, from the side, past the reeling enemy: loading the last punch; slow push in.
            float s = Cinema.ease(Cinema.progress(t, LOAD, WIDE));
            Vec3 face = stance().add(0.0, 1.5, 0.0);
            Vec3 pos = face.add(forward.scale(Mth.lerp(s, 0.75, 0.6))).add(right.scale(Mth.lerp(s, 1.75, 1.45))).add(0.0, -0.2, 0.0);
            return Cinema.handheld(Cinema.frame(pos, face.add(0.0, -0.15, 0.0), 50.0F, 2, -0.12F, 0.0F), t, 0.4F);
        }
        // 3: wide, from the side: the punch and the flight.
        float s = Cinema.ease(Cinema.progress(t, WIDE, END));
        Vec3 aim = middle.add(forward.scale(Mth.lerp(s, 0.5, 3.5)));
        Vec3 pos = middle.add(forward.scale(1.5)).add(right.scale(6.0)).add(0.0, 0.6, 0.0);
        CameraShot shot = Cinema.frame(pos, aim, 60.0F, 3, 0.0F, 0.0F);
        shot = Cinema.shake(shot, t, PUNCH, 7.0F, 10.0F);
        return Cinema.handheld(shot, t, 0.25F);
    }
}
