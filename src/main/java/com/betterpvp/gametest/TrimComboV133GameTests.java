package com.betterpvp.gametest;

import static com.betterpvp.gametest.GameTestSupport.*;
import static com.betterpvp.gametest.TrimGameTests.piece;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.loot.AddRareDropModifier;
import com.betterpvp.trim.CopycatAbility;
import com.betterpvp.trim.CopycatPowers;
import com.betterpvp.trim.HorseGamblerAbility;
import com.betterpvp.trim.HorseRace;
import com.betterpvp.trim.InfernoAbility;
import com.betterpvp.trim.ServerTrims;
import com.betterpvp.trim.TrimSets;
import com.betterpvp.trim.TrimState;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * GameTests of v1.3.3: the Horse Gambler (the pick, the bets, the riders, the debuffs and a duel
 * won), the Copycat (a creeper's blast that spares the player, a player's combination, a player's
 * effects, a cow's nothing) and the rare drops.
 */
final class TrimComboV133GameTests {
    private static final Item[] IRON = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};

    static void register() {
        // The gambler rigs 3 to win and 1 to come last; one bet on each kind; the right one rides
        // and loses the duel; the gambler gets its recharge back and one more Speed level.
        test("trim_combo_horse_gambler", 20, helper -> {
            double radius = ServerConfig.HORSE_GAMBLER_RADIUS.get();
            ServerConfig.HORSE_GAMBLER_RADIUS.set(3.0); // only this test's players bet
            ServerPlayer gambler = mockPlayer(helper, "bpvp-gambler");
            wearCombo(helper, gambler, horseGambler());
            ServerTrims.tick(gambler);
            Vec3 spot = helper.absoluteVec(new Vec3(1.5, 1.0, 1.5));
            gambler.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            ServerPlayer right = mockPlayer(helper, "bpvp-bet-right");
            ServerPlayer wrong = mockPlayer(helper, "bpvp-bet-wrong");
            ServerPlayer last = mockPlayer(helper, "bpvp-bet-last");
            right.snapTo(spot.x + 1.5, spot.y, spot.z, 0.0F, 0.0F);
            wrong.snapTo(spot.x - 1.5, spot.y, spot.z, 0.0F, 0.0F);
            last.snapTo(spot.x, spot.y, spot.z + 1.5, 0.0F, 0.0F);
            HorseRace race = null;
            try {
                helper.assertTrue(ServerTrims.activate(gambler), "Horse Gambler");
                race = HorseRace.of(gambler);
                helper.assertTrue(race != null && race.phaseName().equals("PICK"), "the pick screen opens");
                helper.assertTrue(new HorseGamblerAbility().refusal(gambler) != null, "one race at a time");
                helper.assertFalse(race.pick(gambler, 2, 2), "the winner can't also be the last");
                helper.assertTrue(race.pick(gambler, 2, 0), "the gambler rigs it");
                helper.assertTrue(race.phaseName().equals("BET"), "the others bet");
                helper.assertTrue(race.bet(right.getUUID()) == -1 && race.bet(wrong.getUUID()) == -1 && race.bet(last.getUUID()) == -1,
                        "the 3 players around bet");
                race.pick(right, 2, -1);
                race.pick(wrong, 1, -1);
                race.pick(last, 0, -1);
                helper.assertTrue(race.phaseName().equals("RUN"), "all bets in: the race runs");
                int[] order = race.order();
                helper.assertTrue(order[0] == 2 && order[3] == 0, "rigged: 3 wins, 1 comes last");

                race.hurry();
                HorseRace.tickAll();
                helper.assertTrue(race.phaseName().equals("RIDE"), "the finish");
                for (ServerPlayer rider : new ServerPlayer[] {gambler, right}) {
                    Entity vehicle = rider.getVehicle();
                    helper.assertTrue(vehicle instanceof Horse horse && horse.entityTags().contains(HorseRace.HORSE_TAG), rider.getScoreboardName() + " rides");
                    MobEffectInstance speed = ((Horse) vehicle).getEffect(MobEffects.SPEED);
                    helper.assertTrue(speed != null && speed.getAmplifier() == 2, "the horse has Speed III");
                    ItemStack spear = spear(rider);
                    helper.assertTrue(!spear.isEmpty() && spear.getEnchantments().getLevel(enchantment(helper, Enchantments.SHARPNESS)) == 5,
                            "a spear with Sharpness V");
                }
                MobEffectInstance minor = wrong.getEffect(MobEffects.SLOWNESS);
                helper.assertTrue(minor != null && minor.getAmplifier() == 0 && wrong.hasEffect(MobEffects.WEAKNESS), "a wrong bet: Slowness I and Weakness");
                MobEffectInstance major = last.getEffect(MobEffects.SLOWNESS);
                helper.assertTrue(major != null && major.getAmplifier() == 2 && last.hasEffect(MobEffects.DARKNESS), "the last horse: Slowness III and Darkness");
                helper.assertFalse(wrong.isPassenger() || last.isPassenger(), "the losers don't ride");

                long endBefore = ServerTrims.state(gambler).activeEnd;
                NeoForge.EVENT_BUS.post(new LivingDeathEvent(right, gambler.damageSources().playerAttack(gambler)));
                helper.assertTrue(race.speedLevel(gambler.getUUID()) == 4, "the duel won: Speed IV");
                helper.assertTrue(ServerTrims.state(gambler).activeEnd >= endBefore, "and the ride again");
                helper.assertFalse(race.isRiding(right.getUUID()), "the fallen rider's horse goes");
                helper.assertTrue(spear(right).isEmpty(), "and its spear");

                ServerTrims.end(gambler);
                long now = helper.getLevel().getGameTime();
                helper.assertTrue(ServerTrims.state(gambler).readyAt(HorseGamblerAbility.ID) <= now, "the recharge came back");
                helper.assertFalse(gambler.isPassenger(), "the gambler gets off at the end");
                helper.assertTrue(spear(gambler).isEmpty(), "and gives the spear back");
            } finally {
                ServerConfig.HORSE_GAMBLER_RADIUS.set(radius);
                ServerTrims.end(gambler);
            }
            helper.succeed();
        });

        // Called off before the finish (the ability ends): nobody gets anything.
        test("trim_combo_horse_gambler_cancel", 20, helper -> {
            ServerPlayer gambler = mockPlayer(helper, "bpvp-gambler-2");
            wearCombo(helper, gambler, horseGambler());
            ServerTrims.tick(gambler);
            helper.assertTrue(ServerTrims.activate(gambler), "Horse Gambler");
            HorseRace race = HorseRace.of(gambler);
            helper.assertTrue(race != null, "a race");
            ServerTrims.end(gambler);
            helper.assertTrue(HorseRace.of(gambler) == null && HorseRace.byId(race.id()) == null, "called off");
            helper.assertFalse(gambler.isPassenger(), "no horse");
            helper.succeed();
        });

        // Copycat: nothing to copy at first; a creeper's blast that spares the player; a player's
        // combination (the Inferno, seen as running); a player's effects; a cow's nothing.
        test("trim_combo_copycat", 20, helper -> {
            ServerPlayer player = mockPlayer(helper, "bpvp-copycat");
            wearCombo(helper, player, new Object[][] {{TrimPatterns.RAISER, TrimMaterials.IRON}, {TrimPatterns.SILENCE, TrimMaterials.DIAMOND},
                    {TrimPatterns.SENTRY, TrimMaterials.REDSTONE}, {TrimPatterns.COAST, TrimMaterials.GOLD}});
            ServerTrims.tick(player);
            Vec3 spot = helper.absoluteVec(new Vec3(1.5, 1.0, 1.5));
            player.snapTo(spot.x, spot.y, spot.z, 0.0F, 0.0F);
            TrimState state = ServerTrims.state(player);
            CopycatAbility.remember(player, null);
            helper.assertFalse(ServerTrims.activate(player), "nothing killed yet: nothing to copy");

            Creeper creeper = helper.spawnWithNoFreeWill(EntityTypes.CREEPER, 1, 1, 1);
            CopycatAbility.Copy fromCreeper = CopycatAbility.copyOf(creeper);
            helper.assertTrue(fromCreeper instanceof CopycatAbility.PowerCopy power && power.power() == CopycatPowers.CREEPER, "a creeper leaves its blast");
            creeper.discard();
            CopycatAbility.remember(player, fromCreeper);
            Husk husk = husk(helper);
            husk.snapTo(spot.x + 2.0, spot.y, spot.z, 0.0F, 0.0F);
            float huskHealth = husk.getHealth();
            float health = player.getHealth();
            helper.assertTrue(ServerTrims.activate(player), "the copied blast");
            helper.assertTrue(player.getHealth() == health, "it spares the player (" + player.getHealth() + ")");
            helper.assertTrue(husk.getHealth() < huskHealth, "and hurts the husk");
            helper.assertTrue(state.readyAt(CopycatAbility.ID) > helper.getLevel().getGameTime(), "the Copycat's recharge");
            husk.discard();

            ServerPlayer victim = mockPlayer(helper, "bpvp-copycat-victim");
            wearCombo(helper, victim, new Object[][] {{TrimPatterns.RIB, TrimMaterials.REDSTONE}, {TrimPatterns.RIB, TrimMaterials.REDSTONE},
                    {TrimPatterns.RIB, TrimMaterials.GOLD}, {TrimPatterns.SILENCE, TrimMaterials.GOLD}});
            NeoForge.EVENT_BUS.post(new LivingDeathEvent(victim, player.damageSources().playerAttack(player)));
            helper.assertTrue(CopycatAbility.lastKill(player) instanceof CopycatAbility.AbilityCopy copy && copy.id().equals(InfernoAbility.ID),
                    "the kill is remembered: the Inferno");
            state.cooldowns.clear();
            helper.assertTrue(ServerTrims.activate(player), "the copied Inferno");
            helper.assertTrue(ServerTrims.isActive(player, InfernoAbility.ID) && ServerTrims.isActive(player, CopycatAbility.ID),
                    "it runs as the Inferno, in the Copycat");
            MobEffectInstance strength = player.getEffect(MobEffects.STRENGTH);
            helper.assertTrue(strength != null && strength.getAmplifier() == 1, "with the Inferno's Strength II");
            ServerTrims.end(player);
            helper.assertFalse(ServerTrims.isActive(player, InfernoAbility.ID), "not after it ends");

            for (var slot : TrimSets.ARMOR) {
                victim.setItemSlot(slot, ItemStack.EMPTY);
            }
            victim.addEffect(new MobEffectInstance(MobEffects.SPEED, 400, 1));
            victim.addEffect(new MobEffectInstance(MobEffects.POISON, 400, 0));
            CopycatAbility.remember(player, CopycatAbility.copyOf(victim));
            state.cooldowns.clear();
            player.removeAllEffects();
            helper.assertTrue(ServerTrims.activate(player), "the copied effects");
            MobEffectInstance speed = player.getEffect(MobEffects.SPEED);
            helper.assertTrue(speed != null && speed.getAmplifier() == 1, "Speed II, as the victim had");
            helper.assertFalse(player.hasEffect(MobEffects.POISON), "only the good ones");

            var cow = helper.spawnWithNoFreeWill(EntityTypes.COW, 1, 1, 1);
            NeoForge.EVENT_BUS.post(new LivingDeathEvent(cow, player.damageSources().playerAttack(player)));
            cow.discard();
            state.cooldowns.clear();
            helper.assertTrue(CopycatAbility.lastKill(player) instanceof CopycatAbility.NothingCopy, "a cow has no power");
            helper.assertFalse(ServerTrims.activate(player), "and nothing is spent");
            helper.assertTrue(state.readyAt(CopycatAbility.ID) <= helper.getLevel().getGameTime(), "no recharge");
            helper.succeed();
        });

        // Rare drops: the 3 files load; a Heavy Core and a trident at the configured chance.
        test("rare_drops_loot", 20, helper -> {
            var level = helper.getLevel();
            var ops = level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
            for (String name : java.util.List.of("rare_trial_heavy_core", "rare_ominous_heavy_core", "rare_drowned_trident")) {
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
            LootContext context = new LootContext.Builder(new LootParams.Builder(level).create(LootContextParamSets.EMPTY)).create(java.util.Optional.empty());
            LootItemCondition[] none = new LootItemCondition[0];
            double core = ServerConfig.TRIAL_HEAVY_CORE_CHANCE.get();
            double trident = ServerConfig.DROWNED_TRIDENT_CHANCE.get();
            try {
                ServerConfig.TRIAL_HEAVY_CORE_CHANCE.set(1.0);
                ServerConfig.DROWNED_TRIDENT_CHANCE.set(1.0);
                var cores = new AddRareDropModifier(none, 0, AddRareDropModifier.Kind.TRIAL_HEAVY_CORE).apply(new ObjectArrayList<>(), context);
                helper.assertTrue(cores.size() == 1 && cores.get(0).is(Items.HEAVY_CORE), "a Heavy Core (" + cores + ")");
                var drowned = new AddRareDropModifier(none, 0, AddRareDropModifier.Kind.DROWNED_TRIDENT);
                var tridents = drowned.apply(new ObjectArrayList<>(), context);
                helper.assertTrue(tridents.size() == 1 && tridents.get(0).is(Items.TRIDENT) && tridents.get(0).getDamageValue() > 0, "a worn trident (" + tridents + ")");
                ObjectArrayList<ItemStack> already = new ObjectArrayList<>();
                already.add(new ItemStack(Items.TRIDENT));
                helper.assertTrue(drowned.apply(already, context).size() == 1, "never a second one");
                ServerConfig.TRIAL_HEAVY_CORE_CHANCE.set(0.0);
                helper.assertTrue(new AddRareDropModifier(none, 0, AddRareDropModifier.Kind.TRIAL_HEAVY_CORE).apply(new ObjectArrayList<>(), context).isEmpty(),
                        "0% adds nothing");
            } finally {
                ServerConfig.TRIAL_HEAVY_CORE_CHANCE.set(core);
                ServerConfig.DROWNED_TRIDENT_CHANCE.set(trident);
            }
            helper.succeed();
        });
    }

    private static Object[][] horseGambler() {
        return new Object[][] {{TrimPatterns.TIDE, TrimMaterials.GOLD}, {TrimPatterns.VEX, TrimMaterials.GOLD},
                {TrimPatterns.FLOW, TrimMaterials.GOLD}, {TrimPatterns.COAST, TrimMaterials.GOLD}};
    }

    private static ItemStack spear(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (HorseRace.isSpear(inventory.getItem(slot))) {
                return inventory.getItem(slot);
            }
        }
        return ItemStack.EMPTY;
    }

    /** Puts on iron armor with {pattern, material} per piece (helmet to boots). */
    @SuppressWarnings("unchecked")
    private static void wearCombo(GameTestHelper helper, ServerPlayer player, Object[][] pieces) {
        for (int i = 0; i < TrimSets.ARMOR.length; i++) {
            player.setItemSlot(TrimSets.ARMOR[i], piece(helper, IRON[i], (ResourceKey<TrimPattern>) pieces[i][0],
                    (ResourceKey<TrimMaterial>) pieces[i][1]));
        }
    }

    private TrimComboV133GameTests() {}
}
