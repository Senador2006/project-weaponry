package com.betterpvp.gametest;

import static com.betterpvp.gametest.GameTestSupport.*;
import static com.betterpvp.gametest.TrimGameTests.piece;
import static com.betterpvp.gametest.TrimGameTests.wear;

import com.betterpvp.combat.Stealth;
import com.betterpvp.combat.StealthData;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.trim.AbsoluteSilenceAbility;
import com.betterpvp.trim.CopycatAbility;
import com.betterpvp.trim.CustosLegisAbility;
import com.betterpvp.trim.InfernoAbility;
import com.betterpvp.trim.Karma;
import com.betterpvp.trim.ServerTrims;
import com.betterpvp.trim.BloodGodAbility;
import com.betterpvp.trim.ClownDecoy;
import com.betterpvp.trim.OneVsHundredAbility;
import com.betterpvp.trim.OrbitalCannonAbility;
import com.betterpvp.trim.OrbitalHook;
import com.betterpvp.trim.RightHandAbility;
import com.betterpvp.trim.SlowMotionEffect;
import com.betterpvp.trim.StormAbility;
import com.betterpvp.trim.TimeEyeAbility;
import com.betterpvp.trim.TrimLoadout;
import com.betterpvp.trim.TrimSets;
import com.betterpvp.trim.TrimState;

