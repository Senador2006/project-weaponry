package com.betterpvp.gadget;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Frasco de Mel (v1.1.0): a honey bottle made to break, like a splash potion (gunpowder). Wherever
 * it lands, on the ground or at someone's feet, it pours a {@link HoneyPuddle}: whoever is in it
 * is Grudado (slow, weak jump, no Dash, Double Jump or Slide) until they walk out.
 */
public class HoneyFlaskItem extends ThrowableGadgetItem {
    public HoneyFlaskItem(Properties properties) {
        super(properties);
    }

    @Override
    public void onHitEntity(ThrownGadget gadget, ServerLevel level, EntityHitResult result) {
        BlockPos below = result.getEntity().blockPosition().below();
        Vec3 ground = WebBallItem.groundBelow(level, new BlockHitResult(Vec3.atCenterOf(below), Direction.UP, below, false));
        if (ground != null) {
            HoneyPuddle.pour(level, new Vec3(result.getEntity().getX(), ground.y, result.getEntity().getZ()), gadget.getOwner());
        }
    }

    @Override
    public void onHitBlock(ThrownGadget gadget, ServerLevel level, BlockHitResult result) {
        Vec3 ground = WebBallItem.groundBelow(level, result);
        if (ground != null) {
            HoneyPuddle.pour(level, ground, gadget.getOwner());
        }
    }
}
