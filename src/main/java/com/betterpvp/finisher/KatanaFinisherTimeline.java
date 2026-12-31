package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Katana finisher (v1.2.0, Etapa G), "a bainha": the cut happens, the player is suddenly behind,
 * and the enemy only takes the damage when the blade goes back into its sheath.
 *
 * <pre>
 * Scene 1  0-16  from the side, tracking: the player steps through the enemy, a white streak. No damage
 * Scene 2 16-36  behind the enemy, over the player's shoulder: the blade still out, the enemy looks around
 * Scene 3 36-52  close on the hand and the sheath: the blade slides in; at 48 the cut opens (the kill)
 * Scene 4 52-70  wide, from the side: the enemy falls; the player, back turned, the katana put away
 * </pre>
 */
public final class KatanaFinisherTimeline implements FinisherTimeline {
    public static final int DRAW = 2;
    public static final int THROUGH = 8;
    public static final int ARRIVED = 12;
    public static final int BEHIND = 16;
    public static final int CLOSE = 36;
    public static final int SHEATHE_START = 38;
    public static final int SHEATHE = 48;
    public static final int KILL = SHEATHE;
    public static final int WIDE = 52;
    public static final int END = 70;

    /** How far past the enemy the player stops. */
    private static final double PAST = 1.8;

    private final Vec3 anchor;
    private final Vec3 targetPos;
    private final Vec3 forward;
    private final Vec3 right;
    private final float forwardYaw;

    public KatanaFinisherTimeline(Vec3 anchor, float forwardYaw, Vec3 targetPos) {
        this.anchor = anchor;
        this.forwardYaw = forwardYaw;
        this.forward = FinisherTimeline.forward(forwardYaw);
        this.right = new Vec3(-forward.z, 0.0, forward.x);
        // the enemy stays where it is, at the player's height (it never leaves the ground here)
        this.targetPos = new Vec3(targetPos.x, anchor.y, targetPos.z);
    }

    /** Where the player ends up: past the enemy, on the far side. */
    public Vec3 behindPoint() {
        return targetPos.add(forward.scale(PAST));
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
        return forward.scale(-0.04).add(0.0, -0.1, 0.0); // falls where it stands
    }

    // ------------------------------------------------------------------ effects

    @Override
    public List<ScreenFx> screenFx(float t) {
        List<ScreenFx> fx = new ArrayList<>();
        float streak = FinisherTimeline.fxProgress(t, THROUGH - 1, 6);
        if (streak >= 0.0F) {
            fx.add(ScreenFx.slash(streak, -12.0F, 0xFFFFFF));
        }
        if (t >= THROUGH - 3 && t < ARRIVED) {
            fx.add(ScreenFx.speedLines(1.0F - Cinema.progress(t, THROUGH, ARRIVED), 0xFFFFFF));
        }
        float open = FinisherTimeline.fxProgress(t, SHEATHE, 8);
        if (open >= 0.0F) {
            fx.add(ScreenFx.slash(open, -12.0F, 0xE8E4DA));
            fx.add(ScreenFx.burst(open, 0xC81E1E));
        }
        return fx;
    }

    @Override
    public int flash(float t) {
        if (t >= THROUGH && t < THROUGH + 1) {
            return FLASH_WHITE;
        }
        if (t >= SHEATHE && t < SHEATHE + 1) {
            return FLASH_WHITE;
        }
        return t >= SHEATHE + 1 && t < SHEATHE + 2.5F ? FLASH_INVERT : FLASH_NONE;
    }

    @Override
    public int tint(float t) {
        // the long wait goes cold and grey
        if (t < BEHIND || t >= SHEATHE) {
            return 0;
        }
        float k = Cinema.progress(t, BEHIND, BEHIND + 6);
        return Math.round(70 * k) << 24 | 0x202830;
    }

    // ------------------------------------------------------------------ the enemy

