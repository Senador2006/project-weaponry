package com.betterpvp.finisher;

import java.util.List;

import net.minecraft.world.phys.Vec3;

/**
 * Script of a finisher cutscene, shared by server and client so both place the actors the same
 * way. Times are ticks since the start; positions are relative to the anchor (the attacker's
 * feet at the start) and the forward direction (attacker → target).
 */
public interface FinisherTimeline {
    record Pose(Vec3 pos, float yaw, float headYaw, float pitch) {}

    /** Camera for one moment; a change of {@code scene} is a hard cut (no interpolation). */
    /**
     * @param focus what the shot looks at (or null): the client keeps the camera on this side of
     *              any wall between it and the camera.
     */
    record CameraShot(Vec3 pos, float yaw, float pitch, float fov, int scene, float roll, Vec3 focus) {
        public CameraShot(Vec3 pos, float yaw, float pitch, float fov, int scene) {
            this(pos, yaw, pitch, fov, scene, 0.0F, null);
        }

        public CameraShot(Vec3 pos, float yaw, float pitch, float fov, int scene, float roll) {
            this(pos, yaw, pitch, fov, scene, roll, null);
        }

        public CameraShot withRoll(float roll) {
            return new CameraShot(pos, yaw, pitch, fov, scene, roll, focus);
        }

        public CameraShot withFov(float fov) {
            return new CameraShot(pos, yaw, pitch, fov, scene, roll, focus);
        }

        /** Adds yaw/pitch/roll offsets in degrees. */
        public CameraShot rotated(float dYaw, float dPitch, float dRoll) {
            return new CameraShot(pos, yaw + dYaw, pitch + dPitch, fov, scene, roll + dRoll, focus);
        }
    }

    /** Kinds of client-only scenery entities a cutscene can show (an arrow in flight, a TNT minecart...). */
    enum PropKind { ARROW, TNT_MINECART, TRIDENT, MACE_CHAIN }

    /**
     * One prop at one moment. {@code slot} identifies it across ticks; yaw/pitch are the entity's own
     * rotation (for arrows: Minecraft's arrow convention, see {@link #arrowYaw}).
     */
    record Prop(int slot, PropKind kind, Vec3 pos, float yaw, float pitch, boolean burning) {}

    int FLASH_NONE = 0;
    int FLASH_WHITE = 1;
    int FLASH_INVERT = 2;

    Pose attacker(float t);

    Pose target(float t);

    /** @param targetEye the target's eye height (zombie, player, villager...). */
    CameraShot camera(float t, double targetEye);

    /** Tick the target is killed. */
    int kill();

    /** Tick the cutscene ends and the game camera comes back. */
    int end();

    /** Whether the screen is fully black at {@code t}. */
    boolean isBlack(float t);

    /** Ticks the black screen takes to fade back into the game after the end (0 = hard cut). */
    int fadeOutTicks();

    /** Whether the attacker isn't drawn at {@code t} (the camera is at their eyes). */
    default boolean hideAttacker(float t) {
        return false;
    }

    /** Whether the attacker (a player) is crouched at {@code t}. */
    default boolean attackerCrouching(float t) {
        return false;
    }

    /** Whether the crossbow-sights overlay is shown at {@code t}. */
    default boolean scope(float t) {
        return false;
    }

    /** How far the target's model is sunk into the ground at {@code t} (visual, e.g. kneeling). */
    default float targetSink(float t) {
        return 0.0F;
    }

    /** How far the target's model leans at {@code t}, in degrees (positive = forward; visual). */
    default float targetLean(float t) {
        return 0.0F;
    }

    /** Whether the target isn't drawn at {@code t} (the camera is in its eyes). */
    default boolean hideTarget(float t) {
        return false;
    }

    /** Impact-frame effect at {@code t}: {@link #FLASH_NONE}, {@link #FLASH_WHITE} or {@link #FLASH_INVERT}. */
    default int flash(float t) {
        return FLASH_NONE;
    }

    /** Full-screen color (ARGB) laid over the picture at {@code t}; 0 = none. */
    default int tint(float t) {
        return 0;
    }

    /** Kinds of 2D effects drawn over the whole screen (client overlay). */
    enum FxKind {
        /** A glowing cut across the screen at {@code angle} degrees: drawn in, flares, fades. */
        SLASH,
        /** Anime speed lines streaking in from the edges; {@code progress} = intensity. */
        SPEED_LINES,
        /** Impact: lines bursting outward from the center. */
        BURST
    }

