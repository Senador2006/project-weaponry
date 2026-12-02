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

/** GameTests: The dagger (v0.3.0): stealth, Backstabbing, Silencioso, Golpe Mortal, Main-gauche and Gêmeas. */
final class DaggerGameTests {
    static void register() {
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
            ServerPlayer player = mockPlayer(helper);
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

    }

    private DaggerGameTests() {}
}
