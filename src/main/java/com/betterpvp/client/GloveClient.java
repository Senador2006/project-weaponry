package com.betterpvp.client;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponRules;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * The glove is one item for the pair: held in the main hand with the off hand empty, it's drawn on
 * both fists, in third person (render state) and in first person (the off hand's turn of the hand
 * renderer).
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class GloveClient {

    /** First person: the empty off hand gets the glove too (so the left jab shows). */
    @SubscribeEvent
    static void onRenderHand(RenderHandEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (event.getHand() != InteractionHand.OFF_HAND || player == null || !WeaponRules.wearsGloves(player)) {
            return;
        }
        event.setCanceled(true);
        minecraft.gameRenderer.itemInHandRenderer.submitArmWithItem(player, event.getPartialTick(), event.getInterpolatedPitch(),
                InteractionHand.OFF_HAND, event.getSwingProgress(), player.getMainHandItem(), event.getEquipProgress(),
                event.getPoseStack(), event.getSubmitNodeCollector(), event.getPackedLight());
    }

    @EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
    public static final class Setup {
        /** Third person: the glove on the off-hand fist as well. */
        @SubscribeEvent
        static void registerModifiers(RegisterRenderStateModifiersEvent event) {
            event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
                @Override
                public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                    if (!(avatar instanceof Player player) || !WeaponRules.wearsGloves(player)) {
                        return;
                    }
                    ItemStack glove = player.getMainHandItem();
                    boolean offIsLeft = player.getMainArm() == HumanoidArm.RIGHT;
                    var offState = offIsLeft ? state.leftHandItemState : state.rightHandItemState;
                    ItemDisplayContext context = offIsLeft ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
                    Minecraft.getInstance().getItemModelResolver().updateForLiving(offState, glove, context, player);
                    if (offIsLeft) {
                        state.leftHandItemStack = glove;
                    } else {
                        state.rightHandItemStack = glove;
                    }
                }
            });
        }

        private Setup() {}
    }

    private GloveClient() {}
}
