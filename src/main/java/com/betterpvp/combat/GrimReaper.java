package com.betterpvp.combat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.betterpvp.BetterPvP;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.item.GrimReaperItem;
import com.betterpvp.registry.ModEffects;
import com.betterpvp.registry.ModParticles;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Ceifadora / Grim Reaper (v0.4.0), everything but the item's numbers ({@link GrimReaperItem}).
 * Being a scythe, it sweeps and uppercuts like one ({@link Uppercut}); on top of that:
 *
 * <ul>
 * <li><b>Uppercut</b>: makes the target bleed, with a longer cooldown ({@code reaper.uppercutCooldownTicks}).</li>
 * <li><b>Juízo</b> ({@link ComboType#REAPER}, interruptible): 3 hits, counted in ComboEvents.</li>
 * <li><b>Corte Ceifador</b> (the perk, one use): the next uppercut throws a dark crescent forward
 * ({@code reaper.slashRange} blocks, {@code reaper.slashWidth} wide) that goes through enemies and
 * stops at a block. Everything it crosses takes {@code reaper.slashDamage}, loses its buffs to the
 * thrower and gets their opposite debuffs ({@link ReaperInversions}); the debuffs it already had
 * last longer.</li>
 * <li><b>No finisher</b>, like every special weapon.</li>
 * </ul>
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class GrimReaper {
    public static final ResourceKey<DamageType> SLASH_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(BetterPvP.MODID, "reaper_slash"));
    /** Vulnerabilidade: extra damage taken per level. */
    public static final float VULNERABILITY_PER_LEVEL = 0.2F;
    /** Blocks the slash flies per tick (12 blocks in 10 ticks). */
    private static final double SLASH_SPEED = 1.2;
    /** Height of the slash's hit box, in blocks. */
    private static final double SLASH_HEIGHT = 2.0;
    private static final int SLASH_COLOR = 0x6A1FB0;
    private static final DustParticleOptions DUST = new DustParticleOptions(SLASH_COLOR, 1.6F);

    private static final List<Slash> SLASHES = new ArrayList<>();
    /** True while the slash takes buffs away (lets the hearts of the Tridente de Sangue be stolen). */
    private static boolean stealing;

    public static boolean isGrimReaper(ItemStack stack) {
        return stack.getItem() instanceof GrimReaperItem;
    }

    public static boolean holds(Player player) {
        return isGrimReaper(player.getMainHandItem());
    }

    public static boolean isStealing() {
        return stealing;
    }

    // ------------------------------------------------------------------ uppercut

    /**
     * An uppercut with the Ceifadora is starting (before it hits anything): with the perk on, it
     * throws the Corte Ceifador, hit or miss, and that uses the perk up. The uppercut that completes
     * the combo can't throw it: the perk only starts with that hit.
     */
    public static void onUppercut(ServerPlayer player) {
        if (holds(player) && Combos.useCharge(player, ComboType.REAPER)) {
            launch(player);
        }
    }

    // ------------------------------------------------------------------ Corte Ceifador

    /** Throws a Corte Ceifador from {@code player}'s chest, where it looks. */
    public static void launch(ServerPlayer player) {
        Vec3 dir = player.getViewVector(1.0F).normalize();
        Vec3 start = player.getEyePosition().add(0.0, -0.4, 0.0).add(dir.scale(0.5));
        SLASHES.add(new Slash(player.level(), player, start, dir, ServerConfig.REAPER_SLASH_RANGE.get()));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITHER_SHOOT,
                SoundSource.PLAYERS, 0.6F, 1.4F);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS, 1.0F, 0.5F);
    }

    /** Slashes still flying (for the GameTests). */
    public static int flying() {
        return SLASHES.size();
    }

    /** Slashes of {@code owner} still flying (GameTests run side by side, so count only their own). */
    public static int flying(ServerPlayer owner) {
        int count = 0;
        for (Slash slash : SLASHES) {
            if (slash.owner == owner) {
                count++;
            }
        }
        return count;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        for (Iterator<Slash> it = SLASHES.iterator(); it.hasNext();) {
            if (!it.next().tick()) {
                it.remove();
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        SLASHES.clear();
    }

    private static final class Slash {
        private final ServerLevel level;
        private final ServerPlayer owner;
        private final Vec3 dir;
        private final Vec3 side;
        private final double range;
        private final Set<Integer> hit = new HashSet<>();
        private Vec3 pos;
        private double travelled;

        Slash(ServerLevel level, ServerPlayer owner, Vec3 start, Vec3 dir, double range) {
            this.level = level;
            this.owner = owner;
            this.pos = start;
            this.dir = dir;
            Vec3 flat = new Vec3(-dir.z, 0.0, dir.x);
            this.side = flat.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : flat.normalize();
            this.range = range;
        }

        /** One tick of flight; false once it is done. */
        boolean tick() {
            if (owner.isRemoved() || owner.level() != level) {
                return false;
            }
            double step = Math.min(SLASH_SPEED, range - travelled);
            Vec3 next = pos.add(dir.scale(step));
            boolean stop = travelled + step >= range;
            BlockHitResult wall = level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
            if (wall.getType() == HitResult.Type.BLOCK) {
                next = wall.getLocation();
                stop = true;
            }
            double half = ServerConfig.REAPER_SLASH_WIDTH.get() / 2.0;
            AABB swept = new AABB(pos, next).inflate(half, SLASH_HEIGHT / 2.0, half);
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, swept, this::canHit)) {
                if (distanceToPath(target, pos, next) <= half + target.getBbWidth() / 2.0) {
                    hit.add(target.getId());
                    strike(owner, target, next);
                }
            }
            particles(next, half);
            travelled += pos.distanceTo(next);
            pos = next;
            if (stop && wall.getType() == HitResult.Type.BLOCK) {
                level.playSound(null, next.x, next.y, next.z, SoundEvents.SCULK_BLOCK_BREAK, SoundSource.PLAYERS, 0.8F, 0.6F);
            }
            return !stop;
        }

        private boolean canHit(LivingEntity e) {
            return e != owner && e.isAlive() && !e.isSpectator() && !hit.contains(e.getId()) && !owner.isAlliedTo(e)
                    && !(e instanceof ArmorStand stand && stand.isMarker());
        }

        /** Horizontal distance from the target's centre to the segment the slash flew this tick. */
        private static double distanceToPath(LivingEntity target, Vec3 a, Vec3 b) {
            Vec3 p = target.position().add(0.0, target.getBbHeight() / 2.0, 0.0);
            Vec3 ab = new Vec3(b.x - a.x, 0.0, b.z - a.z);
            Vec3 ap = new Vec3(p.x - a.x, 0.0, p.z - a.z);
            double len = ab.lengthSqr();
            double t = len < 1.0E-6 ? 0.0 : Math.clamp(ap.dot(ab) / len, 0.0, 1.0);
            return ap.subtract(ab.scale(t)).length();
        }

        /** A crescent across the path, its tips trailing back. */
        private void particles(Vec3 at, double half) {
            // The crescent goes out every tick of the flight: one packet for the whole curve.
            com.betterpvp.util.ParticleBurst crescent = com.betterpvp.util.ParticleBurst.of(DUST, 1, 0.0, 0.05, 0.0, 0.0);
            int points = Math.max(5, (int) Math.round(half * 6));
            for (int i = -points; i <= points; i++) {
                double s = (double) i / points;
                crescent.at(at.x + side.x * s * half - dir.x * 0.8 * s * s,
                        at.y + side.y * s * half - dir.y * 0.8 * s * s,
                        at.z + side.z * s * half - dir.z * 0.8 * s * s);
            }
            crescent.send(level);
            level.sendParticles(ModParticles.REAPER_SOUL.get(), at.x, at.y, at.z, 3, half * 0.45, 0.25, half * 0.45, 0.01);
        }
    }

    /** The Corte Ceifador crossing {@code target}: damage, then the buffs are stolen and inverted. */
    public static void strike(ServerPlayer owner, LivingEntity target, Vec3 from) {
        ServerLevel level = owner.level();
        DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(SLASH_DAMAGE),
                null, owner, from);
        float damage = ServerConfig.REAPER_SLASH_DAMAGE.get().floatValue();
        if (damage > 0.0F && !target.hurtServer(level, source, damage)) {
            return; // blocked (a shield facing it) or immune
        }
        int stolen = reap(owner, target);
        level.sendParticles(ModParticles.REAPER_SOUL.get(), target.getX(), target.getY(0.6), target.getZ(), 12, 0.3, 0.45, 0.3, 0.03);
        level.sendParticles(ParticleTypes.SCULK_SOUL, target.getX(), target.getY(0.6), target.getZ(), 3, 0.25, 0.3, 0.25, 0.02);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0F, 0.7F);
        if (stolen > 0) {
            owner.sendOverlayMessage(Component.translatable("betterpvp.reaper.reaped", stolen).withStyle(ChatFormatting.DARK_PURPLE));
        }
        TrainingDummy.annotate(target, Component.translatable("betterpvp.reaper.slash").withStyle(ChatFormatting.DARK_PURPLE));
    }

    /**
     * Steals {@code target}'s buffs (the ones in the table) for {@code owner} and leaves their
     * opposites on it, same level and time; the debuffs it already had get longer. Returns how
     * many buffs were stolen.
     */
    public static int reap(ServerPlayer owner, LivingEntity target) {
        int maxSteal = ServerConfig.REAPER_STEAL_MAX_TICKS.getAsInt();
        int extend = ServerConfig.REAPER_DEBUFF_EXTEND_TICKS.getAsInt();
        List<MobEffectInstance> before = new ArrayList<>();
        for (MobEffectInstance instance : target.getActiveEffects()) {
            before.add(new MobEffectInstance(instance));
        }

        List<MobEffectInstance> stolen = new ArrayList<>();
        Map<ResourceKey<MobEffect>, MobEffectInstance> inverted = new HashMap<>();
        for (MobEffectInstance instance : before) {
            Holder<MobEffect> effect = instance.getEffect();
            if (!ReaperInversions.stealable(effect)) {
                continue;
            }
            stolen.add(instance);
            Optional<Holder<MobEffect>> inverse = ReaperInversions.inverse(effect);
            if (inverse.isPresent() && inverse.get().unwrapKey().isPresent()) {
                int duration = instance.isInfiniteDuration() ? maxSteal : instance.getDuration();
                MobEffectInstance debuff = new MobEffectInstance(inverse.get(), duration, instance.getAmplifier());
                inverted.merge(inverse.get().unwrapKey().get(), debuff, (a, b) -> new MobEffectInstance(a.getEffect(),
                        Math.max(a.getDuration(), b.getDuration()), Math.max(a.getAmplifier(), b.getAmplifier())));
            }
        }

        stealing = true;
        try {
            for (MobEffectInstance instance : stolen) {
                target.removeEffect(instance.getEffect());
            }
        } finally {
            stealing = false;
        }
        for (MobEffectInstance instance : stolen) {
            int duration = instance.isInfiniteDuration() ? maxSteal : Math.min(instance.getDuration(), maxSteal);
            owner.addEffect(new MobEffectInstance(instance.getEffect(), duration, instance.getAmplifier(),
                    false, instance.isVisible(), instance.showIcon()), target);
        }

        // Debuffs it already had: the opposite one adds up (the higher level stays), the others get longer.
        for (MobEffectInstance old : before) {
            if (old.getEffect().value().getCategory() != MobEffectCategory.HARMFUL || old.isInfiniteDuration()) {
                continue;
            }
            MobEffectInstance added = old.getEffect().unwrapKey().map(inverted::remove).orElse(null);
            int duration = old.getDuration() + (added != null ? added.getDuration() : extend);
            int amplifier = added != null ? Math.max(old.getAmplifier(), added.getAmplifier()) : old.getAmplifier();
            if (duration > old.getDuration() || amplifier > old.getAmplifier()) {
                target.addEffect(new MobEffectInstance(old.getEffect(), duration, amplifier, old.isAmbient(), old.isVisible(),
                        old.showIcon()), owner);
            }
        }
        for (MobEffectInstance debuff : inverted.values()) {
            target.addEffect(debuff, owner);
        }
        return stolen.size();
    }

    // ------------------------------------------------------------------ Vulnerabilidade

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        MobEffectInstance vulnerability = event.getEntity().getEffect(ModEffects.VULNERABILITY);
        if (vulnerability != null && !event.getEntity().level().isClientSide()) {
            event.setAmount(event.getAmount() * (1.0F + VULNERABILITY_PER_LEVEL * (vulnerability.getAmplifier() + 1)));
        }
    }

    private GrimReaper() {}
}
