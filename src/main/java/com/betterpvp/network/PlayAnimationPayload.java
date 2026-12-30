package com.betterpvp.network;

import java.util.Optional;

import com.betterpvp.BetterPvP;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server → client: play (or stop, when empty) a Player Animation Library animation on a player,
 * so everyone nearby sees it. The acting player animates locally and isn't sent this.
 */
public record PlayAnimationPayload(int entityId, Optional<Identifier> animation) implements CustomPacketPayload {
    public static final Type<PlayAnimationPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "play_animation"));

    public static final StreamCodec<ByteBuf, PlayAnimationPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PlayAnimationPayload::entityId,
            Identifier.STREAM_CODEC.apply(ByteBufCodecs::optional), PlayAnimationPayload::animation,
            PlayAnimationPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
