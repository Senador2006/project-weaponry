package com.betterpvp.trim;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;

/**
 * The trim combinations (v1.3.1), each a pattern and material per piece with its own ability. More
 * will come: add one here, with its config section and its lines in the lang files.
 */
public final class TrimCombos {
    private static final List<TrimCombo> COMBOS = new ArrayList<>();

    static {
        // Inferno: Costela de redstone em cima, de ouro nas pernas, Silêncio de ouro nos pés
        register(combo(InfernoAbility.NAME, new InfernoAbility(), Items.BLAZE_POWDER,
                piece(TrimPatterns.RIB, TrimMaterials.REDSTONE), piece(TrimPatterns.RIB, TrimMaterials.REDSTONE),
                piece(TrimPatterns.RIB, TrimMaterials.GOLD), piece(TrimPatterns.SILENCE, TrimMaterials.GOLD)));
        // Silêncio Absoluto: Silêncio de netherite nas 4
        register(combo(AbsoluteSilenceAbility.NAME, new AbsoluteSilenceAbility(), Items.ECHO_SHARD,
                piece(TrimPatterns.SILENCE, TrimMaterials.NETHERITE), piece(TrimPatterns.SILENCE, TrimMaterials.NETHERITE),
                piece(TrimPatterns.SILENCE, TrimMaterials.NETHERITE), piece(TrimPatterns.SILENCE, TrimMaterials.NETHERITE)));
        // Tempestade: Fluxo, Maré, Duna, Explorador, tudo de lápis
        register(combo(StormAbility.NAME, new StormAbility(), Items.HEART_OF_THE_SEA,
                piece(TrimPatterns.FLOW, TrimMaterials.LAPIS), piece(TrimPatterns.TIDE, TrimMaterials.LAPIS),
                piece(TrimPatterns.DUNE, TrimMaterials.LAPIS), piece(TrimPatterns.WAYFINDER, TrimMaterials.LAPIS)));
        // Custos Legis: Silêncio, Olho, Costela, Costela, tudo de ametista (só CustosLegis e operadores)
        register(combo(CustosLegisAbility.NAME, new CustosLegisAbility(), Items.AMETHYST_SHARD,
                piece(TrimPatterns.SILENCE, TrimMaterials.AMETHYST), piece(TrimPatterns.EYE, TrimMaterials.AMETHYST),
                piece(TrimPatterns.RIB, TrimMaterials.AMETHYST), piece(TrimPatterns.RIB, TrimMaterials.AMETHYST)));
    }

    public static void register(TrimCombo combo) {
        COMBOS.add(combo);
    }

    public static List<TrimCombo> all() {
        return List.copyOf(COMBOS);
    }

    /** The combination {@code entity} wears, if its ability is switched on; null otherwise. */
    public static @Nullable TrimCombo worn(LivingEntity entity) {
        for (TrimCombo combo : COMBOS) {
            if (combo.matches(entity) && combo.ability().isEnabled()) {
                return combo;
            }
        }
        return null;
    }

    /** The combination whose id ("betterpvp:inferno") is {@code id}, or null. */
    public static @Nullable TrimCombo byId(String id) {
        for (TrimCombo combo : COMBOS) {
            if (combo.id().equals(id)) {
                return combo;
            }
        }
        return null;
    }

    private static TrimCombo combo(String name, TrimAbility ability, Item icon, TrimCombo.Piece... pieces) {
        return new TrimCombo(name, List.of(pieces), ability, icon);
    }

    private static TrimCombo.Piece piece(ResourceKey<TrimPattern> pattern, ResourceKey<TrimMaterial> material) {
        return new TrimCombo.Piece(pattern, material);
    }

    private TrimCombos() {}
}
