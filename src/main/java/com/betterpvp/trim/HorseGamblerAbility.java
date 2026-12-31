package com.betterpvp.trim;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.registry.ModParticles;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Horse Gambler (v1.3.3; Maré, Vex, Fluxo e Costa, tudo de ouro): a rigged horse race. The player
 * picks the winning and the last of 4 horses; the players around bet on a winner. The right bets
 * ride with the player, spear in hand, and duel it; the wrong ones pay. {@link HorseRace} runs it;
 * the ability lasts from the pick to the end of the ride ({@link HorseRace#duration}), longer if
 * the player wins a duel.
 */
public final class HorseGamblerAbility implements TrimAbility {
    public static final String NAME = "horse_gambler";
    public static final String ID = BetterPvP.MODID + ":" + NAME;

    @Override
    public int tier() {
        return 5;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_CALL;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.HORSESHOE;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.HORSE_GAMBLER;
    }

    /** At most the pick, the bets, the race and the ride; the race shortens it when it goes faster. */
    @Override
    public int durationTicks() {
        return HorseRace.pickTicks() + HorseRace.betTicks() + HorseRace.raceTicks() + HorseRace.duration() + 20;
    }

    /** The ride, after the race. */
    @Override
    public int shownDurationTicks() {
        return HorseRace.duration();
    }

    @Override
    public @Nullable Component refusal(ServerPlayer player) {
        return HorseRace.of(player) != null ? Component.translatable("betterpvp.trim.horse_gambler.busy") : null;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        if (HorseRace.of(player) != null) {
            return false;
        }
        HorseRace.start(player);
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.HORSE_AMBIENT, SoundSource.PLAYERS, 1.2F, 1.0F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1.0F, 0.8F);
        LegendaryEffects.scatter(level, ModParticles.TRIM_CONFETTI.get(), player, 40, 0.28);
        LegendaryEffects.shockRing(level, player.position(), 3.0, LegendaryEffects.GOLD, 0);
        return true;
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        HorseRace.onGamblerEnd(player);
    }
}
