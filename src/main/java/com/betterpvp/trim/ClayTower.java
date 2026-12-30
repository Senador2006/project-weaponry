package com.betterpvp.trim;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.betterpvp.config.ServerConfig;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.registry.ModEntities;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Moldador's Torre de Barro (v1.3.0): a terracotta tower, {@link #WIDTH} × {@link #WIDTH}
 * blocks and {@code shaper.towerHeight} tall, with merlons on the corners of the top. It rises out
 * of the ground in {@link #RISE_TICKS} under its owner (who is thrown up onto it) and pushes out
 * whoever stands there. It is a solid entity (like a boat or a shulker): it can be stood on, hit
 * and shot; no block is ever placed. The merlons stop projectiles coming over the edge from below,
 * so the owner shoots from above in cover. It falls apart after {@code durationTicks} or
 * {@code towerHealth} damage, and its owner gets Slow Falling. Never saved.
 */
public class ClayTower extends Entity {
    private static final int CLAY = 0xD08A5C;
    public static final float WIDTH = 3.0F;
    public static final int RISE_TICKS = 10;
    /** How high above the top the merlons guard (the owner stands there). */
    private static final double GUARD_HEIGHT = 2.2;
    private static final EntityDataAccessor<Integer> HEIGHT = SynchedEntityData.defineId(ClayTower.class, EntityDataSerializers.INT);

    private @Nullable UUID owner;
    private double groundY;
    private int lifetime = 240;
    private float health = 40.0F;

    public ClayTower(EntityType<? extends ClayTower> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /**
     * Raises a tower whose top ends at {@code groundY + height}, centered on ({@code x}, {@code z}).
     * It starts fully underground.
     */
    public static ClayTower raise(ServerLevel level, @Nullable Player owner, double x, double groundY, double z, int height, int lifetime,
            float health) {
        ClayTower tower = new ClayTower(ModEntities.CLAY_TOWER.get(), level);
        tower.entityData.set(HEIGHT, height);
        tower.refreshDimensions();
        tower.owner = owner == null ? null : owner.getUUID();
        tower.groundY = groundY;
        tower.lifetime = lifetime;
        tower.health = health;
        tower.setPos(x, groundY - height, z);
        level.addFreshEntity(tower);
        level.playSound(null, x, groundY, z, SoundEvents.MUD_BRICKS_PLACE, SoundSource.PLAYERS, 1.5F, 0.6F);
        level.playSound(null, x, groundY, z, SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 1.0F, 0.6F);
        return tower;
    }

    public int towerHeight() {
        return entityData.get(HEIGHT);
    }

    /** The world y of the top the owner stands on, once risen. */
    public double topY() {
        return groundY + towerHeight();
    }

    public boolean isOwnedBy(Entity entity) {
        return owner != null && owner.equals(entity.getUUID());
    }

    public float health() {
        return health;
    }

    public boolean isRisen() {
        return tickCount >= RISE_TICKS;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (tickCount <= RISE_TICKS) {
            setPos(getX(), groundY - towerHeight() + towerHeight() * (double) tickCount / RISE_TICKS, getZ());
            pushOut(level);
            if (tickCount % 2 == 0) {
                dust(level, 12, groundY + 0.1);
                LegendaryEffects.shockRing(level, new Vec3(getX(), groundY, getZ()), 3.0, CLAY, 0);
            }
        }
        guard(level);
        if (tickCount >= lifetime) {
            collapse();
        }
    }

    /** Whoever (but the owner) is in the way while it rises is pushed out of the footprint. */
    private void pushOut(ServerLevel level) {
        AABB footprint = new AABB(getX() - WIDTH / 2.0, groundY, getZ() - WIDTH / 2.0, getX() + WIDTH / 2.0, topY() + 0.5, getZ() + WIDTH / 2.0);
        for (LivingEntity inside : level.getEntitiesOfClass(LivingEntity.class, footprint, e -> e.isAlive() && !isOwnedBy(e) && !e.isSpectator())) {
            Vec3 away = new Vec3(inside.getX() - getX(), 0.0, inside.getZ() - getZ());
            away = away.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
            inside.push(away.x * 0.6, 0.15, away.z * 0.6);
            inside.hurtMarked = true;
        }
    }

    /**
     * The merlons: a projectile (not the owner's) that crosses the top's edge into the space above
     * it, coming from outside and from below the merlons' height, breaks on them.
     */
    private void guard(ServerLevel level) {
        double top = getBoundingBox().maxY;
        AABB guarded = new AABB(getX() - WIDTH / 2.0 - 0.2, top, getZ() - WIDTH / 2.0 - 0.2,
                getX() + WIDTH / 2.0 + 0.2, top + GUARD_HEIGHT, getZ() + WIDTH / 2.0 + 0.2);
        for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, guarded.inflate(4.0),
                p -> p.isAlive() && (p.getOwner() == null || !isOwnedBy(p.getOwner())))) {
            Vec3 from = projectile.position();
            Vec3 to = from.add(projectile.getDeltaMovement());
            if (!guarded.contains(from) && from.y < top + 1.0 && (guarded.contains(to) || guarded.clip(from, to).isPresent())) {
                ParticleBurst.of(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.TERRACOTTA.defaultBlockState()), 8, 0.1, 0.1, 0.1, 0.1)
                        .at(from.x, from.y, from.z).send(level);
                level.playSound(null, from.x, from.y, from.z, SoundEvents.DECORATED_POT_BREAK, SoundSource.PLAYERS, 0.6F, 1.4F);
                projectile.discard();
            }
        }
    }

    /** Falls apart: dust and the sound of breaking clay; the owner floats down. */
    public void collapse() {
        if (isRemoved()) {
            return;
        }
        if (level() instanceof ServerLevel level) {
            dust(level, 60, groundY + towerHeight() / 2.0);
            LegendaryEffects.shockRing(level, new Vec3(getX(), groundY, getZ()), 4.0, CLAY, 0);
            level.playSound(null, getX(), topY(), getZ(), SoundEvents.DECORATED_POT_SHATTER, SoundSource.PLAYERS, 1.5F, 0.7F);
            level.playSound(null, getX(), groundY, getZ(), SoundEvents.PACKED_MUD_BREAK, SoundSource.PLAYERS, 1.5F, 0.6F);
            Player player = owner == null ? null : level.getPlayerByUUID(owner);
            int slowFall = ServerConfig.SPEC.isLoaded() ? ServerConfig.SHAPER_SLOW_FALL_TICKS.getAsInt() : 60;
            if (player != null && player.isAlive()) {
                TrimEffects.give(player, MobEffects.SLOW_FALLING, 1, slowFall);
            }
        }
        discard();
    }

    private void dust(ServerLevel level, int count, double y) {
        ParticleBurst.of(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.TERRACOTTA.defaultBlockState()), count,
                WIDTH / 2.5, towerHeight() / 4.0, WIDTH / 2.5, 0.1).at(getX(), y, getZ()).send(level);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (isRemoved() || source.getEntity() != null && isOwnedBy(source.getEntity())) {
            return false;
        }
        health -= damage;
        level.playSound(null, getX(), topY(), getZ(), SoundEvents.DECORATED_POT_BREAK, SoundSource.PLAYERS, 0.8F, 0.8F);
        ParticleBurst.of(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.TERRACOTTA.defaultBlockState()), 10, 0.5, 0.5, 0.5, 0.1)
                .at(getX(), groundY + towerHeight() / 2.0, getZ()).send(level);
        if (health <= 0.0F) {
            collapse();
        }
        return true;
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return true;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.fixed(WIDTH, towerHeight());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (HEIGHT.equals(accessor)) {
            refreshDimensions();
        }
    }

    /** Lit from its top, not from the (underground, while rising) bottom. */
    @Override
    public Vec3 getLightProbePosition(float partialTicks) {
        return getPosition(partialTicks).add(0.0, towerHeight() + 0.5, 0.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(HEIGHT, 4);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        // never saved (noSave)
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }
}
