package com.betterpvp.gadget;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * A gadget that can go in the Bolsa de Combate (v1.1.0) and be thrown from it with the key: the
 * effect throwables and the Flint Darts. {@link #throwFrom} is the same throw as the right button,
 * without taking anything from the player's hands (the bag spends the item itself).
 */
public interface BagGadget {
    /**
     * Server: throws one {@code stack} from {@code player} where it looks, with the sound and the
     * recharge. The recharge and the on/off switch were checked by the caller.
     */
    void throwFrom(ServerLevel level, Player player, ItemStack stack);

    /** How the arm throws it (v1.4.0): swung low, unless the gadget says otherwise. */
    default net.minecraft.resources.Identifier throwGesture() {
        return com.betterpvp.combat.WeaponAnimations.THROW_UNDER;
    }
}
