package com.betterpvp.network;

import com.betterpvp.BetterPvP;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server → client: a step of the Horse Gambler's race (v1.3.3), for one player in it.
 *
 * @param phase    {@link #PICK} (the gambler picks the winning and the last horse), {@link #WAIT} (the
 *                 gambler waits for the bets), {@link #BET} (a player around bets), {@link #RUN} (the race
 *                 runs), {@link #CLOSE} (it is over or called off)
 * @param deadline game time the phase ends
 * @param order    with {@link #RUN}: the horses from the first to arrive to the last (4 of 0-3)
 * @param pick     the horse this player picked (-1 = none: the gambler)
 * @param outcome  with {@link #RUN}: {@link #RIDER}, {@link #LOSER} or {@link #LAST}
 * @param gambler  the name of who started it
 */
public record HorseRacePayload(int phase, int raceId, long deadline, int[] order, int pick, int outcome, String gambler)
        implements CustomPacketPayload {
    public static final int PICK = 0;
    public static final int WAIT = 1;
    public static final int BET = 2;
    public static final int RUN = 3;
    public static final int CLOSE = 4;

    public static final int RIDER = 0;
    public static final int LOSER = 1;
    public static final int LAST = 2;

    public static final Type<HorseRacePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "horse_race"));

    public static final StreamCodec<ByteBuf, HorseRacePayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                FriendlyByteBuf out = new FriendlyByteBuf(buf);
                out.writeVarInt(p.phase());
                out.writeVarInt(p.raceId());
                out.writeVarLong(p.deadline());
                out.writeVarIntArray(p.order());
                out.writeVarInt(p.pick() + 1);
                out.writeVarInt(p.outcome());
                out.writeUtf(p.gambler(), 64);
            },
            buf -> {
                FriendlyByteBuf in = new FriendlyByteBuf(buf);
                return new HorseRacePayload(in.readVarInt(), in.readVarInt(), in.readVarLong(), in.readVarIntArray(4),
                        in.readVarInt() - 1, in.readVarInt(), in.readUtf(64));
            });

    public static HorseRacePayload close(int raceId) {
        return new HorseRacePayload(CLOSE, raceId, 0L, new int[0], -1, RIDER, "");
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
