package com.betterpvp.trim;

import org.jspecify.annotations.Nullable;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.trim.TrimPattern;

/**
 * What the trim key uses on an entity's armor (v1.3.1): a {@link TrimCombo combination} if it wears
 * one, otherwise the ability of its full set. Read on demand, like {@link TrimSets#fullSet}.
 *
 * @param id      the recharge's and the running ability's key: the pattern id ("minecraft:coast")
 *                or the combination's ("betterpvp:inferno")
 * @param name    the holder name in translation keys: "coast", "inferno"...
 * @param combo   the combination, or null for a full set
 */
public record TrimLoadout(String id, String name, TrimAbility ability, Item icon, @Nullable TrimCombo combo) {
    public static @Nullable TrimLoadout of(LivingEntity entity) {
        TrimCombo combo = TrimCombos.worn(entity);
        if (combo != null) {
            return new TrimLoadout(combo.id(), combo.name(), combo.ability(), combo.icon(), combo);
        }
        ResourceKey<TrimPattern> set = TrimSets.fullSet(entity);
        TrimAbility ability = TrimAbilities.get(set);
        if (set == null || ability == null) {
            return null;
        }
        return new TrimLoadout(set.identifier().toString(), TrimSets.name(set), ability, TrimSets.template(set), null);
    }
}
