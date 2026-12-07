package com.betterpvp.client.render;

import com.betterpvp.BetterPvP;
import com.betterpvp.backslot.BackItems;
import com.betterpvp.config.ClientConfig;
import com.betterpvp.registry.ModAttachments;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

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
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * BackSlot (v0.2.0, Etapa G): draws the weapon in a player's back slot (synced by the server,
 * see BackSlot) on the body: on the back (diagonal), a sword at the left hip, or a shield on the
 * back. Items use their item-frame look (2D for tridents and spears too).
 *
 * <p>Model space here: y points down, +z is the back, +x is the player's left; units are blocks
 * after the body part's transform (so it follows crouching and animations).
 */
public class BackSlotLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final ContextKey<Carried> CARRIED = new ContextKey<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "back_slot"));

    /** Resolved items for one frame, plus how far out from the body they sit. */
    public record Carried(ItemStackRenderState back1, ItemStackRenderState back2, ItemStackRenderState waist,
                          ItemStackRenderState shield, float out, boolean upright) {}

    private static final float PX = 1.0F / 16.0F;
    /** The back of the body is 2 px behind the neck pivot. */
    private static final float BACK_Z = 2.0F * PX + 0.02F;
    private static final float WEAPON_SCALE = 0.85F;
    private static final float WAIST_SCALE = 0.7F;
    private static final float SHIELD_SCALE = 1.5F;

    public BackSlotLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        Carried carried = state.getRenderData(CARRIED);
        if (carried == null || state.isInvisible) {
            return;
        }
        int outline = state.outlineColor;
        float z = BACK_Z + carried.out();

        // Two weapons crossed on the back: handle over the left shoulder, head at the right hip;
        // the second mirrored (handle over the right shoulder).
        if (!carried.back1().isEmpty()) {
            poseStack.pushPose();
            this.getParentModel().body.translateAndRotate(poseStack);
            poseStack.translate(0.0F, 6.0F * PX, z);
            if (carried.upright()) {
                poseStack.mulPose(Axis.ZP.rotationDegrees(-45.0F)); // the staff (v1.2.0): standing straight up
            }
            poseStack.scale(WEAPON_SCALE, WEAPON_SCALE, WEAPON_SCALE);
            carried.back1().submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, outline);
            poseStack.popPose();
        }
        if (!carried.back2().isEmpty()) {
            poseStack.pushPose();
            this.getParentModel().body.translateAndRotate(poseStack);
            poseStack.translate(0.0F, 6.0F * PX, z + 0.035F);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            poseStack.scale(WEAPON_SCALE, WEAPON_SCALE, WEAPON_SCALE);
            carried.back2().submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, outline);
            poseStack.popPose();
        }
        // Shield over the weapons, upright (item models are y-up: flip).
        if (!carried.shield().isEmpty()) {
            poseStack.pushPose();
            this.getParentModel().body.translateAndRotate(poseStack);
            poseStack.translate(0.0F, 6.0F * PX, z + 0.09F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
            poseStack.scale(SHIELD_SCALE, SHIELD_SCALE, SHIELD_SCALE);
            carried.shield().submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, outline);
            poseStack.popPose();
        }
        // Sword at the left hip, flat against the side: handle up in front, blade down behind.
        if (!carried.waist().isEmpty()) {
            poseStack.pushPose();
            this.getParentModel().body.translateAndRotate(poseStack);
            poseStack.translate(4.6F * PX + carried.out() * 0.5F, 11.0F * PX, 0.0F);
            poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            poseStack.scale(WAIST_SCALE, WAIST_SCALE, WAIST_SCALE);
            carried.waist().submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, outline);
            poseStack.popPose();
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
            // Further out over a chestplate, an elytra or a cape, so nothing sinks into them.
            float out = 0.0F;
            if (!state.chestEquipment.isEmpty()) {
                out += 1.0F * PX;
            }
            if (state.chestEquipment.has(DataComponents.GLIDER) || state.showCape && avatar.getSkin().cape() != null) {
                out += 1.5F * PX;
            }
            return new Carried(resolve(items.back1(), player), resolve(items.back2(), player), resolve(items.waist(), player),
                    resolve(items.shield(), player), out, com.betterpvp.combat.WeaponRules.isStaff(items.back1()));
        }

        private static ItemStackRenderState resolve(ItemStack stack, Player player) {
            ItemStackRenderState out = new ItemStackRenderState();
            Minecraft.getInstance().getItemModelResolver().updateForTopItem(out, stack, ItemDisplayContext.FIXED, player.level(), player, 0);
            return out;
        }

        private Setup() {}
    }
}
