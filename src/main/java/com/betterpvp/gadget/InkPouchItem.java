package com.betterpvp.gadget;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Bolsa de Tinta (v1.1.0): an ink sac wrapped in paper and tied with string. Wherever it bursts
 * (on someone or on a block) it leaves an {@link InkCloud}: blindness inside, mobs lose their
 * target, a dagger in hand vanishes.
 */
public class InkPouchItem extends ThrowableGadgetItem {
    public InkPouchItem(Properties properties) {
        super(properties);
    }

    @Override
    public void onHitEntity(ThrownGadget gadget, ServerLevel level, EntityHitResult result) {
        InkCloud.burst(level, gadget.position());
    }

    @Override
    public void onHitBlock(ThrownGadget gadget, ServerLevel level, BlockHitResult result) {
        InkCloud.burst(level, result.getLocation());
    }
}
