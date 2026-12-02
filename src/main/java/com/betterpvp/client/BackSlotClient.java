package com.betterpvp.client;

import com.betterpvp.BetterPvP;
import com.betterpvp.backslot.BackSlotContainer;
import com.betterpvp.backslot.BackSlotMenuSlot;
import com.betterpvp.client.finisher.FinisherClient;
import com.betterpvp.network.CombatActionPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Client side of the back slot: the key (swap with the main hand), the slot's frame in the
 * inventory screen (the vanilla texture has no frame there), and hiding it in the creative
 * inventory (creative inventory edits only reach the server for the vanilla slots, so there the
 * back slot is used with the key).
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class BackSlotClient {
    private static final Identifier SLOT_FRAME = Identifier.withDefaultNamespace("container/slot");

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        while (ModKeyMappings.BACK_SLOT.consumeClick()) {
            if (minecraft.player != null && minecraft.gui.screen() == null && !FinisherClient.isLocalCinematic()) {
                ClientPacketDistributor.sendToServer(new CombatActionPayload(CombatActionPayload.Action.BACK_SWAP));
            }
        }
    }

    /** The slot frame, drawn over the inventory background and under the items. */
    @SubscribeEvent
    static void onScreenBackground(ScreenEvent.Render.Background event) {
        if (event.getScreen() instanceof InventoryScreen screen) {
            event.getGuiGraphics().blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_FRAME,
                    screen.getLeftPos() + BackSlotMenuSlot.X - 1, screen.getTopPos() + BackSlotMenuSlot.Y - 1, 18, 18);
        }
    }

    /**
     * The creative inventory tab copies every slot of the player's menu and would put the back
     * slot on top of the hotbar: move it off screen instead.
     */
    @SubscribeEvent
    static void onScreenRender(ScreenEvent.Render.Pre event) {
        if (!(event.getScreen() instanceof CreativeModeInventoryScreen screen) || !screen.isInventoryOpen()) {
            return;
        }
        var slots = screen.getMenu().slots;
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            if (slot.container instanceof BackSlotContainer && slot.x > -1000) {
                Slot hidden = new Slot(slot.container, 0, -2000, -2000);
                hidden.index = slot.index;
                slots.set(i, hidden);
            }
        }
    }

    private BackSlotClient() {}
}
