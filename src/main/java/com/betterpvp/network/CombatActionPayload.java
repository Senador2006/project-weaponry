package com.betterpvp.network;

import com.betterpvp.BetterPvP;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client → server: weapon actions without a target (the server picks the target itself). */
public record CombatActionPayload(Action action) implements CustomPacketPayload {
    public enum Action {
        STAB,
        HEAVY_START,
        HEAVY_RELEASE,
        HEAVY_CANCEL,
        MACE_THROW,
        PARRY,
        /** BackSlot: swap the back slot with the main hand. */
        BACK_SWAP,
        /** Scythe: right click uppercut (v0.3.0). */
        UPPERCUT,
        /** Glove: right click Soco Pesado (v0.3.0). */
        HEAVY_PUNCH,
        /** Martelo do Trovão: right click Raio (v0.4.0). */
        THUNDER_STRIKE,
        /** Bolsa de Combate: throw the selected gadget (v1.1.0). */
        BAG_THROW,
        /** Bolsa de Combate: select the next gadget (v1.1.0). */
        BAG_CYCLE,
        /** Katana: right click Corte (v1.2.0). */
        KATANA_SLASH,
        /** Bastão: right click Varredura (v1.2.0). */
        STAFF_SWEEP,
        /** Katana Atômica: right click Corte duplo (v1.2.0). */
        ATOMIC_SLASH,
        /** Trims for the Win: the ability of the full trim set (v1.3.0). */
        TRIM_ABILITY
    }

    public static final Type<CombatActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "combat_action"));

    private static final Action[] ACTIONS = Action.values();

    public static final StreamCodec<ByteBuf, CombatActionPayload> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(
            id -> new CombatActionPayload(ACTIONS[Math.floorMod(id, ACTIONS.length)]),
            payload -> payload.action().ordinal());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
