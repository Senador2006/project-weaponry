package com.betterpvp.network;

import com.betterpvp.BetterPvP;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Client → server: a pick in the Horse Gambler's race (v1.3.3). The gambler sends the winning
 * and the last horse; a player betting sends its horse and {@code last} -1. The server checks it.
 */
public record HorseRacePickPayload(int raceId, int winner, int last) implements CustomPacketPayload {
    public static final Type<HorseRacePickPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "horse_race_pick"));

    public static final StreamCodec<ByteBuf, HorseRacePickPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, HorseRacePickPayload::raceId,
            ByteBufCodecs.INT, HorseRacePickPayload::winner,
            ByteBufCodecs.INT, HorseRacePickPayload::last,
            HorseRacePickPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
