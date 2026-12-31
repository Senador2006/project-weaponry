package com.betterpvp.trim;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.ServerCombat;
import com.betterpvp.finisher.FinisherManager;
import com.betterpvp.movement.MovementRules;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.PlaneParticleOptions;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModParticles;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Server side of the trim abilities (v1.3.0). The client only says the key was pressed; the server
 * checks the full set or the combination (v1.3.1, {@link TrimLoadout}), the warm-up, the recharge
 * and the player's state, then runs the ability.
 * <ul>
 * <li>Completing a set (the 4th piece) starts a {@code warmupTicks} warm-up before its first use.</li>
 * <li>Taking a piece off, dying or the config switching off ends a running ability at once.</li>
 * <li>The recharge is per pattern and starts when the ability <b>ends</b>; dying doesn't reset it.</li>
 * </ul>
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class ServerTrims {

    public static TrimState state(ServerPlayer player) {
        return player.getData(ModAttachments.TRIMS);
    }

    /** The key (Y): uses the ability of the player's full set, if it can. Returns whether it did. */
    public static boolean activate(ServerPlayer player) {
        if (!TrimAbilities.isEnabled() || !player.isAlive() || player.isSpectator() || FinisherManager.isInFinisher(player)) {
            return false;
        }
        TrimLoadout loadout = TrimLoadout.of(player);
        if (loadout == null) {
            return false;
        }
        TrimAbility ability = loadout.ability();
        if (!ability.isEnabled()) {
            refuse(player, Component.translatable("betterpvp.trim.disabled"));
            return false;
        }
        Component refusal = ability.refusal(player);
        if (refusal != null) {
            refuse(player, refusal);
            return false;
        }
        TrimState state = state(player);
        String id = loadout.id();
        long now = player.level().getGameTime();
        updateSet(player, state, now); // the tick may not have seen a piece put on this same tick
        if (state.isActive()) {
            return false;
        }
        if (now < state.warmupEnd) {
            refuse(player, Component.translatable("betterpvp.trim.warming_up", seconds(state.warmupEnd - now)));
            return false;
        }
        // the first ready charge (most abilities have one)
        int charges = ability.durationTicks() > 0 ? 1 : Math.max(1, ability.charges());
        String charge = null;
        long soonest = Long.MAX_VALUE;
        for (int i = 0; i < charges && charge == null; i++) {
            String key = TrimState.chargeKey(id, i);
            if (now + MovementRules.SERVER_GRACE_TICKS >= state.readyAt(key)) {
                charge = key;
            } else {
                soonest = Math.min(soonest, state.readyAt(key));
            }
        }
        if (charge == null) {
            refuse(player, Component.translatable("betterpvp.trim.recharging", seconds(soonest - now)));
            return false;
        }
        if (ability.isMovement() && !MovementRules.canUseAbilities(player)) {
            return false;
        }
        state.touched.clear();
        state.linked = -1;
        state.finished = false;
        state.refund = false;
        state.running = "";
        if (!ability.activate(player, state)) {
            state.running = "";
            return false;
        }
        castVisual(player, ability);
        // to the player too: its client only asked, it can't know the ability went off
        ServerCombat.broadcastAnimation(player, ability.castAnimation(), true);
        int duration = ability.durationTicks();
        if (duration > 0) {
            state.active = id;
            state.activeStart = now;
            state.activeEnd = now + duration;
        } else {
            startCooldown(state, charge, ability, now);
        }
        player.syncData(ModAttachments.TRIMS);
        return true;
    }

    /** Ends the running ability (if any) and starts its recharge. */
    public static void end(ServerPlayer player) {
        TrimState state = state(player);
        if (!state.isActive()) {
            return;
        }
        String id = state.active;
        TrimAbility ability = TrimAbilities.byId(id);
        state.active = "";
        if (ability != null) {
            ability.end(player, state);
            if (state.refund) {
                state.cooldowns.remove(id); // won it back (the Horse Gambler's duel)
            } else {
                startCooldown(state, id, ability, player.level().getGameTime());
            }
        }
        state.running = "";
        state.touched.clear();
        state.linked = -1;
        state.finished = false;
        state.refund = false;
        player.syncData(ModAttachments.TRIMS);
    }

    /** Whether {@code player} is running the ability of {@code pattern} now. */
    public static boolean isActive(ServerPlayer player, ResourceKey<TrimPattern> pattern) {
        return state(player).isActive(pattern.identifier().toString());
    }

    /** Whether {@code player} is running the ability of the combination {@code combo} ("betterpvp:inferno") now. */
    public static boolean isActive(ServerPlayer player, String combo) {
        return state(player).isActive(combo);
    }

    private static void startCooldown(TrimState state, String id, TrimAbility ability, long now) {
        int ticks = ability.cooldownTicks();
        state.cooldowns.put(id, new TrimState.Cooldown(now + ticks, ticks));
    }

    // ------------------------------------------------------------------ ticking

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            tick(player);
        }
    }

    /** One server tick of {@code player}'s trims (public for the GameTests, whose mock players may not tick). */
    public static void tick(ServerPlayer player) {
        TrimState state = state(player);
        long now = player.level().getGameTime();
        updateSet(player, state, now);
        if (!state.isActive()) {
            return;
        }
        TrimAbility ability = TrimAbilities.byId(state.active);
        if (ability == null || !TrimAbilities.isEnabled() || !ability.isEnabled() || !player.isAlive()
                || !state.active.equals(state.lastSet) || now >= state.activeEnd || state.finished) {
            end(player);
            return;
        }
        ability.tick(player, state, (int) (now - state.activeStart));
        if (state.finished) {
            end(player);
        }
    }

    /**
     * Notices a set or combination put on or taken off. A new one starts the warm-up; losing it ends
     * the running ability (the tick does that). The one worn at login is ready at once.
     */
    private static void updateSet(ServerPlayer player, TrimState state, long now) {
        TrimLoadout loadout = TrimLoadout.of(player);
        String id = loadout == null ? "" : loadout.id();
        if (!state.seen) {
            state.seen = true;
            state.lastSet = id;
            state.warmupEnd = 0L;
            player.syncData(ModAttachments.TRIMS);
        } else if (!id.equals(state.lastSet)) {
            state.lastSet = id;
            if (!id.isEmpty()) {
                state.warmupEnd = now + TrimAbilities.warmupTicks();
            }
            player.syncData(ModAttachments.TRIMS);
        }
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            end(player);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            end(player);
        }
    }

    // ------------------------------------------------------------------ feedback

    private static void refuse(ServerPlayer player, Component message) {
        player.sendOverlayMessage(message.copy().withStyle(ChatFormatting.GRAY));
    }

    private static String seconds(long ticks) {
        return String.valueOf((ticks + 19) / 20);
    }

    /**
     * The magic circle on the ground and the ability's symbol over the head, in the color of the
     * chestplate trim's material (v1.4.0), and the cast sound. The ability draws the rest.
     */
    private static void castVisual(ServerPlayer player, TrimAbility ability) {
        ServerLevel level = player.level();
        int color = TrimSets.color(player);
        TrimVisuals.circle(level, player.position(), 1.7, color);
        TrimVisuals.symbol(level, player, ability.symbol(), TrimVisuals.paler(color, 0.25), 0.4);
        LegendaryEffects.circle(level, new PlaneParticleOptions(ModParticles.TRIM_MOTE.get(), 0.0F, 0.0F, 0.0F, 0.1F, color), player.position().add(0.0, 0.1, 0.0),
                1.3, 18, -0.02, 0.09);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 0.7F, 1.4F);
    }

    private ServerTrims() {}
}
