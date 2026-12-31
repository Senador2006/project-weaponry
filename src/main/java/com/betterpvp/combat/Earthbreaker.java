package com.betterpvp.combat;

import java.util.List;

import com.betterpvp.BetterPvP;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.finisher.FinisherManager;
import com.betterpvp.item.EarthbreakerItem;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModParticles;
import com.betterpvp.util.ParticleBurst;
import com.betterpvp.util.ServerScheduler;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Rompe-Terra (v0.4.0), everything but the item's own numbers ({@link EarthbreakerItem}):
 *
 * <ul>
 * <li><b>Two hands</b>, like the Lâmina do Abismo (the off hand is emptied and {@code F} can't fill
 * it: {@link WeaponRules#isTwoHanded}, handled in {@link AbyssBlade}).</li>
 * <li><b>Passive</b>: its hits ignore {@code earthbreaker.armorIgnore} of the target's armor; no
 * knockback while charging the heavy attack ({@link WeaponRules#updateAttributeModifiers}).</li>
 * <li><b>Terremoto</b> (heavy attack on {@code G}): slams the ground; everyone within
 * {@code earthbreaker.quakeRadius} takes the heavy hit and is thrown up. At full charge it first
 * disables everyone's shields.</li>
 * <li><b>Tremor</b> ({@link ComboType#EARTHBREAKER}, not interruptible): hits that land; a Terremoto
 * that hits anyone counts 2.</li>
 * <li><b>Abalo</b> (the perk, one use): the next Terremoto reaches twice as far and stuns.</li>
 * <li><b>Costs</b>: slower movement while held (the item) and a double Dash cooldown
 * ({@link com.betterpvp.movement.MovementRules#dashCooldown}).</li>
 * <li><b>No finisher</b>, like every special weapon.</li>
 * </ul>
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class Earthbreaker {
    /** Any value above the weapon's cooldown means a full-strength swing (as in ServerCombat). */
    private static final int FULL_ATTACK_STRENGTH = 1000;
    /** A charge at least this full is a "full charge" (the client's last tick can round below 1). */
    public static final float FULL_CHARGE = 0.999F;
    /** How far above or below the player a target can stand and still feel the Terremoto. */
    private static final double QUAKE_HEIGHT = 2.5;

    public static boolean isEarthbreaker(ItemStack stack) {
        return stack.getItem() instanceof EarthbreakerItem;
    }

    public static boolean holds(Player player) {
        return isEarthbreaker(player.getMainHandItem());
    }

    // ------------------------------------------------------------------ passive

    /** Its own hits (the Terremoto's too) go through part of the armor. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide() || !(event.getSource().getEntity() instanceof Player attacker)
                || event.getSource().getDirectEntity() != attacker || !holds(attacker)) {
            return;
        }
        float keep = 1.0F - ServerConfig.EARTHBREAKER_ARMOR_IGNORE.get().floatValue();
        event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> reduction * keep);
    }

    // ------------------------------------------------------------------ Tremor

    /** A hit that lands counts 1 (the Terremoto's targets are counted by the Terremoto itself). */
    @SubscribeEvent
    static void onDamageDealt(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (victim.level().isClientSide() || !(source.getEntity() instanceof ServerPlayer attacker) || attacker == victim
                || source.getDirectEntity() != attacker || !holds(attacker) || FinisherManager.isInFinisher(attacker)
                || attacker.getData(ModAttachments.COMBAT).quaking || event.getHealthDamage() <= 0.0F) {
            return;
        }
        countHits(attacker, victim, 1);
    }

    private static void countHits(ServerPlayer player, LivingEntity target, int hits) {
        if (Combos.isPerkActive(player, ComboType.EARTHBREAKER)) {
            return; // the Abalo is waiting for the next Terremoto
        }
        for (int i = 0; i < hits; i++) {
            Combos.hit(player, ComboType.EARTHBREAKER, target);
        }
        if (Combos.isPerkActive(player, ComboType.EARTHBREAKER)) {
            player.sendOverlayMessage(Component.translatable("betterpvp.earthbreaker.abalo").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        }
    }

    // ------------------------------------------------------------------ Terremoto

    /**
     * Terremoto (heavy attack on {@code G}): a full-strength hit, times the heavy {@code multiplier},
     * on everyone around, who is then thrown up. {@code charge} 1 (full) disables their shields
     * first. Called by ServerCombat when the charge is released.
     */
    public static void quake(ServerPlayer player, float multiplier, float charge) {
        ServerLevel level = player.level();
        boolean abalo = Combos.isPerkActive(player, ComboType.EARTHBREAKER);
        double radius = ServerConfig.EARTHBREAKER_QUAKE_RADIUS.get()
                * (abalo ? ServerConfig.EARTHBREAKER_ABALO_RADIUS.get() : 1.0);
        boolean full = charge >= FULL_CHARGE;
        double launch = ServerConfig.EARTHBREAKER_QUAKE_LAUNCH.get();
        int stun = abalo ? ServerConfig.EARTHBREAKER_ABALO_STUN_TICKS.getAsInt() : 0;

        CombatState state = player.getData(ModAttachments.COMBAT);
        LivingEntity first = null;
        state.quaking = true;
        try {
            for (LivingEntity target : around(player, radius)) {
                if (full) {
                    disableShield(level, target);
                }
                player.attackStrengthTicker = FULL_ATTACK_STRENGTH;
                state.pendingDamageMultiplier = multiplier;
                float before = target.getHealth();
                player.attack(target);
                if (target.getHealth() < before && first == null) {
                    first = target;
                }
                // The ground throws them up (blocked or not): only a little sideways push is kept.
                Vec3 motion = target.getDeltaMovement();
                target.setDeltaMovement(motion.x * 0.5, Math.max(motion.y, 0.0) + launch, motion.z * 0.5);
                target.hurtMarked = true;
                if (stun > 0) {
                    Stun.apply(target, stun);
                }
            }
        } finally {
            state.pendingDamageMultiplier = 1.0F;
            state.quaking = false;
        }
        if (abalo) {
            Combos.useCharge(player, ComboType.EARTHBREAKER);
        } else if (first != null) {
            countHits(player, first, 2);
        }
        effects(player, radius, abalo);
    }

    /** Everyone alive around {@code player}, within {@code radius} (horizontally) and near its height. */
    static List<LivingEntity> around(ServerPlayer player, double radius) {
        return player.level().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(radius + 1.0, QUAKE_HEIGHT, radius + 1.0),
                e -> e != player && e.isAlive() && !e.isSpectator() && !player.isAlliedTo(e)
                        && !(e instanceof ArmorStand stand && stand.isMarker())
                        && Math.abs(e.getY() - player.getY()) <= QUAKE_HEIGHT
                        && e.position().subtract(player.position()).horizontalDistance() - e.getBbWidth() / 2.0 <= radius);
    }

    /** The shield (or anything that blocks) {@code target} holds up, disabled like an axe does, but longer. */
    private static void disableShield(ServerLevel level, LivingEntity target) {
        int ticks = ServerConfig.EARTHBREAKER_QUAKE_SHIELD_TICKS.getAsInt();
        ItemStack using = target.getUseItem();
        BlocksAttacks blocks = using.get(DataComponents.BLOCKS_ATTACKS);
        if (ticks > 0 && blocks != null) {
            blocks.disable(level, target, ticks / 20.0F, using);
        }
    }

    private static void effects(ServerPlayer player, double radius, boolean abalo) {
        ServerLevel level = player.level();
        BlockPos below = player.blockPosition().below();
        BlockState ground = level.getBlockState(below);
        if (ground.isAir()) {
            ground = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState();
        }
        BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, ground);
        Vec3 feet = player.position();
        LegendaryEffects.onGround(level, ModParticles.QUAKE_CRACK.get(), feet, radius);
        LegendaryEffects.shockRing(level, feet, radius, LegendaryEffects.AMBER, 0);
        // The ground breaks in a wave: a ring of dust every block out to the radius, one block per tick.
        for (int r = 1; r <= radius + 0.01; r++) {
            double ring = r;
            if (r == 1) {
                groundRing(level, dust, feet, ring);
            } else {
                ServerScheduler.schedule(r - 1, () -> groundRing(level, dust, feet, ring));
            }
        }
        // Amber embers out of the cracked ground, more the bigger the quake.
        level.sendParticles(ModParticles.AMBER_EMBER.get(), player.getX(), player.getY() + 0.15, player.getZ(),
                (int) Math.round(10 + radius * (abalo ? 8 : 5)), radius * 0.35, 0.05, radius * 0.35, 0.12);
        if (abalo) {
            LegendaryEffects.shockRing(level, feet, radius, LegendaryEffects.AMBER, 4);
            LegendaryEffects.circle(level, ParticleTypes.DUST_PLUME, feet.add(0.0, 0.2, 0.0), radius * 0.7, 28, 0.06, 0.05);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.2F, 0.6F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS,
                abalo ? 0.8F : 0.4F, 0.5F);
    }

    private static void groundRing(ServerLevel level, BlockParticleOption dust, Vec3 feet, double radius) {
        ParticleBurst ring = ParticleBurst.of(dust, 3, 0.15, 0.05, 0.15, 0.15);
        int points = (int) Math.ceil(radius * 8);
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            ring.at(feet.x + Math.cos(a) * radius, feet.y + 0.1, feet.z + Math.sin(a) * radius);
        }
        ring.send(level);
    }

    private Earthbreaker() {}
}
