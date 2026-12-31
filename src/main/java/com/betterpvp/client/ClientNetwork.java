package com.betterpvp.client;

import com.betterpvp.client.animation.GrappleRenderer;
import com.betterpvp.client.finisher.FinisherClient;
import com.betterpvp.network.FinisherPayload;
import com.betterpvp.network.GrapplePayload;
import com.betterpvp.BetterPvP;
import com.betterpvp.client.animation.ModAnimations;
import com.betterpvp.network.PlayAnimationPayload;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class ClientNetwork {
    /** Blend time for animations started by other players. */
    private static final int REMOTE_FADE_TICKS = 2;

    @SubscribeEvent
    static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(PlayAnimationPayload.TYPE, ClientNetwork::handlePlayAnimation);
        com.betterpvp.combat.Gestures.local = AttackAnimations::playGesture;
        event.register(GrapplePayload.TYPE, ClientNetwork::handleGrapple);
        event.register(FinisherPayload.TYPE, (payload, context) -> FinisherClient.handle(payload));
        event.register(com.betterpvp.network.ParryHitPayload.TYPE, (payload, context) -> ParryClient.handle());
        event.register(com.betterpvp.network.ParticleBurstPayload.TYPE,
                (payload, context) -> com.betterpvp.client.particle.ParticleBurstClient.handle(payload));
        event.register(com.betterpvp.network.AltarCeremonyPayload.TYPE,
                (payload, context) -> com.betterpvp.client.render.AltarRenderer.start(payload));
        event.register(com.betterpvp.network.HorseRacePayload.TYPE, (payload, context) -> HorseRaceClient.handle(payload));
    }

    private static void handlePlayAnimation(PlayAnimationPayload payload, IPayloadContext context) {
        Entity entity = context.player().level().getEntity(payload.entityId());
        if (entity instanceof Player player) {
            payload.animation().ifPresentOrElse(
                    animation -> {
                        if (com.betterpvp.combat.WeaponAnimations.isPerk(animation)) {
                            AttackAnimations.playPerk(player, animation);
                        } else if (com.betterpvp.combat.WeaponAnimations.isGesture(animation)) {
                            CombatBagClient.showThrown(player, animation);
                            AttackAnimations.playGesture(player, animation);
                        } else if (animation.equals(com.betterpvp.combat.WeaponAnimations.GRAPPLE_FLY)) {
                            GrappleRenderer.startRemote(player);
                        } else {
                            ModAnimations.play(player, animation, REMOTE_FADE_TICKS);
                        }
                    },
                    () -> {
                        GrappleRenderer.stopRemote(player);
                        ModAnimations.stop(player);
                    });
        }
    }

    private static void handleGrapple(GrapplePayload payload, IPayloadContext context) {
        ClientMovement.startGrapple(context.player(), payload.target());
    }

    private ClientNetwork() {}
}
