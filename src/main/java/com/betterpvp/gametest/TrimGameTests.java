package com.betterpvp.gametest;

import static com.betterpvp.gametest.GameTestSupport.*;

import com.betterpvp.combat.StealthData;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.trim.CoastWave;
import com.betterpvp.trim.SentryAbility;
import com.betterpvp.trim.ServerTrims;
import com.betterpvp.trim.TrimAbilities;
import com.betterpvp.trim.TrimSets;
import com.betterpvp.trim.TrimState;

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
import net.minecraft.world.entity.monster.zombie.Husk;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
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
