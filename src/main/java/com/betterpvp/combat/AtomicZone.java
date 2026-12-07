package com.betterpvp.combat;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * The Átomo's circle (v1.2.0, Etapa J), as the owner's synced attachment: where it is, when it
 * started and when it ends (game time). {@link #NONE} when there's no circle.
 */
public record AtomicZone(double x, double y, double z, double radius, long start, long end) {
    public static final AtomicZone NONE = new AtomicZone(0.0, 0.0, 0.0, 0.0, 0L, 0L);

    public static final StreamCodec<ByteBuf, AtomicZone> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, AtomicZone::x,
            ByteBufCodecs.DOUBLE, AtomicZone::y,
            ByteBufCodecs.DOUBLE, AtomicZone::z,
            ByteBufCodecs.DOUBLE, AtomicZone::radius,
            ByteBufCodecs.VAR_LONG, AtomicZone::start,
            ByteBufCodecs.VAR_LONG, AtomicZone::end,
            AtomicZone::new);

    public Vec3 center() {
        return new Vec3(x, y, z);
    }

    public boolean isActive(long now) {
        return end > 0L && now < end;
    }

    /** Horizontal distance from the center (the circle is a cylinder: jumping inside is fine). */
    public double distance(Entity entity) {
        double dx = entity.getX() - x;
        double dz = entity.getZ() - z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    public boolean contains(Entity entity) {
        return distance(entity) <= radius && Math.abs(entity.getY() - y) <= radius + 1.0;
    }
}
