package com.betterpvp.gadget;

import com.betterpvp.combat.Stealth;
import com.betterpvp.combat.StealthData;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Bolsa de Tinta Brilhante (v1.1.0): the answer to the ink and the dagger. Bursts in a flash of
 * glow ink: everyone within {@code glowRadius} gets Glowing (seen through walls) and loses Stealth
 * and Invisibility, and the ink clouds it reaches are gone. Nothing stays behind.
 */
public class GlowInkPouchItem extends ThrowableGadgetItem {
    public GlowInkPouchItem(Properties properties) {
        super(properties);
    }

    @Override
    public void onHitEntity(ThrownGadget gadget, ServerLevel level, EntityHitResult result) {
        reveal(level, gadget.position());
    }

    @Override
    public void onHitBlock(ThrownGadget gadget, ServerLevel level, BlockHitResult result) {
        reveal(level, result.getLocation());
    }

    /** The burst at {@code at}; returns how many it revealed. */
    public static int reveal(ServerLevel level, Vec3 at) {
        double radius = ServerConfig.SPEC.isLoaded() ? ServerConfig.GLOW_RADIUS.get() : 4.0;
        int ticks = ServerConfig.SPEC.isLoaded() ? ServerConfig.GLOW_TICKS.getAsInt() : 160;
        int revealed = 0;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius),
                e -> e.isAlive() && !e.isSpectator() && e.getBoundingBox().getCenter().distanceToSqr(at) <= radius * radius)) {
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, true, true));
            target.removeEffect(MobEffects.INVISIBILITY);
            if (target instanceof ServerPlayer player) {
                StealthData data = Stealth.data(player);
                if (data.is(StealthData.Phase.ACTIVE) || data.is(StealthData.Phase.CHARGING)) {
                    Stealth.end(player);
                }
            }
            TrainingDummy.annotate(target, Component.translatable("betterpvp.ink.revealed").withStyle(ChatFormatting.AQUA));
            revealed++;
        }
        InkCloud.dissipate(level, at, 0.5);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GLOW_SQUID_SQUIRT, SoundSource.PLAYERS, 1.2F, 1.2F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GLOW_INK_SAC_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
        flash(level, at, radius);
        return revealed;
    }

    /** A shell of glow ink flying out to the edge, and sparks in the middle. */
    private static void flash(ServerLevel level, Vec3 at, double radius) {
        RandomSource random = level.getRandom();
        ParticleBurst ink = ParticleBurst.of(ParticleTypes.GLOW_SQUID_INK, 0, 0.0, 0.0, 0.0, radius * 0.08);
        for (int i = 0; i < 40; i++) {
            double u = random.nextDouble() * 2.0 - 1.0;
            double angle = random.nextDouble() * Math.PI * 2.0;
            double flat = Math.sqrt(1.0 - u * u);
            ink.at(at.x, at.y, at.z, flat * Math.cos(angle), u * 0.6, flat * Math.sin(angle));
        }
        ink.send(level);
        ParticleBurst.of(ParticleTypes.GLOW, 20, radius * 0.3, radius * 0.2, radius * 0.3, 0.05).at(at.x, at.y, at.z).send(level);
    }
}
