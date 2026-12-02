package com.betterpvp.client.render;

import com.betterpvp.BetterPvP;
import com.betterpvp.gadget.FlintDart;
import com.betterpvp.registry.ModEntities;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The thrown Dardo de Sílex: the vanilla arrow model at three quarters of its size, with a flint
 * head ({@code textures/entity/projectiles/flint_dart.png}, from {@code tools/textures/gadgets.py}).
 */
public class FlintDartRenderer extends ArrowRenderer<FlintDart, ArrowRenderState> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "textures/entity/projectiles/flint_dart.png");
    private static final float SCALE = 0.75F;

    public FlintDartRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void submit(ArrowRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.scale(SCALE, SCALE, SCALE);
        super.submit(state, poseStack, collector, camera);
        poseStack.popPose();
    }

    @Override
    protected Identifier getTextureLocation(ArrowRenderState state) {
        return TEXTURE;
    }

    @Override
    public ArrowRenderState createRenderState() {
        return new ArrowRenderState();
    }

    @EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
    static final class Registration {
        @SubscribeEvent
        static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(ModEntities.FLINT_DART.get(), FlintDartRenderer::new);
        }

        private Registration() {}
    }
}
