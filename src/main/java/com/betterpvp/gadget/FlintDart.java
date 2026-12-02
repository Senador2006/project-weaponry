package com.betterpvp.gadget;

import org.jspecify.annotations.Nullable;

import com.betterpvp.combat.Backstab;
import com.betterpvp.combat.Bleeding;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.registry.ModEntities;
import com.betterpvp.registry.ModItems;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A thrown Dardo de Sílex (v1.1.0): an arrow in every way (flies, sticks in blocks and mobs, is
 * picked up again, creative throws can't be picked up), thrown by hand with
 * {@link FlintDartItem}. Hitting a target from behind ({@link Backstab}) makes it bleed.
 * <p>
 * Arrow damage is speed × base damage, so the base damage is set to {@code dartDamage / speed}:
 * a dart that hits at full speed deals {@code dartDamage}, a falling one less.
 */
public class FlintDart extends AbstractArrow {
    /** Launch speed: faster and flatter than a snowball (1.5), a bit under a full bow shot (3.0). */
    public static final float SPEED = 2.2F;

    public FlintDart(EntityType<? extends FlintDart> type, Level level) {
        super(type, level);
    }

    /** Thrown by {@code owner}, from its eyes. */
    public FlintDart(Level level, LivingEntity owner, ItemStack pickup) {
        super(ModEntities.FLINT_DART.get(), owner, level, pickup, null);
        double damage = ServerConfig.SPEC.isLoaded() ? ServerConfig.DART_DAMAGE.get() : 2.0;
        this.setBaseDamage(damage / SPEED);
    }

    @Override
    protected void doPostHurtEffects(LivingEntity target) {
        super.doPostHurtEffects(target);
        // The dart's position is where it came from (it hits before moving into the target).
        if (Backstab.isBehind(target, this)) {
            Bleeding.apply(target, getOwner());
            TrainingDummy.annotate(target, Component.translatable("betterpvp.flint_dart.backstab").withStyle(ChatFormatting.DARK_RED));
        }
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(ModItems.FLINT_DART.get());
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return SoundEvents.TRIDENT_HIT_GROUND;
    }

    /** Lighter than an arrow: slows down a bit faster in water. */
    @Override
    protected float getWaterInertia() {
        return 0.5F;
    }

    @Override
    public @Nullable ItemStack getWeaponItem() {
        return null; // thrown by hand: no bow enchantments
    }
}
