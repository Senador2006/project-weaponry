package com.betterpvp.throwing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The {@code betterpvp:charges} component (v1.2.0, Etapa B): how many throws a kunai or shuriken
 * has left, out of its maximum. The vanilla count stays at 1, so the item never leaves the slot at 0.
 */
public record Charges(int current, int max) {
    public static final Codec<Charges> CODEC = RecordCodecBuilder.<Charges>create(i -> i.group(
            Codec.intRange(0, 1000).fieldOf("current").forGetter(Charges::current),
            Codec.intRange(1, 1000).fieldOf("max").forGetter(Charges::max)).apply(i, Charges::new));
    public static final StreamCodec<ByteBuf, Charges> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Charges::current, ByteBufCodecs.VAR_INT, Charges::max, Charges::new);

    public Charges {
        max = Math.max(1, max);
        current = Math.max(0, Math.min(current, max));
    }

    public static Charges full(int max) {
        return new Charges(max, max);
    }

    public boolean isEmpty() {
        return current <= 0;
    }

    public boolean isFull() {
        return current >= max;
    }

    public Charges spend() {
        return new Charges(current - 1, max);
    }

    public Charges refill() {
        return new Charges(current + 1, max);
    }

    /** The same charges against a new maximum (the server config changed). */
    public Charges withMax(int newMax) {
        return new Charges(Math.min(current, newMax), newMax);
    }
}
