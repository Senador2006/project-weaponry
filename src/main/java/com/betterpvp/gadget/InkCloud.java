package com.betterpvp.gadget;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.UUID;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.Stealth;
import com.betterpvp.combat.StealthData;
import com.betterpvp.combat.WeaponRules;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.registry.ModEntities;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.AbstractWindCharge;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The cloud a Bolsa de Tinta leaves (v1.1.0): squid ink of {@code inkRadius} for {@code inkTicks}
 * (half as big again underwater). Inside it everyone is blind (it fades about a second after
 * leaving), mobs lose a target that is inside and can't pick it again while it stays, and a player
 * with a dagger in hand vanishes at once (Stealth, once per cloud). A Bolsa de Tinta Brilhante or a
 * wind charge blows it away. Bosses ({@link Gadgets#isImmune}) see through it. An invisible entity
 * that only exists while the cloud does (never saved).
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public class InkCloud extends Entity {
    /** Blindness given every {@link #EFFECT_EVERY} ticks inside: it runs out ~1 s after leaving. */
    private static final int BLIND_TICKS = 25;
    private static final int EFFECT_EVERY = 5;
    /** How far around it mobs are told to forget a target that is inside. */
    private static final double FORGET_RANGE = 24.0;

    /** The clouds alive on the server (few at a time): for the mobs' targeting and what blows them away. */
    private static final Set<InkCloud> ACTIVE = new HashSet<>();

    private double radius = 3.5;
    private int lifetime = 120;
    private final Set<UUID> vanished = new HashSet<>();

    public InkCloud(EntityType<? extends InkCloud> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** Bursts a cloud at {@code at}. */
    public static InkCloud burst(ServerLevel level, Vec3 at) {
        return burst(level, at, ServerConfig.SPEC.isLoaded() ? ServerConfig.INK_RADIUS.get() : 3.5,
                ServerConfig.SPEC.isLoaded() ? ServerConfig.INK_TICKS.getAsInt() : 120);
    }

    /** Bursts a cloud of {@code radius} that lasts {@code ticks} at {@code at} (the Papel de Tinta's smaller one, v1.2.0). */
    public static InkCloud burst(ServerLevel level, Vec3 at, double radius, int ticks) {
        InkCloud cloud = new InkCloud(ModEntities.INK_CLOUD.get(), level);
        cloud.setPos(at);
        if (level.getFluidState(cloud.blockPosition()).is(FluidTags.WATER)) {
            radius *= ServerConfig.SPEC.isLoaded() ? ServerConfig.INK_WATER_MULTIPLIER.get() : 1.5;
        }
        cloud.radius = radius;
        cloud.lifetime = ticks;
        level.addFreshEntity(cloud);
        ACTIVE.add(cloud);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SQUID_SQUIRT, SoundSource.PLAYERS, 1.2F, 0.8F);
        cloud.particles(level, 60);
        return cloud;
    }

    public double radius() {
        return radius;
    }

    /** Whether {@code entity}'s middle is inside this cloud. */
    public boolean contains(Entity entity) {
        return entity.level() == level() && entity.getBoundingBox().getCenter().distanceToSqr(position()) <= radius * radius;
    }

    /** Whether {@code entity} is inside any ink cloud. */
    public static boolean isInsideAny(Entity entity) {
        for (Iterator<InkCloud> it = ACTIVE.iterator(); it.hasNext();) {
            InkCloud cloud = it.next();
            if (cloud.isRemoved()) {
                it.remove();
            } else if (cloud.contains(entity)) {
                return true;
            }
        }
        return false;
    }

    /** Blows away the clouds within {@code range} of {@code at} (their middle inside their own radius + range). */
    public static int dissipate(ServerLevel level, Vec3 at, double range) {
        int count = 0;
        for (Iterator<InkCloud> it = ACTIVE.iterator(); it.hasNext();) {
            InkCloud cloud = it.next();
            if (cloud.isRemoved()) {
                it.remove();
            } else if (cloud.level() == level && cloud.position().distanceTo(at) <= cloud.radius + range) {
                ParticleBurst.of(ParticleTypes.CLOUD, 0, 0.0, 0.0, 0.0, 0.25).at(cloud.getX(), cloud.getY(), cloud.getZ(), 0.0, 0.3, 0.0).send(level);
                cloud.discard();
                it.remove();
                count++;
            }
        }
        return count;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (tickCount >= lifetime) {
            discard();
            ACTIVE.remove(this);
            return;
        }
        if (tickCount % 4 == 0) {
            particles(level, (int) Math.round(radius * 5));
        }
        if (tickCount % EFFECT_EVERY == 0) {
            affect(level);
        }
    }

    private void affect(ServerLevel level) {
        AABB area = new AABB(position(), position()).inflate(radius);
        for (LivingEntity inside : level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive() && !e.isSpectator() && contains(e))) {
            if (Gadgets.isImmune(inside)) {
                continue;
            }
            inside.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLIND_TICKS, 0, false, false, true));
            if (inside instanceof ServerPlayer player) {
                daggerStealth(player);
            }
        }
        // Mobs (anywhere near) lose a target that is inside the cloud.
        for (Mob mob : level.getEntitiesOfClass(Mob.class, area.inflate(FORGET_RANGE),
                mob -> mob.getTarget() != null && contains(mob.getTarget()) && !Gadgets.isImmune(mob))) {
            mob.setTarget(null);
        }
    }

    /** A dagger in hand inside the cloud: vanish right away, once per cloud, unless Stealth is reloading. */
    private void daggerStealth(ServerPlayer player) {
        if (!ServerConfig.INK_DAGGER_STEALTH.getAsBoolean() || !WeaponRules.isDagger(player.getMainHandItem())
                || vanished.contains(player.getUUID())) {
            return;
        }
        StealthData data = Stealth.data(player);
        if (data.is(StealthData.Phase.IDLE) || data.is(StealthData.Phase.CHARGING)) {
            vanished.add(player.getUUID());
            Stealth.vanish(player, ServerConfig.STEALTH_MAX_TICKS.getAsInt());
            TrainingDummy.annotate(player, Component.translatable("betterpvp.ink.vanish").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** Ink puffs scattered through the sphere, in one packet. */
    private void particles(ServerLevel level, int count) {
        RandomSource random = level.getRandom();
        ParticleBurst puffs = ParticleBurst.of(ParticleTypes.SQUID_INK, 1, 0.1, 0.1, 0.1, 0.01);
        for (int i = 0; i < count; i++) {
            // uniform in the sphere: random direction, distance ~ cube root
            double u = random.nextDouble() * 2.0 - 1.0;
            double angle = random.nextDouble() * Math.PI * 2.0;
            double flat = Math.sqrt(1.0 - u * u);
            double distance = radius * Math.cbrt(random.nextDouble());
            puffs.at(getX() + flat * Math.cos(angle) * distance, getY() + u * distance * 0.7, getZ() + flat * Math.sin(angle) * distance);
        }
        puffs.send(level);
    }

    /** Mobs can't pick a target that is inside a cloud (bosses can). */
    @SubscribeEvent
    static void onChangeTarget(LivingChangeTargetEvent event) {
        LivingEntity target = event.getNewAboutToBeSetTarget();
        if (target != null && !target.level().isClientSide() && !ACTIVE.isEmpty() && !Gadgets.isImmune(event.getEntity())
                && isInsideAny(target)) {
            event.setCanceled(true);
        }
    }

    /** A wind charge blows the clouds it reaches away. */
    @SubscribeEvent
    static void onExplosion(ExplosionEvent.Detonate event) {
        if (!ACTIVE.isEmpty() && event.getLevel() instanceof ServerLevel level
                && event.getExplosion().getDirectSourceEntity() instanceof AbstractWindCharge) {
            dissipate(level, event.getExplosion().center(), event.getExplosion().radius());
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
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
