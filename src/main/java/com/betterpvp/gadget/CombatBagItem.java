package com.betterpvp.gadget;

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import com.betterpvp.combat.ServerCombat;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.registry.ModDataComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Bolsa de Combate (v1.1.0): three stacks of throwable gadgets in one slot. It fills like a vanilla
 * bundle (a gadget clicked onto it goes in, a right click takes the last one out). With the bag in
 * the hotbar or the off hand, the "throw gadget" key throws the selected gadget without changing
 * what's in the hand, and the "next gadget" key picks the next one. The throw is the gadget's own
 * (same recharge, same switch); the server does it, the client only asks.
 */
public class CombatBagItem extends Item {
    public CombatBagItem(Properties properties) {
        super(properties);
    }

    public static CombatBag contents(ItemStack bag) {
        return bag.getOrDefault(ModDataComponents.COMBAT_BAG.get(), CombatBag.EMPTY);
    }

    /** The bag the keys use: the off hand first, then the hotbar from the left. Empty when there's none. */
    public static ItemStack find(Player player) {
        ItemStack off = player.getOffhandItem();
        if (off.getItem() instanceof CombatBagItem) {
            return off;
        }
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.getItem() instanceof CombatBagItem) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** Server, the "throw gadget" key: throws the selected gadget of the player's bag. False when nothing was thrown. */
    public static boolean throwSelected(ServerPlayer player) {
        ItemStack bag = find(player);
        CombatBag contents = contents(bag);
        ItemStackTemplate selected = contents.selectedItem();
        if (bag.isEmpty() || selected == null || player.isSpectator() || Gadgets.refuseIfDisabled(player)) {
            return false;
        }
        ItemStack one = selected.create().copyWithCount(1);
        if (!(one.getItem() instanceof BagGadget gadget) || player.getCooldowns().isOnCooldown(one)) {
            return false;
        }
        gadget.throwFrom((ServerLevel) player.level(), player, one);
        // thrown with the free hand (v1.4.0): the one with the weapon stays ready
        ServerCombat.broadcastAnimation(player, WeaponAnimations.leftHanded(gadget.throwGesture()), true);
        if (!player.hasInfiniteMaterials()) {
            bag.set(ModDataComponents.COMBAT_BAG.get(), contents.spendSelected());
        }
        return true;
    }

    /** Server, the "next gadget" key: the bag's next gadget becomes the selected one. */
    public static void cycle(ServerPlayer player) {
        ItemStack bag = find(player);
        CombatBag contents = contents(bag);
        if (bag.isEmpty() || contents.items().size() < 2) {
            return;
        }
        CombatBag next = contents.cycle();
        bag.set(ModDataComponents.COMBAT_BAG.get(), next);
        ItemStackTemplate selected = next.selectedItem();
        if (selected != null) {
            player.sendOverlayMessage(Component.translatable("betterpvp.combat_bag.selected", selected.create().getHoverName(), selected.count())
                    .withStyle(ChatFormatting.GOLD));
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUNDLE_REMOVE_ONE,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.6F, 1.4F);
    }

    // ------------------------------------------------------------------ filling, like a bundle

    /** The bag on the cursor, clicked on a slot: left puts that slot's gadget in, right takes the last one out into an empty slot. */
    @Override
    public boolean overrideStackedOnOther(ItemStack self, Slot slot, ClickAction clickAction, Player player) {
        if (self.getCount() != 1) {
            return false;
        }
        ItemStack other = slot.getItem();
        CombatBag contents = contents(self);
        if (clickAction == ClickAction.PRIMARY && !other.isEmpty()) {
            int count = Math.min(contents.room(other), other.getCount());
            if (count > 0 && slot.allowModification(player)) {
                ItemStack taken = slot.safeTake(other.getCount(), count, player);
                self.set(ModDataComponents.COMBAT_BAG.get(), contents.insert(taken, taken.getCount()));
                player.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 0.8F + player.level().getRandom().nextFloat() * 0.4F);
            } else {
                player.playSound(SoundEvents.BUNDLE_INSERT_FAIL, 1.0F, 1.0F);
            }
            changed(player);
            return true;
        }
        if (clickAction == ClickAction.SECONDARY && other.isEmpty()) {
            ItemStack last = takeLast(self);
            if (last != null) {
                ItemStack rest = slot.safeInsert(last);
                if (!rest.isEmpty()) {
                    self.set(ModDataComponents.COMBAT_BAG.get(), contents(self).insert(rest, rest.getCount()));
                } else {
                    player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8F, 0.8F + player.level().getRandom().nextFloat() * 0.4F);
                }
            }
            changed(player);
            return true;
        }
        return false;
    }

    /** A gadget on the cursor, clicked on the bag: left puts it in; right with an empty cursor takes the last one out. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack self, ItemStack other, Slot slot, ClickAction clickAction, Player player,
            SlotAccess carriedItem) {
        if (self.getCount() != 1 || !slot.allowModification(player)) {
            return false;
        }
        CombatBag contents = contents(self);
        if (clickAction == ClickAction.PRIMARY && !other.isEmpty()) {
            int count = Math.min(contents.room(other), other.getCount());
            if (count > 0) {
                self.set(ModDataComponents.COMBAT_BAG.get(), contents.insert(other, count));
                other.shrink(count);
                player.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 0.8F + player.level().getRandom().nextFloat() * 0.4F);
            } else {
                player.playSound(SoundEvents.BUNDLE_INSERT_FAIL, 1.0F, 1.0F);
            }
            changed(player);
            return true;
        }
        if (clickAction == ClickAction.SECONDARY && other.isEmpty()) {
            ItemStack last = takeLast(self);
            if (last != null) {
                carriedItem.set(last);
                player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8F, 0.8F + player.level().getRandom().nextFloat() * 0.4F);
            }
            changed(player);
            return true;
        }
        return false;
    }

    private static @Nullable ItemStack takeLast(ItemStack bag) {
        CombatBag contents = contents(bag);
        if (contents.isEmpty()) {
            return null;
        }
        ItemStack last = contents.items().getLast().create();
        bag.set(com.betterpvp.registry.ModDataComponents.COMBAT_BAG.get(), contents.removeLast());
        return last;
    }

    private static void changed(Player player) {
        if (player.containerMenu != null) {
            player.containerMenu.slotsChanged(player.getInventory());
        }
    }

    /** The bag's contents show as a bar, like the bundle's: full when the three stacks are full. */
    @Override
    public boolean isBarVisible(ItemStack stack) {
        return !contents(stack).isEmpty();
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        CombatBag contents = contents(stack);
        float fill = 0.0F;
        for (ItemStackTemplate item : contents.items()) {
            fill += item.count() / (float) Math.max(1, item.create().getMaxStackSize());
        }
        return Math.min(13, Math.round(13.0F * fill / CombatBag.SLOTS));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xC8873C; // leather brown
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        CombatBag contents = contents(stack);
        if (contents.isEmpty()) {
            builder.accept(Component.translatable("betterpvp.combat_bag.empty").withStyle(ChatFormatting.GRAY));
        }
        for (int i = 0; i < contents.items().size(); i++) {
            ItemStackTemplate item = contents.items().get(i);
            boolean selected = i == contents.selected();
            builder.accept(Component.literal(selected ? "▶ " : "  ")
                    .append(Component.translatable("betterpvp.combat_bag.line", item.create().getHoverName(), item.count()))
                    .withStyle(selected ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        }
        builder.accept(Component.translatable("item.betterpvp.combat_bag.desc").withStyle(ChatFormatting.DARK_GRAY));
    }
}
