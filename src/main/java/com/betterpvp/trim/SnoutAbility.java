package com.betterpvp.trim;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.registry.ModParticles;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Focinho (Snout, tier III — the bastion, piglins and hoglins): "Investida do Hoglin". A charge of
 * {@code snout.distance} straight ahead in {@code snout.durationTicks} (8 blocks in 0.5 s). Whoever
 * is in the way takes {@code snout.damage} and is thrown up and back, like a hoglin does (bosses
 * take the damage only). While charging the player takes no knockback and half the damage. It
 * stops at a wall. An opener, or the end of whoever runs.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class SnoutAbility implements TrimAbility {
    /** Each charging player's direction (flat): the charge goes straight, wherever it looks. */
    private static final Map<UUID, Vec3> DIRECTIONS = new HashMap<>();

    private static final int DUST = 0xE0B983;

    @Override
    public int tier() {
        return 3;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_CHARGE;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.TUSK;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.SNOUT;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.SNOUT_TICKS.getAsInt() : 10;
    }

    @Override
    public boolean isMovement() {
        return true;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z);
        DIRECTIONS.put(player.getUUID(), flat.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, player.getYRot()) : flat.normalize());
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.HOGLIN_ANGRY, SoundSource.PLAYERS, 1.2F, 1.0F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.5F, 1.6F);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        Vec3 direction = DIRECTIONS.get(player.getUUID());
        if (direction == null) {
            state.finished = true;
            return;
        }
        if (age >= 2 && player.horizontalCollision) {
            state.finished = true; // into a wall
            return;
        }
        double speed = speed();
        // the server sets the speed every tick: the client moves the player, so it is sent each time
        player.setDeltaMovement(direction.x * speed, Math.min(player.getDeltaMovement().y, 0.0), direction.z * speed);
        player.hurtMarked = true;
        player.resetFallDistance();
        ram(player, state, direction, speed);
        dust(player);
        if (age % 2 == 0) {
            TrimVisuals.hoop(player.level(), player.position().add(0.0, 0.9, 0.0).subtract(direction.scale(0.7)), direction, 1.1, DUST, 0);
        }
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        Vec3 direction = DIRECTIONS.remove(player.getUUID());
        if (direction != null) {
            // brakes: no long slide after the charge
            Vec3 motion = player.getDeltaMovement();
            player.setDeltaMovement(motion.x * 0.3, motion.y, motion.z * 0.3);
            player.hurtMarked = true;
        }
    }

    /** Hits each enemy in front of the player (this tick's stretch of the charge) once. */
    public static void ram(ServerPlayer player, TrimState state, Vec3 direction, double speed) {
        ServerLevel level = player.level();
        AABB area = player.getBoundingBox().expandTowards(direction.scale(speed + 0.6)).inflate(0.4, 0.0, 0.4);
        float damage = (float) (ServerConfig.SPEC.isLoaded() ? ServerConfig.SNOUT_DAMAGE.get() : 6.0);
        double strength = ServerConfig.SPEC.isLoaded() ? ServerConfig.SNOUT_THROW.get() : 1.0;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area,
                e -> TrimTargets.isEnemy(player, e) && !state.touched.contains(e.getId()))) {
            state.touched.add(target.getId());
            if (damage > 0.0F) {
                target.hurtServer(level, player.damageSources().mobAttack(player), damage);
            }
            if (TrimTargets.resistsControl(target)) {
                TrimTargets.annotateImmune(target);
            } else if (strength > 0.0) {
                target.push(direction.x * strength, 0.6 * strength, direction.z * strength);
                target.hurtMarked = true;
            }
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.HOGLIN_ATTACK, SoundSource.PLAYERS, 1.0F, 1.0F);
            ParticleBurst.of(ParticleTypes.CRIT, 12, 0.3, 0.4, 0.3, 0.3).at(target.getX(), target.getY(0.5), target.getZ()).send(level);
            ParticleBurst.of(ModParticles.IMPACT_RING.get(), 0, 0.0, 0.0, 0.0, 1.0).at(target.getX(), target.getY(0.6), target.getZ(), 1.0, 0.0, 0.0).send(level);
            LegendaryEffects.shockRing(level, target.position(), 1.8, DUST, 0);
            TrainingDummy.annotate(target, Component.translatable("betterpvp.trim.snout.hit").withStyle(ChatFormatting.RED));
        }
    }

    private static void dust(ServerPlayer player) {
        BlockPos below = player.blockPosition().below();
        BlockState ground = player.level().getBlockState(below);
        if (!ground.isAir()) {
            ParticleBurst.of(new BlockParticleOption(ParticleTypes.BLOCK, ground), 6, 0.3, 0.05, 0.3, 0.1)
                    .at(player.getX(), player.getY() + 0.1, player.getZ()).send(player.level());
        }
    }

    /** Blocks per tick: the distance spread over the ticks. */
    public static double speed() {
        double distance = ServerConfig.SPEC.isLoaded() ? ServerConfig.SNOUT_DISTANCE.get() : 8.0;
        return distance / Math.max(1, ServerConfig.SPEC.isLoaded() ? ServerConfig.SNOUT_TICKS.getAsInt() : 10);
    }

    /** The direction {@code player} is charging in, or null. */
    public static Vec3 direction(ServerPlayer player) {
        return DIRECTIONS.get(player.getUUID());
    }

    private static boolean charging(LivingEntity entity) {
        return entity instanceof ServerPlayer player && ServerTrims.isActive(player, TrimPatterns.SNOUT);
    }

    /** Half the damage while charging. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (charging(event.getEntity())) {
            double taken = ServerConfig.SPEC.isLoaded() ? ServerConfig.SNOUT_DAMAGE_TAKEN.get() : 0.5;
            event.setAmount((float) (event.getAmount() * taken));
        }
    }

    /** No knockback while charging. */
    @SubscribeEvent
    static void onKnockBack(LivingKnockBackEvent event) {
        if (charging(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        DIRECTIONS.clear();
    }
}
