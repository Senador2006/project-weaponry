package com.betterpvp.network;

import com.betterpvp.BetterPvP;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client → server: dual wielding, this left click hits {@code entityId} with the off-hand sword. */
public record OffhandAttackPayload(int entityId) implements CustomPacketPayload {
    public static final Type<OffhandAttackPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "offhand_attack"));

    public static final StreamCodec<ByteBuf, OffhandAttackPayload> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(OffhandAttackPayload::new, OffhandAttackPayload::entityId);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
