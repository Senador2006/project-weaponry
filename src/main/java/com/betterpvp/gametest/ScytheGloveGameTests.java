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

/** GameTests: The scythe and the glove (v0.3.0): Uppercut, Colheita, Sangramento, Ceifa, Barragem, Brigão and the Bandagem. */
final class ScytheGloveGameTests {
    static void register() {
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
            ServerPlayer player = mockPlayer(helper);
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

    }

    private ScytheGloveGameTests() {}
}
