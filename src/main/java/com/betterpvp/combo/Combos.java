package com.betterpvp.combo;

import com.betterpvp.combo.ComboData.Phase;
import com.betterpvp.config.ComboConfig;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.registry.ModAttachments;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Combo rules. Queries ({@link #isPerkActive}) work on both sides from the synced data;
 * the mutating methods are server only and re-sync the data to the owning player.
 */
public final class Combos {

    public static boolean enabled() {
        return ServerConfig.SPEC.isLoaded() && ServerConfig.COMBOS_ENABLED.getAsBoolean();
    }

    public static ComboData data(Player player) {
        return player.getData(ModAttachments.COMBOS);
    }

    /** Whether {@code type}'s perk is active right now (both sides). */
    public static boolean isPerkActive(Player player, ComboType type) {
        if (!enabled()) {
            return false;
        }
        ComboData data = data(player);
        int i = type.ordinal();
        return data.phase[i] == Phase.PERK
                && player.level().getGameTime() < data.phaseEnd[i]
                && (ComboConfig.get(type).perkCharges().get() == 0 || data.charges[i] > 0);
    }

    // ------------------------------------------------------------------ server

    /** A hit that counts toward {@code type}. Ignored during the perk and the Reload Time. */
    public static void hit(ServerPlayer player, ComboType type, Entity target) {
        if (!enabled() || !countsTarget(type, target)) {
            return;
        }
        ComboData data = data(player);
        int i = type.ordinal();
        if (data.phase[i] != Phase.COUNTING) {
            return;
        }
        ComboConfig.Entry config = ComboConfig.get(type);
        long now = player.level().getGameTime();
        if (data.count[i] > 0 && now - data.lastHit[i] > config.window().get()) {
            data.count[i] = 0;
        }
        data.count[i]++;
        data.lastHit[i] = now;
        if (data.count[i] >= config.hits().get()) {
            startPerk(player, data, type, now);
        }
        sync(player);
    }

    /** Uses one charge of a charge-based perk. Returns false if the perk isn't active. */
    public static boolean useCharge(ServerPlayer player, ComboType type) {
        if (!isPerkActive(player, type)) {
            return false;
        }
        ComboData data = data(player);
        int i = type.ordinal();
        if (data.charges[i] > 0 && --data.charges[i] <= 0) {
            endPerk(player, data, type, player.level().getGameTime());
        }
        sync(player);
        return true;
    }

    /** Ends {@code type}'s perk right away (the Reload Time starts). Used by finishers. */
    public static void endPerkNow(ServerPlayer player, ComboType type) {
        if (!enabled()) {
            return;
        }
        ComboData data = data(player);
        if (data.phase[type.ordinal()] == Phase.PERK) {
            endPerk(player, data, type, player.level().getGameTime());
            sync(player);
        }
    }

    /** Resets the counter of an interruptible combo (damage taken, missed arrow). */
    public static void interrupt(ServerPlayer player, ComboType type) {
        if (!enabled() || !type.interruptible) {
            return;
        }
        ComboData data = data(player);
        int i = type.ordinal();
        if (data.phase[i] == Phase.COUNTING && data.count[i] > 0) {
            data.count[i] = 0;
            sync(player);
        }
    }

    public static void interruptAll(ServerPlayer player) {
        for (ComboType type : ComboType.VALUES) {
            interrupt(player, type);
        }
    }

    /** Timeouts: counter window, perk end, Reload Time end. */
    public static void tick(ServerPlayer player) {
        if (!enabled()) {
            return;
        }
        ComboData data = data(player);
        long now = player.level().getGameTime();
        boolean changed = false;
        for (ComboType type : ComboType.VALUES) {
            int i = type.ordinal();
            switch (data.phase[i]) {
                case COUNTING -> {
                    if (data.count[i] > 0 && now - data.lastHit[i] > ComboConfig.get(type).window().get()) {
                        data.count[i] = 0;
                        changed = true;
                    }
                }
                case PERK -> {
                    if (now >= data.phaseEnd[i]) {
                        endPerk(player, data, type, now);
                        changed = true;
                    }
                }
                case RELOAD -> {
                    if (now >= data.phaseEnd[i]) {
                        data.phase[i] = Phase.COUNTING;
                        data.count[i] = 0;
                        changed = true;
                    }
                }
            }
        }
        if (changed) {
            sync(player);
        }
    }

    private static void startPerk(ServerPlayer player, ComboData data, ComboType type, long now) {
        int i = type.ordinal();
        ComboConfig.Entry config = ComboConfig.get(type);
        data.phase[i] = Phase.PERK;
        data.count[i] = 0;
        data.phaseEnd[i] = now + config.perkTicks().get();
        data.charges[i] = config.perkCharges().get();
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.8F);
        level.sendParticles(ParticleTypes.ENCHANTED_HIT, player.getX(), player.getY(1.0), player.getZ(), 20, 0.4, 0.4, 0.4, 0.3);
        net.minecraft.resources.Identifier flourish = com.betterpvp.combat.WeaponAnimations.perk(type);
        if (flourish != null) {
            com.betterpvp.combat.ServerCombat.broadcastAnimation(player, flourish, true);
        }
    }

    /** Perk over: the Reload Time starts now (it counts from the end of the perk). */
    private static void endPerk(ServerPlayer player, ComboData data, ComboType type, long now) {
        int i = type.ordinal();
        data.phase[i] = Phase.RELOAD;
        data.phaseEnd[i] = now + ComboConfig.get(type).reload().get();
        data.charges[i] = 0;
        data.count[i] = 0;
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_DEACTIVATE,
                SoundSource.PLAYERS, 0.4F, 1.6F);
    }

    private static boolean countsTarget(ComboType type, Entity target) {
        if (type == ComboType.CART || type == ComboType.SPEAR_LUNGE) {
            return true; // TNT minecarts / lunges (no target)
        }
        if (!(target instanceof LivingEntity)) {
            return false;
        }
        return switch (ComboConfig.targets()) {
            case BOTH -> true;
            case PLAYERS_ONLY -> target instanceof Player;
            case MOBS_ONLY -> !(target instanceof Player);
        };
    }

    private static void sync(ServerPlayer player) {
        player.syncData(ModAttachments.COMBOS);
    }

    private Combos() {}
}
