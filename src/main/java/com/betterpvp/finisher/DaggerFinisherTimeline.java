package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Dagger finisher (v0.3.0, design §1.1): the player melts into the shadows; the enemy looks
 * around and can't find them; the player creeps up behind it, crouched; clamps a hand over its
 * mouth and stabs it in the back three times; the enemy drops on its face and the player vanishes
 * again.
 *
 * <pre>
 * Scene 1  0-30  above the enemy, slowly circling: it looks around (heartbeats); the player is gone
 * Scene 2 30-50  right behind the player's head, crouched: creeping up on the enemy's back
 * Scene 3 50-72  from the side: hand over the mouth (50), stabs at 54, 60 and 66 (kill at 66)
 * Scene 4 72-90  from above: the enemy lies face down; the player vanishes (80)
 * </pre>
 *
 * The enemy turns its back on where the player was (its body faces away from the anchor), so the
 * player comes from behind it.
 */
public final class DaggerFinisherTimeline implements FinisherTimeline {
    public static final int SNEAK = 30;
    public static final int GRAB = 50;
    public static final int STAB_1 = 54;
    public static final int STAB_2 = 60;
    public static final int STAB_3 = 66;
    public static final int KILL = STAB_3;
    public static final int ABOVE = 72;
    public static final int VANISH = 80;
    public static final int END = 90;
    public static final int[] STABS = {STAB_1, STAB_2, STAB_3};

    /** Where the player starts creeping from: this far behind the enemy. */
    private static final double SNEAK_FROM = 3.4;
    /** Where the player stops: right behind the enemy's back. */
    private static final double BEHIND = 0.75;

    private final Vec3 targetPos;
    private final Vec3 forward;
    private final Vec3 right;
    private final float forwardYaw;

    public DaggerFinisherTimeline(Vec3 anchor, float forwardYaw, Vec3 targetPos) {
        this.targetPos = targetPos;
        this.forwardYaw = forwardYaw;
        this.forward = FinisherTimeline.forward(forwardYaw);
        this.right = new Vec3(-forward.z, 0.0, forward.x);
    }

    /** Where the player creeps from (behind the enemy, on the side the player came from). */
    public Vec3 sneakFrom() {
        return targetPos.subtract(forward.scale(SNEAK_FROM));
    }

