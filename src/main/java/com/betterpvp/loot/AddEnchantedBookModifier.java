package com.betterpvp.loot;

import java.util.List;

import com.betterpvp.config.ServerConfig;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/**
 * Adds, with the configured chance, one enchanted book with a random enchantment from
 * {@code enchantments} (random level) to the loot it applies to. Used to put the
 * structure-only enchantments in their structures' chests (data/betterpvp/loot_modifiers/).
 */
public class AddEnchantedBookModifier extends LootModifier {
    public static final MapCodec<AddEnchantedBookModifier> CODEC = RecordCodecBuilder.mapCodec(instance -> codecStart(instance)
            .and(Identifier.CODEC.listOf().fieldOf("enchantments").forGetter(modifier -> modifier.enchantments))
            .apply(instance, AddEnchantedBookModifier::new));

    private final List<Identifier> enchantments;

    public AddEnchantedBookModifier(LootItemCondition[] conditions, int priority, List<Identifier> enchantments) {
        super(conditions, priority);
        this.enchantments = List.copyOf(enchantments);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        RandomSource random = context.getRandom();
        if (enchantments.isEmpty() || !ServerConfig.SPEC.isLoaded()
                || random.nextDouble() >= ServerConfig.STRUCTURE_BOOK_CHANCE.get()) {
            return generatedLoot;
        }
        Identifier picked = enchantments.get(random.nextInt(enchantments.size()));
        context.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .get(ResourceKey.create(Registries.ENCHANTMENT, picked))
                .ifPresent(enchantment -> generatedLoot.add(book(enchantment, random)));
        return generatedLoot;
    }

    private static ItemStack book(Holder<Enchantment> enchantment, RandomSource random) {
        int maxLevel = enchantment.value().getMaxLevel();
        int level = 1 + random.nextInt(Math.max(1, maxLevel));
        return EnchantmentHelper.createBook(new EnchantmentInstance(enchantment, level));
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
