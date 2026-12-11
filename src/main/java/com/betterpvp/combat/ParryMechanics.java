package com.betterpvp.combat;

import com.betterpvp.BetterPvP;
import com.betterpvp.combo.ComboEvents;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.finisher.FinisherManager;
import com.betterpvp.network.ParryHitPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModSounds;
import com.betterpvp.util.ServerScheduler;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Parry (docs/DESIGN.md §10.16), with any weapon or none: the parry key opens a short window.
 * A melee hit landing inside it is cancelled, plays the parry sound and throws the attacker up,
 * frozen in the air; Reload Time 120 s. A window that closes without a hit: Reload Time 60 s.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class ParryMechanics {
    /** How high the attacker is popped before freezing. */
    private static final double LIFT = 0.45;
    private static final int LIFT_TICKS = 5;

    public static boolean isEnabled() {
        return ServerConfig.SPEC.isLoaded() && ServerConfig.PARRY_ENABLED.getAsBoolean();
    }

    public static ParryData data(LivingEntity player) {
        return player.getData(ModAttachments.PARRY);
    }

    /** The parry key was pressed. Returns whether a window opened. */
    public static boolean tryParry(ServerPlayer player) {
        if (!isEnabled() || player.isSpectator() || FinisherManager.isInFinisher(player)) {
            return false;
        }
        ServerLevel level = player.level();
        long now = level.getGameTime();
        ParryData data = data(player);
        if (data.isReloading(now) || data.isWindowOpen(now)) {
            return false;
        }
        int window = ServerConfig.PARRY_WINDOW.getAsInt();
        long end = now + window;
        data.windowEnd = end;
        data.parried = false;
        player.syncData(ModAttachments.PARRY);
        ServerCombat.broadcastAnimation(player, WeaponAnimations.PARRY);
        // The window closes without a hit: a miss.
        ServerScheduler.schedule(window, () -> {
            ParryData current = data(player);
            if (current.windowEnd == end && !current.parried && !player.hasDisconnected()) {
                current.windowEnd = 0;
                startReload(player, current, ServerConfig.PARRY_RELOAD_MISS.getAsInt());
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.PARRY_FAIL.get(),
                        SoundSource.PLAYERS, 0.7F, 1.0F);
            }
        });
        return true;
    }

    private static void startReload(ServerPlayer player, ParryData data, int ticks) {
        data.cooldownEnd = player.level().getGameTime() + ticks;
        data.cooldownTotal = ticks;
        player.syncData(ModAttachments.PARRY);
    }

    /** A melee hit inside the window: cancelled, and the attacker is frozen in the air. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.hasData(ModAttachments.PARRY)) {
            return;
        }
        ServerLevel level = player.level();
        ParryData data = data(player);
        DamageSource source = event.getSource();
        if (!data.isWindowOpen(level.getGameTime()) || data.parried
                || !(source.getEntity() instanceof LivingEntity attacker) || attacker == player
                || source.getDirectEntity() != attacker) {
            return; // only melee hits are parried
        }
        event.setCanceled(true);
        data.parried = true;
        data.windowEnd = 0;
        startReload(player, data, ServerConfig.PARRY_RELOAD_SUCCESS.getAsInt());
        deflect(player, source);
    }

    /**
     * The look and feel of a parry, for {@code source} aimed at {@code player} (whose damage the
     * caller cancels): the sound and sparks, and for a melee hit the hitstop, the attacker popped
     * up and frozen in the air and the Riposte. Other sources (arrows, explosions) just spark. Used
     * by the parry key and by the Olho do Tempo combination (v1.3.2), which parries everything.
     */
    public static void deflect(ServerPlayer player, DamageSource source) {
        ServerLevel level = player.level();
        Entity direct = source.getDirectEntity();
        LivingEntity attacker = source.getEntity() instanceof LivingEntity living && living != player ? living : null;
        Entity from = direct != null && direct != player ? direct : attacker;
        Vec3 between = from == null
                ? player.position().add(0.0, 1.2, 0.0)
                : player.position().add(from.position()).scale(0.5).add(0.0, from == attacker ? 1.2 : 0.4, 0.0);
        level.playSound(null, between.x, between.y, between.z, ModSounds.PARRY_SUCCESS.get(), SoundSource.PLAYERS, 1.2F, 1.0F);
        level.sendParticles(ParticleTypes.CRIT, between.x, between.y, between.z, 20, 0.2, 0.2, 0.2, 0.5);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, between.x, between.y, between.z, 14, 0.3, 0.3, 0.3, 0.2);
        if (attacker == null || direct != attacker) {
            return; // only a melee attacker is frozen
        }
        // Hitstop + impact frame for the parrying player (and the parried one, if a player).
        ParryHitPayload hit = new ParryHitPayload(attacker.getId());
        if (player.connection.hasChannel(hit)) {
            PacketDistributor.sendToPlayer(player, hit);
        }
        if (attacker instanceof ServerPlayer parried && parried.connection.hasChannel(hit)) {
            PacketDistributor.sendToPlayer(parried, hit);
        }

        // Pop the attacker up, then lock it in the air (no damage while frozen: heavy weakness).
        attacker.setDeltaMovement(0.0, LIFT, 0.0);
        attacker.hurtMarked = true;
        ComboEvents.freezeInAir(attacker, LIFT_TICKS, ServerConfig.PARRY_FREEZE.getAsInt(), true);
        // Riposte: the first hit on the frozen attacker is a guaranteed crit.
        Riposte.arm(player, attacker, LIFT_TICKS + ServerConfig.PARRY_FREEZE.getAsInt());
    }

    private ParryMechanics() {}
}
