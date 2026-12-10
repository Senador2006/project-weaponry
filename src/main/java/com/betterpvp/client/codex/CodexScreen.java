package com.betterpvp.client.codex;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import com.betterpvp.client.codex.CodexEntry.KeyHint;
import com.betterpvp.client.codex.CodexEntry.Look;

import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;

/**
 * The guide (v1.3.1): a codex of every feature instead of a book. Tabs by category (and one for
 * what's new), a searchable list and a page with the item, an armor stand you can spin wearing or
 * holding it, your real key bindings, the server's numbers for trims and combinations, and links to
 * related features. Opened by the guide item; a lectern still shows the old pages.
 */
public final class CodexScreen extends Screen {
    private static final int ROW = 18;
    private static final int TAB = 22;
    private static final int HEADER = 20;
    private static final int LINE = 10;
    /** The preview stand's id: negative, so no real entity has it. */
    private static final int STAND_ID = -0x50C0DE;

    private static final int FRAME = 0xFF05070A;
    private static final int PANEL = 0xF2151A21;
    private static final int HEADER_BG = 0xFF1D232D;
    private static final int WELL = 0xFF0E1116;
    private static final int ROW_HOVER = 0xFF1E242D;
    private static final int ROW_SELECTED = 0xFF283140;
    private static final int TEXT = 0xFFDADDE2;
    private static final int MUTED = 0xFF8A919C;
    private static final int GOLD = 0xFFF2C14E;
    private static final int NEW = 0xFF55D57A;
    private static final int UPDATED = 0xFFFFB13B;

    /** Where the guide was left, for the next time it opens. */
    private static CodexCategory lastCategory = CodexCategory.NEW;
    private static @Nullable String lastEntry;

    private CodexCategory category = lastCategory;
    private List<CodexEntry> shown = List.of();
    private @Nullable CodexEntry selected;
    private final Deque<String> history = new ArrayDeque<>();
    private @Nullable EditBox search;
    private String query = "";

    // layout (screen coordinates)
    private int left, top, panelW, panelH, tabsY, bodyY, bodyH, listX, listW, detailX, detailW, pageY, textX, textW;
    private int standX, standW;
    private double listScroll;
    private double pageScroll;
    private int pageHeight;
    private final List<Line> lines = new ArrayList<>();
    private final List<Chip> chips = new ArrayList<>();

    // the armor stand
    private @Nullable ArmorStand stand;
    private float yaw = 30.0F;
    private float pitch;
    private boolean dragging;
    private boolean touched;

    /** A line of the page, relative to the text column's top-left before scrolling. */
    private record Line(FormattedCharSequence text, int x, int y, int color) {
    }

    /** A box on the page: a key (target null) or a link to another entry. */
    private record Chip(int x, int y, int w, int h, Component left, @Nullable Component right, @Nullable ItemStack icon, @Nullable String target) {
    }

    public CodexScreen() {
        super(Component.translatable("guide.betterpvp.ui.title"));
    }

    // ---- layout ----

    @Override
    protected void init() {
        panelW = Math.min(width - 12, 470);
        panelH = Math.min(height - 12, 280);
        left = (width - panelW) / 2;
        top = (height - panelH) / 2;
        tabsY = top + HEADER + 3;
        bodyY = tabsY + TAB + 3;
        bodyH = top + panelH - 14 - bodyY;
        listX = left + 6;
        listW = Mth.clamp(panelW * 31 / 100, 110, 150);
        detailX = listX + listW + 5;
        detailW = left + panelW - 6 - detailX;
        pageY = bodyY + 44;

        int searchW = Math.min(130, panelW / 3);
        EditBox box = new EditBox(font, left + panelW - searchW - 6, top + 4, searchW, 12, Component.translatable("guide.betterpvp.ui.search"));
        box.setHint(Component.translatable("guide.betterpvp.ui.search").withStyle(ChatFormatting.DARK_GRAY));
        box.setMaxLength(40);
        box.setValue(query);
        box.setResponder(value -> {
            query = value;
            refilter();
        });
        search = addRenderableWidget(box);

        refilter();
        if (selected == null) {
            CodexEntry last = lastEntry == null ? null : CodexCatalog.byId(lastEntry);
            if (last != null && shown.contains(last)) {
                select(last, false, false);
            } else if (!shown.isEmpty()) {
                select(shown.get(0), false, false);
            }
        } else {
            layoutPage();
        }
    }

