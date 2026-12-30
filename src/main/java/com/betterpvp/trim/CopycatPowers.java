package com.betterpvp.trim;

import java.util.HashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.movement.MovementRules;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * What the {@link CopycatAbility Copycat} takes from a mob it killed (v1.3.3): the mob's own power.
 * A mob that has none (a cow) leaves nothing. The spider and the vex lend a trim's ability instead
 * ({@link #alias}): the Selvagem's climbing and the Vex's summons.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class CopycatPowers {
    /** A copied mob power: a trim ability of its own, run by the Copycat. */
    public abstract static class Power implements TrimAbility {
        public final String key;

        Power(String key) {
            this.key = key;
        }

        /** Its id while it runs ({@link TrimState#running}): "betterpvp:copycat/creeper". */
        public String id() {
            return CopycatAbility.ID + "/" + key;
        }

        @Override
        public int tier() {
            return 5;
        }

        @Override
        public ServerConfig.TrimToggle config() {
            return ServerConfig.COPYCAT;
        }
    }

    /** A power that only gives effects for {@code powerTicks}, taken back if it ends early. */
    private static class Buff extends Power {
        private final Holder<MobEffect>[] effects;
        private final int[] levels;
        private final @Nullable SoundEvent sound;

        @SafeVarargs
        Buff(String key, @Nullable SoundEvent sound, int[] levels, Holder<MobEffect>... effects) {
            super(key);
            this.effects = effects;
            this.levels = levels;
            this.sound = sound;
        }

        @Override
        public int durationTicks() {
            return powerTicks();
        }

        @Override
        public boolean activate(ServerPlayer player, TrimState state) {
            for (int i = 0; i < effects.length; i++) {
                TrimEffects.give(player, effects[i], levels[i], durationTicks());
            }
            if (sound != null) {
                play(player, sound, 1.0F);
            }
            return true;
        }

        @Override
        public void end(ServerPlayer player, TrimState state) {
            long left = state.activeEnd - player.level().getGameTime();
            for (int i = 0; i < effects.length; i++) {
                TrimEffects.takeBack(player, effects[i], levels[i], left);
            }
        }
    }

    private static final Map<EntityType<?>, Power> POWERS = new HashMap<>();
    private static final Map<EntityType<?>, String> ALIASES = new HashMap<>();
    /** The explosion of a copied creeper is going off: its player takes none of it. */
    private static @Nullable ServerPlayer blasting;

    public static final Power CREEPER = new Power("creeper") {
        @Override
        public boolean activate(ServerPlayer player, TrimState state) {
            explode(player, 3.0F);
            return true;
        }
    };

    public static final Power CHARGED_CREEPER = new Power("charged_creeper") {
        @Override
        public boolean activate(ServerPlayer player, TrimState state) {
            explode(player, 6.0F);
            return true;
        }
    };

    public static final Power ENDERMAN = new Power("enderman") {
        @Override
        public boolean isMovement() {
            return true;
        }

        @Override
        public boolean activate(ServerPlayer player, TrimState state) {
            ServerLevel level = player.level();
            Vec3 from = player.getEyePosition();
            Vec3 to = from.add(player.getLookAngle().scale(32.0));
            BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            BlockPos target = hit.getType() == HitResult.Type.MISS ? BlockPos.containing(to) : hit.getBlockPos().relative(hit.getDirection());
            for (int up = 0; up < 4 && !(free(level, target) && free(level, target.above())); up++) {
                target = target.above();
            }
            if (!free(level, target) || !free(level, target.above())) {
                return false;
            }
            ParticleBurst.of(ParticleTypes.PORTAL, 40, 0.4, 0.9, 0.4, 0.3).at(player.getX(), player.getY() + 1.0, player.getZ()).send(level);
            play(player, SoundEvents.ENDERMAN_TELEPORT, 1.0F);
            player.teleportTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
            player.resetFallDistance();
            ParticleBurst.of(ParticleTypes.PORTAL, 40, 0.4, 0.9, 0.4, 0.3).at(player.getX(), player.getY() + 1.0, player.getZ()).send(level);
            play(player, SoundEvents.ENDERMAN_TELEPORT, 1.2F);
            return true;
        }
    };

    public static final Power BLAZE = new Power("blaze") {
        @Override
        public int durationTicks() {
            return 30;
        }

        @Override
        public boolean activate(ServerPlayer player, TrimState state) {
            return true;
        }

        @Override
        public void tick(ServerPlayer player, TrimState state, int age) {
            if (age % 10 == 0) {
                Vec3 look = player.getLookAngle();
                SmallFireball fireball = new SmallFireball(player.level(), player, look.normalize());
                Vec3 at = player.getEyePosition().add(look.scale(1.2));
                fireball.setPos(at.x, at.y, at.z);
                player.level().addFreshEntity(fireball);
                play(player, SoundEvents.BLAZE_SHOOT, 1.0F);
            }
        }
    };

    public static final Power GHAST = new Power("ghast") {
        @Override
        public boolean activate(ServerPlayer player, TrimState state) {
            Vec3 look = player.getLookAngle();
            LargeFireball fireball = new LargeFireball(player.level(), player, look.normalize(), 1);
            Vec3 at = player.getEyePosition().add(look.scale(1.5));
            fireball.setPos(at.x, at.y, at.z);
            player.level().addFreshEntity(fireball);
            play(player, SoundEvents.GHAST_SHOOT, 1.0F);
            return true;
        }
    };

    public static final Power WITHER = new Power("wither") {
        @Override
        public int durationTicks() {
            return 15;
        }

        @Override
        public boolean activate(ServerPlayer player, TrimState state) {
            return true;
        }

        @Override
        public void tick(ServerPlayer player, TrimState state, int age) {
            if (age % 5 == 0) {
                Vec3 look = player.getLookAngle();
                WitherSkull skull = new WitherSkull(player.level(), player, look.normalize());
                Vec3 at = player.getEyePosition().add(look.scale(1.2));
                skull.setPos(at.x, at.y, at.z);
                player.level().addFreshEntity(skull);
                play(player, SoundEvents.WITHER_SHOOT, 1.0F);
            }
        }
    };

    public static final Power SKELETON = volley("skeleton", null);
    public static final Power STRAY = volley("stray", new MobEffectInstance(MobEffects.SLOWNESS, 200, 0));
    public static final Power BOGGED = volley("bogged", new MobEffectInstance(MobEffects.POISON, 100, 0));

    public static final Power DROWNED = new Power("drowned") {
        @Override
        public boolean activate(ServerPlayer player, TrimState state) {
            ThrownTrident trident = new ThrownTrident(player.level(), player, new ItemStack(Items.TRIDENT));
            trident.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 2.5F, 1.0F);
            trident.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            player.level().addFreshEntity(trident);
            play(player, SoundEvents.TRIDENT_THROW.value(), 1.0F);
            return true;
        }
    };

    public static final Power WARDEN = new Power("warden") {
        @Override
        public boolean activate(ServerPlayer player, TrimState state) {
            ServerLevel level = player.level();
            Vec3 from = player.getEyePosition();
            Vec3 look = player.getLookAngle();
            Vec3 to = from.add(look.scale(15.0));
            BlockHitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (block.getType() != HitResult.Type.MISS) {
                to = block.getLocation();
            }
            ParticleBurst boom = ParticleBurst.of(ParticleTypes.SONIC_BOOM, 1, 0.0, 0.0, 0.0, 0.0);
            int points = Math.max(1, (int) (from.distanceTo(to) / 1.5));
            for (int i = 1; i <= points; i++) {
                Vec3 at = from.add(to.subtract(from).scale((double) i / points));
                boom.at(at.x, at.y, at.z);
            }
            boom.send(level);
            play(player, SoundEvents.WARDEN_SONIC_BOOM, 1.0F);
            Vec3 end = to;
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1.0),
                    e -> TrimTargets.isEnemy(player, e) && e.getBoundingBox().inflate(0.5).clip(from, end).isPresent())) {
                target.hurtServer(level, player.damageSources().sonicBoom(player), 10.0F);
                target.push(look.x * 1.5, 0.3, look.z * 1.5);
                target.hurtMarked = true;
            }
            return true;
        }
    };

    public static final Power EVOKER = new Power("evoker") {
        @Override
        public boolean activate(ServerPlayer player, TrimState state) {
            float yaw = player.getYRot() * ((float) Math.PI / 180.0F);
            double dx = -Math.sin(yaw);
            double dz = Math.cos(yaw);
            float angle = (float) Math.atan2(dz, dx);
            for (int i = 0; i < 10; i++) {
                double distance = 1.5 + i * 1.25;
                player.level().addFreshEntity(new EvokerFangs(player.level(), player.getX() + dx * distance, player.getY(),
                        player.getZ() + dz * distance, angle, i, player));
            }
            play(player, SoundEvents.EVOKER_CAST_SPELL, 1.0F);
            return true;
        }
    };

    public static final Power RAVAGER = new Power("ravager") {
        @Override
        public boolean activate(ServerPlayer player, TrimState state) {
            ServerLevel level = player.level();
            for (LivingEntity target : around(player, 5.0)) {
                Vec3 away = target.position().subtract(player.position()).multiply(1.0, 0.0, 1.0).normalize();
                target.hurtServer(level, player.damageSources().indirectMagic(player, player), 6.0F);
                target.push(away.x * 1.5, 0.4, away.z * 1.5);
                target.hurtMarked = true;
            }
            LegendaryEffects.shockRing(level, player.position(), 5.0, 0xC9B8A0, 0);
            LegendaryEffects.shockRing(level, player.position(), 3.2, 0xFFFFFF, 3);
            ParticleBurst.of(ParticleTypes.POOF, 14, 2.0, 0.2, 2.0, 0.05).at(player.getX(), player.getY() + 0.3, player.getZ()).send(level);
            play(player, SoundEvents.RAVAGER_ROAR, 1.0F);
            return true;
        }
    };

    public static final Power IRON_GOLEM = new Power("iron_golem") {
        @Override
        public boolean activate(ServerPlayer player, TrimState state) {
            ServerLevel level = player.level();
            for (LivingEntity target : around(player, 4.0)) {
                target.hurtServer(level, player.damageSources().indirectMagic(player, player), 7.0F);
                target.push(0.0, 0.9, 0.0);
                target.hurtMarked = true;
            }
            play(player, SoundEvents.IRON_GOLEM_ATTACK, 1.0F);
            LegendaryEffects.shockRing(level, player.position(), 4.5, 0xE8DCC4, 0);
            LegendaryEffects.shockRing(level, player.position(), 2.8, 0xFFFFFF, 3);
            return true;
        }
    };

    public static final Power SHULKER = new Power("shulker") {
        @Override
        public boolean activate(ServerPlayer player, TrimState state) {
            for (LivingEntity target : around(player, 8.0)) {
                target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 60, 0), player);
                TrimVisuals.motes(player.level(), TrimVisuals.middle(target), 12, 0.4, 0.8, 0xD59BE6, 0.11);
                LegendaryEffects.shockRing(player.level(), target.position(), 1.2, 0xD59BE6, 0);
            }
            play(player, SoundEvents.SHULKER_SHOOT, 1.0F);
            return true;
        }
    };

    public static final Power GUARDIAN = curse("guardian", 10.0, 2);
    public static final Power ELDER_GUARDIAN = curse("elder_guardian", 16.0, 3);

    public static final Power BREEZE = new Power("breeze") {
        @Override
        public boolean isMovement() {
            return true;
        }

        @Override
        public int durationTicks() {
            return 60; // no fall damage meanwhile
        }

        @Override
        public boolean activate(ServerPlayer player, TrimState state) {
            Vec3 look = player.getLookAngle();
            player.setDeltaMovement(look.x * 1.2, 1.1, look.z * 1.2);
            player.hurtMarked = true;
            ParticleBurst.of(ParticleTypes.GUST, 3, 0.3, 0.1, 0.3, 0.0).at(player.getX(), player.getY(), player.getZ()).send(player.level());
            play(player, SoundEvents.BREEZE_JUMP, 1.0F);
            return true;
        }
    };

    public static final Power WITHER_SKELETON = new Power("wither_skeleton") {
        @Override
        public int durationTicks() {
            return powerTicks();
        }

        @Override
        public boolean activate(ServerPlayer player, TrimState state) {
            play(player, SoundEvents.WITHER_SKELETON_AMBIENT, 1.0F);
            return true;
        }
    };

    public static final Power SLIME = new Buff("slime", SoundEvents.SLIME_JUMP, new int[] {3}, MobEffects.JUMP_BOOST);
    public static final Power MAGMA_CUBE = new Buff("magma_cube", SoundEvents.SLIME_JUMP, new int[] {3, 1}, MobEffects.JUMP_BOOST, MobEffects.FIRE_RESISTANCE);
    public static final Power PHANTOM = new Buff("phantom", SoundEvents.PHANTOM_FLAP, new int[] {1, 1}, MobEffects.SLOW_FALLING, MobEffects.NIGHT_VISION);
    public static final Power ZOMBIE = new Buff("zombie", SoundEvents.ZOMBIE_AMBIENT, new int[] {1, 1}, MobEffects.STRENGTH, MobEffects.RESISTANCE);
    public static final Power BRUTE = new Buff("brute", SoundEvents.PIGLIN_BRUTE_ANGRY, new int[] {2}, MobEffects.STRENGTH);

    public static final Power WITCH = new Power("witch") {
        @Override
        public boolean activate(ServerPlayer player, TrimState state) {
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600, 0));
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 0));
            play(player, SoundEvents.WITCH_DRINK, 1.0F);
            return true;
        }
    };

    static {
        POWERS.put(EntityTypes.CREEPER, CREEPER);
        POWERS.put(EntityTypes.ENDERMAN, ENDERMAN);
        POWERS.put(EntityTypes.BLAZE, BLAZE);
        POWERS.put(EntityTypes.GHAST, GHAST);
        POWERS.put(EntityTypes.WITHER, WITHER);
        POWERS.put(EntityTypes.SKELETON, SKELETON);
        POWERS.put(EntityTypes.PILLAGER, SKELETON);
        POWERS.put(EntityTypes.STRAY, STRAY);
        POWERS.put(EntityTypes.BOGGED, BOGGED);
        POWERS.put(EntityTypes.DROWNED, DROWNED);
        POWERS.put(EntityTypes.WARDEN, WARDEN);
        POWERS.put(EntityTypes.EVOKER, EVOKER);
        POWERS.put(EntityTypes.RAVAGER, RAVAGER);
        POWERS.put(EntityTypes.IRON_GOLEM, IRON_GOLEM);
        POWERS.put(EntityTypes.SHULKER, SHULKER);
        POWERS.put(EntityTypes.GUARDIAN, GUARDIAN);
        POWERS.put(EntityTypes.ELDER_GUARDIAN, ELDER_GUARDIAN);
        POWERS.put(EntityTypes.BREEZE, BREEZE);
        POWERS.put(EntityTypes.WITHER_SKELETON, WITHER_SKELETON);
        POWERS.put(EntityTypes.SLIME, SLIME);
        POWERS.put(EntityTypes.MAGMA_CUBE, MAGMA_CUBE);
        POWERS.put(EntityTypes.PHANTOM, PHANTOM);
        POWERS.put(EntityTypes.ZOMBIE, ZOMBIE);
        POWERS.put(EntityTypes.HUSK, ZOMBIE);
        POWERS.put(EntityTypes.ZOMBIE_VILLAGER, ZOMBIE);
        POWERS.put(EntityTypes.ZOMBIFIED_PIGLIN, ZOMBIE);
        POWERS.put(EntityTypes.PIGLIN_BRUTE, BRUTE);
        POWERS.put(EntityTypes.HOGLIN, BRUTE);
        POWERS.put(EntityTypes.ZOGLIN, BRUTE);
        POWERS.put(EntityTypes.VINDICATOR, BRUTE);
        POWERS.put(EntityTypes.WITCH, WITCH);
        ALIASES.put(EntityTypes.SPIDER, "minecraft:wild");
        ALIASES.put(EntityTypes.CAVE_SPIDER, "minecraft:wild");
        ALIASES.put(EntityTypes.VEX, "minecraft:vex");
    }

    /** The power {@code mob} leaves, or null (none, or it lends a trim's: {@link #alias}). */
    public static @Nullable Power of(LivingEntity mob) {
        if (mob instanceof Creeper creeper && creeper.isPowered()) {
            return CHARGED_CREEPER;
        }
        return POWERS.get(mob.getType());
    }

    /** The trim ability {@code mob} lends instead of a power of its own ("minecraft:wild"), or null. */
    public static @Nullable String alias(LivingEntity mob) {
        return ALIASES.get(mob.getType());
    }

    /** The power whose running id ("betterpvp:copycat/creeper") is {@code id}, or null. */
    public static @Nullable Power byId(String id) {
        if (CHARGED_CREEPER.id().equals(id)) {
            return CHARGED_CREEPER;
        }
        for (Power power : POWERS.values()) {
            if (power.id().equals(id)) {
                return power;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ the powers' rules

    /** The copied creeper's player takes none of its blast; a copied breeze or slime takes no fall. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player == blasting && event.getSource().is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) {
            event.setCanceled(true);
        } else if (event.getSource().is(DamageTypes.FALL) && (runs(player, BREEZE) || runs(player, SLIME) || runs(player, MAGMA_CUBE))) {
            event.setCanceled(true);
        }
    }

    /** A copied wither skeleton's hits wither. */
    @SubscribeEvent
    static void onDamageDealt(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player && event.getEntity() != player
                && event.getSource().getDirectEntity() == player && runs(player, WITHER_SKELETON)) {
            event.getEntity().addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1), player);
        }
    }

    /** Whether {@code player}'s Copycat runs {@code power} now. */
    public static boolean runs(ServerPlayer player, Power power) {
        TrimState state = ServerTrims.state(player);
        return state.isActive(CopycatAbility.ID) && state.running.equals(power.id());
    }

    // ------------------------------------------------------------------ helpers

    private static void explode(ServerPlayer player, float power) {
        boolean breaks = ServerConfig.SPEC.isLoaded() && ServerConfig.COPYCAT_BREAKS_BLOCKS.getAsBoolean();
        play(player, SoundEvents.CREEPER_PRIMED, 1.0F);
        blasting = player;
        try {
            player.level().explode(player, player.getX(), player.getY() + 0.5, player.getZ(), power,
                    breaks ? Level.ExplosionInteraction.MOB : Level.ExplosionInteraction.NONE);
        } finally {
            blasting = null;
        }
    }

    private static Power volley(String key, @Nullable MobEffectInstance tip) {
        return new Power(key) {
            @Override
            public boolean activate(ServerPlayer player, TrimState state) {
                for (int i = -2; i <= 2; i++) {
                    Arrow arrow = new Arrow(player.level(), player, new ItemStack(Items.ARROW), null);
                    arrow.shootFromRotation(player, player.getXRot(), player.getYRot() + i * 6.0F, 0.0F, 3.0F, 1.0F);
                    arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
                    if (tip != null) {
                        arrow.addEffect(new MobEffectInstance(tip));
                    }
                    player.level().addFreshEntity(arrow);
                }
                play(player, SoundEvents.SKELETON_SHOOT, 1.0F);
                return true;
            }
        };
    }

    private static Power curse(String key, double radius, int level) {
        return new Power(key) {
            @Override
            public boolean activate(ServerPlayer player, TrimState state) {
                for (LivingEntity target : around(player, radius)) {
                    target.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 300, level - 1), player);
                }
                play(player, SoundEvents.ELDER_GUARDIAN_CURSE, 1.0F);
                ParticleBurst.of(ParticleTypes.ELDER_GUARDIAN, 1, 0.0, 0.0, 0.0, 0.0).at(player.getX(), player.getY() + 1.0, player.getZ()).send(player.level());
                return true;
            }
        };
    }

    private static java.util.List<LivingEntity> around(ServerPlayer player, double radius) {
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
                e -> e.distanceToSqr(player) <= radius * radius && TrimTargets.isEnemy(player, e));
    }

    private static boolean free(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    private static void play(ServerPlayer player, SoundEvent sound, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 1.0F, pitch);
    }

    static int powerTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.COPYCAT_POWER_TICKS.getAsInt() : 300;
    }

    /** Whether the movement rules let {@code player} use a moving power. */
    static boolean canMove(ServerPlayer player) {
        return MovementRules.canUseAbilities(player);
    }

    private CopycatPowers() {}
}
