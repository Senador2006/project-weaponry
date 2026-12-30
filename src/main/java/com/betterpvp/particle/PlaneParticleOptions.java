package com.betterpvp.particle;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * A particle lying on a plane of the world instead of facing the camera (v1.4.0): a sweep around its
 * wielder, a ring on the ground, a wave's ring across its path. The sprite's top points along
 * {@code yaw}/{@code pitch} (as an entity looks) and its right to that look's right; {@code roll} (degrees)
 * tilts it around the look. {@code size} is half its side, in blocks; negative mirrors it. {@code color}
 * tints the sprite. Always sent with {@code count 0}: what the vector means is up to each type.
 */
public record PlaneParticleOptions(ParticleType<PlaneParticleOptions> type, float yaw, float pitch, float roll, float size, int color)
        implements ParticleOptions {
    private static final int WHITE = 0xFFFFFF;

    /** Flat on the ground (seen from above). */
    public static PlaneParticleOptions flat(ParticleType<PlaneParticleOptions> type, double size, int color) {
        return new PlaneParticleOptions(type, 0.0F, 0.0F, 0.0F, (float) size, color);
    }

    /**
     * Lying along {@code dir}, its front {@code lift} degrees up and tilted {@code roll} degrees to a side. Something
     * thrown straight ahead needs some lift: whoever throws it would only see its edge.
     */
    public static PlaneParticleOptions along(ParticleType<PlaneParticleOptions> type, Vec3 dir, double lift, double roll, double size) {
        return new PlaneParticleOptions(type, yaw(dir), (float) (pitch(dir) - lift), (float) roll, (float) size, WHITE);
    }

    /** Standing across {@code dir}, like a hoop something flies through. */
    public static PlaneParticleOptions across(ParticleType<PlaneParticleOptions> type, Vec3 dir, double size) {
        return new PlaneParticleOptions(type, yaw(dir), pitch(dir) - 90.0F, 0.0F, (float) size, WHITE);
    }

    /** The same, tinted. */
    public PlaneParticleOptions tinted(int color) {
        return new PlaneParticleOptions(type, yaw, pitch, roll, size, color);
    }

    private static float yaw(Vec3 dir) {
        return (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
    }

    private static float pitch(Vec3 dir) {
        return (float) (Mth.atan2(-dir.y, dir.horizontalDistance()) * Mth.RAD_TO_DEG);
    }

    @Override
    public ParticleType<?> getType() {
        return type;
    }

    /** The registered type (several share these options). */
    public static final class Type extends ParticleType<PlaneParticleOptions> {
        private final MapCodec<PlaneParticleOptions> codec = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.FLOAT.optionalFieldOf("yaw", 0.0F).forGetter(PlaneParticleOptions::yaw),
                Codec.FLOAT.optionalFieldOf("pitch", 0.0F).forGetter(PlaneParticleOptions::pitch),
                Codec.FLOAT.optionalFieldOf("roll", 0.0F).forGetter(PlaneParticleOptions::roll),
                Codec.FLOAT.optionalFieldOf("size", 1.0F).forGetter(PlaneParticleOptions::size),
                Codec.INT.optionalFieldOf("color", WHITE).forGetter(PlaneParticleOptions::color))
                .apply(i, (yaw, pitch, roll, size, color) -> new PlaneParticleOptions(this, yaw, pitch, roll, size, color)));
        private final StreamCodec<RegistryFriendlyByteBuf, PlaneParticleOptions> streamCodec = StreamCodec.composite(
                ByteBufCodecs.FLOAT, PlaneParticleOptions::yaw,
                ByteBufCodecs.FLOAT, PlaneParticleOptions::pitch,
                ByteBufCodecs.FLOAT, PlaneParticleOptions::roll,
                ByteBufCodecs.FLOAT, PlaneParticleOptions::size,
                ByteBufCodecs.INT, PlaneParticleOptions::color,
                (yaw, pitch, roll, size, color) -> new PlaneParticleOptions(this, yaw, pitch, roll, size, color));

        /** {@code whole}: one of these is the effect itself, not a speck of it: shown from afar and with the particles setting on Minimal too. */
        public Type(boolean whole) {
            super(whole);
        }

        @Override
        public MapCodec<PlaneParticleOptions> codec() {
            return codec;
        }

        @Override
        public StreamCodec<? super RegistryFriendlyByteBuf, PlaneParticleOptions> streamCodec() {
            return streamCodec;
        }
    }
}
