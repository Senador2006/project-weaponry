package com.betterpvp.client.render;

import com.betterpvp.BetterPvP;
import com.betterpvp.backslot.BackItems;
import com.betterpvp.combat.AbyssBlade;
import com.betterpvp.combat.AtomicKatana;
import com.betterpvp.combat.BloodTrident;
import com.betterpvp.combat.DragonHalberd;
import com.betterpvp.combat.Earthbreaker;
import com.betterpvp.combat.GrimReaper;
import com.betterpvp.combat.ThunderHammer;
import com.betterpvp.combat.WeaponRules;
import com.betterpvp.config.ClientConfig;
import com.betterpvp.registry.ModAttachments;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.zigythebird.bendable_cuboids.impl.compatibility.PlayerBendHelper;
import com.zigythebird.playeranim.accessors.IAvatarAnimationState;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * BackSlot (v0.2.0, Etapa G): draws the weapon in a player's back slot (synced by the server,
 * see BackSlot) on the body. Since v1.4.0 each kind of weapon has its own place ({@link Carry}):
 * long weapons and axes cross the back with the head over the right shoulder, the greatsword has its
 * hilt there, swords and katanas hang at the left hip, a dagger lies across the small of the back.
 * It sways with the steps, swings away from the back on a run or a fall, and follows the bent torso.
 *
 * <p>Every item is drawn from its bare model (no display transform), centered on its own bounds,
 * so a new model or a resource pack's lands in the same place.
 *
 * <p>Model space here: y points down, +z is the back, +x is the player's left; units are blocks
 * after the body part's transform (so it follows crouching and animations).
 */
