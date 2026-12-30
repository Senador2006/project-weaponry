package com.betterpvp.trim;

import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * Proteção (Ward, tier IV — the ancient city, the protective side of the sculk; the Silêncio is
 * the side that attacks): "Égide Ancestral". A <b>dome</b> of {@code ward.radius} around the
 * player for {@code ward.durationTicks}; it doesn't move. Projectiles from outside don't get in,
 * the player has Resistance III while inside, enemies that come in are pushed back once and slowed.
 * Defense: hold the altar, heal behind it, fall back. The recharge starts when it falls.
 */
public final class WardAbility implements TrimAbility {
    @Override
    public int tier() {
        return 4;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_GUARD;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.SHIELD;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.WARD;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.WARD_DURATION.getAsInt() : 160;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        double radius = ServerConfig.SPEC.isLoaded() ? ServerConfig.WARD_RADIUS.get() : 4.0;
        float health = (float) (ServerConfig.SPEC.isLoaded() ? ServerConfig.WARD_HEALTH.get() : 40.0);
        WardDome dome = WardDome.raise(player.level(), player, player.position(), radius, durationTicks() + 5, health);
        state.linked = dome.getId();
        dome.shelter(player.level(), player); // covered from the first tick
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        if (!(player.level().getEntity(state.linked) instanceof WardDome dome) || dome.isRemoved()) {
            state.finished = true; // broken: the recharge starts now
        }
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        if (player.level().getEntity(state.linked) instanceof WardDome dome) {
            dome.collapse();
        }
    }
}
