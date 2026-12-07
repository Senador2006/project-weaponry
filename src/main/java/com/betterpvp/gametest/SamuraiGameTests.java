package com.betterpvp.gametest;

import com.betterpvp.combat.AtomicKatana;
import com.betterpvp.combat.CombatState;
import com.betterpvp.combat.KatanaSlash;
import com.betterpvp.combat.StaffSweep;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.ComboConfig;
import com.betterpvp.finisher.FinisherManager;
import com.betterpvp.finisher.FinisherType;
import com.betterpvp.finisher.KatanaFinisherTimeline;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModDataComponents;
import com.betterpvp.registry.ModEnchantments;
import com.betterpvp.registry.ModItems;
import com.betterpvp.throwing.PaperEffects;
import com.betterpvp.throwing.ThrowPaper;
import com.betterpvp.throwing.ThrowPaperItem;
import com.betterpvp.throwing.ThrowingWeaponItem;
import com.betterpvp.throwing.ThrownBlade;
import com.betterpvp.throwing.Volley;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;

import static com.betterpvp.gametest.GameTestSupport.*;

/** GameTests: Samurais e Ninjas (v1.2.0). */
final class SamuraiGameTests {
    static void register() {
        // ------------------------------------------------------------ the command and the guide (Etapa A)
        test("guide_command_gives_one", 20, helper -> {
            ServerPlayer player = mockPlayer(helper);
            helper.assertTrue(com.betterpvp.debug.ModCommands.giveGuide(player), "the first time gives the guide");
            helper.assertTrue(guides(player) == 1, "one guide in the inventory");
            helper.assertFalse(com.betterpvp.debug.ModCommands.giveGuide(player), "the second time doesn't");
            helper.assertTrue(guides(player) == 1, "still one guide (" + guides(player) + ")");
            helper.succeed();
        });

        test("legacy_command_still_runs", 20, helper -> {
            var root = helper.getLevel().getServer().getCommands().getDispatcher().getRoot();
            helper.assertTrue(root.getChild(com.betterpvp.debug.ModCommands.ROOT) != null, "/projectweaponry is registered");
            helper.assertTrue(root.getChild(com.betterpvp.debug.ModCommands.LEGACY_ROOT) != null, "/betterpvp still is");
            helper.assertTrue(root.getChild(com.betterpvp.debug.ModCommands.LEGACY_ROOT).getChild("finisher") != null,
                    "/betterpvp finisher still opens the preview");
            helper.succeed();
        });

        // ------------------------------------------------------------ charges (Etapas B-D)
        test("charges_stay_at_zero", 20, helper -> {
            ServerPlayer player = survival(helper);
            ThrowingWeaponItem kunai = (ThrowingWeaponItem) ModItems.KUNAI.get();
            player.setItemInHand(InteractionHand.MAIN_HAND, ThrowingWeaponItem.withCharges(kunai, 1));
            helper.assertTrue(kunai.use(helper.getLevel(), player, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS, "the last charge throws");
            ItemStack held = player.getMainHandItem();
            helper.assertTrue(held.is(kunai) && ThrowingWeaponItem.charges(held).current() == 0, "the kunai stays in the slot, at 0");
            helper.assertTrue(kunai.use(helper.getLevel(), player, InteractionHand.MAIN_HAND) == InteractionResult.FAIL, "at 0 it doesn't throw");
            helper.assertTrue(blades(helper, player).size() == 1, "only one kunai in the air");
            helper.succeed();
        });

        test("charges_pickup_fills", 20, helper -> {
            ServerPlayer player = survival(helper);
            ThrowingWeaponItem kunai = (ThrowingWeaponItem) ModItems.KUNAI.get();
            int max = kunai.kind().maxCharges();
            player.setItemInHand(InteractionHand.MAIN_HAND, ThrowingWeaponItem.withCharges(kunai, max - 2));
            helper.assertTrue(ThrownBlade.giveCharge(player, ThrowingWeaponItem.Kind.KUNAI), "picked up");
            helper.assertTrue(ThrowingWeaponItem.charges(player.getMainHandItem()).current() == max - 1, "one more charge in the hand");
            helper.assertTrue(ThrownBlade.giveCharge(player, ThrowingWeaponItem.Kind.KUNAI), "picked up again");
            helper.assertTrue(ThrowingWeaponItem.charges(player.getMainHandItem()).isFull(), "full");
            helper.assertTrue(ThrownBlade.giveCharge(player, ThrowingWeaponItem.Kind.KUNAI), "a full kunai: a new one");
            helper.assertTrue(kunais(player) == 2, "a second kunai, at 1");
            helper.assertTrue(ThrownBlade.giveCharge(player, ThrowingWeaponItem.Kind.KUNAI), "and again");
            helper.assertTrue(kunais(player) == 2, "it fills the second one instead of making a third (" + kunais(player) + ")");
            helper.succeed();
        });

        test("kunai_throw", 20, helper -> {
            ServerPlayer player = survival(helper);
            ThrowingWeaponItem kunai = (ThrowingWeaponItem) ModItems.KUNAI.get();
            ItemStack shuriken = new ItemStack(ModItems.SHURIKEN.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(kunai));
            player.getInventory().add(shuriken);
            int before = ThrowingWeaponItem.charges(player.getMainHandItem()).current();
            kunai.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(ThrowingWeaponItem.charges(player.getMainHandItem()).current() == before - 1, "one charge less");
            helper.assertTrue(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "the kunai's recharge starts");
            helper.assertFalse(player.getCooldowns().isOnCooldown(shuriken), "the shuriken's doesn't");
            helper.succeed();
        });

        // Goes through the first target (damaging it) and ends up on the ground, ready to be picked up.
        tickingTest("kunai_does_not_stick", 100, helper -> {
            ServerPlayer thrower = survival(helper);
            thrower.setPos(helper.absoluteVec(new Vec3(1.5, 12.0, 1.5)));
            Husk husk = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.HUSK, 4, 1, 4);
            ThrownBlade blade = new ThrownBlade(helper.getLevel(), thrower, ThrowingWeaponItem.Kind.KUNAI, null, null, false, false);
            blade.setPos(husk.getX(), husk.getY(0.6) + 0.6, husk.getZ() - 2.0);
            blade.shoot(0.0, -0.4, 1.0, ThrowingWeaponItem.Kind.KUNAI.speed, 0.0F);
            helper.getLevel().addFreshEntity(blade);
            helper.succeedWhen(() -> {
                helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "the husk is hit");
                helper.assertTrue(blade.isAlive() && blade.isGrounded(), "the kunai lies on the ground");
                helper.assertFalse(blade.getBoundingBox().intersects(husk.getBoundingBox()), "not stuck in the husk");
            });
        });

