package com.betterpvp.swap;

import com.betterpvp.combat.MaceChainEntity;
import com.betterpvp.combat.Stun;
import com.betterpvp.combat.WeaponRules;
import com.betterpvp.config.ComboConfig;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.config.SwapConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.registry.ModEnchantments;
import com.betterpvp.registry.ModSounds;
import com.betterpvp.util.ServerScheduler;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * What each pair's swap hit does (only when its effect fires, see {@link Swaps}): before the
 * attack, on the incoming damage, and after the damage landed. Abordagem's "no crit" is in
 * {@link Swaps#onCriticalHit}.
 */
public final class SwapEffects {
    /** Vanilla shield disable time (axe hit: 5 s). */
    private static final int SHIELD_DISABLE_TICKS = 100;

    /** Right before the attack is resolved. */
    static void beforeHit(SwapPair pair, ServerPlayer attacker, LivingEntity target, SwapData data) {
        if (pair == SwapPair.REAP) {
            // Hooked into the air: no footing to block with, and the dagger finds the back.
            if (target.isBlocking()) {
                target.stopUsingItem();
            }
            com.betterpvp.combat.CombatState state = attacker.getData(com.betterpvp.registry.ModAttachments.COMBAT);
            state.reapTarget = target.getId();
            state.reapTick = attacker.level().getGameTime();
        }
        if (pair == SwapPair.METEOR) {
            // The lunge (or the charge) is worth a fall for the mace smash (vanilla smash needs > 1.5 blocks).
            double fall = Math.min(SwapConfig.meteorMaxFall(), Math.max(1.5, data.pendingPower));
            if (attacker.fallDistance < fall) {
                attacker.fallDistance = fall;
            }
            ServerScheduler.schedule(1, attacker::resetFallDistance); // no fall damage from the borrowed fall
        }
    }

    static void onIncomingDamage(SwapData data, ServerPlayer attacker, LivingEntity victim, LivingIncomingDamageEvent event) {
        SwapPair pair = data.pendingPair;
        switch (pair) {
            case RUPTURE -> {
                // The mace (it has Breach, or the window wouldn't close) ignores part of the armor on top of Breach.
                float keep = (float) (1.0 - SwapConfig.ruptureArmorIgnore());
                event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> reduction * keep);
            }
            case GUARD_BREAK -> {
                Stun.apply(victim, SwapConfig.guardBreakStun());
                keepShieldDown(victim, SHIELD_DISABLE_TICKS - data.pendingElapsed + SwapConfig.guardBreakExtraDisable());
            }
            case BOARDING -> {
                // A full heavy attack without charging.
                int heavySlash = ModEnchantments.level(attacker.level(), ModEnchantments.HEAVY_SLASH, attacker.getMainHandItem());
                event.setAmount(event.getAmount() * WeaponRules.heavyMultiplier(1.0F, heavySlash));
            }
            case METEOR, REACH, REAP -> { }
        }
        // Mace swap hits are capped like the mace dive.
        if (WeaponRules.isMace(attacker.getMainHandItem()) && (pair == SwapPair.RUPTURE || pair == SwapPair.GUARD_BREAK || pair == SwapPair.METEOR)) {
            event.setAmount((float) Math.min(event.getAmount(), ComboConfig.maceDiveDamageCap()));
        }
    }

    /** After the damage landed. */
    static void afterHit(SwapPair pair, ServerPlayer attacker, LivingEntity victim, SwapData data) {
        switch (pair) {
            case METEOR -> {
                ItemStack mace = attacker.getMainHandItem();
                int windBurst = ModEnchantments.level(attacker.level(), Enchantments.WIND_BURST, mace);
                MaceChainEntity.shockwave(attacker.level(), null, attacker, victim.position(), null, windBurst);
            }
            case BOARDING -> {
                float yaw = attacker.getYRot() * Mth.DEG_TO_RAD;
                victim.knockback(ServerConfig.HEAVY_KNOCKBACK.get(), Mth.sin(yaw), -Mth.cos(yaw),
                        attacker.damageSources().playerAttack(attacker), 0.0F);
                attacker.level().playSound(null, victim.getX(), victim.getY(), victim.getZ(), ModSounds.HEAVY_HIT.get(),
                        SoundSource.PLAYERS, 1.1F, 1.0F);
            }
            default -> { }
        }
    }

    /** Quebra-Guarda: the target's shield stays disabled {@code ticks} more. */
    private static void keepShieldDown(LivingEntity victim, int ticks) {
        if (ticks <= 0) {
            return;
        }
        if (victim instanceof TrainingDummy dummy) {
            dummy.extendShieldDisable(ticks);
        } else if (victim instanceof Player player) {
            for (ItemStack stack : new ItemStack[] {player.getOffhandItem(), player.getMainHandItem()}) {
                if (stack.has(DataComponents.BLOCKS_ATTACKS)) {
                    player.getCooldowns().addCooldown(stack, ticks);
                }
            }
        }
    }

    private SwapEffects() {}
}
