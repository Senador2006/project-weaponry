package com.betterpvp.client;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.SwapConfig;
import com.betterpvp.swap.SwapData;
import com.betterpvp.swap.SwapPair;
import com.betterpvp.swap.Swaps;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Quick Swap HUD, to the left of the hotbar (and of the trim icon, v1.3.3): one slot per pair the player can do right now
 * (weapon A and weapon B both in the hotbar, or B with the pair's window open or reloading),
 * showing weapon B.
 * <ul>
 * <li>ready: thin border in the pair's color</li>
 * <li>window open: bright border and a bar with the time left to swap and hit</li>
 * <li>Reload Time: greyed out, filling up from the bottom, with the seconds left</li>
 * </ul>
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class SwapHud {
    private static final int SLOT = 18;
    private static final int GAP = 2;
    /** Hotbar half width (91) + room for the off-hand slot (29) + a margin. */
    private static final int LEFT_OF_CENTER = 91 + 29 + 6;
    private static final int COLOR_BACKGROUND = 0x90000000;
    private static final int COLOR_RELOAD_SHADE = 0xB0202020;
    private static final int COLOR_TEXT = 0xFFFFFFFF;

    @SubscribeEvent
    static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, Identifier.fromNamespaceAndPath(BetterPvP.MODID, "swaps"), SwapHud::render);
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.isSpectator() || !SwapConfig.enabled() || minecraft.gui.hud.isHidden()) {
            return;
        }
        SwapData data = Swaps.data(player);
        long now = player.level().getGameTime();
        // left of the trim icon, which sits right next to the hotbar
        int x = graphics.guiWidth() / 2 - LEFT_OF_CENTER - SLOT - TrimClient.reservedWidth(player);
        int y = graphics.guiHeight() - SLOT - 2;
        for (SwapPair pair : SwapPair.VALUES) {
            // A may be out of the hotbar mid-swap (a thrown trident): keep showing an open window or a Reload Time.
            boolean active = data.isOpen(pair, now, SwapConfig.window(pair)) || data.isReloading(pair, now);
            if (!SwapConfig.enabled(pair) || !inHotbar(player, pair, active)) {
                continue;
            }
            drawSlot(graphics, minecraft, pair, data, x, y, now);
            x -= SLOT + GAP;
        }
    }

    /** Weapon B in the hotbar or the back slot, and weapon A too (unless {@code skipA}). */
    private static boolean inHotbar(LocalPlayer player, SwapPair pair, boolean skipA) {
        boolean hasA = false;
        boolean hasB = false;
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            hasA |= pair.opener.test(stack);
            hasB |= pair.closer.test(stack);
        }
        // The back slot is one key away from the hand.
        ItemStack back = com.betterpvp.backslot.BackSlot.item(player);
        hasA |= pair.opener.test(back);
        hasB |= pair.closer.test(back);
        return (hasA || skipA) && hasB;
    }

    private static void drawSlot(GuiGraphicsExtractor graphics, Minecraft minecraft, SwapPair pair, SwapData data, int x, int y, long now) {
        int color = pair.color;
        int window = SwapConfig.window(pair);
        boolean open = data.isOpen(pair, now, window);
        boolean reloading = data.isReloading(pair, now);

        graphics.fill(x, y, x + SLOT, y + SLOT, COLOR_BACKGROUND);
        graphics.item(pair.icon(), x + 1, y + 1);
        if (reloading) {
            long left = data.reloadEnd[pair.ordinal()] - now;
            float fraction = left / (float) Math.max(1, data.reloadTotal[pair.ordinal()]);
            int shade = Math.round(SLOT * Math.min(1.0F, fraction));
            graphics.fill(x, y, x + SLOT, y + shade, COLOR_RELOAD_SHADE);
            String seconds = String.valueOf((left + 19) / 20);
            graphics.text(minecraft.font, seconds, x + SLOT - minecraft.font.width(seconds), y + SLOT - 8, COLOR_TEXT, true);
        }
        int border = open ? color : (reloading ? 0xFF505050 : (color & 0x00FFFFFF) | 0x90000000);
        int thickness = open ? 2 : 1;
        graphics.fill(x, y, x + SLOT, y + thickness, border);
        graphics.fill(x, y + SLOT - thickness, x + SLOT, y + SLOT, border);
        graphics.fill(x, y, x + thickness, y + SLOT, border);
        graphics.fill(x + SLOT - thickness, y, x + SLOT, y + SLOT, border);
        if (open) {
            // Time left in the window, above the slot.
            float left = 1.0F - (now - data.openTick[pair.ordinal()]) / (float) Math.max(1, window);
            graphics.fill(x, y - 3, x + Math.round(SLOT * Math.max(0.0F, left)), y - 1, color);
        }
    }

    private SwapHud() {}
}
