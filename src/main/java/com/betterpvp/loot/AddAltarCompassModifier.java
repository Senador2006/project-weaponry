package com.betterpvp.loot;

import java.util.Optional;

import com.betterpvp.altar.AltarBlock;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.item.AltarCompassItem;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/**
 * Puts a Bússola do Altar for {@code altar} in the loot it applies to, with the config's
 * {@code altarCompassChance} (or this file's own {@code chance}, when given). The compass has no
 * recipe: these chests (data/betterpvp/loot_modifiers/altar_compass_*.json) are its only source.
 */
public class AddAltarCompassModifier extends LootModifier {
    public static final MapCodec<AddAltarCompassModifier> CODEC = RecordCodecBuilder.mapCodec(instance -> codecStart(instance)
            .and(AltarBlock.Kind.CODEC.fieldOf("altar").forGetter(modifier -> modifier.altar))
            .and(Codec.doubleRange(0.0, 1.0).optionalFieldOf("chance").forGetter(modifier -> modifier.chance))
            .apply(instance, AddAltarCompassModifier::new));

    private final AltarBlock.Kind altar;
    private final Optional<Double> chance;

    public AddAltarCompassModifier(LootItemCondition[] conditions, int priority, AltarBlock.Kind altar, Optional<Double> chance) {
        super(conditions, priority);
        this.altar = altar;
        this.chance = chance;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        double odds = chance.orElseGet(() -> ServerConfig.SPEC.isLoaded() ? ServerConfig.ALTAR_COMPASS_CHANCE.get() : 0.0);
        if (context.getRandom().nextDouble() < odds) {
            generatedLoot.add(AltarCompassItem.of(altar));
        }
        return generatedLoot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
