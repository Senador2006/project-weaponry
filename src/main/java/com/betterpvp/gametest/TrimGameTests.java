package com.betterpvp.gametest;

import static com.betterpvp.gametest.GameTestSupport.*;

import com.betterpvp.combat.StealthData;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.trim.ClayTower;
import com.betterpvp.trim.CoastWave;
import com.betterpvp.trim.EyeAbility;
import com.betterpvp.trim.RaiserAbility;
import com.betterpvp.trim.SentryAbility;
import com.betterpvp.trim.ServerTrims;
import com.betterpvp.trim.ShaperAbility;
import com.betterpvp.trim.TrimAbilities;
import com.betterpvp.trim.TrimSets;
import com.betterpvp.trim.TrimState;
import com.betterpvp.trim.TrimTargets;
import com.betterpvp.trim.VexAbility;
import com.betterpvp.trim.BoltAbility;
import com.betterpvp.trim.FlowTornado;
import com.betterpvp.trim.SnoutAbility;
import com.betterpvp.trim.TideAbility;
import com.betterpvp.trim.SpireAbility;
import com.betterpvp.trim.WardDome;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * GameTests: Trims for the Win (v1.3.0) — the base (full set, warm-up, recharge per pattern) and
 * the tier I abilities. The base tests use the Selvagem, which only touches its own player, so
 * nothing reaches the tests running next to them; the wave and the reveal are tried with a short
 * reach for the same reason.
 */
