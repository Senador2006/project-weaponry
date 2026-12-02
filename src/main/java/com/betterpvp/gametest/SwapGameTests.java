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

/** GameTests: Quick Swap (v0.2.0), the duplas Guardião and Muralha, and the BackSlot. */
final class SwapGameTests {
    static void register() {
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
            ServerPlayer player = mockPlayer(helper);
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
            ServerPlayer player = mockPlayer(helper);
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
            ServerPlayer player = mockPlayer(helper);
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
            ServerPlayer player = mockPlayer(helper);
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
            ServerPlayer player = mockPlayer(helper);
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
            ServerPlayer player = mockPlayer(helper);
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
            ServerPlayer player = mockPlayer(helper);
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

    }

    private SwapGameTests() {}
}
