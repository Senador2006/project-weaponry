package com.betterpvp.trim;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.Stealth;
import com.betterpvp.combat.StealthData;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;

import net.minecraft.resources.Identifier;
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
    private static final int GLOW = 0x4FE3D6;
    private static final int SHADE = 0x14575F;

    @Override
    public int tier() {
        return 5;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_VEIL;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.MOON;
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
        TrimVisuals.gather(level, TrimVisuals.middle(player), 2.4, 28, GLOW, 0.13);
        TrimVisuals.flames(level, TrimVisuals.middle(player), 22, 0.5, 0.9, SHADE, 0.24);
        LegendaryEffects.shockRing(level, player.position(), 2.6, SHADE, 2);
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
            TrimVisuals.burst(player.level(), player, 16, GLOW, 0.1, 0.12);
        }
        TrimEffects.takeBack(player, MobEffects.STRENGTH, strengthLevel(), state.activeEnd - player.level().getGameTime());
    }

    private static int strengthLevel() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.ABSOLUTE_SILENCE_STRENGTH_LEVEL.getAsInt() : 2;
    }
}
