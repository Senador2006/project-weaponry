package com.betterpvp.network;

import java.util.List;

import com.betterpvp.BetterPvP;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Server → client: an altar ritual started (v1.4.0). Only for the show.
 *
 * @param maker     the entity id of who does it: the catalyst leaves that hand
 * @param result    the entity id of the item floating over the altar: the weapon already made
 * @param ticks     how long it takes; the change is at {@code AltarCeremony.strikeTick}
 * @param catalyst  what was in the hand
 * @param offerings what was used up
 */
public record AltarCeremonyPayload(BlockPos pos, int maker, int result, int ticks, ItemStack catalyst, List<ItemStack> offerings)
        implements CustomPacketPayload {
    public static final Type<AltarCeremonyPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "altar_ceremony"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AltarCeremonyPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, AltarCeremonyPayload::pos,
            ByteBufCodecs.VAR_INT, AltarCeremonyPayload::maker,
            ByteBufCodecs.VAR_INT, AltarCeremonyPayload::result,
            ByteBufCodecs.VAR_INT, AltarCeremonyPayload::ticks,
            ItemStack.OPTIONAL_STREAM_CODEC, AltarCeremonyPayload::catalyst,
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(64)), AltarCeremonyPayload::offerings,
            AltarCeremonyPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