    @Override
    protected void setInitialFocus() {
        // nothing focused: typing anywhere starts a search
    }

    private void refilter() {
        String text = query.trim().toLowerCase(Locale.ROOT);
        if (text.isEmpty()) {
            shown = CodexCatalog.of(category);
        } else {
            String[] words = text.split("\\s+");
            List<CodexEntry> found = new ArrayList<>();
            for (CodexEntry entry : CodexCatalog.entries()) {
                String haystack = entry.searchText();
                boolean all = true;
                for (String word : words) {
                    if (!haystack.contains(word)) {
                        all = false;
                        break;
                    }
                }
                if (all) {
                    found.add(entry);
                }
            }
            shown = found;
        }
        listScroll = 0;
    }

    private void setCategory(CodexCategory next, boolean selectFirst) {
        if (search != null && !query.isEmpty()) {
            search.setValue("");
        }
        category = next;
        lastCategory = next;
        refilter();
        if (selectFirst && !shown.isEmpty()) {
            select(shown.get(0), true, true);
        }
        click();
    }

    private void select(CodexEntry entry, boolean remember, boolean sound) {
        if (remember && selected != null && selected != entry) {
            history.push(selected.id());
            while (history.size() > 32) {
                history.removeLast();
            }
        }
        selected = entry;
        lastEntry = entry.id();
        pageScroll = 0;
        yaw = 30.0F;
        pitch = 0.0F;
        touched = false;
        buildStand();
        layoutPage();
        if (sound) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
        }
        // keep the selected row in view
        int index = shown.indexOf(entry);
        if (index >= 0) {
            int rowTop = index * ROW;
            if (rowTop < listScroll) {
                listScroll = rowTop;
            } else if (rowTop + ROW > listScroll + bodyH) {
                listScroll = rowTop + ROW - bodyH;
            }
        }
    }

    private void buildStand() {
        stand = null;
        if (selected == null || minecraft.level == null) {
            return;
        }
        Look look = selected.look();
        if (look == null) {
            return;
        }
        ArmorStand armorStand = new ArmorStand(minecraft.level, 0.0, 0.0, 0.0);
        // never added to the world, but the item models ask for an id (their random seed)
        armorStand.setId(STAND_ID);
        armorStand.setShowArms(true);
        armorStand.setNoBasePlate(true);
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD,
                EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            armorStand.setItemSlot(slot, look.get(slot).copy());
        }
        stand = armorStand;
    }

    /** Lays the page's text out in the text column (after the stand, when there is one). */
    private void layoutPage() {
        lines.clear();
        chips.clear();
        if (selected == null) {
            return;
        }
        standX = detailX + 6;
        standW = stand == null ? 0 : Mth.clamp(detailW * 30 / 100, 54, 92);
        textX = stand == null ? detailX + 8 : standX + standW + 8;
        textW = Math.max(60, detailX + detailW - 10 - textX);

        int y = 0;
        Component subtitle = selected.subtitle();
        if (subtitle != null) {
            for (FormattedCharSequence line : font.split(subtitle.copy().withStyle(ChatFormatting.GOLD), textW)) {
                lines.add(new Line(line, 0, y, GOLD));
                y += LINE;
            }
            y += 4;
        }

        if (!selected.keys().isEmpty()) {
            y = label("guide.betterpvp.ui.keys", y);
            int x = 0;
            for (KeyHint hint : selected.keys()) {
                KeyMapping key = hint.key().get();
                Component bound = key.isUnbound() ? Component.translatable("guide.betterpvp.ui.unbound") : key.getTranslatedKeyMessage();
                Component what = Component.translatable("guide.betterpvp.k." + hint.label());
                int w = font.width(bound) + font.width(what) + 16;
                if (x > 0 && x + w > textW) {
                    x = 0;
                    y += 15;
                }
                chips.add(new Chip(x, y, w, 13, bound, what, null, null));
                x += w + 4;
            }
            y += 19;
        }

        for (Component paragraph : selected.paragraphs()) {
            String raw = paragraph.getString();
            boolean bullet = raw.startsWith("• ");
            Component body = bullet ? Component.literal(raw.substring(2)).withStyle(paragraph.getStyle()) : paragraph;
            int indent = bullet ? 8 : 0;
            boolean first = true;
            for (FormattedCharSequence line : font.split(body, textW - indent)) {
                if (bullet && first) {
                    lines.add(new Line(Component.literal("•").getVisualOrderText(), 1, y, GOLD));
                }
                lines.add(new Line(line, indent, y, TEXT));
                y += LINE;
                first = false;
            }
            y += bullet ? 1 : 4;
        }

        List<Component> facts = selected.facts();
        if (!facts.isEmpty()) {
            y += 2;
            for (Component fact : facts) {
                for (FormattedCharSequence line : font.split(fact, textW)) {
                    lines.add(new Line(line, 0, y, TEXT));
                    y += LINE;
                }
            }
            y += 4;
        }

        List<CodexEntry> related = new ArrayList<>();
        for (String id : selected.related()) {
            CodexEntry entry = CodexCatalog.byId(id);
            if (entry != null && entry != selected) {
                related.add(entry);
            }
        }
        if (!related.isEmpty()) {
            y = label("guide.betterpvp.ui.related", y + 2);
            int x = 0;
            for (CodexEntry entry : related) {
                Component name = entry.title();
                int w = Math.min(textW, font.width(name) + 25);
                if (x > 0 && x + w > textW) {
                    x = 0;
                    y += 21;
                }
                chips.add(new Chip(x, y, w, 19, name, null, entry.icon(), entry.id()));
                x += w + 4;
            }
            y += 21;
        }
        pageHeight = y;
        pageScroll = Mth.clamp(pageScroll, 0, maxPageScroll());
    }

    private int label(String key, int y) {
        lines.add(new Line(Component.translatable(key).withStyle(ChatFormatting.GRAY).getVisualOrderText(), 0, y, MUTED));
        return y + LINE + 1;
    }

    private int pageBottom() {
        return bodyY + bodyH - 4;
    }

    private double maxPageScroll() {
        return Math.max(0, pageHeight - (pageBottom() - pageY));
    }

    private double maxListScroll() {
        return Math.max(0, shown.size() * ROW - bodyH);
    }

    // ---- drawing ----

    @Override
    public void tick() {
        if (!dragging && !touched) {
            yaw += 2.0F;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
        int accent = (selected != null ? selected.category() : category).color();
        graphics.fill(left - 1, top - 1, left + panelW + 1, top + panelH + 1, FRAME);
        graphics.fill(left, top, left + panelW, top + panelH, PANEL);
        graphics.fill(left, top, left + panelW, top + HEADER, HEADER_BG);
        graphics.fill(left, top + HEADER, left + panelW, top + HEADER + 1, accent);
        graphics.text(font, Component.literal("⚔ ").append(title).withStyle(ChatFormatting.BOLD), left + 8, top + 6, GOLD);
        int titleEnd = left + 8 + font.width(Component.literal("⚔ ").append(title).withStyle(ChatFormatting.BOLD)) + 6;
        Component count = Component.translatable("guide.betterpvp.ui.count", CodexCatalog.entries().size());
        if (search != null && titleEnd + font.width(count) < search.getX() - 6) {
            graphics.text(font, count, titleEnd, top + 6, MUTED, false);
        }

        drawTabs(graphics, mouseX, mouseY);
        drawList(graphics, mouseX, mouseY);
        drawPage(graphics, mouseX, mouseY, partial);

        Component hint = Component.translatable("guide.betterpvp.ui.hint");
        graphics.centeredText(font, hint, left + panelW / 2, top + panelH - 11, 0xFF5E6570);

        super.extractRenderState(graphics, mouseX, mouseY, partial);
    }

    private void drawTabs(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        CodexCategory[] categories = CodexCategory.values();
        boolean searching = !query.isBlank();
        for (int i = 0; i < categories.length; i++) {
            CodexCategory cat = categories[i];
            int x = left + 6 + i * TAB;
            boolean active = !searching && cat == category;
            boolean hover = inside(mouseX, mouseY, x, tabsY, TAB - 2, TAB - 2);
            graphics.fill(x, tabsY, x + TAB - 2, tabsY + TAB - 2, active ? darken(cat.color()) : hover ? ROW_HOVER : WELL);
            graphics.fill(x, tabsY + TAB - 4, x + TAB - 2, tabsY + TAB - 2, active ? cat.color() : hover ? 0xFF3A4350 : 0xFF222831);
            graphics.item(cat.icon(), x + 2, tabsY + 1);
            if (cat == CodexCategory.NEW) {
                graphics.fill(x + TAB - 6, tabsY + 1, x + TAB - 3, tabsY + 4, NEW);
            }
            if (hover) {
                graphics.setTooltipForNextFrame(font, cat.title(), mouseX, mouseY);
            }
        }
        int labelX = left + 6 + categories.length * TAB + 4;
        Component label = searching ? Component.translatable("guide.betterpvp.ui.results", shown.size()) : category.title();
        int color = searching ? GOLD : category.color();
        if (labelX + font.width(label) < left + panelW - 6) {
            graphics.text(font, label, labelX, tabsY + 6, color);
        }
    }

    private void drawList(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.fill(listX, bodyY, listX + listW, bodyY + bodyH, WELL);
        if (shown.isEmpty()) {
            graphics.centeredText(font, Component.translatable("guide.betterpvp.ui.none"), listX + listW / 2, bodyY + 12, MUTED);
            return;
        }
        boolean searching = !query.isBlank();
        graphics.enableScissor(listX, bodyY, listX + listW, bodyY + bodyH);
        for (int i = 0; i < shown.size(); i++) {
            int y = bodyY + i * ROW - (int) listScroll;
            if (y + ROW < bodyY || y > bodyY + bodyH) {
                continue;
            }
            CodexEntry entry = shown.get(i);
            boolean isSelected = entry == selected;
            boolean hover = inside(mouseX, mouseY, listX, y, listW, ROW) && mouseY >= bodyY && mouseY < bodyY + bodyH;
            if (isSelected || hover) {
                graphics.fill(listX, y, listX + listW, y + ROW, isSelected ? ROW_SELECTED : ROW_HOVER);
            }
            if (isSelected || searching) {
                graphics.fill(listX, y, listX + 2, y + ROW, entry.category().color());
            }
            graphics.item(entry.icon(), listX + 4, y + 1);
            int nameMax = listW - 24 - 8;
            String name = entry.title().getString();
            boolean cut = font.width(name) > nameMax;
            if (cut) {
                name = font.plainSubstrByWidth(name, nameMax - font.width("…")) + "…";
            }
            graphics.text(font, name, listX + 23, y + 5, isSelected ? 0xFFFFFFFF : 0xFFC4C9D0, false);
            int dot = CodexCatalog.isNew(entry) ? NEW : entry.isUpdated() ? UPDATED : 0;
            if (dot != 0) {
                graphics.fill(listX + listW - 7, y + 7, listX + listW - 3, y + 11, dot);
            }
            if (hover && (cut || dot != 0)) {
                List<Component> tip = new ArrayList<>();
                tip.add(entry.title());
                if (dot != 0) {
                    tip.add(badge(entry).copy().withStyle(dot == NEW ? ChatFormatting.GREEN : ChatFormatting.GOLD));
                }
                graphics.setComponentTooltipForNextFrame(font, tip, mouseX, mouseY);
            }
        }
        graphics.disableScissor();
        scrollbar(graphics, listX + listW - 2, bodyY, bodyH, listScroll, shown.size() * ROW);
    }

    private void drawPage(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
        graphics.fill(detailX, bodyY, detailX + detailW, bodyY + bodyH, 0xFF11151B);
        CodexEntry entry = selected;
        if (entry == null) {
            return;
        }
        int accent = entry.category().color();
        graphics.fill(detailX, bodyY, detailX + detailW, bodyY + 2, accent);

        // header: the big icon, the name, the category, the version
        graphics.fill(detailX + 5, bodyY + 6, detailX + 41, bodyY + 42, WELL);
        graphics.outline(detailX + 5, bodyY + 6, 36, 36, darken(accent));
        graphics.pose().pushMatrix();
        graphics.pose().translate(detailX + 7, bodyY + 8);
        graphics.pose().scale(2.0F, 2.0F);
        graphics.item(entry.icon(), 0, 0);
        graphics.pose().popMatrix();

        int headX = detailX + 47;
        int headMax = detailX + detailW - 22 - headX;
        Component name = entry.title();
        String nameText = name.getString();
        if (font.width(nameText) > headMax) {
            nameText = font.plainSubstrByWidth(nameText, headMax - font.width("…")) + "…";
        }
        graphics.text(font, Component.literal(nameText).withStyle(ChatFormatting.BOLD), headX, bodyY + 10, 0xFFFFFFFF);
        int x = headX;
        Component cat = entry.category().title();
        graphics.text(font, cat, x, bodyY + 24, accent, false);
        x += font.width(cat) + 6;
        Component since = Component.translatable("guide.betterpvp.ui.since", entry.since());
        if (x + font.width(since) < detailX + detailW - 6) {
            graphics.text(font, since, x, bodyY + 24, MUTED, false);
            x += font.width(since) + 6;
        }
        Component badge = badge(entry);
        if (badge != null && x + font.width(badge) + 6 < detailX + detailW - 4) {
            int w = font.width(badge) + 6;
            graphics.fill(x, bodyY + 22, x + w, bodyY + 33, CodexCatalog.isNew(entry) ? 0xFF2D7A45 : 0xFF8A5A12);
            graphics.text(font, badge, x + 3, bodyY + 24, 0xFFFFFFFF, false);
        }

        // back
        if (!history.isEmpty()) {
            int bx = detailX + detailW - 18;
            int by = bodyY + 6;
            boolean hover = inside(mouseX, mouseY, bx, by, 13, 13);
            graphics.fill(bx, by, bx + 13, by + 13, hover ? 0xFF3A4350 : WELL);
            graphics.centeredText(font, Component.literal("◀"), bx + 7, by + 3, hover ? 0xFFFFFFFF : MUTED);
            if (hover) {
                graphics.setTooltipForNextFrame(font, Component.translatable("guide.betterpvp.ui.back"), mouseX, mouseY);
            }
        }
        graphics.fill(detailX + 5, pageY - 3, detailX + detailW - 5, pageY - 2, 0xFF262D38);

        // the armor stand
        if (stand != null) {
            int bottom = pageBottom();
            graphics.fill(standX, pageY, standX + standW, bottom, WELL);
            graphics.outline(standX, pageY, standW, bottom - pageY, inside(mouseX, mouseY, standX, pageY, standW, bottom - pageY) || dragging
                    ? accent : 0xFF262D38);
            float shownYaw = yaw + (!dragging && !touched ? 2.0F * partial : 0.0F);
            drawStand(graphics, standX + 1, pageY + 1, standX + standW - 1, bottom - 1, shownYaw, pitch);
            if (!dragging && inside(mouseX, mouseY, standX, pageY, standW, bottom - pageY)) {
                graphics.setTooltipForNextFrame(font, Component.translatable("guide.betterpvp.ui.drag"), mouseX, mouseY);
            }
        }

        // the text
        int bottom = pageBottom();
        graphics.enableScissor(textX - 2, pageY, detailX + detailW - 3, bottom);
        int baseY = pageY + 2 - (int) pageScroll;
        for (Line line : lines) {
            int ly = baseY + line.y();
            if (ly + LINE >= pageY && ly <= bottom) {
                graphics.text(font, line.text(), textX + line.x(), ly, line.color(), false);
            }
        }
        for (Chip chip : chips) {
            int cx = textX + chip.x();
            int cy = baseY + chip.y();
            if (cy + chip.h() < pageY || cy > bottom) {
                continue;
            }
            boolean hover = chip.target() != null && inside(mouseX, mouseY, cx, cy, chip.w(), chip.h()) && mouseY >= pageY && mouseY < bottom;
            if (chip.target() == null) {
                // a key: [ R ] Dash
                int keyW = font.width(chip.left()) + 6;
                graphics.fill(cx, cy, cx + chip.w(), cy + chip.h(), 0xFF1B2029);
                graphics.fill(cx, cy, cx + keyW, cy + chip.h(), 0xFF39414E);
                graphics.fill(cx, cy + chip.h() - 1, cx + keyW, cy + chip.h(), 0xFF20252E);
                graphics.text(font, chip.left(), cx + 3, cy + 2, 0xFFFFE07A, false);
                if (chip.right() != null) {
                    graphics.text(font, chip.right(), cx + keyW + 4, cy + 2, 0xFFC4C9D0, false);
                }
            } else {
                graphics.fill(cx, cy, cx + chip.w(), cy + chip.h(), hover ? 0xFF2E3746 : 0xFF1B2029);
                graphics.outline(cx, cy, chip.w(), chip.h(), hover ? accent : 0xFF2A313C);
                if (chip.icon() != null) {
                    graphics.item(chip.icon(), cx + 2, cy + 2);
                }
                String text = chip.left().getString();
                int max = chip.w() - 25;
                if (font.width(text) > max) {
                    text = font.plainSubstrByWidth(text, max - font.width("…")) + "…";
                }
                graphics.text(font, text, cx + 20, cy + 6, hover ? 0xFFFFFFFF : 0xFFC4C9D0, false);
            }
        }
        graphics.disableScissor();
        scrollbar(graphics, detailX + detailW - 4, pageY, bottom - pageY, pageScroll, pageHeight);
    }

    /** The stand, turned by {@code yaw} and tilted by {@code pitch}, fitted to the box. */
    private void drawStand(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, float yaw, float pitch) {
        if (stand == null) {
            return;
        }
        EntityRenderer<? super ArmorStand, ?> renderer = minecraft.getEntityRenderDispatcher().getRenderer(stand);
        EntityRenderState state = renderer.createRenderState(stand, 1.0F);
        state.shadowPieces.clear();
        state.outlineColor = 0;
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = 180.0F + yaw;
            living.yRot = 0.0F;
            living.xRot = 0.0F;
            living.boundingBoxWidth = living.boundingBoxWidth / living.scale;
            living.boundingBoxHeight = living.boundingBoxHeight / living.scale;
            living.scale = 1.0F;
        }
        Quaternionf tilt = new Quaternionf().rotateX(pitch * Mth.DEG_TO_RAD);
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).mul(tilt);
        int size = (int) Math.min((y1 - y0) / 2.5F, (x1 - x0) / 1.05F);
        Vector3f translation = new Vector3f(0.0F, state.boundingBoxHeight / 2.0F + 0.05F, 0.0F);
        graphics.entity(state, size, translation, rotation, tilt, x0, y0, x1, y1);
    }

    private void scrollbar(GuiGraphicsExtractor graphics, int x, int y, int h, double scroll, int content) {
        if (content <= h) {
            return;
        }
        int bar = Math.max(12, h * h / content);
        int at = y + (int) ((h - bar) * (scroll / (content - h)));
        graphics.fill(x, y, x + 2, y + h, 0xFF1A1F27);
        graphics.fill(x, at, x + 2, at + bar, 0xFF56606E);
    }

    private static @Nullable Component badge(CodexEntry entry) {
        if (CodexCatalog.isNew(entry)) {
            return Component.translatable("guide.betterpvp.ui.new");
        }
        return entry.isUpdated() ? Component.translatable("guide.betterpvp.ui.updated") : null;
    }

    private static int darken(int color) {
        int r = (color >> 16 & 0xFF) * 2 / 5;
        int g = (color >> 8 & 0xFF) * 2 / 5;
        int b = (color & 0xFF) * 2 / 5;
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    // ---- input ----

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        if (search != null && search.isMouseOver(mx, my)) {
            return super.mouseClicked(event, doubleClick);
        }
        unfocusSearch();
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_4) {
            back();
            return true;
        }
        if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        CodexCategory[] categories = CodexCategory.values();
        for (int i = 0; i < categories.length; i++) {
            if (inside(mx, my, left + 6 + i * TAB, tabsY, TAB - 2, TAB - 2)) {
                setCategory(categories[i], true);
                return true;
            }
        }
        if (inside(mx, my, listX, bodyY, listW, bodyH)) {
            int index = (int) ((my - bodyY + listScroll) / ROW);
            if (index >= 0 && index < shown.size()) {
                CodexEntry entry = shown.get(index);
                if (entry != selected) {
                    select(entry, true, true);
                }
            }
            return true;
        }
        if (selected != null && !history.isEmpty() && inside(mx, my, detailX + detailW - 18, bodyY + 6, 13, 13)) {
            back();
            return true;
        }
        if (stand != null && inside(mx, my, standX, pageY, standW, pageBottom() - pageY)) {
            dragging = true;
            touched = true;
            return true;
        }
        if (my >= pageY && my < pageBottom()) {
            int baseY = pageY + 2 - (int) pageScroll;
            for (Chip chip : chips) {
                if (chip.target() != null && inside(mx, my, textX + chip.x(), baseY + chip.y(), chip.w(), chip.h())) {
                    open(chip.target());
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Opens the entry with {@code id}, moving to its tab. */
    private void open(String id) {
        CodexEntry entry = CodexCatalog.byId(id);
        if (entry == null) {
            return;
        }
        if (query.isBlank() && !CodexCatalog.of(category).contains(entry)) {
            category = entry.category();
            lastCategory = category;
            refilter();
        }
        select(entry, true, true);
    }

    private void back() {
        while (!history.isEmpty()) {
            CodexEntry entry = CodexCatalog.byId(history.pop());
            if (entry != null) {
                if (query.isBlank() && !CodexCatalog.of(category).contains(entry)) {
                    category = entry.category();
                    lastCategory = category;
                    refilter();
                }
                select(entry, false, true);
                return;
            }
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging) {
            yaw += (float) dx * 2.5F;
            pitch = Mth.clamp(pitch + (float) dy * 1.5F, -35.0F, 35.0F);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (inside(mx, my, listX, bodyY, listW, bodyH)) {
            listScroll = Mth.clamp(listScroll - scrollY * ROW, 0, maxListScroll());
            return true;
        }
        if (inside(mx, my, detailX, pageY, detailW, pageBottom() - pageY)) {
            pageScroll = Mth.clamp(pageScroll - scrollY * 12, 0, maxPageScroll());
            return true;
        }
        if (inside(mx, my, left, tabsY, CodexCategory.values().length * TAB, TAB)) {
            cycleCategory(scrollY > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        boolean typing = search != null && search.isFocused();
        if (key == GLFW.GLFW_KEY_F && event.hasControlDown() && search != null) {
            setFocused(search);
            return true;
        }
        if (typing && key == GLFW.GLFW_KEY_ESCAPE) {
            if (!query.isEmpty()) {
                search.setValue("");
            }
            unfocusSearch();
            return true;
        }
        switch (key) {
            case GLFW.GLFW_KEY_UP -> {
                move(-1);
                return true;
            }
            case GLFW.GLFW_KEY_DOWN -> {
                move(1);
                return true;
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                if (typing) {
                    unfocusSearch();
                    if (!shown.isEmpty() && !shown.contains(selected)) {
                        select(shown.get(0), true, true);
                    }
                    return true;
                }
            }
            case GLFW.GLFW_KEY_PAGE_UP -> {
                pageScroll = Mth.clamp(pageScroll - 40, 0, maxPageScroll());
                return true;
            }
            case GLFW.GLFW_KEY_PAGE_DOWN -> {
                pageScroll = Mth.clamp(pageScroll + 40, 0, maxPageScroll());
                return true;
            }
            default -> {
            }
        }
        if (!typing) {
            if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) {
                cycleCategory(key == GLFW.GLFW_KEY_LEFT ? -1 : 1);
                return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                back();
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (search != null && !search.isFocused() && event.isAllowedChatCharacter() && !Character.isWhitespace(event.codepoint())) {
            setFocused(search);
        }
        return super.charTyped(event);
    }

    private void unfocusSearch() {
        if (search != null && search.isFocused()) {
            setFocused(null);
        }
    }

    private void move(int step) {
        if (shown.isEmpty()) {
            return;
        }
        int index = shown.indexOf(selected);
        int next = index < 0 ? 0 : Mth.clamp(index + step, 0, shown.size() - 1);
        if (shown.get(next) != selected) {
            select(shown.get(next), false, true);
        }
    }

    private void cycleCategory(int step) {
        CodexCategory[] categories = CodexCategory.values();
        setCategory(categories[Math.floorMod(category.ordinal() + step, categories.length)], true);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
