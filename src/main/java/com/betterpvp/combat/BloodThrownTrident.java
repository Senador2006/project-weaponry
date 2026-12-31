package com.betterpvp.combat;

import com.betterpvp.registry.ModEntities;
import com.betterpvp.registry.ModItems;
import com.betterpvp.registry.ModParticles;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The thrown Tridente de Sangue (v0.4.0). A vanilla {@link ThrownTrident} in every way (Loyalty,
 * Channeling, Impaling, Pull, pickup) with its own entity type, so the client draws the blood
 * trident's model instead of the vanilla one. Its extra damage and the combo live in
 * {@link BloodTrident}.
 */
public class BloodThrownTrident extends ThrownTrident {
    /** Server: it hit an entity (then landing on a block afterwards isn't a missed throw). */
    private boolean landedHit;

    public BloodThrownTrident(EntityType<? extends BloodThrownTrident> type, Level level) {
        super(type, level);
    }

    /** Thrown by {@code owner} (what the vanilla owner constructor does, with this entity type). */
    public BloodThrownTrident(Level level, LivingEntity owner, ItemStack stack) {
        this(ModEntities.BLOOD_TRIDENT.get(), level, owner.getX(), owner.getEyeY() - 0.1F, owner.getZ(), stack);
        this.setOwner(owner);
    }

    /** Shot by a dispenser (no owner). */
    public BloodThrownTrident(Level level, double x, double y, double z, ItemStack stack) {
        this(ModEntities.BLOOD_TRIDENT.get(), level, x, y, z, stack);
    }

    private BloodThrownTrident(EntityType<? extends BloodThrownTrident> type, Level level, double x, double y, double z, ItemStack stack) {
        super(type, level);
        this.setPickupItemStack(stack.copy());
        this.applyComponentsFromItemStack(stack);
        this.setPos(x, y, z);
        this.entityData.set(ID_LOYALTY, this.getLoyaltyFromItem(stack));
        this.entityData.set(ID_FOIL, stack.hasFoil());
    }

    public boolean landedHit() {
        return landedHit;
    }

    /** It drips while it flies. */
    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() && !this.isInGround() && this.getDeltaMovement().lengthSqr() > 0.05) {
            Vec3 way = this.getDeltaMovement();
            for (int i = 0; i < 2; i++) {
                double back = this.random.nextDouble();
                this.level().addParticle(ModParticles.BLOOD.get(), this.getX() - way.x * back, this.getY() - way.y * back,
                        this.getZ() - way.z * back, way.x * 0.08, way.y * 0.08, way.z * 0.08);
            }
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hitResult) {
        landedHit = true;
        super.onHitEntity(hitResult);
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(ModItems.BLOOD_TRIDENT.get());
    }
}
