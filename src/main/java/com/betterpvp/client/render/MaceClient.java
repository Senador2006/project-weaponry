package com.betterpvp.client.render;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponRules;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModEntities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/** Client hooks for the mace chain: renderer registration and hiding the held mace while it's thrown. */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class MaceClient {

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.MACE_CHAIN.get(), MaceChainRenderer::new);
    }

    private static boolean isMaceOut(Player player) {
        return player.getData(ModAttachments.MACE_THROWN) && WeaponRules.isMace(player.getMainHandItem());
    }

    /** First person: no mace in the hand while it's out on the chain. */
    @SubscribeEvent
    static void onRenderHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (event.getHand() == InteractionHand.MAIN_HAND && player != null && isMaceOut(player)) {
            event.setCanceled(true);
        }
    }

    /** Third person: same, for every player. */
    @SubscribeEvent
    static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                if (!(avatar instanceof Player player) || !isMaceOut(player)) {
                    return;
                }
                if (player.getMainArm() == HumanoidArm.RIGHT) {
                    state.rightHandItemState.clear();
                    state.rightHandItemStack = ItemStack.EMPTY;
                    state.rightArmPose = HumanoidModel.ArmPose.EMPTY;
                } else {
                    state.leftHandItemState.clear();
                    state.leftHandItemStack = ItemStack.EMPTY;
                    state.leftArmPose = HumanoidModel.ArmPose.EMPTY;
                }
            }
        });
    }

    private MaceClient() {}
}
