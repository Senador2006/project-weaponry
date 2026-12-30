package com.betterpvp.trim;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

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
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_POINT;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.SCALES;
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
            condemn(level, judged);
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
                condemn(level, dummy);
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

    /** The judgment's reach on the ground, and the light on the judge. */
    private static void ring(ServerLevel level, ServerPlayer player, double radius) {
        TrimVisuals.perimeter(level, player.position(), radius, COLOR);
        LegendaryEffects.shockRing(level, player.position(), radius * 0.5, COLOR, 0);
        LegendaryEffects.shockRing(level, player.position(), radius * 0.25, 0xE6CCFF, 4);
        TrimVisuals.beam(level, player.position().add(0.0, 2.2, 0.0), 16.0, COLOR, 0.4, 20);
    }

    /** The sentence: a beam from above on the condemned, and the scales over its head. */
    private static void condemn(ServerLevel level, LivingEntity judged) {
        TrimVisuals.beam(level, judged.position(), 14.0, COLOR, 0.55, 14);
        TrimVisuals.symbol(level, judged, TrimSymbol.SCALES, 0xE6CCFF, 0.32);
        TrimVisuals.burst(level, judged, 16, COLOR, 0.11, 0.14);
        LegendaryEffects.shockRing(level, judged.position(), 1.8, COLOR, 0);
    }
}
