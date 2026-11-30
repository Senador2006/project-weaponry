package com.betterpvp.backslot;

import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The back slot in the player's inventory screen, right above the off-hand slot. Takes one
 * weapon or shield (whatever can show on the body, see {@link BackSlot#placeOf}).
 */
public class BackSlotMenuSlot extends Slot {
    /** Inventory screen position: the off-hand slot is at (77, 62). */
    public static final int X = 77;
    public static final int Y = 44;
    private static final Identifier EMPTY_ICON = Identifier.withDefaultNamespace("container/slot/sword");

    public BackSlotMenuSlot(BackSlotContainer container) {
        super(container, 0, X, Y);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return BackSlot.placeOf(stack) != null;
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public Identifier getNoItemIcon() {
        return EMPTY_ICON;
    }
}
