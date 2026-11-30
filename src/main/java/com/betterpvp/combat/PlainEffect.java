package com.betterpvp.combat;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** An effect whose work is done elsewhere (events) or only by attribute modifiers. */
public class PlainEffect extends MobEffect {
    public PlainEffect(MobEffectCategory category, int color) {
        super(category, color);
    }
}
