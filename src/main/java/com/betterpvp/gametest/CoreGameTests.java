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

import static com.betterpvp.gametest.GameTestSupport.*;

/** GameTests: Combos, the spear's lunge, parry, the Heavy Attack, finishers, the training dummy and ParticleBurst. */
final class CoreGameTests {
    static void register() {
        // ------------------------------------------------------------ combos
        test("combo_full_starts_perk", 20, helper -> {
            ServerPlayer player = mockPlayer(helper);
            Husk husk = husk(helper);
            int hits = ComboConfig.get(ComboType.SWORD).hits().get();
            for (int i = 0; i < hits; i++) {
                Combos.hit(player, ComboType.SWORD, husk);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.SWORD), "the sword perk should be active after " + hits + " hits");
            helper.succeed();
        });

        // Every animation the code names must have its file: a missing one just doesn't play, with no error.
        test("animations_exist", 20, helper -> {
            java.util.List<net.minecraft.resources.Identifier> ids = new java.util.ArrayList<>();
            for (java.lang.reflect.Field field : com.betterpvp.combat.WeaponAnimations.class.getDeclaredFields()) {
                if (field.getType() == net.minecraft.resources.Identifier.class) {
                    field.setAccessible(true);
                    try {
                        ids.add((net.minecraft.resources.Identifier) field.get(null));
                    } catch (IllegalAccessException e) {
                        throw new IllegalStateException(e);
                    }
                }
            }
            for (ComboType type : ComboType.values()) {
                net.minecraft.resources.Identifier perk = com.betterpvp.combat.WeaponAnimations.perk(type);
                if (perk != null) {
                    ids.add(perk);
                }
            }
            for (net.minecraft.resources.Identifier id : ids) {
                String file = "/assets/" + id.getNamespace() + "/player_animations/" + id.getPath() + ".json";
                helper.assertTrue(CoreGameTests.class.getResource(file) != null, "missing " + file);
            }
            helper.succeed();
        });
        test("combo_interruptible_resets_on_damage", 20, helper -> {
            ServerPlayer player = mockPlayer(helper);
            Husk husk = husk(helper);
            Combos.hit(player, ComboType.SWORD, husk);
            Combos.hit(player, ComboType.MACE, husk);
            Combos.interruptAll(player);
            helper.assertTrue(Combos.data(player).count(ComboType.SWORD) == 0, "taking damage should reset the sword combo");
            helper.assertTrue(Combos.data(player).count(ComboType.MACE) == 1, "the mace combo is not interruptible");
            helper.succeed();
        });

        test("combo_perk_ends_into_reload", 20, helper -> {
            ServerPlayer player = mockPlayer(helper);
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
            ServerPlayer player = mockPlayer(helper);
            player.setItemInHand(InteractionHand.MAIN_HAND, lungeSpear(helper));
            player.doTick();
            jab(player);
            player.doTick();
            helper.assertTrue(Combos.data(player).count(ComboType.SPEAR_LUNGE) == 1, "a jab with Lunge should count as one lunge");
            helper.succeed();
        });

        test("lunge_counts_when_swapped_same_tick", 20, helper -> {
            ServerPlayer player = mockPlayer(helper);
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
            ServerPlayer player = mockPlayer(helper);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SPEAR)); // no Lunge
            player.doTick();
            jab(player);
            player.doTick();
            helper.assertTrue(Combos.data(player).count(ComboType.SPEAR_LUNGE) == 0, "a jab without Lunge is not a lunge");
            helper.succeed();
        });

        test("lunge_ignores_item_swap", 20, helper -> {
            ServerPlayer player = mockPlayer(helper);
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
            ServerPlayer player = mockPlayer(helper);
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
            ServerPlayer player = mockPlayer(helper);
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
            ServerPlayer player = mockPlayer(helper);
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
            helper.assertTrue(seen.contains(com.betterpvp.registry.ModItems.IRON_KATANA.get())
                    && seen.contains(com.betterpvp.registry.ModItems.IRON_STAFF.get()), "and the iron katana and staff (v1.2.0): " + seen);
            helper.assertTrue(seen.size() == 6, "and nothing else comes out of a sword: " + seen);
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
                if (item == com.betterpvp.registry.ModItems.GUIDE.get()) {
                    continue; // from /projectweaponry guide, the creative tab and the Torre do Vento (v1.2.0)
                }
                if (item == com.betterpvp.registry.ModItems.ALTAR_COMPASS.get()) {
                    continue; // only in structure chests, never crafted (altar_compass_not_craftable)
                }
                if (item == com.betterpvp.registry.ModItems.ORBITAL_ROD.get()) {
                    continue; // lent by the Canhão Orbital, never made (v1.4.0)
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

        // The oriented particles carry their plane with them: over the network and in commands.
        test("plane_particles_round_trip", 20, helper -> {
            var access = helper.getLevel().registryAccess();
            var sent = com.betterpvp.particle.PlaneParticleOptions.along(com.betterpvp.registry.ModParticles.REAPER_SLASH.get(),
                    new net.minecraft.world.phys.Vec3(1.0, 0.5, -2.0), 38.0, -20.0, -1.5);
            var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), access,
                    net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
            net.minecraft.core.particles.ParticleTypes.STREAM_CODEC.encode(buf, sent);
            helper.assertTrue(net.minecraft.core.particles.ParticleTypes.STREAM_CODEC.decode(buf).equals(sent), "the same plane arrives");
            var ops = access.createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
            var json = net.minecraft.core.particles.ParticleTypes.CODEC.encodeStart(ops, sent).getOrThrow();
            helper.assertTrue(net.minecraft.core.particles.ParticleTypes.CODEC.parse(ops, json).getOrThrow().equals(sent), "and from its JSON: " + json);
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

    }

    private CoreGameTests() {}
}