public class BackSlotLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final ContextKey<Carried> CARRIED = new ContextKey<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "back_slot"));

    private static final float PX = 1.0F / 16.0F;
    /** The back of the body is 2 px behind the neck pivot. */
    private static final float BACK_Z = 2.0F * PX + 0.01F;
    /** The left side of the body is 4 px from the neck pivot. */
    private static final float HIP_X = 4.0F * PX + 0.01F;

    /** Which face of the body it lies on. */
    private enum Face { BACK, LEFT_HIP }

    /**
     * How a kind of weapon is carried. Angles are seen from outside, looking at the face it lies on:
     * 0 = right, 90 = up.
     *
     * @param axis   where the weapon's head points in its own model (45 for a hand-held sprite)
     * @param points where the head points on the body
     * @param length from end to end, in blocks
     * @param x      the middle's place in pixels: to the right (looking at the face)...
     * @param y      ...and down from the neck
     * @param sunk   how much of it (pixels) goes into the body: a shield's handle
     */
    private record Carry(Face face, float axis, float points, float length, float x, float y, float sunk) {
        Carry(Face face, float axis, float points, float length, float x, float y) {
            this(face, axis, points, length, x, y, 0.0F);
        }

        static final Carry AXE = new Carry(Face.BACK, 45, 58, 1.2F, 0, 5);
        static final Carry MACE = new Carry(Face.BACK, 45, 58, 1.2F, 0, 5);
        static final Carry SCYTHE = new Carry(Face.BACK, 45, 62, 1.45F, 0, 6);
        static final Carry REAPER = new Carry(Face.BACK, 106, 62, 1.7F, 0, 6);
        static final Carry SPEAR = new Carry(Face.BACK, 135, 60, 2.0F, 0, 7);
        static final Carry TRIDENT = new Carry(Face.BACK, 90, 60, 1.8F, 0, 7);
        static final Carry STAFF = new Carry(Face.BACK, 135, 66, 1.9F, 0, 7);
        static final Carry HALBERD = new Carry(Face.BACK, 135, 60, 1.95F, 0, 7);
        static final Carry GREATSWORD = new Carry(Face.BACK, 90, 240, 1.55F, 0, 7);
        static final Carry GREAT_AXE = new Carry(Face.BACK, 90, 60, 1.6F, 0, 6);
        static final Carry HAMMER = new Carry(Face.BACK, 45, 58, 1.3F, 0, 5);
        static final Carry BOW = new Carry(Face.BACK, 45, 60, 1.2F, 0, 6);
        static final Carry CROSSBOW = new Carry(Face.BACK, 135, 60, 1.05F, 0, 6);
        static final Carry SHIELD = new Carry(Face.BACK, 90, 90, 1.1F, 0, 6.5F, 4.8F);
        static final Carry DAGGER = new Carry(Face.BACK, 45, 192, 0.72F, 0, 10);
        static final Carry GLOVE = new Carry(Face.BACK, 90, 270, 0.42F, 2.2F, 12);
        static final Carry SWORD = new Carry(Face.LEFT_HIP, 45, -42, 1.15F, 0.5F, 12);
        static final Carry KATANA = new Carry(Face.LEFT_HIP, 45, -33, 1.3F, 0.5F, 11.5F);
        static final Carry ATOMIC_KATANA = new Carry(Face.LEFT_HIP, 90, -33, 1.4F, 0.5F, 11.5F);

        static Carry of(ItemStack stack) {
            if (AtomicKatana.isAtomicKatana(stack)) {
                return ATOMIC_KATANA;
            }
            if (AbyssBlade.isAbyssBlade(stack)) {
                return GREATSWORD;
            }
            if (Earthbreaker.isEarthbreaker(stack)) {
                return GREAT_AXE;
            }
            if (ThunderHammer.isThunderHammer(stack)) {
                return HAMMER;
            }
            if (DragonHalberd.isDragonHalberd(stack)) {
                return HALBERD;
            }
            if (GrimReaper.isGrimReaper(stack)) {
                return REAPER;
            }
            if (stack.is(Items.TRIDENT) || BloodTrident.isBloodTrident(stack)) {
                return TRIDENT;
            }
            if (WeaponRules.isKatana(stack)) {
                return KATANA;
            }
            if (WeaponRules.isStaff(stack)) {
                return STAFF;
            }
            if (WeaponRules.isScythe(stack)) {
                return SCYTHE;
            }
            if (WeaponRules.isDagger(stack)) {
                return DAGGER;
            }
            if (WeaponRules.isGlove(stack)) {
                return GLOVE;
            }
            if (WeaponRules.isSpear(stack)) {
                return SPEAR;
            }
            if (stack.has(DataComponents.BLOCKS_ATTACKS)) {
                return SHIELD;
            }
            if (WeaponRules.isMace(stack)) {
                return MACE;
            }
            if (WeaponRules.isAxe(stack)) {
                return AXE;
            }
            if (stack.getItem() instanceof CrossbowItem) {
                return CROSSBOW;
            }
            return stack.is(Items.BOW) ? BOW : SWORD;
        }
    }

    /** The weapon resolved for one frame, how it's carried, how far out from the body it sits and how much what's under it tilts it. */
    private record Carried(ItemStackRenderState item, Carry carry, float out, float tilt) {}

    public BackSlotLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        Carried carried = state.getRenderData(CARRIED);
        if (carried == null || state.isInvisible || carried.item().isEmpty()) {
            return;
        }
        Carry carry = carried.carry();
        AABB bounds = carried.item().getModelBoundingBox();
        double axis = Math.toRadians(carry.axis());
        float modelLength = (float) (Math.abs(Math.cos(axis)) * bounds.getXsize() + Math.abs(Math.sin(axis)) * bounds.getYsize());
        float scale = carry.length() / Math.max(modelLength, 0.01F);
        float depth = (float) bounds.getZsize() * scale / 2.0F - carry.sunk() * PX;
        float step = Mth.cos(state.walkAnimationPos * 0.6662F) * Math.min(state.walkAnimationSpeed, 1.0F);
        float fall = Mth.clamp(state.capeFlap, 0.0F, 30.0F);

        poseStack.pushPose();
        this.getParentModel().body.translateAndRotate(poseStack);
        bendWithTorso(state, poseStack);
        // from here on x is to the right looking at the face, y up and z away from the body
        poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
        if (carry.face() == Face.BACK) {
            poseStack.translate(carry.x() * PX, -carry.y() * PX, BACK_Z + carried.out() + depth);
            // it hangs from the top: the bottom swings out on a run or a fall, and from side to side with the steps
            float swing = carried.tilt() + Math.min(12.0F, Mth.clamp(state.capeLean, 0.0F, 90.0F) * 0.08F + fall * 0.3F);
            float hook = 4.0F * PX;
            poseStack.translate(0.0F, hook, 0.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-swing));
            poseStack.mulPose(Axis.ZP.rotationDegrees(step * 2.5F));
            poseStack.translate(0.0F, -hook, 0.0F);
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
            poseStack.translate(carry.x() * PX, -carry.y() * PX, HIP_X + carried.out() * 0.5F + depth);
            // it hangs from the belt, near the hilt: the tip swings with the steps and lifts on a fall
            float belt = 3.0F * PX;
            poseStack.translate(-belt, 0.0F, 0.0F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(step * 7.0F + fall));
            poseStack.translate(belt, 0.0F, 0.0F);
        }
        poseStack.mulPose(Axis.ZP.rotationDegrees(carry.points() - carry.axis()));
        poseStack.scale(scale, scale, scale);
        poseStack.translate(-bounds.getCenter().x, -bounds.getCenter().y, -bounds.getCenter().z);
        carried.item().submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }

    /** The upper half of the torso bends in our animations: what hangs from it goes along. */
    private static void bendWithTorso(AvatarRenderState state, PoseStack poseStack) {
        if (state instanceof IAvatarAnimationState animated && animated.playerAnimLib$getAnimManager() != null
                && animated.playerAnimLib$getAnimManager().isActive()) {
            PlayerAnimBone torso = new PlayerAnimBone("torso");
            animated.playerAnimLib$getAnimManager().get3DTransform(torso);
            if (Math.abs(torso.bend) > 1.0E-4F) {
                PlayerBendHelper.applyTorsoBendToMatrix(poseStack, torso.bend);
            }
        }
    }

    // ------------------------------------------------------------------ registration and render state

    @EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
    public static final class Setup {
        @SubscribeEvent
        static void addLayers(EntityRenderersEvent.AddLayers event) {
            for (var skin : event.getSkins()) {
                var renderer = event.getPlayerRenderer(skin);
                if (renderer != null) {
                    renderer.addLayer(new BackSlotLayer(renderer));
                }
            }
        }

        @SubscribeEvent
        static void registerModifiers(RegisterRenderStateModifiersEvent event) {
            event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
                @Override
                public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                    state.setRenderData(CARRIED, carried(avatar, state));
                }
            });
        }

        private static <T extends Avatar & ClientAvatarEntity> Carried carried(T avatar, AvatarRenderState state) {
            if (!(avatar instanceof Player player)) {
                return null;
            }
            ClientConfig.BackSlotShow show = ClientConfig.backSlotShow();
            Minecraft minecraft = Minecraft.getInstance();
            if (show == ClientConfig.BackSlotShow.OFF || show == ClientConfig.BackSlotShow.SELF && player != minecraft.player) {
                return null;
            }
            BackItems items = player.getData(ModAttachments.BACK_ITEMS);
            if (items.isEmpty()) {
                return null;
            }
            // Only one weapon at a time shows; which place it was synced in doesn't matter here.
            ItemStack stack = !items.back1().isEmpty() ? items.back1() : !items.waist().isEmpty() ? items.waist()
                    : !items.shield().isEmpty() ? items.shield() : items.back2();
            // Further out over a chestplate, an elytra or a cape, so nothing sinks into them.
            float out = 0.0F;
            if (!state.chestEquipment.isEmpty()) {
                out += 1.0F * PX;
            }
            float tilt = 0.0F;
            if (state.chestEquipment.has(DataComponents.GLIDER)) {
                out += 2.5F * PX;
                tilt = 15.0F; // the folded wings
            } else if (state.showCape && avatar.getSkin().cape() != null) {
                out += 1.5F * PX;
                tilt = 6.0F;
            }
            ItemStackRenderState item = new ItemStackRenderState();
            minecraft.getItemModelResolver().updateForTopItem(item, stack, ItemDisplayContext.NONE, player.level(), player, 0);
            return new Carried(item, Carry.of(stack), out, tilt);
        }

        private Setup() {}
    }
}
