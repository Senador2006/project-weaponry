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
        event.registerEntityRenderer(ModEntities.SHARD_FIELD.get(), ShardFieldRenderer::new);
        event.registerEntityRenderer(ModEntities.HONEY_PUDDLE.get(), HoneyPuddleRenderer::new);
        // the Costa trim's wave (v1.3.0) is only its particles (sent by the server)
        event.registerEntityRenderer(ModEntities.COAST_WAVE.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(ModEntities.CLAY_TOWER.get(), ClayTowerRenderer::new);
        // the Fluxo trim's tornado is only its particles (sent by the server)
        event.registerEntityRenderer(ModEntities.FLOW_TORNADO.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        // the Proteção trim's dome too
        event.registerEntityRenderer(ModEntities.WARD_DOME.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
    }

    /** An entity drawn as its item, turned its own way. */
    static final class TurnedItemState extends ThrownItemRenderState {
        float yaw;
    }

    /** The web on the ground: the vanilla cobweb sprite lying flat, a block wide, turned at random. */
    static final class WebSnareRenderer extends EntityRenderer<WebSnare, TurnedItemState> {
        private final ItemModelResolver itemModelResolver;

        WebSnareRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.itemModelResolver = context.getItemModelResolver();
        }

        @Override
        public TurnedItemState createRenderState() {
            return new TurnedItemState();
        }

        @Override
        public void extractRenderState(WebSnare entity, TurnedItemState state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            this.itemModelResolver.updateForNonLiving(state.item, entity.getItem(), ItemDisplayContext.GROUND, entity);
            state.yaw = entity.getYRot();
        }

        @Override
        public void submit(TurnedItemState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.03F, 0.0F); // just above the ground, no z-fighting
            poseStack.mulPose(Axis.YP.rotationDegrees(state.yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            poseStack.scale(1.8F, 1.8F, 1.8F); // the ground item is drawn at half size
            state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }

    /**
     * The Estilhaços on the ground: small pointed dripstone tips scattered over the 3 × 3, lying
     * down with the point a little up. Where each one lies comes from the entity's id, so a field
     * always looks the same and two fields look different.
     */
    static final class ShardFieldRenderer extends EntityRenderer<com.betterpvp.gadget.ShardField, ShardFieldRenderer.State> {
        private static final int SHARDS = 9;
        private final ItemModelResolver itemModelResolver;

        static final class State extends ThrownItemRenderState {
            int seed;
        }

        ShardFieldRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.itemModelResolver = context.getItemModelResolver();
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(com.betterpvp.gadget.ShardField entity, State state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            this.itemModelResolver.updateForNonLiving(state.item, entity.getItem(), ItemDisplayContext.GROUND, entity);
            state.seed = entity.getId();
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            java.util.Random random = new java.util.Random(state.seed * 341873128712L);
            for (int i = 0; i < SHARDS; i++) {
                // one per cell of a 3 × 3 grid, nudged inside it, so they cover the field evenly
                float x = (i % 3 - 1) * 1.0F + (random.nextFloat() - 0.5F) * 0.7F;
                float z = (i / 3 - 1) * 1.0F + (random.nextFloat() - 0.5F) * 0.7F;
                poseStack.pushPose();
                poseStack.translate(x, 0.02F, z);
                poseStack.mulPose(Axis.YP.rotationDegrees(random.nextFloat() * 360.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(70.0F + random.nextFloat() * 15.0F)); // lying, tip slightly up
                float scale = 0.7F + random.nextFloat() * 0.35F;
                poseStack.scale(scale, scale, scale);
                state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
                poseStack.popPose();
            }
            super.submit(state, poseStack, collector, camera);
        }
    }

    /**
     * The honey puddle: a honey block squashed flat over the 3 × 3, just above the ground, with the
     * corners a little rounded off by three overlapping layers turned against each other.
     */
    static final class HoneyPuddleRenderer extends EntityRenderer<com.betterpvp.gadget.HoneyPuddle, TurnedItemState> {
        private final ItemModelResolver itemModelResolver;

        HoneyPuddleRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.itemModelResolver = context.getItemModelResolver();
        }

        @Override
        public TurnedItemState createRenderState() {
            return new TurnedItemState();
        }

        @Override
        public void extractRenderState(com.betterpvp.gadget.HoneyPuddle entity, TurnedItemState state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            this.itemModelResolver.updateForNonLiving(state.item, entity.getItem(), ItemDisplayContext.NONE, entity);
            state.yaw = entity.getYRot();
        }

        @Override
        public void submit(TurnedItemState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            float[][] layers = {{0.0F, 2.6F}, {30.0F, 2.9F}, {60.0F, 2.4F}};
            for (int i = 0; i < layers.length; i++) {
                poseStack.pushPose();
                // the item model is centered on the origin: lift it by half its (squashed) height
                poseStack.translate(0.0F, 0.035F + i * 0.004F, 0.0F);
                poseStack.mulPose(Axis.YP.rotationDegrees(state.yaw + layers[i][0]));
                poseStack.scale(layers[i][1], 0.05F, layers[i][1]);
                state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
                poseStack.popPose();
            }
            super.submit(state, poseStack, collector, camera);
        }
    }

    private GadgetRenderers() {}
}
