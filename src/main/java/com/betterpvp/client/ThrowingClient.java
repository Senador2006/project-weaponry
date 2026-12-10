package com.betterpvp.client;

import com.betterpvp.BetterPvP;
import com.betterpvp.registry.ModEntities;
import com.betterpvp.registry.ModItems;
import com.betterpvp.throwing.Charges;
import com.betterpvp.throwing.ThrowingWeaponItem;
import com.betterpvp.throwing.ThrownBlade;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ThrownItemRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.IItemDecorator;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;

/**
 * Client side of v1.2.0's throwing weapons and guide: the charges drawn on the icon (the 0 too, with
 * the icon darkened), the blades in the air and on the ground, and the guide's codex screen.
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class ThrowingClient {
    private static final int EMPTY_SHADE = 0xA0000000;
    private static final int EMPTY_TEXT = 0xFFFF5555;

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        // v1.3.1: the guide is the interactive codex; a lectern still shows the pages as a book
        com.betterpvp.item.GuideItem.opener = pages -> Minecraft.getInstance().gui.setScreen(new com.betterpvp.client.codex.CodexScreen());
    }

    /** The charges as the count, in the vanilla count's place; at 0 the icon goes dark and the 0 red. */
    private static final IItemDecorator CHARGES = (graphics, font, stack, x, y) -> {
        Charges charges = ThrowingWeaponItem.charges(stack);
        if (charges.isEmpty()) {
            graphics.fill(x, y, x + 16, y + 16, EMPTY_SHADE);
        }
        String text = String.valueOf(charges.current());
        graphics.text(font, text, x + 19 - 2 - font.width(text), y + 6 + 3, charges.isEmpty() ? EMPTY_TEXT : -1, true);
        return false;
    };

    @SubscribeEvent
    static void registerDecorations(RegisterItemDecorationsEvent event) {
        event.register(ModItems.KUNAI.get(), CHARGES);
        event.register(ModItems.SHURIKEN.get(), CHARGES);
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.THROWN_KUNAI.get(), BladeRenderer::new);
        event.registerEntityRenderer(ModEntities.THROWN_SHURIKEN.get(), BladeRenderer::new);
    }

    /**
     * A blade in the air points where it flies (the kunai) or spins flat (the shuriken); on the
     * ground it lies flat, turned the way it came.
     */
    static final class BladeRenderer extends EntityRenderer<ThrownBlade, BladeRenderer.State> {
        private final ItemModelResolver itemModelResolver;

        static final class State extends ThrownItemRenderState {
            boolean grounded;
            boolean shuriken;
            float yaw;
            float pitch;
            float age;
        }

        BladeRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.itemModelResolver = context.getItemModelResolver();
        }

        @Override
        public State createRenderState() {
            return new State();
        }

        @Override
        public void extractRenderState(ThrownBlade entity, State state, float partialTicks) {
            super.extractRenderState(entity, state, partialTicks);
            this.itemModelResolver.updateForNonLiving(state.item, entity.getItem(), ItemDisplayContext.GROUND, entity);
            state.grounded = entity.isGrounded();
            state.shuriken = entity.kind() == ThrowingWeaponItem.Kind.SHURIKEN;
            state.yaw = entity.getYRot(partialTicks);
            state.pitch = entity.getXRot(partialTicks);
            state.age = entity.tickCount + partialTicks;
        }

        @Override
        public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
            poseStack.pushPose();
            if (state.grounded) {
                poseStack.translate(0.0F, 0.03F, 0.0F);
                poseStack.mulPose(Axis.YP.rotationDegrees(state.yaw));
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            } else if (state.shuriken) {
                poseStack.mulPose(Axis.YP.rotationDegrees(state.yaw));
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(state.age * 40.0F));
            } else {
                // the kunai's sprite points up-right: turn it to fly point first
                poseStack.mulPose(Axis.YP.rotationDegrees(state.yaw - 90.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(state.pitch - 45.0F));
            }
            poseStack.scale(1.4F, 1.4F, 1.4F);
            state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
        }
    }

    private ThrowingClient() {}
}