    /** Where the player stands to grab and stab. */
    public Vec3 behindPoint() {
        return targetPos.subtract(forward.scale(BEHIND));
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

    /** Gone while the enemy looks for them, and gone again at the end. */
    @Override
    public boolean hideAttacker(float t) {
        return t < SNEAK || t >= VANISH;
    }

    @Override
    public boolean attackerCrouching(float t) {
        return t >= SNEAK && t < GRAB;
    }

    /** Falls forward, on its face. */
    @Override
    public Vec3 deathLaunch() {
        return forward.scale(0.22).add(0.0, 0.04, 0.0);
    }

    // ------------------------------------------------------------------ effects

    @Override
    public List<ScreenFx> screenFx(float t) {
        List<ScreenFx> fx = new ArrayList<>();
        for (int stab : STABS) {
            float p = FinisherTimeline.fxProgress(t, stab, 5);
            if (p >= 0.0F) {
                fx.add(ScreenFx.burst(p, stab == STAB_3 ? 0xB01818 : 0x701010));
            }
        }
        return fx;
    }

    /** Dark red pulses on the stabs; a dim violet hush while the player is in the shadows. */
    @Override
    public int tint(float t) {
        float red = 0.0F;
        for (int stab : STABS) {
            red = Math.max(red, pulse(t, stab, stab == STAB_3 ? 8 : 5) * (stab == STAB_3 ? 1.0F : 0.7F));
        }
        if (red > 0.0F) {
            return Math.round(130 * red) << 24 | 0x5A0000;
        }
        if (t < GRAB) {
            return 40 << 24 | 0x140A28; // the world seen from the shadows
        }
        return 0;
    }

    @Override
    public int flash(float t) {
        return t >= STAB_3 && t < STAB_3 + 1.5F ? FLASH_INVERT : FLASH_NONE;
    }

    private static float pulse(float t, int at, int length) {
        return t < at || t > at + length ? 0.0F : 1.0F - (t - at) / length;
    }

    // ------------------------------------------------------------------ the enemy

    /** Where the enemy's head is turned while it looks for the player (degrees, relative). */
    private static float searchYaw(float t) {
        if (t < 7) {
            return -70.0F * Cinema.ease(t / 7.0F);
        }
        if (t < 16) {
            return Mth.lerp(Cinema.ease((t - 7) / 9.0F), -70.0F, 65.0F);
        }
        if (t < 24) {
            return Mth.lerp(Cinema.ease((t - 16) / 8.0F), 65.0F, -20.0F);
        }
        return Mth.lerp(Cinema.ease((t - 24) / 6.0F), -20.0F, 0.0F);
    }

    /** Jerks back with each stab, then sags forward over it. */
    @Override
    public float targetLean(float t) {
        if (t < GRAB || t >= KILL) {
            return 0.0F;
        }
        float lean = -8.0F * Cinema.easeOut(Cinema.progress(t, GRAB, GRAB + 3)); // pulled back by the mouth
        for (int stab : STABS) {
            lean -= 10.0F * pulse(t, stab, 4);
        }
        return lean;
    }

    @Override
    public Pose target(float t) {
        float yaw = forwardYaw; // its back to where the player comes from
        if (t < SNEAK) {
            return new Pose(targetPos, yaw, yaw + searchYaw(t), 4.0F * Mth.sin(t * 0.4F));
        }
        if (t < GRAB) {
            // Calm again, glancing a little to the sides.
            return new Pose(targetPos, yaw, yaw + 12.0F * Mth.sin((t - SNEAK) * 0.18F), 2.0F);
        }
        // Head pulled back by the hand over its mouth.
        return new Pose(targetPos, yaw, yaw, -28.0F);
    }

    // ------------------------------------------------------------------ the player

    @Override
    public Pose attacker(float t) {
        if (t < SNEAK) {
            return new Pose(sneakFrom(), forwardYaw, forwardYaw, 10.0F);
        }
        if (t < GRAB) {
            // Creeping: slow, steady steps, slowing right before the back.
            float s = (float) Cinema.easeOut(Cinema.progress(t, SNEAK, GRAB - 2)) * 0.85F
                    + Cinema.progress(t, SNEAK, GRAB - 2) * 0.15F;
            return new Pose(Cinema.lerp(sneakFrom(), behindPoint(), s), forwardYaw, forwardYaw, 18.0F);
        }
        return new Pose(behindPoint(), forwardYaw, forwardYaw, 12.0F);
    }

    // ------------------------------------------------------------------ camera

    @Override
    public CameraShot camera(float t, double targetEye) {
        if (t < SNEAK) {
            // 1: high above the enemy, slowly circling, looking down on it searching.
            float s = Cinema.progress(t, 0, SNEAK);
            float around = forwardYaw + 150.0F + 70.0F * s;
            Vec3 dir = FinisherTimeline.forward(around);
            Vec3 pos = targetPos.add(dir.scale(2.4)).add(0.0, targetEye + 2.6, 0.0);
            CameraShot shot = Cinema.frame(pos, targetPos.add(0.0, targetEye * 0.75, 0.0), 55.0F, 1, 0.0F, 0.0F);
            return Cinema.handheld(shot, t, 0.4F);
        }
        if (t < GRAB) {
            // 2: over the player's dagger shoulder (crouched), far enough back to see both, closing in.
            Vec3 player = attacker(t).pos();
            Vec3 pos = player.subtract(forward.scale(1.55)).add(right.scale(0.85)).add(0.0, 1.75, 0.0);
            Vec3 aim = targetPos.add(0.0, targetEye * 0.7, 0.0);
            CameraShot shot = Cinema.frame(pos, aim, 58.0F, 2, 0.12F, 0.05F);
            return Cinema.handheld(shot, t, 0.5F);
        }
        if (t < ABOVE) {
            // 3: from the side, both at chest height; jolts on every stab.
            float s = Cinema.ease(Cinema.progress(t, GRAB, ABOVE));
            Vec3 middle = targetPos.subtract(forward.scale(BEHIND * 0.5)).add(0.0, 1.15, 0.0);
            Vec3 pos = middle.add(right.scale(Mth.lerp(s, 2.8, 2.3))).add(0.0, 0.1, 0.0);
            CameraShot shot = Cinema.frame(pos, middle, 50.0F, 3, 0.0F, 0.0F);
            shot = Cinema.rhythmShake(shot, t, STAB_1, STAB_3, STAB_2 - STAB_1, 3.5F);
            return Cinema.handheld(shot, t, 0.25F);
        }
        // 4: straight down from above: the enemy on its face, the player fading out of sight.
        float s = Cinema.ease(Cinema.progress(t, ABOVE, END));
        Vec3 ground = targetPos.add(forward.scale(0.7));
        Vec3 pos = ground.subtract(forward.scale(0.6)).add(0.0, Mth.lerp(s, 4.2, 5.2), 0.0);
        return Cinema.handheld(Cinema.frame(pos, ground, 55.0F, 4, 0.0F, 0.0F), t, 0.2F);
    }
}
