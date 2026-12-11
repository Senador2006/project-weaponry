package com.betterpvp.gametest;

import java.util.function.Consumer;
import com.betterpvp.BetterPvP;
import com.betterpvp.combat.ParryData;
import com.betterpvp.combat.ParryMechanics;
import com.betterpvp.combat.StealthData;
import com.betterpvp.combat.WeaponRules;
import com.betterpvp.combo.ComboData.Phase;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.combo.ComboEvents;
import com.betterpvp.config.ComboConfig;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.finisher.FinisherManager;
import com.betterpvp.finisher.FinisherType;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModEntities;
import com.betterpvp.config.SwapConfig;
import com.betterpvp.swap.SwapPair;
import com.betterpvp.swap.Swaps;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * What every GameTest class shares: the registration ({@link #test}, {@link #tickingTest}), the
 * waits for the test area, the mock players and the small helpers the tests use.
 */
final class GameTestSupport {
    static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, BetterPvP.MODID);

    static final java.util.List<Registration> TESTS = new java.util.ArrayList<>();

    record Registration(String name, int maxTicks, boolean required) {}

    static void test(String name, int maxTicks, Consumer<GameTestHelper> body) {
        FUNCTIONS.register(name, () -> helper -> whenEntitiesLoaded(helper, body));
        TESTS.add(new Registration(name, maxTicks, true));
    }

    /** A test whose failure is reported but doesn't fail the run (content still being made). */
    static void optionalTest(String name, int maxTicks, Consumer<GameTestHelper> body) {
        FUNCTIONS.register(name, () -> helper -> whenEntitiesLoaded(helper, body));
        TESTS.add(new Registration(name, maxTicks, false));
    }

    /**
     * Runs {@code body} once the chunks of the test's area track entities. On a test's first tick
     * they sometimes don't yet: an entity spawned then isn't found by lookups (targets of the stab,
     * uppercut, Soco Pesado...) and doesn't tick, which made tests fail now and then.
     *
     * <p>The wait is a sequence, not {@code onEachTick}: an {@code onEachTick} runnable runs while
     * GameTestInfo iterates its tick map, and a body that schedules more work from there
     * ({@code onEachTick}, {@code runAfterDelay}) adds to that map mid-iteration and crashes the
     * server now and then (NPE in {@code Object2LongOpenHashMap$MapIterator}). Sequences tick after
     * the map.
     */
    static void whenEntitiesLoaded(GameTestHelper helper, Consumer<GameTestHelper> body) {
        if (entitiesLoaded(helper)) {
            body.accept(helper);
            return;
        }
        long start = helper.getTick();
        helper.startSequence()
                // At most 10 ticks: past that, run anyway (most tests don't need the lookups).
                .thenWaitUntil(() -> helper.assertTrue(entitiesLoaded(helper) || helper.getTick() - start > 10,
                        "waiting for the test area's entities to load"))
                .thenExecute(() -> body.accept(helper));
    }

    /**
     * A test whose own entities must tick (thrown projectiles, the web on the ground): it waits
     * until the whole test area <i>ticks</i> entities, not just has them loaded. Spawned too early,
     * a projectile sits still in a chunk that isn't entity-ticking yet and the test fails at random.
     */
    static void tickingTest(String name, int maxTicks, Consumer<GameTestHelper> body) {
        test(name, maxTicks, helper -> {
            // GameTest only ticks the test's own chunk; the things these tests throw land a few
            // blocks away, sometimes in the next chunk. Force-load (like /forceload) the area.
            forEachAreaChunk(helper, (x, z) -> helper.getLevel().setChunkForced(x, z, true));
            if (entitiesTicking(helper)) {
                body.accept(helper);
                return;
            }
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(entitiesTicking(helper), "waiting for the test area to tick entities"))
                    .thenExecute(() -> body.accept(helper));
        });
    }

    static boolean entitiesTicking(GameTestHelper helper) {
        int y = net.minecraft.util.Mth.floor(helper.getBounds().minY);
        boolean[] ticking = {true};
        forEachAreaChunk(helper, (x, z) -> ticking[0] &= helper.getLevel()
                .isPositionEntityTicking(new net.minecraft.core.BlockPos((x << 4) + 8, y, (z << 4) + 8)));
        return ticking[0];
    }

    /** Every chunk of the test area plus 8 blocks around it. */
    static void forEachAreaChunk(GameTestHelper helper, java.util.function.BiConsumer<Integer, Integer> action) {
        net.minecraft.world.phys.AABB bounds = helper.getBounds().inflate(8.0);
        for (int x = net.minecraft.util.Mth.floor(bounds.minX) >> 4; x <= net.minecraft.util.Mth.floor(bounds.maxX) >> 4; x++) {
            for (int z = net.minecraft.util.Mth.floor(bounds.minZ) >> 4; z <= net.minecraft.util.Mth.floor(bounds.maxZ) >> 4; z++) {
                action.accept(x, z);
            }
        }
    }

    static boolean entitiesLoaded(GameTestHelper helper) {
        // With a margin: tests place things a few blocks past the (tiny) test structure, like the
        // ritual altars at (2, 1, 2), and that can fall in the next chunk over.
        net.minecraft.world.phys.AABB bounds = helper.getBounds().inflate(8.0);
        int minX = net.minecraft.util.Mth.floor(bounds.minX) >> 4;
        int maxX = net.minecraft.util.Mth.floor(bounds.maxX) >> 4;
        int minZ = net.minecraft.util.Mth.floor(bounds.minZ) >> 4;
        int maxZ = net.minecraft.util.Mth.floor(bounds.maxZ) >> 4;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (helper.getLevel().getChunkSource().getChunkNow(x, z) == null
                        || !helper.getLevel().areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }



    static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(id("default"));
        for (Registration test : TESTS) {
            ResourceKey<Consumer<GameTestHelper>> function = ResourceKey.create(Registries.TEST_FUNCTION, id(test.name()));
            event.registerTest(id(test.name()), new FunctionGameTestInstance(function,
                    new TestData<>(environment, Identifier.withDefaultNamespace("empty"), test.maxTicks(), 0, test.required())));
        }
    }

    /** The altar structures (data/betterpvp/structure/<name>.nbt) and the altar each must hold. */
    static final java.util.Map<String, java.util.function.Supplier<net.minecraft.world.level.block.Block>> ALTAR_STRUCTURES =
            new java.util.LinkedHashMap<>();

    static {
        ALTAR_STRUCTURES.put("blood_altar", () -> com.betterpvp.registry.ModBlocks.BLOOD_ALTAR.get());
        ALTAR_STRUCTURES.put("reaper_altar", () -> com.betterpvp.registry.ModBlocks.REAPER_ALTAR.get());
        ALTAR_STRUCTURES.put("abyss_altar", () -> com.betterpvp.registry.ModBlocks.ABYSS_ALTAR.get());
        ALTAR_STRUCTURES.put("royal_altar", () -> com.betterpvp.registry.ModBlocks.ROYAL_ALTAR.get());
        ALTAR_STRUCTURES.put("earth_altar", () -> com.betterpvp.registry.ModBlocks.EARTH_ALTAR.get());
        ALTAR_STRUCTURES.put("thunder_altar", () -> com.betterpvp.registry.ModBlocks.THUNDER_ALTAR.get());
        ALTAR_STRUCTURES.put("echo_altar", () -> com.betterpvp.registry.ModBlocks.ECHO_ALTAR.get());
        ALTAR_STRUCTURES.put("dragon_altar", () -> com.betterpvp.registry.ModBlocks.DRAGON_ALTAR.get());
        ALTAR_STRUCTURES.put("wind_tower", () -> com.betterpvp.registry.ModBlocks.WIND_ALTAR.get());
    }

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(BetterPvP.MODID, path);
    }

    static Husk husk(GameTestHelper helper) {
        return helper.spawnWithNoFreeWill(EntityTypes.HUSK, 1, 1, 1);
    }

    /** A mock player holding an iron sword, ticked once so the mod has seen the sword in the hand. */
    static ServerPlayer swordPlayer(GameTestHelper helper) {
        ServerPlayer player = mockPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        player.doTick();
        return player;
    }

    /** A mock player holding the Rompe-Terra at ({@code x}, 1, {@code z}) of the test, looking +Z, ticked once. */
    static ServerPlayer earthbreakerAt(GameTestHelper helper, double x, double z) {
        ServerPlayer player = mockPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(com.betterpvp.registry.ModItems.EARTHBREAKER.get()));
        net.minecraft.world.phys.Vec3 spot = helper.absoluteVec(new net.minecraft.world.phys.Vec3(x, 1.0, z));
        player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
        player.doTick();
        return player;
    }

    /** Puts {@code player} {@code distance} blocks south (+Z) of {@code target}, looking at its middle. */
    static void aimAt(GameTestHelper helper, ServerPlayer player, LivingEntity target, double distance) {
        player.snapTo(target.getX(), target.getY(), target.getZ() + distance, 180.0F, 0.0F);
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.getBoundingBox().getCenter());
    }

    /** Drops every offering of {@code ritual} on top of the altar at {@code altar}, floating so they stay. */
    static void dropOfferings(GameTestHelper helper, net.minecraft.core.BlockPos altar, com.betterpvp.altar.AltarRitual ritual) {
        for (var offering : ritual.offerings()) {
            ItemStack stack = new ItemStack(offering.item().items().findFirst().orElseThrow(), offering.count());
            var entity = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(),
                    altar.getX() + 0.5, altar.getY() + 1.1, altar.getZ() + 0.5, stack);
            entity.setNoGravity(true);
            entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            helper.getLevel().addFreshEntity(entity);
        }
    }

    /** An arrow shot from the crossbow in {@code player}'s main hand, where it looks (it may not join the world: a wave). */
    static net.minecraft.world.entity.projectile.arrow.Arrow sonicArrow(GameTestHelper helper, ServerPlayer player) {
        var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW),
                player.getMainHandItem().copy());
        arrow.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 3.15F, 0.0F);
        helper.getLevel().addFreshEntity(arrow);
        return arrow;
    }

    /** A mock player with {@code main} and {@code off} in the hands, ticked once. */
    static ServerPlayer holding(GameTestHelper helper, net.minecraft.world.item.Item main, net.minecraft.world.item.Item off) {
        ServerPlayer player = mockPlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(main));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(off));
        player.doTick();
        return player;
    }

    /** {@code player} parries a melee hit from {@code attacker} (fed straight to the damage event, like the parry test). */
    static void parryHit(ServerPlayer player, LivingEntity attacker) {
        ParryMechanics.tryParry(player);
        NeoForge.EVENT_BUS.post(new LivingIncomingDamageEvent(player,
                new DamageContainer(player.damageSources().mobAttack(attacker), 4.0F)));
    }

    /** Puts {@code player} 2.5 blocks south of {@code target}, looking straight at it. */
    static void facing(ServerPlayer player, net.minecraft.world.entity.Entity target) {
        player.snapTo(target.getX(), target.getY(), target.getZ() + 2.5, 180.0F, 0.0F);
        player.setYHeadRot(180.0F);
    }

    /** A full-charge sword attack on {@code target}: opens the Ruptura window. */
    static void openRupture(ServerPlayer player, Husk target) {
        player.attackStrengthTicker = 100;
        NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, target));
    }

    /**
     * Runs {@code body} (then succeeds) once {@code entity} is tracked by the level: on the first
     * tick of a test its chunk may not have registered the entities yet, so lookups miss them.
     */
    static void whenTracked(GameTestHelper helper, net.minecraft.world.entity.Entity entity, Runnable body) {
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getLevel().getEntity(entity.getId()) == entity, "waiting for the entity to be tracked");
            body.run();
        });
    }

    /** Switches to a mace with Breach I (the only one that closes Ruptura) and lets a tick pass. */
    static void switchToBreachMace(GameTestHelper helper, ServerPlayer player) {
        ItemStack mace = new ItemStack(Items.MACE);
        mace.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.BREACH), 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, mace);
        player.doTick();
    }

    /** A trident thrown from {@code player}'s off hand (Gladiador), not yet in the level. */
    static net.minecraft.world.entity.projectile.arrow.ThrownTrident gladiatorTrident(GameTestHelper helper, ServerPlayer player) {
        var trident = new net.minecraft.world.entity.projectile.arrow.ThrownTrident(helper.getLevel(), player, new ItemStack(Items.TRIDENT));
        com.betterpvp.combat.Gladiator.markThrow(player, trident);
        return trident;
    }

    /** Switches the main hand and lets a tick pass (vanilla resets the charge then). */
    static void switchTo(ServerPlayer player, net.minecraft.world.item.Item item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        player.doTick();
    }

    /** What the server does with a spear jab (the STAB player action). */
    static void jab(ServerPlayer player) {
        net.minecraft.world.item.component.PiercingWeapon piercing =
                player.getMainHandItem().get(net.minecraft.core.component.DataComponents.PIERCING_WEAPON);
        if (piercing != null) {
            piercing.attack(player, EquipmentSlot.MAINHAND);
        }
    }

    /**
     * Puts {@code attacker} 2 blocks from {@code target} at {@code degrees} off where the target
     * faces (0 = in front, 180 = behind) and asks whether that is its back.
     */
    static boolean behindAt(LivingEntity target, LivingEntity attacker, double degrees) {
        double facing = Math.toRadians(target.yBodyRot);
        double angle = facing + Math.toRadians(degrees);
        attacker.setPos(target.getX() - Math.sin(angle) * 2.0, target.getY(), target.getZ() + Math.cos(angle) * 2.0);
        return com.betterpvp.combat.Backstab.isBehind(target, attacker);
    }

    static StealthData stealth(ServerPlayer player) {
        return com.betterpvp.combat.Stealth.data(player);
    }

    /** Ticks the stealth for a full charge with whatever the player is doing. */
    static void chargeStealth(ServerPlayer player) {
        for (int i = 0; i < ServerConfig.STEALTH_CHARGE_TICKS.getAsInt(); i++) {
            com.betterpvp.combat.Stealth.tick(player);
        }
    }

    /** A mock player with an iron dagger, crouched until invisible. */
    static ServerPlayer stealthed(GameTestHelper helper) {
        ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), Items.AIR);
        player.setShiftKeyDown(true);
        chargeStealth(player);
        helper.assertTrue(stealth(player).is(StealthData.Phase.ACTIVE), "the player should be invisible");
        return player;
    }

    static Holder<net.minecraft.world.item.enchantment.Enchantment> enchantment(GameTestHelper helper,
            ResourceKey<net.minecraft.world.item.enchantment.Enchantment> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    /** Damage a melee hit of {@code amount} from {@code attacker} ends up with after the mod's incoming-damage rules. */
    static float incomingDamage(LivingEntity target, ServerPlayer attacker, float amount) {
        LivingIncomingDamageEvent event = new LivingIncomingDamageEvent(target,
                new DamageContainer(attacker.damageSources().playerAttack(attacker), amount));
        NeoForge.EVENT_BUS.post(event);
        return event.getAmount();
    }

    /** A real stab (right click) on {@code target} at full health and with no stab cooldown; returns the health it took. */
    static float stabDamage(ServerPlayer player, LivingEntity target) {
        player.getData(ModAttachments.COMBAT).stabReadyAt = 0L;
        target.setHealth(target.getMaxHealth());
        target.invulnerableTime = 0;
        float before = target.getHealth();
        com.betterpvp.combat.ServerCombat.doStab(player);
        return before - target.getHealth();
    }

    /** Whether a sound played at {@code at} gets cancelled. */
    static boolean stepCancelled(GameTestHelper helper, net.minecraft.world.phys.Vec3 at, Holder<net.minecraft.sounds.SoundEvent> sound) {
        return NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.PlayLevelSoundEvent.AtPosition(helper.getLevel(), at, sound,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.15F, 1.0F)).isCanceled();
    }

    /** A full dagger hit on {@code target} as far as the combo counter sees it (the damage event). */
    static void dealHit(GameTestHelper helper, LivingEntity target, ServerPlayer attacker) {
        NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(target,
                new DamageContainer(attacker.damageSources().playerAttack(attacker), 4.0F)));
    }

    /** Counts the dagger combo up to its perk. */
    static void startDaggerPerk(ServerPlayer player, LivingEntity target) {
        for (int i = 0; i < ComboConfig.get(ComboType.DAGGER).hits().get(); i++) {
            Combos.hit(player, ComboType.DAGGER, target);
        }
    }

    static ItemStack lungeSpear(GameTestHelper helper) {
        ItemStack spear = new ItemStack(Items.IRON_SPEAR);
        spear.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LUNGE), 1);
        return spear;
    }


    /**
     * A mock server player placed in the test's level (on the server's player list, with a
     * connection to nowhere), so it ticks, gets packets and is seen by lookups. The same thing
     * vanilla's {@code makeMockServerPlayerInLevel} does; that one is marked for removal, so the
     * mod keeps its own copy.
     */
    static ServerPlayer mockPlayer(GameTestHelper helper) {
        return mockPlayer(helper, "test-mock-player");
    }

    /** A mock player with its own name (teams go by the name, so two of them can be on a team alone). */
    static ServerPlayer mockPlayer(GameTestHelper helper, String name) {
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), name), false);
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public net.minecraft.world.level.GameType gameMode() {
                return net.minecraft.world.level.GameType.CREATIVE;
            }
        };
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        return player;
    }

    private GameTestSupport() {}
}
