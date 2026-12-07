package com.betterpvp.throwing;

import java.util.Locale;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * A paper on a kunai or shuriken (v1.2.0, Etapa E): the {@code betterpvp:throw_paper} component, its
 * kind and the throws left. Like the {@code blade_coating}: a new paper replaces the old one, and it
 * stays on the item at 0 charges. Only the real projectile carries it (never the Aumentar copies).
 */
public record ThrowPaper(Kind kind, int throwsLeft) {
    public static final Codec<ThrowPaper> CODEC = RecordCodecBuilder.<ThrowPaper>create(i -> i.group(
            Kind.CODEC.fieldOf("kind").forGetter(ThrowPaper::kind),
            Codec.intRange(1, 1000).fieldOf("throws").forGetter(ThrowPaper::throwsLeft)).apply(i, ThrowPaper::new));
    public static final StreamCodec<ByteBuf, ThrowPaper> STREAM_CODEC = StreamCodec.composite(
            Kind.STREAM_CODEC, ThrowPaper::kind, ByteBufCodecs.VAR_INT, ThrowPaper::throwsLeft, ThrowPaper::new);

    public enum Kind implements StringRepresentable {
        /** A small blast: no blocks, no fire. Kunai only. */
        EXPLOSIVE(ChatFormatting.RED),
        /** A small ink cloud. */
        INK(ChatFormatting.DARK_GRAY),
        /** Entangles who it hits, for a moment. */
        WEB(ChatFormatting.WHITE);

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        public static final StreamCodec<ByteBuf, Kind> STREAM_CODEC =
                ByteBufCodecs.VAR_INT.map(i -> values()[Math.floorMod(i, values().length)], Kind::ordinal);

        public final ChatFormatting color;

        Kind(ChatFormatting color) {
            this.color = color;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** "Papel Explosivo"... */
        public Component displayName() {
            return Component.translatable("betterpvp.paper." + getSerializedName());
        }
    }

    /** One throw spent; null when it was the last. */
    public ThrowPaper spend() {
        return throwsLeft <= 1 ? null : new ThrowPaper(kind, throwsLeft - 1);
    }
}