    @Override
    public Pose target(float t) {
        float facing = Mth.wrapDegrees(forwardYaw + 180.0F); // toward where the player was
        float yaw = facing;
        if (t >= ARRIVED && t < SHEATHE) {
            // it doesn't find anyone: a look to one side, then the other
            float s = Cinema.progress(t, ARRIVED, SHEATHE);
            yaw = facing + 55.0F * Mth.sin(s * (float) Math.PI * 2.0F);
        }
        return new Pose(targetPos, yaw, yaw, 0.0F);
    }

    @Override
    public float targetLean(float t) {
        if (t < SHEATHE) {
            return 0.0F;
        }
        // Folds over the cut, stands there for a breath, then goes down on its face.
        return 18.0F * Cinema.easeOut(Cinema.progress(t, SHEATHE, SHEATHE + 3)) + 70.0F * Cinema.easeIn(Cinema.progress(t, WIDE, WIDE + 11));
    }

    // ------------------------------------------------------------------ the player

    @Override
    public Pose attacker(float t) {
        float s = Cinema.easeOut(Cinema.progress(t, DRAW + 2, ARRIVED));
        Vec3 pos = Cinema.lerp(anchor, behindPoint(), s);
        float pitch = t < SHEATHE_START ? 5.0F : 15.0F; // looks down at the sheath
        return new Pose(pos, forwardYaw, forwardYaw, pitch);
    }

    // ------------------------------------------------------------------ camera

    @Override
    public CameraShot camera(float t, double targetEye) {
        Vec3 behind = behindPoint();
        if (t < BEHIND) {
            // 1: from the side, tracking the player through the enemy
            float s = Cinema.ease(Cinema.progress(t, 0, ARRIVED));
            Vec3 runner = Cinema.lerp(anchor, behind, s);
            Vec3 middle = Cinema.lerp(runner, targetPos, 0.5);
            Vec3 pos = middle.add(right.scale(4.8)).add(0.0, 1.6, 0.0);
            CameraShot shot = Cinema.frame(pos, middle.add(0.0, 1.1, 0.0), 60.0F, 1, 0.0F, 0.0F);
            shot = Cinema.shake(shot, t, THROUGH, 3.0F, 5.0F);
            return Cinema.handheld(shot, t, 0.2F);
        }
        if (t < CLOSE) {
            // 2: over the player's shoulder, looking back at the enemy searching for them
            float s = Cinema.ease(Cinema.progress(t, BEHIND, CLOSE));
            Vec3 pos = behind.add(forward.scale(0.9 + 0.3 * s)).add(right.scale(0.7)).add(0.0, 1.75, 0.0);
            CameraShot shot = Cinema.frame(pos, targetPos.add(0.0, targetEye * 0.8, 0.0), 54.0F - 6.0F * s, 2, -0.2F, 0.0F);
            return Cinema.handheld(shot, t, 0.15F);
        }
        if (t < WIDE) {
            // 3: close on the hip: the hand and the sheath
            Vec3 hip = behind.add(0.0, 0.95, 0.0).subtract(right.scale(0.25));
            Vec3 pos = hip.add(forward.scale(0.9)).subtract(right.scale(0.8)).add(0.0, 0.25, 0.0);
            CameraShot shot = Cinema.frame(pos, hip, 38.0F, 3, 0.0F, 0.0F);
            shot = Cinema.shake(shot, t, SHEATHE, 2.5F, 5.0F);
            return Cinema.handheld(shot, t, 0.1F);
        }
        // 4: wide from the side: the enemy falls behind the player's back
        float s = Cinema.ease(Cinema.progress(t, WIDE, END));
        Vec3 middle = Cinema.lerp(behind, targetPos, 0.5);
        Vec3 pos = middle.add(right.scale(Mth.lerp(s, 5.0, 5.8))).add(0.0, 1.3, 0.0);
        return Cinema.handheld(Cinema.frame(pos, middle.add(0.0, 0.9, 0.0), 58.0F, 4, 0.0F, 0.0F), t, 0.2F);
    }
}
