package com.betterpvp.gametest;

import static com.betterpvp.gametest.GameTestSupport.*;
import static com.betterpvp.gametest.TrimGameTests.piece;
import static com.betterpvp.gametest.TrimGameTests.wear;

import com.betterpvp.combat.Stealth;
import com.betterpvp.combat.StealthData;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.trim.AbsoluteSilenceAbility;
import com.betterpvp.trim.CustosLegisAbility;
import com.betterpvp.trim.InfernoAbility;
import com.betterpvp.trim.Karma;
import com.betterpvp.trim.ServerTrims;
import com.betterpvp.trim.StormAbility;
import com.betterpvp.trim.TrimLoadout;
import com.betterpvp.trim.TrimSets;
import com.betterpvp.trim.TrimState;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * GameTests: the trim combinations (v1.3.1) — which one is worn (and that it beats the full set),
 * and the four abilities: Inferno, Silêncio Absoluto, Tempestade, Custos Legis (with the karma).
 */
final class TrimComboGameTests {
    private static final Item[] IRON = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};

    static void register() {
        // The pattern AND the material count; a combination comes before the full set it also is.
        test("trim_combo_detection", 20, helper -> {
            ServerPlayer player = mockPlayer(helper);
            wear(helper, player, TrimPatterns.SILENCE, TrimMaterials.GOLD);
            TrimLoadout gold = TrimLoadout.of(player);
            helper.assertTrue(gold != null && gold.combo() == null && gold.id().equals("minecraft:silence"), "4 Silêncio of gold: the set");
            wear(helper, player, TrimPatterns.SILENCE, TrimMaterials.NETHERITE);
            TrimLoadout netherite = TrimLoadout.of(player);
            helper.assertTrue(netherite != null && netherite.id().equals(AbsoluteSilenceAbility.ID), "4 Silêncio of netherite: the combination");

            wearCombo(helper, player, new Object[][] {{TrimPatterns.RIB, TrimMaterials.REDSTONE}, {TrimPatterns.RIB, TrimMaterials.REDSTONE},
                    {TrimPatterns.RIB, TrimMaterials.GOLD}, {TrimPatterns.SILENCE, TrimMaterials.GOLD}});
            TrimLoadout inferno = TrimLoadout.of(player);
            helper.assertTrue(inferno != null && inferno.id().equals(InfernoAbility.ID), "the Inferno");
            player.setItemSlot(EquipmentSlot.LEGS, piece(helper, Items.IRON_LEGGINGS, TrimPatterns.RIB, TrimMaterials.REDSTONE));
            helper.assertTrue(TrimLoadout.of(player) == null, "one piece of the wrong material: nothing (3 + 1 is no set either)");

            // the warm-up and the recharge go by the combination
            ServerTrims.tick(player);
            wearCombo(helper, player, storm());
            ServerTrims.tick(player);
            TrimState state = ServerTrims.state(player);
            helper.assertTrue(state.lastSet.equals(StormAbility.ID) && state.warmupEnd > helper.getLevel().getGameTime(),
                    "putting on a combination warms it up");
            helper.succeed();
        });

        // Inferno: Resistance II, Strength II; a hit (melee or arrow) sets the enemy on fire; its arrows burn.
        test("trim_combo_inferno", 20, helper -> {
            ServerPlayer player = readyCombo(helper, new Object[][] {{TrimPatterns.RIB, TrimMaterials.REDSTONE},
                    {TrimPatterns.RIB, TrimMaterials.REDSTONE}, {TrimPatterns.RIB, TrimMaterials.GOLD}, {TrimPatterns.SILENCE, TrimMaterials.GOLD}});
            helper.assertTrue(ServerTrims.activate(player), "Inferno");
            MobEffectInstance resistance = player.getEffect(MobEffects.RESISTANCE);
            MobEffectInstance strength = player.getEffect(MobEffects.STRENGTH);
            helper.assertTrue(resistance != null && resistance.getAmplifier() == 1, "Resistance II");
            helper.assertTrue(strength != null && strength.getAmplifier() == 1, "Strength II");

            Pig hit = helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 2);
            incomingDamage(hit, player, 2.0F);
            helper.assertTrue(hit.getRemainingFireTicks() > 0, "a melee hit sets it on fire");
            Pig shot = helper.spawnWithNoFreeWill(EntityTypes.PIG, 4, 1, 4);
            Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(shot,
                    new net.neoforged.neoforge.common.damagesource.DamageContainer(player.damageSources().arrow(arrow, player), 2.0F)));
            helper.assertTrue(shot.getRemainingFireTicks() > 0, "an arrow too");
            helper.getLevel().addFreshEntity(arrow);
            helper.assertTrue(arrow.getRemainingFireTicks() > 0, "its arrows leave burning");

            ServerTrims.end(player);
            helper.assertFalse(player.hasEffect(MobEffects.RESISTANCE) || player.hasEffect(MobEffects.STRENGTH), "taken back at the end");
            Pig after = helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 4);
            incomingDamage(after, player, 2.0F);
            helper.assertTrue(after.getRemainingFireTicks() <= 0, "no fire once it ended");
            arrow.discard();
            helper.succeed();
        });

        // Silêncio Absoluto: hidden for real, and attacking or being hit doesn't end it; Strength II.
        test("trim_combo_absolute_silence", 20, helper -> {
            ServerPlayer player = readyCombo(helper, new Object[][] {{TrimPatterns.SILENCE, TrimMaterials.NETHERITE},
                    {TrimPatterns.SILENCE, TrimMaterials.NETHERITE}, {TrimPatterns.SILENCE, TrimMaterials.NETHERITE},
                    {TrimPatterns.SILENCE, TrimMaterials.NETHERITE}});
            helper.assertTrue(ServerTrims.activate(player), "Silêncio Absoluto");
            StealthData stealth = stealth(player);
            helper.assertTrue(stealth.is(StealthData.Phase.ACTIVE) && stealth.unbreakable && Stealth.isHidden(player), "truly invisible");
            MobEffectInstance strength = player.getEffect(MobEffects.STRENGTH);
            helper.assertTrue(strength != null && strength.getAmplifier() == 1, "Strength II");
            helper.assertFalse(Stealth.ambush(player), "attacking isn't an ambush...");
            Husk husk = husk(helper);
            player.hurtServer(helper.getLevel(), player.damageSources().mobAttack(husk), 1.0F);
            switchTo(player, Items.STICK);
            Stealth.tick(player);
            helper.assertTrue(Stealth.isHidden(player), "...and attacking, being hit or switching items doesn't end it");
            ServerTrims.end(player);
            helper.assertTrue(stealth(player).is(StealthData.Phase.IDLE), "visible at the end, with no Reload Time");
            helper.assertFalse(player.hasEffect(MobEffects.STRENGTH), "the Strength goes too");
            husk.discard();
            helper.succeed();
        });

        // Tempestade: a hit inside adds the bolt (once per hurt time), outside not; Riptide out of the water.
        test("trim_combo_storm", 20, helper -> {
            ServerPlayer player = readyCombo(helper, storm());
            Vec3 spot = helper.absoluteVec(new Vec3(1.5, 1.0, 1.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            double radius = ServerConfig.STORM_RADIUS.get();
            ServerConfig.STORM_RADIUS.set(3.0); // nothing of the tests around
            try {
                helper.assertTrue(ServerTrims.activate(player), "Tempestade");
                float bolt = ServerConfig.STORM_LIGHTNING_DAMAGE.get().floatValue();
                Pig inside = helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 2);
                inside.snapTo(spot.x + 1.5, spot.y, spot.z, 0.0F, 0.0F);
                float first = incomingDamage(inside, player, 2.0F);
                helper.assertTrue(Math.abs(first - (2.0F + bolt)) < 1.0E-3, "a hit inside: + the bolt (" + first + ")");
                float second = incomingDamage(inside, player, 2.0F);
                helper.assertTrue(Math.abs(second - 2.0F) < 1.0E-3, "not again within its hurt time (" + second + ")");
                Pig outside = helper.spawnWithNoFreeWill(EntityTypes.PIG, 1, 1, 6);
                outside.snapTo(spot.x, spot.y, spot.z + 4.5, 0.0F, 0.0F); // inside this test's own area
                float far = incomingDamage(outside, player, 2.0F);
                helper.assertTrue(Math.abs(far - 2.0F) < 1.0E-3, "outside the rain: no bolt (" + far + ")");

                ItemStack trident = new ItemStack(Items.TRIDENT);
                trident.enchant(enchantment(helper, Enchantments.RIPTIDE), 3);
                player.setItemInHand(InteractionHand.MAIN_HAND, trident);
                helper.assertFalse(player.isInWaterOrRain(), "dry");
                PlayerInteractEvent.RightClickItem use = new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND);
                NeoForge.EVENT_BUS.post(use);
                helper.assertTrue(use.isCanceled() && player.isUsingItem(), "Riptide charges out of the water");
                player.stopUsingItem();

                ServerTrims.end(player);
                PlayerInteractEvent.RightClickItem after = new PlayerInteractEvent.RightClickItem(player, InteractionHand.MAIN_HAND);
                NeoForge.EVENT_BUS.post(after);
                helper.assertFalse(after.isCanceled(), "not once it ended");
            } finally {
                ServerConfig.STORM_RADIUS.set(radius);
            }
            helper.succeed();
        });

        // Karma: harmless creatures and players count, monsters don't; it starts over with the period.
        // Custos Legis: only with the tag (or op); Weakness by the karma of the players around.
        test("trim_combo_custos_legis", 20, helper -> {
            ServerPlayer sinner = mockPlayer(helper);
            Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, 3, 1, 3);
            NeoForge.EVENT_BUS.post(new LivingDeathEvent(pig, sinner.damageSources().playerAttack(sinner)));
            Husk husk = husk(helper);
            NeoForge.EVENT_BUS.post(new LivingDeathEvent(husk, sinner.damageSources().playerAttack(sinner)));
            helper.assertTrue(Karma.get(sinner) == 1, "the pig counts, the husk doesn't (" + Karma.get(sinner) + ")");
            long period = Karma.period(helper.getLevel());
            sinner.setData(ModAttachments.KARMA, new Karma.Count(25, period - 1));
            helper.assertTrue(Karma.get(sinner) == 0, "a count from the last period is gone");
            sinner.setData(ModAttachments.KARMA, new Karma.Count(25, period));
            ServerPlayer innocent = mockPlayer(helper);
            innocent.setData(ModAttachments.KARMA, new Karma.Count(9, period));

            ServerPlayer judge = readyCombo(helper, new Object[][] {{TrimPatterns.SILENCE, TrimMaterials.AMETHYST},
                    {TrimPatterns.EYE, TrimMaterials.AMETHYST}, {TrimPatterns.RIB, TrimMaterials.AMETHYST}, {TrimPatterns.RIB, TrimMaterials.AMETHYST}});
            Vec3 spot = helper.absoluteVec(new Vec3(2.5, 1.0, 2.5));
            for (ServerPlayer p : new ServerPlayer[] {judge, sinner, innocent}) {
                p.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            }
            judge.removeTag(CustosLegisAbility.TAG);
            if (!CustosLegisAbility.allowed(judge)) {
                helper.assertFalse(ServerTrims.activate(judge), "without the tag (and not an op): no judgment");
            }
            // training dummies to test on: the kill feed command's karma
            com.betterpvp.dummy.TrainingDummy guilty = helper.spawn(com.betterpvp.registry.ModEntities.TRAINING_DUMMY.get(), 3, 1, 2);
            com.betterpvp.dummy.TrainingDummy clean = helper.spawn(com.betterpvp.registry.ModEntities.TRAINING_DUMMY.get(), 1, 1, 3);
            var server = helper.getLevel().getServer();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(helper.getLevel())
                    .withPosition(guilty.position()).withSuppressedOutput(),
                    "projectweaponry killfeed @e[type=betterpvp:training_dummy,distance=..0.5] 30");
            helper.assertTrue(Karma.get(guilty) == 30, "the kill feed command on the dummy (" + Karma.get(guilty) + ")");
            helper.assertTrue(Karma.get(clean) == 0, "only on that one");
            judge.addTag(CustosLegisAbility.TAG);
            helper.assertTrue(ServerTrims.activate(judge), "with the CustosLegis tag");
            MobEffectInstance weakness = sinner.getEffect(MobEffects.WEAKNESS);
            helper.assertTrue(weakness != null && weakness.getAmplifier() == 1, "karma 25: Weakness II");
            helper.assertFalse(innocent.hasEffect(MobEffects.WEAKNESS), "karma 9: nothing");
            helper.assertFalse(judge.hasEffect(MobEffects.WEAKNESS), "not the judge");
            MobEffectInstance dummyWeakness = guilty.getEffect(MobEffects.WEAKNESS);
            helper.assertTrue(dummyWeakness != null && dummyWeakness.getAmplifier() == 2, "the dummy with 30 kills: Weakness III");
            helper.assertFalse(clean.hasEffect(MobEffects.WEAKNESS), "the dummy without a kill feed: nothing");
            guilty.discard();
            clean.discard();
            husk.discard();
            helper.succeed();
        });
    }

    private static Object[][] storm() {
        return new Object[][] {{TrimPatterns.FLOW, TrimMaterials.LAPIS}, {TrimPatterns.TIDE, TrimMaterials.LAPIS},
                {TrimPatterns.DUNE, TrimMaterials.LAPIS}, {TrimPatterns.WAYFINDER, TrimMaterials.LAPIS}};
    }

    /** Puts on iron armor with {pattern, material} per piece (helmet to boots). */
    @SuppressWarnings("unchecked")
    private static void wearCombo(GameTestHelper helper, ServerPlayer player, Object[][] pieces) {
        for (int i = 0; i < TrimSets.ARMOR.length; i++) {
            player.setItemSlot(TrimSets.ARMOR[i], piece(helper, IRON[i], (ResourceKey<TrimPattern>) pieces[i][0],
                    (ResourceKey<TrimMaterial>) pieces[i][1]));
        }
    }

    /** A mock player wearing the combination since it "logged in": no warm-up. */
    private static ServerPlayer readyCombo(GameTestHelper helper, Object[][] pieces) {
        ServerPlayer player = mockPlayer(helper);
        wearCombo(helper, player, pieces);
        ServerTrims.tick(player);
        return player;
    }

    private TrimComboGameTests() {}
}
