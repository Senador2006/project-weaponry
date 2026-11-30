package com.betterpvp.client.render;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.DragonHalberd;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.equipment.ElytraModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * Asas do Dragão (the Alabarda do Dragão's perk): draws elytra wings on a player who has them, over
 * whatever is in the chest slot (the chestplate stays on). The vanilla wings layer only draws an
 * elytra worn in the chest slot, so this one draws the vanilla elytra on its own, with the same
 * model, texture and spread animation. Skipped when the player already wears an elytra.
 */
public class DragonWingsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final ContextKey<Boolean> WINGS = new ContextKey<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "dragon_wings"));
    /**
     * The elytra stack the wings are drawn from. Made on first use, not when the class loads: the
     * layer is created during {@code AddLayers}, before item components are bound, and an ItemStack
     * made then crashes the resource reload (black screen on startup).
     */
    private static ItemStack elytra;

    private final ElytraModel elytraModel;
    private final ElytraModel elytraBabyModel;
    private final EquipmentLayerRenderer equipmentRenderer;

    public DragonWingsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityModelSet models,
                            EquipmentLayerRenderer equipmentRenderer) {
        super(parent);
        this.elytraModel = new ElytraModel(models.bakeLayer(ModelLayers.ELYTRA));
        this.elytraBabyModel = new ElytraModel(models.bakeLayer(ModelLayers.ELYTRA_BABY));
        this.equipmentRenderer = equipmentRenderer;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        if (!Boolean.TRUE.equals(state.getRenderData(WINGS)) || state.isInvisible || state.chestEquipment.has(DataComponents.GLIDER)) {
            return;
        }
        if (elytra == null) {
            elytra = new ItemStack(Items.ELYTRA);
        }
        ElytraModel model = state.isBaby ? this.elytraBabyModel : this.elytraModel;
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.0F, 0.125F);
        this.equipmentRenderer.renderLayers(EquipmentClientInfo.LayerType.WINGS, EquipmentAssets.ELYTRA, model, state, elytra,
                poseStack, collector, light, null, state.outlineColor, 0);
        poseStack.popPose();
    }

    @EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
    public static final class Setup {
        @SubscribeEvent
        static void addLayers(EntityRenderersEvent.AddLayers event) {
            for (var skin : event.getSkins()) {
                var renderer = event.getPlayerRenderer(skin);
                if (renderer != null) {
                    renderer.addLayer(new DragonWingsLayer(renderer, event.getEntityModels(), event.getContext().getEquipmentRenderer()));
                }
            }
        }

        @SubscribeEvent
        static void registerModifiers(RegisterRenderStateModifiersEvent event) {
            event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
                @Override
                public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                    state.setRenderData(WINGS, avatar instanceof Player player && DragonHalberd.showsWings(player));
                }
            });
        }
    }
}
