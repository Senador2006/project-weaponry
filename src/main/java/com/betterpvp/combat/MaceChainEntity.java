package com.betterpvp.combat;

import com.betterpvp.registry.ModEnchantments;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.registry.ModAttachments;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The mace while it flies on its chain. Flies straight out; on hitting a block or an entity it
 * sends out a shockwave that pushes everything nearby (the thrower too), then flies back to the
 * thrower's hand. Server-driven: clients only interpolate its position and draw the chain.
 */
public class MaceChainEntity extends Projectile {
    private static final EntityDataAccessor<net.minecraft.world.item.ItemStack> DATA_ITEM =
            SynchedEntityData.defineId(MaceChainEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Boolean> DATA_RETURNING =
            SynchedEntityData.defineId(MaceChainEntity.class, EntityDataSerializers.BOOLEAN);

    /** Returns faster than it flies out. */
    private static final double RETURN_SPEED_FACTOR = 1.4;
    /** Safety limit: a throw never lasts longer than this. */
    private static final int MAX_LIFETIME_TICKS = 200;
    /** Upward share of the shockwave push, so things get launched rather than slid. */
    private static final double PUSH_UPWARD = 0.35;
    /** Particles in the impact ring. */
    private static final int RING_POINTS = 40;

    private static final double CHAIN_PER_LEVEL = 3.0;

    private double maxDistance = 8.0;
    private double speed = 1.6;
    private int lifetime;

    public MaceChainEntity(EntityType<? extends MaceChainEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    // ------------------------------------------------------------------ setup

    public void launch(ServerPlayer owner, ItemStack mace) {
        setOwner(owner);
        entityData.set(DATA_ITEM, mace.copyWithCount(1));
        // Chain enchantment: +3 blocks per level.
        maxDistance = ServerConfig.MACE_CHAIN_LENGTH.get() + CHAIN_PER_LEVEL * ModEnchantments.level(owner.level(), ModEnchantments.CHAIN, mace);
        speed = ServerConfig.MACE_CHAIN_SPEED.get();
        Vec3 look = owner.getViewVector(1.0F);
        setPos(owner.getEyePosition().add(0.0, -0.3, 0.0).add(look.scale(0.5)));
        setDeltaMovement(look.scale(speed));
        updateFacing();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_ITEM, ItemStack.EMPTY);
        builder.define(DATA_RETURNING, false);
    }

    public ItemStack getItem() {
        return entityData.get(DATA_ITEM);
    }

    public boolean isReturning() {
        return entityData.get(DATA_RETURNING);
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            return; // position comes from the server; the renderer interpolates
        }
        lifetime++;
        if (!(getOwner() instanceof ServerPlayer owner) || !owner.isAlive() || owner.level() != level()
                || !WeaponRules.isMace(owner.getMainHandItem()) || lifetime > MAX_LIFETIME_TICKS
                || distanceToSqr(owner) > (maxDistance + 16.0) * (maxDistance + 16.0)) {
            finish();
            return;
        }
        if (isReturning()) {
            tickReturn(owner);
        } else {
            tickOut(owner);
        }
    }

