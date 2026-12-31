package com.betterpvp.trim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Pináculo (Spire, tier IV — the End city, the shulkers of its towers): "Balas do Shulker".
 * {@code spire.bullets} vanilla shulker bullets that chase the enemies within {@code spire.range}
 * (shared among them, the nearest first; all at one if it is alone). Each one: {@code spire.hitDamage}
 * and <b>Levitation for 2 s</b> (not vanilla's 10 s), then the fall does the rest. Bosses take the
 * damage only. Crowd control: everybody off the ground, good with bow and crossbow.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class SpireAbility implements TrimAbility {
    /** Tag on the bullets, so one loaded from disk (its chunk saved while it flew) goes away. */
    public static final String TAG = "betterpvp.trim_bullet";
    /** Bullet (entity UUID) → the enemy it chases. Server only, a few at a time. */
    private static final Map<UUID, UUID> TARGETS = new HashMap<>();

    private static final int PURPUR = 0xD59BE6;

    @Override
    public int tier() {
        return 4;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_STORM;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.SPIRE;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        List<LivingEntity> targets = targets(player);
        if (targets.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("betterpvp.trim.spire.no_target").withStyle(ChatFormatting.GRAY));
            return false; // nobody in range: no recharge spent
        }
        ServerLevel level = player.level();
        int bullets = ServerConfig.SPEC.isLoaded() ? ServerConfig.SPIRE_BULLETS.getAsInt() : 6;
        Direction.Axis[] axes = Direction.Axis.values();
        for (int i = 0; i < bullets; i++) {
            LivingEntity target = targets.get(i % targets.size());
            ShulkerBullet bullet = new ShulkerBullet(level, player, target, axes[i % axes.length]);
            // a crown of bullets over the head, so they don't all leave from one spot
            double angle = Math.PI * 2.0 * i / bullets;
            bullet.snapTo(player.getX() + Math.cos(angle) * 0.8, player.getY() + 2.2, player.getZ() + Math.sin(angle) * 0.8,
                    bullet.getYRot(), bullet.getXRot());
            bullet.addTag(TAG);
            TrimVisuals.motes(level, bullet.position(), 4, 0.15, 0.15, PURPUR, 0.11);
            TARGETS.put(bullet.getUUID(), target.getUUID());
            if (!level.addFreshEntity(bullet)) {
                TARGETS.remove(bullet.getUUID());
            }
        }
        TrimVisuals.circle(level, player.position().add(0.0, 2.2, 0.0), 1.1, PURPUR);
        LegendaryEffects.shockRing(level, player.position(), 2.6, PURPUR, 0);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SHULKER_SHOOT, SoundSource.PLAYERS, 1.5F, 0.9F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SHULKER_OPEN, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    /** The enemies in range and in sight, nearest first (at most one per bullet). */
    public static List<LivingEntity> targets(ServerPlayer player) {
        double range = ServerConfig.SPEC.isLoaded() ? ServerConfig.SPIRE_RANGE.get() : 16.0;
        int bullets = ServerConfig.SPEC.isLoaded() ? ServerConfig.SPIRE_BULLETS.getAsInt() : 6;
        Vec3 at = player.position();
        List<LivingEntity> found = new ArrayList<>(player.level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(range),
                e -> TrimTargets.isEnemy(player, e) && e.distanceToSqr(player) <= range * range && player.hasLineOfSight(e)));
        found.sort(Comparator.comparingDouble(e -> e.distanceToSqr(player)));
        return found.size() > bullets ? new ArrayList<>(found.subList(0, bullets)) : found;
    }

    /** The enemy {@code bullet} was sent after, if it is one of the Pináculo's. */
    public static @Nullable UUID targetOf(Entity bullet) {
        return TARGETS.get(bullet.getUUID());
    }

    /** A bullet hits {@code target}: the damage and a short Levitation (bosses: the damage only), then it pops. */
    public static void strike(ShulkerBullet bullet, ServerPlayer owner, LivingEntity target) {
        ServerLevel level = owner.level();
        float damage = (float) (ServerConfig.SPEC.isLoaded() ? ServerConfig.SPIRE_DAMAGE.get() : 6.0);
        int levitation = ServerConfig.SPEC.isLoaded() ? ServerConfig.SPIRE_LEVITATION_TICKS.getAsInt() : 40;
        boolean hurt = damage <= 0.0F || target.hurtServer(level, bullet.damageSources().mobProjectile(bullet, owner), damage);
        if (hurt && levitation > 0) {
            if (TrimTargets.resistsControl(target)) {
                TrimTargets.annotateImmune(target);
            } else {
                target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, levitation), owner);
                TrainingDummy.annotate(target, Component.translatable("betterpvp.trim.spire.hit").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
        pop(level, bullet);
    }

    private static void pop(ServerLevel level, ShulkerBullet bullet) {
        TrimVisuals.burst(level, bullet, 16, PURPUR, 0.12, 0.2);
        LegendaryEffects.shockRing(level, bullet.position(), 1.2, PURPUR, 0);
        level.playSound(null, bullet.getX(), bullet.getY(), bullet.getZ(), SoundEvents.SHULKER_BULLET_HIT, SoundSource.PLAYERS, 1.0F, 1.0F);
        TARGETS.remove(bullet.getUUID());
        bullet.discard();
    }

    /** The Pináculo's bullets hit in their own way: only enemies, 2 s of Levitation. */
    @SubscribeEvent
    static void onImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof ShulkerBullet bullet) || !bullet.entityTags().contains(TAG)
                || !(bullet.level() instanceof ServerLevel level)) {
            return;
        }
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit)) {
            return; // a wall: vanilla's own pop
        }
        event.setCanceled(true);
        if (!(bullet.getOwner() instanceof ServerPlayer owner) || !owner.isAlive()) {
            pop(level, bullet);
        } else if (hit.getEntity() instanceof LivingEntity target && TrimTargets.isEnemy(owner, target)) {
            strike(bullet, owner, target);
        }
        // the owner, its pets, its allies: the bullet flies through
    }

    /** A bullet loaded from disk has no owner around any more: gone. */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity() instanceof ShulkerBullet bullet && bullet.entityTags().contains(TAG)
                && !TARGETS.containsKey(bullet.getUUID())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof ShulkerBullet bullet && bullet.getRemovalReason() != null
                && bullet.getRemovalReason().shouldDestroy()) {
            TARGETS.remove(bullet.getUUID());
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        TARGETS.clear();
    }
}
