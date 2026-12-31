package com.betterpvp.client;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponRules;
import com.betterpvp.combo.ComboData;
import com.betterpvp.combo.ComboData.Phase;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.ComboConfig;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Combo HUD under the crosshair, for the weapon in hand:
 * <ul>
 * <li>counting: one square per hit needed (filled = landed); hidden at 0 hits</li>
 * <li>perk: a colored bar with the time left (or one square per remaining use)</li>
 * <li>Reload Time: a grey bar with the seconds left</li>
 * </ul>
 * With a bow, the CartPvP combo shows on a second row when it has progress.
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class ComboHud {
    private static final int OFFSET_Y = 20;
    private static final int ROW_HEIGHT = 8;
    private static final int SQUARE = 4;
    private static final int GAP = 2;
    private static final int BAR_WIDTH = 40;
    private static final int BAR_HEIGHT = 3;

    private static final int COLOR_EMPTY = 0x90404040;
    private static final int COLOR_BACKGROUND = 0x80000000;
    private static final int COLOR_RELOAD = 0xFF8A8A8A;
    private static final int COLOR_PARRY = 0xFFFFFFFF;

    @SubscribeEvent
    static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, Identifier.fromNamespaceAndPath(BetterPvP.MODID, "combo"), ComboHud::render);
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || !Combos.enabled() || minecraft.gui.hud.isHidden()) {
            return;
        }
        int centerX = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() / 2 + OFFSET_Y;
        long now = player.level().getGameTime();
        ComboType type = heldCombo(player);
        if (type != null) {
            ComboData data = Combos.data(player);
            if (renderRow(graphics, minecraft, data, type, centerX, y, now)) {
                if (type.isDupla()) {
                    // The dupla's name to the left of its row.
                    String name = net.minecraft.client.resources.language.I18n.get("betterpvp.combo." + type.configName);
                    graphics.text(minecraft.font, name, centerX - BAR_WIDTH / 2 - 4 - minecraft.font.width(name), y - 2,
                            type.color, true);
                }
                y += ROW_HEIGHT;
            }
            ComboType second = type == ComboType.BOW ? ComboType.CART : type == ComboType.SPEAR_PIERCE ? ComboType.SPEAR_LUNGE : null;
            if (second != null && renderRow(graphics, minecraft, data, second, centerX, y, now)) {
                y += ROW_HEIGHT;
            }
        }
        renderParry(graphics, minecraft, player, centerX, y, now);
    }

    /** Parry: a white bar while the window is open, the Reload Time bar with seconds after it. */
    private static void renderParry(GuiGraphicsExtractor graphics, Minecraft minecraft, LocalPlayer player, int centerX, int y, long now) {
        if (!com.betterpvp.combat.ParryMechanics.isEnabled()) {
            return;
        }
        com.betterpvp.combat.ParryData parry = com.betterpvp.combat.ParryMechanics.data(player);
        String label = net.minecraft.client.resources.language.I18n.get("betterpvp.hud.parry");
        int labelX = centerX - BAR_WIDTH / 2 - 4 - minecraft.font.width(label);
        if (parry.isWindowOpen(now)) {
            drawBar(graphics, centerX, y, 1.0F, COLOR_PARRY);
            graphics.text(minecraft.font, label, labelX, y - 3, COLOR_PARRY, true);
        } else if (parry.isReloading(now)) {
            long ticksLeft = parry.cooldownEnd - now;
            drawBar(graphics, centerX, y, ticksLeft / (float) Math.max(1, parry.cooldownTotal), COLOR_RELOAD);
            graphics.text(minecraft.font, label, labelX, y - 3, COLOR_RELOAD, true);
            graphics.text(minecraft.font, (ticksLeft + 19) / 20 + "s", centerX + BAR_WIDTH / 2 + 4, y - 3, COLOR_RELOAD, true);
        }
    }

    /** Draws one combo's state; returns false if there was nothing to show. */
    private static boolean renderRow(GuiGraphicsExtractor graphics, Minecraft minecraft, ComboData data, ComboType type,
                                     int centerX, int y, long now) {
        ComboConfig.Entry config = ComboConfig.get(type);
        Phase phase = data.phase(type);
        switch (phase) {
            case COUNTING -> {
                int count = data.count(type);
                if (count <= 0) {
                    return false;
                }
                drawSquares(graphics, centerX, y, config.hits().get(), count, type.color);
            }
            case PERK -> {
                int maxCharges = config.perkCharges().get();
                if (maxCharges > 0) {
                    drawSquares(graphics, centerX, y, maxCharges, data.charges(type), type.color);
                } else {
                    float left = (data.phaseEnd(type) - now) / (float) Math.max(1, config.perkTicks().get());
                    drawBar(graphics, centerX, y, left, type.color);
                }
            }
            case RELOAD -> {
                long ticksLeft = Math.max(0, data.phaseEnd(type) - now);
                float left = ticksLeft / (float) Math.max(1, config.reload().get());
                drawBar(graphics, centerX, y, left, COLOR_RELOAD);
                String seconds = (ticksLeft + 19) / 20 + "s";
                graphics.text(minecraft.font, seconds, centerX + BAR_WIDTH / 2 + 4, y - 3, COLOR_RELOAD, true);
            }
        }
        return true;
    }

    private static void drawSquares(GuiGraphicsExtractor graphics, int centerX, int y, int total, int filled, int color) {
        int width = total * SQUARE + (total - 1) * GAP;
        int x = centerX - width / 2;
        for (int i = 0; i < total; i++) {
            int x0 = x + i * (SQUARE + GAP);
            graphics.fill(x0, y, x0 + SQUARE, y + SQUARE, i < filled ? color : COLOR_EMPTY);
        }
    }

    private static void drawBar(GuiGraphicsExtractor graphics, int centerX, int y, float fraction, int color) {
        int x = centerX - BAR_WIDTH / 2;
        float clamped = Math.max(0.0F, Math.min(1.0F, fraction));
        graphics.fill(x - 1, y - 1, x + BAR_WIDTH + 1, y + BAR_HEIGHT + 1, COLOR_BACKGROUND);
        graphics.fill(x, y, x + Math.round(BAR_WIDTH * clamped), y + BAR_HEIGHT, color);
    }

    /** The combo that belongs to the weapon in the main hand (dual wielding wins over a single sword). */
    static ComboType heldCombo(LocalPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (WeaponRules.isDualWielding(player)) {
            return ComboType.DUAL;
        }
        if (WeaponRules.isGuardian(player)) {
            return ComboType.GUARDIAN;
        }
        if (WeaponRules.isMainGauche(player)) {
            return ComboType.MAIN_GAUCHE;
        }
        if (WeaponRules.isTwins(player)) {
            return ComboType.TWINS;
        }
        if (com.betterpvp.combat.Gladiator.isGladiator(player)) {
            return ComboType.GLADIATOR;
        }
        if (com.betterpvp.combat.AbyssBlade.isAbyssBlade(main)) {
            return ComboType.ABYSS_BLADE;
        }
        if (com.betterpvp.combat.Earthbreaker.isEarthbreaker(main)) {
            return ComboType.EARTHBREAKER;
        }
        if (com.betterpvp.combat.ThunderHammer.isThunderHammer(main)) {
            return ComboType.THUNDER_HAMMER;
        }
        if (com.betterpvp.combat.SonicCrossbow.isSonicCrossbow(main)) {
            return ComboType.SONIC_CROSSBOW;
        }
        if (com.betterpvp.combat.DragonHalberd.isDragonHalberd(main)) {
            return ComboType.DRAGON_HALBERD;
        }
        if (com.betterpvp.combat.AtomicKatana.isAtomicKatana(main)) {
            return ComboType.ATOMIC;
        }
        if (WeaponRules.isKatana(main)) {
            return ComboType.KATANA;
        }
        if (WeaponRules.isStaff(main)) {
            return ComboType.STAFF;
        }
        if (WeaponRules.isSword(main)) {
            return ComboType.SWORD;
        }
        if (WeaponRules.isBulwark(player)) {
            return ComboType.BULWARK;
        }
        if (WeaponRules.isBrawler(player)) {
            return ComboType.BRAWLER;
        }
        if (WeaponRules.isMace(main)) {
            return ComboType.MACE;
        }
        if (WeaponRules.isDagger(main)) {
            return ComboType.DAGGER;
        }
        if (com.betterpvp.combat.GrimReaper.isGrimReaper(main)) {
            return ComboType.REAPER;
        }
        if (WeaponRules.isScythe(main)) {
            return ComboType.SCYTHE;
        }
        if (WeaponRules.isGlove(main)) {
            return ComboType.GLOVE;
        }
        if (WeaponRules.isAxe(main)) {
            return ComboType.AXE;
        }
        if (main.is(Items.BOW)) {
            return ComboType.BOW;
        }
        if (main.is(Items.CROSSBOW)) {
            return ComboType.CROSSBOW;
        }
        if (main.is(Items.TRIDENT)) {
            return ComboType.TRIDENT;
        }
        if (com.betterpvp.combat.BloodTrident.isBloodTrident(main)) {
            return ComboType.BLOOD_TRIDENT;
        }
        if (WeaponRules.isSpear(main)) {
            return ComboType.SPEAR_PIERCE;
        }
        return null;
    }

    private ComboHud() {}
}
