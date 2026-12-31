package com.betterpvp.trim;

import java.util.HashSet;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.registry.ModEntities;
import com.betterpvp.registry.ModParticles;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Costa's wave (v1.3.0): an invisible box, {@link #WIDTH} wide × {@link #HEIGHT} tall ×
 * {@link #DEPTH} deep, that rolls along the ground ({@code coast.speed} blocks a tick, up to
 * {@code coast.range}), climbs a one-block step, stops at a wall, goes through entities and hits
 * each enemy once. Only particles; places nothing and is never saved.
 */
public class CoastWave extends Entity {
    public static final double WIDTH = 5.0;
    public static final double HEIGHT = 3.0;
    public static final double DEPTH = 2.0;

    private @Nullable Player owner;
    private Vec3 direction = new Vec3(0.0, 0.0, 1.0);
    private double traveled;
    private double range = 12.0;
    private double speed = 0.8;
    private final Set<Integer> hit = new HashSet<>();

    public CoastWave(EntityType<? extends CoastWave> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** Starts a wave at {@code at} (its bottom middle) rolling along {@code direction} (flattened). */
    public static CoastWave launch(ServerLevel level, @Nullable Player owner, Vec3 at, Vec3 direction) {
        return launch(level, owner, at, direction, ServerConfig.SPEC.isLoaded() ? ServerConfig.COAST_RANGE.get() : 12.0);
    }

    /** A wave that travels {@code range} blocks (the GameTests use a short one). */
    public static CoastWave launch(ServerLevel level, @Nullable Player owner, Vec3 at, Vec3 direction, double range) {
        CoastWave wave = new CoastWave(ModEntities.COAST_WAVE.get(), level);
        Vec3 flat = new Vec3(direction.x, 0.0, direction.z);
        wave.direction = flat.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
        wave.owner = owner;
        wave.range = range;
        wave.speed = ServerConfig.SPEC.isLoaded() ? ServerConfig.COAST_SPEED.get() : 0.8;
        wave.setPos(at);
        level.addFreshEntity(wave);
        wave.hitInside(level, 0.0);
        wave.particles(level);
        return wave;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (traveled >= range || tickCount > 200) {
            crash(level);
            return;
        }
        double step = Math.min(speed, range - traveled);
        Vec3 next = position().add(direction.scale(step));
        // follow the ground: climb one block, drop one block, stop at a wall
        if (blocked(level, next)) {
            Vec3 up = next.add(0.0, 1.0, 0.0);
            if (blocked(level, up) || blocked(level, up.add(0.0, 1.0, 0.0))) {
                crash(level);
                return;
            }
            next = up;
        } else if (!blocked(level, next.add(0.0, -1.0, 0.0)) && !blocked(level, next.add(0.0, -2.0, 0.0))) {
            next = next.add(0.0, -1.0, 0.0);
        }
        setPos(next);
        traveled += step;
        hitInside(level, step);
        particles(level);
        if (tickCount % 5 == 0) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.BOAT_PADDLE_WATER, SoundSource.PLAYERS, 1.0F, 0.6F);
        }
    }

    /** Whether the block at the feet of {@code at} has something to collide with. */
    private static boolean blocked(ServerLevel level, Vec3 at) {
        BlockPos pos = BlockPos.containing(at.x, at.y + 0.1, at.z);
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /** Hits every enemy inside the box, and in the {@code step} it just swept. */
    private void hitInside(ServerLevel level, double step) {
        Vec3 side = new Vec3(-direction.z, 0.0, direction.x);
        double reach = WIDTH / 2.0 + DEPTH + step + 1.0;
        AABB area = new AABB(getX() - reach, getY() - 1.0, getZ() - reach, getX() + reach, getY() + HEIGHT + 1.0, getZ() + reach);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, e -> !hit.contains(e.getId()))) {
            if (owner != null ? !TrimTargets.isEnemy(owner, target) : !target.isAlive()) {
                continue;
            }
            Vec3 offset = target.position().subtract(position());
            double forward = offset.dot(direction);
            double sideways = Math.abs(offset.dot(side));
            double halfWidth = target.getBbWidth() / 2.0;
            boolean inside = forward <= DEPTH / 2.0 + halfWidth
                    && forward >= -DEPTH / 2.0 - step - halfWidth
                    && sideways <= WIDTH / 2.0 + halfWidth
                    && target.getBoundingBox().maxY > getY()
                    && target.getBoundingBox().minY < getY() + HEIGHT;
            if (inside) {
                hit.add(target.getId());
                strike(target);
            }
        }
    }

    private void strike(LivingEntity target) {
        double push = ServerConfig.SPEC.isLoaded() ? ServerConfig.COAST_PUSH.get() : 0.6;
        target.push(direction.x * push, 0.2 * Math.min(1.0, push), direction.z * push);
        target.hurtMarked = true;
        target.clearFire();
        if (TrimTargets.resistsControl(target)) {
            TrimTargets.annotateImmune(target);
            return;
        }
        int slownessLevel = ServerConfig.SPEC.isLoaded() ? ServerConfig.COAST_SLOWNESS_LEVEL.getAsInt() : 3;
        int ticks = ServerConfig.SPEC.isLoaded() ? ServerConfig.COAST_SLOWNESS_TICKS.getAsInt() : 100;
        CoastAbility.stagedSlowness(target, slownessLevel, ticks);
        TrainingDummy.annotate(target, Component.translatable("betterpvp.trim.coast.hit",
                Component.translatable("enchantment.level." + slownessLevel)).withStyle(ChatFormatting.AQUA));
    }

    /** The wall of water rolling on, with drops off its crest and foam at its foot. */
    private void particles(ServerLevel level) {
        if (tickCount % 4 == 0) { // each front rolls on by itself for that long
            TrimVisuals.wave(level, position(), direction, WIDTH + 0.6, speed);
        }
        Vec3 side = new Vec3(-direction.z, 0.0, direction.x);
        ParticleBurst drops = ParticleBurst.of(ModParticles.TRIM_WATER.get(), 0, 0.0, 0.0, 0.0, 1.0);
        ParticleBurst foam = ParticleBurst.of(ParticleTypes.SPLASH, 1, 0.1, 0.05, 0.1, 0.05);
        for (int i = 0; i < 9; i++) {
            double s = (random.nextDouble() - 0.5) * WIDTH;
            double top = HEIGHT * (1.0 - 0.25 * Math.pow(Math.abs(s) / (WIDTH / 2.0), 2.0));
            drops.at(getX() + side.x * s + direction.x * 0.5, getY() + top, getZ() + side.z * s + direction.z * 0.5,
                    direction.x * (0.2 + random.nextDouble() * 0.3), 0.08 + random.nextDouble() * 0.15, direction.z * (0.2 + random.nextDouble() * 0.3));
            foam.at(getX() + side.x * s, getY() + 0.1, getZ() + side.z * s);
        }
        drops.send(level);
        foam.send(level);
    }

    /** The wave breaks: one big splash, and it's gone. */
    private void crash(ServerLevel level) {
        LegendaryEffects.shockRing(level, position(), WIDTH * 0.7, 0x6CC7F2, 0);
        ParticleBurst.of(ModParticles.TRIM_WATER.get(), 45, WIDTH / 4.0, 0.4, WIDTH / 4.0, 0.2).at(getX(), getY() + 0.8, getZ()).send(level);
        ParticleBurst.of(ParticleTypes.SPLASH, 40, WIDTH / 3.0, HEIGHT / 3.0, WIDTH / 3.0, 0.2).at(getX(), getY() + 1.0, getZ()).send(level);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1.0F, 0.8F);
        discard();
    }

    public Vec3 direction() {
        return direction;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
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
