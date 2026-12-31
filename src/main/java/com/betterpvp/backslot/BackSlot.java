package com.betterpvp.backslot;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.ServerCombat;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.combat.WeaponRules;
import com.betterpvp.registry.ModAttachments;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * BackSlot (v0.2.0, Etapa G).
 *
 * <ul>
 * <li><b>Back slot</b> (Fase 2): an extra inventory slot right above the off hand, for one weapon
 * or shield. The "back slot" key swaps it with the main hand instantly ({@link #swapWithHand}).
 * Saved with the player; dropped on death unless keepInventory.</li>
 * <li><b>On the body</b>: the back slot's weapon shows on the body (only that one; the hotbar
 * weapons don't). Other clients don't get a player's back slot, so the server syncs what shows to
 * everyone through {@link ModAttachments#BACK_ITEMS}, only when it changes. Drawn by the client's
 * BackSlotLayer.</li>
 * </ul>
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class BackSlot {
    /** How often the server checks what shows on the body (ticks). */
    private static final int CHECK_EVERY = 2;

    /** Where a weapon goes on the body, or null if it doesn't show (and can't go in the back slot). */
    public enum Place { BACK, WAIST, SHIELD }

    public static Place placeOf(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (WeaponRules.isSword(stack) || WeaponRules.isDagger(stack)) {
            return Place.WAIST;
        }
        if (WeaponRules.isKatana(stack) || com.betterpvp.combat.AtomicKatana.isAtomicKatana(stack)) {
            return Place.WAIST; // sheathed at the hip (v1.2.0: its model shows the scabbard when carried)
        }
        if (WeaponRules.isStaff(stack)) {
            return Place.BACK; // upright on the back (v1.2.0, BackSlotLayer)
        }
        if (com.betterpvp.combat.AbyssBlade.isAbyssBlade(stack)) {
            return Place.BACK; // it guards like a shield, but it's a greatsword
        }
        if (com.betterpvp.combat.Earthbreaker.isEarthbreaker(stack) || com.betterpvp.combat.ThunderHammer.isThunderHammer(stack)
                || com.betterpvp.combat.SonicCrossbow.isSonicCrossbow(stack) || com.betterpvp.combat.DragonHalberd.isDragonHalberd(stack)) {
            return Place.BACK;
        }
        if (stack.has(DataComponents.BLOCKS_ATTACKS)) {
            return Place.SHIELD;
        }
        if (WeaponRules.isAxe(stack) || WeaponRules.isMace(stack) || WeaponRules.isSpear(stack) || WeaponRules.isScythe(stack)
                || WeaponRules.isGlove(stack)
                || stack.is(Items.TRIDENT) || com.betterpvp.combat.BloodTrident.isBloodTrident(stack) || stack.is(Items.BOW) || stack.is(Items.CROSSBOW)) {
            return Place.BACK;
        }
        return null;
    }

    // ------------------------------------------------------------------ the back slot

    public static ItemStack item(Player player) {
        return player.getData(ModAttachments.BACK_SLOT);
    }

    /** The back slot's index in the player's inventory menu, or -1 if it isn't there. */
    public static int menuIndex(Player player) {
        for (Slot slot : player.inventoryMenu.slots) {
            if (slot instanceof BackSlotMenuSlot) {
                return slot.index;
            }
        }
        return -1;
    }

    /**
     * Adds the back slot to the player's inventory menu, on both sides, when the player enters a
     * level: the server does it before it sends the inventory (login and respawn) and the client
     * when it creates its player, so both menus have the same slots.
     */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof Player player && menuIndex(player) < 0) {
            InventoryMenu menu = player.inventoryMenu;
            menu.addSlot(new BackSlotMenuSlot(new BackSlotContainer(player)));
        }
    }

    /**
     * The back slot key: the back slot and the main hand trade places, instantly. If what's in the
     * hand can't go on the back (food, blocks...), it goes into the inventory instead (if there's
     * room) and the weapon comes to the hand.
     */
    public static void swapWithHand(ServerPlayer player) {
        if (player.isSpectator()) {
            return;
        }
        ItemStack back = item(player);
        ItemStack hand = player.getMainHandItem();
        if (back.isEmpty() && hand.isEmpty()) {
            return;
        }
        if (!hand.isEmpty() && placeOf(hand) == null) {
            if (back.isEmpty()) {
                return; // nothing to draw, and that can't be put on the back
            }
            Inventory inventory = player.getInventory();
            player.setItemInHand(InteractionHand.MAIN_HAND, back);
            int free = inventory.getFreeSlot();
            if (free < 0) {
                player.setItemInHand(InteractionHand.MAIN_HAND, hand); // no room: undo
                return;
            }
            inventory.setItem(free, hand);
            player.setData(ModAttachments.BACK_SLOT, ItemStack.EMPTY);
        } else {
            player.setItemInHand(InteractionHand.MAIN_HAND, back);
            player.setData(ModAttachments.BACK_SLOT, hand);
        }
        player.stopUsingItem();
        player.inventoryMenu.broadcastChanges();
        show(player); // now, not on the next check: the weapon would show in both places
        // the hand goes to where the weapon is carried (v1.4.0); only for show, the trade is already done
        ServerCombat.broadcastAnimation(player, WeaponAnimations.reach(back.isEmpty() ? hand : back, back.isEmpty()), true);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_GENERIC.value(),
                SoundSource.PLAYERS, 0.8F, 1.2F);
    }

    /** Dropped on death like the rest of the inventory (kept with keepInventory: copyOnDeath). */
    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)
                || level.getGameRules().get(GameRules.KEEP_INVENTORY)) {
            return;
        }
        ItemStack back = item(player);
        if (!back.isEmpty()) {
            player.setData(ModAttachments.BACK_SLOT, ItemStack.EMPTY);
            ItemEntity drop = new ItemEntity(level, player.getX(), player.getEyeY() - 0.3, player.getZ(), back);
            drop.setDefaultPickUpDelay();
            event.getDrops().add(drop);
        }
    }

    // ------------------------------------------------------------------ on the body

    /**
     * What shows on {@code player}'s body: only the back slot's weapon (decided on 27/11; the
     * hotbar weapons don't show), placed by its kind: back, waist (sword) or shield.
     */
    public static BackItems pick(Player player) {
        ItemStack slotted = item(player);
        Place place = placeOf(slotted);
        if (place == null) {
            return BackItems.EMPTY;
        }
        ItemStack one = slotted.copyWithCount(1);
        return switch (place) {
            case BACK -> new BackItems(one, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
            case WAIST -> new BackItems(ItemStack.EMPTY, ItemStack.EMPTY, one, ItemStack.EMPTY);
            case SHIELD -> new BackItems(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, one);
        };
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % CHECK_EVERY != 0) {
            return;
        }
        show(player);
    }

    private static void show(ServerPlayer player) {
        BackItems now = pick(player);
        if (!now.sameAs(player.getData(ModAttachments.BACK_ITEMS))) {
            player.setData(ModAttachments.BACK_ITEMS, now); // synced to everyone tracking the player
        }
    }

    private BackSlot() {}
}
