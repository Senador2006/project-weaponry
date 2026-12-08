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

    /** A thrown Dardo de Sílex (v1.1.0): arrow-sized, tracked like an arrow. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.betterpvp.gadget.FlintDart>> FLINT_DART = ENTITIES.registerEntityType(
            "flint_dart", com.betterpvp.gadget.FlintDart::new, MobCategory.MISC,
            builder -> builder.noLootTable().sized(0.4F, 0.4F).eyeHeight(0.13F).clientTrackingRange(4).updateInterval(20));

    /** Any thrown effect gadget (v1.1.0): snowball-sized, drawn as its item; what it does comes from the item. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.betterpvp.gadget.ThrownGadget>> THROWN_GADGET = ENTITIES.registerEntityType(
            "thrown_gadget", com.betterpvp.gadget.ThrownGadget::new, MobCategory.MISC,
            builder -> builder.noLootTable().sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10).noSave());

    /** The web a Novelo de Teia leaves on the ground (v1.1.0): flat, a block wide. Never saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.betterpvp.gadget.WebSnare>> WEB_SNARE = ENTITIES.registerEntityType(
            "web_snare", com.betterpvp.gadget.WebSnare::new, MobCategory.MISC,
            builder -> builder.noLootTable().sized(0.9F, 0.2F).clientTrackingRange(6).updateInterval(20).noSave().noSummon());

    /** The cloud a Bolsa de Tinta leaves (v1.1.0): invisible (only particles), never saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.betterpvp.gadget.InkCloud>> INK_CLOUD = ENTITIES.registerEntityType(
            "ink_cloud", com.betterpvp.gadget.InkCloud::new, MobCategory.MISC,
            builder -> builder.noLootTable().sized(0.1F, 0.1F).clientTrackingRange(4).updateInterval(40).noSave().noSummon().fireImmune());

    /** A field of Estilhaços de Espeleotema (v1.1.0): 3 × 3 blocks, flat on the ground. Never saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.betterpvp.gadget.ShardField>> SHARD_FIELD = ENTITIES.registerEntityType(
            "shard_field", com.betterpvp.gadget.ShardField::new, MobCategory.MISC,
            builder -> builder.noLootTable().sized(3.0F, 0.3F).clientTrackingRange(6).updateInterval(40).noSave().noSummon());

    /** A puddle of honey from a Frasco de Mel (v1.1.0): 3 × 3 blocks, flat on the ground. Never saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.betterpvp.gadget.HoneyPuddle>> HONEY_PUDDLE = ENTITIES.registerEntityType(
            "honey_puddle", com.betterpvp.gadget.HoneyPuddle::new, MobCategory.MISC,
            builder -> builder.noLootTable().sized(3.0F, 0.3F).clientTrackingRange(6).updateInterval(40).noSave().noSummon());

    /** A thrown kunai (v1.2.0): small, saved while it lies on the ground (it is a charge to pick up). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.betterpvp.throwing.ThrownBlade>> THROWN_KUNAI = ENTITIES.registerEntityType(
            "thrown_kunai", com.betterpvp.throwing.ThrownBlade::new, MobCategory.MISC,
            builder -> builder.noLootTable().sized(0.3F, 0.3F).clientTrackingRange(4).updateInterval(10));

    /** A thrown shuriken (v1.2.0). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.betterpvp.throwing.ThrownBlade>> THROWN_SHURIKEN = ENTITIES.registerEntityType(
            "thrown_shuriken", com.betterpvp.throwing.ThrownBlade::new, MobCategory.MISC,
            builder -> builder.noLootTable().sized(0.3F, 0.3F).clientTrackingRange(4).updateInterval(10));

    /** The Costa trim's wave (v1.3.0): invisible (only particles), rolls along the ground. Never saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.betterpvp.trim.CoastWave>> COAST_WAVE = ENTITIES.registerEntityType(
            "coast_wave", com.betterpvp.trim.CoastWave::new, MobCategory.MISC,
            builder -> builder.noLootTable().sized(0.5F, 0.5F).clientTrackingRange(6).updateInterval(20).noSave().noSummon().fireImmune());

    /** The Moldador trim's Torre de Barro (v1.3.0): solid, 3 wide; its height is synced (shaper.towerHeight). Never saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.betterpvp.trim.ClayTower>> CLAY_TOWER = ENTITIES.registerEntityType(
            "clay_tower", com.betterpvp.trim.ClayTower::new, MobCategory.MISC,
            builder -> builder.noLootTable().sized(3.0F, 4.0F).clientTrackingRange(8).updateInterval(1).noSave().noSummon().fireImmune());

    /** The Fluxo trim's tornado (v1.3.0): invisible (only particles), stands where it was put. Never saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.betterpvp.trim.FlowTornado>> FLOW_TORNADO = ENTITIES.registerEntityType(
            "flow_tornado", com.betterpvp.trim.FlowTornado::new, MobCategory.MISC,
            builder -> builder.noLootTable().sized(0.5F, 0.5F).clientTrackingRange(8).updateInterval(20).noSave().noSummon().fireImmune());

    /** The Proteção trim's dome (v1.3.0): invisible (only particles), stands where it was raised. Never saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.betterpvp.trim.WardDome>> WARD_DOME = ENTITIES.registerEntityType(
            "ward_dome", com.betterpvp.trim.WardDome::new, MobCategory.MISC,
            builder -> builder.noLootTable().sized(0.5F, 0.5F).clientTrackingRange(8).updateInterval(20).noSave().noSummon().fireImmune());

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
