package com.betterpvp.trim;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/** Effects a trim ability gives its own player, and taking them back when it ends early (v1.3.0). */
public final class TrimEffects {
    /** Level {@code level} (1 = I) of {@code effect} for {@code ticks}; level 0 gives nothing. */
    public static void give(LivingEntity entity, Holder<MobEffect> effect, int level, int ticks) {
        if (level > 0 && ticks > 0) {
            entity.addEffect(new MobEffectInstance(effect, ticks, level - 1, false, true, true));
        }
    }

    /**
     * Ended early (a piece taken off): removes {@code effect} if it still is the one the ability
     * gave (same level, no more time left than the ability had), not one from a potion.
     */
    public static void takeBack(LivingEntity entity, Holder<MobEffect> effect, int level, long ticksLeft) {
        MobEffectInstance instance = entity.getEffect(effect);
        if (instance != null && instance.getAmplifier() == level - 1 && instance.getDuration() <= ticksLeft + 2) {
            entity.removeEffect(effect);
        }
    }

    private TrimEffects() {}
}
