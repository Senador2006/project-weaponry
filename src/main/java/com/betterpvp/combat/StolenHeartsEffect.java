package com.betterpvp.combat;

import com.betterpvp.BetterPvP;
import com.betterpvp.registry.ModParticles;

import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * The two sides of the Tridente de Sangue perk (v0.4.0): max health moved from the target to the
 * attacker for a while. One heart (2 max health) per level: amplifier 2 = 3 hearts.
 * <ul>
 * <li>{@code betterpvp:hearts_stolen} (harmful, on the target): -1 heart of max health per level.</li>
 * <li>{@code betterpvp:hearts_gained} (beneficial, on the attacker): +1 heart of max health per level.</li>
 * </ul>
 * Milk doesn't take them away ({@link BloodTrident}): they only end with their time.
 * Both drip blood instead of the usual swirls.
 */
public final class StolenHeartsEffect extends MobEffect {
    public static final double HEALTH_PER_LEVEL = 2.0;

    private StolenHeartsEffect(MobEffectCategory category, int color, String modifier, double sign) {
        super(category, color, instance -> ModParticles.BLOOD.get());
        addAttributeModifier(Attributes.MAX_HEALTH, Identifier.fromNamespaceAndPath(BetterPvP.MODID, modifier),
                AttributeModifier.Operation.ADD_VALUE, amplifier -> sign * HEALTH_PER_LEVEL * (amplifier + 1));
    }

    public static StolenHeartsEffect stolen() {
        return new StolenHeartsEffect(MobEffectCategory.HARMFUL, 0x5A0A12, "effect.hearts_stolen", -1.0);
    }

    public static StolenHeartsEffect gained() {
        return new StolenHeartsEffect(MobEffectCategory.BENEFICIAL, 0xD0203A, "effect.hearts_gained", 1.0);
    }
}
