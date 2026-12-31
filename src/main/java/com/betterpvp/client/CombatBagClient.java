package com.betterpvp.client;

import com.betterpvp.BetterPvP;
import com.betterpvp.client.animation.FirstPersonMoves;
import com.betterpvp.client.finisher.FinisherClient;
import com.betterpvp.gadget.CombatBag;
import com.betterpvp.gadget.CombatBagItem;
import com.betterpvp.network.CombatActionPayload;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Client side of the Bolsa de Combate (v1.1.0): the two keys (the server does the throw and the
 * choice) and a small HUD to the right of the hotbar with the bag's gadgets, the selected one framed,
 * with their counts and recharge.
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class CombatBagClient {
    private static final int SLOT = 18;
    /** Hotbar half width (91) + room for the off-hand slot / attack indicator (29) + a margin. */
    private static final int RIGHT_OF_CENTER = 91 + 29 + 6;
    private static final int COLOR_BACKGROUND = 0x90000000;
    private static final int COLOR_SELECTED = 0xFFE0A030;
    private static final int COLOR_OTHER = 0x60FFFFFF;

    /** What the last press of the key asked to throw. */
    private static ItemStack thrown = ItemStack.EMPTY;

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        while (ModKeyMappings.GADGET_THROW.consumeClick()) {
            if (canUseKeys(minecraft)) {
                ItemStackTemplate selected = CombatBagItem.contents(CombatBagItem.find(minecraft.player)).selectedItem();
                thrown = selected == null ? ItemStack.EMPTY : selected.create();
                ClientPacketDistributor.sendToServer(new CombatActionPayload(CombatActionPayload.Action.BAG_THROW));
            }
        }
        while (ModKeyMappings.GADGET_CYCLE.consumeClick()) {
            if (canUseKeys(minecraft)) {
                ClientPacketDistributor.sendToServer(new CombatActionPayload(CombatActionPayload.Action.BAG_CYCLE));
            }
        }
    }

    /** First person: the gadget is seen in the free hand until it leaves it. The server hasn't spent the last one of a stack yet, or just did. */
    static void showThrown(Player player, Identifier animation) {
        if (player == Minecraft.getInstance().player && animation.getPath().endsWith("_left")) {
            FirstPersonMoves.showInOffHand(thrown);
        }
    }

    private static boolean canUseKeys(Minecraft minecraft) {
        return minecraft.player != null && minecraft.gui.screen() == null && !FinisherClient.isLocalCinematic()
                && !CombatBagItem.find(minecraft.player).isEmpty();
    }

    @SubscribeEvent
    static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, Identifier.fromNamespaceAndPath(BetterPvP.MODID, "combat_bag"), CombatBagClient::render);
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.isSpectator() || minecraft.gui.hud.isHidden()) {
            return;
        }
        CombatBag contents = CombatBagItem.contents(CombatBagItem.find(player));
        if (contents.isEmpty()) {
            return;
        }
        int x = graphics.guiWidth() / 2 + RIGHT_OF_CENTER;
        int y = graphics.guiHeight() - SLOT - 2;
        for (int i = 0; i < contents.items().size(); i++) {
            ItemStackTemplate item = contents.items().get(i);
            ItemStack stack = item.create();
            boolean selected = i == contents.selected();
            graphics.fill(x, y, x + SLOT, y + SLOT, COLOR_BACKGROUND);
            graphics.item(stack, x + 1, y + 1);
            graphics.itemDecorations(minecraft.font, stack, x + 1, y + 1); // count and recharge, like the hotbar
            int border = selected ? COLOR_SELECTED : COLOR_OTHER;
            int thickness = selected ? 2 : 1;
            graphics.fill(x, y, x + SLOT, y + thickness, border);
            graphics.fill(x, y + SLOT - thickness, x + SLOT, y + SLOT, border);
            graphics.fill(x, y, x + thickness, y + SLOT, border);
            graphics.fill(x + SLOT - thickness, y, x + SLOT, y + SLOT, border);
            x += SLOT + 2;
        }
        // which key throws, over the selected one
        String key = ModKeyMappings.GADGET_THROW.getTranslatedKeyMessage().getString();
        int selectedX = graphics.guiWidth() / 2 + RIGHT_OF_CENTER + contents.selected() * (SLOT + 2);
        graphics.text(minecraft.font, key, selectedX + (SLOT - minecraft.font.width(key)) / 2, y - 10, COLOR_SELECTED, true);
    }

    private CombatBagClient() {}
}
