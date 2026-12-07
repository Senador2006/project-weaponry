package com.betterpvp.throwing;

import java.util.HashSet;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.registry.ModDataComponents;
import com.betterpvp.registry.ModEntities;
import com.betterpvp.registry.ModItems;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A thrown kunai or shuriken (v1.2.0, Etapas B–F): {@code betterpvp:thrown_kunai} and
 * {@code betterpvp:thrown_shuriken}.
 *
 * <ul>
 * <li><b>Doesn't stick</b>: without a paper it damages the first creature it hits, passes through
 * and lands on the next block, or drops after {@code throwDropBlocks} with no block in the way.</li>
 * <li><b>With a paper</b> it stops at the first creature or block, and the paper goes off there.</li>
 * <li><b>On the ground</b> anyone can pick it up: a charge back to the kunai/shuriken in hand, then
 * one in the inventory, and only if none has room a new item at 1. Gone after
 * {@code throwDespawnTicks}; lava and the void take the charge with them.</li>
 * <li><b>Aumentar copies</b> carry no paper and vanish where they land; the throw's {@link Volley}
 * caps how many of them hit the same target.</li>
 * <li>A creative throw leaves nothing to pick up.</li>
 * </ul>
 */
public class ThrownBlade extends ThrowableItemProjectile {
    private static final EntityDataAccessor<Boolean> DATA_GROUNDED = SynchedEntityData.defineId(ThrownBlade.class, EntityDataSerializers.BOOLEAN);
    /** Entity event: a little burst of the item's particles (a copy vanishing). */
    private static final byte BURST = 3;
    /** A throw that never lands (shot straight up into nothing) gives up after this. */
    private static final int MAX_FLIGHT = 400;

    private ThrowingWeaponItem.Kind kind;
    private @Nullable ThrowPaper paper;
    private @Nullable Volley volley;
    private boolean copy;
    private boolean creative;
    private boolean dropping;
    /** Already damaged someone: it flies on but doesn't hurt anyone else. */
    private boolean spent;
    private int groundTicks;
    private @Nullable Vec3 start;
    private final Set<Integer> passed = new HashSet<>();

    public ThrownBlade(EntityType<? extends ThrownBlade> type, Level level) {
        super(type, level);
        this.kind = type == ModEntities.THROWN_SHURIKEN.get() ? ThrowingWeaponItem.Kind.SHURIKEN : ThrowingWeaponItem.Kind.KUNAI;
    }

    public ThrownBlade(Level level, LivingEntity owner, ThrowingWeaponItem.Kind kind, @Nullable ThrowPaper paper, @Nullable Volley volley,
                       boolean copy, boolean creative) {
        super(kind == ThrowingWeaponItem.Kind.SHURIKEN ? ModEntities.THROWN_SHURIKEN.get() : ModEntities.THROWN_KUNAI.get(), owner, level,
                new ItemStack(kind == ThrowingWeaponItem.Kind.SHURIKEN ? ModItems.SHURIKEN.get() : ModItems.KUNAI.get()));
        this.kind = kind;
        this.paper = copy ? null : paper;
        this.volley = volley;
        this.copy = copy;
        this.creative = creative;
    }

    @Override
    protected Item getDefaultItem() {
        return kind == ThrowingWeaponItem.Kind.SHURIKEN ? ModItems.SHURIKEN.get() : ModItems.KUNAI.get();
    }

    public ThrowingWeaponItem.Kind kind() {
        return kind;
    }

    public boolean isCopy() {
        return copy;
    }

    public @Nullable ThrowPaper paper() {
        return paper;
    }

