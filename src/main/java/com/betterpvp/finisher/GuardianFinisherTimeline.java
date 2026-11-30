package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Guardião finisher (sword + shield), "Contragolpe": the enemy throws one last attack into the
 * raised shield, the player smashes the shield into its face and runs it through with the sword.
 *
 * <pre>
 * Scene 1  0-20  over the shield shoulder: the enemy lunges (6) and its blow hits the shield (14):
 *                sparks, white flash, the enemy staggers back
 * Scene 2 20-34  side profile: the shield bash to the face (26), the enemy's head snaps back
 * Scene 3 34-52  low, behind the enemy: the riposte (38) goes through (kill at 40)
 * Scene 4 52-74  high wide shot: the enemy falls on its back, the player lowers the shield
 * </pre>
 */
public final class GuardianFinisherTimeline implements FinisherTimeline {
    public static final int LUNGE = 6;
    public static final int BLOCK = 14;
    public static final int SIDE = 20;
    public static final int BASH = 26;
    public static final int LOW = 34;
    public static final int RIPOSTE = 38;
    public static final int KILL = 40;
    public static final int WIDE = 52;
    public static final int END = 74;

    private static final double TARGET_AT = 2.4;
    /** How close the enemy's lunge gets (its blow lands on the shield). */
    private static final double LUNGE_TO = 1.55;
    private static final double RECOIL_TO = 2.0;
    private static final double BASHED_TO = 2.6;
    /** Where the player stands for each beat. */
    private static final double BRACED = -0.15;
    private static final double BASH_AT = 1.1;
    private static final double RIPOSTE_AT = BASHED_TO - 1.0;

    private final Vec3 anchor;
    private final Vec3 forward;
    private final Vec3 right;
    private final float forwardYaw;

