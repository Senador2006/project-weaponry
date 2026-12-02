package com.betterpvp.client.render;

import com.betterpvp.BetterPvP;
import com.betterpvp.gadget.WebSnare;
import com.betterpvp.registry.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.state.ThrownItemRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client side of the Battle Gadgets (v1.1.0): how their entities are drawn. */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class GadgetRenderers {

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        // a thrown gadget is its own item spinning in the air, like a snowball
        event.registerEntityRenderer(ModEntities.THROWN_GADGET.get(), ThrownItemRenderer::new);
        event.registerEntityRenderer(ModEntities.WEB_SNARE.get(), WebSnareRenderer::new);
        // the ink cloud is only its particles (sent by the server)
        event.registerEntityRenderer(ModEntities.INK_CLOUD.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
    }

    /** The web on the ground: the vanilla cobweb sprite lying flat, a block wide, turned at random. */
    static final class WebSnareRenderer extends EntityRenderer<WebSnare, ThrownItemRenderState> {
        private final ItemModelResolver itemModelResolver;
        private float yaw;

        WebSnareRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.itemModelResolver = context.getItemModelResolver();
        }

        @Override
        public ThrownItemRenderState createRenderState() {
            return new ThrownItemRenderState();
        }

        @Override
        public void extractRenderState(WebSnare entity, ThrownItemRenderState state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            this.itemModelResolver.updateForNonLiving(state.item, entity.getItem(), ItemDisplayContext.GROUND, entity);
            this.yaw = entity.getYRot();
        }

        @Override
        public void submit(ThrownItemRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.03F, 0.0F); // just above the ground, no z-fighting
            poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            poseStack.scale(1.8F, 1.8F, 1.8F); // the ground item is drawn at half size
            state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }

    private GadgetRenderers() {}
}
