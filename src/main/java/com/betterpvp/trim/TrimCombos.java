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
 * The trim combinations (v1.3.1; 1.3.2 and 1.3.3 added more), each a pattern and material per piece with its own ability. More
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
        // Olho do Tempo (v1.3.2): Explorador, Olho, Parafuso, Maré, tudo de esmeralda
        register(combo(TimeEyeAbility.NAME, new TimeEyeAbility(), Items.CLOCK,
                piece(TrimPatterns.WAYFINDER, TrimMaterials.EMERALD), piece(TrimPatterns.EYE, TrimMaterials.EMERALD),
                piece(TrimPatterns.BOLT, TrimMaterials.EMERALD), piece(TrimPatterns.TIDE, TrimMaterials.EMERALD)));
        // Nevasca (v1.3.2): Ala, Costa, Ala, Costa, tudo de diamante
        register(combo(BlizzardAbility.NAME, new BlizzardAbility(), Items.POWDER_SNOW_BUCKET,
                piece(TrimPatterns.WARD, TrimMaterials.DIAMOND), piece(TrimPatterns.COAST, TrimMaterials.DIAMOND),
                piece(TrimPatterns.WARD, TrimMaterials.DIAMOND), piece(TrimPatterns.COAST, TrimMaterials.DIAMOND)));
        // Canhão Orbital (v1.3.2): Torre, Moldador, Elevador, Sentinela, tudo de ametista
        register(combo(OrbitalCannonAbility.NAME, new OrbitalCannonAbility(), Items.TNT,
                piece(TrimPatterns.SPIRE, TrimMaterials.AMETHYST), piece(TrimPatterns.SHAPER, TrimMaterials.AMETHYST),
                piece(TrimPatterns.RAISER, TrimMaterials.AMETHYST), piece(TrimPatterns.SENTRY, TrimMaterials.AMETHYST)));
        // Deus do Sangue (v1.3.2): Focinho de ouro, Costela de redstone, Costela de redstone, Focinho de ouro
        register(combo(BloodGodAbility.NAME, new BloodGodAbility(), Items.CROSSBOW,
                piece(TrimPatterns.SNOUT, TrimMaterials.GOLD), piece(TrimPatterns.RIB, TrimMaterials.REDSTONE),
                piece(TrimPatterns.RIB, TrimMaterials.REDSTONE), piece(TrimPatterns.SNOUT, TrimMaterials.GOLD)));
        // Guarda Perfeita (v1.3.2): Ala, Sentinela, Ala, Sentinela, tudo de ferro
        register(combo(PerfectGuardAbility.NAME, new PerfectGuardAbility(), Items.SHIELD,
                piece(TrimPatterns.WARD, TrimMaterials.IRON), piece(TrimPatterns.SENTRY, TrimMaterials.IRON),
                piece(TrimPatterns.WARD, TrimMaterials.IRON), piece(TrimPatterns.SENTRY, TrimMaterials.IRON)));
        // Um Contra Cem (v1.3.2): Fluxo de ametista nas 4
        register(combo(OneVsHundredAbility.NAME, new OneVsHundredAbility(), Items.BREEZE_ROD,
                piece(TrimPatterns.FLOW, TrimMaterials.AMETHYST), piece(TrimPatterns.FLOW, TrimMaterials.AMETHYST),
                piece(TrimPatterns.FLOW, TrimMaterials.AMETHYST), piece(TrimPatterns.FLOW, TrimMaterials.AMETHYST)));
        // Braço Direito (v1.3.2): Anfitrião, Duna, Anfitrião, Duna, tudo de ouro
        register(combo(RightHandAbility.NAME, new RightHandAbility(), Items.GOLDEN_SWORD,
                piece(TrimPatterns.HOST, TrimMaterials.GOLD), piece(TrimPatterns.DUNE, TrimMaterials.GOLD),
                piece(TrimPatterns.HOST, TrimMaterials.GOLD), piece(TrimPatterns.DUNE, TrimMaterials.GOLD)));
        // Piada Mortal (v1.3.2): Vex de redstone, Selvagem de ouro, Vex de lápis, Selvagem de redstone
        register(combo(DeadlyJokeAbility.NAME, new DeadlyJokeAbility(), Items.CAKE,
                piece(TrimPatterns.VEX, TrimMaterials.REDSTONE), piece(TrimPatterns.WILD, TrimMaterials.GOLD),
                piece(TrimPatterns.VEX, TrimMaterials.LAPIS), piece(TrimPatterns.WILD, TrimMaterials.REDSTONE)));
        // Horse Gambler (v1.3.3): Maré, Vex, Fluxo, Costa, tudo de ouro
        register(combo(HorseGamblerAbility.NAME, new HorseGamblerAbility(), Items.GOLDEN_HORSE_ARMOR,
                piece(TrimPatterns.TIDE, TrimMaterials.GOLD), piece(TrimPatterns.VEX, TrimMaterials.GOLD),
                piece(TrimPatterns.FLOW, TrimMaterials.GOLD), piece(TrimPatterns.COAST, TrimMaterials.GOLD)));
        // Copycat (v1.3.3): Elevador de ferro, Silêncio de diamante, Sentinela de redstone, Costa de ouro
        register(combo(CopycatAbility.NAME, new CopycatAbility(), Items.CARVED_PUMPKIN,
                piece(TrimPatterns.RAISER, TrimMaterials.IRON), piece(TrimPatterns.SILENCE, TrimMaterials.DIAMOND),
                piece(TrimPatterns.SENTRY, TrimMaterials.REDSTONE), piece(TrimPatterns.COAST, TrimMaterials.GOLD)));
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
