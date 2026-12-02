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

/** GameTests: The altar structures (v0.4.0) and the Bússola do Altar (v1.1.0). */
final class AltarGameTests {
    static void register() {
        // ------------------------------------------------------------ altar structures (v0.4.0)
        test("altar_structures_registered", 20, helper -> {
            var access = helper.getLevel().registryAccess();
            var structures = access.lookupOrThrow(Registries.STRUCTURE);
            var sets = access.lookupOrThrow(Registries.STRUCTURE_SET);
            var pools = access.lookupOrThrow(Registries.TEMPLATE_POOL);
            for (String name : ALTAR_STRUCTURES.keySet()) {
                helper.assertTrue(structures.get(ResourceKey.create(Registries.STRUCTURE, id(name))).isPresent(), name + ": structure");
                helper.assertTrue(sets.get(ResourceKey.create(Registries.STRUCTURE_SET, id(name))).isPresent(), name + ": structure set");
                helper.assertTrue(pools.get(ResourceKey.create(Registries.TEMPLATE_POOL, id(name))).isPresent(), name + ": template pool");
                helper.assertTrue(helper.getLevel().getStructureManager().get(id(name)).isPresent(), name + ": the NBT loads");
                var structure = structures.getOrThrow(ResourceKey.create(Registries.STRUCTURE, id(name))).value();
                helper.assertTrue(structure.biomes().size() > 0, name + ": has biomes");
            }
            helper.succeed();
        });

        // Generates each altar structure for real (what /place structure does), far from the other
        // tests, and finds its altar in the result. Only the biome and the spacing aren't covered.
        int[] spot = {0};
        for (var entry : ALTAR_STRUCTURES.entrySet()) {
            int offset = 2000 + 200 * spot[0]++;
            test("altar_structure_generates_" + entry.getKey(), 20, helper -> {
                net.minecraft.server.level.ServerLevel level = helper.getLevel();
                var holder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                        .getOrThrow(ResourceKey.create(Registries.STRUCTURE, id(entry.getKey())));
                net.minecraft.core.BlockPos origin = helper.absolutePos(net.minecraft.core.BlockPos.ZERO).offset(offset, 0, offset);
                var generator = level.getChunkSource().getGenerator();
                var start = holder.value().generate(holder, level.dimension(), level.registryAccess(), generator,
                        generator.getBiomeSource(), level.getChunkSource().randomState(), level.getStructureManager(), level.getSeed(),
                        net.minecraft.world.level.ChunkPos.containing(origin), 0, level, biome -> true);
                helper.assertTrue(start.isValid(), entry.getKey() + ": the structure starts");
                var box = start.getBoundingBox();
                for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                    for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                        level.getChunk(cx, cz); // load it
                        var chunk = new net.minecraft.world.level.ChunkPos(cx, cz);
                        start.placeInChunk(level, level.structureManager(), generator, level.getRandom(),
                                new net.minecraft.world.level.levelgen.structure.BoundingBox(chunk.getMinBlockX(), level.getMinY(),
                                        chunk.getMinBlockZ(), chunk.getMaxBlockX(), level.getMaxY() + 1, chunk.getMaxBlockZ()), chunk);
                    }
                }
                int altars = 0;
                for (var pos : net.minecraft.core.BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                    if (level.getBlockState(pos).is(entry.getValue().get())) {
                        altars++;
                    }
                }
                helper.assertTrue(altars == 1, entry.getKey() + ": one altar placed in " + box + " (found " + altars + ")");
                helper.succeed();
            });
        }

        for (var entry : ALTAR_STRUCTURES.entrySet()) {
            test("altar_structure_has_" + entry.getKey(), 20, helper -> {
                var template = helper.getLevel().getStructureManager().get(id(entry.getKey())).orElseThrow();
                var found = template.filterBlocks(net.minecraft.core.BlockPos.ZERO,
                        new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(), entry.getValue().get());
                helper.assertTrue(!found.isEmpty(), entry.getKey() + ".nbt has no " + entry.getKey() + " block (size "
                        + template.getSize() + ")");
                helper.assertTrue(found.size() == 1, entry.getKey() + ": exactly one altar");
                // A structure block saved with the build is skipped by the jigsaw and leaves a stray
                // block in the world (tools/structures/clean_structures.py removes it).
                helper.assertTrue(template.filterBlocks(net.minecraft.core.BlockPos.ZERO,
                        new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(),
                        net.minecraft.world.level.block.Blocks.STRUCTURE_BLOCK).isEmpty(), entry.getKey() + ".nbt still has a structure block");
                helper.succeed();
            });
        }

        // ------------------------------------------------------------ Bússola do Altar (v1.1.0)
        // Not craftable: no recipe of any mod or datapack makes it.
        test("altar_compass_not_craftable", 20, helper -> {
            var server = helper.getLevel().getServer();
            var ops = server.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
            String id = BetterPvP.MODID + ":altar_compass";
            int recipes = 0;
            for (var holder : server.getRecipeManager().getRecipes()) {
                recipes++;
                String json = net.minecraft.world.item.crafting.Recipe.CODEC.encodeStart(ops, holder.value())
                        .result().map(Object::toString).orElse("");
                helper.assertTrue(!json.contains(id), holder.id().identifier() + " makes the Bússola do Altar");
            }
            helper.assertTrue(recipes > 100, "the recipes were loaded (" + recipes + ")");
            helper.succeed();
        });

        // The only source: each altar's modifier file loads and gives its own compass.
        test("altar_compass_loot", 20, helper -> {
            var level = helper.getLevel();
            var ops = level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
            var context = new net.minecraft.world.level.storage.loot.LootContext.Builder(
                    new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                            .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.EMPTY))
                    .create(java.util.Optional.empty());
            for (com.betterpvp.altar.AltarBlock.Kind kind : com.betterpvp.altar.AltarBlock.Kind.values()) {
                Identifier file = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "loot_modifiers/altar_compass_" + kind.getSerializedName() + ".json");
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
                // Its own odds forced to 100% / 0%, on a loot without conditions.
                var sure = new com.betterpvp.loot.AddAltarCompassModifier(
                        new net.minecraft.world.level.storage.loot.predicates.LootItemCondition[0], 0, kind, java.util.Optional.of(1.0));
                var loot = sure.apply(new it.unimi.dsi.fastutil.objects.ObjectArrayList<>(), context);
                helper.assertTrue(loot.size() == 1 && com.betterpvp.item.AltarCompassItem.kind(loot.get(0)) == kind,
                        kind + ": one compass of its own kind (" + loot + ")");
                var never = new com.betterpvp.loot.AddAltarCompassModifier(
                        new net.minecraft.world.level.storage.loot.predicates.LootItemCondition[0], 0, kind, java.util.Optional.of(0.0));
                helper.assertTrue(never.apply(new it.unimi.dsi.fastutil.objects.ObjectArrayList<>(), context).isEmpty(), kind + ": 0% adds nothing");
            }
            helper.succeed();
        });

        // In a world without the altar's biomes (the flat test world) it answers at once, without a search.
        test("altar_compass_search_answers", 20, helper -> {
            var level = helper.getLevel();
            var answers = new java.util.ArrayList<com.betterpvp.altar.AltarLocator.Result>();
            for (com.betterpvp.altar.AltarBlock.Kind kind : com.betterpvp.altar.AltarBlock.Kind.values()) {
                com.betterpvp.altar.AltarLocator.locate(level, helper.absolutePos(net.minecraft.core.BlockPos.ZERO), kind, null, answers::add);
            }
            helper.succeedWhen(() -> {
                helper.assertTrue(answers.size() == com.betterpvp.altar.AltarBlock.Kind.values().length,
                        "every search answered (" + answers.size() + ")");
                helper.assertTrue(com.betterpvp.altar.AltarLocator.running() == 0, "no search left running");
                for (var answer : answers) {
                    helper.assertTrue(answer.outcome() != com.betterpvp.altar.AltarLocator.Outcome.FOUND || answer.pos() != null,
                            "a found altar has a position");
                }
            });
        });

        test("altar_compass_item", 20, helper -> {
            for (com.betterpvp.altar.AltarBlock.Kind kind : com.betterpvp.altar.AltarBlock.Kind.values()) {
                ItemStack compass = com.betterpvp.item.AltarCompassItem.of(kind);
                helper.assertTrue(com.betterpvp.item.AltarCompassItem.kind(compass) == kind, kind + ": keeps its altar");
                helper.assertTrue(compass.getMaxStackSize() == 1, "doesn't stack");
                helper.assertTrue(compass.getHoverName().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                        && t.getKey().equals("item.betterpvp.altar_compass.of"), kind + ": named after its altar");
                helper.assertTrue(!compass.isComponentsPatchEmpty(), "the altar is saved on the item");
                helper.assertTrue(!compass.has(net.minecraft.core.component.DataComponents.LODESTONE_TRACKER), "no target before a search");
            }
            helper.succeed();
        });

        // The underground altars (Ceifador, Eco) get a tunnel to the nearest cave, so they never
        // stay sealed in the rock. Dug in a block world kept in a map (stone, a chamber, a cave), not
        // in the test level: thousands of block changes there hold up the chunks of the other tests.
        test("altar_tunnel_digs", 20, helper -> {
            var level = helper.getLevel();
            var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
            var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            var region = new net.minecraft.world.level.levelgen.structure.BoundingBox(0, 0, 0, 29, 9, 8);
            var chamber = new net.minecraft.world.level.levelgen.structure.BoundingBox(1, 1, 1, 7, 6, 7);
            var cave = new net.minecraft.world.level.levelgen.structure.BoundingBox(20, 2, 2, 26, 6, 6);
            var world = new java.util.HashMap<net.minecraft.core.BlockPos, net.minecraft.world.level.block.state.BlockState>();
            com.betterpvp.altar.AltarTunnel.Blocks blocks = new com.betterpvp.altar.AltarTunnel.Blocks() {
                @Override
                public net.minecraft.world.level.block.state.BlockState get(net.minecraft.core.BlockPos pos) {
                    return world.getOrDefault(pos, stone);
                }

                @Override
                public void set(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
                    helper.assertTrue(region.isInside(pos), "dug only where it may (" + pos + ")");
                    helper.assertFalse(chamber.isInside(pos), "never inside the chamber (" + pos + ")");
                    world.put(pos.immutable(), state);
                }
            };
            net.minecraft.core.BlockPos.betweenClosedStream(chamber).forEach(pos -> world.put(pos.immutable(), air));
            helper.assertFalse(com.betterpvp.altar.AltarTunnel.dig(blocks, chamber, region), "no cave around: nothing dug");
            net.minecraft.core.BlockPos.betweenClosedStream(cave).forEach(pos -> world.put(pos.immutable(), air));
            helper.assertTrue(com.betterpvp.altar.AltarTunnel.dig(blocks, chamber, region), "a cave in reach: dug");
            // walk (feet and head in air) from the chamber to the cave
            var start = new net.minecraft.core.BlockPos(4, 2, 4);
            var seen = new java.util.HashSet<net.minecraft.core.BlockPos>(java.util.List.of(start));
            var queue = new java.util.ArrayDeque<net.minecraft.core.BlockPos>(java.util.List.of(start));
            boolean reached = false;
            while (!queue.isEmpty() && !reached) {
                var pos = queue.poll();
                reached = cave.isInside(pos);
                for (var next : java.util.List.of(pos.north(), pos.south(), pos.east(), pos.west(), pos.above(), pos.below())) {
                    if (region.isInside(next) && blocks.get(next).isAir() && blocks.get(next.above()).isAir() && seen.add(next)) {
                        queue.add(next);
                    }
                }
            }
            helper.assertTrue(reached, "the chamber opens into the cave");
            // the feature is registered and placed in the altars' biomes
            var placed = level.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE)
                    .get(ResourceKey.create(Registries.PLACED_FEATURE, Identifier.fromNamespaceAndPath(BetterPvP.MODID, "altar_tunnel")));
            helper.assertTrue(placed.isPresent(), "the placed feature betterpvp:altar_tunnel exists");
            for (var biome : java.util.List.of(net.minecraft.world.level.biome.Biomes.DEEP_DARK, net.minecraft.world.level.biome.Biomes.DRIPSTONE_CAVES)) {
                var features = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(biome).value()
                        .getGenerationSettings().features();
                helper.assertTrue(features.stream().anyMatch(step -> step.contains(placed.get())), biome.identifier() + " digs the tunnel");
            }
            helper.succeed();
        });
    }

    private AltarGameTests() {}
}
