package com.betterpvp.combat;

import com.betterpvp.BetterPvP;
import com.betterpvp.registry.ModParticles;

import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Fúria, the Lâmina do Abismo perk (v0.4.0): no knockback taken. The extra damage, the life steal,
 * the Slowness immunity and the Exaustão that follows are in {@link AbyssBlade} (they read the
 * server config). Its particles are flakes of black fire instead of the usual swirls.
 */
public final class FuryEffect extends MobEffect {
    public FuryEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x8A0A0A, instance -> ModParticles.ABYSS_MOTE.get());
        addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE, Identifier.fromNamespaceAndPath(BetterPvP.MODID, "effect.fury"),
                1.0, AttributeModifier.Operation.ADD_VALUE);
    }
}
