package com.betterpvp.network;

import com.betterpvp.BetterPvP;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client → server: the player used a movement ability. The server validates it. */
public record MovementActionPayload(Action action) implements CustomPacketPayload {
    public enum Action {
        DASH,
        DOUBLE_JUMP,
        SLIDE,
        GRAPPLE_END
    }

    public static final Type<MovementActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "movement_action"));

    private static final Action[] ACTIONS = Action.values();

    public static final StreamCodec<ByteBuf, MovementActionPayload> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(
            id -> new MovementActionPayload(ACTIONS[Math.floorMod(id, ACTIONS.length)]),
            payload -> payload.action().ordinal());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
