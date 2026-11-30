package com.betterpvp.network;

import com.betterpvp.BetterPvP;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server → client: a parry landed; play the hitstop + impact frame (sent to the parrying player and a parried player). */
public record ParryHitPayload(int attackerId) implements CustomPacketPayload {
    public static final Type<ParryHitPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "parry_hit"));

    public static final StreamCodec<ByteBuf, ParryHitPayload> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(ParryHitPayload::new, ParryHitPayload::attackerId);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
