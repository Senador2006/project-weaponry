package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Mace finisher started by the mace chain: the chained mace flies into the enemy's face in slow
 * motion (only the enemy and the mace on screen), the enemy falls flat on its back, and from
 * afar the player whips the mace up on its chain in a high arc and brings it crashing down as
 * fast and hard as possible, crushing the enemy into the ground (impact frame + shake).
 *
 * <pre>
 * Scene 1  0-24  near the enemy's face, the mace coming at it from the depth in slow motion (hit at 24)
 * Scene 2 24-42  low side shot: the enemy falls backward (down at 36); the chain pulls the mace back
 * Scene 3 42-54  wide side shot: from where they threw, the player whips the mace up on its chain,
 *                high over their head, and it starts to fall
 * Scene 4 54-78  low by the fallen enemy: the mace crashes down (kill at 56): white frame,
 *                inverted frames, shake; the enemy is pressed into the ground
 * </pre>
 */
public final class MaceChainFinisherTimeline implements FinisherTimeline {
    public static final int HIT = 24;
    public static final int RETRACTED = 34;
    public static final int GROUND = 36;
    public static final int RAISE = 42;
    public static final int APEX = 51;
    public static final int SLAM = 51;
    public static final int CRASH_SHOT = 54;
    public static final int IMPACT = 56;
    public static final int KILL = 56;
    /** Late enough that the dead body is gone before the cutscene lets go of its pose. */
    public static final int END = 78;

    /** Lying flat on its back. */
    private static final float FALLEN = -86.0F;
    private static final double KNOCKED_BACK = 0.6;
    /** How high the whipped mace goes, above the ground at the player. */
    private static final double WHIP_HEIGHT = 9.0;
    /** How deep the slam presses the fallen enemy into the ground. */
    private static final float CRUSH = 0.3F;

    private final Vec3 anchor;
    private final Vec3 targetPos;
    private final Vec3 forward;
    private final Vec3 right;
    private final float forwardYaw;
    private final Vec3 throwFrom;

