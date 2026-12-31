package com.betterpvp;

import com.betterpvp.client.animation.ModAnimations;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/**
 * Client-only entry point. Never loaded on a dedicated server, so client classes
 * (keybinds, HUD, Player Animation Library calls) are safe to reference from here.
 */
@Mod(value = BetterPvP.MODID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public class BetterPvPClient {
    public BetterPvPClient(ModContainer container) {
        // Mods screen > Project Weaponry > Config
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        // Client config: visual preferences of this player (BackSlot).
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, com.betterpvp.config.ClientConfig.SPEC);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ModAnimations.registerLayer());
        event.enqueueWork(com.betterpvp.client.AbyssBladeClient::registerLayer);
        event.enqueueWork(com.betterpvp.client.AttackAnimations::registerLayer);
        event.enqueueWork(com.betterpvp.client.animation.GrappleRenderer::registerLayer);
        BetterPvP.LOGGER.info("Project Weaponry client setup");
    }

    /** The Besta Sônica is held like a crossbow in third person (vanilla only checks its own crossbow). */
    @SubscribeEvent
    static void onClientExtensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        event.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity entity,
                    net.minecraft.world.InteractionHand hand, net.minecraft.world.item.ItemStack stack) {
                if (entity.isUsingItem() && entity.getUsedItemHand() == hand && !net.minecraft.world.item.CrossbowItem.isCharged(stack)) {
                    return net.minecraft.client.model.HumanoidModel.ArmPose.CROSSBOW_CHARGE;
                }
                return net.minecraft.world.item.CrossbowItem.isCharged(stack) ? net.minecraft.client.model.HumanoidModel.ArmPose.CROSSBOW_HOLD : null;
            }
        }, com.betterpvp.registry.ModItems.SONIC_CROSSBOW.get());
    }
}
