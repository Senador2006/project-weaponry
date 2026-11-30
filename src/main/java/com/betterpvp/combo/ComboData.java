package com.betterpvp.combo;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * Per-player state of every combo. Owned by the server, synced to the owning player
 * (for the HUD and for perks the client predicts: dash-like mace dive, faster heavy charge).
 */
public final class ComboData {
    public enum Phase {
        /** Counting hits (count may be 0). */
        COUNTING,
        /** Perk active until {@code phaseEnd} (or until the charges run out). */
        PERK,
        /** Reload Time: no counting until {@code phaseEnd}. */
        RELOAD
    }

    private static final Phase[] PHASES = Phase.values();
    private static final int N = ComboType.VALUES.length;

    public final int[] count = new int[N];
    public final Phase[] phase = new Phase[N];
    /** Game time the current PERK or RELOAD phase ends. */
    public final long[] phaseEnd = new long[N];
    /** Remaining uses of a charge-based perk. */
    public final int[] charges = new int[N];
    /** Server only: game time of the last counted hit. */
    public final long[] lastHit = new long[N];

    public ComboData() {
        java.util.Arrays.fill(phase, Phase.COUNTING);
    }

    public int count(ComboType type) {
        return count[type.ordinal()];
    }

    public Phase phase(ComboType type) {
        return phase[type.ordinal()];
    }

    public long phaseEnd(ComboType type) {
        return phaseEnd[type.ordinal()];
    }

    public int charges(ComboType type) {
        return charges[type.ordinal()];
    }

    public static final StreamCodec<ByteBuf, ComboData> STREAM_CODEC = StreamCodec.of(
            (buf, data) -> {
                FriendlyByteBuf out = new FriendlyByteBuf(buf);
                for (int i = 0; i < N; i++) {
                    out.writeVarInt(data.count[i]);
                    out.writeByte(data.phase[i].ordinal());
                    out.writeVarLong(data.phaseEnd[i]);
                    out.writeVarInt(data.charges[i]);
                }
            },
            buf -> {
                FriendlyByteBuf in = new FriendlyByteBuf(buf);
                ComboData data = new ComboData();
                for (int i = 0; i < N; i++) {
                    data.count[i] = in.readVarInt();
                    data.phase[i] = PHASES[Math.floorMod(in.readByte(), PHASES.length)];
                    data.phaseEnd[i] = in.readVarLong();
                    data.charges[i] = in.readVarInt();
                }
                return data;
            });
}
