package com.betterpvp.trim;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Parafuso (Bolt, tier III — the trial chambers' vault, copper and electricity): "Descarga em
 * Cadeia". A bolt from the player to the enemy closest to its aim (up to {@code bolt.range}), then
 * from enemy to enemy, each within {@code bolt.jumpDistance} of the last and in sight of it, up to
 * {@code bolt.targets}: {@code bolt.damage} each, <b>double on the wet</b> (in water or rain: the
 * Maré's rain and the Costa's wave). Not from the sky like the Martelo do Trovão: it runs along.
 */
public final class BoltAbility implements TrimAbility {
    /** How far from the crosshair (to the nearest point of its box) the first target may be. */
    private static final double AIM_COS = Math.cos(Math.toRadians(20.0));
    private static final int SPARK_COLOR = 0x7FE7FF;

    @Override
    public int tier() {
        return 3;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.BOLT;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        List<LivingEntity> chain = chain(player);
        if (chain.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("betterpvp.trim.bolt.no_target").withStyle(ChatFormatting.GRAY));
            return false; // nothing in the aim: no recharge spent
        }
        ServerLevel level = player.level();
        float damage = (float) (ServerConfig.SPEC.isLoaded() ? ServerConfig.BOLT_DAMAGE.get() : 4.0);
        double wet = ServerConfig.SPEC.isLoaded() ? ServerConfig.BOLT_WET_MULTIPLIER.get() : 2.0;
        Vec3 from = player.getEyePosition().add(player.getLookAngle().scale(0.5)).add(0.0, -0.3, 0.0);
        for (int i = 0; i < chain.size(); i++) {
            LivingEntity target = chain.get(i);
            Vec3 to = target.getBoundingBox().getCenter();
            arc(level, from, to);
            boolean soaked = target.isInWaterOrRain();
            float amount = soaked ? (float) (damage * wet) : damage;
            if (amount > 0.0F) {
                target.hurtServer(level, player.damageSources().indirectMagic(player, player), amount);
            }
            ParticleBurst.of(ParticleTypes.ELECTRIC_SPARK, 14, 0.3, 0.5, 0.3, 0.2).at(to.x, to.y, to.z).send(level);
            level.playSound(null, to.x, to.y, to.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.8F, 1.4F + i * 0.15F);
            TrainingDummy.annotate(target, Component.translatable(soaked ? "betterpvp.trim.bolt.hit_wet" : "betterpvp.trim.bolt.hit",
                    String.format(java.util.Locale.ROOT, "%.1f", amount)).withStyle(ChatFormatting.AQUA));
            from = to;
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.COPPER_BULB_TURN_ON, SoundSource.PLAYERS, 1.0F, 0.8F);
        return true;
    }

    /** Who the bolt hits, in order: the first in the aim, then the next nearest each time. */
    public static List<LivingEntity> chain(ServerPlayer player) {
        List<LivingEntity> chain = new ArrayList<>();
        int max = ServerConfig.SPEC.isLoaded() ? ServerConfig.BOLT_TARGETS.getAsInt() : 4;
        double jump = ServerConfig.SPEC.isLoaded() ? ServerConfig.BOLT_JUMP.get() : 8.0;
        LivingEntity current = firstTarget(player);
        while (current != null && chain.size() < max) {
            chain.add(current);
            current = next(player, current, chain, jump);
        }
        return chain;
    }

    /**
     * The nearest enemy in the aim (within 20° of the crosshair, measured to the nearest point of
     * its box: short and close ones count) and in sight, within {@code bolt.range}.
     */
    public static @Nullable LivingEntity firstTarget(ServerPlayer player) {
        double range = ServerConfig.SPEC.isLoaded() ? ServerConfig.BOLT_RANGE.get() : 16.0;
        Vec3 eyes = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (LivingEntity candidate : player.level().getEntitiesOfClass(LivingEntity.class, new AABB(eyes, eyes).inflate(range),
                e -> TrimTargets.isEnemy(player, e))) {
            AABB box = candidate.getBoundingBox();
            // the point of the box nearest to the aim line, then its angle off the crosshair
            double along = Math.max(0.0, box.getCenter().subtract(eyes).dot(look));
            Vec3 onRay = eyes.add(look.scale(along));
            Vec3 nearest = new Vec3(Math.clamp(onRay.x, box.minX, box.maxX), Math.clamp(onRay.y, box.minY, box.maxY),
                    Math.clamp(onRay.z, box.minZ, box.maxZ));
            Vec3 offset = nearest.subtract(eyes);
            double distance = offset.length();
            if (distance > range || distance < 1.0E-3 || offset.dot(look) / distance < AIM_COS) {
                continue;
            }
            if (distance < bestDistance && player.hasLineOfSight(candidate)) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static @Nullable LivingEntity next(ServerPlayer player, LivingEntity from, List<LivingEntity> hit, double jump) {
        LivingEntity best = null;
        double bestDistance = jump * jump;
        for (LivingEntity candidate : player.level().getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(jump),
                e -> TrimTargets.isEnemy(player, e) && !hit.contains(e))) {
            double distance = candidate.distanceToSqr(from);
            if (distance <= bestDistance && from.hasLineOfSight(candidate)) {
                best = candidate;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** A jagged line of sparks from {@code from} to {@code to}. */
    private static void arc(ServerLevel level, Vec3 from, Vec3 to) {
        RandomSource random = level.getRandom();
        ParticleBurst line = ParticleBurst.of(new DustParticleOptions(SPARK_COLOR, 0.8F), 1, 0.0, 0.0, 0.0, 0.0);
        ParticleBurst sparks = ParticleBurst.of(ParticleTypes.ELECTRIC_SPARK, 1, 0.05, 0.05, 0.05, 0.0);
        Vec3 step = to.subtract(from);
        int points = Math.max(2, (int) (step.length() / 0.25));
        for (int i = 0; i <= points; i++) {
            double t = (double) i / points;
            double jitter = i == 0 || i == points ? 0.0 : 0.25;
            Vec3 at = from.add(step.scale(t)).add((random.nextDouble() - 0.5) * jitter, (random.nextDouble() - 0.5) * jitter,
                    (random.nextDouble() - 0.5) * jitter);
            line.at(at.x, at.y, at.z);
            if (i % 3 == 0) {
                sparks.at(at.x, at.y, at.z);
            }
        }
        line.send(level);
        sparks.send(level);
    }
}
