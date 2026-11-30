package com.betterpvp.combat;

import java.util.ArrayList;
import java.util.List;

import com.betterpvp.BetterPvP;
import com.betterpvp.backslot.BackSlot;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.item.CrownItem;
import com.betterpvp.registry.ModAttachments;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Rules shared by every v0.4.0 special item (the four weapons and the Coroa), from what was kept of
 * Etapa A once they stopped being one per world:
 *
 * <ul>
 * <li><b>Always drops</b> on death, even with {@code keepInventory} (the rest of the inventory
 * stays): whoever kills the holder can take it ({@code specialItems.alwaysDrop}).</li>
 * <li><b>Announced</b> to the whole server when someone makes one at its altar and when someone
 * kills a player carrying one ({@code specialItems.announce}).</li>
 * </ul>
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class SpecialItems {

    public static boolean isSpecial(ItemStack stack) {
        return WeaponRules.isSpecialWeapon(stack) || CrownItem.isCrown(stack);
    }

    /** The special items {@code player} carries: inventory, armor, off hand and back slot. */
    public static List<ItemStack> carried(ServerPlayer player) {
        List<ItemStack> out = new ArrayList<>();
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (isSpecial(inventory.getItem(i))) {
                out.add(inventory.getItem(i));
            }
        }
        if (isSpecial(BackSlot.item(player))) {
            out.add(BackSlot.item(player));
        }
        return out;
    }

    // ------------------------------------------------------------------ death

    /** Last, so a death another handler cancels (totem, finisher rules) changes nothing. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        List<ItemStack> specials = carried(player);
        if (specials.isEmpty()) {
            return;
        }
        if (event.getSource().getEntity() instanceof ServerPlayer killer && killer != player
                && ServerConfig.SPECIAL_ANNOUNCE.getAsBoolean()) {
            broadcast(level, takenMessage(killer, player, specials));
        }
        if (level.getGameRules().get(GameRules.KEEP_INVENTORY) && ServerConfig.SPECIAL_ALWAYS_DROP.getAsBoolean()) {
            dropAll(player);
        }
    }

    /** Takes every special item off {@code player} and drops it where it stands (keepInventory deaths). */
    public static void dropAll(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (isSpecial(inventory.getItem(i))) {
                drop(player, inventory.removeItemNoUpdate(i));
            }
        }
        ItemStack back = BackSlot.item(player);
        if (isSpecial(back)) {
            player.setData(ModAttachments.BACK_SLOT, ItemStack.EMPTY);
            drop(player, back);
        }
    }

    private static void drop(ServerPlayer player, ItemStack stack) {
        ItemEntity entity = new ItemEntity(player.level(), player.getX(), player.getEyeY() - 0.3, player.getZ(), stack);
        entity.setDefaultPickUpDelay();
        player.level().addFreshEntity(entity);
    }

    // ------------------------------------------------------------------ announcements

    /** "Fulano tomou a Ceifadora de Ciclano" (several items: listed with commas). */
    public static Component takenMessage(ServerPlayer killer, ServerPlayer victim, List<ItemStack> items) {
        Component names = ComponentUtils.formatList(items, ItemStack::getDisplayName);
        return Component.translatable("betterpvp.special.taken", killer.getDisplayName(), names, victim.getDisplayName())
                .withStyle(ChatFormatting.GOLD);
    }

    /** A ritual made one: "Fulano fez a Ceifadora no Altar do Ceifador". Called by AltarRituals. */
    public static void announceMade(ServerPlayer player, ItemStack result, Block altar) {
        if (isSpecial(result) && ServerConfig.SPECIAL_ANNOUNCE.getAsBoolean()) {
            broadcast(player.level(), Component.translatable("betterpvp.special.made", player.getDisplayName(),
                    result.getDisplayName(), altar.getName()).withStyle(ChatFormatting.GOLD));
        }
    }

    private static void broadcast(ServerLevel level, Component message) {
        level.getServer().getPlayerList().broadcastSystemMessage(message, false);
    }

    private SpecialItems() {}
}
