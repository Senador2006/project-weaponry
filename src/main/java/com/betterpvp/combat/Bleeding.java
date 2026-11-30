package com.betterpvp.combat;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModEffects;
import com.betterpvp.registry.ModParticles;
import com.betterpvp.registry.ModSounds;

import net.minecraft.sounds.SoundSource;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Sangramento (v0.3.0, Etapa A): {@code bleeding.damage} every {@code bleeding.intervalTicks} for
 * {@code bleeding.durationTicks}. The damage type ({@code betterpvp:bleeding}) bypasses armor,
 * Protection, shields and the target's i-frames (Resistance still counts); applying it again only renews the time. Milk clears it like
 * any effect. The one who caused it gets the kill credit, but its ticks are not hits: no direct
 * entity, so combos, parries and the dagger rules ignore them.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class Bleeding {
    public static final ResourceKey<DamageType> DAMAGE_TYPE =
            ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(BetterPvP.MODID, "bleeding"));

    /** Starts (or renews) the bleeding on {@code target}; {@code cause} gets the credit for its damage. */
    public static void apply(LivingEntity target, @Nullable Entity cause) {
        target.addEffect(new MobEffectInstance(ModEffects.BLEEDING, ServerConfig.BLEEDING_DURATION.getAsInt()), cause);
        target.setData(ModAttachments.BLEEDING_CAUSE, cause != null ? cause.getId() : -1);
    }

    public static boolean isBleeding(LivingEntity entity) {
        return entity.hasEffect(ModEffects.BLEEDING);
    }

    /** One bleeding tick. */
    public static void hurt(ServerLevel level, LivingEntity target) {
        Entity cause = target.hasData(ModAttachments.BLEEDING_CAUSE) ? level.getEntity(target.getData(ModAttachments.BLEEDING_CAUSE)) : null;
        if (cause != null && !cause.isAlive()) {
            cause = null;
        }
        DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DAMAGE_TYPE), null, cause);
        target.hurtServer(level, source, ServerConfig.BLEEDING_DAMAGE.get().floatValue());
        level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.BLEEDING_TICK.get(), SoundSource.HOSTILE, 0.5F,
                0.9F + level.getRandom().nextFloat() * 0.2F);
        level.sendParticles(ModParticles.BLOOD.get(), target.getX(), target.getY(0.6), target.getZ(), 8, 0.2, 0.3, 0.2, 0.0);
    }

    /**
     * A bleeding tick goes through the i-frames (damage type tag) but must not change them either:
     * the target keeps the immunity it had, so it doesn't eat or reset the melee hits around it.
     */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().is(DAMAGE_TYPE)) {
            event.getContainer().setPostAttackInvulnerabilityTicks(event.getEntity().invulnerableTime);
        }
    }

    private Bleeding() {}
}
