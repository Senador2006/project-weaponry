package com.betterpvp.network;

import com.betterpvp.BetterPvP;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Server → client: a finisher cutscene starts ({@code start = true}) or ends.
 * Sent to the attacker, the target (if a player) and everyone tracking them.
 */
public record FinisherPayload(boolean start, int finisherType, int attackerId, int targetId, Vec3 anchor, float yaw, long startTime,
                              Vec3 targetPos, @Nullable Vec3 propOrigin)
        implements CustomPacketPayload {

    public static final Type<FinisherPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "finisher"));

    public static final StreamCodec<ByteBuf, FinisherPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                FriendlyByteBuf out = new FriendlyByteBuf(buf);
                out.writeBoolean(p.start());
                out.writeVarInt(p.finisherType());
                out.writeVarInt(p.attackerId());
                out.writeVarInt(p.targetId());
                out.writeDouble(p.anchor().x);
                out.writeDouble(p.anchor().y);
                out.writeDouble(p.anchor().z);
                out.writeFloat(p.yaw());
                out.writeVarLong(p.startTime());
                out.writeDouble(p.targetPos().x);
                out.writeDouble(p.targetPos().y);
                out.writeDouble(p.targetPos().z);
                out.writeBoolean(p.propOrigin() != null);
                if (p.propOrigin() != null) {
                    out.writeDouble(p.propOrigin().x);
                    out.writeDouble(p.propOrigin().y);
                    out.writeDouble(p.propOrigin().z);
                }
            },
            buf -> {
                FriendlyByteBuf in = new FriendlyByteBuf(buf);
                boolean start = in.readBoolean();
                int type = in.readVarInt();
                int attacker = in.readVarInt();
                int target = in.readVarInt();
                Vec3 anchor = new Vec3(in.readDouble(), in.readDouble(), in.readDouble());
                float yaw = in.readFloat();
                long startTime = in.readVarLong();
                Vec3 targetPos = new Vec3(in.readDouble(), in.readDouble(), in.readDouble());
                Vec3 origin = in.readBoolean() ? new Vec3(in.readDouble(), in.readDouble(), in.readDouble()) : null;
                return new FinisherPayload(start, type, attacker, target, anchor, yaw, startTime, targetPos, origin);
            });

    public static FinisherPayload end(int attackerId, int targetId) {
        return new FinisherPayload(false, 0, attackerId, targetId, Vec3.ZERO, 0.0F, 0L, Vec3.ZERO, null);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
