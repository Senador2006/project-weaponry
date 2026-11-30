package com.betterpvp.network;

import com.betterpvp.BetterPvP;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * Server → client: a Grappling Hook bolt stuck at {@code target}; the client pulls its own
 * player there (player movement is client-side, like the dash).
 */
public record GrapplePayload(Vec3 target) implements CustomPacketPayload {
    public static final Type<GrapplePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "grapple"));

    public static final StreamCodec<ByteBuf, GrapplePayload> STREAM_CODEC =
            Vec3.STREAM_CODEC.map(GrapplePayload::new, GrapplePayload::target);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
