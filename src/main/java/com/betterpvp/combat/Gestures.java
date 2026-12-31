package com.betterpvp.combat;

import java.util.function.BiConsumer;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

/**
 * Gestures that aren't blows (v1.4.0): a throw, a weapon drawn from the back. Called by an item's
 * {@code use}, which runs on both sides: whoever throws sees it at once, the others through the server.
 */
public final class Gestures {
    /** Set by the client (ClientNetwork): shows the gesture on the local player. */
    public static BiConsumer<Player, Identifier> local = (player, animation) -> {
    };

    /** {@code player} throws something from {@code hand} with {@code gesture} (one of WeaponAnimations.THROW_*). */
    public static void thrown(Player player, InteractionHand hand, Identifier gesture) {
        Identifier animation = hand == InteractionHand.OFF_HAND ? WeaponAnimations.leftHanded(gesture) : gesture;
        if (player instanceof ServerPlayer serverPlayer) {
            ServerCombat.broadcastAnimation(serverPlayer, animation);
        } else if (player.level().isClientSide()) {
            local.accept(player, animation);
        }
    }

    private Gestures() {}
}
