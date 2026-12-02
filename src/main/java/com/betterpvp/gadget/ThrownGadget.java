package com.betterpvp.gadget;

import com.betterpvp.registry.ModEntities;
import com.betterpvp.registry.ModItems;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Every thrown effect gadget (v1.1.0): one entity type, {@code betterpvp:thrown_gadget}, that flies
 * like a snowball and is drawn as its item. What happens on impact comes from the item
 * ({@link ThrowableGadgetItem}), so a new throwable is just a new item.
 */
public class ThrownGadget extends ThrowableItemProjectile {
    /** Entity event: burst into the item's particles (like the snowball's). */
    private static final byte BURST = 3;

    public ThrownGadget(EntityType<? extends ThrownGadget> type, Level level) {
        super(type, level);
    }

    public ThrownGadget(Level level, LivingEntity owner, ItemStack stack) {
        super(ModEntities.THROWN_GADGET.get(), owner, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.WEB_BALL.get();
    }

    private ThrowableGadgetItem gadget() {
        return getItem().getItem() instanceof ThrowableGadgetItem gadget ? gadget : null;
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        ThrowableGadgetItem gadget = gadget();
        if (gadget != null && level() instanceof ServerLevel level) {
            gadget.onHitEntity(this, level, result);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        ThrowableGadgetItem gadget = gadget();
        if (gadget != null && level() instanceof ServerLevel level) {
            gadget.onHitBlock(this, level, result);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide()) {
            level().broadcastEntityEvent(this, BURST);
            discard();
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == BURST && !getItem().isEmpty()) {
            var particle = new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(getItem()));
            for (int i = 0; i < 8; i++) {
                level().addParticle(particle, getX(), getY(), getZ(), 0.0, 0.0, 0.0);
            }
        } else {
            super.handleEntityEvent(id);
        }
    }
}