    public MaceChainFinisherTimeline(Vec3 anchor, float forwardYaw, Vec3 targetPos) {
        this.anchor = anchor;
        this.targetPos = targetPos;
        this.forwardYaw = forwardYaw;
        this.forward = FinisherTimeline.forward(forwardYaw);
        this.right = new Vec3(-forward.z, 0.0, forward.x);
        this.throwFrom = anchor.add(0.0, 1.35, 0.0).add(forward.scale(0.6)).add(right.scale(0.35));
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

    /** Only the enemy and the mace in the first scene. */
    @Override
    public boolean hideAttacker(float t) {
        return t < HIT;
    }

    /** Speed lines as the mace comes down, a burst on the crash. */
    @Override
    public List<ScreenFx> screenFx(float t) {
        List<ScreenFx> fx = new ArrayList<>();
        if (t >= SLAM && t < IMPACT) {
            fx.add(ScreenFx.speedLines(Cinema.progress(t, SLAM - 1, IMPACT), 0xFFFFFF));
        }
        float burst = FinisherTimeline.fxProgress(t, IMPACT, 8);
        if (burst >= 0.0F) {
            fx.add(ScreenFx.burst(burst, 0xFFE2A8));
        }
        return fx;
    }

    @Override
    public int flash(float t) {
        if (t >= IMPACT && t < IMPACT + 1) {
            return FLASH_WHITE;
        }
        return t >= IMPACT + 1 && t < IMPACT + 3.5F ? FLASH_INVERT : FLASH_NONE;
    }

    // ------------------------------------------------------------------ the enemy

    private Vec3 enemyAt(float t) {
        double back = KNOCKED_BACK * Cinema.easeOut(Cinema.progress(t, HIT, GROUND));
        return targetPos.add(forward.scale(back));
    }

    /** Thrown flat on its back by the hit, and kept there (also while dying). */
    @Override
    public float targetLean(float t) {
        if (t < HIT) {
            return 0.0F;
        }
        return FALLEN * Cinema.easeIn(Cinema.progress(t, HIT, GROUND));
    }

    @Override
    public float targetSink(float t) {
        return CRUSH * Cinema.easeOut(Cinema.progress(t, IMPACT, IMPACT + 2));
    }

    /** Where the mace lands: on the fallen enemy's chest. */
    private Vec3 chest() {
        return targetPos.add(forward.scale(KNOCKED_BACK + 0.6)).add(0.0, 0.3, 0.0);
    }

    @Override
    public Pose target(float t) {
        float yaw = Mth.wrapDegrees(forwardYaw + 180.0F);
        float pitch = t < HIT ? 4.0F * Mth.sin(t * 0.3F) : -20.0F;
        return new Pose(enemyAt(t), yaw, yaw, pitch);
    }

    private Vec3 face(double targetEye) {
        return targetPos.add(0.0, targetEye - 0.05, 0.0);
    }

    // ------------------------------------------------------------------ the mace

    /**
     * The mace on its chain: out to the face in slow motion, pulled back to the hand, then whipped
     * up high over the player and brought crashing down on the fallen enemy.
     */
    public Vec3 maceAt(float t) {
        Vec3 face = targetPos.add(0.0, 1.5, 0.0).subtract(forward.scale(0.3));
        if (t < HIT) {
            return Cinema.lerp(throwFrom, face, Cinema.progress(t, 0, HIT));
        }
        if (t < RAISE) {
            return Cinema.lerp(face, throwFrom, Cinema.easeIn(Cinema.progress(t, HIT + 2, RETRACTED)));
        }
        if (t >= IMPACT) {
            return chest();
        }
        // Quadratic arc: hand -> high over the player (control point) -> the enemy's chest. The
        // rise slows to a hang at the top, the fall accelerates as hard as it can.
        double u = t < APEX
                ? 0.5 * Cinema.easeOut(Cinema.progress(t, RAISE, APEX))
                : 0.5 + 0.5 * Math.pow(Cinema.progress(t, APEX, IMPACT), 3.0);
        Vec3 control = anchor.add(forward.scale(-0.5)).add(0.0, WHIP_HEIGHT * 2.0, 0.0);
        Vec3 a = Cinema.lerp(throwFrom, control, u);
        Vec3 b = Cinema.lerp(control, chest(), u);
        return Cinema.lerp(a, b, u);
    }

    @Override
    public List<Prop> props(float t) {
        if (t >= RETRACTED && t < RAISE) {
            return List.of(); // back in the hand between the two throws
        }
        Vec3 dir = t < HIT ? forward : t < RAISE ? forward.scale(-1.0) : maceAt(t + 0.5F).subtract(maceAt(t));
        if (dir.lengthSqr() < 1.0E-6) {
            dir = forward;
        }
        return List.of(new Prop(0, PropKind.MACE_CHAIN, maceAt(t), FinisherTimeline.arrowYaw(dir.normalize()), 0.0F, false));
    }

    // ------------------------------------------------------------------ the player

    @Override
    public Pose attacker(float t) {
        // Stays where they threw from; looks up at the whipped mace, then down at the enemy.
        float pitch = t < RAISE ? 0.0F : t < APEX ? -35.0F * Cinema.ease(Cinema.progress(t, RAISE, APEX)) : 15.0F;
        return new Pose(anchor, forwardYaw, forwardYaw, pitch);
    }

    // ------------------------------------------------------------------ camera

    @Override
    public CameraShot camera(float t, double targetEye) {
        if (t < HIT) {
            // 1: close by the enemy's face, looking back along the chain: the mace grows out of the depth.
            Vec3 face = face(targetEye);
            Vec3 pos = face.subtract(forward.scale(0.75)).add(right.scale(0.55)).add(0.0, 0.05, 0.0);
            Vec3 aim = face.subtract(forward.scale(4.0));
            CameraShot shot = Cinema.frame(pos, aim, 58.0F, 1, 0.22F, 0.0F);
            return Cinema.handheld(shot, t, 0.3F);
        }
        if (t < RAISE) {
            // 2: low side shot: the enemy goes over backward and hits the ground.
            Vec3 middle = targetPos.add(forward.scale(KNOCKED_BACK + 0.6)).add(0.0, 0.6, 0.0);
            Vec3 pos = middle.add(right.scale(-3.4)).add(0.0, 0.1, 0.0);
            CameraShot shot = Cinema.frame(pos, middle, 62.0F, 2, 0.0F, 0.0F);
            shot = Cinema.shake(shot, t, HIT, 3.0F, 5.0F);
            return Cinema.handheld(Cinema.shake(shot, t, GROUND, 2.0F, 5.0F), t, 0.3F);
        }
        if (t < CRASH_SHOT) {
            // 3: wide side shot: the player far left, the enemy lying on the right, the mace whipped
            // up high above them in an arc.
            Vec3 middle = Cinema.lerp(anchor, chest(), 0.5);
            double span = anchor.distanceTo(chest());
            Vec3 pos = middle.add(right.scale(4.0 + span * 0.8)).add(0.0, 1.2, 0.0);
            CameraShot shot = Cinema.frame(pos, middle.add(0.0, 3.2, 0.0), 78.0F, 3, 0.0F, -0.05F);
            return Cinema.handheld(shot, t, 0.4F);
        }
        // 4: from above, looking down at the fallen enemy: the mace screams down past the camera
        // and crushes it into the ground; impact frame, then a heavy shake.
        Vec3 chest = chest();
        Vec3 pos = chest.add(0.0, 4.2, 0.0).add(right.scale(1.1)).subtract(forward.scale(0.4));
        CameraShot shot = Cinema.frame(pos, chest.subtract(0.0, 0.3, 0.0), 70.0F, 4, 0.0F, 0.0F);
        return Cinema.shake(shot, t, IMPACT + 3, 5.5F, 10.0F);
    }
}
