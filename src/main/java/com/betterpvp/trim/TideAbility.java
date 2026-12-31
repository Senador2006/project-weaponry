package com.betterpvp.trim;

import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.registry.ModParticles;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;

/**
 * Maré (Tide, tier III — the Elder Guardian, the sea and the rain): <b>it starts raining</b> and,
 * for {@code tide.durationTicks}, the player has <b>Speed II</b> on land and <b>Dolphin's Grace</b>
 * in water, swapped as it goes in and out. The rain is the vanilla one, for the whole server (the
 * weather is shared): only if the sky was clear, for as long as the ability, and then it stops on
 * its own; if it already rained or thundered, the weather is left alone. The buffs don't need it.
 */
public final class TideAbility implements TrimAbility {
    private static final int SEA = 0x4FB4F0;

    @Override
    public int tier() {
        return 3;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_STORM;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.DROP;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.TIDE;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.TIDE_DURATION.getAsInt() : 800;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        ServerLevel level = player.level();
        if (!ServerConfig.SPEC.isLoaded() || ServerConfig.TIDE_CHANGE_WEATHER.getAsBoolean()) {
            startRain(level, durationTicks());
        }
        swapBuffs(player, durationTicks());
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.PLAYERS, 0.6F, 1.4F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.0F);
        LegendaryEffects.scatter(level, ModParticles.TRIM_WATER.get(), player, 50, 0.32);
        LegendaryEffects.shockRing(level, player.position(), 4.5, SEA, 0);
        LegendaryEffects.shockRing(level, player.position(), 3.0, 0xC9F1FF, 4);
        TrimVisuals.wind(level, player.position().add(0.0, 0.3, 0.0), 2.6, SEA, 0.4, 0);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        long left = state.activeEnd - player.level().getGameTime();
        swapBuffs(player, (int) Math.max(1L, left));
        if (age % 4 == 0) {
            ParticleBurst.of(ModParticles.TRIM_WATER.get(), 1, 0.3, 0.3, 0.3, 0.02).at(player.getX(), player.getY() + 0.9, player.getZ()).send(player.level());
        }
        if (age % 10 == 0) { // the current that carries it
            TrimVisuals.wind(player.level(), player.position().add(0.0, 0.15, 0.0), 1.2, SEA, 0.38, 0);
        }
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        long left = state.activeEnd - player.level().getGameTime();
        TrimEffects.takeBack(player, MobEffects.SPEED, speedLevel(), left);
        TrimEffects.takeBack(player, MobEffects.DOLPHINS_GRACE, 1, left);
    }

    /** Speed on land, Dolphin's Grace in water: the one that fits now, for the time {@code left}. */
    static void swapBuffs(ServerPlayer player, int left) {
        int speed = speedLevel();
        if (player.isInWater()) {
            if (!player.hasEffect(MobEffects.DOLPHINS_GRACE)) {
                TrimEffects.takeBack(player, MobEffects.SPEED, speed, left);
                TrimEffects.give(player, MobEffects.DOLPHINS_GRACE, 1, left);
            }
        } else {
            var effect = player.getEffect(MobEffects.SPEED);
            if (speed > 0 && (effect == null || effect.getAmplifier() < speed - 1)) {
                TrimEffects.takeBack(player, MobEffects.DOLPHINS_GRACE, 1, left);
                TrimEffects.give(player, MobEffects.SPEED, speed, left);
            }
        }
    }

    /**
     * Rain for {@code ticks} if the sky is clear (where the dimension has weather); returns whether
     * it changed the weather. It stops on its own after that (vanilla's cycle picks the next clear spell).
     */
    public static boolean startRain(ServerLevel level, int ticks) {
        if (!level.dimensionType().hasSkyLight() || level.dimensionType().hasCeiling()) {
            return false; // the Nether and the End: no rain
        }
        var weather = level.getWeatherData();
        if (weather.isRaining() || weather.isThundering()) {
            return false;
        }
        level.getServer().setWeatherParameters(0, ticks, true, false);
        return true;
    }

    private static int speedLevel() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.TIDE_SPEED_LEVEL.getAsInt() : 2;
    }
}
