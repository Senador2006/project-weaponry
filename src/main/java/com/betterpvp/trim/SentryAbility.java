package com.betterpvp.trim;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.Stealth;
import com.betterpvp.combat.StealthData;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Sentinela (Sentry, tier I — pillager outposts, the watchtower): "Olhos da Torre". Every enemy
 * within {@code sentry.radius} <b>glows</b> (seen through walls) and loses Stealth and
 * Invisibility, like a Bolsa de Tinta Brilhante around the player. While they glow, the player's
 * arrows and bolts deal {@code projectileBonus} more to them. Against ninjas, daggers and whoever runs.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class SentryAbility implements TrimAbility {
    /** Who each Sentinela marked: target → (who marked it, until when). Few at a time; server only. */
    private static final Map<UUID, Mark> MARKS = new HashMap<>();

    private record Mark(UUID caster, long until) {}

    private static final int LIGHT = 0xFFDC7A;

    @Override
    public int tier() {
        return 1;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_GAZE;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.EYE;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.SENTRY;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        reveal(player);
        return true;
    }

    /** The reveal itself, within {@code sentry.radius}; returns how many enemies it reached. */
    public static int reveal(ServerPlayer player) {
        return reveal(player, ServerConfig.SPEC.isLoaded() ? ServerConfig.SENTRY_RADIUS.get() : 24.0);
    }

    /** The reveal within {@code radius} (the GameTests use a short one). */
    public static int reveal(ServerPlayer player, double radius) {
        ServerLevel level = player.level();
        int ticks = ServerConfig.SPEC.isLoaded() ? ServerConfig.SENTRY_GLOW_TICKS.getAsInt() : 200;
        long until = level.getGameTime() + ticks;
        Vec3 eyes = player.getEyePosition();
        MARKS.values().removeIf(mark -> mark.until() <= level.getGameTime());
        int count = 0;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(eyes, eyes).inflate(radius),
                e -> TrimTargets.isEnemy(player, e) && e.distanceToSqr(eyes) <= radius * radius)) {
            target.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks, 0, false, true, true));
            target.removeEffect(MobEffects.INVISIBILITY);
            if (target instanceof ServerPlayer revealed) {
                StealthData data = Stealth.data(revealed);
                if (data.is(StealthData.Phase.ACTIVE) || data.is(StealthData.Phase.CHARGING)) {
                    Stealth.end(revealed);
                }
            }
            MARKS.put(target.getUUID(), new Mark(player.getUUID(), until));
            TrainingDummy.annotate(target, Component.translatable("betterpvp.trim.sentry.hit").withStyle(ChatFormatting.GOLD));
            TrimVisuals.symbol(level, target, TrimSymbol.EYE, LIGHT, 0.34);
            TrimVisuals.burst(level, target, 10, LIGHT, 0.09, 0.12);
            count++;
        }
        // the watchtower: a column of light over the player and the alarm running out
        TrimVisuals.beam(level, player.position().add(0.0, 2.2, 0.0), 26.0, LIGHT, 0.45, 24);
        LegendaryEffects.shockRing(level, player.position(), Math.min(radius, 12.0), LIGHT, 0);
        LegendaryEffects.shockRing(level, player.position(), Math.min(radius, 8.0), 0xFFF6D6, 4);
        TrimVisuals.perimeter(level, player.position(), radius, LIGHT);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1.2F, 1.2F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.0F, 1.0F);
        return count;
    }

    /** Whether {@code caster}'s Sentinela marks {@code target} now. */
    public static boolean isMarkedBy(LivingEntity target, UUID caster) {
        Mark mark = MARKS.get(target.getUUID());
        return mark != null && mark.caster().equals(caster) && target.level().getGameTime() < mark.until()
                && target.hasEffect(MobEffects.GLOWING);
    }

    /** The player's arrows and bolts (not tridents) deal more to whoever its Sentinela made glow. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (MARKS.isEmpty() || !(event.getSource().getDirectEntity() instanceof AbstractArrow arrow) || arrow instanceof ThrownTrident
                || !(event.getSource().getEntity() instanceof ServerPlayer shooter) || !isMarkedBy(event.getEntity(), shooter.getUUID())) {
            return;
        }
        double bonus = ServerConfig.SPEC.isLoaded() ? ServerConfig.SENTRY_PROJECTILE_BONUS.get() : 0.2;
        event.setAmount((float) (event.getAmount() * (1.0 + bonus)));
        TrainingDummy.annotate(event.getEntity(), Component.translatable("betterpvp.trim.sentry.bonus",
                Math.round(bonus * 100.0)).withStyle(ChatFormatting.GOLD));
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        MARKS.clear();
    }
}
