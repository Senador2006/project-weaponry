package com.betterpvp.altar;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;

/**
 * One altar ritual, loaded from {@code data/<namespace>/altar_ritual/<name>.json}:
 *
 * <pre>{@code
 * {
 *   "altar": "betterpvp:blood_altar",         // the altar block it is done at (each special item has its own)
 *   "catalyst": "minecraft:trident",          // held in the hand; becomes the result (its enchantments stay)
 *   "offerings": [                            // dropped on top of the altar, used up
 *     { "item": "minecraft:heart_of_the_sea", "count": 1 },
 *     { "item": "#c:gems/diamond", "count": 4 }
 *   ],
 *   "result": "betterpvp:blood_trident",
 *   "health_cost": 10.0,                      // health the player pays (it bleeds out of them)
 *   "night_only": true,                       // only at night (dimensions with a fixed time: always)
 *   "thunder_only": false                     // only during a thunderstorm
 * }
 * }</pre>
 */
public record AltarRitual(Holder<Block> altar, Ingredient catalyst, List<Offering> offerings, Holder<Item> result, float healthCost, boolean nightOnly,
                          boolean thunderOnly) {

    public record Offering(Ingredient item, int count) {
        public static final Codec<Offering> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Ingredient.CODEC.fieldOf("item").forGetter(Offering::item),
                ExtraCodecs.intRange(1, 64 * 36).optionalFieldOf("count", 1).forGetter(Offering::count)
        ).apply(instance, Offering::new));
    }

    public static final Codec<AltarRitual> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BuiltInRegistries.BLOCK.holderByNameCodec().fieldOf("altar").forGetter(AltarRitual::altar),
            Ingredient.CODEC.fieldOf("catalyst").forGetter(AltarRitual::catalyst),
            Offering.CODEC.listOf().fieldOf("offerings").forGetter(AltarRitual::offerings),
            Item.CODEC.fieldOf("result").forGetter(AltarRitual::result),
            Codec.floatRange(0.0F, 1000.0F).optionalFieldOf("health_cost", 0.0F).forGetter(AltarRitual::healthCost),
            Codec.BOOL.optionalFieldOf("night_only", false).forGetter(AltarRitual::nightOnly),
            Codec.BOOL.optionalFieldOf("thunder_only", false).forGetter(AltarRitual::thunderOnly)
    ).apply(instance, AltarRitual::new));
}
