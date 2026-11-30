package com.betterpvp.combat;

import com.betterpvp.config.ServerConfig;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/** Sangramento: {@link Bleeding#hurt} every {@code bleeding.intervalTicks} while it lasts. */
public final class BleedingEffect extends MobEffect {
    private static final int COLOR = 0x9E1010;
    private static final int DEFAULT_INTERVAL = 30;

    public BleedingEffect() {
        super(MobEffectCategory.HARMFUL, COLOR);
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity mob, int amplification) {
        Bleeding.hurt(level, mob);
        return true;
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int tickCount, int amplification) {
        int interval = ServerConfig.SPEC.isLoaded() ? ServerConfig.BLEEDING_INTERVAL.getAsInt() : DEFAULT_INTERVAL;
        return tickCount % interval == 0;
    }
}
