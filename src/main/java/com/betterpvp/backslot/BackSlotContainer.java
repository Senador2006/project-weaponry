package com.betterpvp.backslot;

import com.betterpvp.registry.ModAttachments;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The one-item container behind the back slot: reads and writes the player's
 * {@link ModAttachments#BACK_SLOT} attachment (saved with the player). On the client it holds what
 * the inventory menu sync sends.
 */
public final class BackSlotContainer implements Container {
    private final Player player;

    public BackSlotContainer(Player player) {
        this.player = player;
    }

    public Player player() {
        return this.player;
    }

    private ItemStack get() {
        return this.player.getData(ModAttachments.BACK_SLOT);
    }

    private void set(ItemStack stack) {
        this.player.setData(ModAttachments.BACK_SLOT, stack.isEmpty() ? ItemStack.EMPTY : stack);
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        return get().isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot == 0 ? get() : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack stack = getItem(slot);
        if (stack.isEmpty() || count <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack taken = stack.split(count);
        set(stack);
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack stack = getItem(slot);
        if (slot == 0) {
            set(ItemStack.EMPTY);
        }
        return stack;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot == 0) {
            set(stack);
        }
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public void setChanged() {
    }

    @Override
    public boolean stillValid(Player player) {
        return player == this.player;
    }

    @Override
    public void clearContent() {
        set(ItemStack.EMPTY);
    }
}
