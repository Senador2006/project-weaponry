package com.betterpvp.gadget;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.betterpvp.config.ServerConfig;
import com.betterpvp.registry.ModEntities;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The web a Novelo de Teia leaves on the ground (v1.1.0): lies flat for {@code webGroundTicks} and
 * Entangles the first one who steps on it, then it's gone. Not a block: it can't be picked up and
 * breaks nothing; a hit (a sword, an arrow) tears it. Never saved.
 */
public class WebSnare extends Entity implements ItemSupplier {
    /** A moment before it can catch anyone, so it doesn't grab whoever stands where it lands at once. */
    private static final int ARMING_TICKS = 10;
    /** What the renderer draws. Made on first use, never while the mod loads (item stacks can't exist yet then). */
    private static ItemStack look;

    private int lifetime = 100;
    private @Nullable UUID owner;

    public WebSnare(EntityType<? extends WebSnare> type, Level level) {
        super(type, level);
    }

    public WebSnare(ServerLevel level, Vec3 at, @Nullable Entity owner) {
        this(ModEntities.WEB_SNARE.get(), level);
        setPos(at.x, at.y, at.z);
        setYRot(level.getRandom().nextFloat() * 360.0F);
        this.lifetime = ServerConfig.SPEC.isLoaded() ? ServerConfig.WEB_GROUND_TICKS.getAsInt() : 100;
        this.owner = owner != null ? owner.getUUID() : null;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (tickCount >= lifetime) {
            discard();
            return;
        }
        if (tickCount % 20 == 0) {
            ParticleBurst.of(Entangle.WEB, 2, 0.3, 0.02, 0.3, 0.0).at(getX(), getY() + 0.05, getZ()).send(level);
        }
        if (tickCount < ARMING_TICKS) {
            return;
        }
        List<LivingEntity> caught = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox(),
                e -> e.isAlive() && !e.isSpectator() && !Gadgets.isImmune(e));
        if (!caught.isEmpty()) {
            Entity cause = owner != null ? level.getEntity(owner) : null;
            Entangle.apply(caught.getFirst(), cause);
            discard();
        }
    }

    /** A hit tears it. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (!isRemoved()) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.SHEARS_SNIP, SoundSource.PLAYERS, 0.8F, 1.2F);
            ParticleBurst.of(Entangle.WEB, 8, 0.3, 0.05, 0.3, 0.0).at(getX(), getY() + 0.05, getZ()).send(level);
            discard();
        }
        return true;
    }

    @Override
    public boolean isPickable() {
        return true; // can be hit (and so torn)
    }

    @Override
    public ItemStack getItem() {
        if (look == null) {
            look = new ItemStack(Items.COBWEB);
        }
        return look;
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
