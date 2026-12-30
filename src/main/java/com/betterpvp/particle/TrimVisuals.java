package com.betterpvp.particle;

import com.betterpvp.registry.ModParticles;
import com.betterpvp.trim.TrimSymbol;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * What the trim abilities' effects are drawn with (v1.4.0), next to {@link LegendaryEffects}: beams,
 * gusts, circles on the ground, plates of a shield, glowing specks, symbols. Every method costs one
 * packet per player nearby.
 */
public final class TrimVisuals {
    private static final double FLOOR = 0.05;
    private static final int WHITE = 0xFFFFFF;

    // ------------------------------------------------------------------ on the ground

    /** The magic circle opening under {@code feet} and fading out. */
    public static void circle(ServerLevel level, Vec3 feet, double radius, int color) {
        LegendaryEffects.plane(level, PlaneParticleOptions.flat(ModParticles.TRIM_CIRCLE.get(), radius, color), feet.add(0.0, FLOOR, 0.0), 0.0, 0.0, 0.0);
    }

    /** A picture that stays while it is sent again every 8 ticks (the target, the clock). */
    public static void mark(ServerLevel level, ParticleType<PlaneParticleOptions> type, Vec3 feet, double radius, int color) {
        LegendaryEffects.plane(level, PlaneParticleOptions.flat(type, radius, color), feet.add(0.0, FLOOR, 0.0), 0.0, 0.0, 0.0);
    }

    /** The edge of an area, in dashes that point in; they last 16 ticks, fading in and out. */
    public static void perimeter(ServerLevel level, Vec3 centre, double radius, int color) {
        int dashes = Math.clamp((int) Math.round(Math.PI * 2.0 * radius / 1.5), 8, 110);
        double turn = level.getGameTime() * 0.02 / Math.max(1.0, radius * 0.25);
        ParticleBurst edge = ParticleBurst.of(PlaneParticleOptions.flat(ModParticles.TRIM_DASH.get(), 0.42, color), 0, 0.0, 0.0, 0.0, 1.0);
        for (int i = 0; i < dashes; i++) {
            double a = turn + Math.PI * 2.0 * i / dashes;
            edge.at(centre.x + Math.cos(a) * radius, centre.y + 0.08, centre.z + Math.sin(a) * radius, -Math.cos(a), 0.0, -Math.sin(a));
        }
        edge.send(level);
    }

    // ------------------------------------------------------------------ wind

    /** Gusts turning around {@code centre}, flat, out to {@code radius}: 12 ticks, {@code spin} radians a tick, {@code delay} ticks from now. */
    public static void wind(ServerLevel level, Vec3 centre, double radius, int color, double spin, int delay) {
        float tilt = (level.getRandom().nextFloat() - 0.5F) * 14.0F;
        LegendaryEffects.plane(level, new PlaneParticleOptions(ModParticles.TRIM_WIND.get(), level.getRandom().nextFloat() * 360.0F, tilt, 0.0F,
                (float) radius, color), centre, delay, spin, 0.0);
    }

    // ------------------------------------------------------------------ light

    /** A straight beam {@code width} blocks wide from {@code from} to {@code to}, for {@code ticks}. */
    public static void ray(ServerLevel level, Vec3 from, Vec3 to, int color, double width, int ticks) {
        Vec3 way = to.subtract(from);
        if (way.lengthSqr() > 1.0E-4) {
            LegendaryEffects.plane(level, rayOptions(color, width, ticks), from, way.x, way.y, way.z);
        }
    }

    private static PlaneParticleOptions rayOptions(int color, double width, int ticks) {
        return new PlaneParticleOptions(ModParticles.TRIM_RAY.get(), 0.0F, 0.0F, ticks, (float) width, color);
    }

    /** A column of light standing on {@code feet}. */
    public static void beam(ServerLevel level, Vec3 feet, double height, int color, double width, int ticks) {
        ray(level, feet, feet.add(0.0, height, 0.0), color, width, ticks);
    }

    /** A jagged bolt from {@code from} to {@code to}, thinner strands around a thick one, and arcs along it. */
    public static void bolt(ServerLevel level, Vec3 from, Vec3 to, int color) {
        RandomSource random = level.getRandom();
        Vec3 way = to.subtract(from);
        int joints = Math.max(2, (int) (way.length() / 1.1));
        for (int strand = 0; strand < 2; strand++) {
            ParticleBurst line = ParticleBurst.of(rayOptions(color, strand == 0 ? 0.13 : 0.06, strand == 0 ? 7 : 5), 0, 0.0, 0.0, 0.0, 1.0);
            Vec3 last = from;
            for (int i = 1; i <= joints; i++) {
                Vec3 next = from.add(way.scale((double) i / joints));
                if (i < joints) {
                    next = next.add((random.nextDouble() - 0.5) * 0.9, (random.nextDouble() - 0.5) * 0.9, (random.nextDouble() - 0.5) * 0.9);
                }
                line.at(last.x, last.y, last.z, next.x - last.x, next.y - last.y, next.z - last.z);
                last = next;
            }
            line.send(level);
        }
        ParticleBurst arcs = ParticleBurst.of(ModParticles.THUNDER_ARC.get(), 0, 0.0, 0.0, 0.0, 1.0);
        for (int i = 1; i <= joints; i++) {
            Vec3 at = from.add(way.scale((double) i / joints));
            arcs.at(at.x, at.y, at.z, 0.0, 0.0, 0.0);
        }
        arcs.send(level);
    }

    // ------------------------------------------------------------------ specks and fire

