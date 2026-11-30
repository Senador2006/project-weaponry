package com.betterpvp.registry;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.BloodThrownTrident;
import com.betterpvp.combat.MaceChainEntity;
import com.betterpvp.dummy.TrainingDummy;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(BetterPvP.MODID);

    /** The mace while it flies on its chain. Not saved: it only exists while thrown. */
    public static final DeferredHolder<EntityType<?>, EntityType<MaceChainEntity>> MACE_CHAIN = ENTITIES.registerEntityType(
            "mace_chain", MaceChainEntity::new, MobCategory.MISC,
            builder -> builder.sized(0.5F, 0.5F).clientTrackingRange(8).updateInterval(1).noSave().noSummon());

    /** The thrown Tridente de Sangue (v0.4.0): same size and tracking as the vanilla trident. */
    public static final DeferredHolder<EntityType<?>, EntityType<BloodThrownTrident>> BLOOD_TRIDENT = ENTITIES.registerEntityType(
            "blood_trident", BloodThrownTrident::new, MobCategory.MISC,
            builder -> builder.noLootTable().sized(0.5F, 0.5F).eyeHeight(0.13F).clientTrackingRange(4).updateInterval(20));

    /** Training dummy (v0.2.0): player-sized, so reach and hit boxes feel like PvP. */
    public static final DeferredHolder<EntityType<?>, EntityType<TrainingDummy>> TRAINING_DUMMY = ENTITIES.registerEntityType(
            "training_dummy", TrainingDummy::new, MobCategory.MISC,
            builder -> builder.sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(10));

    public static void register(IEventBus modEventBus) {
        ENTITIES.register(modEventBus);
        modEventBus.addListener(ModEntities::registerAttributes);
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(TRAINING_DUMMY.get(), TrainingDummy.createAttributes().build());
    }

    private ModEntities() {}
}
