package com.betterpvp.combo;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.EnchantmentEffects;
import com.betterpvp.combat.WeaponRules;
import com.betterpvp.config.ComboConfig;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.util.ServerScheduler;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Counts combo hits from vanilla events and applies the perks that act on damage, arrows and
 * entities. Perks that act on the mod's own mechanics (axe charge, mace dive, dual-wield speed,
 * trident freeze) are applied where those mechanics live.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class ComboEvents {
    /** Arrow flag: the arrow homes in on a target (crossbow perk). */
    public static final int FLAG_HOMING = 4;

    private static final double HOMING_RANGE = 40.0;
    /** cos(20°): targets must be within this cone around the arrow's flight. */
    private static final double HOMING_CONE_COS = Math.cos(Math.toRadians(20.0));
    private static final double HOMING_TURN = 0.45;

    private static final int FREEZE_DELAY_TICKS = 6;
    private static final int FREEZE_TICKS = 40;

    // ------------------------------------------------------------------ timers

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Combos.tick(player);
        }
    }

    // ------------------------------------------------------------------ counting hits

    @SubscribeEvent
    static void onDamageDealt(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || event.getHealthDamage() <= 0.0F) {
            return;
        }
        // Interruptible combos reset when their owner takes damage.
        if (victim instanceof ServerPlayer hurtPlayer) {
            Combos.interruptAll(hurtPlayer);
        }
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof ServerPlayer attacker) || attacker == victim) {
            return;
        }
        Entity direct = source.getDirectEntity();
        if (direct == attacker) {
            // Melee (also the stab and the mace chain, which deal player-attack damage).
            ComboType melee = meleeCombo(attacker);
            if ((melee == ComboType.DAGGER || melee == ComboType.TWINS) && !com.betterpvp.combat.Backstab.isBehind(victim, attacker)) {
                melee = null; // Golpe Mortal and Gêmeas only count hits in the back
            }
            if (melee != null) {
                Combos.hit(attacker, melee, victim);
            }
            // Axe: only heavy attacks count (registered by ServerCombat).
        } else if (direct instanceof AbstractArrow arrow && !(arrow instanceof ThrownTrident)) {
            ComboType type = arrowCombo(arrow);
            if (type != null) {
                Combos.hit(attacker, type, victim);
            }
        }
    }

    /**
     * The combo a melee hit counts for, from what the attacker holds; null if none (the axe only
     * counts heavy attacks, registered by ServerCombat).
     */
    public static ComboType meleeCombo(Player attacker) {
        if (WeaponRules.isDualWielding(attacker)) {
            return ComboType.DUAL;
        }
        if (WeaponRules.isGuardian(attacker) || WeaponRules.isMainGauche(attacker)
                || com.betterpvp.combat.Gladiator.isGladiator(attacker)) {
            return null; // Guardião counts counter-attacks, Main-gauche Fintas (DuoMechanics), Gladiador Arpões (Gladiator)
        }
        if (WeaponRules.isTwins(attacker)) {
            return ComboType.TWINS; // only hits in the back count (checked by the caller)
        }
        ItemStack main = attacker.getMainHandItem();
        if (com.betterpvp.combat.AtomicKatana.isAtomicKatana(main)) {
            return ComboType.ATOMIC; // Átomo: hits and double slashes
        }
        if (WeaponRules.isKatana(main)) {
            return ComboType.KATANA; // Iaido: hits and Cortes
        }
        if (WeaponRules.isStaff(main)) {
            return ComboType.STAFF; // Dispersão: hits and Varreduras
        }
        if (WeaponRules.isSword(main)) {
            return ComboType.SWORD;
        }
        if (WeaponRules.isMace(main)) {
            return ComboType.MACE;
        }
        if (WeaponRules.isDagger(main)) {
            return ComboType.DAGGER; // only hits in the back count (checked by the caller)
        }
        if (com.betterpvp.combat.GrimReaper.isGrimReaper(main)) {
            return ComboType.REAPER; // Juízo: swings, sweeps and uppercuts with the Ceifadora
        }
        if (WeaponRules.isScythe(main)) {
            return ComboType.SCYTHE; // swings, sweeps and uppercuts
        }
        if (WeaponRules.isBrawler(attacker)) {
            return null; // Brigão only counts Socos Pesados after a block (HeavyPunch)
        }
        if (WeaponRules.isGlove(main)) {
            return ComboType.GLOVE; // jabs and the Soco Pesado (the barrage's own punches don't count: perk/RT)
        }
        if (WeaponRules.isSpear(main) && attacker.isUsingItem() && attacker.isFallFlying() && WeaponRules.isSpear(attacker.getUseItem())) {
            // Spear "Perfuração": a charge (kinetic) hit while gliding with an elytra.
            return ComboType.SPEAR_PIERCE;
        }
        return null;
    }

    @SubscribeEvent
    static void onProjectileImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof AbstractArrow arrow) || arrow instanceof ThrownTrident
                || arrow.level().isClientSide() || !(arrow.getOwner() instanceof ServerPlayer owner)) {
            return;
        }
        HitResult hit = event.getRayTraceResult();
        ComboType type = arrowCombo(arrow);
        boolean grapple = arrow.hasData(ModAttachments.ARROW_FLAGS)
                && (arrow.getData(ModAttachments.ARROW_FLAGS) & EnchantmentEffects.FLAG_GRAPPLE) != 0;
        if (hit.getType() == HitResult.Type.BLOCK && type != null && !grapple) {
            Combos.interrupt(owner, type); // missed shot
        } else if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof MinecartTNT cart
                && type == ComboType.BOW) {
            Combos.hit(owner, ComboType.CART, cart);
        }
    }

    /** Which arrow combo an arrow belongs to, from the weapon that fired it. */
    public static ComboType arrowCombo(AbstractArrow arrow) {
        ItemStack weapon = arrow.getWeaponItem();
        if (weapon == null) {
            return null;
        }
        if (weapon.is(Items.BOW)) {
            return ComboType.BOW;
        }
        if (com.betterpvp.combat.SonicCrossbow.isSonicCrossbow(weapon)) {
            return ComboType.SONIC_CROSSBOW;
        }
        if (weapon.is(Items.CROSSBOW)) {
            return ComboType.CROSSBOW;
        }
        return null;
    }

    // ------------------------------------------------------------------ sword perk: auto crit

    @SubscribeEvent
    static void onCriticalHit(CriticalHitEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || WeaponRules.isDualWielding(player) || !WeaponRules.isSword(player.getMainHandItem())
                || !Combos.isPerkActive(player, ComboType.SWORD)) {
            return;
        }
        if (player.getAttackStrengthScale(0.5F) > 0.9F) {
            event.setCriticalHit(true);
            event.setDamageMultiplier(Math.max(1.5F, event.getDamageMultiplier()));
        }
    }

    // ------------------------------------------------------------------ damage perks

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide()) {
            return;
        }
        DamageSource source = event.getSource();
        Entity direct = source.getDirectEntity();

        // Bow perk: arrows deal double damage.
        if (direct instanceof AbstractArrow arrow && !(arrow instanceof ThrownTrident)
                && arrow.getOwner() instanceof ServerPlayer shooter && arrowCombo(arrow) == ComboType.BOW
                && Combos.isPerkActive(shooter, ComboType.BOW)) {
            event.setAmount(event.getAmount() * 2.0F);
        }

        // CartPvP perk: the next TNT minecart explosion is x2 on others and x0.5 on yourself.
        if (source.is(DamageTypeTags.IS_EXPLOSION) && direct instanceof MinecartTNT
                && source.getEntity() instanceof ServerPlayer igniter && Combos.isPerkActive(igniter, ComboType.CART)) {
            event.setAmount(event.getAmount() * (victim == igniter ? 0.5F : 2.0F));
        }

        // Mace perk: the dive makes huge smash damage; cap one hit.
        if (source.getEntity() instanceof ServerPlayer attacker && direct == attacker
                && WeaponRules.isMace(attacker.getMainHandItem()) && Combos.isPerkActive(attacker, ComboType.MACE)) {
            event.setAmount((float) Math.min(event.getAmount(), ComboConfig.maceDiveDamageCap()));
        }
    }

    /** CartPvP perk is used up by the explosion (after its damage is dealt this tick). */
    @SubscribeEvent
    static void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getExplosion().getDirectSourceEntity() instanceof MinecartTNT
                && event.getExplosion().getIndirectSourceEntity() instanceof ServerPlayer igniter
                && Combos.isPerkActive(igniter, ComboType.CART)) {
            ServerScheduler.schedule(1, () -> Combos.useCharge(igniter, ComboType.CART));
        }
    }

    /** Mace perk: no fall damage while the dive perk is active. */
    @SubscribeEvent
    static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && Combos.isPerkActive(player, ComboType.MACE)) {
            event.setCanceled(true);
        }
    }

    // ------------------------------------------------------------------ crossbow perk: homing arrows

    @SubscribeEvent
    static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || event.getLevel().isClientSide()
                || !(event.getEntity() instanceof AbstractArrow arrow) || arrow instanceof ThrownTrident
                || !(arrow.getOwner() instanceof ServerPlayer shooter) || arrowCombo(arrow) != ComboType.CROSSBOW) {
            return;
        }
        if (Combos.useCharge(shooter, ComboType.CROSSBOW)) {
            arrow.setData(ModAttachments.ARROW_FLAGS, arrow.getData(ModAttachments.ARROW_FLAGS) | FLAG_HOMING);
        }
    }

    @SubscribeEvent
    static void onEntityTick(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();
        if (entity.level().isClientSide()) {
            return;
        }
        // hasData first: getData would create the attachment on every entity in the world.
        if (entity instanceof AbstractArrow arrow && arrow.hasData(ModAttachments.ARROW_FLAGS)
                && (arrow.getData(ModAttachments.ARROW_FLAGS) & FLAG_HOMING) != 0) {
            steerArrow(arrow);
        } else if (entity instanceof LivingEntity living && living.hasData(ModAttachments.FROZEN_UNTIL)) {
            tickFrozen(living);
        }
    }

    private static void steerArrow(AbstractArrow arrow) {
        Vec3 velocity = arrow.getDeltaMovement();
        double speed = velocity.length();
        if (speed < 0.3) {
            return; // stuck or spent
        }
        Vec3 heading = velocity.scale(1.0 / speed);
        LivingEntity best = null;
        double bestDot = HOMING_CONE_COS;
        AABB area = arrow.getBoundingBox().expandTowards(heading.scale(HOMING_RANGE)).inflate(4.0);
        for (LivingEntity candidate : arrow.level().getEntitiesOfClass(LivingEntity.class, area,
                e -> e.isAlive() && !e.isSpectator() && e != arrow.getOwner())) {
            Vec3 toTarget = candidate.getBoundingBox().getCenter().subtract(arrow.position());
            double distance = toTarget.length();
            if (distance < 1.0E-3 || distance > HOMING_RANGE) {
                continue;
            }
            double dot = toTarget.scale(1.0 / distance).dot(heading);
            if (dot > bestDot && hasLineOfSight(arrow, candidate)) {
                bestDot = dot;
                best = candidate;
            }
        }
        if (best == null) {
            return;
        }
        Vec3 toBest = best.getBoundingBox().getCenter().subtract(arrow.position()).normalize();
        Vec3 newVelocity = heading.lerp(toBest, HOMING_TURN).normalize().scale(speed);
        arrow.setDeltaMovement(newVelocity);
        arrow.hurtMarked = true; // sync the new direction to clients
    }

    private static boolean hasLineOfSight(Entity from, Entity to) {
        return from.level().clip(new ClipContext(from.position(), to.getBoundingBox().getCenter(),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, from)).getType() == HitResult.Type.MISS;
    }

    // ------------------------------------------------------------------ trident perk: freeze in the air

    /** Trident perk: lifts the pulled target a moment, then freezes it in the air for 2 s. */
    public static void freezeAfterPull(LivingEntity target) {
        freezeInAir(target, FREEZE_DELAY_TICKS, FREEZE_TICKS, false);
    }

    /**
     * Freezes {@code target} where it is after {@code delay} ticks, for {@code ticks} ticks (no
     * gravity, no movement). {@code disarm}: it can't deal damage meanwhile either (parry).
     */
    public static void freezeInAir(LivingEntity target, int delay, int ticks, boolean disarm) {
        if (ticks <= 0) {
            return;
        }
        ServerScheduler.schedule(delay, () -> {
            if (!target.isAlive() || !(target.level() instanceof ServerLevel level)) {
                return;
            }
            target.setData(ModAttachments.FROZEN_UNTIL, level.getGameTime() + ticks);
            target.setNoGravity(true);
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 6, false, false));
            if (disarm) {
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 9, false, false));
            }
            level.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY(0.5), target.getZ(), 20, 0.4, 0.6, 0.4, 0.02);
        });
    }

    private static void tickFrozen(LivingEntity living) {
        long until = living.getData(ModAttachments.FROZEN_UNTIL);
        if (until == 0L) {
            return;
        }
        if (living.level().getGameTime() >= until || !living.isAlive()) {
            living.removeData(ModAttachments.FROZEN_UNTIL);
            living.setNoGravity(false);
            return;
        }
        living.setDeltaMovement(Vec3.ZERO);
        living.hurtMarked = true; // players move client-side: keep sending them zero velocity
    }

    private ComboEvents() {}
}
