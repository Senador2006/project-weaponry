package com.betterpvp.gadget;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.betterpvp.registry.ModTags;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

/**
 * What a Bolsa de Combate holds (v1.1.0, the {@code betterpvp:combat_bag} component): up to
 * {@link #SLOTS} stacks of gadgets ({@code #betterpvp:combat_bag_gadgets}), and which one the key
 * throws. Immutable: every change makes a new one.
 */
public record CombatBag(List<ItemStackTemplate> items, int selected) {
    /** Stacks a bag holds: three gadgets in one hotbar slot. */
    public static final int SLOTS = 3;
    public static final CombatBag EMPTY = new CombatBag(List.of(), 0);

    public static final Codec<CombatBag> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStackTemplate.CODEC.sizeLimitedListOf(SLOTS).fieldOf("items").forGetter(CombatBag::items),
            Codec.intRange(0, SLOTS - 1).optionalFieldOf("selected", 0).forGetter(CombatBag::selected)).apply(i, CombatBag::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, CombatBag> STREAM_CODEC = StreamCodec.composite(
            ItemStackTemplate.STREAM_CODEC.apply(ByteBufCodecs.list(SLOTS)), CombatBag::items,
            ByteBufCodecs.VAR_INT, CombatBag::selected,
            CombatBag::new);

    public CombatBag {
        items = List.copyOf(items);
        selected = items.isEmpty() ? 0 : Math.floorMod(selected, items.size());
    }

    /** Whether {@code stack} can go in a bag at all: the throwable gadgets. */
    public static boolean canHold(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ModTags.COMBAT_BAG_GADGETS) && stack.getItem() instanceof BagGadget;
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    /** The gadget the key throws, or null when the bag is empty. */
    public @Nullable ItemStackTemplate selectedItem() {
        return items.isEmpty() ? null : items.get(selected);
    }

    /** The next gadget becomes the selected one. */
    public CombatBag cycle() {
        return items.size() < 2 ? this : new CombatBag(items, selected + 1);
    }

    /**
     * How many of {@code stack} fit: first on top of the same gadget, then as a new stack if a slot
     * is free. Nothing for what a bag can't hold.
     */
    public int room(ItemStack stack) {
        if (!canHold(stack)) {
            return 0;
        }
        for (ItemStackTemplate item : items) {
            if (same(item, stack)) {
                return Math.max(0, stack.getMaxStackSize() - item.count());
            }
        }
        return items.size() < SLOTS ? stack.getMaxStackSize() : 0;
    }

    /** The bag with up to {@code count} of {@code stack} added ({@link #room} says how many fit). */
    public CombatBag insert(ItemStack stack, int count) {
        if (count <= 0) {
            return this;
        }
        List<ItemStackTemplate> list = new ArrayList<>(items);
        for (int i = 0; i < list.size(); i++) {
            if (same(list.get(i), stack)) {
                list.set(i, list.get(i).withCount(list.get(i).count() + count));
                return new CombatBag(list, selected);
            }
        }
        list.add(ItemStackTemplate.fromNonEmptyStack(stack.copyWithCount(count)));
        return new CombatBag(list, items.isEmpty() ? 0 : selected);
    }

    /** The bag with one fewer of the selected gadget (its stack goes away at 0). */
    public CombatBag spendSelected() {
        if (items.isEmpty()) {
            return this;
        }
        List<ItemStackTemplate> list = new ArrayList<>(items);
        ItemStackTemplate item = list.get(selected);
        if (item.count() <= 1) {
            list.remove(selected);
            return new CombatBag(list, selected); // the next one slides into the selected place
        }
        list.set(selected, item.withCount(item.count() - 1));
        return new CombatBag(list, selected);
    }

    /** The bag without its last stack (taken out by hand). */
    public CombatBag removeLast() {
        if (items.isEmpty()) {
            return this;
        }
        List<ItemStackTemplate> list = new ArrayList<>(items);
        list.removeLast();
        return new CombatBag(list, selected);
    }

    private static boolean same(ItemStackTemplate item, ItemStack stack) {
        return ItemStack.isSameItemSameComponents(item.create(), stack);
    }
}
