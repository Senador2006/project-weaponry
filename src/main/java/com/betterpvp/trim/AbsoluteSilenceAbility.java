package com.betterpvp.trim;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.Stealth;
import com.betterpvp.combat.StealthData;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;

/**
 * Silêncio Absoluto (combination, v1.3.1 — Silêncio de netherite nas 4 peças; comes before the
 * Silêncio set): <b>true invisibility</b> for {@code absoluteSilence.durationTicks} (10 s) and
 * <b>Strength II</b>. The invisibility is the dagger's (body, armor, held items, name and shadow
 * hidden; mobs lose the player), but attacking, being hit or switching items don't end it. A reveal
 * (the Sentinela, the glow ink) or Glowing still shows the player; the Strength stays its 10 s.
 */
public final class AbsoluteSilenceAbility implements TrimAbility {
    public static final String NAME = "absolute_silence";
    public static final String ID = BetterPvP.MODID + ":" + NAME;

    @Override
    public int tier() {
        return 5;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.ABSOLUTE_SILENCE;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.ABSOLUTE_SILENCE_DURATION.getAsInt() : 200;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        ServerLevel level = player.level();
        // before vanishing, so everyone sees where it went
        ParticleBurst.of(ParticleTypes.SCULK_SOUL, 20, 0.5, 0.8, 0.5, 0.04).at(player.getX(), player.getY() + 1.0, player.getZ()).send(level);
        ParticleBurst.of(ParticleTypes.LARGE_SMOKE, 12, 0.4, 0.6, 0.4, 0.02).at(player.getX(), player.getY() + 0.8, player.getZ()).send(level);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 0.6F, 1.6F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.0F, 0.7F);
        Stealth.trueInvisibility(player, durationTicks());
        TrimEffects.give(player, MobEffects.STRENGTH, strengthLevel(), durationTicks());
        return true;
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        StealthData stealth = Stealth.data(player);
        if (stealth.is(StealthData.Phase.ACTIVE) && stealth.unbreakable) {
            Stealth.end(player);
        }
        TrimEffects.takeBack(player, MobEffects.STRENGTH, strengthLevel(), state.activeEnd - player.level().getGameTime());
    }

    private static int strengthLevel() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.ABSOLUTE_SILENCE_STRENGTH_LEVEL.getAsInt() : 2;
    }
}
