package com.betterpvp.backslot;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * What a player carries on the body (BackSlot, v0.2.0 Etapa G): up to two weapons crossed on the
 * back, a sword or dagger at the waist and a shield on the back. Empty stacks = nothing there.
 */
public record BackItems(ItemStack back1, ItemStack back2, ItemStack waist, ItemStack shield) {
    public static final BackItems EMPTY = new BackItems(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);

    public static final StreamCodec<RegistryFriendlyByteBuf, BackItems> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, BackItems::back1,
            ItemStack.OPTIONAL_STREAM_CODEC, BackItems::back2,
            ItemStack.OPTIONAL_STREAM_CODEC, BackItems::waist,
            ItemStack.OPTIONAL_STREAM_CODEC, BackItems::shield,
            BackItems::new);

    public boolean isEmpty() {
        return back1.isEmpty() && back2.isEmpty() && waist.isEmpty() && shield.isEmpty();
    }

    /** Same items (and components) in the same places; counts don't matter. */
    public boolean sameAs(BackItems other) {
        return ItemStack.isSameItemSameComponents(back1, other.back1) && ItemStack.isSameItemSameComponents(back2, other.back2)
                && ItemStack.isSameItemSameComponents(waist, other.waist) && ItemStack.isSameItemSameComponents(shield, other.shield);
    }
}
