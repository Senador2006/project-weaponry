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

/** GameTests: The special weapons of the altars and the Crown (v0.4.0). */
final class SpecialWeaponGameTests {
    static void register() {
        // ------------------------------------------------------------ Tridente de Sangue (v0.4.0)
        test("blood_trident_stats", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.BLOOD_TRIDENT.get(), Items.AIR);
            double damage = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            helper.assertTrue(Math.abs(damage - 10.0) < 1.0E-3, "melee damage 10 (trident 9), was " + damage);
            helper.assertTrue(player.getMainHandItem().getMaxDamage() == 500, "500 durability");
            helper.assertTrue(player.getMainHandItem().is(net.minecraft.tags.ItemTags.TRIDENT_ENCHANTABLE), "takes the trident's enchantments");
            helper.succeed();
        });

        test("blood_trident_thrown_damage", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.BLOOD_TRIDENT.get(), Items.AIR);
            Husk husk = husk(helper);
            var trident = new com.betterpvp.combat.BloodThrownTrident(helper.getLevel(), player,
                    new ItemStack(com.betterpvp.registry.ModItems.BLOOD_TRIDENT.get()));
            LivingIncomingDamageEvent event = new LivingIncomingDamageEvent(husk,
                    new DamageContainer(player.damageSources().trident(trident, player), 8.0F));
            NeoForge.EVENT_BUS.post(event);
            helper.assertTrue(Math.abs(event.getAmount() - 10.0F) < 1.0E-3, "thrown: 8 + 2, was " + event.getAmount());
            helper.succeed();
        });

        test("blood_trident_combo_and_drain", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.BLOOD_TRIDENT.get(), Items.AIR);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            Husk husk = husk(helper);
            int hits = ComboConfig.get(ComboType.BLOOD_TRIDENT).hits().get();
            for (int i = 0; i < hits; i++) {
                dealHit(helper, husk, player);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.BLOOD_TRIDENT), hits + " hits start the perk");
            helper.assertFalse(husk.hasEffect(com.betterpvp.registry.ModEffects.HEARTS_STOLEN), "the hit that completes it doesn't use it");
            player.setHealth(10.0F);
            dealHit(helper, husk, player);
            helper.assertTrue(Math.abs(husk.getMaxHealth() - 14.0F) < 1.0E-3, "the target loses 3 max hearts (max " + husk.getMaxHealth() + ")");
            helper.assertTrue(Math.abs(player.getMaxHealth() - 26.0F) < 1.0E-3, "the attacker gains them (max " + player.getMaxHealth() + ")");
            helper.assertTrue(Math.abs(player.getHealth() - 16.0F) < 1.0E-3, "and the health that comes with them (" + player.getHealth() + ")");
            helper.assertTrue(com.betterpvp.combat.Bleeding.isBleeding(husk), "the target bleeds");
            helper.assertTrue(husk.getEffect(com.betterpvp.registry.ModEffects.HEARTS_STOLEN).getDuration() == 600, "for 30 s");
            helper.assertTrue(Combos.data(player).phase(ComboType.BLOOD_TRIDENT) == Phase.RELOAD, "one use, then the Reload Time");
            husk.removeAllEffects(); // what milk does
            helper.assertTrue(husk.hasEffect(com.betterpvp.registry.ModEffects.HEARTS_STOLEN), "milk doesn't give the hearts back");
            helper.succeed();
        });

        test("blood_trident_combo_interruptible", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.BLOOD_TRIDENT.get(), Items.AIR);
            Husk husk = husk(helper);
            dealHit(helper, husk, player);
            dealHit(helper, husk, player);
            helper.assertTrue(Combos.data(player).count(ComboType.BLOOD_TRIDENT) == 2, "2 hits counted");
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(player,
                    new DamageContainer(player.damageSources().mobAttack(husk), 2.0F)));
            helper.assertTrue(Combos.data(player).count(ComboType.BLOOD_TRIDENT) == 0, "taking damage resets it");
            helper.succeed();
        });

        test("blood_trident_never_below_one_heart", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.BLOOD_TRIDENT.get(), Items.AIR);
            var chicken = helper.spawnWithNoFreeWill(EntityTypes.CHICKEN, 1, 1, 1); // 4 max health
            com.betterpvp.combat.BloodTrident.drain(player, chicken);
            helper.assertTrue(Math.abs(chicken.getMaxHealth() - 2.0F) < 1.0E-3, "a 2-heart mob keeps 1 (max " + chicken.getMaxHealth() + ")");
            helper.succeed();
        });

        test("blood_trident_no_finisher", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.BLOOD_TRIDENT.get(), Items.AIR);
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.BLOOD_TRIDENT).hits().get(); i++) {
                Combos.hit(player, ComboType.BLOOD_TRIDENT, husk);
            }
            husk.setHealth(1.0F);
            helper.assertTrue(com.betterpvp.finisher.FinisherManager.availableFinisher(player, husk) == null, "no finisher");
            helper.succeed();
        });

        test("abyss_blade_no_finisher", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.ABYSS_BLADE.get(), Items.AIR);
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.ABYSS_BLADE).hits().get(); i++) {
                Combos.hit(player, ComboType.ABYSS_BLADE, husk);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.ABYSS_BLADE), "the Fúria is on");
            husk.setHealth(1.0F);
            helper.assertTrue(com.betterpvp.finisher.FinisherManager.availableFinisher(player, husk) == null, "no finisher");
            AttackEntityEvent attack = new AttackEntityEvent(player, husk);
            NeoForge.EVENT_BUS.post(attack);
            helper.assertFalse(com.betterpvp.finisher.FinisherManager.isInFinisher(husk), "a hit starts no cutscene");
            helper.succeed();
        });

        test("altar_ritual_blood_trident", 40, helper -> {
            ServerPlayer player = holding(helper, Items.TRIDENT, Items.AIR);
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            ItemStack trident = player.getMainHandItem();
            trident.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.LOYALTY), 3);
            trident.setDamageValue(100);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.BLOOD_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("blood_trident"));
            helper.assertTrue(ritual != null, "the blood trident ritual is loaded");
            helper.assertTrue(com.betterpvp.altar.AltarRituals.plan(ritual, com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar)) == null,
                    "nothing on the altar: no ritual");
            for (var offering : ritual.offerings()) {
                ItemStack stack = new ItemStack(offering.item().items().findFirst().orElseThrow(), offering.count());
                var entity = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(),
                        altar.getX() + 0.5, altar.getY() + 1.1, altar.getZ() + 0.5, stack);
                entity.setNoGravity(true);
                entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                helper.getLevel().addFreshEntity(entity);
            }
            var plan = com.betterpvp.altar.AltarRituals.plan(ritual, com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar));
            helper.assertTrue(plan != null, "all the offerings are on the altar");
            com.betterpvp.altar.AltarRituals.perform(helper.getLevel(), altar, player, InteractionHand.MAIN_HAND, trident, ritual, plan);
            ItemStack result = player.getMainHandItem();
            helper.assertTrue(com.betterpvp.combat.BloodTrident.isBloodTrident(result), "the trident became the blood trident");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.LOYALTY)) == 3,
                    "its enchantments stay");
            helper.assertTrue(result.getDamageValue() == 0, "repaired");
            helper.assertTrue(Math.abs(player.getHealth() - (20.0F - ritual.healthCost())) < 1.0E-3, "the blood is paid (" + player.getHealth() + ")");
            helper.assertTrue(com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar).isEmpty(), "the offerings are used up");
            helper.succeed();
        });

        // ------------------------------------------------------------ Lâmina do Abismo (v0.4.0)
        test("abyss_blade_stats", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.ABYSS_BLADE.get(), Items.AIR);
            ItemStack blade = player.getMainHandItem();
            double damage = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            double speed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
            double reach = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE);
            helper.assertTrue(Math.abs(damage - 13.0) < 1.0E-3, "13 damage, was " + damage);
            helper.assertTrue(Math.abs(speed - 0.7) < 1.0E-3, "0.7 attacks/s, was " + speed);
            helper.assertTrue(Math.abs(reach - 3.5) < 1.0E-3, "3.5 reach, was " + reach);
            helper.assertTrue(blade.getMaxDamage() == 2500, "2500 durability");
            helper.assertTrue(blade.supportsEnchantment(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS)), "takes Sharpness");
            helper.assertTrue(blade.supportsEnchantment(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.FIRE_ASPECT)), "takes Fire Aspect");
            helper.assertFalse(blade.supportsEnchantment(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SWEEPING_EDGE)), "no Sweeping Edge");
            helper.assertFalse(WeaponRules.isSword(blade), "not a sword (no stab, no sword combo)");
            helper.assertTrue(com.betterpvp.backslot.BackSlot.placeOf(blade) == com.betterpvp.backslot.BackSlot.Place.BACK, "goes on the back");
            helper.succeed();
        });

        test("abyss_blade_offhand_locked", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.ABYSS_BLADE.get(), Items.SHIELD);
            helper.assertTrue(player.getOffhandItem().isEmpty(), "the shield left the off hand");
            helper.assertTrue(player.getInventory().contains(new ItemStack(Items.SHIELD)), "and went to the inventory");
            var swap = new net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent.Hands(player);
            NeoForge.EVENT_BUS.post(swap);
            helper.assertTrue(swap.isCanceled(), "F can't put the blade in the off hand");
            helper.succeed();
        });

        test("abyss_blade_sweep_full_damage", 20, helper -> {
            ServerPlayer player = mockPlayer(helper);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(com.betterpvp.registry.ModItems.ABYSS_BLADE.get()));
            net.minecraft.world.phys.Vec3 spot = helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1.0, 1.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F); // looking +Z
            player.doTick();
            Husk primary = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 3.5));
            Husk side = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(4.0, 1.0, 2.5));
            Husk otherSide = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(1.0, 1.0, 2.0));
            Husk behind = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 0.0));
            player.getData(com.betterpvp.registry.ModAttachments.COMBAT).swingStrength = 1.0F;
            com.betterpvp.combat.AbyssBlade.sweep(player, primary);
            helper.assertTrue(primary.getHealth() == primary.getMaxHealth(), "the main target is the vanilla hit's, not the sweep's");
            helper.assertTrue(side.getMaxHealth() - side.getHealth() >= 10.0F, "a target in the arc takes the full hit (" + side.getHealth() + ")");
            helper.assertTrue(otherSide.getMaxHealth() - otherSide.getHealth() >= 10.0F, "on both sides (" + otherSide.getHealth() + ")");
            helper.assertTrue(behind.getHealth() == behind.getMaxHealth(), "nothing behind the player");
            helper.succeed();
        });

        test("abyss_blade_guard", 20, helper -> {
            ItemStack blade = new ItemStack(com.betterpvp.registry.ModItems.ABYSS_BLADE.get());
            var guard = blade.get(net.minecraft.core.component.DataComponents.BLOCKS_ATTACKS);
            helper.assertTrue(guard != null, "right click guards");
            Husk husk = husk(helper);
            var melee = husk.damageSources().mobAttack(husk);
            var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(EntityTypes.ARROW, helper.getLevel());
            var shot = husk.damageSources().arrow(arrow, husk);
            helper.assertTrue(Math.abs(guard.resolveBlockedDamage(melee, 10.0F, 0.0) - 6.0F) < 1.0E-3, "60% of a hit from the front");
            helper.assertTrue(Math.abs(guard.resolveBlockedDamage(shot, 10.0F, 0.0) - 10.0F) < 1.0E-3, "all of an arrow");
            helper.assertTrue(guard.resolveBlockedDamage(melee, 10.0F, Math.PI) == 0.0F, "nothing from behind");
            helper.assertTrue(guard.disableCooldownScale() == 0.0F, "axes can't disable it");
            helper.succeed();
        });

        test("abyss_blade_low_hp_bonus", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.ABYSS_BLADE.get(), Items.AIR);
            helper.assertTrue(com.betterpvp.combat.AbyssBlade.lowHealthBonus(player) == 0.0F, "full health: +0%");
            player.setHealth(2.0F);
            helper.assertTrue(Math.abs(com.betterpvp.combat.AbyssBlade.lowHealthBonus(player) - 0.5F) < 1.0E-3, "10% health: +50%");
            Husk husk = husk(helper);
            LivingIncomingDamageEvent event = new LivingIncomingDamageEvent(husk,
                    new DamageContainer(player.damageSources().playerAttack(player), 10.0F));
            NeoForge.EVENT_BUS.post(event);
            helper.assertTrue(Math.abs(event.getAmount() - 15.0F) < 1.0E-3, "10 becomes 15, was " + event.getAmount());
            helper.succeed();
        });

        test("abyss_blade_combo_and_fury", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.ABYSS_BLADE.get(), Items.AIR);
            Husk husk = husk(helper);
            int hits = ComboConfig.get(ComboType.ABYSS_BLADE).hits().get();
            for (int i = 0; i < hits - 1; i++) {
                dealHit(helper, husk, player);
            }
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(player,
                    new DamageContainer(player.damageSources().mobAttack(husk), 2.0F)));
            helper.assertTrue(Combos.data(player).count(ComboType.ABYSS_BLADE) == hits - 1, "taking damage doesn't reset it");
            dealHit(helper, husk, player);
            helper.assertTrue(Combos.isPerkActive(player, ComboType.ABYSS_BLADE), hits + " swings start the Fúria");
            helper.assertTrue(player.hasEffect(com.betterpvp.registry.ModEffects.FURY), "the Fúria effect is on");
            LivingIncomingDamageEvent event = new LivingIncomingDamageEvent(husk,
                    new DamageContainer(player.damageSources().playerAttack(player), 10.0F));
            NeoForge.EVENT_BUS.post(event);
            helper.assertTrue(Math.abs(event.getAmount() - 13.0F) < 1.0E-3, "+30% damage, was " + event.getAmount());
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 100));
            helper.assertFalse(player.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "no Slowness during the Fúria");
            player.removeAllEffects(); // what milk does
            helper.assertTrue(player.hasEffect(com.betterpvp.registry.ModEffects.FURY), "milk doesn't calm it");
            helper.assertTrue(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE) >= 1.0,
                    "no knockback");
            player.setHealth(10.0F);
            var state = player.getData(com.betterpvp.registry.ModAttachments.COMBAT);
            state.bladeSweeping = true; // as a sweep target: only the life steal, no new sweep around
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(husk,
                    new DamageContainer(player.damageSources().playerAttack(player), 10.0F)));
            state.bladeSweeping = false;
            helper.assertTrue(Math.abs(player.getHealth() - 11.5F) < 1.0E-3, "15% life steal (" + player.getHealth() + ")");
            helper.succeed();
        });

        test("abyss_blade_fury_aftermath", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.ABYSS_BLADE.get(), Items.AIR);
            player.getFoodData().setFoodLevel(20);
            com.betterpvp.combat.AbyssBlade.exhaust(player);
            var weakness = player.getEffect(net.minecraft.world.effect.MobEffects.WEAKNESS);
            var slowness = player.getEffect(net.minecraft.world.effect.MobEffects.SLOWNESS);
            helper.assertTrue(weakness != null && weakness.getDuration() == 160 && weakness.getAmplifier() == 0, "Weakness I for 8 s");
            helper.assertTrue(slowness != null && slowness.getDuration() == 160 && slowness.getAmplifier() == 0, "Slowness I for 8 s");
            helper.assertTrue(player.getFoodData().getFoodLevel() == 14, "6 hunger points (" + player.getFoodData().getFoodLevel() + ")");
            helper.succeed();
        });

        test("abyss_blade_spin", 20, helper -> {
            ServerPlayer player = mockPlayer(helper);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(com.betterpvp.registry.ModItems.ABYSS_BLADE.get()));
            net.minecraft.world.phys.Vec3 spot = helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1.0, 2.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            player.doTick();
            Husk front = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 4.5));
            Husk behind = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 0.5));
            Husk far = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 9.0));
            com.betterpvp.combat.AbyssBlade.spin(player, 1.0F);
            helper.assertTrue(front.getHealth() < front.getMaxHealth(), "the Giro hits in front");
            helper.assertTrue(behind.getHealth() < behind.getMaxHealth(), "and behind");
            helper.assertTrue(far.getHealth() == far.getMaxHealth(), "not beyond its radius");
            helper.assertTrue(Combos.data(player).count(ComboType.ABYSS_BLADE) == 2, "it counts 2 Massacre hits ("
                    + Combos.data(player).count(ComboType.ABYSS_BLADE) + ")");
            helper.succeed();
        });

        test("altar_ritual_abyss_blade", 40, helper -> {
            ServerPlayer player = holding(helper, Items.NETHERITE_SWORD, Items.AIR);
            ItemStack sword = player.getMainHandItem();
            sword.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 5);
            sword.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SWEEPING_EDGE), 3);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.ABYSS_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("abyss_blade"));
            helper.assertTrue(ritual != null, "the abyss blade ritual is loaded");
            for (var offering : ritual.offerings()) {
                ItemStack stack = new ItemStack(offering.item().items().findFirst().orElseThrow(), offering.count());
                var entity = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(),
                        altar.getX() + 0.5, altar.getY() + 1.1, altar.getZ() + 0.5, stack);
                entity.setNoGravity(true);
                entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                helper.getLevel().addFreshEntity(entity);
            }
            var plan = com.betterpvp.altar.AltarRituals.plan(ritual, com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar));
            helper.assertTrue(plan != null, "all the offerings are on the altar");
            com.betterpvp.altar.AltarRituals.perform(helper.getLevel(), altar, player, InteractionHand.MAIN_HAND, sword, ritual, plan);
            ItemStack result = player.getMainHandItem();
            helper.assertTrue(com.betterpvp.combat.AbyssBlade.isAbyssBlade(result), "the sword became the Lâmina do Abismo");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS)) == 5,
                    "Sharpness stays");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SWEEPING_EDGE)) == 0,
                    "Sweeping Edge doesn't");
            helper.succeed();
        });

        // ------------------------------------------------------------ Rompe-Terra (v0.4.0)
        test("earthbreaker_stats", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.EARTHBREAKER.get(), Items.AIR);
            ItemStack axe = player.getMainHandItem();
            double damage = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            double speed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
            double move = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            double base = player.getAttributeBaseValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            helper.assertTrue(Math.abs(damage - 12.0) < 1.0E-3, "12 damage, was " + damage);
            helper.assertTrue(Math.abs(speed - 0.8) < 1.0E-3, "0.8 attacks/s, was " + speed);
            helper.assertTrue(Math.abs(move - base * 0.85) < 1.0E-4, "-15% movement speed (" + move + " of " + base + ")");
            helper.assertTrue(axe.getMaxDamage() == 2500, "2500 durability");
            helper.assertTrue(axe.supportsEnchantment(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS)), "takes Sharpness");
            helper.assertTrue(axe.supportsEnchantment(enchantment(helper, com.betterpvp.registry.ModEnchantments.HEAVY_SLASH)), "takes Heavy Slash");
            helper.assertFalse(axe.supportsEnchantment(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SWEEPING_EDGE)), "no Sweeping Edge");
            helper.assertFalse(WeaponRules.isAxe(axe), "not an axe for the game (no axe combo, Muralha nor axe finisher)");
            helper.assertTrue(WeaponRules.isSpecialWeapon(axe) && WeaponRules.isTwoHanded(axe), "special and two-handed");
            helper.assertTrue(WeaponRules.canChargeHeavy(player), "G charges its heavy attack (the Terremoto)");
            var weapon = axe.get(net.minecraft.core.component.DataComponents.WEAPON);
            helper.assertTrue(weapon != null && weapon.disableBlockingForSeconds() >= 5.0F, "its hits disable shields like an axe");
            helper.assertTrue(com.betterpvp.backslot.BackSlot.placeOf(axe) == com.betterpvp.backslot.BackSlot.Place.BACK, "goes on the back");
            helper.succeed();
        });

        test("earthbreaker_offhand_locked", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.EARTHBREAKER.get(), Items.SHIELD);
            helper.assertTrue(player.getOffhandItem().isEmpty(), "the shield left the off hand");
            helper.assertTrue(player.getInventory().contains(new ItemStack(Items.SHIELD)), "and went to the inventory");
            var swap = new net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent.Hands(player);
            NeoForge.EVENT_BUS.post(swap);
            helper.assertTrue(swap.isCanceled(), "F can't put it in the off hand");
            helper.succeed();
        });

        test("earthbreaker_armor_ignore", 20, helper -> {
            ServerPlayer breaker = holding(helper, com.betterpvp.registry.ModItems.EARTHBREAKER.get(), Items.AIR);
            ServerPlayer plainPlayer = holding(helper, Items.AIR, Items.AIR);
            Husk plain = husk(helper);
            Husk broken = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 3, 1, 1);
            for (Husk husk : new Husk[] {plain, broken}) {
                husk.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
                husk.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
            }
            boolean[] done = {false};
            helper.onEachTick(() -> {
                if (done[0] || plain.getArmorValue() <= 10 || broken.getArmorValue() <= 10) { // the armor applies on their tick
                    return;
                }
                done[0] = true;
                float before = plain.getHealth();
                plain.hurtServer(helper.getLevel(), plainPlayer.damageSources().playerAttack(plainPlayer), 10.0F);
                broken.hurtServer(helper.getLevel(), breaker.damageSources().playerAttack(breaker), 10.0F);
                float plainLoss = before - plain.getHealth();
                float brokenLoss = before - broken.getHealth();
                helper.assertTrue(plainLoss < 8.0F, "the netherite reduces the plain hit (" + plainLoss + ")");
                helper.assertTrue(brokenLoss > plainLoss + 0.5F, "the Rompe-Terra goes through part of the armor ("
                        + brokenLoss + " vs " + plainLoss + ")");
                helper.succeed();
            });
        });

        test("earthbreaker_no_knockback_charging", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.EARTHBREAKER.get(), Items.AIR);
            var resistance = net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE;
            helper.assertTrue(player.getAttributeValue(resistance) < 1.0, "knockback as usual when not charging");
            var state = player.getData(com.betterpvp.registry.ModAttachments.COMBAT);
            state.heavyChargeStart = helper.getLevel().getGameTime();
            player.doTick();
            helper.assertTrue(player.getAttributeValue(resistance) >= 1.0, "no knockback while charging the Terremoto");
            state.heavyChargeStart = -1;
            player.doTick();
            helper.assertTrue(player.getAttributeValue(resistance) < 1.0, "back to normal after it");
            helper.succeed();
        });

        test("earthbreaker_quake_area", 20, helper -> {
            ServerPlayer player = earthbreakerAt(helper, 2.5, 2.5);
            Husk front = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 5.0));
            Husk behind = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 0.5));
            Husk far = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 7.0));
            com.betterpvp.combat.Earthbreaker.quake(player, 1.0F, 0.5F);
            helper.assertTrue(front.getHealth() < front.getMaxHealth(), "the Terremoto hits 2.5 blocks in front");
            helper.assertTrue(behind.getHealth() < behind.getMaxHealth(), "and behind");
            helper.assertTrue(front.getDeltaMovement().y > 0.5 && behind.getDeltaMovement().y > 0.5,
                    "and throws them up (" + front.getDeltaMovement().y + ")");
            helper.assertTrue(far.getHealth() == far.getMaxHealth() && far.getDeltaMovement().y <= 0.0, "nothing 4.5 blocks away");
            helper.assertTrue(Combos.data(player).count(ComboType.EARTHBREAKER) == 2, "it counts 2 Tremor hits ("
                    + Combos.data(player).count(ComboType.EARTHBREAKER) + ")");
            helper.succeed();
        });

        test("earthbreaker_quake_disables_shields", 20, helper -> {
            ServerPlayer player = earthbreakerAt(helper, 2.5, 2.5);
            ServerPlayer blocker = mockPlayer(helper);
            blocker.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            net.minecraft.world.phys.Vec3 spot = helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 1.0, 4.5));
            blocker.snapTo(spot.x, spot.y, spot.z, 180.0F, 0.0F); // facing the player
            blocker.startUsingItem(InteractionHand.OFF_HAND);
            ItemStack shield = blocker.getOffhandItem();
            com.betterpvp.combat.Earthbreaker.quake(player, 1.0F, 0.5F);
            helper.assertFalse(blocker.getCooldowns().isOnCooldown(shield), "a half charge doesn't disable the shield");
            com.betterpvp.combat.Earthbreaker.quake(player, 1.0F, 1.0F);
            helper.assertTrue(blocker.getCooldowns().isOnCooldown(shield), "a full charge does");
            helper.assertFalse(blocker.isUsingItem(), "and lowers it");
            helper.succeed();
        });

        test("earthbreaker_dash_penalty", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.EARTHBREAKER.get(), Items.AIR);
            int normal = ServerConfig.DASH_COOLDOWN.getAsInt();
            helper.assertTrue(com.betterpvp.movement.MovementRules.dashCooldown(player) == normal * 2,
                    "double Dash cooldown with it in hand (" + com.betterpvp.movement.MovementRules.dashCooldown(player) + ")");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            helper.assertTrue(com.betterpvp.movement.MovementRules.dashCooldown(player) == normal, "normal without it");
            helper.succeed();
        });

        test("earthbreaker_combo_and_abalo", 20, helper -> {
            ServerPlayer player = earthbreakerAt(helper, 2.5, 2.5);
            Husk near = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 4.5));
            Husk far = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 7.5));
            dealHit(helper, near, player);
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(player,
                    new DamageContainer(player.damageSources().mobAttack(near), 2.0F)));
            helper.assertTrue(Combos.data(player).count(ComboType.EARTHBREAKER) == 1, "a hit counts 1 and taking damage doesn't reset it");
            com.betterpvp.combat.Earthbreaker.quake(player, 1.0F, 0.5F);
            helper.assertTrue(Combos.isPerkActive(player, ComboType.EARTHBREAKER), "a Terremoto that lands completes the Tremor");
            helper.assertTrue(far.getHealth() == far.getMaxHealth(), "5 blocks away is out of the normal Terremoto");
            com.betterpvp.combat.Earthbreaker.quake(player, 1.0F, 0.5F);
            helper.assertTrue(far.getHealth() < far.getMaxHealth(), "the Abalo reaches twice as far");
            helper.assertTrue(com.betterpvp.combat.Stun.isStunned(far) && com.betterpvp.combat.Stun.isStunned(near), "and stuns");
            helper.assertFalse(Combos.isPerkActive(player, ComboType.EARTHBREAKER), "one use");
            helper.succeed();
        });

        test("earthbreaker_no_finisher", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.EARTHBREAKER.get(), Items.AIR);
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.EARTHBREAKER).hits().get(); i++) {
                Combos.hit(player, ComboType.EARTHBREAKER, husk);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.EARTHBREAKER), "the Abalo is ready");
            husk.setHealth(1.0F);
            helper.assertTrue(com.betterpvp.finisher.FinisherManager.availableFinisher(player, husk) == null, "no finisher");
            AttackEntityEvent attack = new AttackEntityEvent(player, husk);
            NeoForge.EVENT_BUS.post(attack);
            helper.assertFalse(com.betterpvp.finisher.FinisherManager.isInFinisher(husk), "a hit starts no cutscene");
            helper.succeed();
        });

        test("altar_ritual_earthbreaker", 40, helper -> {
            ServerPlayer player = holding(helper, Items.NETHERITE_AXE, Items.AIR);
            ItemStack axe = player.getMainHandItem();
            axe.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS), 5);
            axe.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY), 5);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.EARTH_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("earthbreaker"));
            helper.assertTrue(ritual != null, "the Rompe-Terra ritual is loaded");
            for (var offering : ritual.offerings()) {
                ItemStack stack = new ItemStack(offering.item().items().findFirst().orElseThrow(), offering.count());
                var entity = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(),
                        altar.getX() + 0.5, altar.getY() + 1.1, altar.getZ() + 0.5, stack);
                entity.setNoGravity(true);
                entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                helper.getLevel().addFreshEntity(entity);
            }
            var plan = com.betterpvp.altar.AltarRituals.plan(ritual, com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar));
            helper.assertTrue(plan != null, "all the offerings are on the altar");
            com.betterpvp.altar.AltarRituals.perform(helper.getLevel(), altar, player, InteractionHand.MAIN_HAND, axe, ritual, plan);
            ItemStack result = player.getMainHandItem();
            helper.assertTrue(com.betterpvp.combat.Earthbreaker.isEarthbreaker(result), "the axe became the Rompe-Terra");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.SHARPNESS)) == 5,
                    "Sharpness stays");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY)) == 0,
                    "Efficiency (a tool's) doesn't");
            helper.succeed();
        });

        // ------------------------------------------------------------ Martelo do Trovão (v0.4.0)
        test("thunder_hammer_stats", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.THUNDER_HAMMER.get(), Items.AIR);
            ItemStack hammer = player.getMainHandItem();
            double damage = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            double speed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
            helper.assertTrue(Math.abs(damage - 8.0) < 1.0E-3, "8 damage, was " + damage);
            helper.assertTrue(Math.abs(speed - 0.6) < 1.0E-3, "0.6 attacks/s, was " + speed);
            helper.assertTrue(hammer.getMaxDamage() == 2200, "2200 durability");
            for (var key : java.util.List.of(net.minecraft.world.item.enchantment.Enchantments.DENSITY,
                    net.minecraft.world.item.enchantment.Enchantments.BREACH, net.minecraft.world.item.enchantment.Enchantments.WIND_BURST)) {
                helper.assertTrue(hammer.supportsEnchantment(enchantment(helper, key)), "takes " + key.identifier());
            }
            helper.assertTrue(hammer.getItem() instanceof net.minecraft.world.item.MaceItem, "a mace for the game (smash attack)");
            helper.assertFalse(WeaponRules.isMace(hammer), "not a mace for the mod (no chain, no mace combo)");
            helper.assertTrue(WeaponRules.isSpecialWeapon(hammer) && !WeaponRules.isTwoHanded(hammer), "special, one hand");
            helper.assertTrue(com.betterpvp.backslot.BackSlot.placeOf(hammer) == com.betterpvp.backslot.BackSlot.Place.BACK, "goes on the back");
            helper.succeed();
        });

        test("thunder_hammer_strike_no_debuff", 40, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.THUNDER_HAMMER.get(), Items.AIR);
            net.minecraft.world.entity.animal.pig.Pig pig = helper.spawnWithNoFreeWill(EntityTypes.PIG, new net.minecraft.world.phys.Vec3(2.5, 1.0, 1.5));
            aimAt(helper, player, pig, 6.0);
            float before = pig.getHealth();
            com.betterpvp.combat.ThunderHammer.strike(player);
            float strike = ServerConfig.THUNDER_STRIKE_DAMAGE.get().floatValue();
            helper.assertTrue(before - pig.getHealth() >= Math.min(before, strike) - 0.1F, "the Raio deals " + strike + " (" + (before - pig.getHealth()) + ")");
            helper.assertTrue(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "the cooldown starts");
            helper.assertTrue(Combos.data(player).count(ComboType.THUNDER_HAMMER) == 1, "it counts 1 for the Tempestade");
            helper.runAfterDelay(6, () -> {
                helper.assertTrue(pig.isAlive() && !pig.isRemoved(), "the pig is still a pig (no conversion)");
                helper.assertTrue(pig.getRemainingFireTicks() <= 0, "and isn't on fire");
                helper.assertTrue(pig.getActiveEffects().isEmpty(), "and has no effect");
                helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.ZombifiedPiglin.class,
                        pig.getBoundingBox().inflate(4.0)).isEmpty(), "no zombified piglin");
                helper.succeed();
            });
        });

        test("thunder_hammer_no_target", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.THUNDER_HAMMER.get(), Items.AIR);
            // in its own test area, at the sky: the mock players of the other tests all stand at the
            // world spawn, and one of them right on top of this one counted as a target now and then
            net.minecraft.world.phys.Vec3 spot = helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1.0, 1.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, -90.0F);
            com.betterpvp.combat.ThunderHammer.strike(player);
            helper.assertFalse(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "no target: no strike, no cooldown");
            helper.succeed();
        });

        test("thunder_hammer_tempestade_and_ira", 120, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.THUNDER_HAMMER.get(), Items.AIR);
            Husk husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 1.5));
            Husk near = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(3.7, 1.0, 1.5));
            for (Husk h : java.util.List.of(husk, near)) {
                h.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200.0);
                h.setHealth(200.0F);
                h.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            }
            Combos.hit(player, ComboType.THUNDER_HAMMER, husk);
            Combos.hit(player, ComboType.THUNDER_HAMMER, husk);
            Combos.interrupt(player, ComboType.THUNDER_HAMMER);
            helper.assertTrue(Combos.data(player).count(ComboType.THUNDER_HAMMER) == 2, "not interruptible: taking damage keeps the count");
            for (int i = 0; i < 3; i++) {
                Combos.hit(player, ComboType.THUNDER_HAMMER, husk);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.THUNDER_HAMMER), "5 hits: the Ira do Trovão");
            aimAt(helper, player, husk, 6.0);
            float before = husk.getHealth();
            com.betterpvp.combat.ThunderHammer.strike(player);
            helper.assertTrue(player.getData(com.betterpvp.registry.ModAttachments.COMBAT).thunderCharging, "the hammer charges first");
            helper.assertTrue(husk.getHealth() == before, "nothing falls while it charges");
            int bolts = ServerConfig.THUNDER_BARRAGE_BOLTS.getAsInt();
            float each = ServerConfig.THUNDER_BARRAGE_DAMAGE.get().floatValue();
            int done = ServerConfig.THUNDER_CHARGE_TICKS.getAsInt() + bolts * ServerConfig.THUNDER_BARRAGE_INTERVAL.getAsInt() + 5;
            helper.runAfterDelay(done, () -> {
                float lost = before - husk.getHealth();
                helper.assertTrue(lost >= bolts * each - 0.1F, "every bolt hits in full, through the netherite and the hurt cooldown ("
                        + lost + " of " + bolts * each + ")");
                helper.assertTrue(near.getHealth() < near.getMaxHealth(), "the enemy next to the target is struck too");
                helper.assertFalse(Combos.isPerkActive(player, ComboType.THUNDER_HAMMER), "the perk is spent");
                helper.assertFalse(player.getData(com.betterpvp.registry.ModAttachments.COMBAT).thunderCharging, "the charge is over");
                helper.succeed();
            });
        });

        test("thunder_hammer_no_finisher", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.THUNDER_HAMMER.get(), Items.AIR);
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.THUNDER_HAMMER).hits().get(); i++) {
                Combos.hit(player, ComboType.THUNDER_HAMMER, husk);
            }
            husk.setHealth(1.0F);
            helper.assertTrue(com.betterpvp.finisher.FinisherManager.availableFinisher(player, husk) == null, "no finisher");
            helper.succeed();
        });

        test("altar_ritual_thunder_hammer_needs_storm", 120, helper -> {
            ServerPlayer player = holding(helper, Items.MACE, Items.AIR);
            ItemStack mace = player.getMainHandItem();
            mace.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.DENSITY), 4);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.THUNDER_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("thunder_hammer"));
            helper.assertTrue(ritual != null && ritual.thunderOnly(), "the Martelo's ritual is loaded and needs a thunderstorm");
            player.snapTo(altar.getX() + 0.5, altar.getY(), altar.getZ() - 1.5, 0.0F, 0.0F); // near enough to be handed the result
            dropOfferings(helper, altar, ritual);
            net.minecraft.server.level.ServerLevel level = helper.getLevel();
            float rain = level.getRainLevel(1.0F);
            float thunder = level.getThunderLevel(1.0F) / Math.max(rain, 1.0E-3F);
            try {
                level.setRainLevel(0.0F);
                level.setThunderLevel(0.0F);
                var clear = com.betterpvp.altar.AltarRituals.tryRitual(level, altar, player, InteractionHand.MAIN_HAND, mace);
                helper.assertTrue(clear == com.betterpvp.altar.AltarRituals.Result.FAILED && WeaponRules.isMace(player.getMainHandItem()),
                        "clear sky: nothing happens");
                level.setRainLevel(1.0F);
                level.setThunderLevel(1.0F);
                var storm = com.betterpvp.altar.AltarRituals.tryRitual(level, altar, player, InteractionHand.MAIN_HAND, player.getMainHandItem());
                helper.assertTrue(storm == com.betterpvp.altar.AltarRituals.Result.DONE, "in a thunderstorm it's done");
            } finally {
                level.setRainLevel(rain);
                level.setThunderLevel(thunder);
            }
            // The ceremony (v1.4.0): paid already, the hammer floats over the altar until it ends.
            helper.assertTrue(player.getMainHandItem().isEmpty(), "the mace left the hand");
            helper.assertTrue(com.betterpvp.altar.AltarRituals.offeringsOn(level, altar).isEmpty(), "the offerings are used up, the result isn't one");
            var floating = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(altar).inflate(2.0), com.betterpvp.altar.AltarCeremony::isResult);
            helper.assertTrue(floating.size() == 1 && com.betterpvp.combat.ThunderHammer.isThunderHammer(floating.get(0).getItem()),
                    "the hammer already exists, over the altar");
            helper.assertTrue(player.getUUID().equals(floating.get(0).getTarget()) && floating.get(0).hasPickUpDelay(), "kept for its maker");
            helper.assertTrue(com.betterpvp.altar.AltarRituals.tryRitual(level, altar, player, InteractionHand.MAIN_HAND, new ItemStack(Items.MACE))
                    == com.betterpvp.altar.AltarRituals.Result.FAILED, "one ritual at a time");
            helper.runAfterDelay(ServerConfig.ALTAR_CEREMONY_TICKS.getAsInt() + 3, () -> {
                ItemStack result = player.getMainHandItem();
                helper.assertTrue(com.betterpvp.combat.ThunderHammer.isThunderHammer(result), "the mace became the Martelo do Trovão");
                helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.DENSITY)) == 4,
                        "Density stays");
                helper.assertTrue(floating.get(0).isRemoved() && !com.betterpvp.altar.AltarCeremony.isRunning(level, altar), "nothing left at the altar");
                helper.succeed();
            });
        });

        // ------------------------------------------------------------ Besta Sônica (v0.4.0)
        test("sonic_crossbow_stats", 20, helper -> {
            ItemStack crossbow = new ItemStack(com.betterpvp.registry.ModItems.SONIC_CROSSBOW.get());
            helper.assertTrue(crossbow.getItem() instanceof net.minecraft.world.item.CrossbowItem, "a crossbow for the game");
            helper.assertTrue(crossbow.getMaxDamage() == 1200, "1200 durability");
            for (var key : java.util.List.of(net.minecraft.world.item.enchantment.Enchantments.MULTISHOT,
                    net.minecraft.world.item.enchantment.Enchantments.PIERCING, net.minecraft.world.item.enchantment.Enchantments.QUICK_CHARGE)) {
                helper.assertTrue(crossbow.supportsEnchantment(enchantment(helper, key)), "takes " + key.identifier());
            }
            helper.assertTrue(WeaponRules.isSpecialWeapon(crossbow), "special");
            helper.assertTrue(com.betterpvp.backslot.BackSlot.placeOf(crossbow) == com.betterpvp.backslot.BackSlot.Place.BACK, "goes on the back");
            helper.succeed();
        });

        test("sonic_wave_true_damage_through_blocks", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.SONIC_CROSSBOW.get(), Items.AIR);
            Husk husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 1.5));
            husk.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            husk.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
            aimAt(helper, player, husk, 8.0);
            // a wall between them
            net.minecraft.core.BlockPos mid = net.minecraft.core.BlockPos.containing(husk.position().add(player.position()).scale(0.5));
            for (int y = 0; y < 3; y++) {
                helper.getLevel().setBlockAndUpdate(mid.above(y), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            }
            float before = husk.getHealth();
            boolean hit = com.betterpvp.combat.SonicCrossbow.wave(player, player.getViewVector(1.0F)) == husk;
            float lost = before - husk.getHealth();
            helper.assertTrue(hit && Math.abs(lost - ServerConfig.SONIC_WAVE_DAMAGE.get().floatValue()) < 0.01F,
                    "through the wall, full damage despite the netherite (" + lost + ")");
            helper.assertTrue(husk.getDeltaMovement().horizontalDistance() > 0.5, "and a strong push");
            helper.succeed();
        });

        test("sonic_crossbow_shot_becomes_wave", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.SONIC_CROSSBOW.get(), Items.AIR);
            Husk husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 1.5));
            aimAt(helper, player, husk, 8.0);
            float before = husk.getHealth();
            var first = sonicArrow(helper, player);
            helper.assertFalse(helper.getLevel().getEntity(first.getUUID()) != null, "the first shot isn't an arrow");
            helper.assertTrue(husk.getHealth() < before, "it's a wave that hits");
            helper.assertFalse(com.betterpvp.combat.SonicCrossbow.waveReady(player), "and the wave recharges");
            helper.assertTrue(Combos.data(player).count(ComboType.SONIC_CROSSBOW) == 1, "the wave that hit counts 1");
            helper.runAfterDelay(2, () -> {
                var second = sonicArrow(helper, player);
                helper.assertTrue(helper.getLevel().getEntity(second.getUUID()) != null, "meanwhile the shots are arrows");
                second.discard();
                helper.succeed();
            });
        });

        test("sonic_crossbow_combo_and_fan", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.SONIC_CROSSBOW.get(), Items.AIR);
            Husk target = husk(helper);
            Combos.hit(player, ComboType.SONIC_CROSSBOW, target);
            Combos.interrupt(player, ComboType.SONIC_CROSSBOW);
            helper.assertTrue(Combos.data(player).count(ComboType.SONIC_CROSSBOW) == 0, "interruptible");
            for (int i = 0; i < ComboConfig.get(ComboType.SONIC_CROSSBOW).hits().get(); i++) {
                Combos.hit(player, ComboType.SONIC_CROSSBOW, target);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.SONIC_CROSSBOW), "the perk is on");
            net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
            net.minecraft.world.phys.Vec3 look = new net.minecraft.world.phys.Vec3(0.0, 0.0, 1.0);
            player.snapTo(player.getX(), player.getY(), player.getZ(), 0.0F, 0.0F);
            double angle = Math.toRadians(ServerConfig.SONIC_FAN_ANGLE.get());
            java.util.List<Husk> husks = new java.util.ArrayList<>();
            for (int i = -1; i <= 1; i++) {
                net.minecraft.world.phys.Vec3 at = eye.add(look.yRot((float) (angle * i)).scale(8.0)).subtract(0.0, 1.5, 0.0);
                Husk h = helper.spawnWithNoFreeWill(EntityTypes.HUSK, helper.relativeVec(at));
                husks.add(h);
            }
            var arrow = sonicArrow(helper, player);
            helper.assertFalse(helper.getLevel().getEntity(arrow.getUUID()) != null, "the shot became waves");
            for (Husk h : husks) {
                helper.assertTrue(h.getHealth() < h.getMaxHealth(), "each wave of the fan hits its husk");
            }
            helper.assertFalse(Combos.isPerkActive(player, ComboType.SONIC_CROSSBOW), "the perk is spent");
            helper.succeed();
        });

        test("sonic_crossbow_no_finisher", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.SONIC_CROSSBOW.get(), Items.AIR);
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.SONIC_CROSSBOW).hits().get(); i++) {
                Combos.hit(player, ComboType.SONIC_CROSSBOW, husk);
            }
            husk.setHealth(1.0F);
            helper.assertTrue(com.betterpvp.finisher.FinisherManager.availableFinisher(player, husk) == null, "no finisher");
            helper.succeed();
        });

        test("altar_ritual_sonic_crossbow", 40, helper -> {
            ServerPlayer player = holding(helper, Items.CROSSBOW, Items.AIR);
            ItemStack crossbow = player.getMainHandItem();
            crossbow.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.MULTISHOT), 1);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.ECHO_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("sonic_crossbow"));
            helper.assertTrue(ritual != null, "the Besta Sônica ritual is loaded");
            dropOfferings(helper, altar, ritual);
            var plan = com.betterpvp.altar.AltarRituals.plan(ritual, com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar));
            helper.assertTrue(plan != null, "all the offerings are on the altar");
            com.betterpvp.altar.AltarRituals.perform(helper.getLevel(), altar, player, InteractionHand.MAIN_HAND, crossbow, ritual, plan);
            ItemStack result = player.getMainHandItem();
            helper.assertTrue(com.betterpvp.combat.SonicCrossbow.isSonicCrossbow(result), "the crossbow became the Besta Sônica");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.MULTISHOT)) == 1,
                    "Multishot stays");
            helper.succeed();
        });

        // ------------------------------------------------------------ Alabarda do Dragão (v0.4.0)
        test("dragon_halberd_stats", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.DRAGON_HALBERD.get(), Items.AIR);
            ItemStack halberd = player.getMainHandItem();
            double damage = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            helper.assertTrue(Math.abs(damage - 10.0) < 1.0E-3, "10 damage, was " + damage);
            helper.assertTrue(halberd.getMaxDamage() == 3000, "3000 durability");
            helper.assertTrue(halberd.has(net.minecraft.core.component.DataComponents.KINETIC_WEAPON), "it charges like a spear");
            for (var key : java.util.List.of(net.minecraft.world.item.enchantment.Enchantments.LUNGE,
                    net.minecraft.world.item.enchantment.Enchantments.SHARPNESS, net.minecraft.world.item.enchantment.Enchantments.FIRE_ASPECT)) {
                helper.assertTrue(halberd.supportsEnchantment(enchantment(helper, key)), "takes " + key.identifier());
            }
            helper.assertFalse(WeaponRules.isSpear(halberd), "not a spear for the mod (no spear combos or finisher)");
            helper.assertTrue(WeaponRules.isSpecialWeapon(halberd), "special");
            var sources = player.damageSources();
            helper.assertFalse(halberd.canBeHurtBy(sources.explosion(null, null)), "explosions don't destroy it");
            helper.assertFalse(halberd.canBeHurtBy(sources.lava()), "nor lava");
            helper.assertFalse(halberd.canBeHurtBy(sources.cactus()), "nor cactus");
            helper.succeed();
        });

        test("dragon_halberd_carga", 60, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.DRAGON_HALBERD.get(), Items.AIR);
            Husk husk = helper.spawnWithNoFreeWill(EntityTypes.HUSK, new net.minecraft.world.phys.Vec3(2.5, 1.0, 1.5));
            net.minecraft.world.phys.Vec3 spot = husk.position().add(0.0, 0.0, 1.2);
            player.snapTo(spot.x, spot.y, spot.z, 180.0F, 0.0F);
            double baseSpeed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            player.startUsingItem(InteractionHand.MAIN_HAND);
            for (int i = 0; i <= com.betterpvp.combat.DragonHalberd.START_DELAY + 1; i++) {
                player.doTick();
            }
            helper.assertTrue(com.betterpvp.combat.DragonHalberd.inCarga(player), "holding the charge starts the Carga do Dragão");
            double speed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            helper.assertTrue(speed > baseSpeed * 1.4, "faster (" + baseSpeed + " -> " + speed + ")");
            helper.assertTrue(husk.getRemainingFireTicks() > 0, "an enemy touching it catches fire");
            helper.assertTrue(com.betterpvp.combat.DragonHalberd.boosted(player), "boosted");
            helper.assertTrue(com.betterpvp.movement.MovementRules.dashDistance(player) > ServerConfig.DASH_DISTANCE.get() * 1.5,
                    "a longer Dash");
            helper.assertTrue(com.betterpvp.movement.MovementRules.dashCooldown(player) < ServerConfig.DASH_COOLDOWN.getAsInt(), "a shorter Dash cooldown");
            helper.assertTrue(com.betterpvp.movement.MovementRules.slideSpeedMultiplier(player) > 1.5, "a faster Slide");
            player.stopUsingItem();
            player.doTick();
            helper.assertFalse(com.betterpvp.combat.DragonHalberd.inCarga(player), "letting go ends it");
            helper.assertTrue(Math.abs(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) - baseSpeed) < 1.0E-6,
                    "the speed goes back");
            helper.assertTrue(com.betterpvp.movement.MovementRules.dashCooldown(player) == ServerConfig.DASH_COOLDOWN.getAsInt(), "the Dash goes back too");
            player.startUsingItem(InteractionHand.MAIN_HAND);
            for (int i = 0; i <= com.betterpvp.combat.DragonHalberd.START_DELAY + 1; i++) {
                player.doTick();
            }
            helper.assertFalse(com.betterpvp.combat.DragonHalberd.inCarga(player), "it recharges before the next one");
            helper.succeed();
        });

        test("dragon_halberd_water_puts_it_out", 40, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.DRAGON_HALBERD.get(), Items.AIR);
            player.startUsingItem(InteractionHand.MAIN_HAND);
            for (int i = 0; i <= com.betterpvp.combat.DragonHalberd.START_DELAY + 1; i++) {
                player.doTick();
            }
            helper.assertTrue(com.betterpvp.combat.DragonHalberd.inCarga(player), "the Carga starts");
            helper.getLevel().setBlockAndUpdate(player.blockPosition(), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
            for (int i = 0; i < 3; i++) {
                player.doTick();
            }
            helper.assertFalse(com.betterpvp.combat.DragonHalberd.inCarga(player), "water puts it out");
            helper.succeed();
        });

        test("dragon_halberd_revoada_and_wings", 60, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.DRAGON_HALBERD.get(), Items.AIR);
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            player.doTick(); // the chestplate's armor is applied on the tick
            Husk husk = husk(helper);
            dealHit(helper, husk, player);
            dealHit(helper, husk, player);
            Combos.interrupt(player, ComboType.DRAGON_HALBERD);
            helper.assertTrue(Combos.data(player).count(ComboType.DRAGON_HALBERD) == 2, "any hit counts, and it isn't interruptible");
            for (int i = 0; i < 3; i++) {
                dealHit(helper, husk, player);
            }
            helper.assertTrue(com.betterpvp.combat.DragonHalberd.hasWings(player), "5 hits: the Asas do Dragão");
            double armor = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
            player.doTick();
            helper.assertTrue(com.betterpvp.combat.DragonHalberd.showsWings(player), "the wings are on");
            helper.assertTrue(player.getAttributeValue(net.neoforged.neoforge.common.NeoForgeMod.GLIDING_FLIGHT) > 0.0, "it can glide");
            helper.assertTrue(player.getItemBySlot(EquipmentSlot.CHEST).is(Items.NETHERITE_CHESTPLATE)
                    && player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR) == armor, "the chestplate and its armor stay");
            net.minecraft.world.phys.Vec3 up = player.position().add(0.0, 20.0, 0.0);
            player.snapTo(up.x, up.y, up.z, 0.0F, 0.0F);
            player.setOnGround(false);
            helper.assertTrue(player.tryToStartFallFlying(), "it glides without an elytra");
            Combos.endPerkNow(player, ComboType.DRAGON_HALBERD);
            player.doTick();
            helper.assertFalse(com.betterpvp.combat.DragonHalberd.showsWings(player), "when the perk ends the wings vanish");
            helper.assertTrue(player.hasEffect(MobEffects.SLOW_FALLING), "and a player in the air falls slowly instead");
            helper.succeed();
        });

        test("dragon_halberd_wing_dash", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.DRAGON_HALBERD.get(), Items.AIR);
            com.betterpvp.movement.MovementState state = player.getData(ModAttachments.MOVEMENT);
            net.minecraft.world.phys.Vec3 up = player.position().add(0.0, 20.0, 0.0);
            player.snapTo(up.x, up.y, up.z, 0.0F, 0.0F);
            player.setOnGround(false);
            helper.assertFalse(com.betterpvp.movement.MovementRules.canWingDash(player, state, 0), "no wings: no gliding Dash");
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.DRAGON_HALBERD).hits().get(); i++) {
                Combos.hit(player, ComboType.DRAGON_HALBERD, husk);
            }
            player.doTick();
            player.setOnGround(false);
            helper.assertTrue(player.tryToStartFallFlying(), "gliding with the wings");
            helper.assertTrue(com.betterpvp.movement.MovementRules.canWingDash(player, state, 0), "the Dash works while gliding");
            helper.assertFalse(com.betterpvp.movement.MovementRules.canDash(player, state, 0), "(the normal Dash doesn't)");
            helper.succeed();
        });

        test("dragon_halberd_never_lost", 20, helper -> {
            net.minecraft.server.level.ServerLevel level = helper.getLevel();
            net.minecraft.world.phys.Vec3 at = helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2.0, 2.5));
            var item = new net.minecraft.world.entity.item.ItemEntity(level, at.x, at.y, at.z,
                    new ItemStack(com.betterpvp.registry.ModItems.DRAGON_HALBERD.get()));
            level.addFreshEntity(item);
            helper.assertTrue(item.getAge() < -30000, "on the ground it never despawns");
            com.betterpvp.combat.DragonHalberd.rescue(level.getServer(), item);
            helper.assertTrue(item.isRemoved(), "fallen into the void, it leaves");
            helper.runAfterDelay(5, () -> {
                var server = level.getServer();
                var spawnLevel = server.getLevel(server.getRespawnData().dimension());
                var found = spawnLevel.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(server.getRespawnData().pos()).inflate(2.0, 512.0, 2.0),
                        e -> com.betterpvp.combat.DragonHalberd.isDragonHalberd(e.getItem()));
                helper.assertTrue(!found.isEmpty(), "and comes back at the world spawn");
                found.forEach(net.minecraft.world.entity.Entity::discard);
                helper.succeed();
            });
        });

        test("dragon_halberd_glows_and_no_finisher", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.DRAGON_HALBERD.get(), Items.AIR);
            for (int i = 0; i < 10; i++) {
                player.doTick();
            }
            helper.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "the holder glows");
            Husk husk = husk(helper);
            for (int i = 0; i < ComboConfig.get(ComboType.DRAGON_HALBERD).hits().get(); i++) {
                Combos.hit(player, ComboType.DRAGON_HALBERD, husk);
            }
            husk.setHealth(1.0F);
            helper.assertTrue(com.betterpvp.finisher.FinisherManager.availableFinisher(player, husk) == null, "no finisher");
            helper.succeed();
        });

        test("altar_ritual_dragon_halberd", 40, helper -> {
            ServerPlayer player = holding(helper, Items.NETHERITE_SPEAR, Items.AIR);
            ItemStack spear = player.getMainHandItem();
            spear.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.LUNGE), 2);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.DRAGON_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("dragon_halberd"));
            helper.assertTrue(ritual != null, "the Alabarda ritual is loaded");
            helper.assertTrue(ritual.offerings().stream().anyMatch(o -> o.item().test(new ItemStack(Items.DRAGON_EGG))), "it takes the Dragon Egg");
            dropOfferings(helper, altar, ritual);
            var plan = com.betterpvp.altar.AltarRituals.plan(ritual, com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar));
            helper.assertTrue(plan != null, "all the offerings are on the altar");
            com.betterpvp.altar.AltarRituals.perform(helper.getLevel(), altar, player, InteractionHand.MAIN_HAND, spear, ritual, plan);
            ItemStack result = player.getMainHandItem();
            helper.assertTrue(com.betterpvp.combat.DragonHalberd.isDragonHalberd(result), "the spear became the Alabarda do Dragão");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.LUNGE)) == 2,
                    "Lunge stays");
            helper.succeed();
        });

        // ------------------------------------------------------------ special items (v0.4.0)
        test("special_items_drop_with_keep_inventory", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.EARTHBREAKER.get(), Items.AIR);
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(com.betterpvp.registry.ModItems.CROWN.get()));
            player.getInventory().add(new ItemStack(Items.DIRT, 5));
            var rules = helper.getLevel().getGameRules();
            boolean keep = rules.get(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY);
            rules.set(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY, true, helper.getLevel().getServer());
            try {
                NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(player,
                        player.damageSources().generic()));
            } finally {
                rules.set(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY, keep, helper.getLevel().getServer());
            }
            helper.assertTrue(com.betterpvp.combat.SpecialItems.carried(player).isEmpty(), "the special items left the player");
            helper.assertTrue(player.getInventory().contains(new ItemStack(Items.DIRT)), "the rest of the inventory stays");
            var drops = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    player.getBoundingBox().inflate(3.0), e -> com.betterpvp.combat.SpecialItems.isSpecial(e.getItem()));
            helper.assertTrue(drops.size() == 2, "the Rompe-Terra and the Coroa are on the ground (" + drops.size() + ")");
            helper.succeed();
        });

        test("special_items_announced", 20, helper -> {
            for (var item : java.util.List.of(com.betterpvp.registry.ModItems.GRIM_REAPER.get(), com.betterpvp.registry.ModItems.BLOOD_TRIDENT.get(),
                    com.betterpvp.registry.ModItems.ABYSS_BLADE.get(), com.betterpvp.registry.ModItems.EARTHBREAKER.get(),
                    com.betterpvp.registry.ModItems.THUNDER_HAMMER.get(), com.betterpvp.registry.ModItems.SONIC_CROSSBOW.get(),
                    com.betterpvp.registry.ModItems.DRAGON_HALBERD.get(), com.betterpvp.registry.ModItems.CROWN.get())) {
                helper.assertTrue(com.betterpvp.combat.SpecialItems.isSpecial(new ItemStack(item)), item + " is special");
            }
            helper.assertFalse(com.betterpvp.combat.SpecialItems.isSpecial(new ItemStack(Items.NETHERITE_SWORD)), "a netherite sword isn't");
            ServerPlayer killer = holding(helper, Items.IRON_SWORD, Items.AIR);
            ServerPlayer victim = holding(helper, com.betterpvp.registry.ModItems.GRIM_REAPER.get(), Items.AIR);
            var carried = com.betterpvp.combat.SpecialItems.carried(victim);
            helper.assertTrue(carried.size() == 1, "the victim carries the Ceifadora");
            var message = com.betterpvp.combat.SpecialItems.takenMessage(killer, victim, carried);
            helper.assertTrue(message.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                    && t.getKey().equals("betterpvp.special.taken") && t.getArgs().length == 3, "\"Fulano tomou a Ceifadora de Ciclano\"");
            helper.succeed();
        });

        // ------------------------------------------------------------ Ceifadora (v0.4.0)
        test("reaper_stats", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.GRIM_REAPER.get(), Items.AIR);
            ItemStack reaper = player.getMainHandItem();
            double damage = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            double speed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
            double reach = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE);
            helper.assertTrue(Math.abs(damage - 10.0) < 1.0E-3, "10 damage, was " + damage);
            helper.assertTrue(Math.abs(speed - 1.2) < 1.0E-3, "1.2 attacks/s, was " + speed);
            helper.assertTrue(Math.abs(reach - 3.5) < 1.0E-3, "3.5 reach, was " + reach);
            helper.assertTrue(reaper.getMaxDamage() == 2200, "2200 durability");
            helper.assertTrue(WeaponRules.isScythe(reaper), "a scythe (sweep, uppercut)");
            helper.assertTrue(WeaponRules.isSpecialWeapon(reaper), "a special weapon");
            helper.assertTrue(reaper.supportsEnchantment(enchantment(helper, com.betterpvp.registry.ModEnchantments.UPPERCUT)), "takes Uppercut");
            helper.assertTrue(com.betterpvp.combo.ComboEvents.meleeCombo(player) == ComboType.REAPER, "its hits count for Juízo");
            helper.succeed();
        });

        test("reaper_uppercut_bleeds", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.GRIM_REAPER.get(), Items.AIR);
            Husk husk = husk(helper);
            facing(player, husk);
            com.betterpvp.combat.Uppercut.perform(player, 0);
            helper.assertTrue(com.betterpvp.combat.Bleeding.isBleeding(husk), "the uppercut makes it bleed");
            long cooldown = player.getData(ModAttachments.COMBAT).uppercutReadyAt - helper.getLevel().getGameTime();
            helper.assertTrue(cooldown == ServerConfig.REAPER_UPPERCUT_COOLDOWN.getAsInt() && cooldown == 120,
                    "6 s cooldown (was " + cooldown + ")");
            helper.assertTrue(Combos.data(player).count(ComboType.REAPER) == 1, "the uppercut counts for Juízo");
            helper.assertTrue(com.betterpvp.combat.GrimReaper.flying(player) == 0, "no Corte Ceifador without the perk");
            helper.assertTrue(com.betterpvp.swap.Swaps.data(player).openTick[com.betterpvp.swap.SwapPair.REAP.ordinal()] <= 0,
                    "it opens no swap (Ceifa)");
            helper.succeed();
        });

        test("reaper_combo_interruptible", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.GRIM_REAPER.get(), Items.AIR);
            Husk husk = husk(helper);
            dealHit(helper, husk, player);
            dealHit(helper, husk, player);
            helper.assertTrue(Combos.data(player).count(ComboType.REAPER) == 2, "2 hits counted");
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(player,
                    new DamageContainer(player.damageSources().mobAttack(husk), 2.0F)));
            helper.assertTrue(Combos.data(player).count(ComboType.REAPER) == 0, "taking damage resets it");
            for (int i = 0; i < ComboConfig.get(ComboType.REAPER).hits().get(); i++) {
                dealHit(helper, husk, player);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.REAPER), "3 hits start the perk");
            husk.setHealth(1.0F);
            helper.assertTrue(com.betterpvp.finisher.FinisherManager.availableFinisher(player, husk) == null, "no finisher");
            helper.succeed();
        });

        test("reaper_slash_inverts", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.GRIM_REAPER.get(), Items.AIR);
            Husk husk = husk(helper);
            husk.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 1200, 1));
            husk.addEffect(new MobEffectInstance(MobEffects.SPEED, 1200, 0));
            husk.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1200, 0));
            int stolen = com.betterpvp.combat.GrimReaper.reap(player, husk);
            helper.assertTrue(stolen == 3, "3 buffs stolen (" + stolen + ")");
            helper.assertFalse(husk.hasEffect(MobEffects.STRENGTH) || husk.hasEffect(MobEffects.SPEED) || husk.hasEffect(MobEffects.RESISTANCE),
                    "the target lost its buffs");
            MobEffectInstance weakness = husk.getEffect(MobEffects.WEAKNESS);
            MobEffectInstance slowness = husk.getEffect(MobEffects.SLOWNESS);
            MobEffectInstance vulnerability = husk.getEffect(com.betterpvp.registry.ModEffects.VULNERABILITY);
            helper.assertTrue(weakness != null && weakness.getAmplifier() == 1 && weakness.getDuration() == 1200, "Strength II -> Weakness II, 60 s");
            helper.assertTrue(slowness != null && slowness.getAmplifier() == 0 && slowness.getDuration() == 1200, "Speed I -> Slowness I, 60 s");
            helper.assertTrue(vulnerability != null, "Resistance -> Vulnerabilidade");
            MobEffectInstance strength = player.getEffect(MobEffects.STRENGTH);
            helper.assertTrue(strength != null && strength.getAmplifier() == 1
                    && strength.getDuration() == ServerConfig.REAPER_STEAL_MAX_TICKS.getAsInt(), "the reaper has Strength II, 30 s at most");
            helper.assertTrue(player.hasEffect(MobEffects.SPEED), "and Speed");
            // Vulnerabilidade I: +20% damage taken.
            var event = new LivingIncomingDamageEvent(husk, new DamageContainer(player.damageSources().playerAttack(player), 10.0F));
            NeoForge.EVENT_BUS.post(event);
            helper.assertTrue(Math.abs(event.getAmount() - 12.0F) < 0.05F, "Vulnerabilidade I: +20% (" + event.getAmount() + ")");
            helper.succeed();
        });

        test("reaper_slash_extends_debuffs", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.GRIM_REAPER.get(), Items.AIR);
            Husk husk = husk(helper);
            husk.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
            husk.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 400, 1));
            husk.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 100, 0)); // (husks are immune to Poison)
            com.betterpvp.combat.GrimReaper.reap(player, husk);
            MobEffectInstance weakness = husk.getEffect(MobEffects.WEAKNESS);
            helper.assertTrue(weakness != null && weakness.getDuration() == 600 && weakness.getAmplifier() == 1,
                    "Weakness: the times add up and the higher level stays (" + weakness + ")");
            MobEffectInstance fatigue = husk.getEffect(MobEffects.MINING_FATIGUE);
            int extend = ServerConfig.REAPER_DEBUFF_EXTEND_TICKS.getAsInt();
            helper.assertTrue(fatigue != null && fatigue.getDuration() == 100 + extend, "a debuff it had gets +10 s (" + fatigue + ")");
            helper.succeed();
        });

        test("reaper_slash_steal_only", 20, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.GRIM_REAPER.get(), Items.AIR);
            Husk husk = husk(helper);
            husk.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 1));
            husk.addEffect(new MobEffectInstance(com.betterpvp.registry.ModEffects.HEARTS_GAINED, 600, 2));
            husk.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600, 0));
            int before = husk.getActiveEffects().size();
            int stolen = com.betterpvp.combat.GrimReaper.reap(player, husk);
            helper.assertTrue(stolen == 3, "3 stolen (" + stolen + ")");
            helper.assertTrue(husk.getActiveEffects().isEmpty(), "nothing left on the target and nothing in their place (had " + before + ")");
            helper.assertTrue(husk.getAbsorptionAmount() == 0.0F, "its absorption is gone");
            helper.assertTrue(player.hasEffect(MobEffects.ABSORPTION) && player.hasEffect(com.betterpvp.registry.ModEffects.HEARTS_GAINED)
                    && player.hasEffect(MobEffects.FIRE_RESISTANCE), "the reaper has them (Drained Hearts too)");
            helper.succeed();
        });

        test("reaper_slash_pierces", 40, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.GRIM_REAPER.get(), Items.AIR);
            Husk near = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 1, 1, 3);
            Husk far = helper.spawnWithNoFreeWill(EntityTypes.HUSK, 1, 1, 1);
            for (Husk husk : java.util.List.of(near, far)) {
                husk.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 600, 0));
            }
            for (int y = 1; y <= 3; y++) {
                helper.setBlock(new net.minecraft.core.BlockPos(1, y, 0), net.minecraft.world.level.block.Blocks.STONE);
            }
            facing(player, near);
            for (int i = 0; i < ComboConfig.get(ComboType.REAPER).hits().get(); i++) {
                Combos.hit(player, ComboType.REAPER, near);
            }
            helper.assertTrue(Combos.isPerkActive(player, ComboType.REAPER), "the perk is on");
            com.betterpvp.combat.Uppercut.perform(player, 0);
            helper.assertTrue(com.betterpvp.combat.GrimReaper.flying(player) == 1, "the uppercut throws the Corte Ceifador");
            helper.assertFalse(Combos.isPerkActive(player, ComboType.REAPER), "and uses the perk up");
            // 4.5 blocks to the wall: it stops there in ~4 ticks (12 blocks would take 10).
            helper.runAfterDelay(7, () -> {
                helper.assertTrue(near.hasEffect(MobEffects.WEAKNESS) && far.hasEffect(MobEffects.WEAKNESS),
                        "it goes through the first husk and reaches the second");
                helper.assertTrue(com.betterpvp.combat.GrimReaper.flying(player) == 0, "and stops at the wall");
                helper.succeed();
            });
        });

        test("altar_ritual_grim_reaper", 40, helper -> {
            ServerPlayer player = holding(helper, com.betterpvp.registry.ModItems.NETHERITE_SCYTHE.get(), Items.AIR);
            ItemStack scythe = player.getMainHandItem();
            scythe.enchant(enchantment(helper, com.betterpvp.registry.ModEnchantments.UPPERCUT), 3);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.REAPER_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("grim_reaper"));
            helper.assertTrue(ritual != null, "the Ceifadora ritual is loaded");
            for (var offering : ritual.offerings()) {
                ItemStack stack = new ItemStack(offering.item().items().findFirst().orElseThrow(), offering.count());
                var entity = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(),
                        altar.getX() + 0.5, altar.getY() + 1.1, altar.getZ() + 0.5, stack);
                entity.setNoGravity(true);
                entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                helper.getLevel().addFreshEntity(entity);
            }
            var plan = com.betterpvp.altar.AltarRituals.plan(ritual, com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar));
            helper.assertTrue(plan != null, "all the offerings are on the altar");
            com.betterpvp.altar.AltarRituals.perform(helper.getLevel(), altar, player, InteractionHand.MAIN_HAND, scythe, ritual, plan);
            ItemStack result = player.getMainHandItem();
            helper.assertTrue(com.betterpvp.combat.GrimReaper.isGrimReaper(result), "the scythe became the Ceifadora");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, com.betterpvp.registry.ModEnchantments.UPPERCUT)) == 3,
                    "Uppercut stays");
            helper.succeed();
        });

        // ------------------------------------------------------------ Coroa (v0.4.0)
        test("crown_max_hearts", 20, helper -> {
            ServerPlayer player = holding(helper, Items.AIR, Items.AIR);
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(com.betterpvp.registry.ModItems.CROWN.get()));
            player.doTick();
            helper.assertTrue(player.getMaxHealth() == 40.0F, "20 hearts with the crown on (max " + player.getMaxHealth() + ")");
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(player.getHealth() == 40.0F, "the new hearts come in full (" + player.getHealth() + ")");
                player.removeAllEffects(); // milk
                helper.assertTrue(player.getMaxHealth() == 40.0F, "milk doesn't take them");
                player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                player.doTick();
                helper.assertTrue(player.getMaxHealth() == 20.0F && player.getHealth() <= 20.0F,
                        "taking it off: back to 10 hearts (" + player.getHealth() + "/" + player.getMaxHealth() + ")");
                helper.succeed();
            });
        });

        test("crown_protects_like_netherite", 20, helper -> {
            ServerPlayer player = holding(helper, Items.AIR, Items.AIR);
            var attributes = java.util.List.of(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR,
                    net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS,
                    net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
            player.doTick();
            java.util.List<Double> netherite = attributes.stream().map(player::getAttributeValue).toList();
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(com.betterpvp.registry.ModItems.CROWN.get()));
            player.doTick();
            java.util.List<Double> crown = attributes.stream().map(player::getAttributeValue).toList();
            helper.assertTrue(netherite.equals(crown) && netherite.get(0) > 0.0, "armor, toughness and knockback resistance: "
                    + netherite + " with the netherite helmet, " + crown + " with the crown");
            helper.assertTrue(new ItemStack(com.betterpvp.registry.ModItems.CROWN.get()).getMaxDamage()
                    == new ItemStack(Items.NETHERITE_HELMET).getMaxDamage(), "and the same durability");
            helper.runAfterDelay(3, () -> {
                // Every hit wears it down, which vanilla sees as new equipment: the hearts must not flicker nor refill.
                player.setHealth(33.0F);
                player.getItemBySlot(EquipmentSlot.HEAD).setDamageValue(10);
                player.doTick();
                helper.runAfterDelay(3, () -> {
                    helper.assertTrue(player.getMaxHealth() == 40.0F && player.getHealth() == 33.0F,
                            "a worn crown keeps the hearts as they were (" + player.getHealth() + "/" + player.getMaxHealth() + ")");
                    helper.succeed();
                });
            });
        });

        test("crown_enchants_like_a_helmet", 20, helper -> {
            ItemStack crown = new ItemStack(com.betterpvp.registry.ModItems.CROWN.get());
            ItemStack helmet = new ItemStack(Items.NETHERITE_HELMET);
            var enchantments = helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
            enchantments.listElements().forEach(enchantment -> helper.assertTrue(
                    crown.supportsEnchantment(enchantment) == helmet.supportsEnchantment(enchantment)
                            && crown.isPrimaryItemFor(enchantment) == helmet.isPrimaryItemFor(enchantment),
                    "the same enchantments as a netherite helmet: " + enchantment.getRegisteredName()));
            helper.assertTrue(crown.supportsEnchantment(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.PROTECTION)),
                    "Protection goes on it");
            helper.assertTrue(crown.isEnchantable() && crown.get(net.minecraft.core.component.DataComponents.ENCHANTABLE)
                    .equals(helmet.get(net.minecraft.core.component.DataComponents.ENCHANTABLE)), "and so does the enchanting table");
            helper.assertTrue(crown.isValidRepairItem(new ItemStack(Items.NETHERITE_INGOT)), "netherite repairs it");
            helper.assertTrue(!crown.is(net.minecraft.tags.ItemTags.TRIMMABLE_ARMOR), "but it takes no trims");
            helper.succeed();
        });

        test("crown_speed", 20, helper -> {
            ServerPlayer player = holding(helper, Items.AIR, Items.AIR);
            double base = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(com.betterpvp.registry.ModItems.CROWN.get()));
            player.doTick();
            double worn = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            helper.assertTrue(Math.abs(worn - base * 1.2) < 1.0E-6, "Speed I: +20% (" + base + " -> " + worn + ")");
            player.removeAllEffects(); // milk
            helper.assertTrue(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) == worn,
                    "milk doesn't take it");
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
            player.doTick();
            helper.assertTrue(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) == base,
                    "it ends with the crown off");
            helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                    && com.betterpvp.registry.ModItems.CROWN.get().getDefaultInstance().get(net.minecraft.core.component.DataComponents.EQUIPPABLE)
                            .slot() == EquipmentSlot.HEAD, "it goes on the head");
            helper.succeed();
        });

        test("altar_ritual_crown", 40, helper -> {
            ServerPlayer player = holding(helper, Items.GOLDEN_HELMET, Items.AIR);
            ItemStack helmet = player.getMainHandItem();
            helmet.enchant(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.PROTECTION), 4);
            helmet.setDamageValue(30);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.ROYAL_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("crown"));
            helper.assertTrue(ritual != null, "the Coroa ritual is loaded");
            for (var offering : ritual.offerings()) {
                ItemStack stack = new ItemStack(offering.item().items().findFirst().orElseThrow(), offering.count());
                var entity = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(),
                        altar.getX() + 0.5, altar.getY() + 1.1, altar.getZ() + 0.5, stack);
                entity.setNoGravity(true);
                entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                helper.getLevel().addFreshEntity(entity);
            }
            var plan = com.betterpvp.altar.AltarRituals.plan(ritual, com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar));
            helper.assertTrue(plan != null, "all the offerings are on the altar");
            com.betterpvp.altar.AltarRituals.perform(helper.getLevel(), altar, player, InteractionHand.MAIN_HAND, helmet, ritual, plan);
            ItemStack result = player.getMainHandItem();
            helper.assertTrue(com.betterpvp.item.CrownItem.isCrown(result), "the golden helmet became the Coroa");
            helper.assertTrue(result.getEnchantments().getLevel(enchantment(helper, net.minecraft.world.item.enchantment.Enchantments.PROTECTION)) == 4,
                    "the helmet's enchantments carry over");
            helper.assertTrue(result.getDamageValue() == 0, "no leftover damage");
            helper.succeed();
        });

        test("altar_rituals_need_their_altar", 20, helper -> {
            var rituals = com.betterpvp.altar.AltarRituals.all();
            helper.assertTrue(rituals.get(id("blood_trident")).altar().value() == com.betterpvp.registry.ModBlocks.BLOOD_ALTAR.get(),
                    "Tridente de Sangue: Altar de Sangue");
            helper.assertTrue(rituals.get(id("grim_reaper")).altar().value() == com.betterpvp.registry.ModBlocks.REAPER_ALTAR.get(),
                    "Ceifadora: Altar do Ceifador");
            helper.assertTrue(rituals.get(id("abyss_blade")).altar().value() == com.betterpvp.registry.ModBlocks.ABYSS_ALTAR.get(),
                    "Lâmina do Abismo: Altar do Abismo");
            helper.assertTrue(rituals.get(id("crown")).altar().value() == com.betterpvp.registry.ModBlocks.ROYAL_ALTAR.get(),
                    "Coroa: Altar Real");
            helper.assertTrue(rituals.get(id("earthbreaker")).altar().value() == com.betterpvp.registry.ModBlocks.EARTH_ALTAR.get(),
                    "Rompe-Terra: Altar da Terra");
            // The Lâmina's ritual, everything ready, at the Altar de Sangue: nothing happens.
            ServerPlayer player = holding(helper, Items.NETHERITE_SWORD, Items.AIR);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            helper.getLevel().setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.BLOOD_ALTAR.get().defaultBlockState());
            for (var offering : rituals.get(id("abyss_blade")).offerings()) {
                ItemStack stack = new ItemStack(offering.item().items().findFirst().orElseThrow(), offering.count());
                var entity = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(),
                        altar.getX() + 0.5, altar.getY() + 1.1, altar.getZ() + 0.5, stack);
                entity.setNoGravity(true);
                entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                helper.getLevel().addFreshEntity(entity);
            }
            var result = com.betterpvp.altar.AltarRituals.tryRitual(helper.getLevel(), altar, player, InteractionHand.MAIN_HAND,
                    player.getMainHandItem());
            helper.assertTrue(result == com.betterpvp.altar.AltarRituals.Result.FAILED, "the wrong altar refuses it (" + result + ")");
            helper.assertTrue(player.getMainHandItem().is(Items.NETHERITE_SWORD), "the sword stays a sword");
            helper.assertTrue(com.betterpvp.altar.AltarRituals.offeringsOn(helper.getLevel(), altar).size()
                    == rituals.get(id("abyss_blade")).offerings().size(), "and the offerings stay");
            helper.succeed();
        });

        test("crown_swap_doesnt_heal", 30, helper -> {
            ServerPlayer player = holding(helper, Items.AIR, Items.AIR);
            ItemStack crown = new ItemStack(com.betterpvp.registry.ModItems.CROWN.get());
            player.setItemSlot(EquipmentSlot.HEAD, crown.copy());
            player.doTick();
            helper.runAfterDelay(3, () -> {
                player.setHealth(30.0F);
                player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                player.doTick();
                helper.assertTrue(player.getHealth() == 20.0F, "off: 30 -> 20 (" + player.getHealth() + ")");
                player.setItemSlot(EquipmentSlot.HEAD, crown.copy());
                player.doTick();
                helper.runAfterDelay(3, () -> {
                    helper.assertTrue(player.getHealth() == 30.0F, "on again right away: only the 10 it took come back ("
                            + player.getHealth() + ")");
                    helper.succeed();
                });
            });
        });

        test("altar_ceremony_waits_for_its_maker", 120, helper -> {
            ServerPlayer player = holding(helper, Items.TRIDENT, Items.AIR);
            net.minecraft.core.BlockPos altar = helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2));
            net.minecraft.server.level.ServerLevel level = helper.getLevel();
            level.setBlockAndUpdate(altar, com.betterpvp.registry.ModBlocks.BLOOD_ALTAR.get().defaultBlockState());
            var ritual = com.betterpvp.altar.AltarRituals.all().get(id("blood_trident"));
            player.snapTo(altar.getX() + 0.5, altar.getY(), altar.getZ() - 1.5, 0.0F, 0.0F);
            dropOfferings(helper, altar, ritual);
            var plan = com.betterpvp.altar.AltarRituals.plan(ritual, com.betterpvp.altar.AltarRituals.offeringsOn(level, altar));
            com.betterpvp.altar.AltarCeremony.start(level, altar, player, InteractionHand.MAIN_HAND, player.getMainHandItem(), ritual, plan, 20);
            for (int slot = 0; slot < 36; slot++) {
                player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64)); // no room for it
            }
            helper.runAfterDelay(24, () -> {
                var floating = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(altar).inflate(2.0), com.betterpvp.altar.AltarCeremony::isResult);
                helper.assertTrue(floating.size() == 1 && com.betterpvp.combat.BloodTrident.isBloodTrident(floating.get(0).getItem()),
                        "with a full inventory it stays over the altar");
                helper.assertFalse(floating.get(0).hasPickUpDelay(), "and can be picked up");
                floating.get(0).discard();
                helper.succeed();
            });
        });

    }

    private SpecialWeaponGameTests() {}
}