final class TrimGameTests {
    private static final Item[] IRON = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};

    static void register() {
        // 3 Selvagem + 1 Duna is no set; the 4th Selvagem makes one.
        test("trim_full_set_required", 20, helper -> {
            ServerPlayer player = mockPlayer(helper);
            wear(helper, player, TrimPatterns.WILD, TrimMaterials.GOLD);
            player.setItemSlot(EquipmentSlot.FEET, piece(helper, Items.IRON_BOOTS, TrimPatterns.DUNE, TrimMaterials.GOLD));
            ServerTrims.tick(player);
            helper.assertTrue(TrimSets.fullSet(player) == null, "3 + 1 is no set");
            helper.assertFalse(ServerTrims.activate(player), "no ability with 3 + 1");
            player.setItemSlot(EquipmentSlot.FEET, piece(helper, Items.IRON_BOOTS, TrimPatterns.WILD, TrimMaterials.GOLD));
            ServerTrims.tick(player);
            ServerTrims.state(player).warmupEnd = 0L; // the warm-up has its own test
            helper.assertTrue(ServerTrims.activate(player), "4 Selvagem pieces: the ability");
            helper.assertTrue(ServerTrims.isActive(player, TrimPatterns.WILD), "running");
            helper.succeed();
        });

        // The material doesn't matter: gold and amethyst pieces make one set.
        test("trim_any_material", 20, helper -> {
            ServerPlayer player = mockPlayer(helper);
            wear(helper, player, TrimPatterns.WILD, TrimMaterials.GOLD);
            player.setItemSlot(EquipmentSlot.LEGS, piece(helper, Items.IRON_LEGGINGS, TrimPatterns.WILD, TrimMaterials.AMETHYST));
            player.setItemSlot(EquipmentSlot.FEET, piece(helper, Items.DIAMOND_BOOTS, TrimPatterns.WILD, TrimMaterials.AMETHYST));
            helper.assertTrue(TrimSets.fullSet(player) == TrimPatterns.WILD, "one Selvagem set (" + TrimSets.fullSet(player) + ")");
            helper.succeed();
        });

        // Completing a set mid-game: no ability right away, then after the warm-up.
        test("trim_warmup", TrimAbilities.warmupTicks() + 40, helper -> {
            ServerPlayer player = mockPlayer(helper);
            ServerTrims.tick(player); // seen without a set
            wear(helper, player, TrimPatterns.WILD, TrimMaterials.GOLD);
            helper.assertFalse(ServerTrims.activate(player), "not right after completing the set");
            helper.assertTrue(ServerTrims.state(player).warmupEnd > helper.getLevel().getGameTime(), "warming up");
            helper.startSequence()
                    .thenIdle(TrimAbilities.warmupTicks() + 1)
                    .thenExecute(() -> helper.assertTrue(ServerTrims.activate(player), "after the warm-up"))
                    .thenSucceed();
        });

        // Taking a piece off ends the running ability (and what it gave) and starts the recharge.
        test("trim_remove_piece_ends", 20, helper -> {
            ServerPlayer player = readyPlayer(helper, TrimPatterns.WILD);
            helper.assertTrue(ServerTrims.activate(player), "the Selvagem starts");
            helper.assertTrue(player.hasEffect(MobEffects.JUMP_BOOST), "Jump Boost");
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            ServerTrims.tick(player);
            TrimState state = ServerTrims.state(player);
            helper.assertFalse(state.isActive(), "ended");
            helper.assertFalse(player.hasEffect(MobEffects.JUMP_BOOST), "Jump Boost taken back");
            helper.assertFalse(player.hasEffect(MobEffects.REGENERATION), "Regeneration taken back");
            helper.assertTrue(state.readyAt(id(TrimPatterns.WILD)) > helper.getLevel().getGameTime(), "the recharge started");
            helper.succeed();
        });

        // One recharge per pattern: Selvagem, then Duna, then back to Selvagem — still recharging.
        test("trim_cooldown_per_pattern", 20, helper -> {
            ServerPlayer player = readyPlayer(helper, TrimPatterns.WILD);
            helper.assertTrue(ServerTrims.activate(player), "Selvagem");
            ServerTrims.end(player);
            swapSet(helper, player, TrimPatterns.DUNE);
            helper.assertTrue(ServerTrims.activate(player), "Duna isn't held by the Selvagem's recharge");
            ServerTrims.end(player);
            swapSet(helper, player, TrimPatterns.WILD);
            helper.assertFalse(ServerTrims.activate(player), "back to Selvagem: still recharging");
            helper.succeed();
        });

        // The recharge starts when the ability ends, not when it starts.
        test("trim_cooldown_starts_at_end", 20, helper -> {
            ServerPlayer player = readyPlayer(helper, TrimPatterns.WILD);
            String wild = id(TrimPatterns.WILD);
            helper.assertTrue(ServerTrims.activate(player), "Selvagem");
            TrimState state = ServerTrims.state(player);
            helper.assertTrue(state.readyAt(wild) == 0L, "no recharge while it runs");
            long now = helper.getLevel().getGameTime();
            state.activeEnd = now; // time's up
            ServerTrims.tick(player);
            helper.assertFalse(state.isActive(), "ended");
            int cooldown = ServerConfig.WILD.cooldownTicks.getAsInt();
            helper.assertTrue(state.readyAt(wild) == now + cooldown, "recharge from the end (" + (state.readyAt(wild) - now) + ")");
            helper.succeed();
        });

        // The general switch and the trim's own switch.
        test("trim_disabled", 20, helper -> {
            ServerPlayer player = readyPlayer(helper, TrimPatterns.WILD);
            // switched off and back on in the same tick: the other tests running now never see it off
            ServerConfig.TRIMS_ENABLED.set(false);
            try {
                helper.assertFalse(ServerTrims.activate(player), "all trims off");
            } finally {
                ServerConfig.TRIMS_ENABLED.set(true);
            }
            ServerConfig.WILD.enabled.set(false);
            try {
                helper.assertFalse(ServerTrims.activate(player), "the Selvagem off");
            } finally {
                ServerConfig.WILD.enabled.set(true);
            }
            helper.assertTrue(ServerTrims.activate(player), "both on");
            helper.succeed();
        });

        // Selvagem: Jump Boost II and Regeneration I for its duration.
        test("wild_buffs", 20, helper -> {
            ServerPlayer player = readyPlayer(helper, TrimPatterns.WILD);
            helper.assertTrue(ServerTrims.activate(player), "Selvagem");
            MobEffectInstance jump = player.getEffect(MobEffects.JUMP_BOOST);
            MobEffectInstance regen = player.getEffect(MobEffects.REGENERATION);
            helper.assertTrue(jump != null && jump.getAmplifier() == 1, "Jump Boost II");
            helper.assertTrue(regen != null && regen.getAmplifier() == 0, "Regeneration I");
            helper.assertTrue(jump.getDuration() == ServerConfig.WILD_DURATION.getAsInt(), "for the whole ability");
            helper.succeed();
        });

        // Costa: the pig in front gets Slowness III, then II, then I; the one to the side, the one
        // behind the wall and the player itself get nothing; a boss is pushed but not slowed.
        tickingTest("coast_wave_slows", 200, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = mockPlayer(helper);
            Vec3 spot = helper.absoluteVec(new Vec3(2.5, 1.0, 0.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F); // looking +Z
            Pig front = helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 4);
            Pig side = helper.spawnWithNoFreeWill(EntityTypes.PIG, 8, 1, 4);
            Pig behindWall = helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 9);
            var ravager = helper.spawnWithNoFreeWill(EntityTypes.RAVAGER, 5, 1, 4);
            BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, -2, 7)), helper.absolutePos(new BlockPos(5, 2, 7)))
                    .forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
            CoastWave.launch(level, player, spot.add(0.0, 0.0, 1.0), new Vec3(0.0, 0.0, 1.0), 11.0);
            long[] hitAt = {0L};
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(slowness(front) == 2, "the wave reaches the pig in front"))
                    .thenExecute(() -> {
                        hitAt[0] = helper.getTick();
                        helper.assertFalse(player.hasEffect(MobEffects.SLOWNESS), "not the player");
                    })
                    .thenWaitUntil(() -> helper.assertTrue(
                            level.getEntitiesOfClass(CoastWave.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(20.0)).isEmpty(),
                            "the wave breaks"))
                    .thenExecute(() -> {
                        helper.assertTrue(slowness(side) < 0, "not the pig to the side");
                        helper.assertTrue(slowness(behindWall) < 0, "not the pig behind the wall (pig " + helper.relativeVec(behindWall.position())
                                + ", front " + helper.relativeVec(front.position()) + ", player " + helper.relativeVec(player.position())
                                + ", wall block " + level.getBlockState(helper.absolutePos(new BlockPos(2, 1, 7))) + ")");
                        helper.assertTrue(slowness(ravager) < 0, "a boss isn't slowed");
                    })
                    .thenWaitUntil(() -> helper.assertTrue(helper.getTick() >= hitAt[0] + 45, "waiting"))
                    .thenExecute(() -> helper.assertTrue(slowness(front) == 1, "Slowness II after a third (" + slowness(front) + ")"))
                    .thenWaitUntil(() -> helper.assertTrue(helper.getTick() >= hitAt[0] + 80, "waiting"))
                    .thenExecute(() -> helper.assertTrue(slowness(front) == 0, "Slowness I after two thirds (" + slowness(front) + ")"))
                    .thenExecute(() -> BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, -2, 7)), helper.absolutePos(new BlockPos(5, 2, 7)))
                            .forEach(pos -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState())))
                    .thenSucceed();
        });

        // Sentinela: the invisible husk and the stealthed player glow and are seen; the player's own
        // wolf isn't touched; the caster's arrows deal +20% to the marked. (Mock players all share
        // one name, so a scoreboard team would hold every one of them: the wolf stands for the ally.)
        test("sentry_reveals", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = mockPlayer(helper);
            Vec3 spot = helper.absoluteVec(new Vec3(3.5, 1.0, 3.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            // everything right next to the player and a short reveal: the tests next door stay out of it
            Husk husk = husk(helper);
            husk.snapTo(spot.x - 1.5, spot.y, spot.z, 0.0F, 0.0F);
            husk.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 600));
            ServerPlayer ninja = stealthed(helper);
            ninja.snapTo(spot.x + 1.5, spot.y, spot.z, 0.0F, 0.0F);
            var wolf = helper.spawnWithNoFreeWill(EntityTypes.WOLF, 3, 1, 3);
            wolf.snapTo(spot.x, spot.y, spot.z + 1.5, 0.0F, 0.0F);
            wolf.tame(player);
            wolf.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 600));
            int revealed = SentryAbility.reveal(player, 2.5);
            helper.assertTrue(husk.hasEffect(MobEffects.GLOWING) && !husk.hasEffect(MobEffects.INVISIBILITY), "the husk glows and is seen");
            helper.assertTrue(ninja.hasEffect(MobEffects.GLOWING), "the ninja glows");
            helper.assertFalse(stealth(ninja).is(StealthData.Phase.ACTIVE), "the ninja's Stealth ends");
            helper.assertTrue(wolf.hasEffect(MobEffects.INVISIBILITY) && !wolf.hasEffect(MobEffects.GLOWING), "the player's wolf isn't touched");
            helper.assertTrue(revealed >= 2, "both revealed (" + revealed + ")");
            Arrow arrow = new Arrow(level, player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            LivingIncomingDamageEvent event = new LivingIncomingDamageEvent(husk,
                    new DamageContainer(player.damageSources().arrow(arrow, player), 10.0F));
            NeoForge.EVENT_BUS.post(event);
            helper.assertTrue(Math.abs(event.getAmount() - 12.0F) < 1.0E-3, "+20% from the caster's arrow (" + event.getAmount() + ")");
            helper.succeed();
        });

        // Duna: an enemy arrow coming in loses 70% of its speed, the player's own doesn't; the husk
        // inside gets Slowness II and the damage.
        test("dune_slows_projectiles", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = readyPlayer(helper, TrimPatterns.DUNE);
            // in the test's own spot: mock players start at the world spawn, next to the other tests' ones
            Vec3 spot = helper.absoluteVec(new Vec3(2.5, 1.0, 2.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            Husk husk = husk(helper);
            Vec3 at = player.position().add(0.0, 1.0, 2.0);
            Arrow enemy = new Arrow(level, husk, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            enemy.setPos(at);
            enemy.setDeltaMovement(0.0, 0.0, -2.0);
            Arrow own = new Arrow(level, player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            own.setPos(at.add(1.0, 0.0, 0.0));
            own.setDeltaMovement(0.0, 0.0, 2.0);
            level.addFreshEntity(enemy);
            level.addFreshEntity(own);
            husk.setPos(player.position().add(0.0, 0.0, 2.5));
            float health = husk.getHealth();
            helper.assertTrue(ServerTrims.activate(player), "Duna");
            ServerTrims.tick(player); // its first tick: age 0
            helper.assertTrue(Math.abs(enemy.getDeltaMovement().length() - 0.6) < 1.0E-3, "the enemy arrow slows to 30% ("
                    + enemy.getDeltaMovement().length() + ")");
            helper.assertTrue(Math.abs(own.getDeltaMovement().length() - 2.0) < 1.0E-3, "the player's own arrow doesn't");
            helper.assertTrue(slowness(husk) == 1, "Slowness II inside (" + slowness(husk) + ")");
            helper.assertTrue(husk.getHealth() < health, "the sand hurts");
            enemy.discard();
            own.discard();
            helper.succeed();
        });

        // ---------------------------------------------------------------- tier II

        // Olho: the player slows to Slowness VI; the laser finds the husk in front, hits it for
        // 1 and takes 6 durability from each armor piece; a block in between stops it.
        test("eye_laser_wears_armor", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = readyPlayer(helper, TrimPatterns.EYE);
            Vec3 spot = helper.absoluteVec(new Vec3(2.5, 1.0, 0.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F); // looking +Z
            helper.assertTrue(ServerTrims.activate(player), "Olho");
            helper.assertTrue(slowness(player) == ServerConfig.EYE_SLOWNESS_LEVEL.getAsInt() - 1, "Slowness VI (" + slowness(player) + ")");
            Husk husk = husk(helper);
            husk.snapTo(spot.x, spot.y, spot.z + 4.0, 180.0F, 0.0F);
            for (int i = 0; i < TrimSets.ARMOR.length; i++) {
                husk.setItemSlot(TrimSets.ARMOR[i], new ItemStack(IRON[i]));
            }
            helper.assertTrue(EyeAbility.trace(player).target() == husk, "the laser finds the husk");
            float health = husk.getHealth();
            EyeAbility.hit(player, husk);
            int wear = ServerConfig.EYE_DURABILITY_PER_HIT.getAsInt();
            for (EquipmentSlot slot : TrimSets.ARMOR) {
                helper.assertTrue(husk.getItemBySlot(slot).getDamageValue() == wear, slot + " worn by " + wear
                        + " (" + husk.getItemBySlot(slot).getDamageValue() + ")");
            }
            helper.assertTrue(husk.getHealth() < health, "the laser hurts");
            BlockPos wall = helper.absolutePos(new BlockPos(2, 2, 2));
            level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            try {
                helper.assertTrue(EyeAbility.trace(player).target() == null, "a block stops the laser");
            } finally {
                level.setBlockAndUpdate(wall, Blocks.AIR.defaultBlockState());
            }
            ServerTrims.end(player);
            helper.assertTrue(slowness(player) < 0, "the Slowness is taken back");
            helper.succeed();
        });

        // Anfitrião: Regeneration III for its duration, taken back if it ends early.
        test("host_regenerates", 20, helper -> {
            ServerPlayer player = readyPlayer(helper, TrimPatterns.HOST);
            helper.assertTrue(ServerTrims.activate(player), "Anfitrião");
            MobEffectInstance regen = player.getEffect(MobEffects.REGENERATION);
            helper.assertTrue(regen != null && regen.getAmplifier() == ServerConfig.HOST_REGEN_LEVEL.getAsInt() - 1, "Regeneration III");
            helper.assertTrue(regen.getDuration() == ServerConfig.HOST_REGEN_TICKS.getAsInt(), "for the whole ability");
            ServerTrims.end(player);
            helper.assertFalse(player.hasEffect(MobEffects.REGENERATION), "taken back");
            helper.succeed();
        });

        // Explorador: a wall right in front spends nothing; two teleports stop short of the wall,
        // the third is refused (both charges recharging).
        test("wayfinder_teleports", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = readyPlayer(helper, TrimPatterns.WAYFINDER);
            String wayfinder = id(TrimPatterns.WAYFINDER);
            TrimState state = ServerTrims.state(player);
            BlockPos from = helper.absolutePos(new BlockPos(0, -2, 6));
            BlockPos to = helper.absolutePos(new BlockPos(4, 4, 6));
            BlockPos.betweenClosed(from, to).forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
            try {
                Vec3 start = helper.absoluteVec(new Vec3(2.5, 1.0, 0.5));
                Vec3 atWall = helper.absoluteVec(new Vec3(2.5, 1.0, 5.6));
                player.snapTo(atWall.x, atWall.y, atWall.z, 0.0F, 0.0F); // looking +Z, at the wall
                helper.assertFalse(ServerTrims.activate(player), "nowhere to go");
                long now = level.getGameTime();
                helper.assertTrue(state.readyCharges(wayfinder, 2, now) == 2, "no charge spent");
                for (int i = 1; i <= 2; i++) {
                    player.snapTo(start.x, start.y, start.z, 0.0F, 0.0F);
                    helper.assertTrue(ServerTrims.activate(player), "teleport " + i);
                    double z = helper.relativeVec(player.position()).z;
                    helper.assertTrue(z > 4.5 && z < 6.0 - 0.3, "teleport " + i + " stops short of the wall (z " + z + ")");
                    helper.assertTrue(state.readyCharges(wayfinder, 2, now) == 2 - i, (2 - i) + " charge(s) left");
                }
                player.snapTo(start.x, start.y, start.z, 0.0F, 0.0F);
                helper.assertFalse(ServerTrims.activate(player), "no charges left");
                helper.assertTrue(state.soonest(wayfinder, 2).readyAt() > now, "recharging");
            } finally {
                BlockPos.betweenClosed(from, to).forEach(pos -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
            }
            helper.succeed();
        });

        // Ascendente: thrown up to reach ~10 blocks, Slow Falling; the husk next to it is thrown
        // away, the one farther off isn't touched.
        test("raiser_launches", 20, helper -> {
            ServerPlayer player = readyPlayer(helper, TrimPatterns.RAISER);
            Vec3 spot = helper.absoluteVec(new Vec3(2.5, 1.0, 2.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            Husk near = husk(helper);
            near.snapTo(spot.x + 1.5, spot.y, spot.z, 0.0F, 0.0F);
            near.setDeltaMovement(Vec3.ZERO);
            Husk far = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 7, 1, 2);
            far.snapTo(spot.x + 5.0, spot.y, spot.z, 0.0F, 0.0F);
            far.setDeltaMovement(Vec3.ZERO);
            helper.assertTrue(ServerTrims.activate(player), "Ascendente");
            double speed = RaiserAbility.launchSpeed(ServerConfig.RAISER_HEIGHT.get());
            helper.assertTrue(speed > 1.0 && Math.abs(player.getDeltaMovement().y - speed) < 1.0E-6, "thrown up (" + player.getDeltaMovement() + ")");
            helper.assertTrue(player.hasEffect(MobEffects.SLOW_FALLING), "Slow Falling");
            helper.assertTrue(near.getDeltaMovement().x > 0.5 && near.getDeltaMovement().y > 0.2, "the near husk is thrown away ("
                    + near.getDeltaMovement() + ")");
            helper.assertTrue(far.getDeltaMovement().horizontalDistanceSqr() < 1.0E-6, "the far one isn't");
            helper.succeed();
        });

        // Vex: 4 allied vexes that won't target their summoner, hit an enemy player for half and
        // never the summoner, each once per second; they go when the ability ends, and all dead
        // ends it early.
        test("vex_summons", 20, helper -> {
            ServerPlayer player = readyPlayer(helper, TrimPatterns.VEX);
            Vec3 spot = helper.absoluteVec(new Vec3(2.5, 1.0, 2.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            helper.assertTrue(ServerTrims.activate(player), "Vex");
            java.util.List<Vex> vexes = vexes(helper, player);
            helper.assertTrue(vexes.size() == ServerConfig.VEX_COUNT.getAsInt(), "6 vexes (" + vexes.size() + ")");
            Vex vex = vexes.get(0);
            helper.assertTrue(VexAbility.isSummonedBy(vex, player) && vex.entityTags().contains(VexAbility.TAG), "summoned by the player");
            vex.setTarget(player);
            helper.assertTrue(vex.getTarget() != player, "never its summoner");
            ServerPlayer enemy = mockPlayer(helper);
            enemy.snapTo(spot.x + 2.0, spot.y, spot.z, 0.0F, 0.0F);
            LivingIncomingDamageEvent onEnemy = new LivingIncomingDamageEvent(enemy, new DamageContainer(vex.damageSources().mobAttack(vex), 4.0F));
            NeoForge.EVENT_BUS.post(onEnemy);
            helper.assertTrue(Math.abs(onEnemy.getAmount() - 2.0F) < 1.0E-3, "half damage to a player (" + onEnemy.getAmount() + ")");
            LivingIncomingDamageEvent again = new LivingIncomingDamageEvent(enemy, new DamageContainer(vex.damageSources().mobAttack(vex), 4.0F));
            NeoForge.EVENT_BUS.post(again);
            helper.assertTrue(again.isCanceled(), "the same vex waits a second before hitting again");
            Vex second = vexes.get(1);
            LivingIncomingDamageEvent fromSecond = new LivingIncomingDamageEvent(enemy,
                    new DamageContainer(second.damageSources().mobAttack(second), 4.0F));
            NeoForge.EVENT_BUS.post(fromSecond);
            helper.assertFalse(fromSecond.isCanceled(), "another vex isn't held by it");
            LivingIncomingDamageEvent onSummoner = new LivingIncomingDamageEvent(player, new DamageContainer(vex.damageSources().mobAttack(vex), 4.0F));
            NeoForge.EVENT_BUS.post(onSummoner);
            helper.assertTrue(onSummoner.isCanceled(), "never hurts its summoner");
            helper.assertFalse(TrimTargets.isEnemy(player, vex), "not an enemy of the summoner");
            ServerTrims.end(player);
            helper.assertTrue(vexes.stream().allMatch(Vex::isRemoved), "gone when it ends");

            // a second summoner whose vexes all die: the ability ends at its next check
            ServerPlayer other = readyPlayer(helper, TrimPatterns.VEX);
            other.snapTo(spot.x + 3.0, spot.y, spot.z + 3.0, 0.0F, 0.0F);
            helper.assertTrue(ServerTrims.activate(other), "Vex again");
            vexes(helper, other).forEach(Vex::discard);
            ServerTrims.tick(other);
            TrimState state = ServerTrims.state(other);
            helper.assertFalse(state.isActive(), "all vexes dead: it ends");
            helper.assertTrue(state.readyAt(id(TrimPatterns.VEX)) > helper.getLevel().getGameTime(), "the recharge started");
            helper.succeed();
        });

        // Moldador: no room → nothing and no recharge; the tower rises to 4 blocks, the merlons
        // stop an enemy arrow (not the owner's), the owner can't hurt it, 40 damage breaks it,
        // the owner floats down and the ability ends with it.
        test("shaper_tower", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = readyPlayer(helper, TrimPatterns.SHAPER);
            String shaper = id(TrimPatterns.SHAPER);
            BlockPos floorFrom = helper.absolutePos(new BlockPos(4, 0, 4));
            BlockPos floorTo = helper.absolutePos(new BlockPos(6, 0, 6));
            BlockPos ceiling = helper.absolutePos(new BlockPos(5, 4, 5));
            BlockPos.betweenClosed(floorFrom, floorTo).forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
            try {
                Vec3 spot = helper.absoluteVec(new Vec3(5.5, 1.0, 5.5));
                player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
                level.setBlockAndUpdate(ceiling, Blocks.STONE.defaultBlockState());
                helper.assertFalse(ServerTrims.activate(player), "a block above: no room");
                helper.assertTrue(ServerTrims.state(player).readyAt(shaper) == 0L, "no recharge spent");
                level.setBlockAndUpdate(ceiling, Blocks.AIR.defaultBlockState());

                BlockPos ground = ShaperAbility.groundUnder(player);
                helper.assertTrue(ground != null, "ground under the player (" + helper.relativeVec(player.position()) + ")");
                helper.assertTrue(ShaperAbility.hasRoom(level, ground.above(), ServerConfig.SHAPER_TOWER_HEIGHT.getAsInt() + 2),
                        "room above " + helper.relativePos(ground) + ": " + blocking(level, ground.above(), ServerConfig.SHAPER_TOWER_HEIGHT.getAsInt() + 2));
                helper.assertTrue(ServerTrims.activate(player), "Moldador");
                TrimState state = ServerTrims.state(player);
                helper.assertTrue(level.getEntity(state.linked) instanceof ClayTower, "the tower");
                ClayTower tower = (ClayTower) level.getEntity(state.linked);
                helper.assertTrue(tower.isOwnedBy(player), "the player's");
                helper.assertTrue(player.getDeltaMovement().y > 0.5, "the player is carried up");
                // ticked by hand, as the level does it (it counts the tick, then calls tick())
                for (int i = 0; i < ClayTower.RISE_TICKS; i++) {
                    tower.tickCount++;
                    tower.tick();
                }
                double top = spot.y + ServerConfig.SHAPER_TOWER_HEIGHT.getAsInt();
                helper.assertTrue(Math.abs(tower.getBoundingBox().maxY - top) < 1.0E-3, "risen to 4 blocks (" + tower.getBoundingBox() + ")");

                Husk husk = husk(helper);
                husk.snapTo(spot.x + 6.0, spot.y, spot.z, 0.0F, 0.0F);
                Arrow enemy = new Arrow(level, husk, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
                enemy.setPos(tower.getX() + 2.0, top - 0.5, tower.getZ());
                enemy.setDeltaMovement(-1.0, 1.0, 0.0);
                Arrow own = new Arrow(level, player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
                own.setPos(tower.getX() - 2.0, top - 0.5, tower.getZ());
                own.setDeltaMovement(1.0, 1.0, 0.0);
                level.addFreshEntity(enemy);
                level.addFreshEntity(own);
                tower.tickCount++;
                tower.tick();
                helper.assertTrue(enemy.isRemoved(), "the merlons stop the enemy arrow");
                helper.assertFalse(own.isRemoved(), "not the owner's");
                own.discard();

                float health = (float) ServerConfig.SHAPER_TOWER_HEALTH.get().doubleValue();
                tower.hurtServer(level, husk.damageSources().mobAttack(husk), health - 1.0F);
                helper.assertFalse(tower.isRemoved(), "still standing at 1");
                helper.assertFalse(tower.hurtServer(level, player.damageSources().playerAttack(player), 100.0F), "the owner can't hurt it");
                helper.assertFalse(tower.isRemoved(), "still standing");
                tower.hurtServer(level, husk.damageSources().mobAttack(husk), 1.0F);
                helper.assertTrue(tower.isRemoved(), "broken at " + health);
                helper.assertTrue(player.hasEffect(MobEffects.SLOW_FALLING), "the owner floats down");
                ServerTrims.tick(player);
                helper.assertFalse(state.isActive(), "the ability ends with the tower");
                helper.assertTrue(state.readyAt(shaper) > level.getGameTime(), "the recharge started");
            } finally {
                level.setBlockAndUpdate(ceiling, Blocks.AIR.defaultBlockState());
                BlockPos.betweenClosed(floorFrom, floorTo).forEach(pos -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
            }
            helper.succeed();
        });
        // ---------------------------------------------------------------- tier III

        // Maré: Speed II on land, Dolphin's Grace in water (swapped), taken back when it ends; the
        // rain starts only from a clear sky (tried and undone in the same tick: the weather is the
        // whole server's, and the other tests must never see it).
        test("tide_rain_and_speed", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = readyPlayer(helper, TrimPatterns.TIDE);
            Vec3 spot = helper.absoluteVec(new Vec3(2.5, 1.0, 2.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            ServerConfig.TIDE_CHANGE_WEATHER.set(false);
            try {
                helper.assertTrue(ServerTrims.activate(player), "Maré");
            } finally {
                ServerConfig.TIDE_CHANGE_WEATHER.set(true);
            }
            MobEffectInstance speed = player.getEffect(MobEffects.SPEED);
            helper.assertTrue(speed != null && speed.getAmplifier() == ServerConfig.TIDE_SPEED_LEVEL.getAsInt() - 1, "Speed II on land");
            BlockPos feet = BlockPos.containing(spot);
            level.setBlockAndUpdate(feet, Blocks.WATER.defaultBlockState());
            try {
                player.baseTick(); // notices the water
                helper.assertTrue(player.isInWater(), "in the water");
                ServerTrims.tick(player);
                helper.assertTrue(player.hasEffect(MobEffects.DOLPHINS_GRACE), "Dolphin's Grace in water");
                helper.assertFalse(player.hasEffect(MobEffects.SPEED), "no Speed in water");
            } finally {
                level.setBlockAndUpdate(feet, Blocks.AIR.defaultBlockState());
            }
            player.baseTick();
            ServerTrims.tick(player);
            helper.assertTrue(player.hasEffect(MobEffects.SPEED) && !player.hasEffect(MobEffects.DOLPHINS_GRACE), "back on land: Speed");
            ServerTrims.end(player);
            helper.assertFalse(player.hasEffect(MobEffects.SPEED), "taken back at the end");

            var server = level.getServer();
            var weather = level.getWeatherData();
            int clear = weather.getClearWeatherTime();
            int rain = weather.getRainTime();
            int thunder = weather.getThunderTime();
            boolean raining = weather.isRaining();
            boolean thundering = weather.isThundering();
            try {
                server.setWeatherParameters(6000, 0, false, false);
                helper.assertTrue(TideAbility.startRain(level, 800), "a clear sky: it rains");
                helper.assertTrue(weather.isRaining() && weather.getRainTime() == 800, "raining for 40 s (" + weather.getRainTime() + ")");
                helper.assertFalse(TideAbility.startRain(level, 800), "already raining: left alone");
                helper.assertTrue(weather.getRainTime() == 800, "the rain isn't stretched");
            } finally {
                weather.setClearWeatherTime(clear);
                weather.setRainTime(rain);
                weather.setThunderTime(thunder);
                weather.setRaining(raining);
                weather.setThundering(thundering);
            }
            helper.succeed();
        });

        // Focinho: the charge speed, the husk in the way hit once (damage + thrown up and ahead),
        // half the damage taken and no knockback while charging.
        test("snout_charge", 20, helper -> {
            ServerPlayer player = readyPlayer(helper, TrimPatterns.SNOUT);
            Vec3 spot = helper.absoluteVec(new Vec3(2.5, 1.0, 0.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F); // looking +Z
            Husk husk = husk(helper);
            husk.snapTo(spot.x, spot.y, spot.z + 1.5, 0.0F, 0.0F);
            husk.setDeltaMovement(Vec3.ZERO);
            float health = husk.getHealth();
            helper.assertTrue(ServerTrims.activate(player), "Focinho");
            ServerTrims.tick(player);
            Vec3 motion = player.getDeltaMovement();
            helper.assertTrue(Math.abs(motion.z - SnoutAbility.speed()) < 1.0E-3 && Math.abs(motion.x) < 1.0E-3, "charging +Z (" + motion + ")");
            double damage = ServerConfig.SNOUT_DAMAGE.get();
            // a husk has 2 points of natural armor: a little less than the full damage
            helper.assertTrue(health - husk.getHealth() > damage * 0.9, "the husk takes ~" + damage + " ("
                    + (health - husk.getHealth()) + ")");
            helper.assertTrue(husk.getDeltaMovement().z > 0.5 && husk.getDeltaMovement().y > 0.3, "thrown up and ahead (" + husk.getDeltaMovement() + ")");
            float after = husk.getHealth();
            ServerTrims.tick(player);
            helper.assertTrue(husk.getHealth() == after, "hit only once");
            LivingIncomingDamageEvent hurt = new LivingIncomingDamageEvent(player, new DamageContainer(husk.damageSources().mobAttack(husk), 10.0F));
            NeoForge.EVENT_BUS.post(hurt);
            helper.assertTrue(Math.abs(hurt.getAmount() - 5.0F) < 1.0E-3, "half the damage while charging (" + hurt.getAmount() + ")");
            Vec3 before = player.getDeltaMovement();
            player.knockback(1.0, 0.0, 1.0, husk.damageSources().mobAttack(husk), 2.0F);
            helper.assertTrue(player.getDeltaMovement().equals(before), "no knockback while charging");
            ServerTrims.end(player);
            helper.succeed();
        });

        // Costela: a melee hit withers the pig (Wither II, 4 s), an arrow doesn't; the player takes
        // no fire damage and gets no Wither.
        test("rib_withers", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = readyPlayer(helper, TrimPatterns.RIB);
            helper.assertTrue(ServerTrims.activate(player), "Costela");
            Pig hit = helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 2);
            Pig shot = helper.spawnWithNoFreeWill(EntityTypes.PIG, 4, 1, 2);
            NeoForge.EVENT_BUS.post(new LivingIncomingDamageEvent(hit, new DamageContainer(player.damageSources().playerAttack(player), 2.0F)));
            MobEffectInstance wither = hit.getEffect(MobEffects.WITHER);
            helper.assertTrue(wither != null && wither.getAmplifier() == ServerConfig.RIB_WITHER_LEVEL.getAsInt() - 1
                    && wither.getDuration() == ServerConfig.RIB_WITHER_TICKS.getAsInt(), "Wither II for 4 s on a melee hit");
            Arrow arrow = new Arrow(level, player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            NeoForge.EVENT_BUS.post(new LivingIncomingDamageEvent(shot, new DamageContainer(player.damageSources().arrow(arrow, player), 2.0F)));
            helper.assertFalse(shot.hasEffect(MobEffects.WITHER), "not with an arrow");
            LivingIncomingDamageEvent fire = new LivingIncomingDamageEvent(player, new DamageContainer(player.damageSources().inFire(), 2.0F));
            NeoForge.EVENT_BUS.post(fire);
            helper.assertTrue(fire.isCanceled(), "no fire damage");
            helper.assertFalse(player.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1)), "no Wither on the player");
            ServerTrims.end(player);
            helper.assertTrue(player.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1)), "Wither again after it ends");
            player.removeEffect(MobEffects.WITHER);
            helper.succeed();
        });

        // Parafuso: aimed at the first pig, it jumps along the line to 4 of the 5 (short jumps for
        // the test, switched in the same tick); the wet pig takes double; aimed at the sky, nothing
        // and no recharge.
        test("bolt_chains", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = readyPlayer(helper, TrimPatterns.BOLT);
            String bolt = id(TrimPatterns.BOLT);
            Vec3 spot = helper.absoluteVec(new Vec3(2.5, 1.0, 0.5));
            Pig[] pigs = {
                    helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 2),
                    helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 4),
                    helper.spawnWithNoFreeWill(EntityTypes.PIG, 4, 1, 4),
                    helper.spawnWithNoFreeWill(EntityTypes.PIG, 4, 1, 5),
                    helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 6)};
            // all inside this test's own cell of the grid (x < 5, z < 7): past it, the barrier case
            // around the next test cuts the line of sight, depending on where the test lands
            double[][] at = {{2.5, 2.5}, {2.5, 4.0}, {4.0, 4.0}, {4.0, 5.5}, {2.5, 6.5}};
            for (int i = 0; i < pigs.length; i++) {
                Vec3 pos = helper.absoluteVec(new Vec3(at[i][0], 1.0, at[i][1]));
                pigs[i].snapTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
            }
            BlockPos water = BlockPos.containing(pigs[1].position());
            level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
            double jump = ServerConfig.BOLT_JUMP.get();
            double range = ServerConfig.BOLT_RANGE.get();
            ServerConfig.BOLT_JUMP.set(1.6);
            ServerConfig.BOLT_RANGE.set(5.0);
            try {
                pigs[1].baseTick(); // notices the water
                helper.assertTrue(pigs[1].isInWater(), "the second pig is wet");
                player.snapTo(spot.x, spot.y, spot.z, 0.0F, -90.0F); // at the sky
                helper.assertFalse(ServerTrims.activate(player), "nothing in the aim");
                helper.assertTrue(ServerTrims.state(player).readyAt(bolt) == 0L, "no recharge spent");
                player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F); // +Z, at the first pig
                float[] health = new float[pigs.length];
                for (int i = 0; i < pigs.length; i++) {
                    health[i] = pigs[i].getHealth();
                }
                java.util.List<LivingEntity> chain = BoltAbility.chain(player);
                helper.assertTrue(chain.equals(java.util.List.of(pigs[0], pigs[1], pigs[2], pigs[3])), "along the line, 4 of them (" + chain.size() + ")");
                helper.assertTrue(ServerTrims.activate(player), "Parafuso");
                double damage = ServerConfig.BOLT_DAMAGE.get();
                double wet = damage * ServerConfig.BOLT_WET_MULTIPLIER.get();
                helper.assertTrue(Math.abs(health[0] - pigs[0].getHealth() - damage) < 1.0E-3, "the first takes " + damage);
                helper.assertTrue(Math.abs(health[1] - pigs[1].getHealth() - wet) < 1.0E-3 || pigs[1].isDeadOrDying(), "the wet one takes " + wet
                        + " (" + (health[1] - pigs[1].getHealth()) + ")");
                helper.assertTrue(pigs[3].getHealth() < health[3], "the fourth is hit");
                helper.assertTrue(pigs[4].getHealth() == health[4], "the fifth isn't");
            } finally {
                ServerConfig.BOLT_JUMP.set(jump);
                ServerConfig.BOLT_RANGE.set(range);
                level.setBlockAndUpdate(water, Blocks.AIR.defaultBlockState());
            }
            helper.succeed();
        });

        // Fluxo: the pig inside is pulled to the middle, lifted and hurt, the one outside isn't;
        // an enemy arrow coming in is thrown back out, the owner's isn't; the ability's tornado
        // goes when it ends.
        test("flow_tornado", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = readyPlayer(helper, TrimPatterns.FLOW);
            Vec3 center = helper.absoluteVec(new Vec3(5.5, 1.0, 5.5));
            player.snapTo(center.x - 5.0, center.y, center.z, 0.0F, 0.0F);
            FlowTornado tornado = FlowTornado.spawn(level, player, center, 3.0, 100);
            try {
                Pig inside = helper.spawnWithNoFreeWill(EntityTypes.PIG, 7, 1, 5);
                inside.snapTo(center.x + 1.5, center.y, center.z, 0.0F, 0.0F);
                inside.setDeltaMovement(Vec3.ZERO);
                Pig outside = helper.spawnWithNoFreeWill(EntityTypes.PIG, 9, 1, 5);
                outside.snapTo(center.x + 4.0, center.y, center.z, 0.0F, 0.0F);
                outside.setDeltaMovement(Vec3.ZERO);
                float health = inside.getHealth();
                tornado.pull(level, player, true);
                helper.assertTrue(inside.getDeltaMovement().x < -0.05 && inside.getDeltaMovement().y >= 0.15, "pulled in and lifted ("
                        + inside.getDeltaMovement() + ")");
                helper.assertTrue(inside.getHealth() < health, "hurt");
                helper.assertTrue(outside.getDeltaMovement().lengthSqr() < 1.0E-6, "the one outside isn't pulled");

                Husk husk = husk(helper);
                husk.snapTo(center.x + 6.0, center.y, center.z + 2.0, 0.0F, 0.0F);
                Arrow enemy = new Arrow(level, husk, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
                enemy.setPos(center.x + 3.5, center.y + 1.0, center.z);
                enemy.setDeltaMovement(-1.5, 0.0, 0.0);
                Arrow own = new Arrow(level, player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
                own.setPos(center.x - 3.5, center.y + 1.0, center.z);
                own.setDeltaMovement(1.5, 0.0, 0.0);
                level.addFreshEntity(enemy);
                level.addFreshEntity(own);
                tornado.deflect(level);
                helper.assertTrue(enemy.getDeltaMovement().x > 0.5, "the enemy arrow is thrown back out (" + enemy.getDeltaMovement() + ")");
                helper.assertTrue(own.getDeltaMovement().x > 1.4, "the owner's goes through");
                enemy.discard();
                own.discard();
            } finally {
                tornado.discard();
            }
            // Aimed at the floor nearby: far ahead may be a chunk the test server hasn't loaded.
            player.snapTo(center.x - 5.0, center.y, center.z, 0.0F, 60.0F);
            helper.assertTrue(ServerTrims.activate(player), "Fluxo");
            TrimState state = ServerTrims.state(player);
            helper.assertTrue(level.getEntity(state.linked) instanceof FlowTornado, "its tornado");
            FlowTornado own = (FlowTornado) level.getEntity(state.linked);
            ServerTrims.end(player);
            helper.assertTrue(own.isRemoved(), "gone when it ends");
            helper.succeed();
        });
        // ---------------------------------------------------------------- tier IV

        // Proteção: the owner inside has Resistance III; the husk inside is pushed out and slowed;
        // an enemy arrow coming in stops on the dome and wears it, the owner's going out doesn't;
        // worn to nothing, it falls, the Resistance goes and the ability ends with its recharge.
        test("ward_dome", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = readyPlayer(helper, TrimPatterns.WARD);
            Vec3 center = helper.absoluteVec(new Vec3(5.5, 1.0, 5.5));
            player.snapTo(center.x, center.y, center.z, 0.0F, 0.0F);
            Husk inside = husk(helper);
            inside.snapTo(center.x + 2.0, center.y, center.z, 0.0F, 0.0F);
            inside.setDeltaMovement(Vec3.ZERO);
            helper.assertTrue(ServerTrims.activate(player), "Proteção");
            TrimState state = ServerTrims.state(player);
            helper.assertTrue(level.getEntity(state.linked) instanceof WardDome, "the dome");
            WardDome dome = (WardDome) level.getEntity(state.linked);
            MobEffectInstance resistance = player.getEffect(MobEffects.RESISTANCE);
            helper.assertTrue(resistance != null && resistance.getAmplifier() == ServerConfig.WARD_RESISTANCE_LEVEL.getAsInt() - 1,
                    "Resistance III inside");
            helper.assertTrue(inside.getDeltaMovement().x > 0.5, "the husk inside is pushed out (" + inside.getDeltaMovement() + ")");
            helper.assertTrue(slowness(inside) == ServerConfig.WARD_SLOWNESS_LEVEL.getAsInt() - 1, "and slowed (" + slowness(inside) + ")");

            Husk shooter = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 12, 1, 5);
            shooter.snapTo(center.x + 8.0, center.y, center.z, 0.0F, 0.0F);
            Arrow enemy = new Arrow(level, shooter, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            enemy.setPos(center.x + 7.0, center.y + 1.0, center.z);
            enemy.setDeltaMovement(-4.0, 0.0, 0.0); // its next spot is 3.2 from the middle
            Arrow own = new Arrow(level, player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            own.setPos(center.x, center.y + 1.5, center.z);
            own.setDeltaMovement(0.0, 0.0, 3.0);
            level.addFreshEntity(enemy);
            level.addFreshEntity(own);
            float health = dome.health();
            dome.guard(level);
            helper.assertTrue(enemy.isRemoved(), "the enemy arrow stops on the dome");
            helper.assertFalse(own.isRemoved(), "the owner's arrow going out doesn't");
            own.discard();
            helper.assertTrue(dome.health() < health, "the dome is worn (" + dome.health() + ")");

            dome.absorb(dome.health());
            helper.assertTrue(dome.isRemoved(), "worn to nothing: it falls");
            helper.assertFalse(player.hasEffect(MobEffects.RESISTANCE), "the Resistance goes with it");
            ServerTrims.tick(player);
            helper.assertFalse(state.isActive(), "the ability ends with the dome");
            helper.assertTrue(state.readyAt(id(TrimPatterns.WARD)) > level.getGameTime(), "the recharge started");
            helper.succeed();
        });

        // Pináculo: nobody in range: nothing and no recharge; one pig in range: all 6 bullets chase
        // it; a hit is 6 damage (3 hearts) and 2 s of Levitation, a boss only takes the damage, and the
        // player's wolf lets the bullet through. (A short range, switched in the same tick: the
        // tests next door stay out of it.)
        test("spire_bullets", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = readyPlayer(helper, TrimPatterns.SPIRE);
            String spire = id(TrimPatterns.SPIRE);
            Vec3 spot = helper.absoluteVec(new Vec3(2.5, 1.0, 2.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            double range = ServerConfig.SPIRE_RANGE.get();
            ServerConfig.SPIRE_RANGE.set(1.5); // the next test's husk can be 3 blocks away
            java.util.List<ShulkerBullet> bullets;
            Pig pig;
            try {
                helper.assertTrue(SpireAbility.targets(player).isEmpty(), "nobody in range (" + SpireAbility.targets(player).stream()
                        .map(e -> e.getType().toShortString() + "@" + helper.relativeVec(e.position())).toList() + ")");
                helper.assertFalse(ServerTrims.activate(player), "nobody in range");
                helper.assertTrue(ServerTrims.state(player).readyAt(spire) == 0L, "no recharge spent");
                pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 5);
                pig.snapTo(spot.x, spot.y, spot.z + 1.2, 0.0F, 0.0F);
                helper.assertTrue(ServerTrims.activate(player), "Pináculo");
            } finally {
                ServerConfig.SPIRE_RANGE.set(range);
            }
            bullets = level.getEntitiesOfClass(ShulkerBullet.class, player.getBoundingBox().inflate(4.0),
                    b -> b.entityTags().contains(SpireAbility.TAG) && b.getOwner() == player);
            try {
                helper.assertTrue(bullets.size() == ServerConfig.SPIRE_BULLETS.getAsInt(), "6 bullets (" + bullets.size() + ")");
                for (ShulkerBullet bullet : bullets) {
                    helper.assertTrue(pig.getUUID().equals(SpireAbility.targetOf(bullet)), "all after the pig");
                }
                float health = pig.getHealth();
                SpireAbility.strike(bullets.get(0), player, pig);
                helper.assertTrue(Math.abs(health - pig.getHealth() - ServerConfig.SPIRE_DAMAGE.get()) < 1.0E-3, "6 damage");
                MobEffectInstance levitation = pig.getEffect(MobEffects.LEVITATION);
                helper.assertTrue(levitation != null && levitation.getDuration() == ServerConfig.SPIRE_LEVITATION_TICKS.getAsInt(),
                        "2 s of Levitation");
                helper.assertTrue(bullets.get(0).isRemoved(), "the bullet pops");

                var ravager = helper.spawnWithNoFreeWill(EntityTypes.RAVAGER, 6, 1, 6);
                float ravagerHealth = ravager.getHealth();
                SpireAbility.strike(bullets.get(1), player, ravager);
                helper.assertTrue(ravager.getHealth() < ravagerHealth && !ravager.hasEffect(MobEffects.LEVITATION), "a boss: damage only");

                var wolf = helper.spawnWithNoFreeWill(EntityTypes.WOLF, 3, 1, 3);
                wolf.tame(player);
                float wolfHealth = wolf.getHealth();
                ProjectileImpactEvent impact = new ProjectileImpactEvent(bullets.get(2), new EntityHitResult(wolf));
                NeoForge.EVENT_BUS.post(impact);
                helper.assertTrue(impact.isCanceled() && !bullets.get(2).isRemoved() && wolf.getHealth() == wolfHealth,
                        "through the player's wolf");
            } finally {
                bullets.forEach(ShulkerBullet::discard);
            }
            helper.succeed();
        });
        // ---------------------------------------------------------------- tier V

        // Silêncio: Strength III; Darkness on the near pig when it starts, not the far one (a short
        // radius, switched in the same tick); a melee hit ignores 10% of the armor and darkens,
        // an arrow darkens without the pierce, a boss gets no Darkness; the Strength goes at the end.
        test("silence_buffs_and_darkness", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = readyPlayer(helper, TrimPatterns.SILENCE);
            Vec3 spot = helper.absoluteVec(new Vec3(2.5, 1.0, 2.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            Pig near = helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 3);
            near.snapTo(spot.x, spot.y, spot.z + 1.2, 0.0F, 0.0F);
            Pig far = helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 5);
            far.snapTo(spot.x, spot.y, spot.z + 2.4, 0.0F, 0.0F);
            double radius = ServerConfig.SILENCE_DARKNESS_RADIUS.get();
            ServerConfig.SILENCE_DARKNESS_RADIUS.set(1.5); // the next test's husk can be 3 blocks away
            try {
                helper.assertTrue(ServerTrims.activate(player), "Silêncio");
            } finally {
                ServerConfig.SILENCE_DARKNESS_RADIUS.set(radius);
            }
            MobEffectInstance strength = player.getEffect(MobEffects.STRENGTH);
            helper.assertTrue(strength != null && strength.getAmplifier() == ServerConfig.SILENCE_STRENGTH_LEVEL.getAsInt() - 1, "Strength III");
            helper.assertTrue(near.hasEffect(MobEffects.DARKNESS), "Darkness on the near pig");
            helper.assertFalse(far.hasEffect(MobEffects.DARKNESS), "not on the far one");

            DamageContainer melee = new DamageContainer(player.damageSources().playerAttack(player), 10.0F);
            NeoForge.EVENT_BUS.post(new LivingIncomingDamageEvent(far, melee));
            melee.setReduction(DamageContainer.Reduction.ARMOR, 10.0F);
            double kept = 10.0 * (1.0 - ServerConfig.SILENCE_ARMOR_PIERCE.get());
            helper.assertTrue(Math.abs(melee.getReduction(DamageContainer.Reduction.ARMOR) - kept) < 1.0E-3, "a melee hit ignores 10% of the armor ("
                    + melee.getReduction(DamageContainer.Reduction.ARMOR) + ")");
            helper.assertTrue(far.hasEffect(MobEffects.DARKNESS), "the one hit gets Darkness");

            Pig shot = helper.spawnWithNoFreeWill(EntityTypes.PIG, 4, 1, 5);
            Arrow arrow = new Arrow(level, player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            DamageContainer ranged = new DamageContainer(player.damageSources().arrow(arrow, player), 10.0F);
            NeoForge.EVENT_BUS.post(new LivingIncomingDamageEvent(shot, ranged));
            ranged.setReduction(DamageContainer.Reduction.ARMOR, 10.0F);
            helper.assertTrue(Math.abs(ranged.getReduction(DamageContainer.Reduction.ARMOR) - 10.0F) < 1.0E-3, "an arrow: no pierce");
            helper.assertTrue(shot.hasEffect(MobEffects.DARKNESS), "but Darkness");

            var ravager = helper.spawnWithNoFreeWill(EntityTypes.RAVAGER, 6, 1, 6);
            NeoForge.EVENT_BUS.post(new LivingIncomingDamageEvent(ravager, new DamageContainer(player.damageSources().playerAttack(player), 4.0F)));
            helper.assertFalse(ravager.hasEffect(MobEffects.DARKNESS), "a boss: no Darkness");

            ServerTrims.end(player);
            helper.assertFalse(player.hasEffect(MobEffects.STRENGTH), "the Strength goes at the end");
            helper.succeed();
        });
    }

    private static String blocking(net.minecraft.server.level.ServerLevel level, BlockPos base, int blocks) {
        StringBuilder out = new StringBuilder();
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-1, 0, -1), base.offset(1, blocks - 1, 1))) {
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                out.append(pos.subtract(base)).append('=').append(level.getBlockState(pos)).append(' ');
            }
        }
        return out.toString();
    }

    /** The vexes {@code player}'s running Vex ability summoned. */
    private static java.util.List<Vex> vexes(GameTestHelper helper, ServerPlayer player) {
        java.util.List<Vex> vexes = new java.util.ArrayList<>();
        for (int id : ServerTrims.state(player).touched) {
            if (helper.getLevel().getEntity(id) instanceof Vex vex) {
                vexes.add(vex);
            }
        }
        return vexes;
    }

    // ------------------------------------------------------------------ helpers

    /** Amplifier of {@code entity}'s Slowness, -1 without. */
    private static int slowness(LivingEntity entity) {
        MobEffectInstance effect = entity.getEffect(MobEffects.SLOWNESS);
        return effect == null ? -1 : effect.getAmplifier();
    }

    private static String id(ResourceKey<TrimPattern> pattern) {
        return pattern.identifier().toString();
    }

    /** An armor piece with {@code pattern} in {@code material}. */
    static ItemStack piece(GameTestHelper helper, Item item, ResourceKey<TrimPattern> pattern, ResourceKey<TrimMaterial> material) {
        var registries = helper.getLevel().registryAccess();
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.TRIM, new ArmorTrim(registries.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(material),
                registries.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(pattern)));
        return stack;
    }

    /** Puts a full iron set with {@code pattern} on {@code player}. */
    static void wear(GameTestHelper helper, ServerPlayer player, ResourceKey<TrimPattern> pattern, ResourceKey<TrimMaterial> material) {
        for (int i = 0; i < TrimSets.ARMOR.length; i++) {
            player.setItemSlot(TrimSets.ARMOR[i], piece(helper, IRON[i], pattern, material));
        }
    }

    /** A mock player wearing a full {@code pattern} set since it "logged in": no warm-up. */
    static ServerPlayer readyPlayer(GameTestHelper helper, ResourceKey<TrimPattern> pattern) {
        ServerPlayer player = mockPlayer(helper);
        wear(helper, player, pattern, TrimMaterials.GOLD);
        ServerTrims.tick(player);
        return player;
    }

    /** Puts on another set and skips its warm-up. */
    private static void swapSet(GameTestHelper helper, ServerPlayer player, ResourceKey<TrimPattern> pattern) {
        wear(helper, player, pattern, TrimMaterials.GOLD);
        ServerTrims.tick(player);
        ServerTrims.state(player).warmupEnd = 0L;
    }

    private TrimGameTests() {}
}