    public GuardianFinisherTimeline(Vec3 anchor, float forwardYaw) {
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

    /** One white frame when the blow hits the shield. */
    @Override
    public int flash(float t) {
        return t >= BLOCK && t < BLOCK + 1 ? FLASH_WHITE : FLASH_NONE;
    }

    @Override
    public List<ScreenFx> screenFx(float t) {
        List<ScreenFx> fx = new ArrayList<>();
        float block = FinisherTimeline.fxProgress(t, BLOCK, 6);
        if (block >= 0.0F) {
            fx.add(ScreenFx.burst(block, 0xCFE6FF));
        }
        float bash = FinisherTimeline.fxProgress(t, BASH, 6);
        if (bash >= 0.0F) {
            fx.add(ScreenFx.burst(bash, 0xFFFFFF));
        }
        float through = FinisherTimeline.fxProgress(t, RIPOSTE, 9);
        if (through >= 0.0F) {
            fx.add(ScreenFx.slash(through, -18.0F, 0xC81E1E));
        }
        return fx;
    }

    /** A dark red pulse as the blade goes through. */
    @Override
    public int tint(float t) {
        float k = t < RIPOSTE || t > RIPOSTE + 7 ? 0.0F : 1.0F - (t - RIPOSTE) / 7.0F;
        return k <= 0.0F ? 0 : Math.round(110 * k) << 24 | 0x5A0000;
    }

    /**
     * The enemy's body: leaning into its lunge, rocked back by the block, the head snapped back by
     * the bash, folding over the blade, then falling flat on its back (held while it dies).
     */
    @Override
    public float targetLean(float t) {
        if (t < LUNGE) {
            return 0.0F;
        }
        if (t < BLOCK) {
            return 16.0F * Cinema.ease(Cinema.progress(t, LUNGE, BLOCK));
        }
        if (t < BASH) {
            return Mth.lerp(Cinema.easeOut(Cinema.progress(t, BLOCK, BLOCK + 5)), 16.0F, -8.0F);
        }
        if (t < RIPOSTE) {
            float snap = Cinema.easeOut(Cinema.progress(t, BASH, BASH + 3));
            float recover = Cinema.ease(Cinema.progress(t, BASH + 4, RIPOSTE));
            return Mth.lerp(recover, Mth.lerp(snap, -8.0F, -30.0F), -12.0F);
        }
        if (t < WIDE) {
            return 18.0F * Cinema.easeOut(Cinema.progress(t, RIPOSTE, RIPOSTE + 3));
        }
        // Topples back fast: the body is removed 20 ticks after the kill (tick 60).
        return Mth.lerp(Cinema.easeIn(Cinema.progress(t, WIDE, WIDE + 6)), 18.0F, -88.0F);
    }

    // ------------------------------------------------------------------ actors

    private double enemyFwd(float t) {
        if (t < LUNGE) {
            return TARGET_AT;
        }
        if (t < BLOCK) {
            return Mth.lerp(Cinema.easeIn(Cinema.progress(t, LUNGE, BLOCK)), TARGET_AT, LUNGE_TO);
        }
        if (t < BASH) {
            return Mth.lerp(Cinema.easeOut(Cinema.progress(t, BLOCK, BLOCK + 6)), LUNGE_TO, RECOIL_TO);
        }
        return Mth.lerp(Cinema.easeOut(Cinema.progress(t, BASH, BASH + 5)), RECOIL_TO, BASHED_TO);
    }

    @Override
    public Pose attacker(float t) {
        double fwd;
        if (t < BLOCK) {
            fwd = 0.0;
        } else if (t < BASH - 3) {
            fwd = Mth.lerp(Cinema.easeOut(Cinema.progress(t, BLOCK, BLOCK + 3)), 0.0, BRACED); // pushed back by the blow
        } else if (t < RIPOSTE - 3) {
            fwd = Mth.lerp(Cinema.easeOut(Cinema.progress(t, BASH - 3, BASH)), BRACED, BASH_AT); // steps into the bash
        } else {
            fwd = Mth.lerp(Cinema.easeOut(Cinema.progress(t, RIPOSTE - 3, RIPOSTE)), BASH_AT, RIPOSTE_AT); // lunges through
        }
        return new Pose(at(fwd, 0.0, 0.0), forwardYaw, forwardYaw, t >= RIPOSTE ? 6.0F : 0.0F);
    }

    @Override
    public Pose target(float t) {
        float yaw = Mth.wrapDegrees(forwardYaw + 180.0F);
        float pitch = t >= BASH && t < RIPOSTE ? -25.0F : 0.0F; // head thrown back by the bash
        return new Pose(at(enemyFwd(t), 0.0, 0.0), yaw, yaw, pitch);
    }

    @Override
    public Vec3 deathLaunch() {
        return null; // the script lays it down
    }

    // ------------------------------------------------------------------ camera

    @Override
    public CameraShot camera(float t, double targetEye) {
        Vec3 enemy = at(enemyFwd(t), 0.0, 0.0);
        if (t < SIDE) {
            // 1: low over the shield shoulder (left), the enemy charging straight at the lens.
            float s = Cinema.ease(Cinema.progress(t, 0, SIDE));
            Vec3 pos = at(-1.5 + 0.3 * s, -0.75, 1.55);
            CameraShot shot = Cinema.frame(pos, enemy.add(0.0, targetEye * 0.8, 0.0), 58.0F, 1, 0.12F, 0.05F);
            return Cinema.handheld(Cinema.shake(shot, t, BLOCK, 7.0F, 6.0F), t, 0.35F);
        }
        if (t < LOW) {
            // 2: side profile at head height: the shield bash.
            float s = Cinema.ease(Cinema.progress(t, SIDE, LOW));
            Vec3 middle = at(Mth.lerp(s, 1.2, 1.6), 0.0, 1.35);
            Vec3 pos = middle.add(right.scale(Mth.lerp(s, 3.0, 2.4)));
            CameraShot shot = Cinema.frame(pos, middle, 50.0F, 2, 0.0F, 0.0F);
            return Cinema.handheld(Cinema.shake(shot, t, BASH, 6.0F, 6.0F), t, 0.25F);
        }
        if (t < WIDE) {
            // 3: low behind the enemy, looking at the player's face over its shoulder: the blade
            // comes out of its back toward the lens.
            float s = Cinema.ease(Cinema.progress(t, LOW, WIDE));
            Vec3 aim = at(RIPOSTE_AT, 0.0, 1.45);
            Vec3 pos = at(BASHED_TO + 1.5 - 0.2 * s, 0.7, 0.9);
            CameraShot shot = Cinema.frame(pos, aim, 52.0F - 6.0F * s, 3, -0.1F, 0.05F);
            return Cinema.handheld(Cinema.shake(shot, t, RIPOSTE, 5.0F, 7.0F), t, 0.25F);
        }
        // 4: high and wide: the enemy goes down flat on its back.
        float s = Cinema.ease(Cinema.progress(t, WIDE, END));
        Vec3 aim = at((RIPOSTE_AT + BASHED_TO) / 2.0 + 0.5, 0.0, 0.5);
        Vec3 pos = aim.add(right.scale(-3.2 - 0.6 * s)).add(forward.scale(-1.2)).add(0.0, 3.0 + 0.6 * s, 0.0);
        return Cinema.handheld(Cinema.frame(pos, aim, 60.0F, 4, 0.0F, 0.0F), t, 0.2F);
    }
}
