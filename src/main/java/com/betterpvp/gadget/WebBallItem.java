package com.betterpvp.gadget;

import com.betterpvp.dummy.TrainingDummy;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Novelo de Teia (v1.1.0): a ball of string around slime. On someone, {@link Entangle} (no jump,
 * Dash, Double Jump or Slide, slower; a hit frees them). On the ground, it leaves a
 * {@link WebSnare} that holds the first one to step on it. Never places a cobweb block.
 */
public class WebBallItem extends ThrowableGadgetItem {
    /** How far down from a wall or ceiling hit it looks for the ground to leave the web on. */
    private static final int GROUND_SEARCH = 3;

    public WebBallItem(Properties properties) {
        super(properties);
    }

    @Override
    public void onHitEntity(ThrownGadget gadget, ServerLevel level, EntityHitResult result) {
        if (result.getEntity() instanceof LivingEntity target && !Entangle.apply(target, gadget.getOwner()) && Gadgets.isImmune(target)) {
            TrainingDummy.annotate(target, Component.translatable("betterpvp.gadget.immune").withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public void onHitBlock(ThrownGadget gadget, ServerLevel level, BlockHitResult result) {
        Vec3 ground = groundBelow(level, result);
        if (ground != null) {
            WebSnare snare = new WebSnare(level, ground, gadget.getOwner());
            level.addFreshEntity(snare);
        }
    }

    /** Where the web lies: on top of the hit block, or on the ground under a wall/ceiling hit (null: no ground, or water). */
    static Vec3 groundBelow(ServerLevel level, BlockHitResult result) {
        Vec3 at = result.getLocation();
        BlockPos start = result.getDirection() == Direction.UP ? result.getBlockPos() : result.getBlockPos().relative(result.getDirection());
        for (int down = 0; down <= GROUND_SEARCH; down++) {
            BlockPos pos = start.below(down);
            if (level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP) && level.getFluidState(pos.above()).isEmpty()
                    && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
                return new Vec3(at.x, pos.getY() + 1.0, at.z);
            }
        }
        return null;
    }
}
