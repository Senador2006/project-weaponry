package com.betterpvp.util;

import java.util.Arrays;

import com.betterpvp.network.ParticleBurstPayload;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A particle shape sent as <b>one packet</b> per player, for effects drawn point by point (rings,
 * arcs, lines, trails). {@code ServerLevel.sendParticles} sends one packet per call to each player
 * nearby, so a ring of 40 points cost 40 packets per player; this costs 1.
 * <p>
 * Each point looks exactly like a {@code sendParticles} call at it with the same arguments:
 * <pre>{@code
 * ParticleBurst ring = ParticleBurst.of(dust, 3, 0.15, 0.05, 0.15, 0.15);
 * for (...) ring.at(x, y, z);
 * ring.send(level);
 * }</pre>
 * With {@code count == 0} use {@link #at(double, double, double, double, double, double)}: one
 * particle per point, moving along that point's direction times {@code speed} (the vanilla count-0
 * mode). Players without the mod's channel get the vanilla packets instead.
 */
public final class ParticleBurst {
    /** Vanilla's {@code sendParticles} range (the client also drops particles farther than this). */
    private static final double RANGE = 32.0;
    /** For the types drawn whatever the particle settings (a beam, a mark on the ground): they are to be seen from afar too. */
    private static final double FAR_RANGE = 96.0;

    private final ParticleOptions particle;
    private final int count;
    private final double xDist;
    private final double yDist;
    private final double zDist;
    private final double speed;
    private final int stride;
    private float[] points = new float[48];
    private int size;
    private double originX;
    private double originY;
    private double originZ;
    private double radiusSqr;

    private ParticleBurst(ParticleOptions particle, int count, double xDist, double yDist, double zDist, double speed) {
        this.particle = particle;
        this.count = Math.max(0, count);
        this.xDist = xDist;
        this.yDist = yDist;
        this.zDist = zDist;
        this.speed = speed;
        this.stride = this.count == 0 ? 6 : 3;
    }

    /** Same arguments as {@code sendParticles}, minus the position: the points are added with {@code at}. */
    public static ParticleBurst of(ParticleOptions particle, int count, double xDist, double yDist, double zDist, double speed) {
        return new ParticleBurst(particle, count, xDist, yDist, zDist, speed);
    }

    /** A point (for {@code count > 0}). */
    public ParticleBurst at(double x, double y, double z) {
        return at(x, y, z, 0.0, 0.0, 0.0);
    }

    /** A point with its own direction (used when {@code count == 0}; ignored otherwise). */
    public ParticleBurst at(double x, double y, double z, double dx, double dy, double dz) {
        if (size == 0) {
            originX = x;
            originY = y;
            originZ = z;
        }
        if (size + stride > ParticleBurstPayload.MAX_FLOATS) {
            return this; // more than any shape needs: drop the rest rather than break the packet
        }
        if (size + stride > points.length) {
            points = Arrays.copyOf(points, Math.min(ParticleBurstPayload.MAX_FLOATS, points.length * 2));
        }
        float ox = (float) (x - originX);
        float oy = (float) (y - originY);
        float oz = (float) (z - originZ);
        points[size++] = ox;
        points[size++] = oy;
        points[size++] = oz;
        if (stride == 6) {
            points[size++] = (float) dx;
            points[size++] = (float) dy;
            points[size++] = (float) dz;
        }
        radiusSqr = Math.max(radiusSqr, ox * ox + oy * oy + oz * oz);
        return this;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    /** Sends the shape to every player in {@code level} close enough to see any of it. */
    public void send(ServerLevel level) {
        if (size == 0 || level.players().isEmpty()) {
            return;
        }
        ParticleBurstPayload payload = new ParticleBurstPayload(particle, originX, originY, originZ, count,
                (float) xDist, (float) yDist, (float) zDist, (float) speed, Arrays.copyOf(points, size));
        double reach = (particle.getType().getOverrideLimiter() ? FAR_RANGE : RANGE) + Math.sqrt(radiusSqr);
        double reachSqr = reach * reach;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(originX, originY, originZ) > reachSqr) {
                continue;
            }
            if (player.connection.hasChannel(payload)) {
                PacketDistributor.sendToPlayer(player, payload);
            } else {
                sendVanilla(level, player);
            }
        }
    }

    /** One vanilla packet per point (each checks its own range), for a client without the mod. */
    private void sendVanilla(ServerLevel level, ServerPlayer player) {
        boolean far = particle.getType().getOverrideLimiter();
        for (int i = 0; i + stride <= size; i += stride) {
            double x = originX + points[i];
            double y = originY + points[i + 1];
            double z = originZ + points[i + 2];
            if (stride == 6) {
                level.sendParticles(player, particle, far, false, x, y, z, 0, points[i + 3], points[i + 4], points[i + 5], speed);
            } else {
                level.sendParticles(player, particle, far, false, x, y, z, count, xDist, yDist, zDist, speed);
            }
        }
    }
}
