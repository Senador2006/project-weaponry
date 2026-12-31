package com.betterpvp.client;

import java.util.HashSet;
import java.util.Set;

import com.betterpvp.BetterPvP;
import com.betterpvp.client.animation.ModAnimations;
import com.betterpvp.combat.StealthData;
import com.betterpvp.combat.StealthData.Phase;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.combat.WeaponRules;
import com.betterpvp.registry.ModAttachments;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * Client side of the dagger stealth (server side: combat/Stealth).
 *
 * <ul>
 * <li>Other players who are invisible aren't drawn at all: body, armor, held items, BackSlot,
 * cape, name and shadow. The Glowing effect reveals them, and spectators always see them.</li>
 * <li>The local player sees itself as a see-through ghost in third person.</li>
 * <li>The stalking pose ({@code dagger_stealth}) plays on anyone charging or invisible.</li>
 * <li>A small bar under the crosshair: fills while charging, drains while invisible, and refills
 * dimly during the Reload Time.</li>
 * </ul>
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class StealthClient {
    private static final ContextKey<Boolean> HIDDEN = new ContextKey<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "stealth_hidden"));

    private static final int WIDTH = 32;
    private static final int HEIGHT = 3;
    private static final int OFFSET_Y = 12;
    private static final int COLOR_BACKGROUND = 0x80000000;
    private static final int COLOR_CHARGING = 0xFFB9B4D6;
    private static final int COLOR_ACTIVE = 0xFF7B5CD6;
    private static final int COLOR_RELOAD = 0x80808080;

    /** Players we started the stealth pose on, so it's stopped only when it was ours. */
    private static final Set<Integer> ANIMATING = new HashSet<>();

    private static StealthData data(Player player) {
        return player.getData(ModAttachments.STEALTH);
    }

    /** Whether {@code player} is invisible to the local viewer. */
    private static boolean hiddenFromViewer(Player player) {
        Minecraft minecraft = Minecraft.getInstance();
        return data(player).is(Phase.ACTIVE) && !player.isCurrentlyGlowing()
                && (minecraft.player == null || !minecraft.player.isSpectator());
    }

    // ------------------------------------------------------------------ rendering

    @EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
    public static final class Setup {
        @SubscribeEvent
        static void registerModifiers(RegisterRenderStateModifiersEvent event) {
            event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
                @Override
                public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                    if (!(avatar instanceof Player player) || !hiddenFromViewer(player)) {
                        return;
                    }
                    if (player == Minecraft.getInstance().player) {
                        state.isInvisible = true; // the body is drawn see-through for its own player
                        return;
                    }
                    state.setRenderData(HIDDEN, Boolean.TRUE);
                    state.shadowPieces.clear();
                    state.displayFireAnimation = false;
                    state.nameTag = null;
                    state.scoreText = null;
                }
            });
        }

        @SubscribeEvent
        static void registerHud(RegisterGuiLayersEvent event) {
            event.registerAbove(VanillaGuiLayers.CROSSHAIR, Identifier.fromNamespaceAndPath(BetterPvP.MODID, "stealth"),
                    StealthClient::renderHud);
        }

        private Setup() {}
    }

    /** Skips the whole player renderer (model, layers, name) for hidden players. */
    @SubscribeEvent
    static void onRenderLiving(RenderLivingEvent.Pre<?, ?, ?> event) {
        if (Boolean.TRUE.equals(event.getRenderState().getRenderData(HIDDEN))) {
            event.setCanceled(true);
        }
    }

    // ------------------------------------------------------------------ stalking pose

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            ANIMATING.clear();
            return;
        }
        Set<Integer> seen = new HashSet<>();
        for (Player player : minecraft.level.players()) {
            StealthData data = data(player);
            boolean pose = data.is(Phase.CHARGING) || data.is(Phase.ACTIVE) && !data.unbreakable;
            int id = player.getId();
            seen.add(id);
            if (pose && ANIMATING.add(id)) {
                ModAnimations.play(player, WeaponAnimations.DAGGER_STEALTH, 4);
            } else if (!pose && ANIMATING.remove(id)) {
                ModAnimations.stop(player);
            }
        }
        ANIMATING.retainAll(seen);
    }

    // ------------------------------------------------------------------ HUD

    private static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.gui.hud.isHidden()) {
            return;
        }
        StealthData data = data(player);
        long now = player.level().getGameTime();
        float progress = data.progress(now, deltaTracker.getGameTimeDeltaPartialTick(false));
        float fill;
        int color;
        switch (data.phase) {
            case CHARGING -> {
                fill = progress;
                color = COLOR_CHARGING;
            }
            case ACTIVE -> {
                fill = 1.0F - progress;
                color = COLOR_ACTIVE;
            }
            case RELOAD -> {
                if (!WeaponRules.isDagger(player.getMainHandItem())) {
                    return; // only worth showing while holding a dagger
                }
                fill = progress;
                color = COLOR_RELOAD;
            }
            default -> {
                return;
            }
        }
        int x = (graphics.guiWidth() - WIDTH) / 2;
        int y = graphics.guiHeight() / 2 + OFFSET_Y;
        graphics.fill(x - 1, y - 1, x + WIDTH + 1, y + HEIGHT + 1, COLOR_BACKGROUND);
        graphics.fill(x, y, x + Math.round(WIDTH * fill), y + HEIGHT, color);
    }

    private StealthClient() {}
}
