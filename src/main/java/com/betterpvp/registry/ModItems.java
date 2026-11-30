package com.betterpvp.registry;

import java.util.List;

import com.betterpvp.BetterPvP;
import com.betterpvp.dummy.TrainingDummyItem;
import com.betterpvp.item.AbyssBladeItem;
import com.betterpvp.item.BandageItem;
import com.betterpvp.item.BloodTridentItem;
import com.betterpvp.item.DaggerItem;
import com.betterpvp.item.GloveItem;
import com.betterpvp.item.ScytheItem;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.Weapon;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The mod's own items. */
public final class ModItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(BetterPvP.MODID);

    private static final ResourceKey<CreativeModeTab> COMBAT_TAB =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("combat"));

    /** Places a training dummy (v0.2.0). */
    public static final DeferredItem<TrainingDummyItem> TRAINING_DUMMY = ITEMS.registerItem("training_dummy",
            TrainingDummyItem::new, properties -> properties.stacksTo(16));

    // ------------------------------------------------------------------ daggers (v0.3.0)
    public static final DeferredItem<DaggerItem> WOODEN_DAGGER = dagger("wooden_dagger", ToolMaterial.WOOD, false);
    public static final DeferredItem<DaggerItem> STONE_DAGGER = dagger("stone_dagger", ToolMaterial.STONE, false);
    public static final DeferredItem<DaggerItem> COPPER_DAGGER = dagger("copper_dagger", ToolMaterial.COPPER, false);
    public static final DeferredItem<DaggerItem> IRON_DAGGER = dagger("iron_dagger", ToolMaterial.IRON, false);
    public static final DeferredItem<DaggerItem> GOLDEN_DAGGER = dagger("golden_dagger", ToolMaterial.GOLD, false);
    public static final DeferredItem<DaggerItem> DIAMOND_DAGGER = dagger("diamond_dagger", ToolMaterial.DIAMOND, false);
    /** Upgraded from the diamond dagger at the smithing table, like the sword. */
    public static final DeferredItem<DaggerItem> NETHERITE_DAGGER = dagger("netherite_dagger", ToolMaterial.NETHERITE, true);

    /** Every dagger, from wood to netherite (creative tab order). */
    public static final List<DeferredItem<DaggerItem>> DAGGERS =
            List.of(WOODEN_DAGGER, STONE_DAGGER, COPPER_DAGGER, IRON_DAGGER, GOLDEN_DAGGER, DIAMOND_DAGGER, NETHERITE_DAGGER);

    // ------------------------------------------------------------------ scythes (v0.3.0)
    public static final DeferredItem<ScytheItem> WOODEN_SCYTHE = scythe("wooden_scythe", ToolMaterial.WOOD, false);
    public static final DeferredItem<ScytheItem> STONE_SCYTHE = scythe("stone_scythe", ToolMaterial.STONE, false);
    public static final DeferredItem<ScytheItem> COPPER_SCYTHE = scythe("copper_scythe", ToolMaterial.COPPER, false);
    public static final DeferredItem<ScytheItem> IRON_SCYTHE = scythe("iron_scythe", ToolMaterial.IRON, false);
    public static final DeferredItem<ScytheItem> GOLDEN_SCYTHE = scythe("golden_scythe", ToolMaterial.GOLD, false);
    public static final DeferredItem<ScytheItem> DIAMOND_SCYTHE = scythe("diamond_scythe", ToolMaterial.DIAMOND, false);
    /** Upgraded from the diamond scythe at the smithing table. */
    public static final DeferredItem<ScytheItem> NETHERITE_SCYTHE = scythe("netherite_scythe", ToolMaterial.NETHERITE, true);

    /** Every scythe, from wood to netherite (creative tab order). */
    public static final List<DeferredItem<ScytheItem>> SCYTHES =
            List.of(WOODEN_SCYTHE, STONE_SCYTHE, COPPER_SCYTHE, IRON_SCYTHE, GOLDEN_SCYTHE, DIAMOND_SCYTHE, NETHERITE_SCYTHE);

    /** Bandagem (v0.3.0): cures Sangramento and heals. */
    public static final DeferredItem<BandageItem> BANDAGE = ITEMS.registerItem("bandage", BandageItem::new,
            properties -> properties.stacksTo(16));

    // ------------------------------------------------------------------ gloves (v0.3.0)
    public static final DeferredItem<GloveItem> WOODEN_GLOVE = glove("wooden_glove", ToolMaterial.WOOD, false);
    public static final DeferredItem<GloveItem> STONE_GLOVE = glove("stone_glove", ToolMaterial.STONE, false);
    public static final DeferredItem<GloveItem> COPPER_GLOVE = glove("copper_glove", ToolMaterial.COPPER, false);
    public static final DeferredItem<GloveItem> IRON_GLOVE = glove("iron_glove", ToolMaterial.IRON, false);
    public static final DeferredItem<GloveItem> GOLDEN_GLOVE = glove("golden_glove", ToolMaterial.GOLD, false);
    public static final DeferredItem<GloveItem> DIAMOND_GLOVE = glove("diamond_glove", ToolMaterial.DIAMOND, false);
    /** Upgraded from the diamond glove at the smithing table. */
    public static final DeferredItem<GloveItem> NETHERITE_GLOVE = glove("netherite_glove", ToolMaterial.NETHERITE, true);

    /** Every glove, from wood to netherite (creative tab order). */
    public static final List<DeferredItem<GloveItem>> GLOVES =
            List.of(WOODEN_GLOVE, STONE_GLOVE, COPPER_GLOVE, IRON_GLOVE, GOLDEN_GLOVE, DIAMOND_GLOVE, NETHERITE_GLOVE);

    // ------------------------------------------------------------------ special weapons (v0.4.0)
    /** Tridente de Sangue: made at the Altar de Sangue from a trident (its enchantments carry over). */
    public static final DeferredItem<BloodTridentItem> BLOOD_TRIDENT = ITEMS.registerItem("blood_trident", BloodTridentItem::new,
            properties -> properties.rarity(Rarity.EPIC)
                    .durability(BloodTridentItem.DURABILITY)
                    .attributes(BloodTridentItem.createAttributes())
                    .component(DataComponents.TOOL, TridentItem.createToolProperties())
                    .enchantable(1)
                    .component(DataComponents.WEAPON, new Weapon(1))
                    .fireResistant());

    /** Lâmina do Abismo: made at the Altar de Sangue from a netherite sword (its enchantments carry over). */
    public static final DeferredItem<AbyssBladeItem> ABYSS_BLADE = ITEMS.registerItem("abyss_blade", AbyssBladeItem::new,
            AbyssBladeItem::properties);

    /** Rompe-Terra (v0.4.0): two-handed great axe, made at the Altar da Terra from a netherite axe. */
    public static final DeferredItem<com.betterpvp.item.EarthbreakerItem> EARTHBREAKER = ITEMS.registerItem("earthbreaker",
            com.betterpvp.item.EarthbreakerItem::new, com.betterpvp.item.EarthbreakerItem::properties);

    /** Ceifadora: made at the Altar de Sangue from a netherite scythe (its enchantments carry over). */
    public static final DeferredItem<com.betterpvp.item.GrimReaperItem> GRIM_REAPER = ITEMS.registerItem("grim_reaper",
            com.betterpvp.item.GrimReaperItem::new, com.betterpvp.item.GrimReaperItem::properties);

    /** Martelo do Trovão (v0.4.0): a mace whose right click calls a lightning bolt, made at the Altar do Trovão from a mace. */
    public static final DeferredItem<com.betterpvp.item.ThunderHammerItem> THUNDER_HAMMER = ITEMS.registerItem("thunder_hammer",
            com.betterpvp.item.ThunderHammerItem::new, com.betterpvp.item.ThunderHammerItem::properties);

    /** Besta Sônica (v0.4.0): a crossbow whose shot is a sonic wave every so often, made at the Altar do Eco from a crossbow. */
    public static final DeferredItem<com.betterpvp.item.SonicCrossbowItem> SONIC_CROSSBOW = ITEMS.registerItem("sonic_crossbow",
            com.betterpvp.item.SonicCrossbowItem::new, com.betterpvp.item.SonicCrossbowItem::properties);

    /** Alabarda do Dragão (v0.4.0): a spear that charges in dragon fire, made at the Altar do Dragão with the Dragon Egg. */
    public static final DeferredItem<com.betterpvp.item.DragonHalberdItem> DRAGON_HALBERD = ITEMS.registerItem("dragon_halberd",
            com.betterpvp.item.DragonHalberdItem::new, com.betterpvp.item.DragonHalberdItem::properties);

    /** Coroa (v0.4.0): a special head item, made at the Altar de Sangue from a golden helmet. */
    public static final DeferredItem<com.betterpvp.item.CrownItem> CROWN = ITEMS.registerItem("crown",
            com.betterpvp.item.CrownItem::new, com.betterpvp.item.CrownItem::properties);

    /** Altar de Sangue (v0.4.0): only from its structure or creative. */
    public static final DeferredItem<net.minecraft.world.item.BlockItem> BLOOD_ALTAR = altar("blood_altar", ModBlocks.BLOOD_ALTAR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> REAPER_ALTAR = altar("reaper_altar", ModBlocks.REAPER_ALTAR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ABYSS_ALTAR = altar("abyss_altar", ModBlocks.ABYSS_ALTAR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ROYAL_ALTAR = altar("royal_altar", ModBlocks.ROYAL_ALTAR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> EARTH_ALTAR = altar("earth_altar", ModBlocks.EARTH_ALTAR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> THUNDER_ALTAR = altar("thunder_altar", ModBlocks.THUNDER_ALTAR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ECHO_ALTAR = altar("echo_altar", ModBlocks.ECHO_ALTAR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> DRAGON_ALTAR = altar("dragon_altar", ModBlocks.DRAGON_ALTAR);

    private static DeferredItem<net.minecraft.world.item.BlockItem> altar(String name,
            net.neoforged.neoforge.registries.DeferredBlock<com.betterpvp.altar.AltarBlock> block) {
        return ITEMS.registerSimpleBlockItem(name, block, properties -> properties.rarity(Rarity.EPIC));
    }

    private static DeferredItem<GloveItem> glove(String name, ToolMaterial material, boolean fireResistant) {
        return ITEMS.registerItem(name, properties -> new GloveItem(material, properties),
                properties -> fireResistant ? properties.fireResistant() : properties);
    }

    private static DeferredItem<ScytheItem> scythe(String name, ToolMaterial material, boolean fireResistant) {
        return ITEMS.registerItem(name, properties -> new ScytheItem(material, properties),
                properties -> fireResistant ? properties.fireResistant() : properties);
    }

    private static DeferredItem<DaggerItem> dagger(String name, ToolMaterial material, boolean fireResistant) {
        return ITEMS.registerItem(name, properties -> new DaggerItem(material, properties),
                properties -> fireResistant ? properties.fireResistant() : properties);
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(ModItems::addToCreativeTabs);
    }

    private static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(COMBAT_TAB)) {
            for (DeferredItem<DaggerItem> dagger : DAGGERS) {
                event.accept(dagger.get());
            }
            for (DeferredItem<ScytheItem> scythe : SCYTHES) {
                event.accept(scythe.get());
            }
            for (DeferredItem<GloveItem> glove : GLOVES) {
                event.accept(glove.get());
            }
            event.accept(GRIM_REAPER.get());
            event.accept(BLOOD_TRIDENT.get());
            event.accept(ABYSS_BLADE.get());
            event.accept(EARTHBREAKER.get());
            event.accept(THUNDER_HAMMER.get());
            event.accept(SONIC_CROSSBOW.get());
            event.accept(DRAGON_HALBERD.get());
            event.accept(CROWN.get());
            event.accept(BLOOD_ALTAR.get());
            event.accept(REAPER_ALTAR.get());
            event.accept(ABYSS_ALTAR.get());
            event.accept(ROYAL_ALTAR.get());
            event.accept(EARTH_ALTAR.get());
            event.accept(THUNDER_ALTAR.get());
            event.accept(ECHO_ALTAR.get());
            event.accept(DRAGON_ALTAR.get());
            event.accept(BANDAGE.get());
            event.accept(TRAINING_DUMMY.get());
        }
    }

    private ModItems() {}
}
