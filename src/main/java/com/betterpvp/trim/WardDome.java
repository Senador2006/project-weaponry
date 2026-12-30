package com.betterpvp.trim;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.registry.ModEntities;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Proteção's dome (v1.3.0): a sphere of {@code ward.radius} that stays where it was raised.
 * <b>Projectiles from outside don't get in</b> (whoever is inside is covered: it is a wall, not a
 * buff); each one stopped wears it down by its damage, and at {@code ward.domeHealth} it breaks.
 * Its owner has Resistance III while inside; an enemy inside is pushed out the first time and has
 * Slowness I while it stays (bosses: neither). Only particles; places nothing, never saved.
 */
public class WardDome extends Entity {
    private static final int COLOR = 0x35D6D6;
    private static final int PLATES = 60;
    /** Damage a stopped projectile does to the dome when it isn't an arrow (a trident, a fireball...). */
    private static final float OTHER_PROJECTILE_DAMAGE = 4.0F;
    private static final int SLOW_TICKS = 10;
    private static final double ARROW_BASE_DAMAGE = 2.0;

    private @Nullable UUID owner;
    private double radius = 4.0;
    private int lifetime = 160;
    private float health = 40.0F;
    private final Set<Integer> pushed = new HashSet<>();

    public WardDome(EntityType<? extends WardDome> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** A dome centered on {@code at} (its middle on the ground), for {@code lifetime} ticks. */
    public static WardDome raise(ServerLevel level, @Nullable Player owner, Vec3 at, double radius, int lifetime, float health) {
        WardDome dome = new WardDome(ModEntities.WARD_DOME.get(), level);
        dome.owner = owner == null ? null : owner.getUUID();
        dome.radius = radius;
        dome.lifetime = lifetime;
        dome.health = health;
        dome.setPos(at);
        level.addFreshEntity(dome);
        dome.shine(level, PLATES, 14);
        LegendaryEffects.shockRing(level, at, radius, COLOR, 0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.PLAYERS, 0.8F, 1.3F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 0.8F);
        return dome;
    }

    public double radius() {
        return radius;
    }

    public float health() {
        return health;
    }

    public boolean isOwnedBy(Entity entity) {
        return owner != null && owner.equals(entity.getUUID());
    }

    /** Whether {@code at} is inside the sphere. */
    public boolean contains(Vec3 at) {
        return at.distanceToSqr(position()) <= radius * radius;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        Player player = owner == null ? null : level.getPlayerByUUID(owner);
        if (tickCount > lifetime || player == null || !player.isAlive() || player.level() != level) {
            collapse();
            return;
        }
        guard(level);
        if (isRemoved()) {
            return;
        }
        shelter(level, player);
        if (tickCount % 3 == 0) {
            particles(level);
        }
    }

    /** Projectiles crossing in from outside stop on the dome and wear it. */
    public void guard(ServerLevel level) {
        Vec3 center = position();
        for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, new AABB(center, center).inflate(radius + 6.0),
                Entity::isAlive)) {
            Vec3 from = projectile.position();
            Vec3 to = from.add(projectile.getDeltaMovement());
            if (contains(from) || !crosses(from, to)) {
                continue;
            }
            // an arrow: vanilla's base damage (2) times its speed, what it would have dealt (Power not counted)
            float damage = projectile instanceof AbstractArrow
                    ? (float) Math.ceil(ARROW_BASE_DAMAGE * projectile.getDeltaMovement().length())
                    : OTHER_PROJECTILE_DAMAGE;
            Vec3 out = from.subtract(center).normalize();
            Vec3 at = center.add(out.scale(radius));
            TrimVisuals.plates(radius * 0.24, 0xC8FFFF, 10).at(at.x, at.y, at.z, out.x, out.y, out.z).send(level);
            TrimVisuals.hoop(level, at, out, 1.0, 0xC8FFFF, 0);
            level.playSound(null, from.x, from.y, from.z, SoundEvents.SCULK_BLOCK_HIT, SoundSource.PLAYERS, 1.2F, 0.8F);
            level.playSound(null, from.x, from.y, from.z, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.6F, 0.7F);
            projectile.discard();
            absorb(damage);
            if (isRemoved()) {
                return;
            }
        }
    }

    /** Whether the segment {@code from} → {@code to} (from outside) touches the sphere. */
    private boolean crosses(Vec3 from, Vec3 to) {
        Vec3 center = position();
        Vec3 step = to.subtract(from);
        double length = step.lengthSqr();
        double t = length < 1.0E-9 ? 0.0 : Math.clamp(center.subtract(from).dot(step) / length, 0.0, 1.0);
        return from.add(step.scale(t)).distanceToSqr(center) <= radius * radius;
    }

    /** {@code damage} taken from a stopped projectile; at 0 it breaks. */
    public void absorb(float damage) {
        health -= damage;
        if (health <= 0.0F) {
            collapse();
        }
    }

    /** The owner inside: Resistance; enemies inside: pushed out once, slowed while they stay. */
    public void shelter(ServerLevel level, Player player) {
        int resistance = ServerConfig.SPEC.isLoaded() ? ServerConfig.WARD_RESISTANCE_LEVEL.getAsInt() : 3;
        int left = Math.max(1, lifetime - tickCount);
        if (contains(player.position())) {
            MobEffectInstance effect = player.getEffect(MobEffects.RESISTANCE);
            if (resistance > 0 && (effect == null || effect.getAmplifier() < resistance - 1)) {
                TrimEffects.give(player, MobEffects.RESISTANCE, resistance, left);
            }
        } else {
            TrimEffects.takeBack(player, MobEffects.RESISTANCE, resistance, left);
        }
        int slowness = ServerConfig.SPEC.isLoaded() ? ServerConfig.WARD_SLOWNESS_LEVEL.getAsInt() : 1;
        double push = ServerConfig.SPEC.isLoaded() ? ServerConfig.WARD_PUSH.get() : 0.8;
        Vec3 center = position();
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
                e -> TrimTargets.isEnemy(player, e) && contains(e.position()))) {
            if (TrimTargets.resistsControl(target)) {
                continue;
            }
            if (pushed.add(target.getId()) && push > 0.0) {
                Vec3 away = new Vec3(target.getX() - getX(), 0.0, target.getZ() - getZ());
                away = away.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
                target.push(away.x * push, 0.25, away.z * push);
                target.hurtMarked = true;
                level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SCULK_CLICKING, SoundSource.PLAYERS, 1.0F, 1.0F);
                TrainingDummy.annotate(target, Component.translatable("betterpvp.trim.ward.hit").withStyle(ChatFormatting.DARK_AQUA));
            }
            if (slowness > 0) {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOW_TICKS, slowness - 1, false, false, true));
            }
        }
    }

    /** Falls: a burst of sculk; the owner's Resistance goes with it. */
    public void collapse() {
        if (isRemoved()) {
            return;
        }
        if (level() instanceof ServerLevel level) {
            shine(level, PLATES, 9);
            LegendaryEffects.shockRing(level, position(), radius * 1.5, COLOR, 0);
            ParticleBurst.of(ParticleTypes.SCULK_SOUL, 16, radius / 2.0, radius / 3.0, radius / 2.0, 0.05)
                    .at(getX(), getY() + radius / 3.0, getZ()).send(level);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.PLAYERS, 1.2F, 0.8F);
            Player player = owner == null ? null : level.getPlayerByUUID(owner);
            if (player != null) {
                int resistance = ServerConfig.SPEC.isLoaded() ? ServerConfig.WARD_RESISTANCE_LEVEL.getAsInt() : 3;
                TrimEffects.takeBack(player, MobEffects.RESISTANCE, resistance, Math.max(1, lifetime - tickCount));
            }
        }
        discard();
    }

    /** The dome's plates, a few lighting up at a time, and its edge on the ground. */
    private void particles(ServerLevel level) {
        shine(level, PLATES / 5, 16);
        if (tickCount % 9 == 0) {
            TrimVisuals.perimeter(level, position(), radius, COLOR);
        }
        if (tickCount % 12 == 0) {
            ParticleBurst.of(ParticleTypes.SCULK_CHARGE_POP, 6, radius / 2.0, 0.1, radius / 2.0, 0.0).at(getX(), getY() + 0.1, getZ())
                    .send(level);
        }
    }

    /** Lights up {@code count} of the plates (all of them: {@link #PLATES}), for {@code ticks}. */
    private void shine(ServerLevel level, int count, int ticks) {
        ParticleBurst plates = TrimVisuals.plates(radius * 0.21, COLOR, ticks);
        int first = level.getRandom().nextInt(PLATES);
        int step = count >= PLATES ? 1 : 13; // no common factor with PLATES: never the same one twice
        for (int i = 0; i < count; i++) {
            Vec3 out = plate((first + i * step) % PLATES);
            plates.at(getX() + out.x * radius, getY() + out.y * radius, getZ() + out.z * radius, out.x, out.y, out.z);
        }
        plates.send(level);
    }

    /** Where plate {@code index} is on a dome of radius 1: a spiral from the ground to the top, evenly spread. */
    private static Vec3 plate(int index) {
        double y = 0.06 + 0.94 * (index + 0.5) / PLATES;
        double r = Math.sqrt(Math.max(0.0, 1.0 - y * y));
        double a = index * Math.PI * (3.0 - Math.sqrt(5.0));
        return new Vec3(Math.cos(a) * r, y, Math.sin(a) * r);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        // never saved (noSave)
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }
}