    private static ParticleOptions mote(int color, double size) {
        return new PlaneParticleOptions(ModParticles.TRIM_MOTE.get(), 0.0F, 0.0F, 0.0F, (float) size, color);
    }

    /** {@code count} glowing specks around {@code at}, rising. */
    public static void motes(ServerLevel level, Vec3 at, int count, double wide, double high, int color, double size) {
        cloud(level, mote(color, size), at, count, wide, high, 0.03);
    }

    /** Fire of any colour, in a box around {@code at}. */
    public static void flames(ServerLevel level, Vec3 at, int count, double wide, double high, int color, double size) {
        cloud(level, new PlaneParticleOptions(ModParticles.TRIM_FLAME.get(), 0.0F, 0.0F, 0.0F, (float) size, color), at, count, wide, high, 0.015);
    }

    /** {@code count} of {@code particle} in a box around {@code at}, going up at {@code up} or a little faster. */
    public static void cloud(ServerLevel level, ParticleOptions particle, Vec3 at, int count, double wide, double high, double up) {
        RandomSource random = level.getRandom();
        ParticleBurst burst = ParticleBurst.of(particle, 0, 0.0, 0.0, 0.0, 1.0);
        for (int i = 0; i < count; i++) {
            burst.at(at.x + (random.nextDouble() * 2.0 - 1.0) * wide, at.y + (random.nextDouble() * 2.0 - 1.0) * high,
                    at.z + (random.nextDouble() * 2.0 - 1.0) * wide, random.nextGaussian() * 0.008, up * (1.0 + random.nextDouble()), random.nextGaussian() * 0.008);
        }
        burst.send(level);
    }

    /** {@code count} glowing specks thrown every way from {@code target}. */
    public static void burst(ServerLevel level, Entity target, int count, int color, double size, double speed) {
        LegendaryEffects.scatter(level, mote(color, size), target, count, speed);
    }

    /** {@code count} specks in a circle of {@code radius}, drawn in to its middle. */
    public static void gather(ServerLevel level, Vec3 centre, double radius, int count, int color, double size) {
        LegendaryEffects.circle(level, mote(color, size), centre, radius, count, -radius * 0.11, 0.01);
    }

    /** A crown of fire around {@code feet}, opening outwards. */
    public static void fireRing(ServerLevel level, Vec3 feet, double radius, int count, int color, double size) {
        LegendaryEffects.circle(level, new PlaneParticleOptions(ModParticles.TRIM_FLAME.get(), 0.0F, 0.0F, 0.0F, (float) size, color),
                feet.add(0.0, 0.15, 0.0), radius, count, 0.09, 0.02);
    }

    // ------------------------------------------------------------------ pictures in the air

    /** {@code symbol} popping up over {@code entity}'s head. */
    public static void symbol(ServerLevel level, Entity entity, TrimSymbol symbol, int color, double size) {
        symbol(level, new Vec3(entity.getX(), entity.getY() + entity.getBbHeight() + 0.35 + size, entity.getZ()), symbol, color, size);
    }

    public static void symbol(ServerLevel level, Vec3 at, TrimSymbol symbol, int color, double size) {
        LegendaryEffects.plane(level, new PlaneParticleOptions(ModParticles.TRIM_SYMBOL.get(), 0.0F, 0.0F, 0.0F, (float) size, color), at,
                symbol.ordinal(), 0.0, 0.0);
    }

    /** Plates of a shield, to fill with {@code at(x, y, z, the way it faces)} and send: they last {@code ticks}. */
    public static ParticleBurst plates(double size, int color, int ticks) {
        return ParticleBurst.of(new PlaneParticleOptions(ModParticles.TRIM_HEX.get(), 0.0F, 0.0F, ticks, (float) size, color), 0, 0.0, 0.0, 0.0, 1.0);
    }

    /** {@code radius} wide hoop across {@code dir}, opening. */
    public static void hoop(ServerLevel level, Vec3 at, Vec3 dir, double radius, int color, int delay) {
        LegendaryEffects.plane(level, PlaneParticleOptions.across(ModParticles.SHOCK_RING.get(), dir, radius).tinted(color), at, delay, 0.0, 0.0);
    }

    /** The front of a wave {@code wide} blocks across, standing on {@code feet} and rolling along {@code dir} for a few ticks. */
    public static void wave(ServerLevel level, Vec3 feet, Vec3 dir, double wide, double speed) {
        double half = wide / 2.0;
        PlaneParticleOptions front = PlaneParticleOptions.across(ModParticles.TRIM_WAVE.get(), dir, half);
        front = new PlaneParticleOptions(front.type(), front.yaw(), front.pitch() + 14.0F, 0.0F, front.size(), WHITE); // its crest leans ahead
        LegendaryEffects.plane(level, front, feet.add(0.0, half * 0.66, 0.0), dir.x * speed, dir.y * speed, dir.z * speed);
    }

    /** The middle of {@code entity}'s body. */
    public static Vec3 middle(Entity entity) {
        return new Vec3(entity.getX(), entity.getY(0.55), entity.getZ());
    }

    /** {@code color}, {@code share} of the way to white. */
    public static int paler(int color, double share) {
        int r = Mth.floor(Mth.lerp(share, color >> 16 & 255, 255));
        int g = Mth.floor(Mth.lerp(share, color >> 8 & 255, 255));
        int b = Mth.floor(Mth.lerp(share, color & 255, 255));
        return r << 16 | g << 8 | b;
    }

    private TrimVisuals() {}
}
