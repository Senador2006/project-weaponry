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
 * Automated checks of the server-side rules (run with {@code gradlew runGameTestServer}, or
 * {@code /test runall} in game). Each test is a plain function; positions are relative to the
 * test's spot in the GameTest world.
 */
public final class BetterPvPGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, BetterPvP.MODID);

    private static final java.util.List<Registration> TESTS = new java.util.ArrayList<>();

    private record Registration(String name, int maxTicks, boolean required) {}

    private static void test(String name, int maxTicks, Consumer<GameTestHelper> body) {
        FUNCTIONS.register(name, () -> helper -> whenEntitiesLoaded(helper, body));
        TESTS.add(new Registration(name, maxTicks, true));
    }

    /** A test whose failure is reported but doesn't fail the run (content still being made). */
    private static void optionalTest(String name, int maxTicks, Consumer<GameTestHelper> body) {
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
    private static void whenEntitiesLoaded(GameTestHelper helper, Consumer<GameTestHelper> body) {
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
    private static void tickingTest(String name, int maxTicks, Consumer<GameTestHelper> body) {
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

    private static boolean entitiesTicking(GameTestHelper helper) {
        int y = net.minecraft.util.Mth.floor(helper.getBounds().minY);
        boolean[] ticking = {true};
        forEachAreaChunk(helper, (x, z) -> ticking[0] &= helper.getLevel()
                .isPositionEntityTicking(new net.minecraft.core.BlockPos((x << 4) + 8, y, (z << 4) + 8)));
        return ticking[0];
    }

    /** Every chunk of the test area plus 8 blocks around it. */
    private static void forEachAreaChunk(GameTestHelper helper, java.util.function.BiConsumer<Integer, Integer> action) {
        net.minecraft.world.phys.AABB bounds = helper.getBounds().inflate(8.0);
        for (int x = net.minecraft.util.Mth.floor(bounds.minX) >> 4; x <= net.minecraft.util.Mth.floor(bounds.maxX) >> 4; x++) {
            for (int z = net.minecraft.util.Mth.floor(bounds.minZ) >> 4; z <= net.minecraft.util.Mth.floor(bounds.maxZ) >> 4; z++) {
                action.accept(x, z);
            }
        }
    }

    private static boolean entitiesLoaded(GameTestHelper helper) {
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

    public static void register(IEventBus modBus) {
        // ------------------------------------------------------------ combos
        test("combo_full_starts_perk", 20, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            Husk husk = husk(helper);
            int hits = ComboConfig.get(ComboType.SWORD).hits().get();
            for (int i = 0; i < hits; i++) {
                Combos.hit(player, ComboType.SWORD, husk);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.SWORD), "the sword perk should be active after " + hits + " hits");
            helper.succeed();
        });

        test("combo_interruptible_resets_on_damage", 20, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            Husk husk = husk(helper);
            Combos.hit(player, ComboType.SWORD, husk);
            Combos.hit(player, ComboType.MACE, husk);
            Combos.interruptAll(player);
            helper.assertTrue(Combos.data(player).count(ComboType.SWORD) == 0, "taking damage should reset the sword combo");
            helper.assertTrue(Combos.data(player).count(ComboType.MACE) == 1, "the mace combo is not interruptible");
            helper.succeed();
        });

        test("combo_perk_ends_into_reload", 20, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.AXE).hits().get(); i++) {
                Combos.hit(player, ComboType.AXE, husk);
            }
            Combos.endPerkNow(player, ComboType.AXE);
            helper.assertTrue(Combos.data(player).phase(ComboType.AXE) == Phase.RELOAD, "after the perk comes the Reload Time");
            Combos.hit(player, ComboType.AXE, husk);
            helper.assertTrue(Combos.data(player).count(ComboType.AXE) == 0, "no counting during the Reload Time");
            helper.succeed();
        });

        // ------------------------------------------------------------ spear: lunge detection
        test("lunge_counts_a_jab", 20, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            player.setItemInHand(InteractionHand.MAIN_HAND, lungeSpear(helper));
            player.doTick();
            jab(player);
            player.doTick();
            helper.assertTrue(Combos.data(player).count(ComboType.SPEAR_LUNGE) == 1, "a jab with Lunge should count as one lunge");
            helper.succeed();
        });

        test("lunge_counts_when_swapped_same_tick", 20, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            player.setItemInHand(InteractionHand.MAIN_HAND, lungeSpear(helper));
            player.doTick();
            jab(player);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MACE)); // Quick Swap, same tick
            player.doTick();
            helper.assertTrue(Combos.data(player).count(ComboType.SPEAR_LUNGE) == 1, "the lunge counts even if the spear left the hand");
            helper.assertTrue(com.betterpvp.combat.SpearMechanics.lastLunge(player) == helper.getLevel().getGameTime(),
                    "the lunge's tick is remembered for the swaps");
            helper.succeed();
        });

        test("lunge_needs_the_enchantment", 20, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SPEAR)); // no Lunge
            player.doTick();
            jab(player);
            player.doTick();
            helper.assertTrue(Combos.data(player).count(ComboType.SPEAR_LUNGE) == 0, "a jab without Lunge is not a lunge");
            helper.succeed();
        });

        test("lunge_ignores_item_swap", 20, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            player.doTick();
            player.setItemInHand(InteractionHand.MAIN_HAND, lungeSpear(helper)); // switching to the spear
            player.resetAttackStrengthTicker();
            player.swing(InteractionHand.MAIN_HAND);
            player.doTick();
            helper.assertTrue(Combos.data(player).count(ComboType.SPEAR_LUNGE) == 0, "switching to the spear is not a lunge");
            helper.succeed();
        });

        // ------------------------------------------------------------ parry
        test("parry_success_freezes_attacker", 40, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            Husk husk = husk(helper);
            helper.assertTrue(ParryMechanics.tryParry(player), "the parry window should open");
            // A mock player is invulnerable until its (missing) client loads, so the hit is fed
            // straight to the damage event the real hurt code fires.
            LivingIncomingDamageEvent hit = NeoForge.EVENT_BUS.post(new LivingIncomingDamageEvent(player,
                    new DamageContainer(player.damageSources().mobAttack(husk), 4.0F)));
            helper.assertTrue(hit.isCanceled(), "a melee hit inside the window is parried (cancelled)");
            ParryData data = ParryMechanics.data(player);
            long now = helper.getLevel().getGameTime();
            helper.assertTrue(data.cooldownEnd - now == ServerConfig.PARRY_RELOAD_SUCCESS.getAsInt(), "success: the long Reload Time");
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(husk.hasData(ModAttachments.FROZEN_UNTIL)
                        && husk.getData(ModAttachments.FROZEN_UNTIL) > helper.getLevel().getGameTime(), "the attacker is frozen");
                helper.succeed();
            });
        });

        test("riposte_crit_after_parry", 40, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_SWORD, Items.AIR);
            Husk husk = husk(helper);
            parryHit(player, husk);
            facing(player, husk);
            player.attackStrengthTicker = 100;
            float before = husk.getHealth();
            player.attack(husk);
            // Iron sword (6) as a crit (x1.5), minus the husk's 2 armor: about 8.3 (a plain hit is about 5.5).
            helper.assertTrue(before - husk.getHealth() > 7.0F, "the riposte is a crit (took " + (before - husk.getHealth()) + ")");
            helper.assertTrue(ParryMechanics.data(player).riposteTarget == -1, "the riposte is used up");
            helper.succeed();
        });

        test("riposte_counts_for_guardian", 40, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_SWORD, Items.SHIELD);
            Husk husk = husk(helper);
            parryHit(player, husk);
            facing(player, husk);
            player.attackStrengthTicker = 100;
            player.attack(husk);
            helper.assertTrue(Combos.data(player).count(ComboType.GUARDIAN) == 1, "with Guardião the riposte is a counter-attack");
            helper.succeed();
        });

        test("parry_miss_short_reload", 40, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            helper.assertTrue(ParryMechanics.tryParry(player), "the parry window should open");
            helper.assertFalse(ParryMechanics.tryParry(player), "no second window while one is open");
            helper.runAfterDelay(ServerConfig.PARRY_WINDOW.getAsInt() + 2, () -> {
                ParryData data = ParryMechanics.data(player);
                helper.assertTrue(data.isReloading(helper.getLevel().getGameTime()), "a miss starts the Reload Time");
                helper.assertTrue(data.cooldownTotal == ServerConfig.PARRY_RELOAD_MISS.getAsInt(), "miss: the short Reload Time");
                helper.succeed();
            });
        });

        // ------------------------------------------------------------ heavy attack and finisher
        test("heavy_attack_multipliers", 5, helper -> {
            helper.assertTrue(WeaponRules.heavyMultiplier(1.0F) >= 1.5F, "a full charge must beat an axe crit (x1.5)");
            helper.assertTrue(WeaponRules.heavyMultiplier(0.0F) == 0.0F, "releasing too early cancels the heavy attack");
            helper.succeed();
        });

        test("finisher_kills_weak_target", 160, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            Husk husk = husk(helper);
            husk.setHealth(1.0F);
            helper.assertTrue(FinisherManager.preview(player, husk, FinisherType.SWORD, null), "the finisher should start");
            helper.succeedWhen(() -> helper.assertFalse(husk.isAlive(), "the target dies at the end of the cutscene"));
        });

        test("finisher_totem_cancels", 20, helper -> {
            ServerPlayer player = swordPlayer(helper);
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.SWORD).hits().get(); i++) {
                Combos.hit(player, ComboType.SWORD, husk);
            }
            husk.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            husk.setHealth(2.0F);
            helper.assertTrue(FinisherManager.canFinish(player, husk), "a weak target with the sword perk on is finishable");
            AttackEntityEvent attack = new AttackEntityEvent(player, husk);
            NeoForge.EVENT_BUS.post(attack);
            helper.assertFalse(FinisherManager.isInFinisher(husk), "the totem cancels the finisher");
            helper.assertTrue(attack.isCanceled(), "and the hit that would have started it");
            helper.assertTrue(husk.getMainHandItem().isEmpty(), "the totem is used up");
            helper.assertTrue(husk.isAlive() && husk.getHealth() == 2.0F, "without changing the health");
            helper.assertTrue(husk.hasEffect(net.minecraft.world.effect.MobEffects.ABSORPTION), "with the totem's effects");
            helper.assertFalse(FinisherManager.canFinish(player, husk), "and no finisher for a while, even below the threshold");
            husk.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1.0F);
            helper.assertTrue(husk.getAbsorptionAmount() < 8.0F || husk.getHealth() < 2.0F, "damage still hurts it");
            husk.setData(ModAttachments.FINISHER_IMMUNE_UNTIL, helper.getLevel().getGameTime()); // the 3 s are over
            helper.assertTrue(FinisherManager.canFinish(player, husk), "then it can be finished again");
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, husk));
            helper.assertTrue(FinisherManager.isInFinisher(husk), "and with no totem left, the finisher starts");
            helper.succeed();
        });

        test("mobs_spawn_with_new_weapons", 20, helper -> {
            net.minecraft.world.entity.monster.zombie.Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, 1, 1, 1);
            net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(42L);
            java.util.Set<net.minecraft.world.item.Item> seen = new java.util.HashSet<>();
            for (int i = 0; i < 300; i++) {
                zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                com.betterpvp.combat.MobSpawnWeapons.roll(zombie, random);
                seen.add(zombie.getMainHandItem().getItem());
            }
            helper.assertTrue(seen.contains(Items.IRON_SWORD), "the vanilla weapon stays in the list");
            helper.assertTrue(seen.contains(com.betterpvp.registry.ModItems.IRON_DAGGER.get())
                    && seen.contains(com.betterpvp.registry.ModItems.IRON_SCYTHE.get())
                    && seen.contains(com.betterpvp.registry.ModItems.IRON_GLOVE.get()), "the iron dagger, scythe and glove join it: " + seen);
            helper.assertTrue(seen.size() == 4, "and nothing else comes out of a sword: " + seen);
            zombie.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            helper.assertFalse(com.betterpvp.combat.MobSpawnWeapons.roll(zombie, random), "a zombie without a weapon stays without one");
            zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
            helper.assertFalse(com.betterpvp.combat.MobSpawnWeapons.roll(zombie, random), "items outside the list are left alone");
            helper.succeed();
        });

        test("every_item_has_recipe", 20, helper -> {
            var server = helper.getLevel().getServer();
            int checked = 0;
            for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
                Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
                if (!id.getNamespace().equals(BetterPvP.MODID)) {
                    continue;
                }
                if (id.getPath().endsWith("_altar")) {
                    continue; // the ritual altars: only found in the world (their structures)
                }
                if (item == com.betterpvp.registry.ModItems.ALTAR_COMPASS.get()) {
                    continue; // only in structure chests, never crafted (altar_compass_not_craftable)
                }
                if (com.betterpvp.altar.AltarRituals.all().values().stream().anyMatch(r -> r.result().value() == item)) {
                    checked++;
                    continue; // made at the Altar de Sangue (v0.4.0)
                }
                checked++;
                // Crafted (betterpvp:<item>) or, for netherite, upgraded at the smithing table (<item>_smithing).
                Identifier recipe = null;
                for (String path : new String[] {id.getPath(), id.getPath() + "_smithing"}) {
                    Identifier candidate = Identifier.fromNamespaceAndPath(BetterPvP.MODID, path);
                    if (server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, candidate)).isPresent()) {
                        recipe = candidate;
                    }
                }
                helper.assertTrue(recipe != null, id + " has no loaded recipe");
                Identifier recipeId = recipe;
                boolean unlocked = false;
                for (var advancement : server.getAdvancements().getAllAdvancements()) {
                    if (advancement.value().rewards().recipes().stream().anyMatch(key -> key.identifier().equals(recipeId))) {
                        unlocked = true;
                    }
                }
                helper.assertTrue(unlocked, recipe + " is never unlocked, so it isn't in the recipe book");
            }
            helper.assertTrue(checked >= 23, "all the mod's items were checked (" + checked + ")");
            helper.succeed();
        });

        // ------------------------------------------------------------ training dummy (v0.2.0)
        test("training_dummy_survives_lethal_hit", 20, helper -> {
            TrainingDummy dummy = helper.spawn(ModEntities.TRAINING_DUMMY.get(), 1, 1, 1);
            dummy.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1000.0F);
            helper.assertTrue(dummy.isAlive(), "the dummy never dies");
            helper.assertTrue(dummy.getHealth() == dummy.getMaxHealth(), "a lethal hit puts it back to full health");
            helper.assertFalse(dummy.readout().isEmpty(), "the hit is shown above it");
            helper.succeed();
        });

        test("training_dummy_uses_totem", 20, helper -> {
            TrainingDummy dummy = helper.spawn(ModEntities.TRAINING_DUMMY.get(), 1, 1, 1);
            dummy.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            dummy.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1000.0F);
            helper.assertTrue(dummy.getMainHandItem().isEmpty(), "the lethal hit uses the totem up");
            helper.assertTrue(dummy.isAlive() && dummy.getHealth() > 0.0F && dummy.getHealth() < dummy.getMaxHealth(),
                    "the totem leaves it at low health, like a player (health " + dummy.getHealth() + ")");
            helper.assertTrue(dummy.hasEffect(net.minecraft.world.effect.MobEffects.ABSORPTION), "with the totem's effects");
            dummy.invulnerableTime = 0;
            dummy.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1000.0F);
            helper.assertTrue(dummy.isAlive() && dummy.getHealth() == dummy.getMaxHealth(), "without a totem it never dies, as before");
            helper.succeed();
        });

        test("training_dummy_resets_after_idle", TrainingDummy.RESET_TICKS + 100, helper -> {
            TrainingDummy dummy = helper.spawn(ModEntities.TRAINING_DUMMY.get(), 1, 1, 1);
            dummy.setAnchor(dummy.position(), 0.0F);
            dummy.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 5.0F);
            helper.assertTrue(dummy.getHealth() < dummy.getMaxHealth(), "the hit should hurt it");
            dummy.setPos(dummy.position().add(0.0, 0.0, 1.0)); // knocked away
            helper.succeedWhen(() -> {
                helper.assertTrue(dummy.getHealth() == dummy.getMaxHealth(), "full health after the idle time (health "
                        + dummy.getHealth() + ", last damage " + (dummy.getLastDamageSource() == null ? "none"
                        : dummy.getLastDamageSource().getMsgId()) + ")");
                helper.assertTrue(dummy.position().distanceTo(dummy.anchor()) < 0.1, "back on its spot");
            });
        });

        // ------------------------------------------------------------ quick swap (v0.2.0)
        test("swap_carries_charge_in_window", 20, helper -> {
            ServerPlayer player = swordPlayer(helper);
            Husk husk = husk(helper);
            openRupture(player, husk);
            switchToBreachMace(helper, player); // vanilla zeroes the charge on the switch
            helper.assertTrue(player.getAttackStrengthScale(0.5F) < 0.5F, "the switch should have reset the charge");
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, husk));
            helper.assertTrue(player.getAttackStrengthScale(0.5F) >= 1.0F, "the mace hit carries the sword's full charge");
            helper.succeed();
        });

        test("swap_no_charge_outside_window", 20, helper -> {
            ServerPlayer player = swordPlayer(helper);
            Husk husk = husk(helper);
            openRupture(player, husk);
            Swaps.data(player).openTick[SwapPair.RUPTURE.ordinal()] -= SwapConfig.window(SwapPair.RUPTURE) + 1; // window over
            switchToBreachMace(helper, player);
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, husk));
            helper.assertTrue(player.getAttackStrengthScale(0.5F) < 0.5F, "after the window the charge is not carried");
            helper.succeed();
        });

        test("swap_unlisted_pair_blocked", 20, helper -> {
            helper.assertTrue(SwapConfig.vanillaSwap() == SwapConfig.VanillaSwap.REPLACE, "default mode is REPLACE");
            ServerPlayer player = swordPlayer(helper);
            Husk husk = husk(helper);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TRIDENT)); // same tick as the attack
            player.attackStrengthTicker = 100;
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, husk));
            helper.assertTrue(player.getAttackStrengthScale(0.5F) < 0.1F, "a 1-tick swap outside the pairs loses the charge");
            helper.succeed();
        });

        test("swap_effect_reload", 20, helper -> {
            ServerPlayer player = swordPlayer(helper);
            Husk husk = husk(helper);
            openRupture(player, husk);
            switchToBreachMace(helper, player);
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, husk));
            long now = helper.getLevel().getGameTime();
            helper.assertTrue(Swaps.data(player).isReloading(SwapPair.RUPTURE, now), "the effect starts the pair's Reload Time");
            switchTo(player, Items.IRON_SWORD);
            openRupture(player, husk);
            switchToBreachMace(helper, player);
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, husk));
            helper.assertFalse(Swaps.data(player).pendingEffect, "no effect during the Reload Time");
            helper.assertTrue(player.getAttackStrengthScale(0.5F) >= 1.0F, "but the charge is still carried");
            helper.succeed();
        });

        test("swap_bypasses_opening_iframes", 20, helper -> {
            ServerPlayer player = swordPlayer(helper);
            Husk husk = husk(helper);
            openRupture(player, husk);
            husk.invulnerableTime = 20; // left by the sword hit
            switchToBreachMace(helper, player);
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, husk));
            helper.assertTrue(husk.invulnerableTime == 0, "the swap hit ignores the opening's i-frames");
            helper.succeed();
        });

        test("swap_adds_combo_bonus", 20, helper -> {
            ServerPlayer player = swordPlayer(helper);
            Husk husk = husk(helper);
            openRupture(player, husk);
            switchToBreachMace(helper, player);
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, husk));
            husk.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2.0F);
            helper.assertTrue(Combos.data(player).count(ComboType.MACE) == SwapConfig.comboBonus(),
                    "the swap hit counts " + SwapConfig.comboBonus() + " for the mace combo");
            helper.succeed();
        });

        test("rupture_ignores_armor", 20, helper -> {
            ServerPlayer player = swordPlayer(helper);
            Husk plain = husk(helper);
            Husk ruptured = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 3, 1, 1);
            for (Husk husk : new Husk[] {plain, ruptured}) {
                husk.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
                husk.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
            }
            // The armor's attributes apply on the husks' next tick (it can take a few on the test's first ticks).
            boolean[] done = {false};
            helper.onEachTick(() -> {
                if (done[0] || plain.getArmorValue() <= 10 || ruptured.getArmorValue() <= 10) { // husks have 2 of their own
                    return;
                }
                done[0] = true; // once: later hits would fall in the i-frames
                openRupture(player, ruptured);
                switchToBreachMace(helper, player);
                NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, ruptured));
                float before = plain.getHealth();
                plain.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 10.0F);
                ruptured.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 10.0F);
                float plainLoss = before - plain.getHealth();
                float rupturedLoss = before - ruptured.getHealth();
                helper.assertTrue(plainLoss < 8.0F, "the netherite should reduce the plain hit (" + plainLoss + ")");
                helper.assertTrue(rupturedLoss > plainLoss + 0.5F, "Ruptura should go through part of the armor ("
                        + rupturedLoss + " vs " + plainLoss + ")");
                helper.succeed();
            });
        });

        test("swap_min_gap_between_effects", 20, helper -> {
            ServerPlayer player = swordPlayer(helper);
            Husk husk = husk(helper);
            openRupture(player, husk);
            switchToBreachMace(helper, player);
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, husk)); // Ruptura's effect
            Swaps.open(player, SwapPair.GUARD_BREAK, 1.0F, husk);
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, husk)); // another pair, same tick
            helper.assertTrue(Swaps.data(player).pendingPair == SwapPair.GUARD_BREAK, "the second hit is a Quebra-Guarda swap");
            helper.assertFalse(Swaps.data(player).pendingEffect, "but no second effect within minTicksBetweenEffects");
            helper.succeed();
        });

        test("guard_break_stuns_blocker", 20, helper -> {
            ServerPlayer player = swordPlayer(helper);
            Husk husk = husk(helper);
            switchTo(player, Items.IRON_AXE);
            Swaps.open(player, SwapPair.GUARD_BREAK, 1.0F, husk); // the axe disabled its shield
            switchTo(player, Items.MACE);
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, husk));
            husk.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2.0F);
            helper.assertTrue(com.betterpvp.combat.Stun.isStunned(husk), "the mace hit stuns");
            helper.succeed();
        });

        test("rupture_needs_breach", 20, helper -> {
            ServerPlayer player = swordPlayer(helper);
            Husk husk = husk(helper);
            openRupture(player, husk);
            switchTo(player, Items.MACE); // no Breach
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, husk));
            helper.assertTrue(Swaps.data(player).pendingPair != SwapPair.RUPTURE, "a mace without Breach doesn't close Ruptura");
            helper.assertTrue(player.getAttackStrengthScale(0.5F) < 0.5F, "nor carry the sword's charge");
            helper.succeed();
        });

        test("meteor_charge_opens", 20, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            Husk husk = husk(helper);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SPEAR));
            player.doTick();
            player.startUsingItem(InteractionHand.MAIN_HAND); // charging
            husk.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2.0F); // the charge lands
            switchTo(player, Items.MACE);
            player.resetFallDistance();
            husk.invulnerableTime = 20;
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, husk));
            double expected = Math.min(SwapConfig.meteorMaxFall(), SwapConfig.meteorChargeFall());
            helper.assertTrue(Swaps.data(player).pendingPair == SwapPair.METEOR, "the charge opens Meteoro");
            helper.assertTrue(Math.abs(player.fallDistance - expected) < 0.01, "the charge is worth " + expected
                    + " blocks of fall (got " + player.fallDistance + ")");
            helper.assertTrue(husk.invulnerableTime == 0, "and the mace ignores the charge's i-frames");
            helper.succeed();
        });

        test("meteor_lunge_counts_as_fall", 20, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            Husk husk = husk(helper);
            player.setItemInHand(InteractionHand.MAIN_HAND, lungeSpear(helper));
            player.doTick();
            jab(player); // Lunge I opens Meteoro
            switchTo(player, Items.MACE);
            player.resetFallDistance();
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, husk));
            double expected = Math.min(SwapConfig.meteorMaxFall(), 1.5 + SwapConfig.meteorFallPerLevel());
            helper.assertTrue(Math.abs(player.fallDistance - expected) < 0.01, "the lunge is worth " + expected
                    + " blocks of fall (got " + player.fallDistance + ")");
            helper.succeed();
        });

        test("reach_swap_extends_sword", 20, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            Husk husk = husk(helper);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SPEAR));
            player.doTick();
            double before = player.entityInteractionRange();
            husk.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1.0F); // a jab that lands
            helper.assertTrue(Math.abs(player.entityInteractionRange() - before - SwapConfig.reachBonus()) < 0.01,
                    "the jab opens Alcance: +" + SwapConfig.reachBonus() + " reach");
            switchTo(player, Items.IRON_SWORD);
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, husk));
            helper.assertTrue(Math.abs(player.entityInteractionRange() - before) < 0.01, "the bonus ends with the sword hit");
            helper.succeed();
        });

        test("gladiator_harpoon_after_pull", 20, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_SWORD, Items.TRIDENT);
            Husk husk = husk(helper);
            helper.assertTrue(com.betterpvp.combat.Gladiator.isGladiator(player), "sword + off-hand trident is Gladiador");
            helper.assertTrue(ComboEvents.meleeCombo(player) == null, "plain sword hits don't count for the sword combo");
            net.minecraft.world.entity.projectile.arrow.ThrownTrident trident = gladiatorTrident(helper, player);
            com.betterpvp.combat.Gladiator.onPull(player, husk, trident); // what the Pull does
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, husk));
            husk.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2.0F);
            helper.assertTrue(com.betterpvp.combat.Stun.isStunned(husk), "the pulled target is stunned");
            helper.assertTrue(Combos.data(player).count(ComboType.GLADIATOR) == 1, "an Arpão counts for Gladiador");
            // A second Pull right away: the Arpão is reloading.
            husk.invulnerableTime = 0;
            com.betterpvp.combat.Gladiator.onPull(player, husk, trident);
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, husk));
            husk.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 2.0F);
            helper.assertTrue(Combos.data(player).count(ComboType.GLADIATOR) == 1, "no Arpão during its reload");
            helper.succeed();
        });

        test("gladiator_trident_returns_to_offhand", 20, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_SWORD, Items.AIR);
            net.minecraft.world.entity.projectile.arrow.ThrownTrident trident = gladiatorTrident(helper, player);
            helper.getLevel().addFreshEntity(trident);
            whenTracked(helper, trident, () -> {
                helper.assertTrue(com.betterpvp.combat.Gladiator.isGladiator(player), "still Gladiador while the trident is out");
                player.getInventory().setItem(5, trident.getWeaponItem().copy()); // what the pickup does
                trident.discard();
                helper.assertTrue(player.getOffhandItem().is(Items.TRIDENT), "the trident is back in the off hand");
                helper.assertTrue(player.getInventory().getItem(5).isEmpty(), "and not left in the inventory");
            });
        });

        test("gladiator_stab_needs_sneak", 20, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_SWORD, Items.TRIDENT);
            com.betterpvp.combat.CombatState state = player.getData(ModAttachments.COMBAT);
            helper.assertFalse(WeaponRules.canStab(player, state, 0), "the right click throws the trident");
            player.setShiftKeyDown(true);
            helper.assertTrue(WeaponRules.canStab(player, state, 0), "Shift + right click stabs");
            helper.succeed();
        });

        test("gladiator_perk_returns_trident", 20, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_SWORD, Items.AIR);
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.GLADIATOR).hits().get(); i++) {
                Combos.hit(player, ComboType.GLADIATOR, husk);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.GLADIATOR), "the Maré perk is on");
            net.minecraft.world.entity.projectile.arrow.ThrownTrident trident = gladiatorTrident(helper, player);
            helper.getLevel().addFreshEntity(trident);
            com.betterpvp.combat.Gladiator.onPull(player, husk, trident);
            helper.assertTrue(player.getOffhandItem().is(Items.TRIDENT), "Maré: the trident is back in the hand at once");
            helper.assertTrue(trident.isRemoved(), "and the thrown one is gone");
            helper.succeed();
        });

        test("boarding_instant_heavy", 20, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            Husk plain = husk(helper);
            Husk boarded = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 3, 1, 1);
            switchTo(player, Items.CROSSBOW);
            Swaps.open(player, SwapPair.BOARDING, 1.0F, null); // arrived with the grappling hook
            switchTo(player, Items.IRON_AXE);
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, boarded));
            float before = plain.getHealth();
            plain.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4.0F);
            boarded.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4.0F);
            float ratio = (before - boarded.getHealth()) / (before - plain.getHealth());
            helper.assertTrue(Math.abs(ratio - WeaponRules.heavyMultiplier(1.0F)) < 0.15F,
                    "the axe hit is a full heavy attack (x" + ratio + ")");
            helper.assertTrue(Combos.data(player).count(ComboType.AXE) == SwapConfig.comboBonus(), "it counts for the axe combo");
            helper.succeed();
        });

        // ------------------------------------------------------------ duplas: Guardião and Muralha (v0.2.0)
        test("guardian_combo_priority", 20, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_SWORD, Items.SHIELD);
            helper.assertTrue(WeaponRules.isGuardian(player), "sword + shield is Guardião");
            helper.assertTrue(ComboEvents.meleeCombo(player) == null, "plain sword hits don't count for the sword combo");
            helper.succeed();
        });

        test("guardian_counter_after_block", 20, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_SWORD, Items.SHIELD);
            Husk husk = husk(helper);
            facing(player, husk);
            player.setShiftKeyDown(true); // with a shield the stab is Shift + right click
            player.getData(ModAttachments.COMBAT).lastBlockTick = helper.getLevel().getGameTime(); // just blocked a hit
            com.betterpvp.combat.ServerCombat.doStab(player);
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "the counter-attack should hit");
            helper.assertTrue(Combos.data(player).count(ComboType.GUARDIAN) == 1, "a counter-attack counts for Guardião");
            helper.assertTrue(player.getData(ModAttachments.COMBAT).stabReadyAt <= helper.getLevel().getGameTime(),
                    "a counter-attack starts no stab cooldown");
            helper.succeed();
        });

        test("guardian_counter_normal_attack", 20, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_SWORD, Items.SHIELD);
            Husk husk = husk(helper);
            facing(player, husk);
            player.resetAttackStrengthTicker(); // a fresh swing would be weak...
            player.getData(ModAttachments.COMBAT).lastBlockTick = helper.getLevel().getGameTime(); // ...but it just blocked
            player.attack(husk);
            helper.assertTrue(Combos.data(player).count(ComboType.GUARDIAN) == 1, "a normal attack right after blocking is a counter-attack");
            // Iron sword (6) as a crit (x1.5) at full charge, minus the husk's 2 armor: well above a weak swing.
            helper.assertTrue(husk.getMaxHealth() - husk.getHealth() > 7.0F,
                    "the counter hits at full charge as a crit (took " + (husk.getMaxHealth() - husk.getHealth()) + ")");
            helper.assertTrue(player.getData(ModAttachments.COMBAT).lastBlockTick < 0, "the block is used up");
            helper.succeed();
        });

        test("guardian_perk_reflects", 20, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_SWORD, Items.SHIELD);
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.GUARDIAN).hits().get(); i++) {
                Combos.hit(player, ComboType.GUARDIAN, husk);
            }
            float before = husk.getHealth();
            com.betterpvp.combat.DuoMechanics.onBlocked(player, husk, 10.0F);
            float expected = (float) (10.0 * ServerConfig.GUARDIAN_REFLECT.get());
            helper.assertTrue(Math.abs(before - husk.getHealth() - expected) < 0.6F,
                    "the perk reflects " + expected + " (got " + (before - husk.getHealth()) + ")");
            helper.succeed();
        });

        test("dupla_finishers_available", 20, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_SWORD, Items.SHIELD);
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.GUARDIAN).hits().get(); i++) {
                Combos.hit(player, ComboType.GUARDIAN, husk);
            }
            husk.setHealth(1.0F);
            helper.assertTrue(FinisherManager.availableFinisher(player, husk) == FinisherType.GUARDIAN,
                    "the Guardião perk enables its own finisher");
            ServerPlayer axePlayer = holding(helper, Items.IRON_AXE, Items.SHIELD);
            for (int i = 0; i < ComboConfig.get(ComboType.BULWARK).hits().get(); i++) {
                Combos.hit(axePlayer, ComboType.BULWARK, husk);
            }
            helper.assertTrue(FinisherManager.availableFinisher(axePlayer, husk) == FinisherType.BULWARK,
                    "the Muralha perk enables its own finisher");
            helper.succeed();
        });

        test("guardian_finisher_kills", 120, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_SWORD, Items.SHIELD);
            Husk husk = husk(helper);
            husk.setHealth(1.0F);
            helper.assertTrue(FinisherManager.preview(player, husk, FinisherType.GUARDIAN, null), "the finisher should start");
            helper.succeedWhen(() -> helper.assertFalse(husk.isAlive(), "the target dies in the cutscene"));
        });

        test("bulwark_finisher_kills", 120, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_AXE, Items.SHIELD);
            Husk husk = husk(helper);
            husk.setHealth(1.0F);
            helper.assertTrue(FinisherManager.preview(player, husk, FinisherType.BULWARK, null), "the finisher should start");
            helper.succeedWhen(() -> helper.assertFalse(husk.isAlive(), "the target dies in the cutscene"));
        });

        test("bulwark_counts_heavy_charged_blocking", 20, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_AXE, Items.SHIELD);
            helper.assertTrue(com.betterpvp.combat.DuoMechanics.heavyCombo(player, true) == ComboType.BULWARK,
                    "a heavy attack charged behind the shield counts for Muralha");
            helper.assertTrue(com.betterpvp.combat.DuoMechanics.heavyCombo(player, false) == null,
                    "one charged without the shield counts for nothing (the dupla replaces the axe combo)");
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            helper.assertTrue(com.betterpvp.combat.DuoMechanics.heavyCombo(player, false) == ComboType.AXE, "without the shield: the axe combo");
            helper.succeed();
        });

        test("bulwark_perk_shield_charge", 20, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_AXE, Items.SHIELD);
            TrainingDummy dummy = helper.spawn(ModEntities.TRAINING_DUMMY.get(), 1, 1, 1);
            dummy.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            dummy.startUsingItem(InteractionHand.OFF_HAND);
            facing(player, dummy);
            com.betterpvp.combat.DuoMechanics.shieldCharge(player);
            helper.assertFalse(dummy.isUsingItem(), "the shield charge lowers the shield in the way");
            helper.assertTrue(dummy.isShieldDisabled(), "and disables it");
            helper.succeed();
        });

        // ------------------------------------------------------------ BackSlot (v0.2.0)
        test("backslot_shows_only_the_slot", 20, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            player.getInventory().setItem(1, new ItemStack(Items.NETHERITE_AXE)); // hotbar weapons don't show
            player.getInventory().setItem(2, new ItemStack(Items.DIAMOND_SWORD));
            helper.assertTrue(com.betterpvp.backslot.BackSlot.pick(player).isEmpty(), "nothing on the body with the back slot empty");
            player.setData(ModAttachments.BACK_SLOT, new ItemStack(Items.MACE));
            com.betterpvp.backslot.BackItems items = com.betterpvp.backslot.BackSlot.pick(player);
            helper.assertTrue(items.back1().is(Items.MACE) && items.back2().isEmpty() && items.waist().isEmpty(),
                    "only the back slot's mace, on the back");
            player.setData(ModAttachments.BACK_SLOT, new ItemStack(Items.IRON_SWORD));
            helper.assertTrue(com.betterpvp.backslot.BackSlot.pick(player).waist().is(Items.IRON_SWORD), "a sword goes at the waist");
            helper.succeed();
        });

        test("backslot_slot_in_inventory", 20, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            int index = com.betterpvp.backslot.BackSlot.menuIndex(player);
            helper.assertTrue(index >= 0, "the back slot is in the player's inventory menu");
            net.minecraft.world.inventory.Slot slot = player.inventoryMenu.getSlot(index);
            helper.assertTrue(slot.x == 77 && slot.y == 44, "right above the off hand (77, 62)");
            helper.assertTrue(slot.mayPlace(new ItemStack(Items.IRON_SWORD)), "takes weapons");
            helper.assertFalse(slot.mayPlace(new ItemStack(Items.BREAD)), "but not other items");
            slot.set(new ItemStack(Items.IRON_AXE));
            helper.assertTrue(com.betterpvp.backslot.BackSlot.item(player).is(Items.IRON_AXE), "the slot stores the item on the player");
            helper.succeed();
        });

        test("backslot_swap_with_hand", 20, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            com.betterpvp.backslot.BackSlot.swapWithHand(player);
            helper.assertTrue(player.getMainHandItem().isEmpty() && com.betterpvp.backslot.BackSlot.item(player).is(Items.IRON_SWORD),
                    "the sword goes to the back");
            com.betterpvp.backslot.BackSlot.swapWithHand(player);
            helper.assertTrue(player.getMainHandItem().is(Items.IRON_SWORD) && com.betterpvp.backslot.BackSlot.item(player).isEmpty(),
                    "and comes back to the hand");
            com.betterpvp.backslot.BackSlot.swapWithHand(player); // sword on the back again
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD, 5));
            com.betterpvp.backslot.BackSlot.swapWithHand(player);
            helper.assertTrue(player.getMainHandItem().is(Items.IRON_SWORD), "holding bread: the sword is drawn anyway");
            helper.assertTrue(player.getInventory().contains(new ItemStack(Items.BREAD)), "and the bread goes into the inventory");
            helper.assertTrue(com.betterpvp.backslot.BackSlot.item(player).isEmpty(), "bread can't go on the back");
            helper.succeed();
        });

        // ------------------------------------------------------------ dagger (v0.3.0)
        test("dagger_stats_iron", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), Items.AIR);
            double damage = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            double speed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
            double reach = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE);
            helper.assertTrue(Math.abs(damage - 4.0) < 1.0E-4, "iron dagger damage 4 (got " + damage + ")");
            helper.assertTrue(Math.abs(speed - 2.4) < 1.0E-4, "iron dagger speed 2.4 (got " + speed + ")");
            helper.assertTrue(Math.abs(reach - 2.5) < 1.0E-4, "iron dagger reach 2.5 (got " + reach + ")");
            helper.assertTrue(WeaponRules.isDagger(player.getMainHandItem()) && !WeaponRules.isSword(player.getMainHandItem()),
                    "a dagger is in the daggers tag, not a sword");
            helper.succeed();
        });

        test("dagger_iframes_short", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), Items.AIR);
            Husk husk = husk(helper);
            net.minecraft.world.damagesource.DamageSource hit = player.damageSources().playerAttack(player);
            husk.hurtServer(helper.getLevel(), hit, 4.0F);
            int iframes = ServerConfig.DAGGER_IFRAME_TICKS.getAsInt();
            helper.assertTrue(husk.invulnerableTime == 10 + iframes, "a dagger hit leaves " + iframes + " ticks of immunity (invulnerableTime "
                    + husk.invulnerableTime + ")");
            husk.invulnerableTime -= iframes; // 6 ticks later
            float before = husk.getHealth();
            husk.hurtServer(helper.getLevel(), hit, 4.0F);
            float second = before - husk.getHealth();
            helper.assertTrue(second > 3.0F, "the second dagger hit 6 ticks later does full damage (took " + second + ")");

            Husk swordTarget = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 3, 1, 1);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            swordTarget.hurtServer(helper.getLevel(), hit, 4.0F);
            helper.assertTrue(swordTarget.invulnerableTime == 20, "other weapons keep the vanilla 10 ticks");
            helper.succeed();
        });

        test("backstab_cone", 20, helper -> {
            Husk target = husk(helper);
            target.setYRot(0.0F); // facing +Z (south)
            target.setYBodyRot(0.0F);
            target.setYHeadRot(0.0F);
            Husk attacker = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 3, 1, 3);
            helper.assertTrue(behindAt(target, attacker, 180.0), "straight behind counts");
            helper.assertTrue(behindAt(target, attacker, 120.0), "120 degrees off the facing (the cone's edge) counts");
            helper.assertTrue(behindAt(target, attacker, -125.0), "the other side of the cone counts too");
            helper.assertFalse(behindAt(target, attacker, 90.0), "from the side (90 degrees) does not count");
            helper.assertFalse(behindAt(target, attacker, 0.0), "from the front does not count");
            helper.succeed();
        });

        test("backstab_uses_body_not_head", 20, helper -> {
            Husk target = husk(helper);
            target.setYRot(0.0F);
            target.setYBodyRot(0.0F);
            target.setYHeadRot(180.0F); // looks back over its shoulder
            Husk attacker = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 3, 1, 3);
            helper.assertTrue(behindAt(target, attacker, 180.0), "turning only the head doesn't protect the back");
            helper.succeed();
        });

        // ------------------------------------------------------------ dagger stealth (v0.3.0)
        test("stealth_after_charge", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), Items.AIR);
            player.setShiftKeyDown(true);
            int charge = ServerConfig.STEALTH_CHARGE_TICKS.getAsInt();
            for (int i = 0; i < charge - 1; i++) {
                com.betterpvp.combat.Stealth.tick(player);
            }
            helper.assertTrue(stealth(player).is(StealthData.Phase.CHARGING), (charge - 1) + " ticks crouched: still charging");
            com.betterpvp.combat.Stealth.tick(player);
            helper.assertTrue(stealth(player).is(StealthData.Phase.ACTIVE), charge + " ticks crouched: invisible");
            helper.assertTrue(com.betterpvp.combat.Stealth.isHidden(player), "hidden from players and mobs");
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 100));
            helper.assertFalse(com.betterpvp.combat.Stealth.isHidden(player), "Glowing reveals the player");
            helper.succeed();
        });

        test("stealth_needs_a_dagger", 20, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_SWORD, Items.AIR);
            player.setShiftKeyDown(true);
            chargeStealth(player);
            helper.assertTrue(stealth(player).is(StealthData.Phase.IDLE), "crouching with a sword does nothing");
            helper.succeed();
        });

        test("stealth_breaks_on_damage", 20, helper -> {
            ServerPlayer player = stealthed(helper);
            // Mock players can't take real damage (no client loaded): feed the event like the parry tests.
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(player,
                    new DamageContainer(player.damageSources().mobAttack(husk(helper)), 2.0F)));
            helper.assertTrue(stealth(player).is(StealthData.Phase.RELOAD), "taking damage ends the stealth into the Reload Time");
            chargeStealth(player);
            helper.assertTrue(stealth(player).is(StealthData.Phase.RELOAD), "no charging during the Reload Time");
            helper.succeed();
        });

        test("stealth_breaks_on_shift_and_item", 20, helper -> {
            ServerPlayer player = stealthed(helper);
            player.setShiftKeyDown(false);
            com.betterpvp.combat.Stealth.tick(player);
            helper.assertTrue(stealth(player).is(StealthData.Phase.RELOAD), "letting go of Shift ends it");

            ServerPlayer other = stealthed(helper);
            other.getInventory().setSelectedSlot((other.getInventory().getSelectedSlot() + 1) % 9);
            com.betterpvp.combat.Stealth.tick(other);
            helper.assertTrue(stealth(other).is(StealthData.Phase.RELOAD), "switching items ends it");
            helper.succeed();
        });

        test("stealth_sprint_is_slide", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), Items.AIR);
            player.setShiftKeyDown(true);
            player.setSprinting(true);
            chargeStealth(player);
            helper.assertTrue(stealth(player).is(StealthData.Phase.IDLE), "crouching while sprinting doesn't charge (that's the Slide)");
            player.setSprinting(false);
            player.getData(ModAttachments.MOVEMENT).slideTicks = 10;
            chargeStealth(player);
            helper.assertTrue(stealth(player).is(StealthData.Phase.IDLE), "nor while sliding");
            helper.succeed();
        });

        test("stealth_ambush_crit", 20, helper -> {
            ServerPlayer player = stealthed(helper);
            Husk husk = husk(helper);
            facing(player, husk);
            player.attackStrengthTicker = 100;
            float before = husk.getHealth();
            player.attack(husk);
            // Iron dagger (4) as a crit (x1.5), minus the husk's 2 armor: about 5.5 (a plain hit is about 3.7).
            helper.assertTrue(before - husk.getHealth() > 5.0F, "the ambush is a crit (took " + (before - husk.getHealth()) + ")");
            helper.assertTrue(stealth(player).is(StealthData.Phase.RELOAD), "attacking ends the stealth");
            helper.succeed();
        });

        test("stealth_mobs_lose_target", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), Items.AIR);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            Husk husk = husk(helper);
            husk.setTarget(player);
            player.setShiftKeyDown(true);
            chargeStealth(player);
            helper.assertTrue(husk.getTarget() == null, "the husk forgets the invisible player");
            husk.setTarget(player);
            helper.assertTrue(husk.getTarget() == null, "and can't target it again");
            helper.succeed();
        });

        // ------------------------------------------------------------ Backstabbing and Silencioso (v0.3.0)
        test("backstabbing_enchant_bonus", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), Items.AIR);
            player.getMainHandItem().enchant(enchantment(helper, com.betterpvp.registry.ModEnchantments.BACKSTABBING), 3);
            Husk husk = husk(helper);
            husk.setYRot(0.0F);
            husk.setYBodyRot(0.0F);
            helper.assertTrue(behindAt(husk, player, 180.0), "the player is behind the husk");
            float back = incomingDamage(husk, player, 4.0F);
            helper.assertTrue(Math.abs(back - 4.0F * 1.45F) < 1.0E-3, "Backstabbing III: x1.45 in the back (got " + back + ")");
            helper.assertFalse(behindAt(husk, player, 0.0), "now in front");
            float front = incomingDamage(husk, player, 4.0F);
            helper.assertTrue(Math.abs(front - 4.0F) < 1.0E-3, "x1.0 from the front (got " + front + ")");
            helper.succeed();
        });

        test("structure_enchants_only_in_ancient_cities", 20, helper -> {
            for (var key : java.util.List.of(com.betterpvp.registry.ModEnchantments.BACKSTABBING, com.betterpvp.registry.ModEnchantments.SILENT)) {
                Holder<net.minecraft.world.item.enchantment.Enchantment> holder = enchantment(helper, key);
                helper.assertTrue(holder.is(net.minecraft.tags.EnchantmentTags.TREASURE), key.identifier() + " is a treasure enchantment");
                helper.assertFalse(holder.is(net.minecraft.tags.EnchantmentTags.IN_ENCHANTING_TABLE), key.identifier() + " is not in the enchanting table");
                helper.assertFalse(holder.is(net.minecraft.tags.EnchantmentTags.TRADEABLE), key.identifier() + " is not sold by villagers");
            }
            helper.succeed();
        });

        test("silent_mutes_steps", 20, helper -> {
            helper.setBlock(1, 1, 1, net.minecraft.world.level.block.Blocks.STONE);
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            net.minecraft.world.phys.Vec3 spot = helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2.0, 1.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            Holder<net.minecraft.sounds.SoundEvent> step = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT
                    .wrapAsHolder(net.minecraft.sounds.SoundEvents.STONE_STEP);
            helper.assertFalse(stepCancelled(helper, spot, step), "plain boots: steps make noise");
            ItemStack boots = new ItemStack(Items.LEATHER_BOOTS);
            boots.enchant(enchantment(helper, com.betterpvp.registry.ModEnchantments.SILENT), 1);
            player.setItemSlot(EquipmentSlot.FEET, boots);
            helper.assertTrue(stepCancelled(helper, spot, step), "Silent boots: no step sound");
            helper.assertFalse(stepCancelled(helper, spot, net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT
                    .wrapAsHolder(net.minecraft.sounds.SoundEvents.PLAYER_HURT)), "other sounds still play");
            helper.succeed();
        });

        // ------------------------------------------------------------ Golpe Mortal (v0.3.0)
        test("dagger_combo_counts_back_hits", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), Items.AIR);
            Husk husk = husk(helper);
            husk.setYRot(0.0F);
            husk.setYBodyRot(0.0F);
            behindAt(husk, player, 0.0); // in front: doesn't count
            dealHit(helper, husk, player);
            helper.assertTrue(Combos.data(player).count(ComboType.DAGGER) == 0, "a hit from the front doesn't count");
            behindAt(husk, player, 180.0);
            for (int i = 0; i < ComboConfig.get(ComboType.DAGGER).hits().get(); i++) {
                dealHit(helper, husk, player);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.DAGGER), "3 hits in the back start the perk");
            helper.succeed();
        });

        test("dagger_perk_half_current_health", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), Items.AIR);
            Husk husk = husk(helper);
            husk.setYRot(0.0F);
            husk.setYBodyRot(0.0F);
            husk.setHealth(16.0F);
            startDaggerPerk(player, husk);
            behindAt(husk, player, 180.0);
            float strike = incomingDamage(husk, player, 4.0F);
            helper.assertTrue(Math.abs(strike - 8.0F) < 1.0E-3, "in the back: half of the current 16 health (got " + strike + ")");
            float next = incomingDamage(husk, player, 4.0F);
            helper.assertTrue(next < 6.0F, "the strike is used up after one hit (next hit " + next + ")");
            helper.assertTrue(Combos.isPerkActive(player, ComboType.DAGGER), "the perk stays on for the finisher");

            Husk front = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 3, 1, 1);
            front.setYRot(0.0F);
            front.setYBodyRot(0.0F);
            Combos.endPerkNow(player, ComboType.DAGGER);
            Combos.data(player).phase[ComboType.DAGGER.ordinal()] = Phase.COUNTING; // skip the Reload Time
            player.getData(ModAttachments.COMBAT).deadlyStrikeSpentFor = -1L; // a new perk in the same tick
            startDaggerPerk(player, front);
            behindAt(front, player, 0.0);
            float fromFront = incomingDamage(front, player, 4.0F);
            helper.assertTrue(Math.abs(fromFront - 20.0F * 0.33F) < 1.0E-3, "from the front: a third (got " + fromFront + ")");

            // Real hit: ignores the husk's armor and never kills alone.
            Husk real = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 1, 1, 3);
            real.setYRot(0.0F);
            real.setYBodyRot(0.0F);
            Combos.endPerkNow(player, ComboType.DAGGER);
            Combos.data(player).phase[ComboType.DAGGER.ordinal()] = Phase.COUNTING;
            player.getData(ModAttachments.COMBAT).deadlyStrikeSpentFor = -1L;
            startDaggerPerk(player, real);
            real.setHealth(2.0F);
            real.invulnerableTime = 0;
            behindAt(real, player, 180.0);
            real.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 4.0F);
            helper.assertTrue(real.isAlive() && Math.abs(real.getHealth() - 1.0F) < 1.0E-3,
                    "half of 2 health, armor ignored, still alive (health " + real.getHealth() + ")");
            helper.succeed();
        });

        test("dagger_perk_boss_cap", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), Items.AIR);
            var golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, 1, 1, 1);
            golem.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(300.0);
            golem.setHealth(300.0F);
            golem.setYRot(0.0F);
            golem.setYBodyRot(0.0F);
            startDaggerPerk(player, golem);
            behindAt(golem, player, 180.0);
            float strike = incomingDamage(golem, player, 4.0F);
            helper.assertTrue(Math.abs(strike - 20.0F) < 1.0E-3, "more than 100 max health: capped at 20 (got " + strike + ")");
            helper.succeed();
        });

        test("dagger_finisher_kills", 140, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), Items.AIR);
            Husk husk = husk(helper);
            husk.setHealth(1.0F);
            helper.assertTrue(FinisherManager.preview(player, husk, FinisherType.DAGGER, null), "the finisher should start");
            helper.succeedWhen(() -> helper.assertFalse(husk.isAlive(), "the target dies in the cutscene"));
        });

        // ------------------------------------------------------------ duplas da adaga: Main-gauche and Gêmeas (v0.3.0)
        test("main_gauche_combo_priority", 20, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_SWORD, com.betterpvp.registry.ModItems.IRON_DAGGER.get());
            helper.assertTrue(WeaponRules.isMainGauche(player), "sword + dagger is Main-gauche");
            helper.assertFalse(WeaponRules.alternatesHands(player), "Main-gauche doesn't alternate the hands");
            helper.assertTrue(ComboEvents.meleeCombo(player) == null, "sword hits don't count for the sword combo (only Fintas count)");
            helper.succeed();
        });

        test("main_gauche_back_hits_backstabbing", 40, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_SWORD, com.betterpvp.registry.ModItems.IRON_DAGGER.get());
            player.getOffhandItem().enchant(enchantment(helper, com.betterpvp.registry.ModEnchantments.BACKSTABBING), 3);
            Husk husk = husk(helper);
            husk.setYRot(0.0F);
            husk.setYBodyRot(0.0F);
            behindAt(husk, player, 180.0);
            float back = incomingDamage(husk, player, 4.0F);
            helper.assertTrue(Math.abs(back - 4.0F * 1.45F) < 1.0E-3, "a sword hit in the back: the dagger's Backstabbing III (got " + back + ")");
            behindAt(husk, player, 0.0);
            float front = incomingDamage(husk, player, 4.0F);
            helper.assertTrue(Math.abs(front - 4.0F) < 1.0E-3, "from the front: no bonus (got " + front + ")");

            com.betterpvp.combat.CombatState state = player.getData(ModAttachments.COMBAT);
            state.exposedTarget = husk.getId(); // the sword just exposed it
            state.exposedUntil = helper.getLevel().getGameTime() + 10;
            state.stabbing = true;
            float feint = incomingDamage(husk, player, 4.0F);
            LivingShieldBlockEvent block = NeoForge.EVENT_BUS.post(new LivingShieldBlockEvent(husk,
                    new DamageContainer(player.damageSources().playerAttack(player), 4.0F), 4.0F, true));
            state.stabbing = false;
            helper.assertTrue(Math.abs(feint - 4.0F * 1.45F) < 1.0E-3, "a Finta from the front counts as in the back (got " + feint + ")");
            helper.assertFalse(block.getBlocked(), "and goes around the shield");
            helper.succeed();
        });

        test("main_gauche_feint", 40, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_SWORD, com.betterpvp.registry.ModItems.IRON_DAGGER.get());
            player.getOffhandItem().enchant(enchantment(helper, com.betterpvp.registry.ModEnchantments.BACKSTABBING), 3);
            Husk husk = husk(helper);
            husk.setYRot(0.0F); // facing the player: every hit is from the front
            husk.setYBodyRot(0.0F);
            facing(player, husk);
            com.betterpvp.combat.CombatState state = player.getData(ModAttachments.COMBAT);

            player.resetAttackStrengthTicker(); // a weak swing doesn't expose
            player.attack(husk);
            helper.assertTrue(state.exposedTarget == -1, "a weak sword hit doesn't expose the target");

            husk.invulnerableTime = 0;
            player.attackStrengthTicker = 100;
            player.attack(husk);
            helper.assertTrue(state.exposedTarget == husk.getId(), "a full-strength sword hit exposes the target");
            float feint = stabDamage(player, husk);
            helper.assertTrue(Combos.data(player).count(ComboType.MAIN_GAUCHE) == 1, "the stab on the exposed target is a Finta and counts");
            helper.assertTrue(state.exposedTarget == -1, "the Finta uses up the opening");
            float plain = stabDamage(player, husk);
            helper.assertTrue(Combos.data(player).count(ComboType.MAIN_GAUCHE) == 1, "a stab without the opening doesn't count");
            helper.assertTrue(Math.abs(feint / plain - 1.45F) < 0.1F,
                    "the Finta gets the off-hand dagger's Backstabbing III (got x" + feint / plain + ")");
            helper.succeed();
        });

        test("main_gauche_stealth_and_stab_ambush", 40, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_SWORD, com.betterpvp.registry.ModItems.IRON_DAGGER.get());
            player.setShiftKeyDown(true);
            chargeStealth(player);
            helper.assertTrue(stealth(player).is(StealthData.Phase.ACTIVE), "the dagger in the off hand charges the stealth");
            Husk husk = husk(helper);
            husk.setYRot(0.0F);
            husk.setYBodyRot(0.0F);
            facing(player, husk);
            float ambush = stabDamage(player, husk);
            helper.assertTrue(stealth(player).is(StealthData.Phase.RELOAD), "stabbing ends the stealth");
            float plain = stabDamage(player, husk);
            helper.assertTrue(Math.abs(ambush / plain - com.betterpvp.combat.Stealth.AMBUSH_MULTIPLIER) < 0.1F,
                    "the stab out of stealth is an ambush (got x" + ambush / plain + ")");
            helper.succeed();
        });

        test("main_gauche_perk_vanishes", 40, helper -> {
            ServerPlayer player = holding(helper, Items.IRON_SWORD, com.betterpvp.registry.ModItems.IRON_DAGGER.get());
            Husk husk = husk(helper);
            husk.setYRot(0.0F);
            husk.setYBodyRot(0.0F);
            facing(player, husk);
            for (int i = 0; i < ComboConfig.get(ComboType.MAIN_GAUCHE).hits().get() - 1; i++) {
                Combos.hit(player, ComboType.MAIN_GAUCHE, husk);
            }
            player.attackStrengthTicker = 100;
            player.attack(husk);
            stabDamage(player, husk); // the last Finta
            helper.assertTrue(Combos.isPerkActive(player, ComboType.MAIN_GAUCHE), "4 Fintas start the perk");
            helper.assertTrue(stealth(player).is(StealthData.Phase.ACTIVE) && com.betterpvp.combat.Stealth.isHidden(player),
                    "Passo das Sombras: the Finta that starts the perk already vanishes");
            com.betterpvp.combat.Stealth.tick(player);
            helper.assertTrue(stealth(player).is(StealthData.Phase.ACTIVE), "it doesn't need crouching");
            husk.setHealth(husk.getMaxHealth());
            husk.invulnerableTime = 0;
            player.attackStrengthTicker = 100;
            player.attack(husk);
            helper.assertTrue(stealth(player).is(StealthData.Phase.RELOAD), "the next attack comes out of it (the ambush)");
            com.betterpvp.combat.Stealth.vanish(player, 2);
            com.betterpvp.combat.Stealth.tick(player);
            com.betterpvp.combat.Stealth.tick(player);
            helper.assertTrue(stealth(player).is(StealthData.Phase.RELOAD), "the vanish lasts only its few ticks");
            helper.succeed();
        });

        test("twins_combo_counts_back_hits", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), com.betterpvp.registry.ModItems.IRON_DAGGER.get());
            helper.assertTrue(WeaponRules.isTwins(player) && WeaponRules.alternatesHands(player), "dagger + dagger is Gêmeas and alternates the hands");
            helper.assertTrue(ComboEvents.meleeCombo(player) == ComboType.TWINS, "Gêmeas replaces the dagger combo");
            Husk husk = husk(helper);
            husk.setYRot(0.0F);
            husk.setYBodyRot(0.0F);
            behindAt(husk, player, 0.0);
            dealHit(helper, husk, player);
            helper.assertTrue(Combos.data(player).count(ComboType.TWINS) == 0, "a hit from the front doesn't count");
            behindAt(husk, player, 180.0);
            for (int i = 0; i < ComboConfig.get(ComboType.TWINS).hits().get(); i++) {
                dealHit(helper, husk, player);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.TWINS), "5 hits in the back start the perk");
            helper.assertTrue(Combos.data(player).count(ComboType.DAGGER) == 0 && !Combos.isPerkActive(player, ComboType.DAGGER),
                    "the dagger combo doesn't count with Gêmeas");
            helper.succeed();
        });

        test("twins_stealth_charges_faster", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), com.betterpvp.registry.ModItems.IRON_DAGGER.get());
            player.setShiftKeyDown(true);
            int charge = ServerConfig.TWINS_STEALTH_CHARGE_TICKS.getAsInt();
            for (int i = 0; i < charge - 1; i++) {
                com.betterpvp.combat.Stealth.tick(player);
            }
            helper.assertTrue(stealth(player).is(StealthData.Phase.CHARGING), (charge - 1) + " ticks crouched: still charging");
            com.betterpvp.combat.Stealth.tick(player);
            helper.assertTrue(stealth(player).is(StealthData.Phase.ACTIVE), "Gêmeas: invisible after " + charge + " ticks");
            helper.succeed();
        });

        test("twins_backstab_bleeds", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), com.betterpvp.registry.ModItems.IRON_DAGGER.get());
            Husk husk = husk(helper);
            husk.setYRot(0.0F);
            husk.setYBodyRot(0.0F);
            behindAt(husk, player, 180.0);
            dealHit(helper, husk, player);
            helper.assertFalse(com.betterpvp.combat.Bleeding.isBleeding(husk), "no bleeding without the perk");
            for (int i = 0; i < ComboConfig.get(ComboType.TWINS).hits().get(); i++) {
                Combos.hit(player, ComboType.TWINS, husk);
            }
            behindAt(husk, player, 0.0);
            dealHit(helper, husk, player);
            helper.assertFalse(com.betterpvp.combat.Bleeding.isBleeding(husk), "perk: a hit from the front doesn't bleed");
            behindAt(husk, player, 180.0);
            dealHit(helper, husk, player);
            helper.assertTrue(com.betterpvp.combat.Bleeding.isBleeding(husk), "perk: a hit in the back bleeds");
            helper.succeed();
        });

        test("bleeding_ignores_armor", 20, helper -> {
            Husk bare = husk(helper);
            Husk armored = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 3, 1, 1);
            armored.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
            armored.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            armored.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
            armored.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
            float damage = ServerConfig.BLEEDING_DAMAGE.get().floatValue();
            float before = armored.getHealth();
            com.betterpvp.combat.Bleeding.hurt(helper.getLevel(), armored);
            helper.assertTrue(Math.abs(before - armored.getHealth() - damage) < 1.0E-3,
                    "full netherite takes the full bleeding damage (took " + (before - armored.getHealth()) + ")");
            bare.invulnerableTime = 15; // just hit by something
            before = bare.getHealth();
            com.betterpvp.combat.Bleeding.hurt(helper.getLevel(), bare);
            helper.assertTrue(Math.abs(before - bare.getHealth() - damage) < 1.0E-3, "it goes through the i-frames");
            helper.assertTrue(bare.invulnerableTime == 15, "and leaves them as they were (got " + bare.invulnerableTime + ")");
            helper.succeed();
        });

        test("bleeding_does_not_stack", 40, helper -> {
            Husk husk = husk(helper);
            int duration = ServerConfig.BLEEDING_DURATION.getAsInt();
            com.betterpvp.combat.Bleeding.apply(husk, null);
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(husk.getEffect(com.betterpvp.registry.ModEffects.BLEEDING).getDuration() < duration, "the bleeding runs down");
                com.betterpvp.combat.Bleeding.apply(husk, null);
                net.minecraft.world.effect.MobEffectInstance effect = husk.getEffect(com.betterpvp.registry.ModEffects.BLEEDING);
                helper.assertTrue(effect.getDuration() == duration, "applying it again renews the time (got " + effect.getDuration() + ")");
                helper.assertTrue(effect.getAmplifier() == 0, "but doesn't stack");
                helper.succeed();
            });
        });

        test("dagger_duplas_finishers", 20, helper -> {
            Husk husk = husk(helper);
            husk.setHealth(1.0F);
            ServerPlayer mainGauche = holding(helper, Items.IRON_SWORD, com.betterpvp.registry.ModItems.IRON_DAGGER.get());
            for (int i = 0; i < ComboConfig.get(ComboType.MAIN_GAUCHE).hits().get(); i++) {
                Combos.hit(mainGauche, ComboType.MAIN_GAUCHE, husk);
            }
            helper.assertTrue(FinisherManager.availableFinisher(mainGauche, husk) == FinisherType.SWORD,
                    "the Main-gauche perk enables the sword finisher");
            ServerPlayer twins = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), com.betterpvp.registry.ModItems.IRON_DAGGER.get());
            for (int i = 0; i < ComboConfig.get(ComboType.TWINS).hits().get(); i++) {
                Combos.hit(twins, ComboType.TWINS, husk);
            }
            helper.assertTrue(FinisherManager.availableFinisher(twins, husk) == FinisherType.DAGGER,
                    "the Gêmeas perk enables the dagger finisher");
            helper.succeed();
        });

        test("twins_finisher_ends_perk", 140, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), com.betterpvp.registry.ModItems.IRON_DAGGER.get());
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.TWINS).hits().get(); i++) {
                Combos.hit(player, ComboType.TWINS, husk);
            }
            husk.setHealth(1.0F);
            helper.assertTrue(FinisherManager.preview(player, husk, FinisherType.DAGGER, null), "the finisher should start");
            helper.succeedWhen(() -> {
                helper.assertFalse(husk.isAlive(), "the target dies in the cutscene");
                helper.assertTrue(Combos.data(player).phase(ComboType.TWINS) == Phase.RELOAD, "the kill ends the Gêmeas perk");
            });
        });

        // ------------------------------------------------------------ scythe (v0.3.0)
        test("scythe_stats_iron", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_SCYTHE.get(), Items.AIR);
            double damage = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            double speed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
            double reach = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE);
            helper.assertTrue(Math.abs(damage - 7.5) < 1.0E-4, "iron scythe damage 7.5 (got " + damage + ")");
            helper.assertTrue(Math.abs(speed - 1.2) < 1.0E-4, "iron scythe speed 1.2 (got " + speed + ")");
            helper.assertTrue(Math.abs(reach - 3.5) < 1.0E-4, "iron scythe reach 3.5 (got " + reach + ")");
            helper.assertTrue(WeaponRules.isScythe(player.getMainHandItem()) && !WeaponRules.isSword(player.getMainHandItem()),
                    "a scythe is in the scythes tag, not a sword");
            helper.assertTrue(com.betterpvp.backslot.BackSlot.placeOf(player.getMainHandItem()) == com.betterpvp.backslot.BackSlot.Place.BACK,
                    "the scythe goes on the back");
            helper.succeed();
        });

        test("scythe_sweeps_wider", 20, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            Husk husk = husk(helper);
            ItemStack scythe = new ItemStack(com.betterpvp.registry.ModItems.IRON_SCYTHE.get());
            ItemStack sword = new ItemStack(Items.IRON_SWORD);
            helper.assertTrue(scythe.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.SWORD_SWEEP), "the scythe sweeps");
            double scytheWidth = scythe.getSweepHitBox(player, husk).getXsize();
            double swordWidth = sword.getSweepHitBox(player, husk).getXsize();
            helper.assertTrue(scytheWidth > swordWidth + 1.5, "over a wider arc (" + scytheWidth + " vs " + swordWidth + ")");
            helper.succeed();
        });

        // ------------------------------------------------------------ scythe uppercut (v0.3.0)
        test("uppercut_launches_and_cooldown", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_SCYTHE.get(), Items.AIR);
            Husk husk = husk(helper);
            facing(player, husk);
            float before = husk.getHealth();
            com.betterpvp.combat.Uppercut.perform(player, 0);
            float dealt = before - husk.getHealth();
            // 7.5 x 1.1 = 8.25, minus the husk's 2 armor: about 7.6.
            helper.assertTrue(dealt > 7.0F, "110% of a full hit (took " + dealt + ")");
            double expected = com.betterpvp.combat.Uppercut.launchSpeed(ServerConfig.SCYTHE_UPPERCUT_LAUNCH.get());
            helper.assertTrue(Math.abs(husk.getDeltaMovement().y - expected) < 1.0E-3 && expected > 0.5,
                    "thrown up about 2 blocks (speed " + husk.getDeltaMovement().y + ")");
            husk.invulnerableTime = 0;
            float afterFirst = husk.getHealth();
            com.betterpvp.combat.Uppercut.perform(player, 0);
            helper.assertTrue(husk.getHealth() == afterFirst, "no second uppercut during the 3 s cooldown");
            helper.succeed();
        });

        test("uppercut_lowers_shield", 40, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_SCYTHE.get(), Items.AIR);
            ServerPlayer blocker = holding(helper, Items.AIR, Items.SHIELD);
            net.minecraft.world.phys.Vec3 spot = helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1.0, 1.5));
            blocker.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            blocker.setYHeadRot(0.0F);
            blocker.startUsingItem(InteractionHand.OFF_HAND);
            for (int i = 0; i < 10 && !blocker.isBlocking(); i++) {
                blocker.doTick();
            }
            helper.assertTrue(blocker.isBlocking(), "the target has its shield up");
            facing(player, blocker);
            player.snapTo(blocker.getX(), blocker.getY(), blocker.getZ() + 2.5, 180.0F, 0.0F);
            com.betterpvp.combat.Uppercut.hit(player, blocker, false);
            helper.assertFalse(blocker.isUsingItem(), "the scythe hooks the shield down");
            helper.assertTrue(blocker.getCooldowns().isOnCooldown(new ItemStack(Items.SHIELD)), "and it can't be raised for a moment");
            helper.succeed();
        });

        // ------------------------------------------------------------ Colheita and Sangramento (v0.3.0)
        test("harvest_combo_counts_uppercut", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_SCYTHE.get(), Items.AIR);
            Husk husk = husk(helper);
            facing(player, husk);
            com.betterpvp.combat.Uppercut.perform(player, 0);
            helper.assertTrue(Combos.data(player).count(ComboType.SCYTHE) == 1, "the uppercut counts for Colheita");
            for (int i = 1; i < ComboConfig.get(ComboType.SCYTHE).hits().get(); i++) {
                dealHit(helper, husk, player);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.SCYTHE), "5 scythe hits start the perk");
            helper.assertFalse(com.betterpvp.combat.Bleeding.isBleeding(husk), "the hit that completes the combo doesn't use the perk");
            helper.succeed();
        });

        test("harvest_perk_bleeds_once", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_SCYTHE.get(), Items.AIR);
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.SCYTHE).hits().get(); i++) {
                Combos.hit(player, ComboType.SCYTHE, husk);
            }
            Combos.data(player).phaseEnd[ComboType.SCYTHE.ordinal()] -= 1; // the perk started a tick ago
            dealHit(helper, husk, player);
            helper.assertTrue(com.betterpvp.combat.Bleeding.isBleeding(husk), "the next scythe hit makes the target bleed");
            helper.assertTrue(Combos.data(player).phase(ComboType.SCYTHE) == Phase.RELOAD, "and uses the perk up (Reload Time)");
            Husk other = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 3, 1, 1);
            dealHit(helper, other, player);
            helper.assertFalse(com.betterpvp.combat.Bleeding.isBleeding(other), "only one bleeding per perk");
            helper.succeed();
        });

        test("bleeding_ignores_protection", 20, helper -> {
            Husk plain = husk(helper);
            Husk protectedHusk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 3, 1, 1);
            ItemStack chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
            chest.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.PROTECTION), 4);
            protectedHusk.setItemSlot(EquipmentSlot.CHEST, chest);
            float a = plain.getHealth();
            float b = protectedHusk.getHealth();
            com.betterpvp.combat.Bleeding.hurt(helper.getLevel(), plain);
            com.betterpvp.combat.Bleeding.hurt(helper.getLevel(), protectedHusk);
            float plainTook = a - plain.getHealth();
            float protectedTook = b - protectedHusk.getHealth();
            helper.assertTrue(plainTook > 0.0F && Math.abs(plainTook - protectedTook) < 1.0E-3,
                    "Protection IV doesn't help (" + protectedTook + " vs " + plainTook + ")");
            helper.succeed();
        });

        // ------------------------------------------------------------ scythe finisher and Ceifa (v0.3.0)
        test("scythe_finisher_kills", 120, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_SCYTHE.get(), Items.AIR);
            Husk husk = husk(helper);
            husk.setHealth(1.0F);
            helper.assertTrue(FinisherManager.preview(player, husk, FinisherType.SCYTHE, null), "the finisher should start");
            helper.succeedWhen(() -> helper.assertFalse(husk.isAlive(), "the target dies in the cutscene"));
        });

        test("uppercut_starts_scythe_finisher", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_SCYTHE.get(), Items.AIR);
            Husk husk = husk(helper);
            facing(player, husk);
            for (int i = 0; i < ComboConfig.get(ComboType.SCYTHE).hits().get(); i++) {
                Combos.hit(player, ComboType.SCYTHE, husk);
            }
            husk.setHealth(2.0F);
            com.betterpvp.combat.Uppercut.perform(player, 0);
            helper.assertTrue(FinisherManager.isInFinisher(husk), "an uppercut on a weak target with the Colheita perk starts the finisher");
            helper.succeed();
        });

        test("reap_swap_counts_as_backstab", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_SCYTHE.get(), Items.AIR);
            Husk husk = husk(helper);
            husk.setYRot(0.0F);
            husk.setYBodyRot(0.0F);
            facing(player, husk); // in front of the husk
            helper.assertFalse(com.betterpvp.combat.Backstab.isBehind(husk, player), "the player is in front");
            com.betterpvp.combat.Uppercut.perform(player, 0); // lands: opens Ceifa
            ItemStack dagger = new ItemStack(com.betterpvp.registry.ModItems.IRON_DAGGER.get());
            dagger.enchant(enchantment(helper, com.betterpvp.registry.ModEnchantments.BACKSTABBING), 3);
            player.setItemInHand(InteractionHand.MAIN_HAND, dagger);
            player.doTick();
            NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, husk));
            helper.assertTrue(com.betterpvp.combat.Backstab.isBehind(husk, player), "the Ceifa hit counts as in the back");
            float damage = incomingDamage(husk, player, 4.0F);
            helper.assertTrue(Math.abs(damage - 4.0F * 1.45F) < 1.0E-3, "with Backstabbing III: x1.45 (got " + damage + ")");
            helper.succeed();
        });

        // ------------------------------------------------------------ glove (v0.3.0)
        test("glove_stats_iron", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_GLOVE.get(), Items.AIR);
            double damage = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            double speed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
            double reach = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE);
            helper.assertTrue(Math.abs(damage - 3.0) < 1.0E-4, "iron glove damage 3 (got " + damage + ")");
            helper.assertTrue(Math.abs(speed - 3.0) < 1.0E-4, "iron glove speed 3 (got " + speed + ")");
            helper.assertTrue(Math.abs(reach - 2.5) < 1.0E-4, "iron glove reach 2.5 (got " + reach + ")");
            helper.assertTrue(WeaponRules.wearsGloves(player), "glove in the main hand, empty off hand: worn on both fists");
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            helper.assertFalse(WeaponRules.wearsGloves(player), "with a shield only the right fist punches");
            helper.succeed();
        });

        test("glove_iframes_short", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_GLOVE.get(), Items.AIR);
            Husk husk = husk(helper);
            net.minecraft.world.damagesource.DamageSource hit = player.damageSources().playerAttack(player);
            husk.hurtServer(helper.getLevel(), hit, 3.0F);
            int iframes = ServerConfig.GLOVE_IFRAME_TICKS.getAsInt();
            helper.assertTrue(husk.invulnerableTime == 10 + iframes, "a punch leaves " + iframes + " ticks of immunity (invulnerableTime "
                    + husk.invulnerableTime + ")");
            husk.invulnerableTime -= iframes;
            float before = husk.getHealth();
            husk.hurtServer(helper.getLevel(), hit, 3.0F);
            helper.assertTrue(before - husk.getHealth() > 2.5F, "the next punch 5 ticks later does full damage");
            helper.succeed();
        });

        test("heavy_punch_damage", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_GLOVE.get(), Items.AIR);
            Husk husk = husk(helper);
            facing(player, husk);
            whenTracked(helper, husk, () -> { // the punch looks the target up in the level
                float before = husk.getHealth();
                com.betterpvp.combat.HeavyPunch.perform(player, 0);
                float dealt = before - husk.getHealth();
                // 3 x 2.5 = 7.5, minus the husk's 2 armor: about 6.9.
                helper.assertTrue(dealt > 6.5F && dealt < 7.6F, "250% of a punch (took " + dealt + ")");
                helper.assertTrue(husk.getDeltaMovement().horizontalDistance() > 0.5, "a strong knockback");
                husk.invulnerableTime = 0;
                float afterFirst = husk.getHealth();
                com.betterpvp.combat.HeavyPunch.perform(player, 0);
                helper.assertTrue(husk.getHealth() == afterFirst, "no second Soco Pesado during the 2 s cooldown");
            });
        });

        test("boxing_adds_to_punches", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_GLOVE.get(), Items.AIR);
            player.getMainHandItem().enchant(enchantment(helper, com.betterpvp.registry.ModEnchantments.BOXING), 3);
            Husk husk = husk(helper);
            float damage = incomingDamage(husk, player, 3.0F);
            helper.assertTrue(Math.abs(damage - 4.5F) < 1.0E-3, "Boxing III: +1.5 on a punch (got " + damage + ")");
            helper.succeed();
        });

        // ------------------------------------------------------------ Barragem and the glove finisher (v0.3.0)
        test("barrage_hits_count", 60, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_GLOVE.get(), Items.AIR);
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.GLOVE).hits().get(); i++) {
                Combos.hit(player, ComboType.GLOVE, husk);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.GLOVE), "7 punches start the Barragem perk");
            Combos.data(player).phaseEnd[ComboType.GLOVE.ordinal()] -= 1; // the perk started a tick ago
            dealHit(helper, husk, player);
            helper.assertTrue(Combos.data(player).phase(ComboType.GLOVE) == Phase.RELOAD, "the next punch uses the perk up");
            helper.assertTrue(husk.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "the target is slowed during the barrage");
            float before = husk.getHealth();
            helper.runAfterDelay(26, () -> {
                float lost = before - husk.getHealth();
                // 8 punches of 30% of 3 (0.9 each) through the i-frames, minus the husk's armor: about 6.75.
                helper.assertTrue(lost > 6.0F && lost < 7.3F, "8 barrage punches of 30% land through the i-frames (lost " + lost + ")");
                helper.succeed();
            });
        });

        test("glove_finisher_kills", 120, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_GLOVE.get(), Items.AIR);
            Husk husk = husk(helper);
            husk.setHealth(1.0F);
            helper.assertTrue(FinisherManager.preview(player, husk, FinisherType.GLOVE, null), "the finisher should start");
            helper.succeedWhen(() -> helper.assertFalse(husk.isAlive(), "the target dies in the cutscene"));
        });

        test("heavy_punch_starts_glove_finisher", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_GLOVE.get(), Items.AIR);
            Husk husk = husk(helper);
            facing(player, husk);
            for (int i = 0; i < ComboConfig.get(ComboType.GLOVE).hits().get(); i++) {
                Combos.hit(player, ComboType.GLOVE, husk);
            }
            husk.setHealth(2.0F);
            com.betterpvp.combat.HeavyPunch.perform(player, 0);
            helper.assertTrue(FinisherManager.isInFinisher(husk), "a Soco Pesado on a weak target with the Barragem perk starts the finisher");
            helper.succeed();
        });

        // ------------------------------------------------------------ Brigão (v0.3.0)
        test("brawler_heavy_after_block", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_GLOVE.get(), Items.SHIELD);
            Husk husk = husk(helper);
            facing(player, husk);
            com.betterpvp.combat.HeavyPunch.perform(player, 0);
            helper.assertTrue(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "the Soco Pesado starts its cooldown");
            com.betterpvp.combat.DuoMechanics.onBlocked(player, husk, 4.0F);
            helper.assertFalse(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "blocking clears it (Brigão)");
            husk.invulnerableTime = 0;
            float before = husk.getHealth();
            com.betterpvp.combat.HeavyPunch.perform(player, 0);
            helper.assertTrue(husk.getHealth() < before, "so the next Soco Pesado comes right away");
            helper.assertTrue(Combos.data(player).count(ComboType.BRAWLER) == 1, "and counts for Brigão");
            helper.succeed();
        });

        test("barrage_soft_knockback", 20, helper -> {
            Husk husk = husk(helper);
            husk.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            husk.knockback(1.0, 1.0, 0.0, husk.damageSources().generic(), 1.0F);
            double normal = husk.getDeltaMovement().horizontalDistance();
            husk.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            com.betterpvp.combat.GloveMechanics.withKnockbackScale(ServerConfig.GLOVE_BARRAGE_KNOCKBACK.get().floatValue(),
                    () -> husk.knockback(1.0, 1.0, 0.0, husk.damageSources().generic(), 1.0F));
            double soft = husk.getDeltaMovement().horizontalDistance();
            helper.assertTrue(soft < normal * 0.5, "the barrage punches push much less (" + soft + " vs " + normal + ")");
            helper.succeed();
        });

        test("brawler_combo_priority", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_GLOVE.get(), Items.SHIELD);
            Husk husk = husk(helper);
            dealHit(helper, husk, player);
            helper.assertTrue(Combos.data(player).count(ComboType.GLOVE) == 0, "with the shield, punches don't count for Barragem");
            helper.assertTrue(Combos.data(player).count(ComboType.BRAWLER) == 0, "nor for Brigão (only Socos Pesados after a block)");
            helper.assertFalse(WeaponRules.wearsGloves(player), "and only the right fist punches");
            helper.succeed();
        });

        test("brawler_perk_breaks_shield", 40, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_GLOVE.get(), Items.SHIELD);
            ServerPlayer blocker = holding(helper, Items.AIR, Items.SHIELD);
            net.minecraft.world.phys.Vec3 spot = helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1.0, 1.5));
            blocker.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            blocker.startUsingItem(InteractionHand.OFF_HAND);
            for (int i = 0; i < 10 && !blocker.isBlocking(); i++) {
                blocker.doTick();
            }
            helper.assertTrue(blocker.isBlocking(), "the target has its shield up");
            player.snapTo(blocker.getX(), blocker.getY(), blocker.getZ() + 2.5, 180.0F, 0.0F);
            for (int i = 0; i < ComboConfig.get(ComboType.BRAWLER).hits().get(); i++) {
                Combos.hit(player, ComboType.BRAWLER, blocker);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.BRAWLER), "the Brigão perk is on");
            com.betterpvp.combat.HeavyPunch.hit(player, blocker, false);
            helper.assertFalse(blocker.isUsingItem(), "the Soco Pesado knocks the shield aside");
            helper.assertTrue(blocker.getCooldowns().isOnCooldown(new ItemStack(Items.SHIELD)), "and it stays down");
            helper.succeed();
        });

        // ------------------------------------------------------------ Bandagem (v0.3.0)
        test("bleeding_cured_by_bandage", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.BANDAGE.get(), Items.AIR);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            player.getMainHandItem().setCount(2);
            player.setHealth(10.0F);
            com.betterpvp.combat.Bleeding.apply(player, null);
            helper.assertTrue(com.betterpvp.combat.Bleeding.isBleeding(player), "the player is bleeding");
            ItemStack bandage = player.getMainHandItem();
            bandage.finishUsingItem(helper.getLevel(), player);
            helper.assertFalse(com.betterpvp.combat.Bleeding.isBleeding(player), "the bandage stops the bleeding");
            helper.assertTrue(Math.abs(player.getHealth() - 14.0F) < 1.0E-3, "and heals 2 hearts (health " + player.getHealth() + ")");
            helper.assertTrue(bandage.getCount() == 1, "one bandage is used");
            helper.succeed();
        });

        test("bandage_needs_standing_still", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.BANDAGE.get(), Items.AIR);
            player.startUsingItem(InteractionHand.MAIN_HAND);
            helper.assertTrue(player.isUsingItem(), "wrapping the bandage");
            ItemStack bandage = player.getMainHandItem();
            player.xo = player.getX();
            player.zo = player.getZ();
            bandage.getItem().onUseTick(helper.getLevel(), player, bandage, 30);
            helper.assertTrue(player.isUsingItem(), "standing still keeps wrapping");
            player.xo = player.getX() - 0.3; // moved this tick
            bandage.getItem().onUseTick(helper.getLevel(), player, bandage, 29);
            helper.assertFalse(player.isUsingItem(), "moving cancels it");
            helper.succeed();
        });

        // ------------------------------------------------------------ Tridente de Sangue (v0.4.0)
        test("blood_trident_stats", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.BLOOD_TRIDENT.get(), Items.AIR);
            double damage = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            helper.assertTrue(Math.abs(damage - 10.0) < 1.0E-3, "melee damage 10 (trident 9), was " + damage);
            helper.assertTrue(player.getMainHandItem().getMaxDamage() == 500, "500 durability");
            helper.assertTrue(player.getMainHandItem().is(net.minecraft.tags.ItemTags.TRIDENT_ENCHANTABLE), "takes the trident's enchantments");
            helper.succeed();
        });

        test("blood_trident_thrown_damage", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.BLOOD_TRIDENT.get(), Items.AIR);
            Husk husk = husk(helper);
            var trident = new com.betterpvp.combat.BloodThrownTrident(helper.getLevel(), player,
                    new ItemStack(com.betterpvp.registry.ModItems.BLOOD_TRIDENT.get()));
            LivingIncomingDamageEvent event = new LivingIncomingDamageEvent(husk,
                    new DamageContainer(player.damageSources().trident(trident, player), 8.0F));
            NeoForge.EVENT_BUS.post(event);
            helper.assertTrue(Math.abs(event.getAmount() - 10.0F) < 1.0E-3, "thrown: 8 + 2, was " + event.getAmount());
            helper.succeed();
        });

        test("blood_trident_combo_and_drain", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.BLOOD_TRIDENT.get(), Items.AIR);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            Husk husk = husk(helper);
            int hits = ComboConfig.get(ComboType.BLOOD_TRIDENT).hits().get();
            for (int i = 0; i < hits; i++) {
                dealHit(helper, husk, player);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.BLOOD_TRIDENT), hits + " hits start the perk");
            helper.assertFalse(husk.hasEffect(com.betterpvp.registry.ModEffects.HEARTS_STOLEN), "the hit that completes it doesn't use it");
            player.setHealth(10.0F);
            dealHit(helper, husk, player);
            helper.assertTrue(Math.abs(husk.getMaxHealth() - 14.0F) < 1.0E-3, "the target loses 3 max hearts (max " + husk.getMaxHealth() + ")");
            helper.assertTrue(Math.abs(player.getMaxHealth() - 26.0F) < 1.0E-3, "the attacker gains them (max " + player.getMaxHealth() + ")");
            helper.assertTrue(Math.abs(player.getHealth() - 16.0F) < 1.0E-3, "and the health that comes with them (" + player.getHealth() + ")");
            helper.assertTrue(com.betterpvp.combat.Bleeding.isBleeding(husk), "the target bleeds");
            helper.assertTrue(husk.getEffect(com.betterpvp.registry.ModEffects.HEARTS_STOLEN).getDuration() == 600, "for 30 s");
            helper.assertTrue(Combos.data(player).phase(ComboType.BLOOD_TRIDENT) == Phase.RELOAD, "one use, then the Reload Time");
            husk.removeAllEffects(); // what milk does
            helper.assertTrue(husk.hasEffect(com.betterpvp.registry.ModEffects.HEARTS_STOLEN), "milk doesn't give the hearts back");
            helper.succeed();
        });

        test("blood_trident_combo_interruptible", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.BLOOD_TRIDENT.get(), Items.AIR);
            Husk husk = husk(helper);
            dealHit(helper, husk, player);
            dealHit(helper, husk, player);
            helper.assertTrue(Combos.data(player).count(ComboType.BLOOD_TRIDENT) == 2, "2 hits counted");
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(player,
                    new DamageContainer(player.damageSources().mobAttack(husk), 2.0F)));
            helper.assertTrue(Combos.data(player).count(ComboType.BLOOD_TRIDENT) == 0, "taking damage resets it");
            helper.succeed();
        });

        test("blood_trident_never_below_one_heart", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.BLOOD_TRIDENT.get(), Items.AIR);
            var chicken = helper.spawnWithNoFreeWill(EntityTypes.CHICKEN, 1, 1, 1); // 4 max health
            com.betterpvp.combat.BloodTrident.drain(player, chicken);
            helper.assertTrue(Math.abs(chicken.getMaxHealth() - 2.0F) < 1.0E-3, "a 2-heart mob keeps 1 (max " + chicken.getMaxHealth() + ")");
            helper.succeed();
        });

        test("blood_trident_no_finisher", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.BLOOD_TRIDENT.get(), Items.AIR);
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.BLOOD_TRIDENT).hits().get(); i++) {
                Combos.hit(player, ComboType.BLOOD_TRIDENT, husk);
            }
            husk.setHealth(1.0F);
            helper.assertTrue(com.betterpvp.finisher.FinisherManager.availableFinisher(player, husk) == null, "no finisher");
            helper.succeed();
        });

        test("abyss_blade_no_finisher", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.ABYSS_BLADE.get(), Items.AIR);
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.ABYSS_BLADE).hits().get(); i++) {
                Combos.hit(player, ComboType.ABYSS_BLADE, husk);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.ABYSS_BLADE), "the Fúria is on");
            husk.setHealth(1.0F);
            helper.assertTrue(com.betterpvp.finisher.FinisherManager.availableFinisher(player, husk) == null, "no finisher");
            AttackEntityEvent attack = new AttackEntityEvent(player, husk);
            NeoForge.EVENT_BUS.post(attack);
            helper.assertFalse(com.betterpvp.finisher.FinisherManager.isInFinisher(husk), "a hit starts no cutscene");
            helper.succeed();
        });

        test("altar_ritual_blood_trident", 40, helper -> {
            ServerPlayer player = holding(helper, Items.TRIDENT, Items.AIR);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            ItemStack trident = player.getMainHandItem();
            trident.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.LOYALTY), 3);
            trident.setDamageValue(100);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.BLOOD_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("blood_trident"));
            helper.assertTrue(ritual != null, "the blood trident ritual is loaded");
            helper.assertTrue(com.betterpvp.altar.AltarRituals.plan(ritual, com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar)) == null,
                    "nothing on the altar: no ritual");
            for (var offering : ritual.offerings()) {
                ItemStack stack = new ItemStack(offering.item().items().findFirst().orElseThrow(), offering.count());
                var entity = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(),
                        altar.getX() + 0.5, altar.getY() + 1.1, altar.getZ() + 0.5, stack);
                entity.setNoGravity(true);
                entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                helper.getLevel().addFreshEntity(entity);
            }
            var plan = com.betterpvp.altar.AltarRituals.plan(ritual, com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar));
            helper.assertTrue(plan != null, "all the offerings are on the altar");
            com.betterpvp.altar.AltarRituals.perform(helper.getLevel(), altar, player, InteractionHand.MAIN_HAND, trident, ritual, plan);
            ItemStack result = player.getMainHandItem();
            helper.assertTrue(com.betterpvp.combat.BloodTrident.isBloodTrident(result), "the trident became the blood trident");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.LOYALTY)) == 3,
                    "its enchantments stay");
            helper.assertTrue(result.getDamageValue() == 0, "repaired");
            helper.assertTrue(Math.abs(player.getHealth() - (20.0F - ritual.healthCost())) < 1.0E-3, "the blood is paid (" + player.getHealth() + ")");
            helper.assertTrue(com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar).isEmpty(), "the offerings are used up");
            helper.succeed();
        });

        // ------------------------------------------------------------ Lâmina do Abismo (v0.4.0)
        test("abyss_blade_stats", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.ABYSS_BLADE.get(), Items.AIR);
            ItemStack blade = player.getMainHandItem();
            double damage = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            double speed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
            double reach = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE);
            helper.assertTrue(Math.abs(damage - 13.0) < 1.0E-3, "13 damage, was " + damage);
            helper.assertTrue(Math.abs(speed - 0.7) < 1.0E-3, "0.7 attacks/s, was " + speed);
            helper.assertTrue(Math.abs(reach - 3.5) < 1.0E-3, "3.5 reach, was " + reach);
            helper.assertTrue(blade.getMaxDamage() == 2500, "2500 durability");
            helper.assertTrue(blade.supportsEnchantment(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS)), "takes Sharpness");
            helper.assertTrue(blade.supportsEnchantment(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.FIRE_ASPECT)), "takes Fire Aspect");
            helper.assertFalse(blade.supportsEnchantment(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SWEEPING_EDGE)), "no Sweeping Edge");
            helper.assertFalse(WeaponRules.isSword(blade), "not a sword (no stab, no sword combo)");
            helper.assertTrue(com.betterpvp.backslot.BackSlot.placeOf(blade) == com.betterpvp.backslot.BackSlot.Place.BACK, "goes on the back");
            helper.succeed();
        });

        test("abyss_blade_offhand_locked", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.ABYSS_BLADE.get(), Items.SHIELD);
            helper.assertTrue(player.getOffhandItem().isEmpty(), "the shield left the off hand");
            helper.assertTrue(player.getInventory().contains(new ItemStack(Items.SHIELD)), "and went to the inventory");
            var swap = new net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent.Hands(player);
            NeoForge.EVENT_BUS.post(swap);
            helper.assertTrue(swap.isCanceled(), "F can't put the blade in the off hand");
            helper.succeed();
        });

        test("abyss_blade_sweep_full_damage", 20, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(com.betterpvp.registry.ModItems.ABYSS_BLADE.get()));
            net.minecraft.world.phys.Vec3 spot = helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1.0, 1.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F); // looking +Z
            player.doTick();
            Husk primary = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 3.5));
            Husk side = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(4.0, 1.0, 2.5));
            Husk otherSide = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(1.0, 1.0, 2.0));
            Husk behind = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 0.0));
            player.getData(com.betterpvp.registry.ModAttachments.COMBAT).swingStrength = 1.0F;
            com.betterpvp.combat.AbyssBlade.sweep(player, primary);
            helper.assertTrue(primary.getHealth() == primary.getMaxHealth(), "the main target is the vanilla hit's, not the sweep's");
            helper.assertTrue(side.getMaxHealth() - side.getHealth() >= 10.0F, "a target in the arc takes the full hit (" + side.getHealth() + ")");
            helper.assertTrue(otherSide.getMaxHealth() - otherSide.getHealth() >= 10.0F, "on both sides (" + otherSide.getHealth() + ")");
            helper.assertTrue(behind.getHealth() == behind.getMaxHealth(), "nothing behind the player");
            helper.succeed();
        });

        test("abyss_blade_guard", 20, helper -> {
            ItemStack blade = new ItemStack(com.betterpvp.registry.ModItems.ABYSS_BLADE.get());
            var guard = blade.get(net.minecraft.core.component.DataComponents.BLOCKS_ATTACKS);
            helper.assertTrue(guard != null, "right click guards");
            Husk husk = husk(helper);
            var melee = husk.damageSources().mobAttack(husk);
            var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(EntityTypes.ARROW, helper.getLevel());
            var shot = husk.damageSources().arrow(arrow, husk);
            helper.assertTrue(Math.abs(guard.resolveBlockedDamage(melee, 10.0F, 0.0) - 6.0F) < 1.0E-3, "60% of a hit from the front");
            helper.assertTrue(Math.abs(guard.resolveBlockedDamage(shot, 10.0F, 0.0) - 10.0F) < 1.0E-3, "all of an arrow");
            helper.assertTrue(guard.resolveBlockedDamage(melee, 10.0F, Math.PI) == 0.0F, "nothing from behind");
            helper.assertTrue(guard.disableCooldownScale() == 0.0F, "axes can't disable it");
            helper.succeed();
        });

        test("abyss_blade_low_hp_bonus", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.ABYSS_BLADE.get(), Items.AIR);
            helper.assertTrue(com.betterpvp.combat.AbyssBlade.lowHealthBonus(player) == 0.0F, "full health: +0%");
            player.setHealth(2.0F);
            helper.assertTrue(Math.abs(com.betterpvp.combat.AbyssBlade.lowHealthBonus(player) - 0.5F) < 1.0E-3, "10% health: +50%");
            Husk husk = husk(helper);
            LivingIncomingDamageEvent event = new LivingIncomingDamageEvent(husk,
                    new DamageContainer(player.damageSources().playerAttack(player), 10.0F));
            NeoForge.EVENT_BUS.post(event);
            helper.assertTrue(Math.abs(event.getAmount() - 15.0F) < 1.0E-3, "10 becomes 15, was " + event.getAmount());
            helper.succeed();
        });

        test("abyss_blade_combo_and_fury", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.ABYSS_BLADE.get(), Items.AIR);
            Husk husk = husk(helper);
            int hits = ComboConfig.get(ComboType.ABYSS_BLADE).hits().get();
            for (int i = 0; i < hits - 1; i++) {
                dealHit(helper, husk, player);
            }
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(player,
                    new DamageContainer(player.damageSources().mobAttack(husk), 2.0F)));
            helper.assertTrue(Combos.data(player).count(ComboType.ABYSS_BLADE) == hits - 1, "taking damage doesn't reset it");
            dealHit(helper, husk, player);
            helper.assertTrue(Combos.isPerkActive(player, ComboType.ABYSS_BLADE), hits + " swings start the Fúria");
            helper.assertTrue(player.hasEffect(com.betterpvp.registry.ModEffects.FURY), "the Fúria effect is on");
            LivingIncomingDamageEvent event = new LivingIncomingDamageEvent(husk,
                    new DamageContainer(player.damageSources().playerAttack(player), 10.0F));
            NeoForge.EVENT_BUS.post(event);
            helper.assertTrue(Math.abs(event.getAmount() - 13.0F) < 1.0E-3, "+30% damage, was " + event.getAmount());
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 100));
            helper.assertFalse(player.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "no Slowness during the Fúria");
            player.removeAllEffects(); // what milk does
            helper.assertTrue(player.hasEffect(com.betterpvp.registry.ModEffects.FURY), "milk doesn't calm it");
            helper.assertTrue(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE) >= 1.0,
                    "no knockback");
            player.setHealth(10.0F);
            var state = player.getData(com.betterpvp.registry.ModAttachments.COMBAT);
            state.bladeSweeping = true; // as a sweep target: only the life steal, no new sweep around
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(husk,
                    new DamageContainer(player.damageSources().playerAttack(player), 10.0F)));
            state.bladeSweeping = false;
            helper.assertTrue(Math.abs(player.getHealth() - 11.5F) < 1.0E-3, "15% life steal (" + player.getHealth() + ")");
            helper.succeed();
        });

        test("abyss_blade_fury_aftermath", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.ABYSS_BLADE.get(), Items.AIR);
            player.getFoodData().setFoodLevel(20);
            com.betterpvp.combat.AbyssBlade.exhaust(player);
            var weakness = player.getEffect(net.minecraft.world.effect.MobEffects.WEAKNESS);
            var slowness = player.getEffect(net.minecraft.world.effect.MobEffects.SLOWNESS);
            helper.assertTrue(weakness != null && weakness.getDuration() == 160 && weakness.getAmplifier() == 0, "Weakness I for 8 s");
            helper.assertTrue(slowness != null && slowness.getDuration() == 160 && slowness.getAmplifier() == 0, "Slowness I for 8 s");
            helper.assertTrue(player.getFoodData().getFoodLevel() == 14, "6 hunger points (" + player.getFoodData().getFoodLevel() + ")");
            helper.succeed();
        });

        test("abyss_blade_spin", 20, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(com.betterpvp.registry.ModItems.ABYSS_BLADE.get()));
            net.minecraft.world.phys.Vec3 spot = helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1.0, 2.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            player.doTick();
            Husk front = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 4.5));
            Husk behind = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 0.5));
            Husk far = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 9.0));
            com.betterpvp.combat.AbyssBlade.spin(player, 1.0F);
            helper.assertTrue(front.getHealth() < front.getMaxHealth(), "the Giro hits in front");
            helper.assertTrue(behind.getHealth() < behind.getMaxHealth(), "and behind");
            helper.assertTrue(far.getHealth() == far.getMaxHealth(), "not beyond its radius");
            helper.assertTrue(Combos.data(player).count(ComboType.ABYSS_BLADE) == 2, "it counts 2 Massacre hits ("
                    + Combos.data(player).count(ComboType.ABYSS_BLADE) + ")");
            helper.succeed();
        });

        test("altar_ritual_abyss_blade", 40, helper -> {
            ServerPlayer player = holding(helper, Items.NETHERITE_SWORD, Items.AIR);
            ItemStack sword = player.getMainHandItem();
            sword.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 5);
            sword.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SWEEPING_EDGE), 3);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.ABYSS_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("abyss_blade"));
            helper.assertTrue(ritual != null, "the abyss blade ritual is loaded");
            for (var offering : ritual.offerings()) {
                ItemStack stack = new ItemStack(offering.item().items().findFirst().orElseThrow(), offering.count());
                var entity = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(),
                        altar.getX() + 0.5, altar.getY() + 1.1, altar.getZ() + 0.5, stack);
                entity.setNoGravity(true);
                entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                helper.getLevel().addFreshEntity(entity);
            }
            var plan = com.betterpvp.altar.AltarRituals.plan(ritual, com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar));
            helper.assertTrue(plan != null, "all the offerings are on the altar");
            com.betterpvp.altar.AltarRituals.perform(helper.getLevel(), altar, player, InteractionHand.MAIN_HAND, sword, ritual, plan);
            ItemStack result = player.getMainHandItem();
            helper.assertTrue(com.betterpvp.combat.AbyssBlade.isAbyssBlade(result), "the sword became the Lâmina do Abismo");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS)) == 5,
                    "Sharpness stays");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SWEEPING_EDGE)) == 0,
                    "Sweeping Edge doesn't");
            helper.succeed();
        });

        // ------------------------------------------------------------ Rompe-Terra (v0.4.0)
        test("earthbreaker_stats", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.EARTHBREAKER.get(), Items.AIR);
            ItemStack axe = player.getMainHandItem();
            double damage = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            double speed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
            double move = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            double base = player.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            helper.assertTrue(Math.abs(damage - 12.0) < 1.0E-3, "12 damage, was " + damage);
            helper.assertTrue(Math.abs(speed - 0.8) < 1.0E-3, "0.8 attacks/s, was " + speed);
            helper.assertTrue(Math.abs(move - base * 0.85) < 1.0E-4, "-15% movement speed (" + move + " of " + base + ")");
            helper.assertTrue(axe.getMaxDamage() == 2500, "2500 durability");
            helper.assertTrue(axe.supportsEnchantment(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS)), "takes Sharpness");
            helper.assertTrue(axe.supportsEnchantment(enchantment(helper, com.betterpvp.registry.ModEnchantments.HEAVY_SLASH)), "takes Heavy Slash");
            helper.assertFalse(axe.supportsEnchantment(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SWEEPING_EDGE)), "no Sweeping Edge");
            helper.assertFalse(WeaponRules.isAxe(axe), "not an axe for the game (no axe combo, Muralha nor axe finisher)");
            helper.assertTrue(WeaponRules.isSpecialWeapon(axe) && WeaponRules.isTwoHanded(axe), "special and two-handed");
            helper.assertTrue(WeaponRules.canChargeHeavy(player), "G charges its heavy attack (the Terremoto)");
            var weapon = axe.get(net.minecraft.core.component.DataComponents.WEAPON);
            helper.assertTrue(weapon != null && weapon.disableBlockingForSeconds() >= 5.0F, "its hits disable shields like an axe");
            helper.assertTrue(com.betterpvp.backslot.BackSlot.placeOf(axe) == com.betterpvp.backslot.BackSlot.Place.BACK, "goes on the back");
            helper.succeed();
        });

        test("earthbreaker_offhand_locked", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.EARTHBREAKER.get(), Items.SHIELD);
            helper.assertTrue(player.getOffhandItem().isEmpty(), "the shield left the off hand");
            helper.assertTrue(player.getInventory().contains(new ItemStack(Items.SHIELD)), "and went to the inventory");
            var swap = new net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent.Hands(player);
            NeoForge.EVENT_BUS.post(swap);
            helper.assertTrue(swap.isCanceled(), "F can't put it in the off hand");
            helper.succeed();
        });

        test("earthbreaker_armor_ignore", 20, helper -> {
            ServerPlayer breaker = holding(helper, com.betterpvp.registry.ModItems.EARTHBREAKER.get(), Items.AIR);
            ServerPlayer plainPlayer = holding(helper, Items.AIR, Items.AIR);
            Husk plain = husk(helper);
            Husk broken = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 3, 1, 1);
            for (Husk husk : new Husk[] {plain, broken}) {
                husk.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
                husk.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
            }
            boolean[] done = {false};
            helper.onEachTick(() -> {
                if (done[0] || plain.getArmorValue() <= 10 || broken.getArmorValue() <= 10) { // the armor applies on their tick
                    return;
                }
                done[0] = true;
                float before = plain.getHealth();
                plain.hurtServer(helper.getLevel(), plainPlayer.damageSources().playerAttack(plainPlayer), 10.0F);
                broken.hurtServer(helper.getLevel(), breaker.damageSources().playerAttack(breaker), 10.0F);
                float plainLoss = before - plain.getHealth();
                float brokenLoss = before - broken.getHealth();
                helper.assertTrue(plainLoss < 8.0F, "the netherite reduces the plain hit (" + plainLoss + ")");
                helper.assertTrue(brokenLoss > plainLoss + 0.5F, "the Rompe-Terra goes through part of the armor ("
                        + brokenLoss + " vs " + plainLoss + ")");
                helper.succeed();
            });
        });

        test("earthbreaker_no_knockback_charging", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.EARTHBREAKER.get(), Items.AIR);
            var resistance = net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE;
            helper.assertTrue(player.getAttributeValue(resistance) < 1.0, "knockback as usual when not charging");
            var state = player.getData(com.betterpvp.registry.ModAttachments.COMBAT);
            state.heavyChargeStart = helper.getLevel().getGameTime();
            player.doTick();
            helper.assertTrue(player.getAttributeValue(resistance) >= 1.0, "no knockback while charging the Terremoto");
            state.heavyChargeStart = -1;
            player.doTick();
            helper.assertTrue(player.getAttributeValue(resistance) < 1.0, "back to normal after it");
            helper.succeed();
        });

        test("earthbreaker_quake_area", 20, helper -> {
            ServerPlayer player = earthbreakerAt(helper, 2.5, 2.5);
            Husk front = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 5.0));
            Husk behind = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 0.5));
            Husk far = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 7.0));
            com.betterpvp.combat.Earthbreaker.quake(player, 1.0F, 0.5F);
            helper.assertTrue(front.getHealth() < front.getMaxHealth(), "the Terremoto hits 2.5 blocks in front");
            helper.assertTrue(behind.getHealth() < behind.getMaxHealth(), "and behind");
            helper.assertTrue(front.getDeltaMovement().y > 0.5 && behind.getDeltaMovement().y > 0.5,
                    "and throws them up (" + front.getDeltaMovement().y + ")");
            helper.assertTrue(far.getHealth() == far.getMaxHealth() && far.getDeltaMovement().y <= 0.0, "nothing 4.5 blocks away");
            helper.assertTrue(Combos.data(player).count(ComboType.EARTHBREAKER) == 2, "it counts 2 Tremor hits ("
                    + Combos.data(player).count(ComboType.EARTHBREAKER) + ")");
            helper.succeed();
        });

        test("earthbreaker_quake_disables_shields", 20, helper -> {
            ServerPlayer player = earthbreakerAt(helper, 2.5, 2.5);
            ServerPlayer blocker = helper.makeMockServerPlayerInLevel();
            blocker.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            net.minecraft.world.phys.Vec3 spot = helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1.0, 4.5));
            blocker.snapTo(spot.x, spot.y, spot.z, 180.0F, 0.0F); // facing the player
            blocker.startUsingItem(InteractionHand.OFF_HAND);
            ItemStack shield = blocker.getOffhandItem();
            com.betterpvp.combat.Earthbreaker.quake(player, 1.0F, 0.5F);
            helper.assertFalse(blocker.getCooldowns().isOnCooldown(shield), "a half charge doesn't disable the shield");
            com.betterpvp.combat.Earthbreaker.quake(player, 1.0F, 1.0F);
            helper.assertTrue(blocker.getCooldowns().isOnCooldown(shield), "a full charge does");
            helper.assertFalse(blocker.isUsingItem(), "and lowers it");
            helper.succeed();
        });

        test("earthbreaker_dash_penalty", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.EARTHBREAKER.get(), Items.AIR);
            int normal = ServerConfig.DASH_COOLDOWN.getAsInt();
            helper.assertTrue(com.betterpvp.movement.MovementRules.dashCooldown(player) == normal * 2,
                    "double Dash cooldown with it in hand (" + com.betterpvp.movement.MovementRules.dashCooldown(player) + ")");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            helper.assertTrue(com.betterpvp.movement.MovementRules.dashCooldown(player) == normal, "normal without it");
            helper.succeed();
        });

        test("earthbreaker_combo_and_abalo", 20, helper -> {
            ServerPlayer player = earthbreakerAt(helper, 2.5, 2.5);
            Husk near = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 4.5));
            Husk far = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 7.5));
            dealHit(helper, near, player);
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(player,
                    new DamageContainer(player.damageSources().mobAttack(near), 2.0F)));
            helper.assertTrue(Combos.data(player).count(ComboType.EARTHBREAKER) == 1, "a hit counts 1 and taking damage doesn't reset it");
            com.betterpvp.combat.Earthbreaker.quake(player, 1.0F, 0.5F);
            helper.assertTrue(Combos.isPerkActive(player, ComboType.EARTHBREAKER), "a Terremoto that lands completes the Tremor");
            helper.assertTrue(far.getHealth() == far.getMaxHealth(), "5 blocks away is out of the normal Terremoto");
            com.betterpvp.combat.Earthbreaker.quake(player, 1.0F, 0.5F);
            helper.assertTrue(far.getHealth() < far.getMaxHealth(), "the Abalo reaches twice as far");
            helper.assertTrue(com.betterpvp.combat.Stun.isStunned(far) && com.betterpvp.combat.Stun.isStunned(near), "and stuns");
            helper.assertFalse(Combos.isPerkActive(player, ComboType.EARTHBREAKER), "one use");
            helper.succeed();
        });

        test("earthbreaker_no_finisher", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.EARTHBREAKER.get(), Items.AIR);
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.EARTHBREAKER).hits().get(); i++) {
                Combos.hit(player, ComboType.EARTHBREAKER, husk);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.EARTHBREAKER), "the Abalo is ready");
            husk.setHealth(1.0F);
            helper.assertTrue(com.betterpvp.finisher.FinisherManager.availableFinisher(player, husk) == null, "no finisher");
            AttackEntityEvent attack = new AttackEntityEvent(player, husk);
            NeoForge.EVENT_BUS.post(attack);
            helper.assertFalse(com.betterpvp.finisher.FinisherManager.isInFinisher(husk), "a hit starts no cutscene");
            helper.succeed();
        });

        test("altar_ritual_earthbreaker", 40, helper -> {
            ServerPlayer player = holding(helper, Items.NETHERITE_AXE, Items.AIR);
            ItemStack axe = player.getMainHandItem();
            axe.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 5);
            axe.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY), 5);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.EARTH_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("earthbreaker"));
            helper.assertTrue(ritual != null, "the Rompe-Terra ritual is loaded");
            for (var offering : ritual.offerings()) {
                ItemStack stack = new ItemStack(offering.item().items().findFirst().orElseThrow(), offering.count());
                var entity = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(),
                        altar.getX() + 0.5, altar.getY() + 1.1, altar.getZ() + 0.5, stack);
                entity.setNoGravity(true);
                entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                helper.getLevel().addFreshEntity(entity);
            }
            var plan = com.betterpvp.altar.AltarRituals.plan(ritual, com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar));
            helper.assertTrue(plan != null, "all the offerings are on the altar");
            com.betterpvp.altar.AltarRituals.perform(helper.getLevel(), altar, player, InteractionHand.MAIN_HAND, axe, ritual, plan);
            ItemStack result = player.getMainHandItem();
            helper.assertTrue(com.betterpvp.combat.Earthbreaker.isEarthbreaker(result), "the axe became the Rompe-Terra");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS)) == 5,
                    "Sharpness stays");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY)) == 0,
                    "Efficiency (a tool's) doesn't");
            helper.succeed();
        });

        // ------------------------------------------------------------ Martelo do Trovão (v0.4.0)
        test("thunder_hammer_stats", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.THUNDER_HAMMER.get(), Items.AIR);
            ItemStack hammer = player.getMainHandItem();
            double damage = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            double speed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
            helper.assertTrue(Math.abs(damage - 8.0) < 1.0E-3, "8 damage, was " + damage);
            helper.assertTrue(Math.abs(speed - 0.6) < 1.0E-3, "0.6 attacks/s, was " + speed);
            helper.assertTrue(hammer.getMaxDamage() == 2200, "2200 durability");
            for (var key : java.util.List.of(net.minecraft.world.item.enchantment.Enchantments.DENSITY,
                    net.minecraft.world.item.enchantment.Enchantments.BREACH, net.minecraft.world.item.enchantment.Enchantments.WIND_BURST)) {
                helper.assertTrue(hammer.supportsEnchantment(enchantment(helper, key)), "takes " + key.identifier());
            }
            helper.assertTrue(hammer.getItem() instanceof net.minecraft.world.item.MaceItem, "a mace for the game (smash attack)");
            helper.assertFalse(WeaponRules.isMace(hammer), "not a mace for the mod (no chain, no mace combo)");
            helper.assertTrue(WeaponRules.isSpecialWeapon(hammer) && !WeaponRules.isTwoHanded(hammer), "special, one hand");
            helper.assertTrue(com.betterpvp.backslot.BackSlot.placeOf(hammer) == com.betterpvp.backslot.BackSlot.Place.BACK, "goes on the back");
            helper.succeed();
        });

        test("thunder_hammer_strike_no_debuff", 40, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.THUNDER_HAMMER.get(), Items.AIR);
            net.minecraft.world.entity.animal.pig.Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new net.minecraft.world.phys.Vec3(2.5, 1.0, 1.5));
            aimAt(helper, player, pig, 6.0);
            float before = pig.getHealth();
            com.betterpvp.combat.ThunderHammer.strike(player);
            float strike = ServerConfig.THUNDER_STRIKE_DAMAGE.get().floatValue();
            helper.assertTrue(before - pig.getHealth() >= Math.min(before, strike) - 0.1F, "the Raio deals " + strike + " (" + (before - pig.getHealth()) + ")");
            helper.assertTrue(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "the cooldown starts");
            helper.assertTrue(Combos.data(player).count(ComboType.THUNDER_HAMMER) == 1, "it counts 1 for the Tempestade");
            helper.runAfterDelay(6, () -> {
                helper.assertTrue(pig.isAlive() && !pig.isRemoved(), "the pig is still a pig (no conversion)");
                helper.assertTrue(pig.getRemainingFireTicks() <= 0, "and isn't on fire");
                helper.assertTrue(pig.getActiveEffects().isEmpty(), "and has no effect");
                helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.ZombifiedPiglin.class,
                        pig.getBoundingBox().inflate(4.0)).isEmpty(), "no zombified piglin");
                helper.succeed();
            });
        });

        test("thunder_hammer_no_target", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.THUNDER_HAMMER.get(), Items.AIR);
            player.snapTo(player.getX(), player.getY(), player.getZ(), 0.0F, -90.0F); // at the sky (other tests' mobs are around)
            com.betterpvp.combat.ThunderHammer.strike(player);
            helper.assertFalse(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "no target: no strike, no cooldown");
            helper.succeed();
        });

        test("thunder_hammer_tempestade_and_ira", 120, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.THUNDER_HAMMER.get(), Items.AIR);
            Husk husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 1.5));
            Husk near = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(3.7, 1.0, 1.5));
            for (Husk h : java.util.List.of(husk, near)) {
                h.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200.0);
                h.setHealth(200.0F);
                h.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            }
            Combos.hit(player, ComboType.THUNDER_HAMMER, husk);
            Combos.hit(player, ComboType.THUNDER_HAMMER, husk);
            Combos.interrupt(player, ComboType.THUNDER_HAMMER);
            helper.assertTrue(Combos.data(player).count(ComboType.THUNDER_HAMMER) == 2, "not interruptible: taking damage keeps the count");
            for (int i = 0; i < 3; i++) {
                Combos.hit(player, ComboType.THUNDER_HAMMER, husk);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.THUNDER_HAMMER), "5 hits: the Ira do Trovão");
            aimAt(helper, player, husk, 6.0);
            float before = husk.getHealth();
            com.betterpvp.combat.ThunderHammer.strike(player);
            helper.assertTrue(player.getData(com.betterpvp.registry.ModAttachments.COMBAT).thunderCharging, "the hammer charges first");
            helper.assertTrue(husk.getHealth() == before, "nothing falls while it charges");
            int bolts = ServerConfig.THUNDER_BARRAGE_BOLTS.getAsInt();
            float each = ServerConfig.THUNDER_BARRAGE_DAMAGE.get().floatValue();
            int done = ServerConfig.THUNDER_CHARGE_TICKS.getAsInt() + bolts * ServerConfig.THUNDER_BARRAGE_INTERVAL.getAsInt() + 5;
            helper.runAfterDelay(done, () -> {
                float lost = before - husk.getHealth();
                helper.assertTrue(lost >= bolts * each - 0.1F, "every bolt hits in full, through the netherite and the hurt cooldown ("
                        + lost + " of " + bolts * each + ")");
                helper.assertTrue(near.getHealth() < near.getMaxHealth(), "the enemy next to the target is struck too");
                helper.assertFalse(Combos.isPerkActive(player, ComboType.THUNDER_HAMMER), "the perk is spent");
                helper.assertFalse(player.getData(com.betterpvp.registry.ModAttachments.COMBAT).thunderCharging, "the charge is over");
                helper.succeed();
            });
        });

        test("thunder_hammer_no_finisher", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.THUNDER_HAMMER.get(), Items.AIR);
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.THUNDER_HAMMER).hits().get(); i++) {
                Combos.hit(player, ComboType.THUNDER_HAMMER, husk);
            }
            husk.setHealth(1.0F);
            helper.assertTrue(com.betterpvp.finisher.FinisherManager.availableFinisher(player, husk) == null, "no finisher");
            helper.succeed();
        });

        test("altar_ritual_thunder_hammer_needs_storm", 40, helper -> {
            ServerPlayer player = holding(helper, Items.MACE, Items.AIR);
            ItemStack mace = player.getMainHandItem();
            mace.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.DENSITY), 4);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.THUNDER_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("thunder_hammer"));
            helper.assertTrue(ritual != null && ritual.thunderOnly(), "the Martelo's ritual is loaded and needs a thunderstorm");
            dropOfferings(helper, altar, ritual);
            net.minecraft.server.level.ServerLevel level = helper.getLevel();
            float rain = level.getRainLevel(1.0F);
            float thunder = level.getThunderLevel(1.0F) / Math.max(rain, 1.0E-3F);
            try {
                level.setRainLevel(0.0F);
                level.setThunderLevel(0.0F);
                var clear = com.betterpvp.altar.AltarRituals.tryRitual(level, altar, player, InteractionHand.MAIN_HAND, mace);
                helper.assertTrue(clear == com.betterpvp.altar.AltarRituals.Result.FAILED && WeaponRules.isMace(player.getMainHandItem()),
                        "clear sky: nothing happens");
                level.setRainLevel(1.0F);
                level.setThunderLevel(1.0F);
                var storm = com.betterpvp.altar.AltarRituals.tryRitual(level, altar, player, InteractionHand.MAIN_HAND, player.getMainHandItem());
                helper.assertTrue(storm == com.betterpvp.altar.AltarRituals.Result.DONE, "in a thunderstorm it's done");
            } finally {
                level.setRainLevel(rain);
                level.setThunderLevel(thunder);
            }
            ItemStack result = player.getMainHandItem();
            helper.assertTrue(com.betterpvp.combat.ThunderHammer.isThunderHammer(result), "the mace became the Martelo do Trovão");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.DENSITY)) == 4,
                    "Density stays");
            helper.succeed();
        });

        // ------------------------------------------------------------ Besta Sônica (v0.4.0)
        test("sonic_crossbow_stats", 20, helper -> {
            ItemStack crossbow = new ItemStack(com.betterpvp.registry.ModItems.SONIC_CROSSBOW.get());
            helper.assertTrue(crossbow.getItem() instanceof net.minecraft.world.item.CrossbowItem, "a crossbow for the game");
            helper.assertTrue(crossbow.getMaxDamage() == 1200, "1200 durability");
            for (var key : java.util.List.of(net.minecraft.world.item.enchantment.Enchantments.MULTISHOT,
                    net.minecraft.world.item.enchantment.Enchantments.PIERCING, net.minecraft.world.item.enchantment.Enchantments.QUICK_CHARGE)) {
                helper.assertTrue(crossbow.supportsEnchantment(enchantment(helper, key)), "takes " + key.identifier());
            }
            helper.assertTrue(WeaponRules.isSpecialWeapon(crossbow), "special");
            helper.assertTrue(com.betterpvp.backslot.BackSlot.placeOf(crossbow) == com.betterpvp.backslot.BackSlot.Place.BACK, "goes on the back");
            helper.succeed();
        });

        test("sonic_wave_true_damage_through_blocks", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.SONIC_CROSSBOW.get(), Items.AIR);
            Husk husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 1.5));
            husk.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            husk.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
            aimAt(helper, player, husk, 8.0);
            // a wall between them
            net.minecraft.core.BlockPos mid = net.minecraft.core.BlockPos.containing(husk.position().add(player.position()).scale(0.5));
            for (int y = 0; y < 3; y++) {
                helper.getLevel().setBlockAndUpdate(mid.above(y), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            }
            float before = husk.getHealth();
            boolean hit = com.betterpvp.combat.SonicCrossbow.wave(player, player.getViewVector(1.0F)) == husk;
            float lost = before - husk.getHealth();
            helper.assertTrue(hit && Math.abs(lost - ServerConfig.SONIC_WAVE_DAMAGE.get().floatValue()) < 0.01F,
                    "through the wall, full damage despite the netherite (" + lost + ")");
            helper.assertTrue(husk.getDeltaMovement().horizontalDistance() > 0.5, "and a strong push");
            helper.succeed();
        });

        test("sonic_crossbow_shot_becomes_wave", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.SONIC_CROSSBOW.get(), Items.AIR);
            Husk husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 1.5));
            aimAt(helper, player, husk, 8.0);
            float before = husk.getHealth();
            var first = sonicArrow(helper, player);
            helper.assertFalse(helper.getLevel().getEntity(first.getUUID()) != null, "the first shot isn't an arrow");
            helper.assertTrue(husk.getHealth() < before, "it's a wave that hits");
            helper.assertFalse(com.betterpvp.combat.SonicCrossbow.waveReady(player), "and the wave recharges");
            helper.assertTrue(Combos.data(player).count(ComboType.SONIC_CROSSBOW) == 1, "the wave that hit counts 1");
            helper.runAfterDelay(2, () -> {
                var second = sonicArrow(helper, player);
                helper.assertTrue(helper.getLevel().getEntity(second.getUUID()) != null, "meanwhile the shots are arrows");
                second.discard();
                helper.succeed();
            });
        });

        test("sonic_crossbow_combo_and_fan", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.SONIC_CROSSBOW.get(), Items.AIR);
            Husk target = husk(helper);
            Combos.hit(player, ComboType.SONIC_CROSSBOW, target);
            Combos.interrupt(player, ComboType.SONIC_CROSSBOW);
            helper.assertTrue(Combos.data(player).count(ComboType.SONIC_CROSSBOW) == 0, "interruptible");
            for (int i = 0; i < ComboConfig.get(ComboType.SONIC_CROSSBOW).hits().get(); i++) {
                Combos.hit(player, ComboType.SONIC_CROSSBOW, target);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.SONIC_CROSSBOW), "the perk is on");
            net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
            net.minecraft.world.phys.Vec3 look = new net.minecraft.world.phys.Vec3(0.0, 0.0, 1.0);
            player.snapTo(player.getX(), player.getY(), player.getZ(), 0.0F, 0.0F);
            double angle = Math.toRadians(ServerConfig.SONIC_FAN_ANGLE.get());
            java.util.List<Husk> husks = new java.util.ArrayList<>();
            for (int i = -1; i <= 1; i++) {
                net.minecraft.world.phys.Vec3 at = eye.add(look.yRot((float) (angle * i)).scale(8.0)).subtract(0.0, 1.5, 0.0);
                Husk h = helper.spawnWithNoFreeWill(EntityTypes.HUSK, helper.relativeVec(at));
                husks.add(h);
            }
            var arrow = sonicArrow(helper, player);
            helper.assertFalse(helper.getLevel().getEntity(arrow.getUUID()) != null, "the shot became waves");
            for (Husk h : husks) {
                helper.assertTrue(h.getHealth() < h.getMaxHealth(), "each wave of the fan hits its husk");
            }
            helper.assertFalse(Combos.isPerkActive(player, ComboType.SONIC_CROSSBOW), "the perk is spent");
            helper.succeed();
        });

        test("sonic_crossbow_no_finisher", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.SONIC_CROSSBOW.get(), Items.AIR);
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.SONIC_CROSSBOW).hits().get(); i++) {
                Combos.hit(player, ComboType.SONIC_CROSSBOW, husk);
            }
            husk.setHealth(1.0F);
            helper.assertTrue(com.betterpvp.finisher.FinisherManager.availableFinisher(player, husk) == null, "no finisher");
            helper.succeed();
        });

        test("altar_ritual_sonic_crossbow", 40, helper -> {
            ServerPlayer player = holding(helper, Items.CROSSBOW, Items.AIR);
            ItemStack crossbow = player.getMainHandItem();
            crossbow.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.MULTISHOT), 1);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.ECHO_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("sonic_crossbow"));
            helper.assertTrue(ritual != null, "the Besta Sônica ritual is loaded");
            dropOfferings(helper, altar, ritual);
            var plan = com.betterpvp.altar.AltarRituals.plan(ritual, com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar));
            helper.assertTrue(plan != null, "all the offerings are on the altar");
            com.betterpvp.altar.AltarRituals.perform(helper.getLevel(), altar, player, InteractionHand.MAIN_HAND, crossbow, ritual, plan);
            ItemStack result = player.getMainHandItem();
            helper.assertTrue(com.betterpvp.combat.SonicCrossbow.isSonicCrossbow(result), "the crossbow became the Besta Sônica");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.MULTISHOT)) == 1,
                    "Multishot stays");
            helper.succeed();
        });

        // ------------------------------------------------------------ Alabarda do Dragão (v0.4.0)
        test("dragon_halberd_stats", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.DRAGON_HALBERD.get(), Items.AIR);
            ItemStack halberd = player.getMainHandItem();
            double damage = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            helper.assertTrue(Math.abs(damage - 10.0) < 1.0E-3, "10 damage, was " + damage);
            helper.assertTrue(halberd.getMaxDamage() == 3000, "3000 durability");
            helper.assertTrue(halberd.has(net.minecraft.core.component.DataComponents.KINETIC_WEAPON), "it charges like a spear");
            for (var key : java.util.List.of(net.minecraft.world.item.enchantment.Enchantments.LUNGE,
                    net.minecraft.world.item.enchantment.Enchantments.SHARPNESS, net.minecraft.world.item.enchantment.Enchantments.FIRE_ASPECT)) {
                helper.assertTrue(halberd.supportsEnchantment(enchantment(helper, key)), "takes " + key.identifier());
            }
            helper.assertFalse(WeaponRules.isSpear(halberd), "not a spear for the mod (no spear combos or finisher)");
            helper.assertTrue(WeaponRules.isSpecialWeapon(halberd), "special");
            var sources = player.damageSources();
            helper.assertFalse(halberd.canBeHurtBy(sources.explosion(null, null)), "explosions don't destroy it");
            helper.assertFalse(halberd.canBeHurtBy(sources.lava()), "nor lava");
            helper.assertFalse(halberd.canBeHurtBy(sources.cactus()), "nor cactus");
            helper.succeed();
        });

        test("dragon_halberd_carga", 60, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.DRAGON_HALBERD.get(), Items.AIR);
            Husk husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 1.5));
            net.minecraft.world.phys.Vec3 spot = husk.position().add(0.0, 0.0, 1.2);
            player.snapTo(spot.x, spot.y, spot.z, 180.0F, 0.0F);
            double baseSpeed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            player.startUsingItem(InteractionHand.MAIN_HAND);
            for (int i = 0; i <= com.betterpvp.combat.DragonHalberd.START_DELAY + 1; i++) {
                player.doTick();
            }
            helper.assertTrue(com.betterpvp.combat.DragonHalberd.inCarga(player), "holding the charge starts the Carga do Dragão");
            double speed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            helper.assertTrue(speed > baseSpeed * 1.4, "faster (" + baseSpeed + " -> " + speed + ")");
            helper.assertTrue(husk.getRemainingFireTicks() > 0, "an enemy touching it catches fire");
            helper.assertTrue(com.betterpvp.combat.DragonHalberd.boosted(player), "boosted");
            helper.assertTrue(com.betterpvp.movement.MovementRules.dashDistance(player) > ServerConfig.DASH_DISTANCE.get() * 1.5,
                    "a longer Dash");
            helper.assertTrue(com.betterpvp.movement.MovementRules.dashCooldown(player) < ServerConfig.DASH_COOLDOWN.getAsInt(), "a shorter Dash cooldown");
            helper.assertTrue(com.betterpvp.movement.MovementRules.slideSpeedMultiplier(player) > 1.5, "a faster Slide");
            player.stopUsingItem();
            player.doTick();
            helper.assertFalse(com.betterpvp.combat.DragonHalberd.inCarga(player), "letting go ends it");
            helper.assertTrue(Math.abs(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) - baseSpeed) < 1.0E-6,
                    "the speed goes back");
            helper.assertTrue(com.betterpvp.movement.MovementRules.dashCooldown(player) == ServerConfig.DASH_COOLDOWN.getAsInt(), "the Dash goes back too");
            player.startUsingItem(InteractionHand.MAIN_HAND);
            for (int i = 0; i <= com.betterpvp.combat.DragonHalberd.START_DELAY + 1; i++) {
                player.doTick();
            }
            helper.assertFalse(com.betterpvp.combat.DragonHalberd.inCarga(player), "it recharges before the next one");
            helper.succeed();
        });

        test("dragon_halberd_water_puts_it_out", 40, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.DRAGON_HALBERD.get(), Items.AIR);
            player.startUsingItem(InteractionHand.MAIN_HAND);
            for (int i = 0; i <= com.betterpvp.combat.DragonHalberd.START_DELAY + 1; i++) {
                player.doTick();
            }
            helper.assertTrue(com.betterpvp.combat.DragonHalberd.inCarga(player), "the Carga starts");
            helper.getLevel().setBlockAndUpdate(player.blockPosition(), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
            for (int i = 0; i < 3; i++) {
                player.doTick();
            }
            helper.assertFalse(com.betterpvp.combat.DragonHalberd.inCarga(player), "water puts it out");
            helper.succeed();
        });

        test("dragon_halberd_revoada_and_wings", 60, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.DRAGON_HALBERD.get(), Items.AIR);
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            player.doTick(); // the chestplate's armor is applied on the tick
            Husk husk = husk(helper);
            dealHit(helper, husk, player);
            dealHit(helper, husk, player);
            Combos.interrupt(player, ComboType.DRAGON_HALBERD);
            helper.assertTrue(Combos.data(player).count(ComboType.DRAGON_HALBERD) == 2, "any hit counts, and it isn't interruptible");
            for (int i = 0; i < 3; i++) {
                dealHit(helper, husk, player);
            }
            helper.assertTrue(com.betterpvp.combat.DragonHalberd.hasWings(player), "5 hits: the Asas do Dragão");
            double armor = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
            player.doTick();
            helper.assertTrue(com.betterpvp.combat.DragonHalberd.showsWings(player), "the wings are on");
            helper.assertTrue(player.getAttributeValue(net.neoforged.neoforge.common.NeoForgeMod.GLIDING_FLIGHT) > 0.0, "it can glide");
            helper.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).is(Items.NETHERITE_CHESTPLATE)
                    && player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR) == armor, "the chestplate and its armor stay");
            net.minecraft.world.phys.Vec3 up = player.position().add(0.0, 20.0, 0.0);
            player.snapTo(up.x, up.y, up.z, 0.0F, 0.0F);
            player.setOnGround(false);
            helper.assertTrue(player.tryToStartFallFlying(), "it glides without an elytra");
            Combos.endPerkNow(player, ComboType.DRAGON_HALBERD);
            player.doTick();
            helper.assertFalse(com.betterpvp.combat.DragonHalberd.showsWings(player), "when the perk ends the wings vanish");
            helper.assertTrue(player.hasEffect(MobEffects.SLOW_FALLING), "and a player in the air falls slowly instead");
            helper.succeed();
        });

        test("dragon_halberd_wing_dash", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.DRAGON_HALBERD.get(), Items.AIR);
            com.betterpvp.movement.MovementState state = player.getData(ModAttachments.MOVEMENT);
            net.minecraft.world.phys.Vec3 up = player.position().add(0.0, 20.0, 0.0);
            player.snapTo(up.x, up.y, up.z, 0.0F, 0.0F);
            player.setOnGround(false);
            helper.assertFalse(com.betterpvp.movement.MovementRules.canWingDash(player, state, 0), "no wings: no gliding Dash");
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.DRAGON_HALBERD).hits().get(); i++) {
                Combos.hit(player, ComboType.DRAGON_HALBERD, husk);
            }
            player.doTick();
            player.setOnGround(false);
            helper.assertTrue(player.tryToStartFallFlying(), "gliding with the wings");
            helper.assertTrue(com.betterpvp.movement.MovementRules.canWingDash(player, state, 0), "the Dash works while gliding");
            helper.assertFalse(com.betterpvp.movement.MovementRules.canDash(player, state, 0), "(the normal Dash doesn't)");
            helper.succeed();
        });

        test("dragon_halberd_never_lost", 20, helper -> {
            net.minecraft.server.level.ServerLevel level = helper.getLevel();
            net.minecraft.world.phys.Vec3 at = helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2.0, 2.5));
            var item = new net.minecraft.world.entity.item.ItemEntity(level, at.x, at.y, at.z,
                    new ItemStack(com.betterpvp.registry.ModItems.DRAGON_HALBERD.get()));
            level.addFreshEntity(item);
            helper.assertTrue(item.getAge() < -30000, "on the ground it never despawns");
            com.betterpvp.combat.DragonHalberd.rescue(level.getServer(), item);
            helper.assertTrue(item.isRemoved(), "fallen into the void, it leaves");
            helper.runAfterDelay(5, () -> {
                var server = level.getServer();
                var spawnLevel = server.getLevel(server.getRespawnData().dimension());
                var found = spawnLevel.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(server.getRespawnData().pos()).inflate(2.0, 512.0, 2.0),
                        e -> com.betterpvp.combat.DragonHalberd.isDragonHalberd(e.getItem()));
                helper.assertTrue(!found.isEmpty(), "and comes back at the world spawn");
                found.forEach(net.minecraft.world.entity.Entity::discard);
                helper.succeed();
            });
        });

        test("dragon_halberd_glows_and_no_finisher", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.DRAGON_HALBERD.get(), Items.AIR);
            for (int i = 0; i < 10; i++) {
                player.doTick();
            }
            helper.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "the holder glows");
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.DRAGON_HALBERD).hits().get(); i++) {
                Combos.hit(player, ComboType.DRAGON_HALBERD, husk);
            }
            husk.setHealth(1.0F);
            helper.assertTrue(com.betterpvp.finisher.FinisherManager.availableFinisher(player, husk) == null, "no finisher");
            helper.succeed();
        });

        test("altar_ritual_dragon_halberd", 40, helper -> {
            ServerPlayer player = holding(helper, Items.NETHERITE_SPEAR, Items.AIR);
            ItemStack spear = player.getMainHandItem();
            spear.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.LUNGE), 2);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.DRAGON_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("dragon_halberd"));
            helper.assertTrue(ritual != null, "the Alabarda ritual is loaded");
            helper.assertTrue(ritual.offerings().stream().anyMatch(o -> o.item().test(new ItemStack(Items.DRAGON_EGG))), "it takes the Dragon Egg");
            dropOfferings(helper, altar, ritual);
            var plan = com.betterpvp.altar.AltarRituals.plan(ritual, com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar));
            helper.assertTrue(plan != null, "all the offerings are on the altar");
            com.betterpvp.altar.AltarRituals.perform(helper.getLevel(), altar, player, InteractionHand.MAIN_HAND, spear, ritual, plan);
            ItemStack result = player.getMainHandItem();
            helper.assertTrue(com.betterpvp.combat.DragonHalberd.isDragonHalberd(result), "the spear became the Alabarda do Dragão");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.LUNGE)) == 2,
                    "Lunge stays");
            helper.succeed();
        });

        // ------------------------------------------------------------ special items (v0.4.0)
        test("special_items_drop_with_keep_inventory", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.EARTHBREAKER.get(), Items.AIR);
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(com.betterpvp.registry.ModItems.CROWN.get()));
            player.getInventory().add(new ItemStack(Items.DIRT, 5));
            var rules = helper.getLevel().getGameRules();
            boolean keep = rules.get(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY);
            rules.set(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY, true, helper.getLevel().getServer());
            try {
                NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(player,
                        player.damageSources().generic()));
            } finally {
                rules.set(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY, keep, helper.getLevel().getServer());
            }
            helper.assertTrue(com.betterpvp.combat.SpecialItems.carried(player).isEmpty(), "the special items left the player");
            helper.assertTrue(player.getInventory().contains(new ItemStack(Items.DIRT)), "the rest of the inventory stays");
            var drops = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    player.getBoundingBox().inflate(3.0), e -> com.betterpvp.combat.SpecialItems.isSpecial(e.getItem()));
            helper.assertTrue(drops.size() == 2, "the Rompe-Terra and the Coroa are on the ground (" + drops.size() + ")");
            helper.succeed();
        });

        test("special_items_announced", 20, helper -> {
            for (var item : java.util.List.of(com.betterpvp.registry.ModItems.GRIM_REAPER.get(), com.betterpvp.registry.ModItems.BLOOD_TRIDENT.get(),
                    com.betterpvp.registry.ModItems.ABYSS_BLADE.get(), com.betterpvp.registry.ModItems.EARTHBREAKER.get(),
                    com.betterpvp.registry.ModItems.THUNDER_HAMMER.get(), com.betterpvp.registry.ModItems.SONIC_CROSSBOW.get(),
                    com.betterpvp.registry.ModItems.DRAGON_HALBERD.get(), com.betterpvp.registry.ModItems.CROWN.get())) {
                helper.assertTrue(com.betterpvp.combat.SpecialItems.isSpecial(new ItemStack(item)), item + " is special");
            }
            helper.assertFalse(com.betterpvp.combat.SpecialItems.isSpecial(new ItemStack(Items.NETHERITE_SWORD)), "a netherite sword isn't");
            ServerPlayer killer = holding(helper, Items.IRON_SWORD, Items.AIR);
            ServerPlayer victim = holding(helper, com.betterpvp.registry.ModItems.GRIM_REAPER.get(), Items.AIR);
            var carried = com.betterpvp.combat.SpecialItems.carried(victim);
            helper.assertTrue(carried.size() == 1, "the victim carries the Ceifadora");
            var message = com.betterpvp.combat.SpecialItems.takenMessage(killer, victim, carried);
            helper.assertTrue(message.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                    && t.getKey().equals("betterpvp.special.taken") && t.getArgs().length == 3, "\"Fulano tomou a Ceifadora de Ciclano\"");
            helper.succeed();
        });

        // ------------------------------------------------------------ Ceifadora (v0.4.0)
        test("reaper_stats", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.GRIM_REAPER.get(), Items.AIR);
            ItemStack reaper = player.getMainHandItem();
            double damage = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            double speed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
            double reach = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE);
            helper.assertTrue(Math.abs(damage - 10.0) < 1.0E-3, "10 damage, was " + damage);
            helper.assertTrue(Math.abs(speed - 1.2) < 1.0E-3, "1.2 attacks/s, was " + speed);
            helper.assertTrue(Math.abs(reach - 3.5) < 1.0E-3, "3.5 reach, was " + reach);
            helper.assertTrue(reaper.getMaxDamage() == 2200, "2200 durability");
            helper.assertTrue(WeaponRules.isScythe(reaper), "a scythe (sweep, uppercut)");
            helper.assertTrue(WeaponRules.isSpecialWeapon(reaper), "a special weapon");
            helper.assertTrue(reaper.supportsEnchantment(enchantment(helper, com.betterpvp.registry.ModEnchantments.UPPERCUT)), "takes Uppercut");
            helper.assertTrue(com.betterpvp.combo.ComboEvents.meleeCombo(player) == ComboType.REAPER, "its hits count for Juízo");
            helper.succeed();
        });

        test("reaper_uppercut_bleeds", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.GRIM_REAPER.get(), Items.AIR);
            Husk husk = husk(helper);
            facing(player, husk);
            com.betterpvp.combat.Uppercut.perform(player, 0);
            helper.assertTrue(com.betterpvp.combat.Bleeding.isBleeding(husk), "the uppercut makes it bleed");
            long cooldown = player.getData(ModAttachments.COMBAT).uppercutReadyAt - helper.getLevel().getGameTime();
            helper.assertTrue(cooldown == ServerConfig.REAPER_UPPERCUT_COOLDOWN.getAsInt() && cooldown == 120,
                    "6 s cooldown (was " + cooldown + ")");
            helper.assertTrue(Combos.data(player).count(ComboType.REAPER) == 1, "the uppercut counts for Juízo");
            helper.assertTrue(com.betterpvp.combat.GrimReaper.flying(player) == 0, "no Corte Ceifador without the perk");
            helper.assertTrue(com.betterpvp.swap.Swaps.data(player).openTick[com.betterpvp.swap.SwapPair.REAP.ordinal()] <= 0,
                    "it opens no swap (Ceifa)");
            helper.succeed();
        });

        test("reaper_combo_interruptible", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.GRIM_REAPER.get(), Items.AIR);
            Husk husk = husk(helper);
            dealHit(helper, husk, player);
            dealHit(helper, husk, player);
            helper.assertTrue(Combos.data(player).count(ComboType.REAPER) == 2, "2 hits counted");
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(player,
                    new DamageContainer(player.damageSources().mobAttack(husk), 2.0F)));
            helper.assertTrue(Combos.data(player).count(ComboType.REAPER) == 0, "taking damage resets it");
            for (int i = 0; i < ComboConfig.get(ComboType.REAPER).hits().get(); i++) {
                dealHit(helper, husk, player);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.REAPER), "3 hits start the perk");
            husk.setHealth(1.0F);
            helper.assertTrue(com.betterpvp.finisher.FinisherManager.availableFinisher(player, husk) == null, "no finisher");
            helper.succeed();
        });

        test("reaper_slash_inverts", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.GRIM_REAPER.get(), Items.AIR);
            Husk husk = husk(helper);
            husk.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 1200, 1));
            husk.addEffect(new MobEffectInstance(MobEffects.SPEED, 1200, 0));
            husk.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1200, 0));
            int stolen = com.betterpvp.combat.GrimReaper.reap(player, husk);
            helper.assertTrue(stolen == 3, "3 buffs stolen (" + stolen + ")");
            helper.assertFalse(husk.hasEffect(MobEffects.STRENGTH) || husk.hasEffect(MobEffects.SPEED) || husk.hasEffect(MobEffects.RESISTANCE),
                    "the target lost its buffs");
            MobEffectInstance weakness = husk.getEffect(MobEffects.WEAKNESS);
            MobEffectInstance slowness = husk.getEffect(MobEffects.SLOWNESS);
            MobEffectInstance vulnerability = husk.getEffect(com.betterpvp.registry.ModEffects.VULNERABILITY);
            helper.assertTrue(weakness != null && weakness.getAmplifier() == 1 && weakness.getDuration() == 1200, "Strength II -> Weakness II, 60 s");
            helper.assertTrue(slowness != null && slowness.getAmplifier() == 0 && slowness.getDuration() == 1200, "Speed I -> Slowness I, 60 s");
            helper.assertTrue(vulnerability != null, "Resistance -> Vulnerabilidade");
            MobEffectInstance strength = player.getEffect(MobEffects.STRENGTH);
            helper.assertTrue(strength != null && strength.getAmplifier() == 1
                    && strength.getDuration() == ServerConfig.REAPER_STEAL_MAX_TICKS.getAsInt(), "the reaper has Strength II, 30 s at most");
            helper.assertTrue(player.hasEffect(MobEffects.SPEED), "and Speed");
            // Vulnerabilidade I: +20% damage taken.
            var event = new LivingIncomingDamageEvent(husk, new DamageContainer(player.damageSources().playerAttack(player), 10.0F));
            NeoForge.EVENT_BUS.post(event);
            helper.assertTrue(Math.abs(event.getAmount() - 12.0F) < 0.05F, "Vulnerabilidade I: +20% (" + event.getAmount() + ")");
            helper.succeed();
        });

        test("reaper_slash_extends_debuffs", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.GRIM_REAPER.get(), Items.AIR);
            Husk husk = husk(helper);
            husk.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
            husk.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 400, 1));
            husk.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 100, 0)); // (husks are immune to Poison)
            com.betterpvp.combat.GrimReaper.reap(player, husk);
            MobEffectInstance weakness = husk.getEffect(MobEffects.WEAKNESS);
            helper.assertTrue(weakness != null && weakness.getDuration() == 600 && weakness.getAmplifier() == 1,
                    "Weakness: the times add up and the higher level stays (" + weakness + ")");
            MobEffectInstance fatigue = husk.getEffect(MobEffects.MINING_FATIGUE);
            int extend = ServerConfig.REAPER_DEBUFF_EXTEND_TICKS.getAsInt();
            helper.assertTrue(fatigue != null && fatigue.getDuration() == 100 + extend, "a debuff it had gets +10 s (" + fatigue + ")");
            helper.succeed();
        });

        test("reaper_slash_steal_only", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.GRIM_REAPER.get(), Items.AIR);
            Husk husk = husk(helper);
            husk.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 1));
            husk.addEffect(new MobEffectInstance(com.betterpvp.registry.ModEffects.HEARTS_GAINED, 600, 2));
            husk.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600, 0));
            int before = husk.getActiveEffects().size();
            int stolen = com.betterpvp.combat.GrimReaper.reap(player, husk);
            helper.assertTrue(stolen == 3, "3 stolen (" + stolen + ")");
            helper.assertTrue(husk.getActiveEffects().isEmpty(), "nothing left on the target and nothing in their place (had " + before + ")");
            helper.assertTrue(husk.getAbsorptionAmount() == 0.0F, "its absorption is gone");
            helper.assertTrue(player.hasEffect(MobEffects.ABSORPTION) && player.hasEffect(com.betterpvp.registry.ModEffects.HEARTS_GAINED)
                    && player.hasEffect(MobEffects.FIRE_RESISTANCE), "the reaper has them (Drained Hearts too)");
            helper.succeed();
        });

        test("reaper_slash_pierces", 40, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.GRIM_REAPER.get(), Items.AIR);
            Husk near = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 1, 1, 3);
            Husk far = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 1, 1, 1);
            for (Husk husk : java.util.List.of(near, far)) {
                husk.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 600, 0));
            }
            for (int y = 1; y <= 3; y++) {
                helper.setBlock(new net.minecraft.core.BlockPos(1, y, 0), net.minecraft.world.level.block.Blocks.STONE);
            }
            facing(player, near);
            for (int i = 0; i < ComboConfig.get(ComboType.REAPER).hits().get(); i++) {
                Combos.hit(player, ComboType.REAPER, near);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.REAPER), "the perk is on");
            com.betterpvp.combat.Uppercut.perform(player, 0);
            helper.assertTrue(com.betterpvp.combat.GrimReaper.flying(player) == 1, "the uppercut throws the Corte Ceifador");
            helper.assertFalse(Combos.isPerkActive(player, ComboType.REAPER), "and uses the perk up");
            // 4.5 blocks to the wall: it stops there in ~4 ticks (12 blocks would take 10).
            helper.runAfterDelay(7, () -> {
                helper.assertTrue(near.hasEffect(MobEffects.WEAKNESS) && far.hasEffect(MobEffects.WEAKNESS),
                        "it goes through the first husk and reaches the second");
                helper.assertTrue(com.betterpvp.combat.GrimReaper.flying(player) == 0, "and stops at the wall");
                helper.succeed();
            });
        });

        test("altar_ritual_grim_reaper", 40, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.NETHERITE_SCYTHE.get(), Items.AIR);
            ItemStack scythe = player.getMainHandItem();
            scythe.enchant(enchantment(helper, com.betterpvp.registry.ModEnchantments.UPPERCUT), 3);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.REAPER_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("grim_reaper"));
            helper.assertTrue(ritual != null, "the Ceifadora ritual is loaded");
            for (var offering : ritual.offerings()) {
                ItemStack stack = new ItemStack(offering.item().items().findFirst().orElseThrow(), offering.count());
                var entity = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(),
                        altar.getX() + 0.5, altar.getY() + 1.1, altar.getZ() + 0.5, stack);
                entity.setNoGravity(true);
                entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                helper.getLevel().addFreshEntity(entity);
            }
            var plan = com.betterpvp.altar.AltarRituals.plan(ritual, com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar));
            helper.assertTrue(plan != null, "all the offerings are on the altar");
            com.betterpvp.altar.AltarRituals.perform(helper.getLevel(), altar, player, InteractionHand.MAIN_HAND, scythe, ritual, plan);
            ItemStack result = player.getMainHandItem();
            helper.assertTrue(com.betterpvp.combat.GrimReaper.isGrimReaper(result), "the scythe became the Ceifadora");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, com.betterpvp.registry.ModEnchantments.UPPERCUT)) == 3,
                    "Uppercut stays");
            helper.succeed();
        });

        // ------------------------------------------------------------ Coroa (v0.4.0)
        test("crown_max_hearts", 20, helper -> {
            ServerPlayer player = holding(helper, Items.AIR, Items.AIR);
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(com.betterpvp.registry.ModItems.CROWN.get()));
            player.doTick();
            helper.assertTrue(player.getMaxHealth() == 40.0F, "20 hearts with the crown on (max " + player.getMaxHealth() + ")");
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(player.getHealth() == 40.0F, "the new hearts come in full (" + player.getHealth() + ")");
                player.removeAllEffects(); // milk
                helper.assertTrue(player.getMaxHealth() == 40.0F, "milk doesn't take them");
                player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                player.doTick();
                helper.assertTrue(player.getMaxHealth() == 20.0F && player.getHealth() <= 20.0F,
                        "taking it off: back to 10 hearts (" + player.getHealth() + "/" + player.getMaxHealth() + ")");
                helper.succeed();
            });
        });

        test("crown_speed", 20, helper -> {
            ServerPlayer player = holding(helper, Items.AIR, Items.AIR);
            double base = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(com.betterpvp.registry.ModItems.CROWN.get()));
            player.doTick();
            double worn = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            helper.assertTrue(Math.abs(worn - base * 1.2) < 1.0E-6, "Speed I: +20% (" + base + " -> " + worn + ")");
            player.removeAllEffects(); // milk
            helper.assertTrue(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) == worn,
                    "milk doesn't take it");
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            player.doTick();
            helper.assertTrue(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) == base,
                    "it ends with the crown off");
            helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                    && com.betterpvp.registry.ModItems.CROWN.get().getDefaultInstance().get(net.minecraft.core.component.DataComponents.EQUIPPABLE)
                            .slot() == EquipmentSlot.HEAD, "it goes on the head");
            helper.succeed();
        });

        test("altar_ritual_crown", 40, helper -> {
            ServerPlayer player = holding(helper, Items.GOLDEN_HELMET, Items.AIR);
            ItemStack helmet = player.getMainHandItem();
            helmet.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.PROTECTION), 4);
            helmet.setDamageValue(30);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.ROYAL_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("crown"));
            helper.assertTrue(ritual != null, "the Coroa ritual is loaded");
            for (var offering : ritual.offerings()) {
                ItemStack stack = new ItemStack(offering.item().items().findFirst().orElseThrow(), offering.count());
                var entity = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(),
                        altar.getX() + 0.5, altar.getY() + 1.1, altar.getZ() + 0.5, stack);
                entity.setNoGravity(true);
                entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                helper.getLevel().addFreshEntity(entity);
            }
            var plan = com.betterpvp.altar.AltarRituals.plan(ritual, com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar));
            helper.assertTrue(plan != null, "all the offerings are on the altar");
            com.betterpvp.altar.AltarRituals.perform(helper.getLevel(), altar, player, InteractionHand.MAIN_HAND, helmet, ritual, plan);
            ItemStack result = player.getMainHandItem();
            helper.assertTrue(com.betterpvp.item.CrownItem.isCrown(result), "the golden helmet became the Coroa");
            helper.assertTrue(result.getEnchantments().isEmpty(), "no enchantments carry over (the Coroa takes none)");
            helper.assertTrue(result.getDamageValue() == 0, "no leftover damage");
            helper.succeed();
        });

        test("altar_rituals_need_their_altar", 20, helper -> {
            var rituals = com.betterpvp.altar.AltarRituals.all();
            helper.assertTrue(rituals.get(id("blood_trident")).altar().value() == com.betterpvp.registry.ModBlocks.BLOOD_ALTAR.get(),
                    "Tridente de Sangue: Altar de Sangue");
            helper.assertTrue(rituals.get(id("grim_reaper")).altar().value() == com.betterpvp.registry.ModBlocks.REAPER_ALTAR.get(),
                    "Ceifadora: Altar do Ceifador");
            helper.assertTrue(rituals.get(id("abyss_blade")).altar().value() == com.betterpvp.registry.ModBlocks.ABYSS_ALTAR.get(),
                    "Lâmina do Abismo: Altar do Abismo");
            helper.assertTrue(rituals.get(id("crown")).altar().value() == com.betterpvp.registry.ModBlocks.ROYAL_ALTAR.get(),
                    "Coroa: Altar Real");
            helper.assertTrue(rituals.get(id("earthbreaker")).altar().value() == com.betterpvp.registry.ModBlocks.EARTH_ALTAR.get(),
                    "Rompe-Terra: Altar da Terra");
            // The Lâmina's ritual, everything ready, at the Altar de Sangue: nothing happens.
            ServerPlayer player = holding(helper, Items.NETHERITE_SWORD, Items.AIR);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.BLOOD_ALTAR.get().defaultBlockState());
            for (var offering : rituals.get(id("abyss_blade")).offerings()) {
                ItemStack stack = new ItemStack(offering.item().items().findFirst().orElseThrow(), offering.count());
                var entity = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(),
                        altar.getX() + 0.5, altar.getY() + 1.1, altar.getZ() + 0.5, stack);
                entity.setNoGravity(true);
                entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                helper.getLevel().addFreshEntity(entity);
            }
            var result = com.betterpvp.altar.AltarRituals.tryRitual(helper.getLevel(), altar, player, InteractionHand.MAIN_HAND,
                    player.getMainHandItem());
            helper.assertTrue(result == com.betterpvp.altar.AltarRituals.Result.FAILED, "the wrong altar refuses it (" + result + ")");
            helper.assertTrue(player.getMainHandItem().is(Items.NETHERITE_SWORD), "the sword stays a sword");
            helper.assertTrue(com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar).size()
                    == rituals.get(id("abyss_blade")).offerings().size(), "and the offerings stay");
            helper.succeed();
        });

        // ------------------------------------------------------------ altar structures (v0.4.0)
        test("altar_structures_registered", 20, helper -> {
            var access = helper.getLevel().registryAccess();
            var structures = access.lookupOrThrow(Registries.STRUCTURE);
            var sets = access.lookupOrThrow(Registries.STRUCTURE_SET);
            var pools = access.lookupOrThrow(Registries.TEMPLATE_POOL);
            for (String name : ALTAR_STRUCTURES.keySet()) {
                helper.assertTrue(structures.get(ResourceKey.create(Registries.STRUCTURE, id(name))).isPresent(), name + ": structure");
                helper.assertTrue(sets.get(ResourceKey.create(Registries.STRUCTURE_SET, id(name))).isPresent(), name + ": structure set");
                helper.assertTrue(pools.get(ResourceKey.create(Registries.TEMPLATE_POOL, id(name))).isPresent(), name + ": template pool");
                helper.assertTrue(helper.getLevel().getStructureManager().get(id(name)).isPresent(), name + ": the NBT loads");
                var structure = structures.getOrThrow(ResourceKey.create(Registries.STRUCTURE, id(name))).value();
                helper.assertTrue(structure.biomes().size() > 0, name + ": has biomes");
            }
            helper.succeed();
        });

        // Generates each altar structure for real (what /place structure does), far from the other
        // tests, and finds its altar in the result. Only the biome and the spacing aren't covered.
        int[] spot = {0};
        for (var entry : ALTAR_STRUCTURES.entrySet()) {
            int offset = 2000 + 200 * spot[0]++;
            test("altar_structure_generates_" + entry.getKey(), 20, helper -> {
                net.minecraft.server.level.ServerLevel level = helper.getLevel();
                var holder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                        .getOrThrow(ResourceKey.create(Registries.STRUCTURE, id(entry.getKey())));
                net.minecraft.core.BlockPos origin = helper.absolutePos(net.minecraft.core.BlockPos.ZERO).offset(offset, 0, offset);
                var generator = level.getChunkSource().getGenerator();
                var start = holder.value().generate(holder, level.dimension(), level.registryAccess(), generator,
                        generator.getBiomeSource(), level.getChunkSource().randomState(), level.getStructureManager(), level.getSeed(),
                        net.minecraft.world.level.ChunkPos.containing(origin), 0, level, biome -> true);
                helper.assertTrue(start.isValid(), entry.getKey() + ": the structure starts");
                var box = start.getBoundingBox();
                for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                    for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                        level.getChunk(cx, cz); // load it
                        var chunk = new net.minecraft.world.level.ChunkPos(cx, cz);
                        start.placeInChunk(level, level.structureManager(), generator, level.getRandom(),
                                new net.minecraft.world.level.levelgen.structure.BoundingBox(chunk.getMinBlockX(), level.getMinY(),
                                        chunk.getMinBlockZ(), chunk.getMaxBlockX(), level.getMaxY() + 1, chunk.getMaxBlockZ()), chunk);
                    }
                }
                int altars = 0;
                for (var pos : net.minecraft.core.BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                    if (level.getBlockState(pos).is(entry.getValue().get())) {
                        altars++;
                    }
                }
                helper.assertTrue(altars == 1, entry.getKey() + ": one altar placed in " + box + " (found " + altars + ")");
                helper.succeed();
            });
        }

        for (var entry : ALTAR_STRUCTURES.entrySet()) {
            test("altar_structure_has_" + entry.getKey(), 20, helper -> {
                var template = helper.getLevel().getStructureManager().get(id(entry.getKey())).orElseThrow();
                var found = template.filterBlocks(net.minecraft.core.BlockPos.ZERO,
                        new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(), entry.getValue().get());
                helper.assertTrue(!found.isEmpty(), entry.getKey() + ".nbt has no " + entry.getKey() + " block (size "
                        + template.getSize() + ")");
                helper.assertTrue(found.size() == 1, entry.getKey() + ": exactly one altar");
                // A structure block saved with the build is skipped by the jigsaw and leaves a stray
                // block in the world (tools/structures/clean_structures.py removes it).
                helper.assertTrue(template.filterBlocks(net.minecraft.core.BlockPos.ZERO,
                        new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(),
                        net.minecraft.world.level.block.Blocks.STRUCTURE_BLOCK).isEmpty(), entry.getKey() + ".nbt still has a structure block");
                helper.succeed();
            });
        }

        // ------------------------------------------------------------ Bússola do Altar (v1.1.0)
        // Not craftable: no recipe of any mod or datapack makes it.
        test("altar_compass_not_craftable", 20, helper -> {
            var server = helper.getLevel().getServer();
            var ops = server.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
            String id = BetterPvP.MODID + ":altar_compass";
            int recipes = 0;
            for (var holder : server.getRecipeManager().getRecipes()) {
                recipes++;
                String json = net.minecraft.world.item.crafting.Recipe.CODEC.encodeStart(ops, holder.value())
                        .result().map(Object::toString).orElse("");
                helper.assertTrue(!json.contains(id), holder.id().identifier() + " makes the Bússola do Altar");
            }
            helper.assertTrue(recipes > 100, "the recipes were loaded (" + recipes + ")");
            helper.succeed();
        });

        // The only source: each altar's modifier file loads and gives its own compass.
        test("altar_compass_loot", 20, helper -> {
            var level = helper.getLevel();
            var ops = level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
            var context = new net.minecraft.world.level.storage.loot.LootContext.Builder(
                    new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                            .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.EMPTY))
                    .create(java.util.Optional.empty());
            for (com.betterpvp.altar.AltarBlock.Kind kind : com.betterpvp.altar.AltarBlock.Kind.values()) {
                Identifier file = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "loot_modifiers/altar_compass_" + kind.getSerializedName() + ".json");
                var resource = level.getServer().getResourceManager().getResource(file);
                helper.assertTrue(resource.isPresent(), file + " is missing");
                com.google.gson.JsonElement json;
                try (var reader = resource.get().openAsReader()) {
                    json = com.google.gson.JsonParser.parseReader(reader);
                } catch (java.io.IOException e) {
                    throw helper.assertionException(net.minecraft.network.chat.Component.literal(file + ": " + e));
                }
                var decoded = net.neoforged.neoforge.common.loot.IGlobalLootModifier.DIRECT_CODEC.parse(ops, json);
                helper.assertTrue(decoded.isSuccess(), file + " doesn't load: " + decoded);
                // Its own odds forced to 100% / 0%, on a loot without conditions.
                var sure = new com.betterpvp.loot.AddAltarCompassModifier(
                        new net.minecraft.world.level.storage.loot.predicates.LootItemCondition[0], 0, kind, java.util.Optional.of(1.0));
                var loot = sure.apply(new it.unimi.dsi.fastutil.objects.ObjectArrayList<>(), context);
                helper.assertTrue(loot.size() == 1 && com.betterpvp.item.AltarCompassItem.kind(loot.get(0)) == kind,
                        kind + ": one compass of its own kind (" + loot + ")");
                var never = new com.betterpvp.loot.AddAltarCompassModifier(
                        new net.minecraft.world.level.storage.loot.predicates.LootItemCondition[0], 0, kind, java.util.Optional.of(0.0));
                helper.assertTrue(never.apply(new it.unimi.dsi.fastutil.objects.ObjectArrayList<>(), context).isEmpty(), kind + ": 0% adds nothing");
            }
            helper.succeed();
        });

        // In a world without the altar's biomes (the flat test world) it answers at once, without a search.
        test("altar_compass_search_answers", 20, helper -> {
            var level = helper.getLevel();
            var answers = new java.util.ArrayList<com.betterpvp.altar.AltarLocator.Result>();
            for (com.betterpvp.altar.AltarBlock.Kind kind : com.betterpvp.altar.AltarBlock.Kind.values()) {
                com.betterpvp.altar.AltarLocator.locate(level, helper.absolutePos(net.minecraft.core.BlockPos.ZERO), kind, null, answers::add);
            }
            helper.succeedWhen(() -> {
                helper.assertTrue(answers.size() == com.betterpvp.altar.AltarBlock.Kind.values().length,
                        "every search answered (" + answers.size() + ")");
                helper.assertTrue(com.betterpvp.altar.AltarLocator.running() == 0, "no search left running");
                for (var answer : answers) {
                    helper.assertTrue(answer.outcome() != com.betterpvp.altar.AltarLocator.Outcome.FOUND || answer.pos() != null,
                            "a found altar has a position");
                }
            });
        });

        test("altar_compass_item", 20, helper -> {
            for (com.betterpvp.altar.AltarBlock.Kind kind : com.betterpvp.altar.AltarBlock.Kind.values()) {
                ItemStack compass = com.betterpvp.item.AltarCompassItem.of(kind);
                helper.assertTrue(com.betterpvp.item.AltarCompassItem.kind(compass) == kind, kind + ": keeps its altar");
                helper.assertTrue(compass.getMaxStackSize() == 1, "doesn't stack");
                helper.assertTrue(compass.getHoverName().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                        && t.getKey().equals("item.betterpvp.altar_compass.of"), kind + ": named after its altar");
                helper.assertTrue(!compass.isComponentsPatchEmpty(), "the altar is saved on the item");
                helper.assertTrue(!compass.has(net.minecraft.core.component.DataComponents.LODESTONE_TRACKER), "no target before a search");
            }
            helper.succeed();
        });

        // ------------------------------------------------------------ Battle Gadgets (v1.1.0)
        // A dart from behind makes the target bleed; from the front it only hurts (~2 damage).
        tickingTest("dart_backstab_bleeds", 120, helper -> {
            var level = helper.getLevel();
            ServerPlayer thrower = helper.makeMockServerPlayerInLevel();
            // far from the darts' paths: a projectile can't hit anything until it has left its owner
            thrower.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(3.5, 12.0, 3.5)));
            net.minecraft.world.entity.animal.pig.Pig back = helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 4);
            net.minecraft.world.entity.animal.pig.Pig front = helper.spawnWithNoFreeWill(EntityTypes.PIG, 6, 1, 2);
            for (var pig : java.util.List.of(back, front)) {
                pig.setYRot(0.0F); // facing +Z
                pig.setYBodyRot(0.0F);
                pig.yBodyRotO = 0.0F;
            }
            // From -Z (behind) towards +Z, and from +Z (in front) towards -Z.
            var fromBehind = new com.betterpvp.gadget.FlintDart(level, thrower, new ItemStack(com.betterpvp.registry.ModItems.FLINT_DART.get()));
            fromBehind.setPos(back.getX(), back.getY(0.5), back.getZ() - 2.5);
            fromBehind.shoot(0.0, 0.0, 1.0, com.betterpvp.gadget.FlintDart.SPEED, 0.0F);
            var fromFront = new com.betterpvp.gadget.FlintDart(level, thrower, new ItemStack(com.betterpvp.registry.ModItems.FLINT_DART.get()));
            fromFront.setPos(front.getX(), front.getY(0.5), front.getZ() + 2.5);
            fromFront.shoot(0.0, 0.0, -1.0, com.betterpvp.gadget.FlintDart.SPEED, 0.0F);
            level.addFreshEntity(fromBehind);
            level.addFreshEntity(fromFront);
            helper.succeedWhen(() -> {
                helper.assertTrue(back.getHealth() < back.getMaxHealth() && front.getHealth() < front.getMaxHealth(), "both darts hit (back "
                        + back.getHealth() + " at " + back.position() + ", dart " + fromBehind.position() + " removed=" + fromBehind.isRemoved()
                        + "; front " + front.getHealth() + " at " + front.position() + ", dart " + fromFront.position() + " removed=" + fromFront.isRemoved() + ")");
                float frontDamage = front.getMaxHealth() - front.getHealth();
                helper.assertTrue(frontDamage >= 1.5F && frontDamage <= 2.5F, "about 2 damage (" + frontDamage + ")");
                helper.assertTrue(com.betterpvp.combat.Bleeding.isBleeding(back), "from behind: bleeding");
                helper.assertFalse(com.betterpvp.combat.Bleeding.isBleeding(front), "from the front: no bleeding");
            });
        });

        // Throwing one: a dart flies, one fewer in the hand, the dart's own recharge starts, and a
        // survival throw can be picked up again (a creative one can't).
        test("dart_throw", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            ItemStack darts = new ItemStack(com.betterpvp.registry.ModItems.FLINT_DART.get(), 3);
            player.setItemInHand(InteractionHand.MAIN_HAND, darts);
            var box = new net.minecraft.world.phys.AABB(player.blockPosition()).inflate(4.0);
            int before = level.getEntitiesOfClass(com.betterpvp.gadget.FlintDart.class, box).size();
            var result = darts.use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(result.consumesAction(), "the throw happens (" + result + ")");
            var thrown = level.getEntitiesOfClass(com.betterpvp.gadget.FlintDart.class, box);
            helper.assertTrue(thrown.size() == before + 1, "one dart in the air (" + thrown.size() + ")");
            helper.assertTrue(player.getMainHandItem().getCount() == 2, "one fewer in the hand (" + player.getMainHandItem().getCount() + ")");
            helper.assertTrue(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "its own recharge started");
            var dart = thrown.get(thrown.size() - 1);
            helper.assertTrue(dart.pickup == net.minecraft.world.entity.projectile.arrow.AbstractArrow.Pickup.ALLOWED, "can be picked up");
            helper.assertTrue(dart.getPickupItemStackOrigin().is(com.betterpvp.registry.ModItems.FLINT_DART.get()), "picked up as a dart");
            helper.succeed();
        });

        // Entangled: no Dash, Double Jump or Slide, no jump, 70% slower; all back when released.
        test("web_entangles", 20, helper -> {
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            var state = player.getData(ModAttachments.MOVEMENT);
            boolean couldDoubleJump = com.betterpvp.movement.MovementRules.canDoubleJump(player, state);
            double speed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            helper.assertTrue(com.betterpvp.gadget.Entangle.apply(player, null), "a player can be entangled");
            helper.assertTrue(com.betterpvp.gadget.Entangle.isEntangled(player), "entangled");
            helper.assertFalse(com.betterpvp.movement.MovementRules.canDash(player, state, 0), "no Dash");
            helper.assertFalse(com.betterpvp.movement.MovementRules.canDoubleJump(player, state), "no Double Jump");
            helper.assertFalse(com.betterpvp.movement.MovementRules.canSlide(player, state, 0), "no Slide");
            helper.assertTrue(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH) == 0.0, "no jump");
            double slowed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            helper.assertTrue(Math.abs(slowed - speed * 0.3) < 1.0E-4, "70% slower (" + speed + " -> " + slowed + ")");
            com.betterpvp.gadget.Entangle.release(player);
            helper.assertFalse(com.betterpvp.gadget.Entangle.isEntangled(player), "released");
            helper.assertTrue(com.betterpvp.movement.MovementRules.canDoubleJump(player, state) == couldDoubleJump, "Double Jump back");
            helper.assertTrue(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) == speed, "speed back");
            helper.assertTrue(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH) > 0.0, "jump back");
            helper.succeed();
        });

        // A hit (with a source) cuts the web; the Sangramento's ticks don't.
        test("web_breaks_on_hit", 20, helper -> {
            var level = helper.getLevel();
            var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, 1, 1, 1);
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            com.betterpvp.gadget.Entangle.apply(pig, player);
            com.betterpvp.combat.Bleeding.hurt(level, pig);
            helper.assertTrue(com.betterpvp.gadget.Entangle.isEntangled(pig), "bleeding doesn't free it");
            pig.invulnerableTime = 0;
            pig.hurtServer(level, player.damageSources().playerAttack(player), 1.0F);
            helper.assertFalse(com.betterpvp.gadget.Entangle.isEntangled(pig), "a hit frees it");
            helper.succeed();
        });

        // The web on the ground: catches the first one on it (after a moment), then it's gone; with
        // nobody on it, it fades after webGroundTicks. Never a block.
        tickingTest("web_ground_snare", 200, helper -> {
            var level = helper.getLevel();
            var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, 1, 1, 1);
            var snare = new com.betterpvp.gadget.WebSnare(level, pig.position(), null);
            var empty = new com.betterpvp.gadget.WebSnare(level, helper.absoluteVec(new net.minecraft.world.phys.Vec3(5.5, 1.0, 5.5)), null);
            level.addFreshEntity(snare);
            level.addFreshEntity(empty);
            helper.runAfterDelay(5, () -> helper.assertFalse(com.betterpvp.gadget.Entangle.isEntangled(pig), "not before it's armed"));
            helper.runAfterDelay(15, () -> {
                helper.assertTrue(com.betterpvp.gadget.Entangle.isEntangled(pig), "it caught the pig (snare removed=" + snare.isRemoved() + " age=" + snare.tickCount + " at " + snare.position() + ", pig at " + pig.position() + " data=" + (pig.hasData(ModAttachments.ENTANGLED_UNTIL) ? pig.getData(ModAttachments.ENTANGLED_UNTIL) : -1) + " now=" + level.getGameTime() + ")");
                helper.assertTrue(snare.isRemoved(), "and is gone");
                helper.assertFalse(level.getBlockState(pig.blockPosition()).is(net.minecraft.world.level.block.Blocks.COBWEB), "no cobweb block");
            });
            helper.runAfterDelay(110, () -> {
                helper.assertTrue(empty.isRemoved(), "the empty web faded");
                helper.succeed();
            });
        });

        // Bosses and big mobs aren't held.
        test("gadget_immune_bosses", 20, helper -> {
            var ravager = helper.spawnWithNoFreeWill(EntityTypes.RAVAGER, 2, 1, 2);
            helper.assertFalse(com.betterpvp.gadget.Entangle.apply(ravager, null), "a ravager can't be entangled");
            helper.assertFalse(com.betterpvp.gadget.Entangle.isEntangled(ravager), "and isn't");
            helper.succeed();
        });

        // Thrown at someone: the ball entangles it. Throwing starts the shared recharge (not the darts').
        tickingTest("web_ball_throw", 120, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            ItemStack balls = new ItemStack(com.betterpvp.registry.ModItems.WEB_BALL.get(), 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, balls);
            helper.assertTrue(balls.use(level, player, InteractionHand.MAIN_HAND).consumesAction(), "thrown");
            helper.assertTrue(player.getMainHandItem().getCount() == 1, "one fewer");
            helper.assertTrue(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "the shared recharge started");
            helper.assertFalse(player.getCooldowns().isOnCooldown(new ItemStack(com.betterpvp.registry.ModItems.FLINT_DART.get())),
                    "the darts have their own");
            // A ball flying at a pig, the thrower far away (a projectile only hits after leaving its owner).
            player.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(3.5, 12.0, 3.5)));
            var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 4);
            var ball = new com.betterpvp.gadget.ThrownGadget(level, player, new ItemStack(com.betterpvp.registry.ModItems.WEB_BALL.get()));
            ball.setPos(pig.getX(), pig.getY(0.5), pig.getZ() - 2.5);
            ball.shoot(0.0, 0.0, 1.0, 1.5F, 0.0F);
            level.addFreshEntity(ball);
            helper.succeedWhen(() -> helper.assertTrue(com.betterpvp.gadget.Entangle.isEntangled(pig), "the ball entangled the pig (ball removed=" + ball.isRemoved() + " at " + ball.position() + ", pig at " + pig.position() + " data=" + (pig.hasData(ModAttachments.ENTANGLED_UNTIL) ? pig.getData(ModAttachments.ENTANGLED_UNTIL) : -1) + " now=" + level.getGameTime() + ")"));
        });

        // The ink cloud blinds whoever is inside; it wears off ~1 s after leaving.
        tickingTest("ink_cloud_blinds", 120, helper -> {
            var level = helper.getLevel();
            var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 2);
            var cloud = com.betterpvp.gadget.InkCloud.burst(level, pig.position().add(0.0, 0.5, 0.0));
            helper.runAfterDelay(8, () -> {
                helper.assertTrue(pig.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS), "blind inside");
                pig.teleportTo(pig.getX() + 8.0, pig.getY(), pig.getZ()); // out of the cloud (radius 3.5)
                helper.assertFalse(cloud.contains(pig), "now outside");
            });
            helper.runAfterDelay(45, () -> {
                helper.assertFalse(pig.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS), "the blindness wore off outside");
                helper.succeed();
            });
        });

        // A mob loses a target inside the cloud and can't take it again while it stays there.
        tickingTest("ink_cloud_mobs_lose_target", 60, helper -> {
            var level = helper.getLevel();
            var zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, 6, 1, 6);
            var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 2);
            zombie.setTarget(pig);
            helper.assertTrue(zombie.getTarget() == pig, "targets the pig before");
            com.betterpvp.gadget.InkCloud.burst(level, pig.position().add(0.0, 0.5, 0.0));
            helper.runAfterDelay(8, () -> {
                helper.assertTrue(zombie.getTarget() == null, "lost the target in the ink");
                zombie.setTarget(pig);
                helper.assertTrue(zombie.getTarget() == null, "can't take it again while it's inside");
                helper.succeed();
            });
        });

        // With a dagger in hand, walking into the ink vanishes at once; without, nothing.
        tickingTest("ink_cloud_dagger_stealth", 60, helper -> {
            var level = helper.getLevel();
            ServerPlayer withDagger = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), Items.AIR);
            ServerPlayer without = holding(helper, Items.IRON_SWORD, Items.AIR);
            withDagger.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1.0, 2.5)));
            without.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(3.5, 1.0, 2.5)));
            com.betterpvp.gadget.InkCloud.burst(level, helper.absoluteVec(new net.minecraft.world.phys.Vec3(3.0, 1.5, 2.5)));
            helper.runAfterDelay(6, () -> {
                helper.assertTrue(com.betterpvp.combat.Stealth.data(withDagger).is(com.betterpvp.combat.StealthData.Phase.ACTIVE),
                        "with the dagger: vanished");
                helper.assertFalse(com.betterpvp.combat.Stealth.data(without).is(com.betterpvp.combat.StealthData.Phase.ACTIVE),
                        "with a sword: not");
                helper.succeed();
            });
        });

        // The glow ink reveals: Glowing, Stealth and Invisibility end, and the ink cloud there is gone.
        test("glow_ink_reveals", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer hidden = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), Items.AIR);
            hidden.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1.0, 2.5)));
            com.betterpvp.combat.Stealth.vanish(hidden, 200);
            var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, 3, 1, 2);
            pig.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.INVISIBILITY, 600));
            var far = helper.spawnWithNoFreeWill(EntityTypes.PIG, 12, 1, 2);
            var cloud = com.betterpvp.gadget.InkCloud.burst(level, helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1.5, 2.5)));
            int revealed = com.betterpvp.gadget.GlowInkPouchItem.reveal(level, helper.absoluteVec(new net.minecraft.world.phys.Vec3(3.0, 1.5, 2.5)));
            helper.assertTrue(revealed >= 2, "revealed the two near it (" + revealed + ")");
            helper.assertFalse(com.betterpvp.combat.Stealth.isHidden(hidden), "Stealth is over");
            helper.assertTrue(hidden.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "the player glows");
            helper.assertFalse(pig.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY), "the pig's Invisibility is gone");
            helper.assertTrue(pig.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "and it glows");
            helper.assertFalse(far.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "the far pig doesn't");
            helper.assertTrue(cloud.isRemoved(), "the ink cloud is gone");
            helper.succeed();
        });

        // One effect throwable puts all of them on the shared recharge; the darts keep theirs.
        test("gadget_shared_cooldown", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = helper.makeMockServerPlayerInLevel();
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            ItemStack pouch = new ItemStack(com.betterpvp.registry.ModItems.INK_POUCH.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, pouch);
            helper.assertTrue(pouch.use(level, player, InteractionHand.MAIN_HAND).consumesAction(), "thrown");
            var cooldowns = player.getCooldowns();
            helper.assertTrue(cooldowns.isOnCooldown(new ItemStack(com.betterpvp.registry.ModItems.INK_POUCH.get())), "the ink pouch");
            helper.assertTrue(cooldowns.isOnCooldown(new ItemStack(com.betterpvp.registry.ModItems.GLOW_INK_POUCH.get())), "the glow ink pouch");
            helper.assertTrue(cooldowns.isOnCooldown(new ItemStack(com.betterpvp.registry.ModItems.WEB_BALL.get())), "the web ball");
            helper.assertTrue(cooldowns.isOnCooldown(new ItemStack(com.betterpvp.registry.ModItems.DRIPSTONE_SHARDS.get())), "the dripstone shards");
            helper.assertFalse(cooldowns.isOnCooldown(new ItemStack(com.betterpvp.registry.ModItems.FLINT_DART.get())), "not the darts");
            helper.succeed();
        });

        // The shards: walking on them hurts (stalagmite damage, credited to the thrower) and slows;
        // running or sliding also bleeds; crouching crosses safely. Their damage doesn't free an
        // Entangled target (Novelo + Estilhaços).
        tickingTest("shards_hurt_and_bleed", 140, helper -> {
            var level = helper.getLevel();
            ServerPlayer thrower = helper.makeMockServerPlayerInLevel();
            thrower.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(9.5, 1.0, 9.5)));
            var walker = helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 2);
            ServerPlayer runner = helper.makeMockServerPlayerInLevel();
            ServerPlayer slider = helper.makeMockServerPlayerInLevel();
            ServerPlayer crouched = helper.makeMockServerPlayerInLevel();
            for (ServerPlayer player : java.util.List.of(runner, slider, crouched)) {
                player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            }
            com.betterpvp.gadget.Entangle.apply(walker, null);
            // the pig falls to the floor first; then the field goes where it landed, the players around it
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(walker.onGround(), "the pig lands"))
                    .thenExecute(() -> {
                        runner.setPos(walker.getX() + 1.0, walker.getY(), walker.getZ());
                        slider.setPos(walker.getX() - 1.0, walker.getY(), walker.getZ());
                        crouched.setPos(walker.getX(), walker.getY(), walker.getZ() + 1.0);
                        runner.setSprinting(true);
                        slider.getData(ModAttachments.MOVEMENT).slideTicks = 1000;
                        crouched.setPose(net.minecraft.world.entity.Pose.CROUCHING);
                        for (ServerPlayer player : java.util.List.of(runner, slider, crouched)) {
                            player.setOnGround(true); // mock players have no physics: say they stand on the floor
                        }
                        com.betterpvp.gadget.ShardField.scatter(level, walker.position(), thrower);
                    })
                    .thenExecuteAfter(25, () -> {
                        helper.assertTrue(walker.getHealth() < walker.getMaxHealth(), "walking on them hurts (" + walker.getHealth() + ")");
                        helper.assertTrue(walker.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "and slows");
                        helper.assertFalse(com.betterpvp.combat.Bleeding.isBleeding(walker), "walking doesn't bleed");
                        helper.assertTrue(com.betterpvp.gadget.Entangle.isEntangled(walker), "the shards don't cut the web");
                        helper.assertTrue(walker.getLastDamageSource() != null && walker.getLastDamageSource().getEntity() == thrower,
                                "the damage is the thrower's");
                        helper.assertTrue(com.betterpvp.combat.Bleeding.isBleeding(runner), "running: bleeds");
                        helper.assertTrue(com.betterpvp.combat.Bleeding.isBleeding(slider), "sliding: bleeds");
                        helper.assertFalse(com.betterpvp.combat.Bleeding.isBleeding(crouched)
                                || crouched.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "crouching: nothing");
                    })
                    .thenSucceed();
        });

        // A player has at most 3 fields: the 4th removes the 1st.
        test("shards_limit", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer thrower = helper.makeMockServerPlayerInLevel();
            var fields = new java.util.ArrayList<com.betterpvp.gadget.ShardField>();
            for (int i = 0; i < 4; i++) {
                fields.add(com.betterpvp.gadget.ShardField.scatter(level, helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5 + i * 3, 1.0, 1.5)), thrower));
            }
            helper.assertTrue(fields.get(0).isRemoved(), "the oldest is gone");
            helper.assertTrue(fields.subList(1, 4).stream().noneMatch(net.minecraft.world.entity.Entity::isRemoved), "the 3 newest stay");
            helper.assertTrue(com.betterpvp.gadget.ShardField.fieldsOf(thrower.getUUID()) == 3, "3 fields");
            helper.succeed();
        });

        // Water washes the shards away.
        tickingTest("shards_wash_away", 100, helper -> {
            var level = helper.getLevel();
            var field = com.betterpvp.gadget.ShardField.scatter(level, helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1.0, 2.5)), null);
            level.setBlockAndUpdate(field.blockPosition(), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
            helper.succeedWhen(() -> helper.assertTrue(field.isRemoved(), "the water washed it away"));
        });

        // Coating: in the main hand, a sword in the off hand, use: the sword gets 5 hits of it, the
        // coating is spent and the glass bottle comes back.
        test("coating_applies", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.INCENDIARY_COATING.get(), Items.IRON_SWORD);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            var result = player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(result.consumesAction(), "applied (" + result + ")");
            var coating = player.getOffhandItem().get(com.betterpvp.registry.ModDataComponents.BLADE_COATING.get());
            helper.assertTrue(coating != null && coating.kind() == com.betterpvp.gadget.BladeCoating.Kind.INCENDIARY && coating.hits() == 5,
                    "the sword has 5 incendiary hits (" + coating + ")");
            helper.assertTrue(player.getMainHandItem().isEmpty() || !player.getMainHandItem().is(com.betterpvp.registry.ModItems.INCENDIARY_COATING.get()),
                    "the coating is spent");
            helper.assertTrue(player.getInventory().contains(new ItemStack(Items.GLASS_BOTTLE)), "the bottle came back");
            helper.succeed();
        });

        // Not without a melee weapon in the other hand, and never on the altar weapons.
        test("coating_refused", 20, helper -> {
            var level = helper.getLevel();
            for (var other : java.util.List.of(com.betterpvp.registry.ModItems.GRIM_REAPER.get(), Items.AIR, Items.BOW)) {
                ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.SERRATED_COATING.get(), other);
                var result = player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND);
                helper.assertFalse(result.consumesAction(), "refused with " + other);
                helper.assertTrue(player.getMainHandItem().is(com.betterpvp.registry.ModItems.SERRATED_COATING.get()), "kept with " + other);
                helper.assertFalse(player.getOffhandItem().has(com.betterpvp.registry.ModDataComponents.BLADE_COATING.get()), "nothing on " + other);
            }
            helper.succeed();
        });

        // Each coating's effect on a melee hit; every hit spends one; at 0 it's gone.
        test("coating_effects", 20, helper -> {
            var level = helper.getLevel();
            int x = 1;
            for (var kind : com.betterpvp.gadget.BladeCoating.Kind.values()) {
                ServerPlayer player = holding(helper, Items.IRON_SWORD, Items.AIR);
                player.getMainHandItem().set(com.betterpvp.registry.ModDataComponents.BLADE_COATING.get(), new com.betterpvp.gadget.BladeCoating(kind, 5));
                var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, x, 1, 1);
                x += 2;
                pig.hurtServer(level, player.damageSources().playerAttack(player), 1.0F);
                boolean effect = switch (kind) {
                    case INCENDIARY -> pig.getRemainingFireTicks() > 0;
                    case VENOMOUS -> pig.hasEffect(net.minecraft.world.effect.MobEffects.POISON);
                    case FROST -> pig.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS) && pig.getTicksFrozen() >= 100
                            && pig.getTicksFrozen() < pig.getTicksRequiredToFreeze();
                    case SERRATED -> com.betterpvp.combat.Bleeding.isBleeding(pig);
                };
                helper.assertTrue(effect, kind + ": its effect");
                helper.assertTrue(player.getMainHandItem().get(com.betterpvp.registry.ModDataComponents.BLADE_COATING.get()).hits() == 4,
                        kind + ": one hit spent");
            }
            // the last hit takes it off
            ServerPlayer player = holding(helper, Items.IRON_SWORD, Items.AIR);
            player.getMainHandItem().set(com.betterpvp.registry.ModDataComponents.BLADE_COATING.get(),
                    new com.betterpvp.gadget.BladeCoating(com.betterpvp.gadget.BladeCoating.Kind.VENOMOUS, 1));
            var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, x, 1, 1);
            pig.hurtServer(level, player.damageSources().playerAttack(player), 1.0F);
            helper.assertFalse(player.getMainHandItem().has(com.betterpvp.registry.ModDataComponents.BLADE_COATING.get()), "worn off at 0");
            helper.succeed();
        });

        // The Incendiary coating keeps the longer fire (Fire Aspect's or its own), never the sum.
        test("coating_no_fire_aspect_stacking", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = holding(helper, Items.IRON_SWORD, Items.AIR);
            player.getMainHandItem().set(com.betterpvp.registry.ModDataComponents.BLADE_COATING.get(),
                    new com.betterpvp.gadget.BladeCoating(com.betterpvp.gadget.BladeCoating.Kind.INCENDIARY, 5));
            var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, 1, 1, 1);
            pig.setRemainingFireTicks(200); // already burning longer (Fire Aspect II = 8 s)
            pig.hurtServer(level, player.damageSources().playerAttack(player), 1.0F);
            helper.assertTrue(pig.getRemainingFireTicks() <= 200 && pig.getRemainingFireTicks() > 150,
                    "the longer fire stays, not the sum (" + pig.getRemainingFireTicks() + ")");
            helper.succeed();
        });

        // Gadgets in structure chests: the 4 files load; a modifier gives one of its items, min..max of it.
        test("gadget_loot", 20, helper -> {
            var level = helper.getLevel();
            var ops = level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
            for (String name : java.util.List.of("gadgets_flint_darts", "gadgets_ink_pouches", "gadgets_web_balls", "gadgets_coatings")) {
                Identifier file = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "loot_modifiers/" + name + ".json");
                var resource = level.getServer().getResourceManager().getResource(file);
                helper.assertTrue(resource.isPresent(), file + " is missing");
                com.google.gson.JsonElement json;
                try (var reader = resource.get().openAsReader()) {
                    json = com.google.gson.JsonParser.parseReader(reader);
                } catch (java.io.IOException e) {
                    throw helper.assertionException(net.minecraft.network.chat.Component.literal(file + ": " + e));
                }
                var decoded = net.neoforged.neoforge.common.loot.IGlobalLootModifier.DIRECT_CODEC.parse(ops, json);
                helper.assertTrue(decoded.isSuccess(), file + " doesn't load: " + decoded);
            }
            var context = new net.minecraft.world.level.storage.loot.LootContext.Builder(
                    new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                            .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.EMPTY))
                    .create(java.util.Optional.empty());
            var noConditions = new net.minecraft.world.level.storage.loot.predicates.LootItemCondition[0];
            var darts = new com.betterpvp.loot.AddGadgetModifier(noConditions, 0,
                    java.util.List.of(com.betterpvp.registry.ModItems.FLINT_DART), 4, 8, java.util.Optional.of(1.0));
            for (int i = 0; i < 20; i++) {
                var loot = darts.apply(new it.unimi.dsi.fastutil.objects.ObjectArrayList<>(), context);
                helper.assertTrue(loot.size() == 1 && loot.get(0).is(com.betterpvp.registry.ModItems.FLINT_DART.get())
                        && loot.get(0).getCount() >= 4 && loot.get(0).getCount() <= 8, "4 to 8 darts (" + loot + ")");
            }
            var coatings = new com.betterpvp.loot.AddGadgetModifier(noConditions, 0,
                    java.util.List.copyOf(com.betterpvp.registry.ModItems.COATINGS), 1, 1, java.util.Optional.of(1.0));
            var seen = new java.util.HashSet<net.minecraft.world.item.Item>();
            for (int i = 0; i < 200; i++) {
                seen.add(coatings.apply(new it.unimi.dsi.fastutil.objects.ObjectArrayList<>(), context).get(0).getItem());
            }
            helper.assertTrue(seen.size() == 4, "all 4 coatings come up (" + seen.size() + ")");
            var never = new com.betterpvp.loot.AddGadgetModifier(noConditions, 0,
                    java.util.List.of(com.betterpvp.registry.ModItems.WEB_BALL), 1, 2, java.util.Optional.of(0.0));
            helper.assertTrue(never.apply(new it.unimi.dsi.fastutil.objects.ObjectArrayList<>(), context).isEmpty(), "0% adds nothing");
            helper.succeed();
        });

        // Bosses and big mobs only take damage from the control gadgets.
        test("gadget_immune_tag", 20, helper -> {
            for (var type : java.util.List.of(EntityTypes.WARDEN, EntityTypes.WITHER, EntityTypes.ENDER_DRAGON, EntityTypes.ELDER_GUARDIAN, EntityTypes.RAVAGER)) {
                helper.assertTrue(type.builtInRegistryHolder().is(com.betterpvp.registry.ModTags.GADGET_IMMUNE), type + " is immune");
            }
            var pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, 1, 1, 1);
            helper.assertFalse(com.betterpvp.gadget.Gadgets.isImmune(pig), "a pig isn't");
            helper.assertTrue(com.betterpvp.gadget.Gadgets.isEnabled(), "gadgets are on by default");
            helper.succeed();
        });

        // The mod's own creative tab holds every item of the mod, the 8 compasses and the books of
        // every enchantment at every level (so nothing new is left out of it).
        test("creative_tab_has_everything", 20, helper -> {
            var level = helper.getLevel();
            var tab = com.betterpvp.registry.ModCreativeTab.MAIN.get();
            tab.buildContents(new net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters(level.enabledFeatures(), true, level.registryAccess()));
            var shown = tab.getDisplayItems();
            for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
                Identifier id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
                if (id.getNamespace().equals(BetterPvP.MODID)) {
                    helper.assertTrue(shown.stream().anyMatch(stack -> stack.is(item)), id + " is in the tab");
                }
            }
            long compasses = shown.stream().filter(stack -> com.betterpvp.item.AltarCompassItem.kind(stack) != null).count();
            helper.assertTrue(compasses == com.betterpvp.altar.AltarBlock.Kind.values().length, "one compass per altar (" + compasses + ")");
            var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements()
                    .filter(e -> e.key().identifier().getNamespace().equals(BetterPvP.MODID)).toList();
            int expectedBooks = enchantments.stream().mapToInt(e -> e.value().getMaxLevel() - e.value().getMinLevel() + 1).sum();
            long books = shown.stream().filter(stack -> stack.is(Items.ENCHANTED_BOOK)).count();
            helper.assertTrue(books == expectedBooks, "a book per level of each of the " + enchantments.size() + " enchantments ("
                    + books + " of " + expectedBooks + ")");
            helper.succeed();
        });

        // One packet for a whole particle shape: it must come back from the wire exactly as sent.
        test("particle_burst_round_trip", 20, helper -> {
            float[] points = {0.0F, 0.0F, 0.0F, 1.5F, -0.25F, 3.0F};
            var sent = new com.betterpvp.network.ParticleBurstPayload(net.minecraft.core.particles.ParticleTypes.CRIT,
                    10.5, 64.0, -3.25, 3, 0.1F, 0.2F, 0.3F, 0.4F, points);
            var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),
                    helper.getLevel().registryAccess(), net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
            com.betterpvp.network.ParticleBurstPayload.STREAM_CODEC.encode(buf, sent);
            var got = com.betterpvp.network.ParticleBurstPayload.STREAM_CODEC.decode(buf);
            helper.assertTrue(got.particle().getType() == net.minecraft.core.particles.ParticleTypes.CRIT, "particle type");
            helper.assertTrue(got.x() == 10.5 && got.y() == 64.0 && got.z() == -3.25, "origin");
            helper.assertTrue(got.count() == 3 && got.xDist() == 0.1F && got.zDist() == 0.3F && got.speed() == 0.4F, "spread");
            helper.assertTrue(java.util.Arrays.equals(got.points(), points), "points");
            helper.assertTrue(buf.readableBytes() == 0, "nothing left over");
            // The builder: offsets are relative to the first point, count-0 points carry a direction.
            var burst = com.betterpvp.util.ParticleBurst.of(net.minecraft.core.particles.ParticleTypes.CLOUD, 0, 0, 0, 0, 0.5);
            helper.assertTrue(burst.isEmpty(), "starts empty");
            burst.at(1, 2, 3, 1, 0, 0).at(2, 2, 3, 0, 0, 1);
            helper.assertTrue(!burst.isEmpty(), "has points");
            burst.send(helper.getLevel()); // no player near: nothing to send, mustn't throw
            helper.succeed();
        });

        test("crown_swap_doesnt_heal", 30, helper -> {
            ServerPlayer player = holding(helper, Items.AIR, Items.AIR);
            ItemStack crown = new ItemStack(com.betterpvp.registry.ModItems.CROWN.get());
            player.setItemSlot(EquipmentSlot.HEAD, crown.copy());
            player.doTick();
            helper.runAfterDelay(3, () -> {
                player.setHealth(30.0F);
                player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                player.doTick();
                helper.assertTrue(player.getHealth() == 20.0F, "off: 30 -> 20 (" + player.getHealth() + ")");
                player.setItemSlot(EquipmentSlot.HEAD, crown.copy());
                player.doTick();
                helper.runAfterDelay(3, () -> {
                    helper.assertTrue(player.getHealth() == 30.0F, "on again right away: only the 10 it took come back ("
                            + player.getHealth() + ")");
                    helper.succeed();
                });
            });
        });

        FUNCTIONS.register(modBus);
        modBus.addListener(BetterPvPGameTests::registerTests);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(id("default"));
        for (Registration test : TESTS) {
            ResourceKey<Consumer<GameTestHelper>> function = ResourceKey.create(Registries.TEST_FUNCTION, id(test.name()));
            event.registerTest(id(test.name()), new FunctionGameTestInstance(function,
                    new TestData<>(environment, Identifier.withDefaultNamespace("empty"), test.maxTicks(), 0, test.required())));
        }
    }

    /** The altar structures (data/betterpvp/structure/<name>.nbt) and the altar each must hold. */
    private static final java.util.Map<String, java.util.function.Supplier<net.minecraft.world.level.block.Block>> ALTAR_STRUCTURES =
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
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(BetterPvP.MODID, path);
    }

    private static Husk husk(GameTestHelper helper) {
        return helper.spawnWithNoFreeWill(EntityTypes.HUSK, 1, 1, 1);
    }

    /** A mock player holding an iron sword, ticked once so the mod has seen the sword in the hand. */
    private static ServerPlayer swordPlayer(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        player.doTick();
        return player;
    }

    /** A mock player holding the Rompe-Terra at ({@code x}, 1, {@code z}) of the test, looking +Z, ticked once. */
    private static ServerPlayer earthbreakerAt(GameTestHelper helper, double x, double z) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(com.betterpvp.registry.ModItems.EARTHBREAKER.get()));
        net.minecraft.world.phys.Vec3 spot = helper.absoluteVec(new net.minecraft.world.phys.Vec3(x, 1.0, z));
        player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
        player.doTick();
        return player;
    }

    /** Puts {@code player} {@code distance} blocks south (+Z) of {@code target}, looking at its middle. */
    private static void aimAt(GameTestHelper helper, ServerPlayer player, LivingEntity target, double distance) {
        player.snapTo(target.getX(), target.getY(), target.getZ() + distance, 180.0F, 0.0F);
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.getBoundingBox().getCenter());
    }

    /** Drops every offering of {@code ritual} on top of the altar at {@code altar}, floating so they stay. */
    private static void dropOfferings(GameTestHelper helper, net.minecraft.core.BlockPos altar, com.betterpvp.altar.AltarRitual ritual) {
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
    private static net.minecraft.world.entity.projectile.arrow.Arrow sonicArrow(GameTestHelper helper, ServerPlayer player) {
        var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW),
                player.getMainHandItem().copy());
        arrow.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 3.15F, 0.0F);
        helper.getLevel().addFreshEntity(arrow);
        return arrow;
    }

    /** A mock player with {@code main} and {@code off} in the hands, ticked once. */
    private static ServerPlayer holding(GameTestHelper helper, net.minecraft.world.item.Item main, net.minecraft.world.item.Item off) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(main));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(off));
        player.doTick();
        return player;
    }

    /** {@code player} parries a melee hit from {@code attacker} (fed straight to the damage event, like the parry test). */
    private static void parryHit(ServerPlayer player, LivingEntity attacker) {
        ParryMechanics.tryParry(player);
        NeoForge.EVENT_BUS.post(new LivingIncomingDamageEvent(player,
                new DamageContainer(player.damageSources().mobAttack(attacker), 4.0F)));
    }

    /** Puts {@code player} 2.5 blocks south of {@code target}, looking straight at it. */
    private static void facing(ServerPlayer player, net.minecraft.world.entity.Entity target) {
        player.snapTo(target.getX(), target.getY(), target.getZ() + 2.5, 180.0F, 0.0F);
        player.setYHeadRot(180.0F);
    }

    /** A full-charge sword attack on {@code target}: opens the Ruptura window. */
    private static void openRupture(ServerPlayer player, Husk target) {
        player.attackStrengthTicker = 100;
        NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, target));
    }

    /**
     * Runs {@code body} (then succeeds) once {@code entity} is tracked by the level: on the first
     * tick of a test its chunk may not have registered the entities yet, so lookups miss them.
     */
    private static void whenTracked(GameTestHelper helper, net.minecraft.world.entity.Entity entity, Runnable body) {
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getLevel().getEntity(entity.getId()) == entity, "waiting for the entity to be tracked");
            body.run();
        });
    }

    /** Switches to a mace with Breach I (the only one that closes Ruptura) and lets a tick pass. */
    private static void switchToBreachMace(GameTestHelper helper, ServerPlayer player) {
        ItemStack mace = new ItemStack(Items.MACE);
        mace.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.BREACH), 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, mace);
        player.doTick();
    }

    /** A trident thrown from {@code player}'s off hand (Gladiador), not yet in the level. */
    private static net.minecraft.world.entity.projectile.arrow.ThrownTrident gladiatorTrident(GameTestHelper helper, ServerPlayer player) {
        var trident = new net.minecraft.world.entity.projectile.arrow.ThrownTrident(helper.getLevel(), player, new ItemStack(Items.TRIDENT));
        com.betterpvp.combat.Gladiator.markThrow(player, trident);
        return trident;
    }

    /** Switches the main hand and lets a tick pass (vanilla resets the charge then). */
    private static void switchTo(ServerPlayer player, net.minecraft.world.item.Item item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        player.doTick();
    }

    /** What the server does with a spear jab (the STAB player action). */
    private static void jab(ServerPlayer player) {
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
    private static boolean behindAt(LivingEntity target, LivingEntity attacker, double degrees) {
        double facing = Math.toRadians(target.yBodyRot);
        double angle = facing + Math.toRadians(degrees);
        attacker.setPos(target.getX() - Math.sin(angle) * 2.0, target.getY(), target.getZ() + Math.cos(angle) * 2.0);
        return com.betterpvp.combat.Backstab.isBehind(target, attacker);
    }

    private static StealthData stealth(ServerPlayer player) {
        return com.betterpvp.combat.Stealth.data(player);
    }

    /** Ticks the stealth for a full charge with whatever the player is doing. */
    private static void chargeStealth(ServerPlayer player) {
        for (int i = 0; i < ServerConfig.STEALTH_CHARGE_TICKS.getAsInt(); i++) {
            com.betterpvp.combat.Stealth.tick(player);
        }
    }

    /** A mock player with an iron dagger, crouched until invisible. */
    private static ServerPlayer stealthed(GameTestHelper helper) {
        ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.IRON_DAGGER.get(), Items.AIR);
        player.setShiftKeyDown(true);
        chargeStealth(player);
        helper.assertTrue(stealth(player).is(StealthData.Phase.ACTIVE), "the player should be invisible");
        return player;
    }

    private static Holder<net.minecraft.world.item.enchantment.Enchantment> enchantment(GameTestHelper helper,
            ResourceKey<net.minecraft.world.item.enchantment.Enchantment> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    /** Damage a melee hit of {@code amount} from {@code attacker} ends up with after the mod's incoming-damage rules. */
    private static float incomingDamage(LivingEntity target, ServerPlayer attacker, float amount) {
        LivingIncomingDamageEvent event = new LivingIncomingDamageEvent(target,
                new DamageContainer(attacker.damageSources().playerAttack(attacker), amount));
        NeoForge.EVENT_BUS.post(event);
        return event.getAmount();
    }

    /** A real stab (right click) on {@code target} at full health and with no stab cooldown; returns the health it took. */
    private static float stabDamage(ServerPlayer player, LivingEntity target) {
        player.getData(ModAttachments.COMBAT).stabReadyAt = 0L;
        target.setHealth(target.getMaxHealth());
        target.invulnerableTime = 0;
        float before = target.getHealth();
        com.betterpvp.combat.ServerCombat.doStab(player);
        return before - target.getHealth();
    }

    /** Whether a sound played at {@code at} gets cancelled. */
    private static boolean stepCancelled(GameTestHelper helper, net.minecraft.world.phys.Vec3 at, Holder<net.minecraft.sounds.SoundEvent> sound) {
        return NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.PlayLevelSoundEvent.AtPosition(helper.getLevel(), at, sound,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.15F, 1.0F)).isCanceled();
    }

    /** A full dagger hit on {@code target} as far as the combo counter sees it (the damage event). */
    private static void dealHit(GameTestHelper helper, LivingEntity target, ServerPlayer attacker) {
        NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(target,
                new DamageContainer(attacker.damageSources().playerAttack(attacker), 4.0F)));
    }

    /** Counts the dagger combo up to its perk. */
    private static void startDaggerPerk(ServerPlayer player, LivingEntity target) {
        for (int i = 0; i < ComboConfig.get(ComboType.DAGGER).hits().get(); i++) {
            Combos.hit(player, ComboType.DAGGER, target);
        }
    }

    private static ItemStack lungeSpear(GameTestHelper helper) {
        ItemStack spear = new ItemStack(Items.IRON_SPEAR);
        spear.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LUNGE), 1);
        return spear;
    }

    private BetterPvPGameTests() {}
}
