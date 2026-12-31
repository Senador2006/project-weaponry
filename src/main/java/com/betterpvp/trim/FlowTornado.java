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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Fluxo's tornado (v1.3.0): a column of wind of {@code flow.radius}, {@link #HEIGHT} tall,
 * standing where it was put. Enemies inside are pulled to its middle and lifted a little, and take
 * {@code flow.damage} every half second (bosses: the damage only); projectiles of others that come
 * in are thrown back out, like the Breeze does. Only particles; never saved.
 */
public class FlowTornado extends Entity {
    public static final double HEIGHT = 5.0;
    private static final int DAMAGE_EVERY = 10;
    private static final int WIND = 0xCFE8EE;
    private static final int PALE = 0xFFFFFF;
    /** How high (over its base) it lifts whoever is inside. */
    private static final double LIFT_TO = 1.5;

    private @Nullable UUID owner;
    private double radius = 3.0;
    private int lifetime = 120;
    private final Set<Integer> deflected = new HashSet<>();

    public FlowTornado(EntityType<? extends FlowTornado> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** A tornado standing at {@code at} (its base) for {@code lifetime} ticks. */
    public static FlowTornado spawn(ServerLevel level, @Nullable Player owner, Vec3 at, double radius, int lifetime) {
        FlowTornado tornado = new FlowTornado(ModEntities.FLOW_TORNADO.get(), level);
        tornado.owner = owner == null ? null : owner.getUUID();
        tornado.radius = radius;
        tornado.lifetime = lifetime;
        tornado.setPos(at);
        level.addFreshEntity(tornado);
        LegendaryEffects.shockRing(level, at, radius * 1.4, WIND, 0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.2F, 0.7F);
        return tornado;
    }

    public double radius() {
        return radius;
    }

    public boolean isOwnedBy(Entity entity) {
        return owner != null && owner.equals(entity.getUUID());
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        Player player = owner == null ? null : level.getPlayerByUUID(owner);
        if (tickCount > lifetime || player == null || !player.isAlive() || player.level() != level) {
            discard();
            return;
        }
        pull(level, player, tickCount % DAMAGE_EVERY == 0);
        deflect(level);
        if (tickCount % 2 == 0) {
            particles(level);
        }
        if (tickCount % 20 == 0) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.BREEZE_WHIRL, SoundSource.PLAYERS, 1.0F, 0.6F);
        }
    }

    /** The column the tornado fills. */
    public AABB area() {
        return new AABB(getX() - radius, getY() - 0.5, getZ() - radius, getX() + radius, getY() + HEIGHT, getZ() + radius);
    }

    private boolean inside(Vec3 at) {
        double dx = at.x - getX();
        double dz = at.z - getZ();
        return dx * dx + dz * dz <= radius * radius && at.y >= getY() - 0.5 && at.y <= getY() + HEIGHT;
    }

    /** Enemies inside: pulled to the middle and lifted (bosses only hurt). */
    public void pull(ServerLevel level, Player player, boolean damage) {
        double strength = ServerConfig.SPEC.isLoaded() ? ServerConfig.FLOW_PULL.get() : 0.12;
        float amount = (float) (ServerConfig.SPEC.isLoaded() ? ServerConfig.FLOW_DAMAGE.get() : 1.0);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area(),
                e -> TrimTargets.isEnemy(player, e) && inside(e.position()))) {
            Vec3 motion = target.getDeltaMovement();
            if (damage && amount > 0.0F) {
                target.hurtServer(level, player.damageSources().indirectMagic(this, player), amount);
                TrainingDummy.annotate(target, Component.translatable("betterpvp.trim.flow.hit").withStyle(ChatFormatting.WHITE));
            }
            if (TrimTargets.resistsControl(target)) {
                continue;
            }
            // the hit's knockback (away from the middle) is dropped: the wind pulls in
            Vec3 toCenter = new Vec3(getX() - target.getX(), 0.0, getZ() - target.getZ());
            double distance = toCenter.length();
            Vec3 pull = distance < 0.3 ? Vec3.ZERO : toCenter.scale(strength / distance);
            double y = target.getY() < getY() + LIFT_TO ? Math.max(motion.y, 0.15) : motion.y;
            target.setDeltaMovement(motion.x * 0.8 + pull.x, y, motion.z * 0.8 + pull.z);
            target.hurtMarked = true;
            target.resetFallDistance();
        }
    }

    /** Projectiles of others coming in: thrown back out, once each. */
    public void deflect(ServerLevel level) {
        for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, area().inflate(1.0),
                p -> p.isAlive() && !deflected.contains(p.getId()) && (p.getOwner() == null || !isOwnedBy(p.getOwner())))) {
            Vec3 next = projectile.position().add(projectile.getDeltaMovement());
            if (!inside(projectile.position()) && !inside(next)) {
                continue;
            }
            deflected.add(projectile.getId());
            Vec3 out = new Vec3(projectile.getX() - getX(), 0.0, projectile.getZ() - getZ());
            out = out.lengthSqr() < 1.0E-4 ? projectile.getDeltaMovement().reverse() : out.normalize();
            double speed = Math.max(0.6, projectile.getDeltaMovement().length());
            projectile.setDeltaMovement(out.x * speed, 0.3, out.z * speed);
            projectile.hurtMarked = true;
            level.playSound(null, projectile.getX(), projectile.getY(), projectile.getZ(), SoundEvents.BREEZE_DEFLECT, SoundSource.PLAYERS,
                    1.0F, 1.0F);
            TrimVisuals.hoop(level, projectile.position(), out, 0.8, WIND, 0);
        }
    }

    /** A funnel of wind: narrow at the base, as wide as the radius at the top, spinning faster below. */
    private void particles(ServerLevel level) {
        for (int layer = 0; layer < 8; layer++) {
            if ((tickCount / 2 + layer) % 2 != 0) {
                continue; // half of the layers each time
            }
            double share = layer / 7.0;
            Vec3 at = position().add(Math.sin(tickCount * 0.12 + share * 2.5) * 0.25 * share, 0.15 + HEIGHT * share, Math.cos(tickCount * 0.12 + share * 2.5) * 0.25 * share);
            TrimVisuals.wind(level, at, radius * (0.32 + 0.75 * share), layer % 3 == 1 ? PALE : WIND, 0.75 - 0.3 * share, 0);
        }
        if (tickCount % 8 == 0) {
            TrimVisuals.perimeter(level, position(), radius, WIND);
        }
        ParticleBurst.of(ParticleTypes.CLOUD, 2, 0.4, 0.05, 0.4, 0.03).at(getX(), getY() + 0.1, getZ()).send(level);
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
