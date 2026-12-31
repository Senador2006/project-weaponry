package com.betterpvp.trim;

import com.betterpvp.config.ServerConfig;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Costa (Coast, tier I — shipwrecks): a <b>wave</b> 5 wide × 3 tall × 2 deep rolls where the
 * player looks ({@link CoastWave}). Whoever it hits is pushed a little, put out if burning and
 * gets <b>Slowness III</b> for 5 s that drops a level every third of the time (III → II → I).
 * Jump over it or step aside.
 */
public final class CoastAbility implements TrimAbility {
    @Override
    public int tier() {
        return 1;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.WAVE;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.COAST;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        ServerLevel level = player.level();
        Vec3 look = Vec3.directionFromRotation(0.0F, player.getYRot()); // flat: the wave rolls on the ground
        CoastWave.launch(level, player, player.position().add(look.scale(1.0)), look);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.0F, 0.8F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 1.0F, 0.7F);
        return true;
    }

    /**
     * Slowness of {@code level} that loses a level every {@code ticks / level}: the weaker ones are
     * added first, longer, so each stronger, shorter one keeps them as vanilla "hidden" effects
     * that take over when it runs out (III for 1/3, then II, then I).
     */
    public static void stagedSlowness(LivingEntity target, int level, int ticks) {
        for (int amplifier = 0; amplifier < level; amplifier++) {
            int duration = Math.max(1, ticks * (level - amplifier) / level);
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, duration, amplifier, false, true, true));
        }
    }
}
