package com.betterpvp.client;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.network.HorseRacePayload;
import com.betterpvp.network.HorseRacePickPayload;
import com.betterpvp.trim.HorseRace;

import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.EquineRenderState;
import net.minecraft.client.renderer.entity.state.HorseRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Client side of the Horse Gambler's race (v1.3.3): what the server says of it, the pick screen
 * ({@link HorseRaceScreen}), and on the HUD the race itself, with 4 real horses galloping to the
 * line in the order the server sent, then the result. The trim key reopens a closed pick screen.
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class HorseRaceClient {
    /** The lanes' colors (white, chestnut, black, gray horse). */
    public static final int[] COLORS = {0xFFF2F2F2, 0xFFE08A3C, 0xFF7A7AE0, 0xFFA8AEB5};
    private static final int RESULT_TICKS = 60;
    private static final int HORSE_ID = -424_242;

    private static int raceId;
    private static int phase = -1;
    private static long deadline;
    private static long runStart;
    private static int[] order = new int[0];
    private static int pick = -1;
    private static int outcome;
    private static String gambler = "";
    /** Whether this player already picked (its screen won't reopen). */
    private static boolean picked;
    private static @Nullable Horse model;

    // ------------------------------------------------------------------ the server's word

    public static void handle(HorseRacePayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        if (payload.phase() == HorseRacePayload.CLOSE) {
            if (payload.raceId() == raceId) {
                phase = -1;
                closeScreen(minecraft);
            }
            return;
        }
        raceId = payload.raceId();
        phase = payload.phase();
        deadline = payload.deadline();
        gambler = payload.gambler();
        switch (phase) {
            case HorseRacePayload.PICK, HorseRacePayload.BET -> {
                picked = false;
                pick = -1;
                order = new int[0];
                minecraft.gui.setScreen(new HorseRaceScreen(phase == HorseRacePayload.PICK, gambler, raceId));
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.2F));
            }
            case HorseRacePayload.WAIT -> {
                picked = true;
                closeScreen(minecraft);
            }
            case HorseRacePayload.RUN -> {
                picked = true;
                order = payload.order().clone();
                pick = payload.pick();
                outcome = payload.outcome();
                runStart = minecraft.level.getGameTime();
                closeScreen(minecraft);
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.HORSE_GALLOP, 1.0F));
            }
            default -> {
            }
        }
    }

    /** The screen sent its pick: the server checks it. */
    static void send(int race, int winner, int last) {
        picked = true;
        if (last < 0) {
            pick = winner;
        }
        ClientPacketDistributor.sendToServer(new HorseRacePickPayload(race, winner, last));
    }

    /** The trim key while a pick is open: reopens the screen. Returns whether it did. */
    public static boolean reopen() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!waitingForPick() || minecraft.level == null || minecraft.level.getGameTime() >= deadline) {
            return false;
        }
        minecraft.gui.setScreen(new HorseRaceScreen(phase == HorseRacePayload.PICK, gambler, raceId));
        return true;
    }

    private static boolean waitingForPick() {
        return !picked && (phase == HorseRacePayload.PICK || phase == HorseRacePayload.BET);
    }

    private static void closeScreen(Minecraft minecraft) {
        if (minecraft.gui.screen() instanceof HorseRaceScreen) {
            minecraft.gui.setScreen(null);
        }
    }

    static long deadline() {
        return deadline;
    }

    // ------------------------------------------------------------------ HUD

    @SubscribeEvent
    static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, Identifier.fromNamespaceAndPath(BetterPvP.MODID, "horse_race"), HorseRaceClient::render);
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (phase < 0 || level == null || minecraft.player == null || minecraft.gui.screen() instanceof HorseRaceScreen) {
            return;
        }
        Font font = minecraft.font;
        long now = level.getGameTime();
        float partial = deltaTracker.getGameTimeDeltaPartialTick(false);
        int centerX = graphics.guiWidth() / 2;
        int top = 22;
        if (phase != HorseRacePayload.RUN) {
            if (now >= deadline + 40) {
                phase = -1;
                return;
            }
            if (minecraft.gui.hud.isHidden()) { // after the time check above, which has to go on
                return;
            }
            String seconds = String.valueOf(Math.max(0L, (deadline - now + 19) / 20));
            Component line = waitingForPick()
                    ? Component.translatable("betterpvp.trim.horse_gambler.ui.reopen", ModKeyMappings.TRIM_ABILITY.getTranslatedKeyMessage(), seconds)
                    : phase == HorseRacePayload.WAIT
                    ? Component.translatable("betterpvp.trim.horse_gambler.ui.waiting", seconds)
                    : Component.translatable("betterpvp.trim.horse_gambler.ui.bet_placed", horseName(pick), seconds);
            int w = font.width(line) + 12;
            graphics.fill(centerX - w / 2, top, centerX + w / 2, top + 14, 0xB0000000);
            graphics.centeredText(font, line, centerX, top + 3, 0xFFFFD75E);
            return;
        }
        long total = Math.max(1L, deadline - runStart);
        if (now >= deadline + RESULT_TICKS) {
            phase = -1;
            return;
        }
        if (minecraft.gui.hud.isHidden()) {
            return;
        }
        float t = Math.min(1.0F, (now - runStart + partial) / total);
        drawTrack(graphics, font, centerX - 120, top, 240, t, pick);
        if (now >= deadline) {
            Component result = result();
            int w = font.width(result) + 12;
            int y = top + 4 * 20 + 22;
            graphics.fill(centerX - w / 2, y, centerX + w / 2, y + 14, 0xC0000000);
            graphics.centeredText(font, result, centerX, y + 3, 0xFFFFFFFF);
        }
    }

    private static Component result() {
        Component winner = horseName(order.length > 0 ? order[0] : 0);
        if (pick < 0) {
            return Component.translatable("betterpvp.trim.horse_gambler.ui.result.gambler", winner).withStyle(ChatFormatting.GOLD);
        }
        return switch (outcome) {
            case HorseRacePayload.RIDER -> Component.translatable("betterpvp.trim.horse_gambler.ui.result.rider", winner).withStyle(ChatFormatting.GREEN);
            case HorseRacePayload.LAST -> Component.translatable("betterpvp.trim.horse_gambler.ui.result.last", winner).withStyle(ChatFormatting.DARK_RED);
            default -> Component.translatable("betterpvp.trim.horse_gambler.ui.result.loser", winner).withStyle(ChatFormatting.RED);
        };
    }

    /** The track: 4 lanes, the finish line at the right, each horse where {@link #progress} puts it. */
    static void drawTrack(GuiGraphicsExtractor graphics, Font font, int x, int y, int width, float t, int highlight) {
        int lane = 20;
        int height = 4 * lane + 16;
        graphics.fill(x - 2, y - 2, x + width + 2, y + height + 2, 0xC0101010);
        graphics.fill(x, y, x + width, y + height, 0xFF2E5E2A);
        graphics.centeredText(font, Component.translatable("betterpvp.trim.horse_gambler.ui.race").withStyle(ChatFormatting.BOLD),
                x + width / 2, y + 3, 0xFFFFD75E);
        int trackY = y + 14;
        int start = x + 26;
        int finish = x + width - 26;
        // the finish line, checkered
        for (int i = 0; i < 4 * lane; i += 4) {
            graphics.fill(finish + 22, trackY + i, finish + 24, trackY + i + 2, 0xFFFFFFFF);
            graphics.fill(finish + 24, trackY + i + 2, finish + 26, trackY + i + 4, 0xFFFFFFFF);
        }
        for (int horse = 0; horse < HorseRace.HORSES; horse++) {
            int ly = trackY + horse * lane;
            graphics.fill(x, ly + lane - 1, x + width, ly + lane, 0x40FFFFFF);
            if (horse == highlight) {
                graphics.fill(x, ly, x + 3, ly + lane - 1, COLORS[horse]);
            }
            graphics.text(font, String.valueOf(horse + 1), x + 6, ly + 6, COLORS[horse], true);
            float p = progress(horse, t);
            int hx = start + (int) ((finish - start) * p);
            boolean running = p < 1.0F && t > 0.0F;
            drawHorse(graphics, horse, hx - 12, ly - 3, hx + 24, ly + lane, running ? t * 60.0F : 0.0F, running ? 1.0F : 0.0F);
            if (p >= 1.0F) {
                int rank = rank(horse);
                graphics.text(font, (rank + 1) + "º", x + width - 18, ly + 6, rank == 0 ? 0xFFFFD75E : 0xFFDDDDDD, true);
            }
        }
    }

    /**
     * How far {@code horse} is at {@code t} (0-1 of the race): each place crosses the line a little
     * after the one before (the winner at 72%, the last at 96%), with leads changing on the way.
     */
    static float progress(int horse, float t) {
        int rank = rank(horse);
        float finish = 0.72F + 0.08F * rank;
        float base = Math.min(1.0F, t / finish);
        float wobble = 0.1F * (float) Math.sin(Math.PI * base) * (float) Math.sin(t * 9.0F + horse * 2.1F);
        return Math.max(0.0F, Math.min(1.0F, base + wobble));
    }

    private static int rank(int horse) {
        for (int i = 0; i < order.length; i++) {
            if (order[i] == horse) {
                return i;
            }
        }
        return horse;
    }

    static Component horseName(int horse) {
        return Component.translatable("betterpvp.trim.horse_gambler.horse." + Math.max(0, Math.min(3, horse)));
    }

    /** A real horse of lane {@code horse}'s color, side on, facing the finish, in the box. */
    static void drawHorse(GuiGraphicsExtractor graphics, int horse, int x0, int y0, int x1, int y1, float walkPos, float walkSpeed) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        if (model == null || model.level() != minecraft.level) {
            model = EntityTypes.HORSE.create(minecraft.level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
            if (model == null) {
                return;
            }
            model.setId(HORSE_ID); // never added to the world
        }
        EntityRenderer<? super Horse, ?> renderer = minecraft.getEntityRenderDispatcher().getRenderer(model);
        EntityRenderState state = renderer.createRenderState(model, 1.0F);
        state.shadowPieces.clear();
        state.outlineColor = 0;
        if (state instanceof HorseRenderState horseState) {
            horseState.variant = HorseRace.VARIANTS[horse];
        }
        if (state instanceof EquineRenderState equine) {
            equine.saddle = new ItemStack(Items.SADDLE);
            equine.animateTail = walkSpeed > 0.0F;
        }
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = 90.0F;
            living.yRot = 0.0F;
            living.xRot = 0.0F;
            living.walkAnimationPos = walkPos;
            living.walkAnimationSpeed = walkSpeed;
            living.boundingBoxWidth = living.boundingBoxWidth / living.scale;
            living.boundingBoxHeight = living.boundingBoxHeight / living.scale;
            living.scale = 1.0F;
        }
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
        float size = (y1 - y0) / 1.9F;
        Vector3f translation = new Vector3f(0.0F, state.boundingBoxHeight / 2.0F, 0.0F);
        graphics.entity(state, size, translation, rotation, null, x0, y0, x1, y1);
    }

    private HorseRaceClient() {}
}
