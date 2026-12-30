package com.betterpvp.client;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Small charge bar under the crosshair while charging the axe heavy attack. */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class HeavyChargeHud {
    private static final int WIDTH = 32;
    private static final int HEIGHT = 3;
    private static final int OFFSET_Y = 12;

    private static final int COLOR_BACKGROUND = 0x80000000;
    private static final int COLOR_CHARGING = 0xFFBBBBBB; // below the minimum: releasing cancels
    private static final int COLOR_READY = 0xFFFFC94D;    // will fire
    private static final int COLOR_FULL = 0xFFFF5A3C;     // full power

    @SubscribeEvent
    static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, Identifier.fromNamespaceAndPath(BetterPvP.MODID, "heavy_charge"),
                HeavyChargeHud::render);
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.gui.hud.isHidden()) {
            return;
        }
        float progress = ClientCombat.chargeProgress(minecraft.player, deltaTracker.getGameTimeDeltaPartialTick(false));
        if (progress < 0.0F) {
            return;
        }
        int x = (graphics.guiWidth() - WIDTH) / 2;
        int y = graphics.guiHeight() / 2 + OFFSET_Y;
        float min = ServerConfig.HEAVY_MIN_CHARGE.get().floatValue();
        int color = progress >= 1.0F ? COLOR_FULL : progress >= min ? COLOR_READY : COLOR_CHARGING;

        graphics.fill(x - 1, y - 1, x + WIDTH + 1, y + HEIGHT + 1, COLOR_BACKGROUND);
        graphics.fill(x, y, x + Math.round(WIDTH * progress), y + HEIGHT, color);
        // Tick mark at the minimum charge.
        int minX = x + Math.round(WIDTH * min);
        graphics.fill(minX, y - 1, minX + 1, y + HEIGHT + 1, 0xFFFFFFFF);
    }

    private HeavyChargeHud() {}
}