    private void tickOut(ServerPlayer owner) {
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS) {
            setPos(hit.getLocation());
            onHit(hit);
            startReturning();
            return;
        }
        setPos(position().add(getDeltaMovement()));
        if (position().distanceTo(owner.getEyePosition()) >= maxDistance) {
            startReturning(); // end of the chain: comes back without an impact
        }
    }

    private void tickReturn(ServerPlayer owner) {
        Vec3 hand = owner.getEyePosition().add(0.0, -0.4, 0.0);
        Vec3 toHand = hand.subtract(position());
        double distance = toHand.length();
        double returnSpeed = speed * RETURN_SPEED_FACTOR;
        if (distance <= returnSpeed) {
            finish();
            return;
        }
        Vec3 velocity = toHand.scale(returnSpeed / distance);
        setDeltaMovement(velocity);
        setPos(position().add(velocity));
        updateFacing();
    }

    private void startReturning() {
        entityData.set(DATA_RETURNING, true);
    }

    /** Ends the throw: the mace is back in the hand and the cooldown starts. */
    private void finish() {
        if (getOwner() instanceof ServerPlayer owner) {
            CombatState state = owner.getData(ModAttachments.COMBAT);
            if (state.maceChainId == getId()) {
                state.maceChainId = -1;
                owner.setData(ModAttachments.MACE_THROWN, Boolean.FALSE);
                ItemStack held = owner.getMainHandItem();
                if (WeaponRules.isMace(held)) {
                    owner.getCooldowns().addCooldown(held, ServerConfig.MACE_COOLDOWN.getAsInt());
                }
            }
        }
        discard();
    }

    private void updateFacing() {
        Vec3 v = getDeltaMovement();
        if (v.lengthSqr() > 1.0E-6) {
            setYRot((float) (Math.atan2(v.x, v.z) * (180.0 / Math.PI)));
            setXRot((float) (Math.atan2(v.y, v.horizontalDistance()) * (180.0 / Math.PI)));
        }
    }

    // ------------------------------------------------------------------ hits

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && !ownedBy(entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (!(level() instanceof ServerLevel level) || !(getOwner() instanceof ServerPlayer owner)) {
            return;
        }
        Entity target = result.getEntity();
        if (target instanceof LivingEntity living && com.betterpvp.finisher.FinisherManager.tryMaceChainFinisher(owner, living)) {
            finish(); // the cutscene shows its own mace; this one is back in the hand
            return;
        }
        ItemStack mace = owner.getMainHandItem();
        // Base mace damage, without the fall-distance smash bonus.
        float base = (float) owner.getAttributeValue(Attributes.ATTACK_DAMAGE);
        DamageSource source = owner.damageSources().playerAttack(owner);
        float damage = EnchantmentHelper.modifyDamage(level, mace, target, source, base);
        if (target.hurtServer(level, source, damage)) {
            if (target instanceof LivingEntity living) {
                owner.setLastHurtMob(living);
            }
            EnchantmentHelper.doPostAttackEffects(level, target, source);
            mace.hurtAndBreak(1, owner, EquipmentSlot.MAINHAND);
        }
        impact(level, owner, result.getLocation(), null);
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (level() instanceof ServerLevel level && getOwner() instanceof ServerPlayer owner) {
            impact(level, owner, result.getLocation(), level.getBlockState(result.getBlockPos()));
        }
    }

    /** Shockwave: pushes every living entity and dropped item around {@code center} away from it. */
    private void impact(ServerLevel level, ServerPlayer owner, Vec3 center, @Nullable BlockState hitBlock) {
        shockwave(level, this, owner, center, hitBlock, windBurstLevel(level));
    }

    /**
     * The chain's shockwave at {@code center} (also used by the Quick Swap "Meteoro"). Returns
     * whether it pushed {@code owner}.
     */
    public static boolean shockwave(ServerLevel level, @Nullable Entity except, ServerPlayer owner, Vec3 center,
                                    @Nullable BlockState hitBlock, int windBurst) {
        double radius = ServerConfig.MACE_IMPACT_RADIUS.get();
        double strength = ServerConfig.MACE_IMPACT_STRENGTH.get() * (1.0 + windBurst * ServerConfig.MACE_WIND_BURST_BONUS.get());
        boolean pushedOwner = false;

        AABB area = new AABB(center, center).inflate(radius);
        for (Entity entity : level.getEntities(except, area, e -> (e instanceof LivingEntity || e instanceof ItemEntity) && !e.isSpectator())) {
            Vec3 offset = entity.getBoundingBox().getCenter().subtract(center);
            double distance = offset.length();
            if (distance > radius) {
                continue;
            }
            Vec3 direction = distance < 1.0E-3 ? new Vec3(0.0, 1.0, 0.0) : offset.scale(1.0 / distance);
            double power = strength * (1.0 - 0.5 * distance / radius); // full at the center, half at the edge
            entity.setDeltaMovement(entity.getDeltaMovement().add(direction.scale(power)).add(0.0, PUSH_UPWARD * power, 0.0));
            entity.hurtMarked = true; // sync the new velocity (players included)
            if (entity == owner) {
                // Mace-jumping off your own impact: no fall damage from the launch, like a wind charge.
                owner.setIgnoreFallDamageFromCurrentImpulse(true, owner.position());
                pushedOwner = true;
            }
        }
        spawnShockwaveRing(level, center, radius, hitBlock);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 0.7F, 1.0F);
        return pushedOwner;
    }

    /**
     * A flat ring of particles that expands outward from the impact, about as wide as the
     * shockwave. Sent with count 0 so each particle gets its own outward velocity.
     */
    private static void spawnShockwaveRing(ServerLevel level, Vec3 center, double radius, @Nullable BlockState hitBlock) {
        // Cloud particles drift roughly 25x their starting speed before stopping.
        double speed = radius / 25.0;
        BlockParticleOption debris = hitBlock != null && !hitBlock.isAir()
                ? new BlockParticleOption(ParticleTypes.BLOCK, hitBlock) : null;
        double y = center.y + 0.1;
        // Two packets for the whole ring (cloud + debris) instead of one per particle.
        com.betterpvp.util.ParticleBurst clouds = com.betterpvp.util.ParticleBurst.of(ParticleTypes.CLOUD, 0, 0.0, 0.0, 0.0, speed);
        com.betterpvp.util.ParticleBurst rubble = debris != null
                ? com.betterpvp.util.ParticleBurst.of(debris, 0, 0.0, 0.0, 0.0, speed * 2.0) : null;
        for (int i = 0; i < RING_POINTS; i++) {
            double angle = i * (Math.PI * 2.0 / RING_POINTS);
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);
            double x = center.x + dx * 0.3;
            double z = center.z + dz * 0.3;
            clouds.at(x, y, z, dx, 0.0, dz);
            if (rubble != null && (i & 1) == 0) {
                rubble.at(x, y, z, dx, 0.4, dz);
            }
        }
        clouds.send(level);
        if (rubble != null) {
            rubble.send(level);
        }
    }

    private int windBurstLevel(ServerLevel level) {
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(Enchantments.WIND_BURST)
                .map(windBurst -> EnchantmentHelper.getItemEnchantmentLevel(windBurst, getItem()))
                .orElse(0);
    }

    // ------------------------------------------------------------------ misc

    @Override
    public boolean isPickable() {
        return false; // can't be hit or blocked by players
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128.0 * 128.0;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        // never saved (noSave)
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }
}
