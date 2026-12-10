package com.betterpvp.trim;

import java.util.List;

import com.betterpvp.BetterPvP;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;

/**
 * A trim combination (v1.3.1): a given pattern <b>and</b> material on each of the 4 armor pieces
 * gives its own ability, used with the same key as a set's. A combination comes before the full set
 * it may also be (4 Silêncio in netherite is the Silêncio Absoluto, not the Silêncio).
 *
 * @param name   its holder name in translation keys and the config: "inferno", "storm"...
 * @param pieces helmet, chestplate, leggings, boots (the order of {@link TrimSets#ARMOR})
 * @param icon   its icon in the HUD
 */
public record TrimCombo(String name, List<Piece> pieces, TrimAbility ability, Item icon) {
    /** One piece of a combination: the pattern and the material it needs. */
    public record Piece(ResourceKey<TrimPattern> pattern, ResourceKey<TrimMaterial> material) {
        public boolean matches(ItemStack stack) {
            ArmorTrim trim = TrimSets.trim(stack);
            return trim != null && trim.pattern().is(pattern) && trim.material().is(material);
        }
    }

    public TrimCombo {
        if (pieces.size() != TrimSets.ARMOR.length) {
            throw new IllegalArgumentException("a combination has 4 pieces: " + name);
        }
        pieces = List.copyOf(pieces);
    }

    /** Its id where a pattern's id goes (recharges, the running ability): "betterpvp:inferno". */
    public String id() {
        return BetterPvP.MODID + ":" + name;
    }

    /** Whether {@code entity} wears the 4 pieces. */
    public boolean matches(LivingEntity entity) {
        for (int i = 0; i < TrimSets.ARMOR.length; i++) {
            if (!pieces.get(i).matches(entity.getItemBySlot(TrimSets.ARMOR[i]))) {
                return false;
            }
        }
        return true;
    }

    /** Whether {@code stack} is the piece this combination wants in {@code slot}. */
    public boolean matches(EquipmentSlot slot, ItemStack stack) {
        for (int i = 0; i < TrimSets.ARMOR.length; i++) {
            if (TrimSets.ARMOR[i] == slot) {
                return pieces.get(i).matches(stack);
            }
        }
        return false;
    }
}
