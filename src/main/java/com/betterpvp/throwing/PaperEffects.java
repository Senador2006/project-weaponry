package com.betterpvp.throwing;

import org.jspecify.annotations.Nullable;

import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.gadget.Entangle;
import com.betterpvp.gadget.InkCloud;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What each paper does where the blade stops (v1.2.0, Etapa E). */
public final class PaperEffects {
    /** Push at the middle of the blast; it fades to a third at the edge. */
    private static final double BLAST_PUSH = 0.9;

    public static void apply(ServerLevel level, ThrownBlade blade, ThrowPaper.Kind kind, Vec3 at, @Nullable Entity hit) {
        switch (kind) {
            case EXPLOSIVE -> blast(level, blade, at);
            case INK -> InkCloud.burst(level, at,
                    ServerConfig.SPEC.isLoaded() ? ServerConfig.PAPER_INK_RADIUS.get() : 2.0,
                    ServerConfig.SPEC.isLoaded() ? ServerConfig.PAPER_INK_TICKS.getAsInt() : 60);
            case WEB -> {
                if (hit instanceof LivingEntity living) {
                    Entangle.apply(living, blade, ServerConfig.SPEC.isLoaded() ? ServerConfig.PAPER_WEB_TICKS.getAsInt() : 20);
                }
            }
        }
    }

    /**
     * The Papel Explosivo: {@code paperExplosionDamage} in the middle, falling to nothing at
     * {@code paperExplosionRadius}, and a push away from it. Never a block, never fire (it isn't a
     * vanilla explosion at all, so no setting can turn that on). The thrower takes it too.
     */
    public static void blast(ServerLevel level, ThrownBlade blade, Vec3 at) {
        double radius = ServerConfig.SPEC.isLoaded() ? ServerConfig.PAPER_EXPLOSION_RADIUS.get() : 1.5;
        float damage = ServerConfig.SPEC.isLoaded() ? ServerConfig.PAPER_EXPLOSION_DAMAGE.get().floatValue() : 3.0F;
        Entity owner = blade.getOwner();
        DamageSource source = level.damageSources().explosion(blade, owner);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius + 1.0))) {
            Vec3 middle = target.getBoundingBox().getCenter();
            double distance = Math.min(middle.distanceTo(at), target.position().distanceTo(at));
            if (distance > radius || target.isSpectator()) {
                continue;
            }
            double falloff = 1.0 - distance / radius;
            target.invulnerableTime = 0; // the blade's own hit just now doesn't swallow the blast
            if (damage * falloff > 0.0) {
                target.hurtServer(level, source, (float) (damage * falloff));
            }
            Vec3 away = middle.subtract(at);
            Vec3 direction = away.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 1.0, 0.0) : away.normalize();
            double push = BLAST_PUSH * (0.33 + 0.67 * falloff);
            target.push(direction.x * push, Math.max(0.15, direction.y * push * 0.5), direction.z * push);
            target.hurtMarked = true;
            if (target instanceof ServerPlayer player) {
                player.hurtMarked = true;
            }
            TrainingDummy.annotate(target, Component.translatable("betterpvp.paper.explosive.hit").withStyle(ChatFormatting.RED));
        }
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 12, 0.3, 0.3, 0.3, 0.02);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.5F, 1.5F);
    }

    private PaperEffects() {}
}
