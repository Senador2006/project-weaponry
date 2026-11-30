package com.betterpvp.client.render;

import com.betterpvp.BetterPvP;
import com.betterpvp.registry.ModEntities;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client registration for the training dummy. */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class DummyClient {

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.TRAINING_DUMMY.get(), TrainingDummyRenderer::new);
    }

    private DummyClient() {}
}
