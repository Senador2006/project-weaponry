package com.betterpvp.finisher;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import com.betterpvp.finisher.FinisherTimeline.CameraShot;

/**
 * Camera language shared by all finisher cutscenes: eased moves, framing on the thirds, a subtle
 * handheld drift, rotational impact shakes and dutch angles. Everything is a pure function of
 * the script time, so the camera is smooth at any frame rate and the same on every client.
 */
public final class Cinema {
    /** Screen aspect used to turn a horizontal screen offset into an angle (FOV is vertical). */
    private static final float ASPECT = 16.0F / 9.0F;

    // ------------------------------------------------------------------ easing

    /** 0..1 progress of {@code t} between {@code start} and {@code end}. */
    public static float progress(float t, float start, float end) {
        return Mth.clamp((t - start) / (end - start), 0.0F, 1.0F);
    }

    /** Smooth start and stop (smootherstep). */
    public static float ease(float s) {
        s = Mth.clamp(s, 0.0F, 1.0F);
        return s * s * s * (s * (s * 6.0F - 15.0F) + 10.0F);
    }

    /** Fast start, soft landing. */
    public static float easeOut(float s) {
        s = 1.0F - Mth.clamp(s, 0.0F, 1.0F);
        return 1.0F - s * s * s;
    }

    /** Soft start, accelerating. */
    public static float easeIn(float s) {
        s = Mth.clamp(s, 0.0F, 1.0F);
        return s * s * s;
    }

    public static Vec3 lerp(Vec3 a, Vec3 b, double s) {
        return a.add(b.subtract(a).scale(s));
    }

    // ------------------------------------------------------------------ framing

    /**
     * Looks from {@code from} at {@code subject}, placing the subject at screen position
     * ({@code sx}, {@code sy}) — fractions of the half screen, so ±0.33 is about the thirds
     * (positive x = right, positive y = up).
     */
    public static CameraShot frame(Vec3 from, Vec3 subject, float fov, int scene, float sx, float sy) {
        CameraShot look = FinisherTimeline.look(from, subject, fov, scene);
        double tanHalf = Math.tan(Math.toRadians(fov / 2.0));
        float yaw = look.yaw() - (float) Math.toDegrees(Math.atan(sx * tanHalf * ASPECT));
        float pitch = look.pitch() + (float) Math.toDegrees(Math.atan(sy * tanHalf));
        return new CameraShot(from, yaw, pitch, fov, scene, 0.0F, subject);
    }

    // ------------------------------------------------------------------ life

    private static float noise(float t, float seed) {
        return 0.6F * Mth.sin(t * 0.13F + seed) + 0.3F * Mth.sin(t * 0.29F + seed * 1.7F) + 0.1F * Mth.sin(t * 0.71F + seed * 2.3F);
    }

    /** A slow, organic drift as if the camera were held by hand; {@code amount} in degrees. */
    public static CameraShot handheld(CameraShot shot, float t, float amount) {
        return shot.rotated(noise(t, 1.0F) * amount, noise(t, 4.0F) * amount * 0.7F, noise(t, 7.0F) * amount * 0.5F);
    }

    /** A rotational impact shake from {@code start}, dying out over {@code duration} ticks. */
    public static CameraShot shake(CameraShot shot, float t, float start, float strength, float duration) {
        if (t < start || t > start + duration) {
            return shot;
        }
        float k = 1.0F - (t - start) / duration;
        k *= k;
        return shot.rotated(Mth.sin(t * 5.1F) * strength * k, Mth.cos(t * 6.7F) * strength * k * 0.8F,
                Mth.sin(t * 4.3F) * strength * k * 0.6F);
    }

    /** Shakes on every hit of a rhythm (barrages): hits at {@code first}, then every {@code every} ticks. */
    public static CameraShot rhythmShake(CameraShot shot, float t, int first, int last, int every, float strength) {
        if (t < first || t >= last + every) {
            return shot;
        }
        float lastHit = first + (float) Math.floor((t - first) / every) * every;
        return shake(shot, t, lastHit, strength, every);
    }

    /** Tilts the horizon (dutch angle) by {@code roll} degrees. */
    public static CameraShot dutch(CameraShot shot, float roll) {
        return shot.rotated(0.0F, 0.0F, roll);
    }

    private Cinema() {}
}
