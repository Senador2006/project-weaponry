package com.betterpvp.client.render;

import org.joml.Quaternionf;

import com.betterpvp.combat.MaceChainEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the thrown mace (spinning while it flies out) and a chain of iron-chain links from the
 * thrower's hand to it. The hand position follows the same rules as the fishing line.
 */
public class MaceChainRenderer extends EntityRenderer<MaceChainEntity, MaceChainRenderer.State> {
    /**
     * Created on first use: item components aren't bound yet when renderers are constructed,
     * so a static ItemStack here crashes resource loading (black screen on startup).
     */
    private static ItemStack chainLink;
    /** The flying head of the chained mace (same lazy creation as the chain link). */
    private static ItemStack heavyCore;
    private static final float MACE_SCALE = 1.0F;
    private static final float LINK_SCALE = 0.5F;
    /** Distance between links, slightly less than a link's length so they overlap. */
    private static final double LINK_SPACING = 0.42;
    private static final float SPIN_DEGREES_PER_TICK = 45.0F;

    private final ItemModelResolver itemModelResolver;

    public MaceChainRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemModelResolver = context.getItemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MaceChainEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        if (heavyCore == null) {
            heavyCore = new ItemStack(Items.HEAVY_CORE);
        }
        itemModelResolver.updateForNonLiving(state.mace, heavyCore, ItemDisplayContext.FIXED, entity);
        if (chainLink == null) {
            chainLink = new ItemStack(Items.IRON_CHAIN);
        }
        itemModelResolver.updateForNonLiving(state.link, chainLink, ItemDisplayContext.FIXED, entity);
        state.yRot = entity.getYRot(partialTicks);
        state.xRot = entity.getXRot(partialTicks);
        state.spin = entity.isReturning() ? 0.0F : (entity.tickCount + partialTicks) * SPIN_DEGREES_PER_TICK;
        if (entity.getOwner() instanceof Player owner) {
            state.hasOwner = true;
            state.handOffset = handPosition(owner, partialTicks).subtract(entity.getPosition(partialTicks));
        } else {
            state.hasOwner = false;
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        // The heavy core (the mace's head), facing where it flies and spinning end over end.
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(state.yRot));
        poseStack.mulPose(Axis.XP.rotationDegrees(-state.xRot));
        poseStack.mulPose(Axis.XP.rotationDegrees(state.spin));
        poseStack.scale(MACE_SCALE, MACE_SCALE, MACE_SCALE);
        state.mace.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();

        // The chain: links along the line to the hand, every other one turned 90° like a real chain.
        if (state.hasOwner) {
            Vec3 toHand = state.handOffset;
            double length = toHand.length();
            if (length > 0.1) {
                int links = Math.max(1, (int) Math.ceil(length / LINK_SPACING));
                Quaternionf align = new Quaternionf().rotationTo(0.0F, 1.0F, 0.0F,
                        (float) (toHand.x / length), (float) (toHand.y / length), (float) (toHand.z / length));
                for (int i = 0; i < links; i++) {
                    double t = (i + 0.5) / links;
                    poseStack.pushPose();
                    poseStack.translate(toHand.x * t, toHand.y * t, toHand.z * t);
                    poseStack.mulPose(align);
                    if ((i & 1) == 1) {
                        poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
                    }
                    poseStack.scale(LINK_SCALE, LINK_SCALE, LINK_SCALE);
                    state.link.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
                    poseStack.popPose();
                }
            }
        }
        super.submit(state, poseStack, collector, camera);
    }

    @Override
    protected boolean affectedByCulling(MaceChainEntity entity) {
        return false; // the chain reaches the player even when the mace itself is off screen
    }

    /** Where the chain starts: the thrower's main hand (first person: the on-screen hand). */
    private Vec3 handPosition(Player owner, float partialTicks) {
        int side = owner.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        Minecraft minecraft = Minecraft.getInstance();
        if (entityRenderDispatcher.options.getCameraType().isFirstPerson() && owner == minecraft.player) {
            float fov = entityRenderDispatcher.options.fov().get().intValue();
            Vec3 onScreen = entityRenderDispatcher.camera.getNearPlane(fov)
                    .getPointOnPlane(side * 0.525F, -0.1F)
                    .scale(960.0 / fov);
            return owner.getEyePosition(partialTicks).add(onScreen);
        }
        float bodyYaw = Mth.lerp(partialTicks, owner.yBodyRotO, owner.yBodyRot) * Mth.DEG_TO_RAD;
        double sin = Mth.sin(bodyYaw);
        double cos = Mth.cos(bodyYaw);
        float scale = owner.getScale();
        double right = side * 0.35 * scale;
        double forward = 0.8 * scale;
        double up = (owner.isCrouching() ? -0.1875 : 0.0) - 0.45 * scale;
        return owner.getEyePosition(partialTicks).add(-cos * right - sin * forward, up, -sin * right + cos * forward);
    }

    public static class State extends EntityRenderState {
        final ItemStackRenderState mace = new ItemStackRenderState();
        final ItemStackRenderState link = new ItemStackRenderState();
        Vec3 handOffset = Vec3.ZERO;
        boolean hasOwner;
        float yRot;
        float xRot;
        float spin;
    }
}
