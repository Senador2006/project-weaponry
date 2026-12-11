package com.betterpvp.trim;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.ParryMechanics;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.registry.ModEffects;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Olho do Tempo (v1.3.2; Explorador, Olho, Parafuso and Maré, all emerald): for a few seconds the
 * player parries everything aimed at them (melee hits like the parry key, projectiles and
 * explosions too), and time slows down around them: every enemy player and hostile mob within the
 * radius gets {@link SlowMotionEffect Câmera Lenta} while inside. The price: Weakness while it lasts.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class TimeEyeAbility implements TrimAbility {
    public static final String NAME = "time_eye";
    public static final String ID = BetterPvP.MODID + ":" + NAME;
    private static final int COLOR = 0x3FCF7A;
    /** The aura is checked this often; the slow motion it gives lasts a little longer, so it never flickers. */
    private static final int AURA_INTERVAL = 2;
    private static final int AURA_TICKS = 6;

    @Override
    public int tier() {
        return 5;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.TIME_EYE;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.TIME_EYE_DURATION.getAsInt() : 120;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        int weakness = weaknessLevel();
        if (weakness > 0) {
            TrimEffects.give(player, MobEffects.WEAKNESS, weakness, durationTicks());
        }
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 0.5F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 0.6F);
        ParticleBurst.of(ParticleTypes.HAPPY_VILLAGER, 30, 0.6, 1.0, 0.6, 0.0).at(player.getX(), player.getY() + 1.0, player.getZ()).send(level);
        ring(level, player, radius());
        slowAround(player);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        if (age % AURA_INTERVAL == 0) {
            slowAround(player);
        }
        if (age % 10 == 0) {
            ring(player.level(), player, radius());
        }
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        int weakness = weaknessLevel();
        if (weakness > 0) {
            TrimEffects.takeBack(player, MobEffects.WEAKNESS, weakness, state.activeEnd - player.level().getGameTime());
        }
        // the slow motion it gave runs out by itself within AURA_TICKS
    }

    /** Câmera Lenta on every enemy inside the radius (bosses are immune to control). */
    private static void slowAround(ServerPlayer player) {
        double radius = radius();
        ServerLevel level = player.level();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
                entity -> entity.distanceToSqr(player) <= radius * radius && slows(player, entity))) {
            if (TrimTargets.resistsControl(target)) {
                continue;
            }
            boolean fresh = !SlowMotionEffect.has(target);
            target.addEffect(new MobEffectInstance(ModEffects.SLOW_MOTION, AURA_TICKS, 0, false, true, true), player);
            if (fresh) {
                ParticleBurst.of(new DustParticleOptions(COLOR, 1.0F), 10, 0.3, 0.6, 0.3, 0.0)
                        .at(target.getX(), target.getY(0.6), target.getZ()).send(level);
                TrainingDummy.annotate(target, Component.translatable("betterpvp.trim.time_eye.slowed").withStyle(ChatFormatting.GREEN));
            }
        }
    }

    /** Players and hostile mobs that are enemies of {@code player} (and training dummies, to test with). */
    static boolean slows(ServerPlayer player, Entity entity) {
        if (!TrimTargets.isEnemy(player, entity)) {
            return false;
        }
        return entity instanceof Player || entity instanceof Enemy || entity instanceof TrainingDummy;
    }

    /** An emerald ring as wide as the slow motion, at the player's feet. */
    private static void ring(ServerLevel level, ServerPlayer player, double radius) {
        int points = (int) Math.min(120, radius * 6);
        ParticleBurst ring = ParticleBurst.of(new DustParticleOptions(COLOR, 1.2F), 1, 0.0, 0.0, 0.0, 0.0);
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2.0 * i / points;
            ring.at(player.getX() + Math.cos(angle) * radius, player.getY() + 0.2, player.getZ() + Math.sin(angle) * radius);
        }
        ring.send(level);
    }

    /** Whether {@code entity} is a player running the Olho do Tempo now. */
    public static boolean active(Entity entity) {
        return entity instanceof ServerPlayer player && ServerTrims.isActive(player, ID);
    }

    /**
     * Everything aimed at the player is parried: any damage that comes from another entity (a hit,
     * a projectile, an explosion, a spell). What comes from no one (falling, fire, drowning) still
     * hurts. A melee attacker is frozen in the air, as by the parry key.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !active(player)) {
            return;
        }
        DamageSource source = event.getSource();
        Entity cause = source.getEntity();
        Entity direct = source.getDirectEntity();
        boolean fromOther = (cause != null && cause != player) || (direct != null && direct != player);
        if (!fromOther) {
            return;
        }
        event.setCanceled(true);
        ParryMechanics.deflect(player, source);
    }

    private static double radius() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.TIME_EYE_RADIUS.get() : 10.0;
    }

    private static int weaknessLevel() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.TIME_EYE_WEAKNESS_LEVEL.getAsInt() : 1;
    }
}
