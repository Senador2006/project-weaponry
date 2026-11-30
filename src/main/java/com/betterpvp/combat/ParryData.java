package com.betterpvp.combat;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * A player's parry state. Owned by the server, synced to the owning player (HUD and the client
 * knowing when it may parry again).
 */
public final class ParryData {
    /** Game time the open parry window closes (exclusive); 0 = no window open. */
    public long windowEnd;
    /** Game time the Reload Time ends. */
    public long cooldownEnd;
    /** Length of the current Reload Time, for the HUD bar. */
    public int cooldownTotal;
    /** Server only: whether the open window already parried a hit. */
    public boolean parried;
    /** Server only: Riposte — the frozen attacker's entity id (-1 = none) and until when it can be riposted. */
    public int riposteTarget = -1;
    public long riposteUntil;
    /** Server only: tick of a normal attack that is a riposte, until it lands. */
    public long ripostePendingTick = -1L;
    public boolean isWindowOpen(long now) {
        return now < windowEnd;
    }

    public boolean isReloading(long now) {
        return now < cooldownEnd;
    }

    public static final StreamCodec<ByteBuf, ParryData> STREAM_CODEC = StreamCodec.of(
            (buf, data) -> {
                FriendlyByteBuf out = new FriendlyByteBuf(buf);
                out.writeVarLong(data.windowEnd);
                out.writeVarLong(data.cooldownEnd);
                out.writeVarInt(data.cooldownTotal);
            },
            buf -> {
                FriendlyByteBuf in = new FriendlyByteBuf(buf);
                ParryData data = new ParryData();
                data.windowEnd = in.readVarLong();
                data.cooldownEnd = in.readVarLong();
                data.cooldownTotal = in.readVarInt();
                return data;
            });
}
