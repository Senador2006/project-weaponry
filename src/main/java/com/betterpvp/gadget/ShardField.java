package com.betterpvp.gadget;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.Bleeding;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModEntities;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * A field of Estilhaços de Espeleotema on the ground (v1.1.0): 3 × 3 blocks for {@code shardTicks}.
 * Whoever walks on it takes {@code shardDamage} a second (vanilla "stalagmite" damage, credited to
 * the thrower) and Slowness I; running or sliding over it also makes them bleed. Crouching walks
 * through safely, like on magma. The thrower isn't spared: it's ground control, not a personal trap.
 * At most {@code shardMaxFields} per player (a new one removes the oldest); water or lava washes it
 * away. Never saved, never a block.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public class ShardField extends Entity implements ItemSupplier {
    /** How often (ticks) someone standing on it is hurt. */
    private static final int HURT_EVERY = 20;
    /** What the renderer draws. Made on first use: the class is loaded while the mod loads (it listens to events), before item stacks can exist. */
    private static ItemStack look;
    private static final BlockParticleOption DUST = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DRIPSTONE_BLOCK.defaultBlockState());

    /** Each player's fields, oldest first. */
    private static final Map<UUID, Deque<ShardField>> BY_OWNER = new HashMap<>();

    private int lifetime = 600;
    private @Nullable UUID owner;
    /** When each entity on it was last hurt (entity id → game time). */
    private final Map<Integer, Long> lastHurt = new HashMap<>();

    public ShardField(EntityType<? extends ShardField> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** Scatters a field at {@code ground} (the top of a block); removes the owner's oldest past the limit. */
    public static ShardField scatter(ServerLevel level, Vec3 ground, @Nullable Entity owner) {
        ShardField field = new ShardField(ModEntities.SHARD_FIELD.get(), level);
        field.setPos(ground);
        field.setYRot(level.getRandom().nextFloat() * 360.0F);
        field.lifetime = ServerConfig.SPEC.isLoaded() ? ServerConfig.SHARD_TICKS.getAsInt() : 600;
        field.owner = owner != null ? owner.getUUID() : null;
        level.addFreshEntity(field);
        if (field.owner != null) {
            Deque<ShardField> fields = BY_OWNER.computeIfAbsent(field.owner, k -> new ArrayDeque<>());
            fields.removeIf(Entity::isRemoved);
            fields.addLast(field);
            int max = ServerConfig.SPEC.isLoaded() ? ServerConfig.SHARD_MAX_FIELDS.getAsInt() : 3;
            while (fields.size() > max) {
                fields.pollFirst().discard();
            }
        }
        level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.POINTED_DRIPSTONE_LAND, SoundSource.PLAYERS, 1.0F, 1.1F);
        ParticleBurst.of(DUST, 14, 1.0, 0.05, 1.0, 0.05).at(ground.x, ground.y + 0.1, ground.z).send(level);
        return field;
    }

    /** The fields {@code owner} has out now (for the GameTests). */
    public static int fieldsOf(UUID owner) {
        Deque<ShardField> fields = BY_OWNER.get(owner);
        if (fields == null) {
            return 0;
        }
        fields.removeIf(Entity::isRemoved);
        return fields.size();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (tickCount >= lifetime || !level.getFluidState(blockPosition()).isEmpty()) {
            discard(); // time's up, or water/lava washed it away
            return;
        }
        if (tickCount % 40 == 0) {
            ParticleBurst.of(DUST, 2, 0.9, 0.02, 0.9, 0.0).at(getX(), getY() + 0.05, getZ()).send(level);
        }
        long now = level.getGameTime();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox(),
                e -> e.isAlive() && !e.isSpectator() && e.onGround())) {
            step(level, victim, now);
        }
    }

    private void step(ServerLevel level, LivingEntity victim, long now) {
        if (victim.isCrouching()) {
            return; // careful steps: no harm, like on magma
        }
        victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 10, 0, false, false, true));
        Long last = lastHurt.get(victim.getId());
        if (last != null && now - last < HURT_EVERY) {
            return;
        }
        lastHurt.put(victim.getId(), now);
        Entity cause = owner != null ? level.getEntity(owner) : null;
        float damage = ServerConfig.SPEC.isLoaded() ? ServerConfig.SHARD_DAMAGE.get().floatValue() : 1.0F;
        // No direct entity: it doesn't cut an Entangled target free (the Novelo + Estilhaços combo).
        DamageSource source = level.damageSources().source(DamageTypes.STALAGMITE, null, cause);
        if (damage > 0.0F) {
            victim.hurtServer(level, source, damage);
        }
        if (isRushing(victim)) {
            Bleeding.apply(victim, cause);
            TrainingDummy.annotate(victim, Component.translatable("betterpvp.shards.bleed").withStyle(ChatFormatting.DARK_RED));
        }
    }

    /** Running or sliding over the shards (what they punish with bleeding). */
    private static boolean isRushing(LivingEntity victim) {
        return victim.isSprinting() || victim instanceof Player player && player.getData(ModAttachments.MOVEMENT).isSliding();
    }

    @Override
    public ItemStack getItem() {
        if (look == null) {
            look = new ItemStack(Items.POINTED_DRIPSTONE);
        }
        return look;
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

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        BY_OWNER.clear();
    }
}
