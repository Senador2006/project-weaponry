package com.betterpvp.particle;

import com.betterpvp.registry.ModParticles;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Shapes shared by the legendary weapons' effects (v1.4.0), so each weapon only says what it wants to
 * draw. Every method costs one packet per player nearby.
 */
public final class LegendaryEffects {
    public static final int CRIMSON = 0xD01C24;
    public static final int AMBER = 0xF2921C;
    public static final int THUNDER = 0x7FDFFF;
    public static final int DRAGON = 0xC455F0;
    public static final int ATOMIC = 0x8EE9FF;
    public static final int GOLD = 0xF6D45E;

    /** Just above the floor: enough not to flicker with it. */
    private static final double FLOOR = 0.06;

    /** A plane at {@code at}; the vector's meaning depends on the type (see {@link ModParticles}). */
    public static void plane(ServerLevel level, PlaneParticleOptions plane, Vec3 at, double dx, double dy, double dz) {
        ParticleBurst.of(plane, 0, 0.0, 0.0, 0.0, 1.0).at(at.x, at.y, at.z, dx, dy, dz).send(level);
    }

    /** A ring opening on the ground out to {@code radius}, {@code delay} ticks from now. */
    public static void shockRing(ServerLevel level, Vec3 feet, double radius, int color, int delay) {
        plane(level, PlaneParticleOptions.flat(ModParticles.SHOCK_RING.get(), radius, color), feet.add(0.0, FLOOR, 0.0), delay, 0.0, 0.0);
    }

    /** A flat picture on the ground. */
    public static void onGround(ServerLevel level, ParticleType<PlaneParticleOptions> type, Vec3 feet, double radius) {
        plane(level, PlaneParticleOptions.flat(type, radius, 0xFFFFFF), feet.add(0.0, FLOOR, 0.0), 0.0, 0.0, 0.0);
    }

    /** {@code count} particles in a circle, each leaving outwards at {@code out} and upwards at {@code up} (blocks/tick). */
    public static void circle(ServerLevel level, ParticleOptions particle, Vec3 centre, double radius, int count, double out, double up) {
        ParticleBurst circle = ParticleBurst.of(particle, 0, 0.0, 0.0, 0.0, 1.0);
        double turn = level.getRandom().nextDouble() * Math.PI;
        for (int i = 0; i < count; i++) {
            double a = turn + Math.PI * 2.0 * i / count;
            double x = Math.cos(a);
            double z = Math.sin(a);
            circle.at(centre.x + x * radius, centre.y, centre.z + z * radius, x * out, up, z * out);
        }
        circle.send(level);
    }

    /** {@code count} particles thrown every way from the middle of {@code target}. */
    public static void scatter(ServerLevel level, ParticleOptions particle, Entity target, int count, double speed) {
        RandomSource random = level.getRandom();
        ParticleBurst burst = ParticleBurst.of(particle, 0, 0.0, 0.0, 0.0, speed);
        double half = target.getBbWidth() * 0.4;
        for (int i = 0; i < count; i++) {
            Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.7, random.nextGaussian()).normalize();
            burst.at(target.getX() + way.x * half, target.getY(0.55) + way.y * target.getBbHeight() * 0.3, target.getZ() + way.z * half,
                    way.x, way.y, way.z);
        }
        burst.send(level);
    }

    /** {@code count} particles of a {@code *_stream} type flowing from {@code from}'s body to {@code to}'s. */
    public static void stream(ServerLevel level, ParticleOptions particle, Entity from, Entity to, int count) {
        RandomSource random = level.getRandom();
        ParticleBurst stream = ParticleBurst.of(particle, 0, 0.0, 0.0, 0.0, 1.0);
        Vec3 end = new Vec3(to.getX(), to.getY(0.6), to.getZ());
        for (int i = 0; i < count; i++) {
            double x = from.getX() + (random.nextDouble() - 0.5) * from.getBbWidth();
            double y = from.getY(0.25 + random.nextDouble() * 0.6);
            double z = from.getZ() + (random.nextDouble() - 0.5) * from.getBbWidth();
            stream.at(x, y, z, end.x - x, end.y - y, end.z - z);
        }
        stream.send(level);
    }

    private LegendaryEffects() {}
}
