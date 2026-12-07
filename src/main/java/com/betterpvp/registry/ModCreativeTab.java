package com.betterpvp.registry;

import java.util.List;
import java.util.stream.IntStream;

import com.betterpvp.BetterPvP;
import com.betterpvp.altar.AltarBlock;
import com.betterpvp.item.AltarCompassItem;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The mod's own creative tab, "Project Weaponry", after the vanilla tabs. Everything the mod adds,
 * in groups: the tiered weapons, the special weapons and the Crown, the altars with their compasses,
 * the Battle Gadgets, the support items, and the enchanted books of the mod's enchantments at
 * every level. The mod's items are only here (and in the search tab).
 */
public final class ModCreativeTab {
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, BetterPvP.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.betterpvp.main"))
            .icon(() -> new ItemStack(ModItems.GRIM_REAPER.get()))
            .withTabsBefore(CreativeModeTabs.SPAWN_EGGS.identifier())
            .displayItems((parameters, output) -> {
                // tiered weapons: one row each, wood to netherite
                ModItems.DAGGERS.forEach(item -> output.accept(item.get()));
                ModItems.SCYTHES.forEach(item -> output.accept(item.get()));
                ModItems.GLOVES.forEach(item -> output.accept(item.get()));
                ModItems.KATANAS.forEach(item -> output.accept(item.get()));
                ModItems.STAFFS.forEach(item -> output.accept(item.get()));
                // throwing weapons and their papers (v1.2.0)
                output.accept(ModItems.KUNAI.get());
                output.accept(ModItems.SHURIKEN.get());
                ModItems.PAPERS.forEach(item -> output.accept(item.get()));
                // special weapons (made at the altars) and the Crown
                for (DeferredItem<?> item : List.of(ModItems.GRIM_REAPER, ModItems.BLOOD_TRIDENT, ModItems.ABYSS_BLADE,
                        ModItems.EARTHBREAKER, ModItems.THUNDER_HAMMER, ModItems.SONIC_CROSSBOW, ModItems.DRAGON_HALBERD, ModItems.ATOMIC_KATANA, ModItems.CROWN)) {
                    output.accept(item.get());
                }
                // each altar, then the compass that finds it
                for (AltarBlock.Kind kind : AltarBlock.Kind.values()) {
                    output.accept(ModItems.altarItem(kind));
                    output.accept(AltarCompassItem.of(kind));
                }
                // Battle Gadgets
                for (DeferredItem<?> item : List.of(ModItems.FLINT_DART, ModItems.WEB_BALL, ModItems.INK_POUCH, ModItems.GLOW_INK_POUCH,
                        ModItems.DRIPSTONE_SHARDS, ModItems.HONEY_FLASK, ModItems.COMBAT_BAG, ModItems.WHETSTONE)) {
                    output.accept(item.get());
                }
                ModItems.COATINGS.forEach(item -> output.accept(item.get()));
                // support
                output.accept(ModItems.BANDAGE.get());
                output.accept(ModItems.TRAINING_DUMMY.get());
                output.accept(ModItems.GUIDE.get());
                // the mod's enchantments as books, every level (like the vanilla books)
                parameters.holders().lookupOrThrow(Registries.ENCHANTMENT).listElements()
                        .filter(enchantment -> enchantment.key().identifier().getNamespace().equals(BetterPvP.MODID))
                        .sorted((a, b) -> a.key().identifier().getPath().compareTo(b.key().identifier().getPath()))
                        .flatMap(enchantment -> IntStream.rangeClosed(enchantment.value().getMinLevel(), enchantment.value().getMaxLevel())
                                .mapToObj(level -> EnchantmentHelper.createBook(new EnchantmentInstance(enchantment, level))))
                        .forEach(output::accept);
            })
            .build());

    public static void register(IEventBus modBus) {
        TABS.register(modBus);
    }

    private ModCreativeTab() {}
}