    public boolean isGrounded() {
        return entityData.get(DATA_GROUNDED);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_GROUNDED, false);
    }

    @Override
    protected double getDefaultGravity() {
        return dropping ? 0.05 : kind.gravity;
    }

    // ------------------------------------------------------------------ flight

    @Override
    public void tick() {
        if (isGrounded()) {
            groundTick();
            return;
        }
        if (start == null) {
            start = position(); // where it really starts flying (set after the constructor, by shoot/setPos)
        }
        super.tick();
        if (level().isClientSide() || !isAlive()) {
            return;
        }
        if (isInLava()) {
            lost();
            return;
        }
        if (!dropping && start != null && position().distanceToSqr(start) > dropDistance() * dropDistance()) {
            // nothing to land on: it drops straight down
            dropping = true;
            Vec3 movement = getDeltaMovement();
            setDeltaMovement(movement.x * 0.1, Math.min(movement.y, 0.0), movement.z * 0.1);
        }
        if (tickCount > MAX_FLIGHT) {
            land(position());
        }
    }

    private static double dropDistance() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.THROW_DROP_BLOCKS.get() : 12.0;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return !dropping && !spent && !passed.contains(entity.getId()) && super.canHitEntity(entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        Entity target = result.getEntity();
        passed.add(target.getId());
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (volley != null && !volley.canHit(target)) {
            return; // this throw already hit it enough: passes by
        }
        Entity owner = getOwner();
        DamageSource source = damageSources().thrown(this, owner != null ? owner : this);
        if (volley != null && volley.hitsOn(target) > 0 && target instanceof LivingEntity living) {
            living.invulnerableTime = 0; // another blade of the same throw: lands too (up to the cap)
        }
        if (target.hurtServer(level, source, kind.damage())) {
            spent = true;
            int count = volley != null ? volley.count(target) : 1;
            Component name = kind.displayName();
            TrainingDummy.annotate(target, (count > 1 ? Component.translatable("betterpvp.throwing.hits", name, count) : name.copy())
                    .withStyle(ChatFormatting.GRAY));
        }
        if (paper != null) {
            PaperEffects.apply(level, this, paper.kind(), result.getLocation(), target);
            paper = null;
            land(result.getLocation());
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (paper != null) {
            PaperEffects.apply(level, this, paper.kind(), result.getLocation(), null);
            paper = null;
        }
        // just off the face it hit, so it lies on the block, not inside it
        Vec3 at = result.getLocation().add(new Vec3(result.getDirection().getStepX(), result.getDirection().getStepY(), result.getDirection().getStepZ()).scale(0.05));
        land(at);
    }

    /** Stops here: a copy or a creative throw vanishes, the real one lies on the ground. */
    private void land(Vec3 at) {
        if (copy || creative) {
            level().broadcastEntityEvent(this, BURST);
            discard();
            return;
        }
        setPos(at);
        setDeltaMovement(Vec3.ZERO);
        entityData.set(DATA_GROUNDED, true);
        groundTicks = 0;
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 0.5F,
                kind == ThrowingWeaponItem.Kind.SHURIKEN ? 1.8F : 1.4F);
    }

    // ------------------------------------------------------------------ on the ground

    private void groundTick() {
        baseTick();
        if (level().isClientSide()) {
            return;
        }
        // lies still; falls if the block under it goes away
        Vec3 movement = getDeltaMovement();
        setDeltaMovement(movement.x * 0.5, movement.y - 0.04, movement.z * 0.5);
        move(MoverType.SELF, getDeltaMovement());
        if (onGround()) {
            setDeltaMovement(Vec3.ZERO);
        }
        if (isInLava()) {
            lost();
            return;
        }
        int despawn = ServerConfig.SPEC.isLoaded() ? ServerConfig.THROW_DESPAWN_TICKS.getAsInt() : 1200;
        if (++groundTicks >= despawn) {
            discard();
        }
    }

    /** Lava: the charge is gone with it. */
    private void lost() {
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_BURN, SoundSource.NEUTRAL, 0.4F, 2.0F);
        discard();
    }

    @Override
    public void playerTouch(Player player) {
        if (level().isClientSide() || !isGrounded() || copy || creative || !isAlive()) {
            return;
        }
        if (giveCharge(player, kind)) {
            player.take(this, 1);
            discard();
        }
    }

    /**
     * A charge back: to the matching weapon in the main hand, the off hand, then the inventory; a new
     * item at 1 charge only when none has room. False when that doesn't fit either.
     */
    public static boolean giveCharge(Player player, ThrowingWeaponItem.Kind kind) {
        for (InteractionHand hand : InteractionHand.values()) {
            if (refill(player.getItemInHand(hand), kind)) {
                return true;
            }
        }
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (refill(inventory.getItem(i), kind)) {
                return true;
            }
        }
        ThrowingWeaponItem item = (ThrowingWeaponItem) (kind == ThrowingWeaponItem.Kind.SHURIKEN ? ModItems.SHURIKEN.get() : ModItems.KUNAI.get());
        return player.getInventory().add(ThrowingWeaponItem.withCharges(item, 1));
    }

    private static boolean refill(ItemStack stack, ThrowingWeaponItem.Kind kind) {
        if (!(stack.getItem() instanceof ThrowingWeaponItem weapon) || weapon.kind() != kind) {
            return false;
        }
        Charges charges = ThrowingWeaponItem.charges(stack);
        if (charges.isFull()) {
            return false;
        }
        stack.set(ModDataComponents.CHARGES.get(), charges.refill());
        return true;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == BURST && !getItem().isEmpty()) {
            var particle = new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(getItem()));
            for (int i = 0; i < 5; i++) {
                level().addParticle(particle, getX(), getY(), getZ(), 0.0, 0.05, 0.0);
            }
        } else {
            super.handleEntityEvent(id);
        }
    }

    // ------------------------------------------------------------------ saving (only the real one on the ground matters)

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Grounded", isGrounded());
        output.putBoolean("Copy", copy);
        output.putBoolean("Creative", creative);
        output.putBoolean("Dropping", dropping);
        output.putInt("GroundTicks", groundTicks);
        output.storeNullable("Paper", ThrowPaper.CODEC, paper);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        entityData.set(DATA_GROUNDED, input.getBooleanOr("Grounded", false));
        copy = input.getBooleanOr("Copy", false);
        creative = input.getBooleanOr("Creative", false);
        dropping = input.getBooleanOr("Dropping", false);
        groundTicks = input.getIntOr("GroundTicks", 0);
        paper = input.read("Paper", ThrowPaper.CODEC).orElse(null);
        spent = true; // a reloaded blade in the air doesn't hurt anyone
        start = null;
    }
}
