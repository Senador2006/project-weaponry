package com.betterpvp.client;

import com.betterpvp.BetterPvP;
import com.betterpvp.client.finisher.FinisherClient;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.TickRateManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/**
 * ULTRAKILL-style parry feedback, client only: a short hitstop (the world freezes on this
 * client's screen; the server keeps running) with an impact frame — one white frame, then
 * inverted colors — before everything snaps back.
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class ParryClient {
    private static final Identifier OVERLAY = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "parry_flash");
    private static final Identifier INVERT = Identifier.withDefaultNamespace("invert");
    /** Real time (the game is frozen meanwhile), in milliseconds. */
    private static final long WHITE_MS = 45;
    private static final long INVERT_MS = 140;
    private static final long HITSTOP_MS = 220;

    private static long startedAt = -1;
    private static boolean froze;
    private static boolean inverted;

    public static void handle() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || FinisherClient.isLocalCinematic()) {
            return;
        }
        startedAt = Util.getMillis();
        TickRateManager ticks = minecraft.level.tickRateManager();
        if (!ticks.isFrozen()) {
            ticks.setFrozen(true); // only undo a freeze we started (respects /tick freeze)
            froze = true;
        }
    }

    private static long elapsed() {
        return startedAt < 0 ? -1 : Util.getMillis() - startedAt;
    }

    @SubscribeEvent
    static void onFrame(RenderFrameEvent.Pre event) {
        long ms = elapsed();
        if (ms < 0) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        boolean invert = ms >= WHITE_MS && ms < WHITE_MS + INVERT_MS;
        if (invert != inverted) {
            inverted = invert;
            if (invert) {
                minecraft.gameRenderer.setPostEffect(INVERT);
            } else {
                minecraft.gameRenderer.clearPostEffect();
            }
        }
        if (ms >= HITSTOP_MS) {
            stop(minecraft);
        }
    }

    private static void stop(Minecraft minecraft) {
        startedAt = -1;
        if (inverted) {
            inverted = false;
            minecraft.gameRenderer.clearPostEffect();
        }
        if (froze && minecraft.level != null) {
            minecraft.level.tickRateManager().setFrozen(false);
        }
        froze = false;
    }

    @SubscribeEvent
    static void registerOverlay(RegisterGuiLayersEvent event) {
        event.registerAboveAll(OVERLAY, ParryClient::renderOverlay);
    }

    /** The white impact frame. */
    private static void renderOverlay(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        long ms = elapsed();
        if (ms >= 0 && ms < WHITE_MS) {
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), 0xF0FFFFFF);
        }
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        startedAt = -1;
        froze = false;
        inverted = false;
    }

    private ParryClient() {}
}
