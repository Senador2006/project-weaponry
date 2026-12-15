package com.betterpvp.client;

import org.lwjgl.glfw.GLFW;

import com.betterpvp.trim.HorseRace;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * The Horse Gambler's pick screen (v1.3.3). The gambler clicks the horse that will win, then the
 * one that will come last; a player betting clicks its winner. Keys 1-4 pick too, Backspace undoes
 * the gambler's first pick. Closing it leaves the pick open (the trim key reopens it); when time
 * runs out the server picks at random.
 */
public final class HorseRaceScreen extends Screen {
    private static final int LANE = 34;
    private static final int PANEL_W = 260;
    private static final int GOLD = 0xFFFFD75E;

    private final boolean gambler;
    private final String gamblerName;
    private final int raceId;
    private int winner = -1;
    private int left;
    private int top;
    private int panelH;

    public HorseRaceScreen(boolean gambler, String gamblerName, int raceId) {
        super(Component.translatable("betterpvp.trim.name.horse_gambler"));
        this.gambler = gambler;
        this.gamblerName = gamblerName;
        this.raceId = raceId;
    }

    @Override
    protected void init() {
        panelH = 40 + HorseRace.HORSES * LANE + 18;
        left = (width - PANEL_W) / 2;
        top = Math.max(4, (height - panelH) / 2);
    }

    @Override
    public void tick() {
        if (minecraft.level != null && minecraft.level.getGameTime() >= HorseRaceClient.deadline()) {
            onClose(); // the server picks now
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
        graphics.fill(left - 1, top - 1, left + PANEL_W + 1, top + panelH + 1, 0xFF8A6A1E);
        graphics.fill(left, top, left + PANEL_W, top + panelH, 0xF0181410);
        graphics.centeredText(font, title.copy().withStyle(ChatFormatting.BOLD), left + PANEL_W / 2, top + 6, GOLD);
        Component ask = gambler
                ? Component.translatable(winner < 0 ? "betterpvp.trim.horse_gambler.ui.pick_winner" : "betterpvp.trim.horse_gambler.ui.pick_last")
                : Component.translatable("betterpvp.trim.horse_gambler.ui.bet", gamblerName);
        graphics.centeredText(font, ask, left + PANEL_W / 2, top + 19, 0xFFFFFFFF);

        long now = minecraft.level == null ? 0L : minecraft.level.getGameTime();
        long left = Math.max(0L, HorseRaceClient.deadline() - now);
        String seconds = String.valueOf((left + 19) / 20);
        graphics.text(font, seconds + "s", this.left + PANEL_W - 6 - font.width(seconds + "s"), top + 6, left < 60 ? 0xFFFF5555 : 0xFFAAAAAA, true);

        int hovered = laneAt(mouseX, mouseY);
        for (int horse = 0; horse < HorseRace.HORSES; horse++) {
            int y = laneY(horse);
            boolean taken = horse == winner;
            int background = taken ? 0xFF3C3210 : horse == hovered ? 0xFF2C2C34 : 0xFF202024;
            graphics.fill(this.left + 6, y, this.left + PANEL_W - 6, y + LANE - 2, background);
            graphics.fill(this.left + 6, y, this.left + 9, y + LANE - 2, HorseRaceClient.COLORS[horse]);
            graphics.text(font, String.valueOf(horse + 1), this.left + 14, y + 12, HorseRaceClient.COLORS[horse], true);
            float walk = horse == hovered ? (now + partial) * 0.6F : 0.0F;
            HorseRaceClient.drawHorse(graphics, horse, this.left + 24, y - 2, this.left + 76, y + LANE - 2, walk, horse == hovered ? 0.6F : 0.0F);
            graphics.text(font, HorseRaceClient.horseName(horse), this.left + 84, y + 12, 0xFFFFFFFF, true);
            if (taken) {
                Component tag = Component.translatable("betterpvp.trim.horse_gambler.ui.tag_winner");
                graphics.text(font, tag, this.left + PANEL_W - 12 - font.width(tag), y + 12, GOLD, true);
            }
        }
        Component hint = Component.translatable(gambler && winner >= 0 ? "betterpvp.trim.horse_gambler.ui.hint_undo" : "betterpvp.trim.horse_gambler.ui.hint");
        graphics.centeredText(font, hint, this.left + PANEL_W / 2, top + panelH - 13, 0xFF77706A);
        super.extractRenderState(graphics, mouseX, mouseY, partial);
    }

    private int laneY(int horse) {
        return top + 34 + horse * LANE;
    }

    private int laneAt(double mouseX, double mouseY) {
        if (mouseX < left + 6 || mouseX >= left + PANEL_W - 6) {
            return -1;
        }
        for (int horse = 0; horse < HorseRace.HORSES; horse++) {
            int y = laneY(horse);
            if (mouseY >= y && mouseY < y + LANE - 2) {
                return horse;
            }
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            int horse = laneAt(event.x(), event.y());
            if (horse >= 0) {
                choose(horse);
                return true;
            }
        } else if (event.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT && gambler && winner >= 0) {
            winner = -1;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key >= GLFW.GLFW_KEY_1 && key < GLFW.GLFW_KEY_1 + HorseRace.HORSES) {
            choose(key - GLFW.GLFW_KEY_1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && gambler && winner >= 0) {
            winner = -1;
            return true;
        }
        return super.keyPressed(event);
    }

    private void choose(int horse) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        if (!gambler) {
            HorseRaceClient.send(raceId, horse, -1);
            onClose();
        } else if (winner < 0) {
            winner = horse;
        } else if (horse != winner) {
            HorseRaceClient.send(raceId, winner, horse);
            onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
