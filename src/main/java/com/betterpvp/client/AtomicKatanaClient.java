package com.betterpvp.client;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.AtomicKatana;
import com.betterpvp.combat.AtomicZone;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Client side of the Átomo (v1.2.0): the owner of a circle isn't drawn (body, armor, item, name;
 * its own player sees it see-through), and its own client keeps it inside the circle instead of
 * waiting for the server to pull it back. A hit that pushes it (hurt time) is let through: a push
 * out of the circle is how it ends.
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class AtomicKatanaClient {
    private static final ContextKey<Boolean> HIDDEN = new ContextKey<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "atomic_hidden"));

    @EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
    public static final class Setup {
        @SubscribeEvent
        static void registerModifiers(RegisterRenderStateModifiersEvent event) {
            event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
                @Override
                public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                    if (!(avatar instanceof Player player) || !AtomicKatana.inOwnZone(player)) {
                        return;
                    }
                    Minecraft minecraft = Minecraft.getInstance();
                    if (minecraft.player != null && minecraft.player.isSpectator()) {
                        return;
                    }
                    if (player == minecraft.player) {
                        state.isInvisible = true;
                        return;
                    }
                    state.setRenderData(HIDDEN, Boolean.TRUE);
                    state.shadowPieces.clear();
                    state.displayFireAnimation = false;
                    state.nameTag = null;
                    state.scoreText = null;
                }
            });
        }

        private Setup() {}
    }

    @SubscribeEvent
    static void onRenderLiving(RenderLivingEvent.Pre<?, ?, ?> event) {
        if (Boolean.TRUE.equals(event.getRenderState().getRenderData(HIDDEN))) {
            event.setCanceled(true);
        }
    }

    /** The owner's own client: walking against the edge just stops there. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || player.hurtTime > 0) {
            return;
        }
        AtomicZone zone = AtomicKatana.zone(player);
        if (!zone.isActive(player.level().getGameTime())) {
            return;
        }
        if (player.isFallFlying()) {
            player.stopFallFlying();
        }
        Vec3 out = new Vec3(player.getX() - zone.x(), 0.0, player.getZ() - zone.z());
        Vec3 motion = player.getDeltaMovement();
        Vec3 next = out.add(motion.x, 0.0, motion.z);
        double limit = zone.radius() - 0.2;
        if (next.horizontalDistance() > limit && out.lengthSqr() > 1.0E-6) {
            Vec3 normal = out.normalize();
            double outward = motion.x * normal.x + motion.z * normal.z;
            if (outward > 0.0) {
                player.setDeltaMovement(motion.x - normal.x * outward, motion.y, motion.z - normal.z * outward);
            }
        }
    }

    private AtomicKatanaClient() {}
}
