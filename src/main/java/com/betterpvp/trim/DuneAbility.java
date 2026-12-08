package com.betterpvp.trim;

import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Duna (Dune, tier I — desert pyramids, sand and traps): "Tempestade de Areia". A sandstorm of
 * {@code dune.radius} around the player for {@code dune.durationTicks}, moving with it. Enemies
 * inside get Slowness II and 1 damage a second; <b>projectiles</b> from others that come in lose
 * 70% of their speed and drop. A defense against archers: it holds arrows, it doesn't blind.
 */
public final class DuneAbility implements TrimAbility {
    private static final int SAND_COLOR = 0xDBC28A;
    /** Slowness given every {@link #EFFECT_EVERY} ticks inside: it runs out soon after leaving. */
    private static final int SLOW_TICKS = 15;
    private static final int EFFECT_EVERY = 10;

    @Override
    public int tier() {
        return 1;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.DUNE;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.DUNE_DURATION.getAsInt() : 160;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_WHIRL, SoundSource.PLAYERS, 1.2F, 0.6F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 1.0F, 0.7F);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        ServerLevel level = player.level();
        double radius = radius();
        Vec3 center = player.position().add(0.0, 1.0, 0.0);
        slowProjectiles(player, state, level, center, radius);
        if (age % EFFECT_EVERY == 0) {
            affectEnemies(player, level, center, radius, age % 20 == 0);
        }
        if (age % 2 == 0) {
            particles(level, player, radius, age);
        }
        if (age % 20 == 10) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_WHIRL, SoundSource.PLAYERS, 0.6F, 0.5F);
        }
    }

    /** Projectiles of others that come in lose most of their speed, once each. */
    private static void slowProjectiles(ServerPlayer player, TrimState state, ServerLevel level, Vec3 center, double radius) {
        double keep = 1.0 - (ServerConfig.SPEC.isLoaded() ? ServerConfig.DUNE_PROJECTILE_SLOWDOWN.get() : 0.7);
        ParticleBurst puffs = ParticleBurst.of(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()),
                6, 0.2, 0.2, 0.2, 0.0);
        for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, new AABB(center, center).inflate(radius + 1.0),
                p -> p.getOwner() != player && !state.touched.contains(p.getId()) && p.position().distanceToSqr(center) <= radius * radius)) {
            state.touched.add(projectile.getId());
            projectile.setDeltaMovement(projectile.getDeltaMovement().scale(keep));
            projectile.hurtMarked = true;
            puffs.at(projectile.getX(), projectile.getY(), projectile.getZ());
        }
        puffs.send(level);
    }

    private static void affectEnemies(ServerPlayer player, ServerLevel level, Vec3 center, double radius, boolean damage) {
        int slowness = ServerConfig.SPEC.isLoaded() ? ServerConfig.DUNE_SLOWNESS_LEVEL.getAsInt() : 2;
        float amount = (float) (ServerConfig.SPEC.isLoaded() ? ServerConfig.DUNE_DAMAGE.get() : 1.0);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
                e -> TrimTargets.isEnemy(player, e) && e.getBoundingBox().getCenter().distanceToSqr(center) <= radius * radius)) {
            if (damage && amount > 0.0F) {
                target.hurtServer(level, player.damageSources().indirectMagic(player, player), amount);
            }
            if (slowness > 0 && !TrimTargets.resistsControl(target)) {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOW_TICKS, slowness - 1, false, false, true));
                TrainingDummy.annotate(target, Component.translatable("betterpvp.trim.dune.hit",
                        Component.translatable("enchantment.level." + slowness)).withStyle(ChatFormatting.YELLOW));
            }
        }
    }

    /** Sand spinning around the player in three rings, the outer one at the edge. */
    private static void particles(ServerLevel level, ServerPlayer player, double radius, int age) {
        ParticleBurst sand = ParticleBurst.of(new DustParticleOptions(SAND_COLOR, 1.6F), 1, 0.05, 0.1, 0.05, 0.0);
        ParticleBurst grains = ParticleBurst.of(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState()),
                1, 0.1, 0.2, 0.1, 0.0);
        double spin = age * 0.25;
        for (int ring = 1; ring <= 3; ring++) {
            double r = radius * ring / 3.0;
            int points = 6 + ring * 6;
            for (int i = 0; i < points; i++) {
                double angle = spin * (1.5 - ring * 0.3) + Math.PI * 2.0 * i / points;
                double height = (i % 4) * 0.7 + 0.1;
                double x = player.getX() + Math.cos(angle) * r;
                double z = player.getZ() + Math.sin(angle) * r;
                sand.at(x, player.getY() + height, z);
                if (i % 3 == 0) {
                    grains.at(x, player.getY() + height + 0.4, z);
                }
            }
        }
        sand.send(level);
        grains.send(level);
    }

    public static double radius() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.DUNE_RADIUS.get() : 4.0;
    }
}
