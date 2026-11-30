package com.betterpvp.combat;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.registry.ModSounds;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;

/**
 * Riposte (docs/atualizacoes/v0.2.0, Etapa F): after a successful parry, the first hit on the
 * frozen attacker (a normal attack or a stab) is a guaranteed crit. With Guardião set up it
 * also counts as a counter-attack for its combo.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class Riposte {
    /** Crit multiplier of the riposte (a vanilla crit). */
    public static final float MULTIPLIER = 1.5F;

    /** A parry succeeded: the next hit on {@code attacker} within {@code ticks} is a riposte. */
    public static void arm(ServerPlayer parrier, LivingEntity attacker, int ticks) {
        if (!ServerConfig.PARRY_RIPOSTE.getAsBoolean()) {
            return;
        }
        ParryData data = ParryMechanics.data(parrier);
        data.riposteTarget = attacker.getId();
        data.riposteUntil = parrier.level().getGameTime() + ticks;
        data.ripostePendingTick = -1L;
    }

    /** Whether a hit by {@code player} on {@code target} right now is a riposte. */
    public static boolean isRiposte(Player player, Entity target) {
        if (target == null || !player.hasData(com.betterpvp.registry.ModAttachments.PARRY)) {
            return false;
        }
        ParryData data = ParryMechanics.data(player);
        return data.riposteTarget == target.getId() && player.level().getGameTime() < data.riposteUntil;
    }

    /** The riposte landed: used up, with its cue; counts as a Guardião counter-attack. */
    public static void landed(ServerPlayer player, LivingEntity target) {
        ParryData data = ParryMechanics.data(player);
        data.riposteTarget = -1;
        data.riposteUntil = 0L;
        data.ripostePendingTick = -1L;
        ServerLevel level = player.level();
        level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.PARRY_RIPOSTE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.ENCHANTED_HIT, target.getX(), target.getY(0.6), target.getZ(), 16, 0.3, 0.4, 0.3, 0.3);
        TrainingDummy.annotate(target, Component.translatable("betterpvp.parry.riposte").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
        if (WeaponRules.isGuardian(player)) {
            DuoMechanics.onCounterHit(player, target);
        }
    }

    // ------------------------------------------------------------------ normal attacks

    @SubscribeEvent
    static void onAttack(AttackEntityEvent event) {
        if (!event.isCanceled() && event.getEntity() instanceof ServerPlayer player && isRiposte(player, event.getTarget())) {
            ParryMechanics.data(player).ripostePendingTick = player.level().getGameTime();
        }
    }

    private static boolean pending(Player player, Entity target) {
        return isRiposte(player, target) && ParryMechanics.data(player).ripostePendingTick == player.level().getGameTime();
    }

    @SubscribeEvent
    static void onCriticalHit(CriticalHitEvent event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide() && pending(player, event.getTarget())) {
            event.setCriticalHit(true);
            event.setDamageMultiplier(Math.max(MULTIPLIER, event.getDamageMultiplier()));
        }
    }

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        if (event.getHealthDamage() > 0.0F && event.getSource().getEntity() instanceof ServerPlayer player
                && event.getSource().getDirectEntity() == player && pending(player, event.getEntity())) {
            landed(player, event.getEntity());
        }
    }

    private Riposte() {}
}
