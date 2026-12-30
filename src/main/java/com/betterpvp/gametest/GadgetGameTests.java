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

/** GameTests: The Battle Gadgets (v1.1.0). */
final class GadgetGameTests {
    static void register() {
        // ------------------------------------------------------------ Battle Gadgets (v1.1.0)
        // A dart from behind makes the target bleed; from the front it only hurts (~2 damage).
        tickingTest("dart_backstab_bleeds", 120, helper -> {
            var level = helper.getLevel();
            ServerPlayer thrower = mockPlayer(helper);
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
            ServerPlayer player = mockPlayer(helper);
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
            ServerPlayer player = mockPlayer(helper);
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
            ServerPlayer player = mockPlayer(helper);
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
            ServerPlayer player = mockPlayer(helper);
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
            ServerPlayer player = mockPlayer(helper);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            ItemStack pouch = new ItemStack(com.betterpvp.registry.ModItems.INK_POUCH.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, pouch);
            helper.assertTrue(pouch.use(level, player, InteractionHand.MAIN_HAND).consumesAction(), "thrown");
            var cooldowns = player.getCooldowns();
            helper.assertTrue(cooldowns.isOnCooldown(new ItemStack(com.betterpvp.registry.ModItems.INK_POUCH.get())), "the ink pouch");
            helper.assertTrue(cooldowns.isOnCooldown(new ItemStack(com.betterpvp.registry.ModItems.GLOW_INK_POUCH.get())), "the glow ink pouch");
            helper.assertTrue(cooldowns.isOnCooldown(new ItemStack(com.betterpvp.registry.ModItems.WEB_BALL.get())), "the web ball");
            helper.assertTrue(cooldowns.isOnCooldown(new ItemStack(com.betterpvp.registry.ModItems.DRIPSTONE_SHARDS.get())), "the dripstone shards");
            helper.assertTrue(cooldowns.isOnCooldown(new ItemStack(com.betterpvp.registry.ModItems.HONEY_FLASK.get())), "the honey flask");
            helper.assertFalse(cooldowns.isOnCooldown(new ItemStack(com.betterpvp.registry.ModItems.FLINT_DART.get())), "not the darts");
            helper.succeed();
        });

        // The shards: walking on them hurts (stalagmite damage, credited to the thrower) and slows;
        // running or sliding also bleeds; crouching crosses safely. Their damage doesn't free an
        // Entangled target (Novelo + Estilhaços).
        tickingTest("shards_hurt_and_bleed", 140, helper -> {
            var level = helper.getLevel();
            ServerPlayer thrower = mockPlayer(helper);
            thrower.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(9.5, 1.0, 9.5)));
            var walker = helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 1, 2);
            ServerPlayer runner = mockPlayer(helper);
            ServerPlayer slider = mockPlayer(helper);
            ServerPlayer crouched = mockPlayer(helper);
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
            ServerPlayer thrower = mockPlayer(helper);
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
            for (String name : java.util.List.of("gadgets_flint_darts", "gadgets_ink_pouches", "gadgets_web_balls", "gadgets_coatings",
                    "gadgets_whetstones", "gadgets_honey_flasks")) {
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
                if (id.getNamespace().equals(BetterPvP.MODID) && item != com.betterpvp.registry.ModItems.ORBITAL_ROD.get()) { // the ability lends it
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

        // ------------------------------------------------------------ the gadgets' switch and the Atordoado (v1.1.0)
        test("gadgets_disabled", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.WEB_BALL.get(), Items.IRON_SWORD);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            player.getMainHandItem().setCount(4);
            ItemStack bag = new ItemStack(com.betterpvp.registry.ModItems.COMBAT_BAG.get());
            ItemStack darts = new ItemStack(com.betterpvp.registry.ModItems.FLINT_DART.get(), 3);
            bag.set(com.betterpvp.registry.ModDataComponents.COMBAT_BAG.get(), com.betterpvp.gadget.CombatBag.EMPTY.insert(darts, 3));
            player.getInventory().setItem(5, bag);
            // switched off and back on in the same tick: the other tests running now never see it off
            ServerConfig.GADGETS_ENABLED.set(false);
            try {
                helper.assertFalse(player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND).consumesAction(), "no throw");
                helper.assertTrue(player.getMainHandItem().getCount() == 4, "nothing spent");
                helper.assertFalse(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "no recharge");
                helper.assertFalse(com.betterpvp.gadget.CombatBagItem.throwSelected(player), "nothing from the bag");
                helper.assertTrue(com.betterpvp.gadget.CombatBagItem.contents(bag).items().getFirst().count() == 3, "the bag keeps its darts");
                ItemStack stone = new ItemStack(com.betterpvp.registry.ModItems.WHETSTONE.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, stone);
                helper.assertFalse(stone.use(level, player, InteractionHand.MAIN_HAND).consumesAction(), "no sharpening");
                helper.assertFalse(player.getOffhandItem().has(com.betterpvp.registry.ModDataComponents.SHARPENED.get()), "the sword isn't sharpened");
            } finally {
                ServerConfig.GADGETS_ENABLED.set(true);
            }
            helper.succeed();
        });

        test("stun_blocks_movement", 20, helper -> {
            ServerPlayer player = mockPlayer(helper);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            var state = player.getData(ModAttachments.MOVEMENT);
            helper.assertTrue(com.betterpvp.movement.MovementRules.canSlide(player, state, 0), "Slide before the stun");
            com.betterpvp.combat.Stun.apply(player, 40);
            helper.assertFalse(com.betterpvp.movement.MovementRules.canDash(player, state, 0), "no Dash while stunned");
            helper.assertFalse(com.betterpvp.movement.MovementRules.canDoubleJump(player, state), "no Double Jump while stunned");
            helper.assertFalse(com.betterpvp.movement.MovementRules.canSlide(player, state, 0), "no Slide while stunned");
            ServerConfig.STUN_BLOCKS_MOVEMENT.set(false);
            try {
                helper.assertTrue(com.betterpvp.movement.MovementRules.canSlide(player, state, 0), "config off: Slide while stunned");
            } finally {
                ServerConfig.STUN_BLOCKS_MOVEMENT.set(true);
            }
            helper.succeed();
        });

        // ------------------------------------------------------------ Frasco de Mel (v1.1.0)
        tickingTest("honey_puddle_sticks", 140, helper -> {
            var level = helper.getLevel();
            net.minecraft.world.phys.Vec3 spot = helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1.0, 2.5));
            ServerPlayer player = mockPlayer(helper);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            var state = player.getData(ModAttachments.MOVEMENT);
            var speedAttribute = net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED;
            var jumpAttribute = net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH;
            double speed = player.getAttributeValue(speedAttribute);
            double jump = player.getAttributeValue(jumpAttribute);
            var ravager = helper.spawnWithNoFreeWill(EntityTypes.RAVAGER, 2.5F, 1.0F, 2.5F);
            com.betterpvp.gadget.HoneyPuddle.pour(level, spot, null);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(com.betterpvp.gadget.HoneyPuddle.isSticky(player), "stuck in the honey"))
                    .thenExecute(() -> {
                        helper.assertFalse(com.betterpvp.movement.MovementRules.canDash(player, state, 0), "no Dash");
                        helper.assertFalse(com.betterpvp.movement.MovementRules.canSlide(player, state, 0), "no Slide");
                        double slowed = player.getAttributeValue(speedAttribute);
                        helper.assertTrue(Math.abs(slowed - speed * 0.4) < 1.0E-4, "60% slower (" + speed + " -> " + slowed + ")");
                        double weak = player.getAttributeValue(jumpAttribute);
                        helper.assertTrue(Math.abs(weak - jump * 0.5) < 1.0E-4, "half the jump (" + jump + " -> " + weak + ")");
                        helper.assertFalse(com.betterpvp.gadget.HoneyPuddle.isSticky(ravager), "a boss isn't held");
                        player.hurtServer(level, level.damageSources().mobAttack(ravager), 1.0F);
                        helper.assertTrue(com.betterpvp.gadget.HoneyPuddle.isSticky(player), "a hit doesn't free (unlike the web)");
                        player.snapTo(spot.x + 6.0, spot.y, spot.z, 0.0F, 0.0F); // walks out
                    })
                    .thenWaitUntil(() -> helper.assertFalse(com.betterpvp.gadget.HoneyPuddle.isSticky(player), "free after leaving"))
                    .thenExecute(() -> {
                        helper.assertTrue(player.getAttributeValue(speedAttribute) == speed, "speed back");
                        helper.assertTrue(player.getAttributeValue(jumpAttribute) == jump, "jump back");
                    })
                    .thenSucceed();
        });

        test("honey_puddle_limit", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = mockPlayer(helper);
            var first = com.betterpvp.gadget.HoneyPuddle.pour(level, helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1.0, 1.5)), player);
            com.betterpvp.gadget.HoneyPuddle.pour(level, helper.absoluteVec(new net.minecraft.world.phys.Vec3(4.5, 1.0, 1.5)), player);
            helper.assertTrue(com.betterpvp.gadget.HoneyPuddle.puddlesOf(player.getUUID()) == 2, "two puddles");
            com.betterpvp.gadget.HoneyPuddle.pour(level, helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1.0, 4.5)), player);
            helper.assertTrue(first.isRemoved(), "the third one took the oldest away");
            helper.assertTrue(com.betterpvp.gadget.HoneyPuddle.puddlesOf(player.getUUID()) == 2, "still two");
            helper.succeed();
        });

        tickingTest("honey_flask_throw", 120, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.HONEY_FLASK.get(), Items.AIR);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            net.minecraft.world.phys.Vec3 at = helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 3.0, 1.5));
            player.snapTo(at.x, at.y, at.z, 0.0F, 90.0F); // looking straight down
            helper.assertTrue(player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND).consumesAction(), "thrown");
            helper.assertTrue(player.getMainHandItem().isEmpty(), "one fewer in the hand");
            helper.assertTrue(player.getCooldowns().isOnCooldown(new ItemStack(com.betterpvp.registry.ModItems.WEB_BALL.get())),
                    "the shared recharge started");
            helper.succeedWhen(() -> helper.assertTrue(!level.getEntitiesOfClass(com.betterpvp.gadget.HoneyPuddle.class,
                    helper.getBounds().inflate(4.0)).isEmpty(), "a puddle where it broke"));
        });

        // ------------------------------------------------------------ Pedra de Amolar (v1.1.0)
        test("whetstone_sharpens", 20, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.WHETSTONE.get(), Items.IRON_SWORD);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            ItemStack stone = player.getMainHandItem();
            helper.assertTrue(stone.use(level, player, InteractionHand.MAIN_HAND).consumesAction(), "sharpened");
            Integer hits = player.getOffhandItem().get(com.betterpvp.registry.ModDataComponents.SHARPENED.get());
            helper.assertTrue(hits != null && hits == 10, "10 sharpened hits (" + hits + ")");
            helper.assertTrue(stone.getDamageValue() == 1 && stone.getCount() == 1, "the stone wore a little, it isn't used up");
            // the extra damage: the same hit on two pigs, sharpened and not
            ServerPlayer plain = holding(helper, Items.IRON_SWORD, Items.AIR);
            ServerPlayer sharp = holding(helper, Items.IRON_SWORD, Items.AIR);
            sharp.getMainHandItem().set(com.betterpvp.registry.ModDataComponents.SHARPENED.get(), 2);
            var pig1 = helper.spawnWithNoFreeWill(EntityTypes.PIG, 1, 1, 1);
            var pig2 = helper.spawnWithNoFreeWill(EntityTypes.PIG, 3, 1, 1);
            pig1.hurtServer(level, plain.damageSources().playerAttack(plain), 1.0F);
            pig2.hurtServer(level, sharp.damageSources().playerAttack(sharp), 1.0F);
            float extra = pig1.getHealth() - pig2.getHealth();
            helper.assertTrue(Math.abs(extra - 1.5F) < 1.0E-3, "+1.5 damage (" + extra + ")");
            helper.assertTrue(sharp.getMainHandItem().get(com.betterpvp.registry.ModDataComponents.SHARPENED.get()) == 1, "one hit spent");
            var pig3 = helper.spawnWithNoFreeWill(EntityTypes.PIG, 5, 1, 1);
            pig3.hurtServer(level, sharp.damageSources().playerAttack(sharp), 1.0F);
            helper.assertFalse(sharp.getMainHandItem().has(com.betterpvp.registry.ModDataComponents.SHARPENED.get()), "worn off at 0");
            // the altar weapons refuse it, and a refusal doesn't wear the stone
            ServerPlayer special = holding(helper, com.betterpvp.registry.ModItems.WHETSTONE.get(), com.betterpvp.registry.ModItems.GRIM_REAPER.get());
            helper.assertFalse(special.getMainHandItem().use(level, special, InteractionHand.MAIN_HAND).consumesAction(), "not on the Ceifadora");
            helper.assertTrue(special.getMainHandItem().getDamageValue() == 0, "the stone didn't wear");
            helper.succeed();
        });

        // ------------------------------------------------------------ Bolsa de Combate (v1.1.0)
        test("combat_bag_holds_gadgets", 20, helper -> {
            var bag = com.betterpvp.gadget.CombatBag.EMPTY;
            ItemStack webs = new ItemStack(com.betterpvp.registry.ModItems.WEB_BALL.get(), 5);
            helper.assertTrue(bag.room(new ItemStack(Items.IRON_SWORD)) == 0, "no swords");
            helper.assertTrue(bag.room(new ItemStack(com.betterpvp.registry.ModItems.INCENDIARY_COATING.get())) == 0, "no coatings (not thrown)");
            helper.assertTrue(bag.room(new ItemStack(com.betterpvp.registry.ModItems.WHETSTONE.get())) == 0, "no whetstone");
            bag = bag.insert(webs, 5);
            helper.assertTrue(bag.room(webs) == 11, "the same gadget fills its stack up to 16 (" + bag.room(webs) + ")");
            bag = bag.insert(webs, 3);
            helper.assertTrue(bag.items().size() == 1 && bag.items().getFirst().count() == 8, "merged into one stack");
            bag = bag.insert(new ItemStack(com.betterpvp.registry.ModItems.FLINT_DART.get()), 4);
            bag = bag.insert(new ItemStack(com.betterpvp.registry.ModItems.HONEY_FLASK.get()), 1);
            helper.assertTrue(bag.room(new ItemStack(com.betterpvp.registry.ModItems.INK_POUCH.get())) == 0, "a fourth kind doesn't fit");
            helper.assertTrue(bag.cycle().cycle().cycle().selected() == 0, "picking goes round");
            // survives saving
            var ops = helper.getLevel().registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
            var json = com.betterpvp.gadget.CombatBag.CODEC.encodeStart(ops, bag.cycle()).getOrThrow();
            helper.assertTrue(com.betterpvp.gadget.CombatBag.CODEC.parse(ops, json).getOrThrow().equals(bag.cycle()), "saved and loaded the same");
            helper.succeed();
        });

        tickingTest("combat_bag_throws", 120, helper -> {
            var level = helper.getLevel();
            ServerPlayer player = holding(helper, Items.IRON_SWORD, Items.AIR);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            net.minecraft.world.phys.Vec3 at = helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 3.0, 1.5));
            player.snapTo(at.x, at.y, at.z, 0.0F, 90.0F); // in the test area, looking down: what it throws lands here
            var contents = com.betterpvp.gadget.CombatBag.EMPTY
                    .insert(new ItemStack(com.betterpvp.registry.ModItems.WEB_BALL.get()), 2)
                    .insert(new ItemStack(com.betterpvp.registry.ModItems.FLINT_DART.get()), 3)
                    .insert(new ItemStack(com.betterpvp.registry.ModItems.INK_POUCH.get()), 1);
            ItemStack bag = new ItemStack(com.betterpvp.registry.ModItems.COMBAT_BAG.get());
            bag.set(com.betterpvp.registry.ModDataComponents.COMBAT_BAG.get(), contents);
            player.getInventory().setItem(20, bag); // in the backpack, not the hotbar: the keys don't reach it
            helper.assertTrue(com.betterpvp.gadget.CombatBagItem.find(player).isEmpty(), "out of the hotbar: no bag");
            helper.assertFalse(com.betterpvp.gadget.CombatBagItem.throwSelected(player), "nothing to throw");
            player.getInventory().setItem(20, ItemStack.EMPTY);
            player.getInventory().setItem(4, bag);
            ItemStack found = com.betterpvp.gadget.CombatBagItem.find(player);
            helper.assertTrue(found == player.getInventory().getItem(4), "in the hotbar: that bag");
            helper.assertTrue(com.betterpvp.gadget.CombatBagItem.throwSelected(player), "the web ball is thrown");
            helper.assertTrue(player.getMainHandItem().is(Items.IRON_SWORD), "the sword stays in the hand");
            helper.assertTrue(com.betterpvp.gadget.CombatBagItem.contents(found).items().getFirst().count() == 1, "one web ball fewer");
            helper.assertTrue(player.getCooldowns().isOnCooldown(new ItemStack(com.betterpvp.registry.ModItems.INK_POUCH.get())),
                    "the shared recharge");
            helper.assertFalse(com.betterpvp.gadget.CombatBagItem.throwSelected(player), "not again while recharging");
            com.betterpvp.gadget.CombatBagItem.cycle(player);
            helper.assertTrue(com.betterpvp.gadget.CombatBagItem.contents(found).selectedItem().item().value()
                    == com.betterpvp.registry.ModItems.FLINT_DART.get(), "next: the darts");
            helper.assertTrue(com.betterpvp.gadget.CombatBagItem.throwSelected(player), "the darts have their own recharge");
            helper.assertTrue(com.betterpvp.gadget.CombatBagItem.contents(found).items().get(1).count() == 2, "one dart fewer");
            com.betterpvp.gadget.CombatBagItem.cycle(player);
            helper.assertFalse(com.betterpvp.gadget.CombatBagItem.throwSelected(player), "the ink pouch shares the web's recharge");
            helper.succeedWhen(() -> helper.assertTrue(!level.getEntitiesOfClass(com.betterpvp.gadget.FlintDart.class,
                    helper.getBounds().inflate(16.0)).isEmpty(), "a dart flew"));
        });
    }

    private GadgetGameTests() {}
}
