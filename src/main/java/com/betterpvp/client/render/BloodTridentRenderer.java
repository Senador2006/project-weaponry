package com.betterpvp.client.render;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.BloodThrownTrident;
import com.betterpvp.registry.ModEntities;
import com.betterpvp.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Draws the thrown Tridente de Sangue with its item model (tools/textures/blood_trident.py), turned like the
 * vanilla thrown trident: the prongs lead along the flight. The glint shows when it's enchanted
 * (the item model draws it).
 */
public class BloodTridentRenderer extends EntityRenderer<BloodThrownTrident, BloodTridentRenderer.State> {
    /**
     * The model runs from its butt (y = 0 px) to the prong tips (y = 30 px) and the item renderer
     * shifts it down half a block: this puts the tips 4 px ahead of the entity, like the vanilla trident.
     */
    private static final float TIP_OFFSET = (30.0F - 4.0F) / 16.0F - 0.5F;

    /** Created on first use: item components aren't bound when renderers are built (see MaceChainRenderer). */
    private static ItemStack fallbackStack;

    private final ItemModelResolver itemModelResolver;

    public BloodTridentRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemModelResolver = context.getItemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BloodThrownTrident entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.yRot = entity.getYRot(partialTicks);
        state.xRot = entity.getXRot(partialTicks);
        if (fallbackStack == null) {
            fallbackStack = new ItemStack(ModItems.BLOOD_TRIDENT.get());
        }
        // The pickup stack isn't synced; enchanted or not only changes the glint, which ID_FOIL carries.
        ItemStack shown = fallbackStack;
        if (entity.isFoil() != shown.hasFoil()) {
            shown = fallbackStack.copy();
            shown.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, entity.isFoil());
        }
        itemModelResolver.updateForNonLiving(state.item, shown, ItemDisplayContext.NONE, entity);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        // Same turn as the vanilla ThrownTridentRenderer: model +Y ends up along the flight.
        poseStack.mulPose(Axis.YP.rotationDegrees(state.yRot - 90.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(state.xRot - 90.0F));
        // The vanilla trident sits with its prongs at the entity's position; do the same.
        poseStack.translate(0.0F, -TIP_OFFSET, 0.0F);
        state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    @Override
    protected AABB getBoundingBoxForCulling(BloodThrownTrident entity) {
        return super.getBoundingBoxForCulling(entity).inflate(1.5);
    }

    public static class State extends EntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        float yRot;
        float xRot;
    }

    @EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
    static final class Registration {
        @SubscribeEvent
        static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(ModEntities.BLOOD_TRIDENT.get(), BloodTridentRenderer::new);
        }
    }
}
