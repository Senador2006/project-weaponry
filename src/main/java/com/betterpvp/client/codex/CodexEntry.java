package com.betterpvp.client.codex;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.KeyMapping;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * One feature in the {@link CodexScreen}: its card in the list and its page. The text is looked up
 * every time it is shown, so a language change or a server's config (the trims' recharges) shows
 * right away.
 */
public final class CodexEntry {
    /** A key shown as a chip: the player's current binding and what it does. */
    public record KeyHint(Supplier<KeyMapping> key, String label) {
    }

    /** What the armor stand on the page wears and holds. */
    public record Look(ItemStack mainHand, ItemStack offHand, ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet) {
        public static Look holding(ItemStack mainHand) {
            return new Look(mainHand, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
        }

        public static Look dual(ItemStack mainHand, ItemStack offHand) {
            return new Look(mainHand, offHand, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
        }

        public static Look armor(ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet) {
            return new Look(ItemStack.EMPTY, ItemStack.EMPTY, head, chest, legs, feet);
        }

        public ItemStack get(EquipmentSlot slot) {
            return switch (slot) {
                case MAINHAND -> mainHand;
                case OFFHAND -> offHand;
                case HEAD -> head;
                case CHEST -> chest;
                case LEGS -> legs;
                case FEET -> feet;
                default -> ItemStack.EMPTY;
            };
        }
    }

    private final String id;
    private final CodexCategory category;
    private final String since;
    private final Supplier<ItemStack> icon;
    private @Nullable String updatedIn;
    private final List<KeyHint> keys = new ArrayList<>();
    private final List<String> related = new ArrayList<>();
    private @Nullable Supplier<Look> look;
    private Supplier<Component> title;
    private Supplier<@Nullable Component> subtitle = () -> null;
    private Supplier<List<Component>> paragraphs;
    private Supplier<List<Component>> facts = List::of;

    CodexEntry(String id, CodexCategory category, String since, Supplier<ItemStack> icon) {
        this.id = id;
        this.category = category;
        this.since = since;
        this.icon = icon;
        this.title = () -> Component.translatable("guide.betterpvp.e." + id);
        this.paragraphs = () -> text("guide.betterpvp.e." + id + ".desc");
        this.look = () -> Look.holding(icon.get());
    }

    /** The lines of a translation, split at its line breaks; read as is, so a "%" needs no escaping. */
    static List<Component> text(String key) {
        List<Component> lines = new ArrayList<>();
        for (String line : Language.getInstance().getOrDefault(key).split("\n")) {
            lines.add(Component.literal(line));
        }
        return lines;
    }

    // ---- building (the catalog) ----

    CodexEntry keys(KeyHint... hints) {
        keys.addAll(List.of(hints));
        return this;
    }

    CodexEntry related(String... ids) {
        related.addAll(List.of(ids));
        return this;
    }

    CodexEntry look(@Nullable Supplier<Look> look) {
        this.look = look;
        return this;
    }

    /** Changed by {@code version}: the AJUSTADO badge while that is the mod's version. */
    CodexEntry updated(String version) {
        this.updatedIn = version;
        return this;
    }

    CodexEntry title(Supplier<Component> title) {
        this.title = title;
        return this;
    }

    CodexEntry subtitle(Supplier<@Nullable Component> subtitle) {
        this.subtitle = subtitle;
        return this;
    }

    CodexEntry paragraphs(Supplier<List<Component>> paragraphs) {
        this.paragraphs = paragraphs;
        return this;
    }

    CodexEntry facts(Supplier<List<Component>> facts) {
        this.facts = facts;
        return this;
    }

    // ---- reading (the screen) ----

    public String id() {
        return id;
    }

    public CodexCategory category() {
        return category;
    }

    public String since() {
        return since;
    }

    /** Changed in the current version (but older): the AJUSTADO badge. */
    public boolean isUpdated() {
        return updatedIn != null && updatedIn.equals(CodexCatalog.currentVersion());
    }

    public ItemStack icon() {
        return icon.get();
    }

    public List<KeyHint> keys() {
        return keys;
    }

    public List<String> related() {
        return related;
    }

    public @Nullable Look look() {
        return look == null ? null : look.get();
    }

    public Component title() {
        return title.get();
    }

    public @Nullable Component subtitle() {
        return subtitle.get();
    }

    public List<Component> paragraphs() {
        return paragraphs.get();
    }

    public List<Component> facts() {
        return facts.get();
    }

    /** Everything the search looks in, lower case. */
    public String searchText() {
        StringBuilder text = new StringBuilder(title().getString());
        Component sub = subtitle();
        if (sub != null) {
            text.append(' ').append(sub.getString());
        }
        for (Component line : paragraphs()) {
            text.append(' ').append(line.getString());
        }
        text.append(' ').append(Component.translatable("guide.betterpvp.cat." + category.key()).getString());
        return text.toString().toLowerCase(Locale.ROOT);
    }
}
