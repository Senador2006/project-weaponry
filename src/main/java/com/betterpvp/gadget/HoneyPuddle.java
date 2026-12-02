package com.betterpvp.gadget;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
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
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * A puddle of honey from a Frasco de Mel (v1.1.0): 3 × 3 blocks on the ground for {@code honeyTicks}.
 * Whoever is in it is <b>Grudado</b> (sticky): much slower ({@code honeySpeedPenalty}), a weak jump,
 * no sprint, and no Dash, Double Jump or Slide. It ends right after leaving the puddle, and unlike
 * the Novelo's web a hit doesn't free anyone: the way out is to walk. No damage. Bosses are never
 * held. At most {@code honeyMaxPuddles} per player; water washes it away. Never saved, never a block.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public class HoneyPuddle extends Entity implements ItemSupplier {
    private static final Identifier SLOW = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "sticky_slow");
    private static final Identifier WEAK_JUMP = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "sticky_jump");
    /** Half the jump, like a honey block. */
    private static final double JUMP_PENALTY = 0.5;
    /** The Grudado lasts this long past the last tick in the puddle (renewed before it runs out, so it isn't synced every tick). */
    private static final int STICKY_TICKS = 6;
    static final BlockParticleOption HONEY = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.HONEY_BLOCK.defaultBlockState());
    /** What the renderer draws. Made on first use: the class is loaded while the mod loads (it listens to events). */
    private static ItemStack look;

    /** Each player's puddles, oldest first. */
    private static final Map<UUID, Deque<HoneyPuddle>> BY_OWNER = new HashMap<>();

    private int lifetime = 160;
    private @Nullable UUID owner;

    public HoneyPuddle(EntityType<? extends HoneyPuddle> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** Pours a puddle at {@code ground} (the top of a block); removes the owner's oldest past the limit. */
    public static HoneyPuddle pour(ServerLevel level, Vec3 ground, @Nullable Entity owner) {
        HoneyPuddle puddle = new HoneyPuddle(ModEntities.HONEY_PUDDLE.get(), level);
        puddle.setPos(ground);
        puddle.setYRot(level.getRandom().nextFloat() * 360.0F);
        puddle.lifetime = ServerConfig.SPEC.isLoaded() ? ServerConfig.HONEY_TICKS.getAsInt() : 160;
        puddle.owner = owner != null ? owner.getUUID() : null;
        level.addFreshEntity(puddle);
        if (puddle.owner != null) {
            Deque<HoneyPuddle> puddles = BY_OWNER.computeIfAbsent(puddle.owner, k -> new ArrayDeque<>());
            puddles.removeIf(Entity::isRemoved);
            puddles.addLast(puddle);
            int max = ServerConfig.SPEC.isLoaded() ? ServerConfig.HONEY_MAX_PUDDLES.getAsInt() : 2;
            while (puddles.size() > max) {
                puddles.pollFirst().discard();
            }
        }
        level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.HONEY_BLOCK_BREAK, SoundSource.PLAYERS, 1.0F, 0.8F);
        level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.6F, 1.2F);
        ParticleBurst.of(HONEY, 20, 1.0, 0.1, 1.0, 0.1).at(ground.x, ground.y + 0.1, ground.z).send(level);
        return puddle;
    }

    /** The puddles {@code owner} has out now (for the GameTests). */
    public static int puddlesOf(UUID owner) {
        Deque<HoneyPuddle> puddles = BY_OWNER.get(owner);
        if (puddles == null) {
            return 0;
        }
        puddles.removeIf(Entity::isRemoved);
        return puddles.size();
    }

    /** Whether {@code entity} is Grudado now (both sides: the state is synced, the Dash is predicted). */
    public static boolean isSticky(LivingEntity entity) {
        return entity.hasData(ModAttachments.STICKY_UNTIL) && entity.level().getGameTime() < entity.getData(ModAttachments.STICKY_UNTIL);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (tickCount >= lifetime || !level.getFluidState(blockPosition()).isEmpty()) {
            discard(); // time's up, or water washed it away
            return;
        }
        if (tickCount % 20 == 0) {
            ParticleBurst.of(ParticleTypes.DRIPPING_HONEY, 3, 1.0, 0.02, 1.0, 0.0).at(getX(), getY() + 0.1, getZ()).send(level);
        }
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox(),
                e -> e.isAlive() && !e.isSpectator() && !Gadgets.isImmune(e))) {
            stick(level, victim);
        }
    }

    /** Keeps {@code victim} Grudado a moment longer (it's in the puddle this tick). */
    static void stick(ServerLevel level, LivingEntity victim) {
        long now = level.getGameTime();
        boolean was = isSticky(victim);
        long until = victim.hasData(ModAttachments.STICKY_UNTIL) ? victim.getData(ModAttachments.STICKY_UNTIL) : 0L;
        if (until - now < STICKY_TICKS - 2) {
            victim.setData(ModAttachments.STICKY_UNTIL, now + STICKY_TICKS); // synced: only every few ticks
        }
        if (!was) {
            double penalty = ServerConfig.SPEC.isLoaded() ? ServerConfig.HONEY_SPEED_PENALTY.get() : 0.6;
            modify(victim.getAttribute(Attributes.MOVEMENT_SPEED), SLOW, -penalty);
            modify(victim.getAttribute(Attributes.JUMP_STRENGTH), WEAK_JUMP, -JUMP_PENALTY);
            level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.PLAYERS, 1.0F, 0.9F);
            TrainingDummy.annotate(victim, Component.translatable("betterpvp.honey.sticky").withStyle(ChatFormatting.GOLD));
        }
        victim.setSprinting(false);
    }

    /** Frees {@code target} (left the puddle, or died). */
    static void unstick(LivingEntity target) {
        target.setData(ModAttachments.STICKY_UNTIL, 0L); // 0 first, synced; removed on the next tick
        AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(SLOW);
        }
        AttributeInstance jump = target.getAttribute(Attributes.JUMP_STRENGTH);
        if (jump != null) {
            jump.removeModifier(WEAK_JUMP);
        }
    }

    private static void modify(@Nullable AttributeInstance attribute, Identifier id, double amount) {
        if (attribute != null) {
            attribute.removeModifier(id);
            attribute.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    @SubscribeEvent
    static void onEntityTick(EntityTickEvent.Pre event) {
        // hasData first: getData would create the attachment on every entity in the world.
        if (event.getEntity().level().isClientSide() || !(event.getEntity() instanceof LivingEntity living)
                || !living.hasData(ModAttachments.STICKY_UNTIL)) {
            return;
        }
        if (living.getData(ModAttachments.STICKY_UNTIL) == 0L) {
            living.removeData(ModAttachments.STICKY_UNTIL); // freed last tick; the client already has the 0
            return;
        }
        if (!isSticky(living) || !living.isAlive()) {
            unstick(living);
            return;
        }
        if (living.tickCount % 8 == 0 && living.level() instanceof ServerLevel level) {
            ParticleBurst.of(ParticleTypes.FALLING_HONEY, 2, living.getBbWidth() * 0.4, 0.1, living.getBbWidth() * 0.4, 0.0)
                    .at(living.getX(), living.getY() + 0.3, living.getZ()).send(level);
        }
    }

    @Override
    public ItemStack getItem() {
        if (look == null) {
            look = new ItemStack(Items.HONEY_BLOCK);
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
