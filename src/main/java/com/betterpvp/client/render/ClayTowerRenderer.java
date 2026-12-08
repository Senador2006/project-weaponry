package com.betterpvp.client.render;

import com.betterpvp.trim.ClayTower;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Blocks;

/**
 * The Torre de Barro (v1.3.0): terracotta blocks, 3 × 3 × its height, a course of bricks on top
 * and a brick merlon on each corner. Only drawn: the world has no block there.
 */
final class ClayTowerRenderer extends EntityRenderer<ClayTower, ClayTowerRenderer.State> {
    private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();
    private final BlockModelResolver blockModelResolver;

    static final class State extends EntityRenderState {
        final BlockModelRenderState body = new BlockModelRenderState();
        final BlockModelRenderState top = new BlockModelRenderState();
        final BlockModelRenderState merlon = new BlockModelRenderState();
        int height;
    }

    ClayTowerRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockModelResolver = context.getBlockModelResolver();
        this.shadowRadius = 1.5F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ClayTower entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.height = entity.towerHeight();
        blockModelResolver.update(state.body, Blocks.TERRACOTTA.defaultBlockState(), CONTEXT);
        blockModelResolver.update(state.top, Blocks.DYED_TERRACOTTA.orange().defaultBlockState(), CONTEXT);
        blockModelResolver.update(state.merlon, Blocks.BRICKS.defaultBlockState(), CONTEXT);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int width = (int) ClayTower.WIDTH;
        for (int y = 0; y < state.height; y++) {
            BlockModelRenderState block = y == state.height - 1 ? state.top : state.body;
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    cube(block, state, poseStack, collector, x, y, z);
                }
            }
        }
        // merlons on the corners of the top
        for (int x = 0; x < width; x += width - 1) {
            for (int z = 0; z < width; z += width - 1) {
                cube(state.merlon, state, poseStack, collector, x, state.height, z);
            }
        }
        super.submit(state, poseStack, collector, camera);
    }

    /** One block at ({@code x}, {@code y}, {@code z}) of the tower, counted from its bottom corner. */
    private static void cube(BlockModelRenderState block, State state, PoseStack poseStack, SubmitNodeCollector collector, int x, int y, int z) {
        if (block.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(x - ClayTower.WIDTH / 2.0F, y, z - ClayTower.WIDTH / 2.0F);
        block.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }
}
