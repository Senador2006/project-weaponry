package com.betterpvp.trim;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Silêncio (Silence, tier V — the ancient city, the rarest trim; the Warden and the dark):
 * for {@code silence.durationTicks} (20 s) the player has <b>Strength III</b> and its melee hits
 * <b>ignore 10% of the armor</b> (where the Rompe-Terra ignores 25%). Enemies within
 * {@code silence.darknessRadius} when it starts get <b>Darkness for 10 s</b>, and so does every
 * enemy the player hits while it lasts (renewed). Bosses take no Darkness. It transforms the
 * player: the answer is to run and make it spend the 20 s.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class SilenceAbility implements TrimAbility {
    private static final int ECHO = 0x33E1EE;
    private static final int DEEP = 0x0B5C68;

    @Override
    public int tier() {
        return 5;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_ROAR;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.MOON;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.SILENCE;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.SILENCE_DURATION.getAsInt() : 400;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        TrimEffects.give(player, MobEffects.STRENGTH, strengthLevel(), durationTicks());
        ServerLevel level = player.level();
        double radius = ServerConfig.SPEC.isLoaded() ? ServerConfig.SILENCE_DARKNESS_RADIUS.get() : 16.0;
        darken(player, radius);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_ROAR, SoundSource.PLAYERS, 1.2F, 1.0F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_EMERGE, SoundSource.PLAYERS, 0.8F, 1.2F);
        ParticleBurst.of(ParticleTypes.SCULK_SOUL, 14, 1.0, 0.8, 1.0, 0.05).at(player.getX(), player.getY() + 1.0, player.getZ()).send(level);
        for (int i = 0; i < 4; i++) { // the roar, ring after ring
            LegendaryEffects.shockRing(level, player.position().add(0.0, 0.02 * i, 0.0), Math.min(radius, 12.0) * (1.0 - i * 0.18), i % 2 == 0 ? DEEP : ECHO, i * 3);
        }
        TrimVisuals.perimeter(level, player.position(), radius, ECHO);
        TrimVisuals.fireRing(level, player.position(), 0.8, 24, ECHO, 0.3);
        TrimVisuals.flames(level, TrimVisuals.middle(player), 20, 0.6, 0.8, DEEP, 0.28);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        if (age % 3 == 0) {
            TrimVisuals.flames(player.level(), player.position().add(0.0, 0.6, 0.0), 1, 0.45, 0.6, age % 2 == 0 ? DEEP : ECHO, 0.2);
        }
        if (age % 10 == 0) {
            ParticleBurst.of(ParticleTypes.SCULK_CHARGE_POP, 3, 0.5, 0.1, 0.5, 0.0).at(player.getX(), player.getY() + 0.1, player.getZ())
                    .send(player.level());
        }
        if (age % 40 == 20) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS,
                    1.0F, 1.0F);
            LegendaryEffects.shockRing(player.level(), player.position(), 2.6, ECHO, 0);
        }
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        TrimEffects.takeBack(player, MobEffects.STRENGTH, strengthLevel(), state.activeEnd - player.level().getGameTime());
    }

    /** Darkness on every enemy within {@code radius} (bosses spared); how many got it. */
    public static int darken(ServerPlayer player, double radius) {
        if (radius <= 0.0) {
            return 0;
        }
        int count = 0;
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, new AABB(player.position(), player.position())
                .inflate(radius), e -> TrimTargets.isEnemy(player, e) && e.distanceToSqr(player) <= radius * radius)) {
            if (darken(player, target)) {
                count++;
            }
        }
        return count;
    }

    /** Darkness (renewed) on {@code target}, unless it is a boss. */
    private static boolean darken(ServerPlayer player, LivingEntity target) {
        if (TrimTargets.resistsControl(target)) {
            TrimTargets.annotateImmune(target);
            return false;
        }
        int ticks = ServerConfig.SPEC.isLoaded() ? ServerConfig.SILENCE_DARKNESS_TICKS.getAsInt() : 200;
        target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, ticks, 0, false, false, true), player);
        TrainingDummy.annotate(target, Component.translatable("betterpvp.trim.silence.hit").withStyle(ChatFormatting.DARK_AQUA));
        return true;
    }

    private static boolean active(LivingEntity entity) {
        return entity instanceof ServerPlayer player && ServerTrims.isActive(player, TrimPatterns.SILENCE);
    }

    /** Its hits: Darkness renewed on the enemy; in melee, part of the armor ignored. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player) || !active(player) || !TrimTargets.isEnemy(player, event.getEntity())) {
            return;
        }
        darken(player, event.getEntity());
        if (source.getDirectEntity() == player) {
            float keep = 1.0F - (float) (ServerConfig.SPEC.isLoaded() ? ServerConfig.SILENCE_ARMOR_PIERCE.get() : 0.1);
            event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> reduction * keep);
        }
    }

    private static int strengthLevel() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.SILENCE_STRENGTH_LEVEL.getAsInt() : 3;
    }
}
