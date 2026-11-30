package com.betterpvp.combat;

import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModEnchantments;
import com.betterpvp.registry.ModSounds;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;

/**
 * Uppercut, the scythe's action (v0.3.0, Etapa D): right click hooks the target from below for
 * 110% of a full-strength hit and throws it about 2 blocks up. Cooldown 3 s.
 *
 * <p>Against a raised shield the shield takes the hit, but the blade hooks over its rim and pulls
 * it down: the guard is lowered for 1 s (the shield can't be raised).
 *
 * <p>The Uppercut enchantment (I-III) adds 15% damage and 0.3 blocks of height per level.
 *
 * <p>The Ceifadora's uppercut also makes the target bleed, has a longer cooldown and, with its
 * perk on, throws the Corte Ceifador ({@link GrimReaper}).
 */
public final class Uppercut {
    public static final float DAMAGE_PER_LEVEL = 0.15F;
    public static final double HEIGHT_PER_LEVEL = 0.3;
    /** Vanilla living-entity gravity and vertical drag, to aim the launch height. */
    private static final double GRAVITY = 0.08;
    private static final double DRAG = 0.98;

    /** Scythe in the main hand and the cooldown over ({@code grace} ticks early for the client's prediction). */
    public static boolean canUppercut(Player player, CombatState state, long grace) {
        return WeaponRules.isEnabled()
                && !player.isSpectator()
                && WeaponRules.isScythe(player.getMainHandItem())
                && player.level().getGameTime() + grace >= state.uppercutReadyAt;
    }

    /** The uppercut's cooldown with {@code scythe} (the Ceifadora has its own, longer one). */
    public static int cooldownTicks(ItemStack scythe) {
        return GrimReaper.isGrimReaper(scythe) ? ServerConfig.REAPER_UPPERCUT_COOLDOWN.getAsInt()
                : ServerConfig.SCYTHE_UPPERCUT_COOLDOWN.getAsInt();
    }

    /** The UPPERCUT action from the client: swings and hits whatever the player aims at. */
    public static void perform(ServerPlayer player, long grace) {
        CombatState state = player.getData(ModAttachments.COMBAT);
        if (!canUppercut(player, state, grace)) {
            return;
        }
        ServerLevel level = player.level();
        ItemStack scythe = player.getMainHandItem();
        int cooldown = cooldownTicks(scythe);
        state.uppercutReadyAt = level.getGameTime() + cooldown;
        player.getCooldowns().addCooldown(scythe, cooldown);
        ServerCombat.broadcastAnimation(player, WeaponAnimations.SCYTHE_UPPERCUT);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.SCYTHE_UPPERCUT.get(),
                SoundSource.PLAYERS, 0.9F, 1.0F);
        boolean ambush = Stealth.ambush(player);
        GrimReaper.onUppercut(player); // Corte Ceifador, with the perk on

        LivingEntity target = ServerCombat.findTarget(player, player.entityInteractionRange());
        if (target != null && !com.betterpvp.finisher.FinisherManager.tryScytheFinisher(player, target)) {
            hit(player, target, ambush);
        }
    }

    /** The uppercut landing on {@code target}. */
    public static void hit(ServerPlayer player, LivingEntity target, boolean crit) {
        ServerLevel level = player.level();
        ItemStack scythe = player.getMainHandItem();
        int enchant = ModEnchantments.level(level, ModEnchantments.UPPERCUT, scythe);
        float base = (float) (player.getAttributeValue(Attributes.ATTACK_DAMAGE) * ServerConfig.SCYTHE_UPPERCUT_DAMAGE.get())
                * (1.0F + DAMAGE_PER_LEVEL * enchant);
        if (crit) {
            base *= Stealth.AMBUSH_MULTIPLIER;
        }
        DamageSource source = player.damageSources().playerAttack(player);
        float damage = EnchantmentHelper.modifyDamage(level, scythe, target, source, base);

        boolean wasBlocking = target.isBlocking();
        ItemStack guard = wasBlocking ? target.getUseItem().copy() : ItemStack.EMPTY;
        float healthBefore = target.getHealth();
        CombatState state = player.getData(ModAttachments.COMBAT);
        state.uppercutting = true;
        boolean hurt;
        try {
            hurt = target.hurtServer(level, source, damage);
        } finally {
            state.uppercutting = false;
        }
        boolean blocked = wasBlocking && target.getHealth() >= healthBefore - 1.0E-4F;
        if (blocked) {
            lowerGuard(target, guard);
            return;
        }
        if (!hurt) {
            return;
        }
        launch(target, ServerConfig.SCYTHE_UPPERCUT_LAUNCH.get() + HEIGHT_PER_LEVEL * enchant);
        if (GrimReaper.isGrimReaper(scythe)) {
            Bleeding.apply(target, player); // the Ceifadora's uppercut bleeds
        }
        state.uppercutTarget = target.getId();
        state.uppercutTick = level.getGameTime();
        com.betterpvp.swap.Swaps.open(player, com.betterpvp.swap.SwapPair.REAP, 1.0F, target); // Ceifa
        EnchantmentHelper.doPostAttackEffects(level, target, source);
        player.setLastHurtMob(target);
        scythe.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY(0.3), target.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.5), target.getZ(), 10, 0.2, 0.3, 0.2, 0.3);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_STRONG,
                SoundSource.PLAYERS, 1.0F, 0.9F);
        TrainingDummy.annotate(target, Component.translatable("betterpvp.scythe.uppercut").withStyle(ChatFormatting.GOLD));
    }

    /** Throws {@code target} up so its feet rise about {@code height} blocks. */
    public static void launch(LivingEntity target, double height) {
        Vec3 motion = target.getDeltaMovement();
        target.setDeltaMovement(motion.x * 0.3, launchSpeed(height), motion.z * 0.3);
        target.hurtMarked = true;
        target.resetFallDistance();
    }

    /** Upward speed whose apex (with vanilla gravity and drag) is {@code height} blocks up. */
    public static double launchSpeed(double height) {
        double lo = 0.0;
        double hi = 3.0;
        for (int i = 0; i < 30; i++) {
            double mid = (lo + hi) / 2.0;
            if (apex(mid) < height) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return hi;
    }

    private static double apex(double speed) {
        double y = 0.0;
        double v = speed;
        while (v > 0.0) {
            y += v;
            v = (v - GRAVITY) * DRAG;
        }
        return y;
    }

    /** The blade hooks the shield's rim: it goes down and can't come back up for a moment. */
    public static void lowerGuard(LivingEntity target, ItemStack shield) {
        int ticks = ServerConfig.SCYTHE_UPPERCUT_SHIELD_TICKS.getAsInt();
        target.stopUsingItem();
        if (target instanceof Player blocker && !shield.isEmpty()) {
            blocker.getCooldowns().addCooldown(shield, ticks);
        }
        if (target.level() instanceof ServerLevel level) {
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SHIELD_BREAK.value(),
                    SoundSource.PLAYERS, 0.8F, 1.3F);
        }
        if (target instanceof TrainingDummy dummy) {
            dummy.extendShieldDisable(ticks); // it raises its shield on its own otherwise
        }
        TrainingDummy.annotate(target, Component.translatable("betterpvp.scythe.guard_lowered").withStyle(ChatFormatting.GOLD));
    }

    private Uppercut() {}
}
