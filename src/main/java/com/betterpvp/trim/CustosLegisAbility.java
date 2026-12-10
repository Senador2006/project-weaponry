package com.betterpvp.trim;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Custos Legis (combination, v1.3.1 — Silêncio, Olho, Costela e Costela, tudo de ametista): the
 * judgment. Only a player with the tag {@value #TAG} ({@code /tag <player> add CustosLegis}) or an
 * operator can use it. Every other player within {@code custosLegis.radius} gets <b>Weakness</b> by
 * its {@link Karma}: one level for each {@code karmaPerLevel} (10) harmless creatures and players it
 * killed this period (10 = Weakness I, 20 = II, 30 = III...), for {@code weaknessTicks}. Nobody sees
 * the karma itself: the Custos Legis only learns how many were punished. Training dummies nearby are
 * judged too, with the karma {@code /projectweaponry killfeed} gave them, and show the verdict.
 */
public final class CustosLegisAbility implements TrimAbility {
    public static final String NAME = "custos_legis";
    public static final String ID = BetterPvP.MODID + ":" + NAME;
    /** The scoreboard tag that lets a player who isn't an operator use it. */
    public static final String TAG = "CustosLegis";
    private static final int COLOR = 0x9A5CC6;

    @Override
    public int tier() {
        return 5;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.CUSTOS_LEGIS;
    }

    /** Whether {@code player} may judge: the tag or an operator. */
    public static boolean allowed(ServerPlayer player) {
        return player.entityTags().contains(TAG) || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    @Override
    public @Nullable Component refusal(ServerPlayer player) {
        return allowed(player) ? null : Component.translatable("betterpvp.trim.custos_legis.denied");
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        ServerLevel level = player.level();
        double radius = ServerConfig.SPEC.isLoaded() ? ServerConfig.CUSTOS_LEGIS_RADIUS.get() : 24.0;
        int ticks = ServerConfig.SPEC.isLoaded() ? ServerConfig.CUSTOS_LEGIS_WEAKNESS_TICKS.getAsInt() : 600;
        int punished = 0;
        for (ServerPlayer judged : level.players()) {
            if (judged == player || !judged.isAlive() || judged.isSpectator() || judged.distanceToSqr(player) > radius * radius) {
                continue;
            }
            int weakness = Karma.weaknessLevel(Karma.get(judged));
            if (weakness <= 0) {
                continue;
            }
            judged.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, weakness - 1, false, true, true), player);
            ParticleBurst.of(new DustParticleOptions(COLOR, 1.2F), 16, 0.3, 0.6, 0.3, 0.0).at(judged.getX(), judged.getY(1.0), judged.getZ())
                    .send(level);
            level.playSound(null, judged.getX(), judged.getY(), judged.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4F, 1.8F);
            judged.sendOverlayMessage(Component.translatable("betterpvp.trim.custos_legis.judged").withStyle(ChatFormatting.DARK_PURPLE));
            punished++;
        }
        // training dummies are judged too, to test with (their karma comes from /projectweaponry killfeed)
        for (TrainingDummy dummy : level.getEntitiesOfClass(TrainingDummy.class, player.getBoundingBox().inflate(radius),
                d -> d.isAlive() && d.distanceToSqr(player) <= radius * radius)) {
            int karma = Karma.get(dummy);
            int weakness = Karma.weaknessLevel(karma);
            if (weakness > 0) {
                dummy.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, weakness - 1, false, true, true), player);
                ParticleBurst.of(new DustParticleOptions(COLOR, 1.2F), 16, 0.3, 0.6, 0.3, 0.0).at(dummy.getX(), dummy.getY(1.0), dummy.getZ())
                        .send(level);
                level.playSound(null, dummy.getX(), dummy.getY(), dummy.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4F, 1.8F);
                dummy.showLine(Component.translatable("betterpvp.dummy.judged", weakness, karma).withStyle(ChatFormatting.DARK_PURPLE));
                punished++;
            } else {
                dummy.showLine(Component.translatable("betterpvp.dummy.innocent", karma).withStyle(ChatFormatting.GRAY));
            }
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1.2F, 0.6F);
        ring(level, player, radius);
        player.sendOverlayMessage(Component.translatable("betterpvp.trim.custos_legis.result", punished).withStyle(ChatFormatting.LIGHT_PURPLE));
        return true;
    }

    /** A purple ring as wide as the judgment, at the player's feet. */
    private static void ring(ServerLevel level, ServerPlayer player, double radius) {
        int points = (int) Math.min(160, radius * 6);
        ParticleBurst ring = ParticleBurst.of(new DustParticleOptions(COLOR, 1.5F), 1, 0.0, 0.0, 0.0, 0.0);
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0 * i / points;
            ring.at(player.getX() + Math.cos(angle) * radius, player.getY() + 0.2, player.getZ() + Math.sin(angle) * radius);
        }
        ring.send(level);
        ParticleBurst.of(ParticleTypes.END_ROD, 20, 0.4, 1.0, 0.4, 0.05).at(player.getX(), player.getY() + 1.5, player.getZ()).send(level);
    }
}
