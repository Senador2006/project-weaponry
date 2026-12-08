package com.betterpvp.item;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.betterpvp.backslot.BackSlot;
import com.betterpvp.registry.ModItems;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;

/**
 * The Guia do Project Weaponry (v1.2.0, Etapa A): the right button opens the vanilla book screen.
 * The pages aren't written into the item: they are translation keys ({@code guide.betterpvp.page.N}),
 * so every client reads them in its own language and a guide someone already has shows the new text
 * when the mod updates.
 *
 * <p>The keys also go into a default {@code written_book_content} component (default components
 * aren't saved with the item), which is what lets the vanilla lectern show the guide: the Torre do
 * Vento has one on its terrace.
 */
public class GuideItem extends Item {
    /** Pages of the guide: {@code guide.betterpvp.page.1} to {@code .PAGES}. */
    public static final int PAGES = 16;
    public static final String TITLE = "Project Weaponry";

    /** Client hook: opens the book screen (set by the client setup, so this class never loads client code). */
    public static Consumer<List<Component>> opener = pages -> {
    };

    public GuideItem(Properties properties) {
        super(properties);
    }

    public static Item.Properties properties(Item.Properties properties) {
        return properties.stacksTo(1).rarity(Rarity.UNCOMMON)
                .component(DataComponents.WRITTEN_BOOK_CONTENT, content())
                .component(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT.withHidden(DataComponents.WRITTEN_BOOK_CONTENT, true));
    }

    /** The pages, as translatable text. */
    public static List<Component> pages() {
        List<Component> pages = new ArrayList<>();
        for (int i = 1; i <= PAGES; i++) {
            pages.add(Component.translatable("guide.betterpvp.page." + i));
        }
        return pages;
    }

    private static WrittenBookContent content() {
        List<Filterable<Component>> pages = pages().stream().map(Filterable::passThrough).toList();
        return new WrittenBookContent(Filterable.passThrough(TITLE), TITLE, 0, pages, true);
    }

    /** Whether {@code player} already has a guide (inventory, hands, armor, back slot). */
    public static boolean carries(Player player) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(ModItems.GUIDE.get())) {
                return true;
            }
        }
        return player.containerMenu.getCarried().is(ModItems.GUIDE.get()) || BackSlot.item(player).is(ModItems.GUIDE.get());
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            opener.accept(pages());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.betterpvp.guide.desc").withStyle(ChatFormatting.GRAY));
    }
}
