package com.betterpvp.gadget;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Estilhaços de Espeleotema (v1.1.0): a handful of broken pointed dripstone, thrown short (like an
 * egg). Wherever it lands, on the ground or at someone's feet, it scatters a {@link ShardField}.
 */
public class DripstoneShardsItem extends ThrowableGadgetItem {
    /** Shorter than a snowball: it's thrown down in front, not across the arena. */
    private static final float POWER = 1.0F;

    public DripstoneShardsItem(Properties properties) {
        super(properties);
    }

    @Override
    protected float throwPower() {
        return POWER;
    }

    @Override
    public void onHitEntity(ThrownGadget gadget, ServerLevel level, EntityHitResult result) {
        // at the feet of whoever it hit, if they stand on something
        BlockPos below = result.getEntity().blockPosition().below();
        var ground = WebBallItem.groundBelow(level, new BlockHitResult(Vec3.atCenterOf(below), Direction.UP, below, false));
        if (ground != null) {
            ShardField.scatter(level, new Vec3(result.getEntity().getX(), ground.y, result.getEntity().getZ()), gadget.getOwner());
        }
    }

    @Override
    public void onHitBlock(ThrownGadget gadget, ServerLevel level, BlockHitResult result) {
        Vec3 ground = WebBallItem.groundBelow(level, result);
        if (ground != null) {
            ShardField.scatter(level, ground, gadget.getOwner());
        }
    }
}
