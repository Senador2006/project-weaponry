package com.betterpvp.combat;

import java.util.Comparator;
import java.util.Optional;

import com.betterpvp.BetterPvP;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.finisher.FinisherManager;
import com.betterpvp.item.ThunderHammerItem;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModParticles;
import com.betterpvp.util.ParticleBurst;
import com.betterpvp.util.ServerScheduler;

import net.minecraft.ChatFormatting;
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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Martelo do Trovão (v0.4.0), everything but the item's own numbers ({@link ThunderHammerItem}):
 *
 * <ul>
 * <li><b>Raio</b> (right click, instead of the mace's chain): a bolt falls on the enemy closest to
 * the crosshair ({@code thunderHammer.aimAngle}) within {@code thunderHammer.strikeRange}, in line
 * of sight. Its own damage ({@code betterpvp:thunder_strike}, through armor) and <b>no debuff</b>: the bolt is only
 * a visual, so no fire, no mob conversion (pig, villager, creeper, mooshroom) and nothing on the
 * ground burns. With no target it doesn't strike and the cooldown doesn't start.</li>
 * <li><b>Tempestade</b> ({@link ComboType#THUNDER_HAMMER}, not interruptible): hits with the hammer
 * and Raios that strike, 1 each.</li>
 * <li><b>Ira do Trovão</b> (the perk, one use): the next Raio charges for a moment (the hammer goes
 * up, sparks come down to it), then calls a barrage of bolts, each one falling where the target is
 * at that moment, through armor and its hurt cooldown, also striking the enemies around it. Switching items while it charges cancels it and
 * keeps the perk; taking damage doesn't.</li>
 * <li><b>No finisher</b>, like every special weapon.</li>
 * </ul>
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class ThunderHammer {
    public static final ResourceKey<DamageType> STRIKE_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(BetterPvP.MODID, "thunder_strike"));
    /** The bolt "comes from" this high above the target, so a shield held up in front doesn't block it. */
    private static final double SKY_HEIGHT = 30.0;

    public static boolean isThunderHammer(ItemStack stack) {
        return stack.getItem() instanceof ThunderHammerItem;
    }

    public static boolean holds(Player player) {
        return isThunderHammer(player.getMainHandItem());
    }

    // ------------------------------------------------------------------ Tempestade

    /** A hit with the hammer that lands counts 1 (the Raio counts its own). */
    @SubscribeEvent
    static void onDamageDealt(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (victim.level().isClientSide() || !(source.getEntity() instanceof ServerPlayer attacker) || attacker == victim
                || source.getDirectEntity() != attacker || !holds(attacker) || FinisherManager.isInFinisher(attacker)
                || event.getHealthDamage() <= 0.0F) {
            return;
        }
        LegendaryEffects.scatter(attacker.level(), ModParticles.THUNDER_ARC.get(), victim, 3, 0.08);
        countHit(attacker, victim);
    }

    private static void countHit(ServerPlayer player, LivingEntity target) {
        if (Combos.isPerkActive(player, ComboType.THUNDER_HAMMER)) {
            return; // the Ira do Trovão is waiting for the next Raio
        }
        Combos.hit(player, ComboType.THUNDER_HAMMER, target);
        if (Combos.isPerkActive(player, ComboType.THUNDER_HAMMER)) {
            player.sendOverlayMessage(Component.translatable("betterpvp.thunder_hammer.ira").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        }
    }

    // ------------------------------------------------------------------ Raio

    /** Right click with the hammer (the client asked): the Raio, or the Ira do Trovão with the perk on. */
    public static void strike(ServerPlayer player) {
        ItemStack hammer = player.getMainHandItem();
        CombatState state = player.getData(ModAttachments.COMBAT);
        if (!isThunderHammer(hammer) || player.isSpectator() || player.getCooldowns().isOnCooldown(hammer) || state.thunderCharging) {
            return;
        }
        LivingEntity target = findTarget(player, ServerConfig.THUNDER_STRIKE_RANGE.get(), ServerConfig.THUNDER_AIM_ANGLE.get());
        if (target == null) {
            player.sendOverlayMessage(Component.translatable("betterpvp.thunder_hammer.no_target").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (Combos.isPerkActive(player, ComboType.THUNDER_HAMMER)) {
            charge(player, target);
            return;
        }
        boolean hit = bolt(player, target, ServerConfig.THUNDER_STRIKE_DAMAGE.get().floatValue(), false);
        player.getCooldowns().addCooldown(hammer, ServerConfig.THUNDER_STRIKE_COOLDOWN.getAsInt());
        hammer.hurtAndBreak(1, player, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        if (hit) {
            countHit(player, target);
        }
    }

    /**
     * The enemy the Raio falls on: the one closest to the crosshair inside the aim cone (a crosshair
     * right on its body counts as dead centre), within {@code range}, in line of sight.
     */
    public static LivingEntity findTarget(ServerPlayer player, double range, double aimDegrees) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F).normalize();
        Vec3 end = eye.add(look.scale(range));
        double maxCos = Math.cos(Math.toRadians(aimDegrees));
        AABB area = player.getBoundingBox().expandTowards(look.scale(range)).inflate(range * Math.tan(Math.toRadians(aimDegrees)) + 1.0);
        return player.level().getEntitiesOfClass(LivingEntity.class, area, e -> isEnemy(player, e)).stream()
                .filter(e -> e.distanceTo(player) <= range + e.getBbWidth())
                .map(e -> {
                    Optional<Vec3> onBody = e.getBoundingBox().inflate(0.1).clip(eye, end);
                    Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
                    double cos = onBody.isPresent() ? 1.0 : to.normalize().dot(look);
                    return new Object[] {e, cos};
                })
                .filter(pair -> (double) pair[1] >= maxCos && player.hasLineOfSight((LivingEntity) pair[0]))
                .max(Comparator.<Object[]>comparingDouble(pair -> (double) pair[1])
                        .thenComparingDouble(pair -> -((LivingEntity) pair[0]).distanceToSqr(player)))
                .map(pair -> (LivingEntity) pair[0])
                .orElse(null);
    }

    private static boolean isEnemy(ServerPlayer player, LivingEntity e) {
        return e != player && e.isAlive() && !e.isSpectator() && !player.isAlliedTo(e)
                && !(e instanceof ArmorStand stand && stand.isMarker());
    }

    /**
     * A bolt on {@code target}: the vanilla bolt as a visual only (no fire, no conversion), then the
     * hammer's own damage. {@code throughCooldown}: ignores the target's hurt cooldown (the barrage).
     * Returns whether it hurt.
     */
    public static boolean bolt(ServerPlayer owner, LivingEntity target, float damage, boolean throughCooldown) {
        ServerLevel level = owner.level();
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
        if (bolt != null) {
            bolt.setVisualOnly(true);
            bolt.snapTo(target.getX(), target.getY(), target.getZ());
            level.addFreshEntity(bolt);
        }
        // Where it falls: arcs crawling over the target, a ring on the ground and sparks running out along it.
        LegendaryEffects.scatter(level, ModParticles.THUNDER_ARC.get(), target, 9, 0.1);
        LegendaryEffects.shockRing(level, target.position(), 2.2, LegendaryEffects.THUNDER, 0);
        LegendaryEffects.circle(level, ParticleTypes.ELECTRIC_SPARK, target.position().add(0.0, 0.15, 0.0), 0.5, 14, 1.6, 0.25);
        if (damage <= 0.0F) {
            return false;
        }
        DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(STRIKE_DAMAGE),
                null, owner, target.position().add(0.0, SKY_HEIGHT, 0.0));
        if (throughCooldown) {
            target.invulnerableTime = 0;
        }
        boolean hurt = target.hurtServer(level, source, damage);
        if (hurt) {
            TrainingDummy.annotate(target, Component.translatable("betterpvp.thunder_hammer.strike").withStyle(ChatFormatting.AQUA));
        }
        return hurt;
    }

    // ------------------------------------------------------------------ Ira do Trovão

    /** The perk: charges, then calls the barrage on {@code target}. */
    private static void charge(ServerPlayer player, LivingEntity target) {
        CombatState state = player.getData(ModAttachments.COMBAT);
        state.thunderCharging = true;
        int chargeTicks = ServerConfig.THUNDER_CHARGE_TICKS.getAsInt();
        int slot = player.getInventory().getSelectedSlot();
        ServerCombat.broadcastAnimation(player, WeaponAnimations.THUNDER_HAMMER_CHARGE, true);
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.6F, 1.6F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.8F);
        for (int t = 1; t < chargeTicks; t += 2) {
            ServerScheduler.schedule(t, () -> {
                if (state.thunderCharging && !player.isRemoved()) {
                    gather(player);
                }
            });
        }
        ServerScheduler.schedule(chargeTicks, () -> {
            state.thunderCharging = false;
            if (player.isRemoved() || !player.isAlive() || !holds(player) || player.getInventory().getSelectedSlot() != slot) {
                ServerCombat.broadcastAnimation(player, null, true);
                return; // switched items: cancelled, the perk stays
            }
            if (!Combos.useCharge(player, ComboType.THUNDER_HAMMER)) {
                ServerCombat.broadcastAnimation(player, null, true);
                return; // the perk ran out while charging
            }
            ServerCombat.broadcastAnimation(player, null, true);
            player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
            barrage(player, target);
            ItemStack hammer = player.getMainHandItem();
            player.getCooldowns().addCooldown(hammer, ServerConfig.THUNDER_STRIKE_COOLDOWN.getAsInt());
            hammer.hurtAndBreak(1, player, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        });
    }

    /** Charging: sparks from all around rush into the raised hammer, which crackles. */
    private static void gather(ServerPlayer player) {
        ServerLevel level = player.level();
        Vec3 head = player.position().add(0.0, 2.7, 0.0);
        ParticleBurst sparks = ParticleBurst.of(ParticleTypes.ELECTRIC_SPARK, 0, 0.0, 0.0, 0.0, 1.0);
        for (int i = 0; i < 7; i++) {
            Vec3 from = new Vec3(level.getRandom().nextGaussian(), level.getRandom().nextGaussian() * 0.6 + 0.3, level.getRandom().nextGaussian())
                    .normalize().scale(1.7);
            sparks.at(head.x + from.x, head.y + from.y, head.z + from.z, -from.x, -from.y, -from.z);
        }
        sparks.send(level);
        level.sendParticles(ModParticles.THUNDER_ARC.get(), head.x, head.y, head.z, 2, 0.22, 0.18, 0.22, 0.0);
    }

    /** An arc jumping from {@code from} to {@code to}. */
    private static void chain(ServerLevel level, LivingEntity from, LivingEntity to) {
        Vec3 a = from.getBoundingBox().getCenter();
        Vec3 b = to.getBoundingBox().getCenter();
        ParticleBurst chain = ParticleBurst.of(ModParticles.THUNDER_ARC.get(), 1, 0.06, 0.06, 0.06, 0.0);
        int steps = Math.max(2, (int) Math.ceil(a.distanceTo(b) / 0.45));
        for (int i = 1; i <= steps; i++) {
            Vec3 p = a.lerp(b, (double) i / steps);
            chain.at(p.x, p.y, p.z);
        }
        chain.send(level);
    }

    /**
     * The barrage: one bolt every {@code barrageIntervalTicks}, each where the target is then; other
     * enemies within {@code barrageSplashRadius} of where it falls are struck too.
     */
    public static void barrage(ServerPlayer player, LivingEntity target) {
        int bolts = ServerConfig.THUNDER_BARRAGE_BOLTS.getAsInt();
        int interval = ServerConfig.THUNDER_BARRAGE_INTERVAL.getAsInt();
        float damage = ServerConfig.THUNDER_BARRAGE_DAMAGE.get().floatValue();
        double range = ServerConfig.THUNDER_BARRAGE_RANGE.get();
        boolean[] over = {false};
        for (int i = 0; i < bolts; i++) {
            Runnable fire = () -> {
                if (over[0]) {
                    return;
                }
                if (player.isRemoved() || target.isRemoved() || !target.isAlive() || target.level() != player.level()
                        || target.distanceTo(player) > range) {
                    over[0] = true; // the target died or got away
                    return;
                }
                bolt(player, target, damage, true);
                double splash = ServerConfig.THUNDER_BARRAGE_SPLASH.get();
                if (splash > 0.0) {
                    for (LivingEntity near : player.level().getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(splash),
                            e -> e != target && isEnemy(player, e) && e.distanceTo(target) <= splash)) {
                        chain(player.level(), target, near);
                        near.invulnerableTime = 0;
                        near.hurtServer(player.level(), new DamageSource(player.level().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
                                .getOrThrow(STRIKE_DAMAGE), null, player, near.position().add(0.0, SKY_HEIGHT, 0.0)), damage);
                    }
                }
            };
            if (i == 0) {
                fire.run();
            } else {
                ServerScheduler.schedule(i * interval, fire);
            }
        }
    }

    private ThunderHammer() {}
}