    /**
     * One screen effect at one moment. {@code progress} 0..1 over its life; {@code color} RGB;
     * {@code angle} in degrees for slashes (0 = level, positive = rising to the right).
     */
    record ScreenFx(FxKind kind, float progress, float angle, int color) {
        public static ScreenFx slash(float progress, float angle, int color) {
            return new ScreenFx(FxKind.SLASH, progress, angle, color);
        }

        public static ScreenFx speedLines(float intensity, int color) {
            return new ScreenFx(FxKind.SPEED_LINES, intensity, 0.0F, color);
        }

        public static ScreenFx burst(float progress, int color) {
            return new ScreenFx(FxKind.BURST, progress, 0.0F, color);
        }
    }

    /** Screen effects active at {@code t} (drawn over everything, black screens included). */
    default List<ScreenFx> screenFx(float t) {
        return List.of();
    }

    /** Helper: a one-shot effect's progress, or -1 outside [start, start + duration]. */
    static float fxProgress(float t, float start, float duration) {
        return t < start || t > start + duration ? -1.0F : (t - start) / duration;
    }

    /** Velocity given to the target's body right after the kill (server side), or null. */
    default Vec3 deathLaunch() {
        return null;
    }

    /**
     * Tick the weapon the finisher was started with (a thrown trident) goes back to the attacker
     * on the server, or -1.
     */
    default int itemReturnTick() {
        return -1;
    }

    /** Client-only props visible at {@code t}. */
    default List<Prop> props(float t) {
        return List.of();
    }

    /**
     * @param targetPos  where the target stood when the finisher started (used by the ranged
     *                   finishers, which keep both actors where they are).
     * @param propOrigin where a real object the finisher started from was (the TNT minecart that
     *                   was shot), or null.
     */
    static FinisherTimeline create(FinisherType type, Vec3 anchor, float forwardYaw, Vec3 targetPos, Vec3 propOrigin) {
        return switch (type) {
            case SWORD -> new SwordFinisherTimeline(anchor, forwardYaw);
            case DUAL -> new DualFinisherTimeline(anchor, forwardYaw);
            case AXE -> new AxeFinisherTimeline(anchor, forwardYaw);
            case MACE -> new MaceFinisherTimeline(anchor, forwardYaw);
            case BOW -> new BowFinisherTimeline(anchor, forwardYaw, targetPos);
            case CART -> new CartFinisherTimeline(anchor, forwardYaw, targetPos, propOrigin);
            case TRIDENT -> new TridentFinisherTimeline(anchor, forwardYaw, targetPos);
            case CROSSBOW -> new CrossbowFinisherTimeline(anchor, forwardYaw, targetPos);
            case SPEAR -> new SpearFinisherTimeline(anchor, forwardYaw, targetPos);
            case SWORD_STAB -> new StabFinisherTimeline(anchor, forwardYaw);
            case MACE_CHAIN -> new MaceChainFinisherTimeline(anchor, forwardYaw, targetPos);
            case GUARDIAN -> new GuardianFinisherTimeline(anchor, forwardYaw);
            case BULWARK -> new BulwarkFinisherTimeline(anchor, forwardYaw);
            case DAGGER -> new DaggerFinisherTimeline(anchor, forwardYaw, targetPos);
            case SCYTHE -> new ScytheFinisherTimeline(anchor, forwardYaw, targetPos);
            case GLOVE -> new GloveFinisherTimeline(anchor, forwardYaw, targetPos);
            case KATANA -> new KatanaFinisherTimeline(anchor, forwardYaw, targetPos);
            case STAFF -> new StaffFinisherTimeline(anchor, forwardYaw, targetPos);
        };
    }

    // ------------------------------------------------------------------ helpers for implementations

    static Vec3 forward(float yaw) {
        double rad = Math.toRadians(yaw);
        return new Vec3(-Math.sin(rad), 0.0, Math.cos(rad));
    }

    static float yawOf(Vec3 direction) {
        return (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
    }

    /** Yaw of an arrow flying along {@code direction} (arrows use atan2(x, z), unlike mobs). */
    static float arrowYaw(Vec3 direction) {
        return (float) Math.toDegrees(Math.atan2(direction.x, direction.z));
    }

    static float arrowPitch(Vec3 direction) {
        return (float) Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance()));
    }

    /** Pitch (Minecraft convention, negative = up) for looking from {@code from} at {@code to}. */
    static float pitchTo(Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        return (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
    }

    static CameraShot look(Vec3 from, Vec3 to, float fov, int scene) {
        Vec3 d = to.subtract(from);
        float yaw = yawOf(d);
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
        return new CameraShot(from, yaw, pitch, fov, scene, 0.0F, to);
    }
}
