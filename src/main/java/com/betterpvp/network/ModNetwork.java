package com.betterpvp.network;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.ServerCombat;
import com.betterpvp.movement.ServerMovement;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = BetterPvP.MODID)
public final class ModNetwork {
    /** Bump when a payload's format changes, so mismatched client/server versions refuse to connect. */
    private static final String PROTOCOL_VERSION = "14";

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToServer(MovementActionPayload.TYPE, MovementActionPayload.STREAM_CODEC, ServerMovement::handleAction);
        registrar.playToServer(CombatActionPayload.TYPE, CombatActionPayload.STREAM_CODEC, ServerCombat::handleAction);
        registrar.playToServer(OffhandAttackPayload.TYPE, OffhandAttackPayload.STREAM_CODEC, ServerCombat::handleOffhandAttack);
        registrar.playToServer(HorseRacePickPayload.TYPE, HorseRacePickPayload.STREAM_CODEC, com.betterpvp.trim.HorseRace::handlePick);
        // Client handler is registered in ClientNetwork (client-only code).
        registrar.playToClient(PlayAnimationPayload.TYPE, PlayAnimationPayload.STREAM_CODEC);
        registrar.playToClient(GrapplePayload.TYPE, GrapplePayload.STREAM_CODEC);
        registrar.playToClient(FinisherPayload.TYPE, FinisherPayload.STREAM_CODEC);
        registrar.playToClient(ParryHitPayload.TYPE, ParryHitPayload.STREAM_CODEC);
        registrar.playToClient(ParticleBurstPayload.TYPE, ParticleBurstPayload.STREAM_CODEC);
        registrar.playToClient(HorseRacePayload.TYPE, HorseRacePayload.STREAM_CODEC);
        registrar.playToClient(AltarCeremonyPayload.TYPE, AltarCeremonyPayload.STREAM_CODEC);
    }

    private ModNetwork() {}
}
