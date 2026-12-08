package com.betterpvp.trim;

import com.betterpvp.config.ServerConfig;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;

/**
 * Anfitrião (Host, tier II — trail ruins, the one who receives the guests): "Banquete". The feast
 * is for the player alone: <b>Regeneration III</b> for {@code host.regenTicks} (~5 hearts in 6 s).
 * An emergency heal: it gets out of a lost trade, but not under steady damage (the Costela's
 * Wither cuts it).
 */
public final class HostAbility implements TrimAbility {
    @Override
    public int tier() {
        return 2;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.HOST;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.HOST_REGEN_TICKS.getAsInt() : 120;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        TrimEffects.give(player, MobEffects.REGENERATION, regenLevel(), durationTicks());
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.8F, 1.0F);
        ParticleBurst.of(ParticleTypes.HEART, 8, 0.6, 0.5, 0.6, 0.0).at(player.getX(), player.getY() + 1.2, player.getZ()).send(level);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        if (age % 12 == 6) {
            ParticleBurst.of(ParticleTypes.HEART, 1, 0.4, 0.3, 0.4, 0.0).at(player.getX(), player.getY() + 1.6, player.getZ())
                    .send(player.level());
        }
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        TrimEffects.takeBack(player, MobEffects.REGENERATION, regenLevel(), state.activeEnd - player.level().getGameTime());
    }

    private static int regenLevel() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.HOST_REGEN_LEVEL.getAsInt() : 3;
    }
}
