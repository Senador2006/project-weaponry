package com.betterpvp.trim;

import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.registry.ModParticles;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

/**
 * Selvagem (Wild, tier I — jungle temples, vines and climbing): "Instinto Selvagem". For
 * {@code wild.durationTicks}: <b>climbs walls</b> like a spider (pushing against one climbs it,
 * sneaking holds on), <b>Jump Boost II</b> and <b>Regeneration I</b>. The climbing is moved by
 * the player's own client (as the Dash is); the server only spares the fall damage of sliding down
 * a wall.
 */
public final class WildAbility implements TrimAbility {
    private static final int GREEN = 0x7CCB52;

    @Override
    public int tier() {
        return 1;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_ROAR;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.PAW;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.WILD;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.WILD_DURATION.getAsInt() : 300;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        int duration = durationTicks();
        int jump = jumpLevel();
        int regen = regenLevel();
        if (jump > 0) {
            player.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, duration, jump - 1, false, true, true));
        }
        if (regen > 0) {
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, duration, regen - 1, false, true, true));
        }
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SPIDER_AMBIENT, SoundSource.PLAYERS, 0.8F, 1.3F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.OCELOT_AMBIENT, SoundSource.PLAYERS, 1.0F, 0.8F);
        LegendaryEffects.circle(level, ModParticles.TRIM_LEAF.get(), player.position().add(0.0, 0.3, 0.0), 0.5, 26, 0.14, 0.2);
        LegendaryEffects.shockRing(level, player.position(), 2.6, GREEN, 0);
        TrimVisuals.wind(level, player.position().add(0.0, 0.3, 0.0), 1.8, GREEN, 0.4, 0);
        TrimVisuals.wind(level, player.position().add(0.0, 1.0, 0.0), 1.4, GREEN, 0.45, 3);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        if (againstWall(player)) {
            player.resetFallDistance(); // sliding down a wall doesn't hurt; dropping off one still does
        }
        if (age % 6 == 0) {
            ParticleBurst.of(ModParticles.TRIM_LEAF.get(), 2, 0.35, 0.35, 0.35, 0.02).at(player.getX(), player.getY() + 0.7, player.getZ()).send(player.level());
        }
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        // ended early (a piece taken off): take back what it gave, not effects from elsewhere
        long left = state.activeEnd - player.level().getGameTime();
        removeIfOurs(player, MobEffects.JUMP_BOOST, jumpLevel() - 1, left);
        removeIfOurs(player, MobEffects.REGENERATION, regenLevel() - 1, left);
    }

    private static void removeIfOurs(ServerPlayer player, Holder<MobEffect> effect, int amplifier, long left) {
        MobEffectInstance instance = player.getEffect(effect);
        if (instance != null && instance.getAmplifier() == amplifier && instance.getDuration() <= left + 2) {
            player.removeEffect(effect);
        }
    }

    /** Whether there is a block right next to {@code player}'s sides. */
    public static boolean againstWall(Player player) {
        return !player.level().noCollision(player, player.getBoundingBox().inflate(0.08, -0.05, 0.08));
    }

    private static int jumpLevel() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.WILD_JUMP_LEVEL.getAsInt() : 2;
    }

    private static int regenLevel() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.WILD_REGEN_LEVEL.getAsInt() : 1;
    }
}
