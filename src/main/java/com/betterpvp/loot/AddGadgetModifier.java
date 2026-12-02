package com.betterpvp.loot;

import java.util.List;
import java.util.Optional;

import com.betterpvp.config.ServerConfig;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/**
 * Battle Gadgets in structure chests (v1.1.0): with the config's {@code gadgets.lootChance} (or
 * this file's own {@code chance}), adds one of {@code items}, picked at random, {@code min} to
 * {@code max} of it. The chests are in data/betterpvp/loot_modifiers/gadgets_*.json.
 */
public class AddGadgetModifier extends LootModifier {
    public static final MapCodec<AddGadgetModifier> CODEC = RecordCodecBuilder.mapCodec(instance -> codecStart(instance)
            .and(BuiltInRegistries.ITEM.holderByNameCodec().listOf(1, 16).fieldOf("items").forGetter(modifier -> modifier.items))
            .and(Codec.intRange(1, 64).optionalFieldOf("min", 1).forGetter(modifier -> modifier.min))
            .and(Codec.intRange(1, 64).optionalFieldOf("max", 1).forGetter(modifier -> modifier.max))
            .and(Codec.doubleRange(0.0, 1.0).optionalFieldOf("chance").forGetter(modifier -> modifier.chance))
            .apply(instance, AddGadgetModifier::new));

    private final List<Holder<Item>> items;
    private final int min;
    private final int max;
    private final Optional<Double> chance;

    public AddGadgetModifier(LootItemCondition[] conditions, int priority, List<Holder<Item>> items, int min, int max, Optional<Double> chance) {
        super(conditions, priority);
        this.items = List.copyOf(items);
        this.min = min;
        this.max = Math.max(min, max);
        this.chance = chance;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        RandomSource random = context.getRandom();
        double odds = chance.orElseGet(() -> ServerConfig.SPEC.isLoaded() ? ServerConfig.GADGET_LOOT_CHANCE.get() : 0.0);
        if (random.nextDouble() < odds) {
            Holder<Item> item = items.get(random.nextInt(items.size()));
            generatedLoot.add(new ItemStack(item, min + random.nextInt(max - min + 1)));
        }
        return generatedLoot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