        // ------------------------------------------------------------ papers (Etapa E)
        test("paper_explosive_kunai_only", 20, helper -> {
            ServerPlayer player = survival(helper);
            ThrowPaperItem paper = (ThrowPaperItem) ModItems.EXPLOSIVE_PAPER.get();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(paper, 2));
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.SHURIKEN.get()));
            helper.assertTrue(paper.use(helper.getLevel(), player, InteractionHand.MAIN_HAND) == InteractionResult.FAIL, "refused on a shuriken");
            helper.assertTrue(player.getMainHandItem().getCount() == 2, "and not spent");
            helper.assertTrue(player.getOffhandItem().get(ModDataComponents.THROW_PAPER.get()) == null, "the shuriken has no paper");
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.KUNAI.get()));
            helper.assertTrue(paper.use(helper.getLevel(), player, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS, "goes on a kunai");
            helper.assertTrue(player.getMainHandItem().getCount() == 1, "one paper spent");
            ThrowPaper on = player.getOffhandItem().get(ModDataComponents.THROW_PAPER.get());
            helper.assertTrue(on != null && on.kind() == ThrowPaper.Kind.EXPLOSIVE && on.throwsLeft() == ThrowPaperItem.paperThrows(),
                    "the kunai carries it for " + ThrowPaperItem.paperThrows() + " throws");
            helper.succeed();
        });

        test("paper_spent_by_throws", 20, helper -> {
            ServerPlayer player = survival(helper);
            ThrowingWeaponItem kunai = (ThrowingWeaponItem) ModItems.KUNAI.get();
            ItemStack stack = new ItemStack(kunai);
            stack.set(ModDataComponents.THROW_PAPER.get(), new ThrowPaper(ThrowPaper.Kind.INK, 1));
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            kunai.throwFrom(helper.getLevel(), player, player.getMainHandItem());
            var thrown = blades(helper, player);
            helper.assertTrue(thrown.size() == 1 && thrown.get(0).paper() != null, "the throw carries the paper");
            helper.assertTrue(player.getMainHandItem().get(ModDataComponents.THROW_PAPER.get()) == null, "its last throw: the paper is gone");
            helper.succeed();
        });

        test("paper_explosive_no_blocks", 20, helper -> {
            ServerPlayer player = survival(helper);
            BlockPos wall = helper.absolutePos(new BlockPos(3, 1, 2));
            helper.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            Husk husk = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.HUSK, 2, 1, 3);
            ThrownBlade blade = new ThrownBlade(helper.getLevel(), player, ThrowingWeaponItem.Kind.KUNAI, null, null, false, false);
            Vec3 at = Vec3.atBottomCenterOf(wall).add(-0.6, 0.5, 0.0);
            PaperEffects.blast(helper.getLevel(), blade, at);
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "the burst hurts (" + husk.getHealth() + ")");
            helper.assertTrue(helper.getLevel().getBlockState(wall).is(Blocks.STONE), "the stone is still there");
            helper.succeed();
        });

        test("paper_ink_clouds", 20, helper -> {
            ServerPlayer player = survival(helper);
            Husk husk = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.HUSK, 2, 1, 2);
            ThrownBlade blade = new ThrownBlade(helper.getLevel(), player, ThrowingWeaponItem.Kind.SHURIKEN, null, null, false, false);
            PaperEffects.apply(helper.getLevel(), blade, ThrowPaper.Kind.INK, husk.position(), null);
            helper.assertTrue(com.betterpvp.gadget.InkCloud.isInsideAny(husk), "an ink cloud where it landed");
            helper.succeed();
        });

        test("paper_web_entangles", 20, helper -> {
            ServerPlayer player = survival(helper);
            Husk husk = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.HUSK, 2, 1, 2);
            ThrownBlade blade = new ThrownBlade(helper.getLevel(), player, ThrowingWeaponItem.Kind.SHURIKEN, null, null, false, false);
            PaperEffects.apply(helper.getLevel(), blade, ThrowPaper.Kind.WEB, husk.position(), husk);
            helper.assertTrue(com.betterpvp.gadget.Entangle.isEntangled(husk), "the target is Entangled");
            helper.succeed();
        });

        // ------------------------------------------------------------ Augment (Etapa F)
        test("augment_does_not_spend_extra", 20, helper -> {
            ServerPlayer player = survival(helper);
            ThrowingWeaponItem shuriken = (ThrowingWeaponItem) ModItems.SHURIKEN.get();
            ItemStack stack = new ItemStack(shuriken);
            stack.enchant(enchantment(helper, ModEnchantments.AUGMENT), 3);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            int before = ThrowingWeaponItem.charges(stack).current();
            shuriken.throwFrom(helper.getLevel(), player, player.getMainHandItem());
            var thrown = blades(helper, player);
            helper.assertTrue(thrown.size() == 4, "Augment III throws 4 (" + thrown.size() + ")");
            helper.assertTrue(thrown.stream().filter(b -> !b.isCopy()).count() == 1, "one is the real one, 3 are copies");
            helper.assertTrue(ThrowingWeaponItem.charges(player.getMainHandItem()).current() == before - 1, "one charge spent");
            helper.succeed();
        });

        test("augment_hit_cap", 20, helper -> {
            Husk husk = husk(helper);
            Volley volley = new Volley();
            int max = Volley.maxHits();
            for (int i = 0; i < max; i++) {
                helper.assertTrue(volley.canHit(husk), "hit " + (i + 1) + " counts");
                volley.count(husk);
            }
            helper.assertFalse(volley.canHit(husk), "no more than " + max + " of one throw on the same target");
            helper.assertTrue(new Volley().canHit(husk), "the next throw starts over");
            helper.succeed();
        });

        // The copies thrown at the floor vanish on landing; only the real one stays to be picked up.
        tickingTest("augment_copies_are_not_picked", 80, helper -> {
            ServerPlayer player = survival(helper);
            Vec3 spot = helper.absoluteVec(new Vec3(4.5, 3.0, 4.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 70.0F); // looking down at the floor
            ThrowingWeaponItem shuriken = (ThrowingWeaponItem) ModItems.SHURIKEN.get();
            ItemStack stack = new ItemStack(shuriken);
            stack.enchant(enchantment(helper, ModEnchantments.AUGMENT), 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            shuriken.throwFrom(helper.getLevel(), player, player.getMainHandItem());
            helper.succeedWhen(() -> {
                var left = blades(helper, player);
                helper.assertTrue(left.size() == 1, "only one left (" + left.size() + ")");
                helper.assertTrue(left.get(0).isGrounded() && !left.get(0).isCopy(), "the real one, on the ground");
            });
        });

        // ------------------------------------------------------------ katana (Etapa G)
        test("katana_slash_cooldown", 20, helper -> {
            ServerPlayer player = holding(helper, ModItems.IRON_KATANA.get(), Items.AIR);
            Husk husk = husk(helper);
            aimAt(helper, player, husk, 4.0);
            double before = player.distanceTo(husk);
            KatanaSlash.perform(player, 0);
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "the slash reaches 4 blocks out");
            helper.assertTrue(player.distanceTo(husk) < before - 1.0, "by stepping in (" + before + " -> " + player.distanceTo(husk) + ")");
            CombatState state = player.getData(ModAttachments.COMBAT);
            long wait = state.katanaSlashReadyAt - helper.getLevel().getGameTime();
            helper.assertTrue(wait == KatanaSlash.cooldownTicks(player), "the cooldown starts (" + wait + ")");
            float health = husk.getHealth();
            husk.invulnerableTime = 0;
            KatanaSlash.perform(player, 0);
            helper.assertTrue(husk.getHealth() == health, "no second slash during the cooldown");
            helper.succeed();
        });

        test("katana_slash_stops_at_walls", 20, helper -> {
            ServerPlayer player = holding(helper, ModItems.IRON_KATANA.get(), Items.AIR);
            Vec3 spot = helper.absoluteVec(new Vec3(2.5, 1.0, 1.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F); // looking +Z
            BlockPos wall = helper.absolutePos(new BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(wall.above(), Blocks.STONE.defaultBlockState());
            KatanaSlash.slide(player, new Vec3(0.0, 0.0, 1.0), 3.0);
            helper.assertTrue(player.getBoundingBox().maxZ <= wall.getZ() + 1.0E-3, "stops before the wall (" + player.getZ() + ")");
            helper.succeed();
        });

        test("katana_perk_halves_slash", 20, helper -> {
            ServerPlayer player = holding(helper, ModItems.IRON_KATANA.get(), Items.AIR);
            Husk husk = husk(helper);
            int normal = KatanaSlash.cooldownTicks(player);
            for (int i = 0; i < ComboConfig.get(ComboType.KATANA).hits().get(); i++) {
                Combos.hit(player, ComboType.KATANA, husk);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.KATANA), "the Iaido perk is on");
            helper.assertTrue(KatanaSlash.cooldownTicks(player) == normal / 2, "the slash recharges twice as fast");
            helper.succeed();
        });

        test("katana_finisher_pays_on_sheath", 100, helper -> {
            ServerPlayer player = holding(helper, ModItems.IRON_KATANA.get(), Items.AIR);
            Husk husk = husk(helper);
            husk.setHealth(1.0F);
            helper.assertTrue(FinisherManager.preview(player, husk, FinisherType.KATANA, null), "the finisher starts");
            helper.runAfterDelay(KatanaFinisherTimeline.SHEATHE - 6, () ->
                    helper.assertTrue(husk.isAlive() && husk.getHealth() == 1.0F, "the cut through does nothing yet"));
            helper.succeedWhen(() -> helper.assertFalse(husk.isAlive(), "the target falls at the sheathe"));
        });

        // ------------------------------------------------------------ staff (Etapa H)
        test("staff_sweep_knocks", 20, helper -> {
            ServerPlayer player = holding(helper, ModItems.IRON_STAFF.get(), Items.AIR);
            Vec3 spot = helper.absoluteVec(new Vec3(4.5, 1.0, 2.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F); // looking +Z
            Husk left = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.HUSK, 3, 1, 5);
            Husk right = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.HUSK, 6, 1, 5);
            Husk behind = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.HUSK, 4, 1, 0);
            StaffSweep.perform(player, 0);
            for (Husk husk : java.util.List.of(left, right)) {
                helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "the arc hits both in front");
                Vec3 motion = husk.getDeltaMovement();
                helper.assertTrue(motion.horizontalDistance() > 0.1 && motion.y <= 0.0, "pushed away, never up (" + motion + ")");
            }
            helper.assertTrue(behind.getHealth() == behind.getMaxHealth(), "not the one behind");
            helper.succeed();
        });

        test("staff_perk_drops_shield", 20, helper -> {
            ServerPlayer blocker = holding(helper, Items.AIR, Items.SHIELD);
            blocker.startUsingItem(InteractionHand.OFF_HAND);
            helper.assertTrue(blocker.isUsingItem(), "the shield is raised");
            StaffSweep.dropShield(blocker);
            helper.assertFalse(blocker.isUsingItem(), "the sweep knocks it down");
            helper.assertTrue(blocker.getCooldowns().isOnCooldown(blocker.getOffhandItem()), "and it can't go up again for a while");
            helper.succeed();
        });

        test("coating_accepts_katana_and_staff", 20, helper -> {
            helper.assertTrue(com.betterpvp.gadget.BladeCoating.canCoat(new ItemStack(ModItems.IRON_KATANA.get())), "the katana takes coatings");
            helper.assertTrue(com.betterpvp.gadget.BladeCoating.canCoat(new ItemStack(ModItems.IRON_STAFF.get())), "the staff takes coatings");
            for (var item : java.util.List.of(ModItems.ATOMIC_KATANA.get(), ModItems.KUNAI.get(), ModItems.SHURIKEN.get())) {
                helper.assertFalse(com.betterpvp.gadget.BladeCoating.canCoat(new ItemStack(item)), item + " doesn't");
            }
            helper.succeed();
        });

        // ------------------------------------------------------------ Torre do Vento and the ritual (Etapas I-J)
        test("wind_ritual_needs_its_altar", 40, helper -> {
            ServerPlayer player = holding(helper, ModItems.NETHERITE_KATANA.get(), Items.AIR);
            BlockPos altar = helper.absolutePos(new BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.THUNDER_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("atomic_katana"));
            helper.assertTrue(ritual != null, "the atomic katana ritual is loaded");
            dropOfferings(helper, altar, ritual);
            var result = com.betterpvp.altar.AltarRituals.tryRitual(helper.getLevel(), altar, player, InteractionHand.MAIN_HAND,
                    player.getMainHandItem());
            helper.assertTrue(result == com.betterpvp.altar.AltarRituals.Result.FAILED, "refused at another altar (" + result + ")");
            helper.assertTrue(player.getMainHandItem().is(ModItems.NETHERITE_KATANA.get()), "the katana stays a katana");
            helper.succeed();
        });

        test("altar_ritual_atomic_katana", 40, helper -> {
            ServerPlayer player = holding(helper, ModItems.NETHERITE_KATANA.get(), Items.AIR);
            ItemStack katana = player.getMainHandItem();
            katana.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 4);
            katana.enchant(enchantment(helper, ModEnchantments.SLASH), 2);
            BlockPos altar = helper.absolutePos(new BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.WIND_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("atomic_katana"));
            helper.assertTrue(ritual != null && ritual.altar().value() == com.betterpvp.registry.ModBlocks.WIND_ALTAR.get(),
                    "the ritual belongs to the Wind Altar");
            dropOfferings(helper, altar, ritual);
            var plan = com.betterpvp.altar.AltarRituals.plan(ritual, com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar));
            helper.assertTrue(plan != null, "all the offerings are on the altar");
            com.betterpvp.altar.AltarRituals.perform(helper.getLevel(), altar, player, InteractionHand.MAIN_HAND, katana, ritual, plan);
            ItemStack result = player.getMainHandItem();
            helper.assertTrue(AtomicKatana.isAtomicKatana(result), "the katana became the Atomic Katana");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS)) == 4,
                    "Sharpness stays");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, ModEnchantments.SLASH)) == 0, "Slash doesn't");
            helper.assertTrue(com.betterpvp.combat.SpecialItems.isSpecial(result), "it's a special item (announced, dropped on death)");
            helper.succeed();
        });

        // ------------------------------------------------------------ Atomic Katana (Etapa J)
        test("atomic_return_needs_a_hit", 20, helper -> {
            ServerPlayer player = holding(helper, ModItems.ATOMIC_KATANA.get(), Items.AIR);
            AtomicKatana.perform(player, 0); // nothing in front
            CombatState state = player.getData(ModAttachments.COMBAT);
            helper.assertFalse(state.atomicSlashing, "no way back without a hit");
            helper.assertTrue(state.atomicReadyAt > helper.getLevel().getGameTime(), "the cooldown starts right away");
            helper.succeed();
        });

        test("atomic_return_hits_twice", 40, helper -> {
            ServerPlayer player = holding(helper, ModItems.ATOMIC_KATANA.get(), Items.AIR);
            Husk husk = husk(helper);
            toughen(husk);
            aimAt(helper, player, husk, 4.0);
            AtomicKatana.perform(player, 0);
            float afterOut = husk.getHealth();
            helper.assertTrue(afterOut < husk.getMaxHealth(), "the way out cuts");
            helper.assertTrue(player.getData(ModAttachments.COMBAT).atomicSlashing, "the way back is coming");
            helper.runAfterDelay(AtomicKatana.returnDelay() + 2, () -> {
                helper.assertTrue(husk.getHealth() < afterOut, "the way back cuts the same target (" + afterOut + " -> " + husk.getHealth() + ")");
                helper.assertFalse(player.getData(ModAttachments.COMBAT).atomicSlashing, "done");
                helper.succeed();
            });
        });

        test("atomic_zone_locks_the_owner", 20, helper -> {
            ServerPlayer owner = holding(helper, ModItems.ATOMIC_KATANA.get(), Items.AIR);
            Vec3 spot = helper.absoluteVec(new Vec3(4.5, 1.0, 4.5));
            owner.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            AtomicKatana.openZone(owner);
            helper.assertTrue(AtomicKatana.inOwnZone(owner), "the circle is open");
            var movement = owner.getData(ModAttachments.MOVEMENT);
            helper.assertFalse(com.betterpvp.movement.MovementRules.canDash(owner, movement, 0), "no Dash out of it");
            helper.assertFalse(AtomicKatana.canSlash(owner, owner.getData(ModAttachments.COMBAT), 0), "no double slash inside");
            owner.teleportTo(spot.x + 6.0, spot.y, spot.z);
            owner.doTick();
            double distance = AtomicKatana.zone(owner).distance(owner);
            helper.assertTrue(distance <= AtomicKatana.zone(owner).radius() + 0.5, "walking out pulls it back (" + distance + ")");
            helper.assertTrue(AtomicKatana.inOwnZone(owner), "and the circle stays");
            AtomicKatana.endZone(owner);
            helper.succeed();
        });

        // The barrage: nothing during the windup, then one cut every interval, up to the cap.
        test("atomic_zone_caps_damage", 140, helper -> {
            ServerPlayer owner = holding(helper, ModItems.ATOMIC_KATANA.get(), Items.AIR);
            Vec3 spot = helper.absoluteVec(new Vec3(4.5, 1.0, 4.5));
            owner.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            Husk husk = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.HUSK, 4, 1, 6);
            toughen(husk);
            AtomicKatana.openZone(owner);
            helper.onEachTick(owner::doTick);
            int windup = com.betterpvp.config.ServerConfig.ATOMIC_ZONE_WINDUP.getAsInt();
            int maxHits = com.betterpvp.config.ServerConfig.ATOMIC_ZONE_MAX_HITS.getAsInt();
            float perCut = com.betterpvp.config.ServerConfig.ATOMIC_ZONE_HIT_DAMAGE.get().floatValue();
            helper.runAfterDelay(Math.max(1, windup - 2), () ->
                    helper.assertTrue(husk.getHealth() == husk.getMaxHealth(), "nothing during the windup"));
            helper.runAfterDelay(110, () -> {
                float taken = husk.getMaxHealth() - husk.getHealth();
                helper.assertTrue(taken > 0.0F, "the barrage cuts");
                helper.assertTrue(taken <= maxHits * perCut + 1.0E-3F, "no more than " + maxHits + " cuts (" + taken + ")");
                helper.succeed();
            });
        });

        // Nobody inside walks out: teleported past the edge (no push), it's put back and still cut.
        test("atomic_zone_keeps_others_in", 60, helper -> {
            ServerPlayer owner = holding(helper, ModItems.ATOMIC_KATANA.get(), Items.AIR);
            Vec3 spot = helper.absoluteVec(new Vec3(4.5, 1.0, 4.5));
            owner.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            Husk husk = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.HUSK, 4, 1, 6);
            toughen(husk);
            AtomicKatana.openZone(owner);
            helper.onEachTick(owner::doTick);
            int windup = com.betterpvp.config.ServerConfig.ATOMIC_ZONE_WINDUP.getAsInt();
            float[] after = new float[1];
            helper.runAfterDelay(windup + 2, () -> {
                helper.assertTrue(husk.getHealth() < husk.getMaxHealth(), "cut while inside");
                double radius = AtomicKatana.zone(owner).radius();
                husk.teleportTo(spot.x, spot.y, spot.z + radius + 2.0); // past the edge, nobody pushed it
                after[0] = husk.getHealth();
            });
            helper.runAfterDelay(windup + 30, () -> {
                double distance = AtomicKatana.zone(owner).distance(husk);
                helper.assertTrue(distance <= AtomicKatana.zone(owner).radius() + 0.5, "pulled back in (" + distance + ")");
                helper.assertTrue(husk.getHealth() < after[0], "and still cut");
                AtomicKatana.endZone(owner);
                helper.succeed();
            });
        });

        // A push out (knockback) sets it free: no pulling back, no more cuts.
        test("atomic_zone_push_frees_others", 60, helper -> {
            ServerPlayer owner = holding(helper, ModItems.ATOMIC_KATANA.get(), Items.AIR);
            Vec3 spot = helper.absoluteVec(new Vec3(4.5, 1.0, 4.5));
            owner.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            Husk husk = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.HUSK, 4, 1, 6);
            toughen(husk);
            AtomicKatana.openZone(owner);
            helper.onEachTick(owner::doTick);
            int windup = com.betterpvp.config.ServerConfig.ATOMIC_ZONE_WINDUP.getAsInt();
            float[] after = new float[1];
            double[] out = new double[1];
            helper.runAfterDelay(windup + 2, () -> {
                double radius = AtomicKatana.zone(owner).radius();
                NeoForge.EVENT_BUS.post(new LivingKnockBackEvent(husk, 1.0F, 0.0, -1.0)); // someone pushes it
                husk.teleportTo(spot.x, spot.y, spot.z + radius + 2.0);
                out[0] = AtomicKatana.zone(owner).distance(husk);
                after[0] = husk.getHealth();
            });
            helper.runAfterDelay(windup + 30, () -> {
                helper.assertTrue(AtomicKatana.zone(owner).distance(husk) >= out[0] - 0.5, "left outside");
                helper.assertTrue(husk.getHealth() == after[0], "outside, no more cuts");
                helper.assertTrue(AtomicKatana.inOwnZone(owner), "the circle goes on for the owner");
                AtomicKatana.endZone(owner);
                helper.succeed();
            });
        });

        test("atomic_zone_ends_when_owner_leaves", 20, helper -> {
            ServerPlayer owner = holding(helper, ModItems.ATOMIC_KATANA.get(), Items.AIR);
            Vec3 spot = helper.absoluteVec(new Vec3(4.5, 1.0, 4.5));
            owner.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            AtomicKatana.openZone(owner);
            NeoForge.EVENT_BUS.post(new LivingKnockBackEvent(owner, 1.0F, 1.0, 0.0)); // someone pushes it
            owner.teleportTo(spot.x + 6.0, spot.y, spot.z);
            owner.doTick();
            helper.assertFalse(AtomicKatana.inOwnZone(owner), "pushed out: the barrage ends");
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------ helpers

    /** A mock player that spends charges (not in creative). */
    private static ServerPlayer survival(GameTestHelper helper) {
        ServerPlayer player = mockPlayer(helper);
        player.getAbilities().instabuild = false;
        return player;
    }

    private static java.util.List<ThrownBlade> blades(GameTestHelper helper, ServerPlayer player) {
        return helper.getLevel().getEntitiesOfClass(ThrownBlade.class, new AABB(player.blockPosition()).inflate(32.0),
                blade -> blade.isAlive() && blade.getOwner() == player);
    }

    private static int guides(ServerPlayer player) {
        int count = 0;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(ModItems.GUIDE.get())) {
                count += inventory.getItem(i).getCount();
            }
        }
        return count;
    }

    private static int kunais(ServerPlayer player) {
        int count = 0;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(ModItems.KUNAI.get())) {
                count++;
            }
        }
        return count;
    }

    /** 100 health, so a test's cuts never kill it. */
    private static void toughen(Husk husk) {
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
        husk.setHealth(100.0F);
    }

    private SamuraiGameTests() {}
}
