package com.betterpvp.network;

import com.betterpvp.BetterPvP;

import io.netty.handler.codec.DecoderException;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server → client: one particle shape (a ring, an arc, a line...) in a single packet, instead of one
 * vanilla particle packet per point. Built and sent by {@link com.betterpvp.util.ParticleBurst}.
 * <p>
 * Each point is drawn exactly like a vanilla {@code sendParticles} call at that spot: with
 * {@code count > 0}, {@code count} particles spread by {@code xDist/yDist/zDist} with random speed
 * {@code speed}; with {@code count == 0}, one particle moving along the point's own direction
 * times {@code speed}.
 *
 * @param points per point, its offset from {@code x/y/z} (3 floats), followed by its direction
 *               (3 more) when {@code count == 0}
 */
public record ParticleBurstPayload(ParticleOptions particle, double x, double y, double z, int count,
                                   float xDist, float yDist, float zDist, float speed, float[] points)
        implements CustomPacketPayload {
    public static final Type<ParticleBurstPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "particle_burst"));

    /** Generous for any shape the mod draws (the biggest, the Terremoto's rings, is ~400 floats). */
    public static final int MAX_FLOATS = 6 * 1024;

    public static final StreamCodec<RegistryFriendlyByteBuf, ParticleBurstPayload> STREAM_CODEC =
            StreamCodec.of(ParticleBurstPayload::write, ParticleBurstPayload::read);

    /** Floats per point: offset, plus direction in the count-0 mode. */
    public int stride() {
        return count == 0 ? 6 : 3;
    }

    private static void write(RegistryFriendlyByteBuf buf, ParticleBurstPayload payload) {
        ParticleTypes.STREAM_CODEC.encode(buf, payload.particle);
        buf.writeDouble(payload.x);
        buf.writeDouble(payload.y);
        buf.writeDouble(payload.z);
        buf.writeVarInt(payload.count);
        buf.writeFloat(payload.xDist);
        buf.writeFloat(payload.yDist);
        buf.writeFloat(payload.zDist);
        buf.writeFloat(payload.speed);
        buf.writeVarInt(payload.points.length);
        for (float f : payload.points) {
            buf.writeFloat(f);
        }
    }

    private static ParticleBurstPayload read(RegistryFriendlyByteBuf buf) {
        ParticleOptions particle = ParticleTypes.STREAM_CODEC.decode(buf);
        double x = buf.readDouble();
        double y = buf.readDouble();
        double z = buf.readDouble();
        int count = buf.readVarInt();
        float xDist = buf.readFloat();
        float yDist = buf.readFloat();
        float zDist = buf.readFloat();
        float speed = buf.readFloat();
        int length = buf.readVarInt();
        if (count < 0 || length < 0 || length > MAX_FLOATS) {
            throw new DecoderException("Bad particle burst (count " + count + ", " + length + " floats)");
        }
        float[] points = new float[length];
        for (int i = 0; i < length; i++) {
            points[i] = buf.readFloat();
        }
        return new ParticleBurstPayload(particle, x, y, z, count, xDist, yDist, zDist, speed, points);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
