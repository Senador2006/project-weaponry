package com.betterpvp.client.animation;

import com.betterpvp.BetterPvP;
import com.betterpvp.movement.MovementState;
import com.betterpvp.registry.ModAttachments;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * Draws the slide: the whole body leans back around the hips and drops toward the ground
 * (feet first, like a football slide), while Player Animation Library poses the arms, legs and head.
 *
 * The player's real pose during a slide is SWIMMING (for the 0.6-block hitbox), so the vanilla
 * swim/crawl rendering is switched off here while the slide visual is active.
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class SlideRenderer {
    private static final ContextKey<Float> SLIDE_AMOUNT =
            new ContextKey<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "slide_amount"));

    /** How far the body leans back at full slide, in degrees. */
    private static final float LEAN_BACK_DEGREES = 60.0F;
    /** Height of the hip pivot above the feet, in blocks. */
    private static final float HIP_HEIGHT = 0.70F;
    /** How far the whole model drops at full slide, in blocks. */
    private static final float DROP = 0.32F;

    @SubscribeEvent
    static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                if (!(avatar instanceof Player player)) {
                    return;
                }
                MovementState movement = player.getData(ModAttachments.MOVEMENT);
                float amount = Mth.lerp(state.partialTick, movement.slideVisualOld, movement.slideVisual);
                if (amount <= 0.001F) {
                    return;
                }
                state.setRenderData(SLIDE_AMOUNT, amount);
                // Hide the vanilla crawl pose; our lean replaces it.
                state.swimAmount = 0.0F;
                state.isVisuallySwimming = false;
                state.isCrouching = false;
            }
        });
    }

    @SubscribeEvent
    static void onRenderPre(RenderPlayerEvent.Pre<?> event) {
        Float amount = event.getRenderState().getRenderData(SLIDE_AMOUNT);
        if (amount == null) {
            return;
        }
        float eased = 1.0F - (1.0F - amount) * (1.0F - amount); // ease-out
        PoseStack poseStack = event.getPoseStack();
        float facing = 180.0F - event.getRenderState().bodyRot;

        poseStack.pushPose();
        poseStack.translate(0.0F, -DROP * eased, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(facing));
        poseStack.translate(0.0F, HIP_HEIGHT, 0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(LEAN_BACK_DEGREES * eased)); // top of the body goes back
        poseStack.translate(0.0F, -HIP_HEIGHT, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(-facing));
    }

    @SubscribeEvent
    static void onRenderPost(RenderPlayerEvent.Post<?> event) {
        if (event.getRenderState().getRenderData(SLIDE_AMOUNT) != null) {
            event.getPoseStack().popPose();
        }
    }

    private SlideRenderer() {}
}