import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * GameTests: the trim combinations (v1.3.1) — which one is worn (and that it beats the full set),
 * and the abilities: Inferno, Silêncio Absoluto, Tempestade, Custos Legis (with the karma) and,
 * from v1.3.2, the Olho do Tempo, the Nevasca, the Canhão Orbital and the Deus do Sangue.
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

    static void registerV132() {
        // Olho do Tempo (v1.3.2): Weakness I; every attack from someone is parried (melee, arrow,
        // explosion, spell), what comes from no one (a fall) is not; all of it ends with it.
        test("trim_combo_time_eye_parry", 20, helper -> {
            ServerPlayer player = readyCombo(helper, timeEye());
            TrimLoadout loadout = TrimLoadout.of(player);
            helper.assertTrue(loadout != null && loadout.id().equals(TimeEyeAbility.ID), "the Olho do Tempo is worn");
            helper.assertTrue(ServerTrims.activate(player), "Olho do Tempo");
            MobEffectInstance weakness = player.getEffect(MobEffects.WEAKNESS);
            helper.assertTrue(weakness != null && weakness.getAmplifier() == 0, "Weakness I, its price");

            Husk husk = husk(helper);
            helper.assertTrue(parried(player, player.damageSources().mobAttack(husk)), "a melee hit is parried");
            Arrow arrow = new Arrow(helper.getLevel(), husk, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            helper.assertTrue(parried(player, player.damageSources().arrow(arrow, husk)), "an arrow is parried");
            helper.assertTrue(parried(player, player.damageSources().explosion(husk, husk)), "an explosion is parried");
            helper.assertTrue(parried(player, player.damageSources().indirectMagic(arrow, husk)), "a spell is parried");
            helper.assertFalse(parried(player, player.damageSources().fall()), "a fall is not (nobody aimed it)");

            ServerTrims.end(player);
            helper.assertFalse(player.hasEffect(MobEffects.WEAKNESS), "the Weakness is taken back at the end");
            helper.assertFalse(parried(player, player.damageSources().arrow(arrow, husk)), "no parry once it ended");
            husk.discard();
            helper.succeed();
        });

        // The slow motion: enemy players and hostile mobs inside the radius, not animals nor who is
        // outside; time runs at timeScale (gravity at its square) and comes back once out of it.
        test("trim_combo_time_eye_slow_motion", 40, helper -> {
            ServerPlayer player = readyCombo(helper, timeEye());
            Vec3 spot = helper.absoluteVec(new Vec3(1.5, 1.0, 1.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            double radius = ServerConfig.TIME_EYE_RADIUS.get();
            ServerConfig.TIME_EYE_RADIUS.set(3.0); // nothing of the tests around
            Husk inside = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 2, 1, 2);
            inside.snapTo(spot.x + 1.5, spot.y, spot.z, 0.0F, 0.0F);
            Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, 1, 1, 2);
            pig.snapTo(spot.x, spot.y, spot.z + 1.5, 0.0F, 0.0F);
            Husk outside = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 1, 1, 6);
            outside.snapTo(spot.x, spot.y, spot.z + 4.5, 0.0F, 0.0F); // inside this test's own area
            double speed = inside.getAttributeValue(Attributes.MOVEMENT_SPEED);
            double gravity = inside.getAttributeValue(Attributes.GRAVITY);
            try {
                helper.assertTrue(ServerTrims.activate(player), "Olho do Tempo");
            } finally {
                ServerConfig.TIME_EYE_RADIUS.set(radius);
            }
            double scale = SlowMotionEffect.timeScale();
            helper.assertTrue(SlowMotionEffect.has(inside), "a hostile mob inside is in slow motion");
            helper.assertTrue(Math.abs(inside.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed * scale) < 1.0E-6,
                    "it moves at the time scale");
            helper.assertTrue(Math.abs(inside.getAttributeValue(Attributes.GRAVITY) - gravity * scale * scale) < 1.0E-6,
                    "and falls at its square (a jump is as high, only slower)");
            helper.assertFalse(SlowMotionEffect.has(pig), "an animal is not");
            helper.assertFalse(SlowMotionEffect.has(outside), "who is outside is not");
            helper.assertFalse(SlowMotionEffect.has(player), "nor the player");

            ServerTrims.end(player);
            helper.runAfterDelay(12, () -> {
                helper.assertFalse(SlowMotionEffect.has(inside), "it wears off once the ability ends");
                helper.assertTrue(Math.abs(inside.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed) < 1.0E-6, "normal speed again");
                helper.assertTrue(Math.abs(inside.getAttributeValue(Attributes.GRAVITY) - gravity) < 1.0E-6, "normal gravity again");
                inside.discard();
                pig.discard();
                outside.discard();
                helper.succeed();
            });
        });
    }

    static void registerV132More() {
        // Nevasca: the enemies inside freeze (outside not), and water under the player becomes ice.
        test("trim_combo_blizzard", 20, helper -> {
            ServerPlayer player = readyCombo(helper, new Object[][] {{TrimPatterns.WARD, TrimMaterials.DIAMOND},
                    {TrimPatterns.COAST, TrimMaterials.DIAMOND}, {TrimPatterns.WARD, TrimMaterials.DIAMOND}, {TrimPatterns.COAST, TrimMaterials.DIAMOND}});
            Vec3 spot = helper.absoluteVec(new Vec3(1.5, 1.0, 1.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            player.setOnGround(true);
            helper.setBlock(2, 0, 1, Blocks.WATER);
            Husk inside = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 2, 1, 2);
            inside.snapTo(spot.x + 1.5, spot.y, spot.z + 1.0, 0.0F, 0.0F);
            Husk outside = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 1, 1, 6);
            outside.snapTo(spot.x, spot.y, spot.z + 4.5, 0.0F, 0.0F);
            double radius = ServerConfig.BLIZZARD_RADIUS.get();
            ServerConfig.BLIZZARD_RADIUS.set(3.0);
            try {
                helper.assertTrue(ServerTrims.activate(player), "Nevasca");
                helper.assertTrue(inside.getTicksFrozen() > 0, "it starts freezing at once");
                for (int i = 0; i < 40 && !inside.isFullyFrozen(); i++) {
                    ServerTrims.tick(player);
                }
                helper.assertTrue(inside.isFullyFrozen(), "fully frozen inside");
                helper.assertTrue(outside.getTicksFrozen() == 0, "not outside");
                helper.assertTrue(player.getTicksFrozen() == 0, "nor the player");
                helper.assertBlockPresent(Blocks.FROSTED_ICE, 2, 0, 1);
            } finally {
                ServerConfig.BLIZZARD_RADIUS.set(radius);
            }
            ServerTrims.end(player);
            helper.setBlock(2, 0, 1, Blocks.STONE);
            inside.discard();
            outside.discard();
            helper.succeed();
        });

        // Canhão Orbital: the rod takes the place of what the player holds and gives it back; a rod that
        // isn't reeled in costs nothing; a full inventory has no room for it.
        test("trim_combo_orbital_rod", 20, helper -> {
            ServerPlayer player = readyCombo(helper, orbital());
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
            sword.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("mine"));
            player.getInventory().setItem(player.getInventory().getSelectedSlot(), sword.copy());
            helper.assertTrue(ServerTrims.activate(player), "Canhão Orbital");
            helper.assertTrue(OrbitalCannonAbility.isRod(player.getMainHandItem()), "the rod is in the hand");
            helper.assertTrue(player.getInventory().contains(stack -> ItemStack.isSameItemSameComponents(stack, sword)), "what was there is kept");
            ServerTrims.tick(player);
            helper.assertTrue(ServerTrims.isActive(player, OrbitalCannonAbility.ID), "it waits for the player");
            ServerTrims.end(player);
            helper.assertTrue(ItemStack.isSameItemSameComponents(player.getMainHandItem(), sword), "and comes back to the hand");
            helper.assertTrue(player.getInventory().countItem(Items.DIAMOND_SWORD) == 1 && !player.getInventory().contains(OrbitalCannonAbility::isRod), "once, and no rod left");
            helper.assertTrue(ServerTrims.state(player).readyAt(OrbitalCannonAbility.ID) <= helper.getLevel().getGameTime(), "nothing spent");

            // the rod gone (thrown away, put in a chest): the ability gives up
            helper.assertTrue(ServerTrims.activate(player), "again at once");
            player.getInventory().setItem(player.getInventory().getSelectedSlot(), ItemStack.EMPTY);
            ServerTrims.tick(player);
            ServerTrims.tick(player);
            helper.assertFalse(ServerTrims.isActive(player, OrbitalCannonAbility.ID), "no rod, no ability");

            for (int slot = 0; slot < 36; slot++) {
                player.getInventory().setItem(slot, new ItemStack(Items.STICK, 64));
            }
            helper.assertFalse(ServerTrims.activate(player), "no room for the rod");
            helper.assertTrue(player.getInventory().countItem(Items.STICK) == 36 * 64, "nothing lost");
            helper.succeed();
        });

        // A copied Canhão Orbital gives its rod too, as the Copycat's.
        test("trim_combo_orbital_copied", 20, helper -> {
            ServerPlayer player = readyCombo(helper, new Object[][] {{TrimPatterns.RAISER, TrimMaterials.IRON}, {TrimPatterns.SILENCE, TrimMaterials.DIAMOND},
                    {TrimPatterns.SENTRY, TrimMaterials.REDSTONE}, {TrimPatterns.COAST, TrimMaterials.GOLD}});
            CopycatAbility.remember(player, new CopycatAbility.AbilityCopy(OrbitalCannonAbility.ID, net.minecraft.network.chat.Component.literal("a player")));
            helper.assertTrue(ServerTrims.activate(player), "Copycat");
            helper.assertTrue(OrbitalCannonAbility.isRod(player.getMainHandItem()) && OrbitalCannonAbility.isWaiting(player), "it has the rod");
            player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            ServerTrims.tick(player);
            player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(ServerTrims.isActive(player, OrbitalCannonAbility.ID) && !OrbitalCannonAbility.isWaiting(player), "and the strike");
            ServerTrims.end(player);
            helper.assertFalse(player.getInventory().contains(OrbitalCannonAbility::isRod), "no rod left");
            helper.assertTrue(ServerTrims.state(player).readyAt(CopycatAbility.ID) > helper.getLevel().getGameTime(), "the Copycat's recharge");
            CopycatAbility.remember(player, null);
            helper.succeed();
        });

        // The strike falls where the hook is reeled in, not where the player looks; nothing falls before
        // the delay; the TNT are the player's and carry the tag that lets the config keep the blocks.
        test("trim_combo_orbital_cannon", 20, helper -> {
            ServerPlayer player = readyCombo(helper, orbital());
            Vec3 spot = helper.absoluteVec(new Vec3(1.5, 1.0, 1.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, -20.0F);
            helper.assertTrue(ServerTrims.activate(player), "Canhão Orbital");
            ItemStack rod = player.getMainHandItem();
            rod.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.fishing instanceof OrbitalHook, "the hook is out");
            player.fishing.snapTo(spot.x + 1.0, spot.y + 0.6, spot.z + 1.0);
            Vec3 aim = OrbitalCannonAbility.under(player.fishing);
            helper.assertTrue(Math.abs(aim.x - spot.x - 1.0) < 1.0E-6 && Math.abs(aim.z - spot.z - 1.0) < 1.0E-6 && aim.y <= spot.y + 0.01, "the ground under the hook (" + aim + ")");
            rod.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.fishing == null, "reeled in");
            helper.assertTrue(ServerTrims.isActive(player, OrbitalCannonAbility.ID) && !OrbitalCannonAbility.isWaiting(player), "the strike is on its way");
            ServerTrims.tick(player);
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(PrimedTnt.class, player.getBoundingBox().inflate(40.0)).isEmpty(),
                    "nothing falls before the warning is over");
            ServerTrims.state(player).activeStart -= 10; // the yank is over
            ServerTrims.tick(player);
            helper.assertTrue(ServerTrims.isActive(player, OrbitalCannonAbility.ID) && !player.getInventory().contains(OrbitalCannonAbility::isRod), "the rod is gone, the strike isn't");
            ServerTrims.end(player);
            helper.assertTrue(ServerTrims.state(player).readyAt(OrbitalCannonAbility.ID) - helper.getLevel().getGameTime() >= ServerConfig.ORBITAL_CANNON.cooldownTicks.getAsInt() - 1,
                    "a long recharge");

            double radius = ServerConfig.ORBITAL_CANNON_RADIUS.get();
            ServerConfig.ORBITAL_CANNON_RADIUS.set(3.0); // the middle and one ring of 6
            try {
                java.util.List<PrimedTnt> tnt = OrbitalCannonAbility.fire(player, aim);
                helper.assertTrue(tnt.size() == 7, "one on the mark and a ring of 6 (" + tnt.size() + ")");
                int onTheRing = 0;
                for (PrimedTnt one : tnt) {
                    helper.assertTrue(one.getOwner() == player && OrbitalCannonAbility.isOrbitalTnt(one) && one.getY() > aim.y + 10.0,
                            "the player's, tagged, falling from the sky");
                    double distance = Math.hypot(one.getX() - aim.x, one.getZ() - aim.z);
                    if (Math.abs(distance - 3.0) < 1.0E-6) {
                        onTheRing++;
                        helper.assertTrue(one.getFuse() > tnt.get(0).getFuse(), "the ring goes off after the middle");
                    }
                    one.discard(); // not here
                }
                helper.assertTrue(onTheRing == 6, "a perfect circle");
            } finally {
                ServerConfig.ORBITAL_CANNON_RADIUS.set(radius);
            }
            helper.assertTrue(OrbitalCannonAbility.rings().stream().mapToInt(r -> (int) r[1]).sum() == 64, "64 TNT by default");
            helper.succeed();
        });

        // Deus do Sangue: Strength II; arrows loaded (in both hands, multishot too) become the blood
        // firework, also the one already loaded; once it ended, nothing turns.
        test("trim_combo_blood_god", 20, helper -> {
            ServerPlayer player = readyCombo(helper, new Object[][] {{TrimPatterns.SNOUT, TrimMaterials.GOLD},
                    {TrimPatterns.RIB, TrimMaterials.REDSTONE}, {TrimPatterns.RIB, TrimMaterials.REDSTONE}, {TrimPatterns.SNOUT, TrimMaterials.GOLD}});
            player.setItemInHand(InteractionHand.MAIN_HAND, loaded(new ItemStack(Items.ARROW)));
            helper.assertTrue(ServerTrims.activate(player), "Deus do Sangue");
            MobEffectInstance strength = player.getEffect(MobEffects.STRENGTH);
            helper.assertTrue(strength != null && strength.getAmplifier() == 1, "Strength II");
            ChargedProjectiles main = player.getMainHandItem().get(DataComponents.CHARGED_PROJECTILES);
            helper.assertTrue(main != null && BloodGodAbility.isArmed(main), "the arrow already loaded became the blood firework");
            Fireworks fireworks = main.itemCopies().get(0).get(DataComponents.FIREWORKS);
            helper.assertTrue(fireworks != null && fireworks.explosions().size() == 7, "with 7 explosions (5 + 2 x 7 = 19 damage)");

            player.setItemInHand(InteractionHand.OFF_HAND, loaded(new ItemStack(Items.ARROW), new ItemStack(Items.ARROW), new ItemStack(Items.FIREWORK_ROCKET)));
            ServerTrims.tick(player);
            ChargedProjectiles off = player.getOffhandItem().get(DataComponents.CHARGED_PROJECTILES);
            helper.assertTrue(off != null && off.items().size() == 3 && BloodGodAbility.isArmed(off), "multishot: all three, rockets too");

            ServerTrims.end(player);
            helper.assertFalse(player.hasEffect(MobEffects.STRENGTH), "the Strength is taken back");
            player.setItemInHand(InteractionHand.MAIN_HAND, loaded(new ItemStack(Items.ARROW)));
            ServerTrims.tick(player);
            helper.assertTrue(player.getMainHandItem().get(DataComponents.CHARGED_PROJECTILES).itemCopies().get(0).is(Items.ARROW),
                    "nothing turns once it ended");
            helper.succeed();
        });
    }

    static void registerPlayerCombos() {
        // Guarda Perfeita: a shield just raised blocks from behind, an arrow too, and gives absorption;
        // an axe's disable is lifted; a fall still hurts; without the shield up, nothing.
        test("trim_combo_perfect_guard", 20, helper -> {
            ServerPlayer player = readyCombo(helper, new Object[][] {{TrimPatterns.WARD, TrimMaterials.IRON},
                    {TrimPatterns.SENTRY, TrimMaterials.IRON}, {TrimPatterns.WARD, TrimMaterials.IRON}, {TrimPatterns.SENTRY, TrimMaterials.IRON}});
            Vec3 spot = helper.absoluteVec(new Vec3(1.5, 1.0, 1.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F); // facing south (+z)
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            helper.assertTrue(ServerTrims.activate(player), "Guarda Perfeita");
            Husk husk = husk(helper);
            husk.snapTo(spot.x, spot.y, spot.z - 1.5, 0.0F, 0.0F); // behind the player
            helper.assertFalse(parried(player, player.damageSources().mobAttack(husk)), "no shield up: no block");

            player.startUsingItem(InteractionHand.OFF_HAND);
            helper.assertFalse(player.isBlocking(), "(vanilla isn't blocking yet: the raise delay)");
            helper.assertTrue(parried(player, player.damageSources().mobAttack(husk)), "blocked from behind, at once");
            helper.assertTrue(player.getAbsorptionAmount() > 0.0F, "a blocked hit gives absorption");
            helper.assertTrue(husk.getDeltaMovement().z < 0.0, "and pushes the attacker back (" + husk.getDeltaMovement() + ")");
            Arrow arrow = new Arrow(helper.getLevel(), husk, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            helper.assertTrue(parried(player, player.damageSources().arrow(arrow, husk)), "an arrow too");
            helper.assertFalse(parried(player, player.damageSources().fall()), "a fall goes through the shield, as in vanilla");
            for (int i = 0; i < 20; i++) {
                parried(player, player.damageSources().mobAttack(husk));
            }
            helper.assertTrue(player.getAbsorptionAmount() <= 8.0F, "absorption up to 4 hearts (" + player.getAbsorptionAmount() + ")");

            ItemStack shield = player.getOffhandItem();
            player.getCooldowns().addCooldown(shield, 100);
            ServerTrims.tick(player);
            helper.assertFalse(player.getCooldowns().isOnCooldown(shield), "an axe can't disable it");

            ServerTrims.end(player);
            helper.assertTrue(player.getAbsorptionAmount() == 0.0F, "the absorption goes with it");
            helper.assertFalse(parried(player, player.damageSources().mobAttack(husk)), "nothing once it ended (vanilla delay again)");
            player.stopUsingItem();
            husk.discard();
            helper.succeed();
        });

        // Um Contra Cem (v1.3.3: a level per enemy): 2 enemies = level II; animals don't count; capped at III.
        test("trim_combo_one_vs_hundred", 20, helper -> {
            ServerPlayer player = readyCombo(helper, new Object[][] {{TrimPatterns.FLOW, TrimMaterials.AMETHYST},
                    {TrimPatterns.FLOW, TrimMaterials.AMETHYST}, {TrimPatterns.FLOW, TrimMaterials.AMETHYST}, {TrimPatterns.FLOW, TrimMaterials.AMETHYST}});
            Vec3 spot = helper.absoluteVec(new Vec3(1.5, 1.0, 1.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            helper.assertTrue(OneVsHundredAbility.level(0) == 0 && OneVsHundredAbility.level(1) == 1 && OneVsHundredAbility.level(2) == 2
                    && OneVsHundredAbility.level(9) == 3, "a level every enemy, up to III");
            double radius = ServerConfig.ONE_VS_HUNDRED_RADIUS.get();
            ServerConfig.ONE_VS_HUNDRED_RADIUS.set(3.0);
            java.util.List<net.minecraft.world.entity.Entity> crowd = new java.util.ArrayList<>();
            try {
                for (int i = 0; i < 2; i++) {
                    Husk husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 1, 1, 1);
                    husk.snapTo(spot.x + (i % 2 == 0 ? 1.2 : -1.2), spot.y, spot.z + (i < 2 ? 1.2 : -1.2), 0.0F, 0.0F);
                    crowd.add(husk);
                }
                Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, 1, 1, 1);
                pig.snapTo(spot.x, spot.y, spot.z + 2.0, 0.0F, 0.0F);
                crowd.add(pig);
                helper.assertTrue(OneVsHundredAbility.enemies(player) == 2, "2 hostile mobs, the pig doesn't count");
                helper.assertTrue(ServerTrims.activate(player), "Um Contra Cem");
                MobEffectInstance resistance = player.getEffect(MobEffects.RESISTANCE);
                MobEffectInstance strength = player.getEffect(MobEffects.STRENGTH);
                helper.assertTrue(resistance != null && resistance.getAmplifier() == 1, "Resistance II with 2 around");
                helper.assertTrue(strength != null && strength.getAmplifier() == 1, "Strength II with 2 around");
            } finally {
                ServerConfig.ONE_VS_HUNDRED_RADIUS.set(radius);
                ServerTrims.end(player);
                crowd.forEach(net.minecraft.world.entity.Entity::discard);
            }
            helper.succeed();
        });

        // Braço Direito: refused with no ally; linked to a teammate, half of the teammate's damage
        // is taken off it, and the guard dashes to it.
        test("trim_combo_right_hand", 20, helper -> {
            ServerPlayer guard = mockPlayer(helper, "bpvp-guard");
            wearCombo(helper, guard, new Object[][] {{TrimPatterns.HOST, TrimMaterials.GOLD}, {TrimPatterns.DUNE, TrimMaterials.GOLD},
                    {TrimPatterns.HOST, TrimMaterials.GOLD}, {TrimPatterns.DUNE, TrimMaterials.GOLD}});
            ServerTrims.tick(guard);
            ServerPlayer ally = mockPlayer(helper, "bpvp-ally");
            Vec3 spot = helper.absoluteVec(new Vec3(1.5, 1.0, 1.5));
            guard.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            ally.snapTo(spot.x, spot.y, spot.z + 4.0, 0.0F, 0.0F);
            helper.assertTrue(new RightHandAbility().refusal(guard) != null, "no teammate: it can't be used");
            helper.assertFalse(ServerTrims.activate(guard), "and nothing is spent");

            net.minecraft.world.scores.Scoreboard scoreboard = helper.getLevel().getScoreboard();
            net.minecraft.world.scores.PlayerTeam team = scoreboard.addPlayerTeam("bpvp_right_hand");
            try {
                scoreboard.addPlayerToTeam(guard.getScoreboardName(), team);
                scoreboard.addPlayerToTeam(ally.getScoreboardName(), team);
                helper.assertTrue(RightHandAbility.nearestAlly(guard) == ally, "the teammate is found");
                helper.assertTrue(ServerTrims.activate(guard), "Braço Direito");
                MobEffectInstance resistance = guard.getEffect(MobEffects.RESISTANCE);
                helper.assertTrue(resistance != null && resistance.getAmplifier() == 1, "Resistance II on the guard");
                Husk husk = husk(helper);
                LivingIncomingDamageEvent hit = new LivingIncomingDamageEvent(ally, new DamageContainer(ally.damageSources().mobAttack(husk), 8.0F));
                NeoForge.EVENT_BUS.post(hit);
                helper.assertTrue(Math.abs(hit.getAmount() - 4.0F) < 1.0E-3, "half of it goes to the guard (" + hit.getAmount() + ")");
                helper.assertTrue(guard.getDeltaMovement().z > 0.2, "the guard dashes to the ally (" + guard.getDeltaMovement() + ")");
                ServerTrims.end(guard);
                LivingIncomingDamageEvent after = new LivingIncomingDamageEvent(ally, new DamageContainer(ally.damageSources().mobAttack(husk), 8.0F));
                NeoForge.EVENT_BUS.post(after);
                helper.assertTrue(Math.abs(after.getAmount() - 8.0F) < 1.0E-3, "not once it ended");
                husk.discard();
            } finally {
                scoreboard.removePlayerTeam(team);
            }
            helper.succeed();
        });

        // Piada Mortal: truly invisible, 3 copies with the player's look; a hit on a copy blinds and
        // drains the attacker and the copy vanishes; the rest go at the end.
        test("trim_combo_deadly_joke", 20, helper -> {
            ServerPlayer player = readyCombo(helper, new Object[][] {{TrimPatterns.VEX, TrimMaterials.REDSTONE},
                    {TrimPatterns.WILD, TrimMaterials.GOLD}, {TrimPatterns.VEX, TrimMaterials.LAPIS}, {TrimPatterns.WILD, TrimMaterials.REDSTONE}});
            helper.assertTrue(ServerTrims.activate(player), "Piada Mortal");
            helper.assertTrue(Stealth.isHidden(player), "truly invisible");
            java.util.List<ClownDecoy> decoys = helper.getLevel().getEntitiesOfClass(ClownDecoy.class, player.getBoundingBox().inflate(4.0),
                    d -> d.owner().equals(player.getUUID()));
            helper.assertTrue(decoys.size() == 3, "3 copies (" + decoys.size() + ")");
            ClownDecoy decoy = decoys.get(0);
            helper.assertTrue(decoy.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "wearing the player's armor");
            helper.assertTrue(decoy.getProfile().partialProfile().id().equals(player.getUUID()), "with the player's skin");

            Husk husk = husk(helper);
            float before = husk.getHealth();
            decoy.hurtServer(helper.getLevel(), husk.damageSources().mobAttack(husk), 4.0F);
            helper.assertTrue(husk.hasEffect(MobEffects.BLINDNESS), "the attacker is blinded");
            helper.assertTrue(husk.getHealth() < before, "and loses health to the player");
            helper.assertTrue(decoy.isRemoved(), "the copy vanishes");

            ServerTrims.end(player);
            helper.assertFalse(Stealth.isHidden(player), "visible at the end");
            helper.assertTrue(decoys.stream().allMatch(ClownDecoy::isRemoved), "the other copies go too");
            husk.discard();
            helper.succeed();
        });
    }

    /** A crossbow loaded with {@code projectiles}. */
    private static ItemStack loaded(ItemStack... projectiles) {
        ItemStack crossbow = new ItemStack(Items.CROSSBOW);
        crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(java.util.List.of(projectiles)));
        return crossbow;
    }

    private static Object[][] timeEye() {
        return new Object[][] {{TrimPatterns.WAYFINDER, TrimMaterials.EMERALD}, {TrimPatterns.EYE, TrimMaterials.EMERALD},
                {TrimPatterns.BOLT, TrimMaterials.EMERALD}, {TrimPatterns.TIDE, TrimMaterials.EMERALD}};
    }

    /** Whether {@code source} hitting {@code player} gets cancelled (parried) by the mod. */
    private static boolean parried(ServerPlayer player, DamageSource source) {
        return NeoForge.EVENT_BUS.post(new LivingIncomingDamageEvent(player, new DamageContainer(source, 4.0F))).isCanceled();
    }

    private static Object[][] orbital() {
        return new Object[][] {{TrimPatterns.SPIRE, TrimMaterials.AMETHYST}, {TrimPatterns.SHAPER, TrimMaterials.AMETHYST},
                {TrimPatterns.RAISER, TrimMaterials.AMETHYST}, {TrimPatterns.SENTRY, TrimMaterials.AMETHYST}};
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
