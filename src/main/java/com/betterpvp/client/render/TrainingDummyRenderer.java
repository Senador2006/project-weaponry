package com.betterpvp.client.render;

import java.util.List;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.dummy.TrainingDummy;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.ChatFormatting;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The training dummy: a humanoid (zombie-shaped model, own texture) that shows its armor and
 * shield, plus the hit readout and its health above the head.
 */
public class TrainingDummyRenderer extends HumanoidMobRenderer<TrainingDummy, TrainingDummyRenderer.State, HumanoidModel<TrainingDummyRenderer.State>> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "textures/entity/training_dummy.png");
    /** Readout is only drawn this close (blocks), so a room full of dummies stays readable. */
    private static final double READOUT_RANGE = 24.0;
    /** One text line: 10 px at the name tag scale (0.025). */
    private static final float LINE_HEIGHT = 10.0F * 0.025F;

    public static class State extends HumanoidRenderState {
        public List<Component> readout = List.of();
        public @Nullable Component health;
        public @Nullable Vec3 readoutAttachment;
    }

    public TrainingDummyRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5F);
        this.addLayer(new HumanoidArmorLayer<>(this, ArmorModelSet.bake(ModelLayers.ZOMBIE_ARMOR, context.getModelSet(), HumanoidModel::new),
                context.getEquipmentRenderer()));
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return TEXTURE;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TrainingDummy entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        boolean close = state.distanceToCameraSq < READOUT_RANGE * READOUT_RANGE;
        state.readout = close ? entity.readout() : List.of();
        state.health = close ? healthLine(entity.getHealth(), entity.getMaxHealth()) : null;
        state.readoutAttachment = close ? entity.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, entity.getYRot(partialTicks)) : null;
    }

    private static Component healthLine(float health, float max) {
        float ratio = max > 0.0F ? health / max : 0.0F;
        ChatFormatting color = ratio > 0.5F ? ChatFormatting.GREEN : ratio > 0.2F ? ChatFormatting.YELLOW : ChatFormatting.RED;
        return Component.translatable("betterpvp.dummy.health", String.format(Locale.ROOT, "%.1f", health),
                String.format(Locale.ROOT, "%.0f", max)).withStyle(color);
    }

    /** Holding a shield up shows the vanilla blocking pose. */
    @Override
    protected HumanoidModel.ArmPose getArmPose(TrainingDummy mob, HumanoidArm arm) {
        ItemStack held = mob.getItemHeldByArm(arm);
        if (mob.isUsingItem() && held == mob.getUseItem() && held.has(DataComponents.BLOCKS_ATTACKS)) {
            return HumanoidModel.ArmPose.BLOCK;
        }
        return super.getArmPose(mob, arm);
    }

    /** Health on the bottom line, the readout above it, the custom name (if any) on top. */
    @Override
    protected void submitNameDisplay(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.health == null || state.readoutAttachment == null) {
            super.submitNameDisplay(state, poseStack, collector, camera);
            return;
        }
        poseStack.pushPose();
        collector.submitNameTag(poseStack, state.readoutAttachment, 0, state.health, true, state.lightCoords, camera);
        for (int i = state.readout.size() - 1; i >= 0; i--) {
            poseStack.translate(0.0F, LINE_HEIGHT, 0.0F);
            collector.submitNameTag(poseStack, state.readoutAttachment, 0, state.readout.get(i), true, state.lightCoords, camera);
        }
        if (state.nameTag != null) {
            poseStack.translate(0.0F, LINE_HEIGHT, 0.0F);
            collector.submitNameTag(poseStack, state.readoutAttachment, 0, state.nameTag, !state.isDiscrete, state.lightCoords, camera);
        }
        poseStack.popPose();
    }
}
