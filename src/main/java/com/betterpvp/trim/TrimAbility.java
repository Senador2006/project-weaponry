package com.betterpvp.trim;

import org.jspecify.annotations.Nullable;

import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * The active ability of one trim pattern (v1.3.0). The server calls {@link #activate} when the
 * player presses the key with a full set; an ability with a duration then gets {@link #tick} every
 * tick and {@link #end} once (time up, a piece taken off, death, the config switched off). The
 * recharge starts when it ends.
 */
public interface TrimAbility {
    /** Tier I to V (Comum to Lendário): only for the tooltip and the guide. */
    int tier();

    /** The trim's own switch and recharge in the config. */
    ServerConfig.TrimToggle config();

    /**
     * Uses the ability. Returns false when it couldn't happen (no room, no target...): then nothing
     * starts and the recharge isn't spent.
     */
    boolean activate(ServerPlayer player, TrimState state);

    /** How long it lasts, in ticks; 0 = instant (the recharge starts right away). */
    default int durationTicks() {
        return 0;
    }

    /**
     * How long it lasts as the guide shows it (v1.3.3): {@link #durationTicks} unless that one also
     * counts a wait (the Horse Gambler's pick and bets); -1 = it depends (the Copycat's copy).
     */
    default int shownDurationTicks() {
        return durationTicks();
    }

    /** Every tick while it lasts; {@code age} counts from 0 (the activation tick). */
    default void tick(ServerPlayer player, TrimState state, int age) {
    }

    /** Once, when it ends for any reason: take back what it gave. */
    default void end(ServerPlayer player, TrimState state) {
    }

    /** The gesture that casts it (v1.4.0): one of the {@code TRIM_*} of {@link WeaponAnimations}. */
    default Identifier castAnimation() {
        return WeaponAnimations.TRIM_CAST;
    }

    /** The symbol that shows over the player as it goes off (v1.4.0). */
    default TrimSymbol symbol() {
        return TrimSymbol.STAR;
    }

    /** Why {@code player} may not use it at all (a combination only some can use), or null. */
    default @Nullable Component refusal(ServerPlayer player) {
        return null;
    }

    default boolean isEnabled() {
        return !ServerConfig.SPEC.isLoaded() || config().enabled.getAsBoolean();
    }

    default int cooldownTicks() {
        return ServerConfig.SPEC.isLoaded() ? config().cooldownTicks.getAsInt() : 900;
    }

    /**
     * How many uses can be stored (the Explorador has 2): each one recharges on its own. Only for
     * instant abilities ({@link #durationTicks} 0).
     */
    default int charges() {
        return 1;
    }

    /** Whether the movement rules (Stunned, Entangled...) block it: only the abilities that move the player. */
    default boolean isMovement() {
        return false;
    }
}
