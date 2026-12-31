package com.betterpvp.trim;

import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.registry.ModParticles;

import net.minecraft.resources.Identifier;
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
    private static final int GOLD = 0xFFC94D;

    @Override
    public int tier() {
        return 2;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_FEAST;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.HEART;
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
        LegendaryEffects.circle(level, ModParticles.TRIM_HEART.get(), player.position().add(0.0, 0.5, 0.0), 0.7, 9, 0.02, 0.05);
        TrimVisuals.motes(level, TrimVisuals.middle(player), 22, 0.6, 0.8, GOLD, 0.1);
        LegendaryEffects.shockRing(level, player.position(), 2.4, GOLD, 0);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        if (age % 12 == 6) {
            TrimVisuals.cloud(player.level(), ModParticles.TRIM_HEART.get(), player.position().add(0.0, 1.0, 0.0), 1, 0.5, 0.3, 0.03);
            TrimVisuals.motes(player.level(), player.position().add(0.0, 0.6, 0.0), 3, 0.5, 0.5, GOLD, 0.08);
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
