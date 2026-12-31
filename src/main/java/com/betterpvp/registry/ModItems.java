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
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.component.Weapon;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The mod's own items. */
public final class ModItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(BetterPvP.MODID);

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

    /** Vara Orbital (v1.4.0): lent by the Canhão Orbital, never crafted nor in the creative tab. */
    public static final DeferredItem<com.betterpvp.item.OrbitalRodItem> ORBITAL_ROD = ITEMS.registerItem("orbital_rod",
            com.betterpvp.item.OrbitalRodItem::new, properties -> properties.stacksTo(1).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC));

    /** Altar de Sangue (v0.4.0): only from its structure or creative. */
    /** Dardo de Sílex (Battle Gadgets, v1.1.0): thrown by hand, bleeding from behind. */
    public static final DeferredItem<com.betterpvp.gadget.FlintDartItem> FLINT_DART = ITEMS.registerItem("flint_dart",
            com.betterpvp.gadget.FlintDartItem::new, properties -> properties.stacksTo(16));

    /** Novelo de Teia (Battle Gadgets, v1.1.0): Entangles who it hits, or leaves a web on the ground. */
    public static final DeferredItem<com.betterpvp.gadget.WebBallItem> WEB_BALL = ITEMS.registerItem("web_ball",
            com.betterpvp.gadget.WebBallItem::new, properties -> properties.stacksTo(16));

    /** Bolsa de Tinta (Battle Gadgets, v1.1.0): an ink cloud that blinds and hides. */
    public static final DeferredItem<com.betterpvp.gadget.InkPouchItem> INK_POUCH = ITEMS.registerItem("ink_pouch",
            com.betterpvp.gadget.InkPouchItem::new, properties -> properties.stacksTo(16));

    /** Bolsa de Tinta Brilhante (Battle Gadgets, v1.1.0): reveals (Glowing, ends Stealth) and clears ink. */
    public static final DeferredItem<com.betterpvp.gadget.GlowInkPouchItem> GLOW_INK_POUCH = ITEMS.registerItem("glow_ink_pouch",
            com.betterpvp.gadget.GlowInkPouchItem::new, properties -> properties.stacksTo(16));

    /** Estilhaços de Espeleotema (Battle Gadgets, v1.1.0): a field of shards that hurts and bleeds whoever rushes over it. */
    public static final DeferredItem<com.betterpvp.gadget.DripstoneShardsItem> DRIPSTONE_SHARDS = ITEMS.registerItem("dripstone_shards",
            com.betterpvp.gadget.DripstoneShardsItem::new, properties -> properties.stacksTo(16));

    /** Frasco de Mel (Battle Gadgets, v1.1.0): a honey puddle that holds whoever is in it (Grudado). */
    public static final DeferredItem<com.betterpvp.gadget.HoneyFlaskItem> HONEY_FLASK = ITEMS.registerItem("honey_flask",
            com.betterpvp.gadget.HoneyFlaskItem::new, properties -> properties.stacksTo(16));

    /** Pedra de Amolar (Battle Gadgets, v1.1.0): sharpens a weapon for a few hits; wears like a tool. */
    public static final DeferredItem<com.betterpvp.gadget.WhetstoneItem> WHETSTONE = ITEMS.registerItem("whetstone",
            com.betterpvp.gadget.WhetstoneItem::new, properties -> properties.durability(com.betterpvp.gadget.WhetstoneItem.USES));

    /** Bolsa de Combate (Battle Gadgets, v1.1.0): three stacks of throwable gadgets, thrown with a key. */
    public static final DeferredItem<com.betterpvp.gadget.CombatBagItem> COMBAT_BAG = ITEMS.registerItem("combat_bag",
            com.betterpvp.gadget.CombatBagItem::new, properties -> properties.stacksTo(1)
                    .component(ModDataComponents.COMBAT_BAG.get(), com.betterpvp.gadget.CombatBag.EMPTY));

    // ------------------------------------------------------------------ Revestimentos de Lâmina (v1.1.0)
    public static final DeferredItem<com.betterpvp.gadget.BladeCoatingItem> INCENDIARY_COATING = coating("incendiary_coating", com.betterpvp.gadget.BladeCoating.Kind.INCENDIARY);
    public static final DeferredItem<com.betterpvp.gadget.BladeCoatingItem> VENOMOUS_COATING = coating("venomous_coating", com.betterpvp.gadget.BladeCoating.Kind.VENOMOUS);
    public static final DeferredItem<com.betterpvp.gadget.BladeCoatingItem> FROST_COATING = coating("frost_coating", com.betterpvp.gadget.BladeCoating.Kind.FROST);
    public static final DeferredItem<com.betterpvp.gadget.BladeCoatingItem> SERRATED_COATING = coating("serrated_coating", com.betterpvp.gadget.BladeCoating.Kind.SERRATED);

    public static final List<DeferredItem<com.betterpvp.gadget.BladeCoatingItem>> COATINGS =
            List.of(INCENDIARY_COATING, VENOMOUS_COATING, FROST_COATING, SERRATED_COATING);

    private static DeferredItem<com.betterpvp.gadget.BladeCoatingItem> coating(String name, com.betterpvp.gadget.BladeCoating.Kind kind) {
        return ITEMS.registerItem(name, properties -> new com.betterpvp.gadget.BladeCoatingItem(kind, properties), properties -> properties.stacksTo(16));
    }

    static {
        // the effect throwables share one recharge
        com.betterpvp.gadget.Gadgets.sharesCooldown(DRIPSTONE_SHARDS);
        com.betterpvp.gadget.Gadgets.sharesCooldown(WEB_BALL);
        com.betterpvp.gadget.Gadgets.sharesCooldown(INK_POUCH);
        com.betterpvp.gadget.Gadgets.sharesCooldown(GLOW_INK_POUCH);
        com.betterpvp.gadget.Gadgets.sharesCooldown(HONEY_FLASK);
    }

    // ------------------------------------------------------------------ v1.2.0: Samurais e Ninjas
    /** Livro-guia: the text comes from the translations; from {@code /projectweaponry guide}, the creative tab and the Torre do Vento. */
    public static final DeferredItem<com.betterpvp.item.GuideItem> GUIDE = ITEMS.registerItem("guide",
            com.betterpvp.item.GuideItem::new, com.betterpvp.item.GuideItem::properties);

    public static final DeferredItem<com.betterpvp.item.KatanaItem> WOODEN_KATANA = katana("wooden_katana", ToolMaterial.WOOD, false);
    public static final DeferredItem<com.betterpvp.item.KatanaItem> STONE_KATANA = katana("stone_katana", ToolMaterial.STONE, false);
    public static final DeferredItem<com.betterpvp.item.KatanaItem> COPPER_KATANA = katana("copper_katana", ToolMaterial.COPPER, false);
    public static final DeferredItem<com.betterpvp.item.KatanaItem> IRON_KATANA = katana("iron_katana", ToolMaterial.IRON, false);
    public static final DeferredItem<com.betterpvp.item.KatanaItem> GOLDEN_KATANA = katana("golden_katana", ToolMaterial.GOLD, false);
    public static final DeferredItem<com.betterpvp.item.KatanaItem> DIAMOND_KATANA = katana("diamond_katana", ToolMaterial.DIAMOND, false);
    /** Upgraded from the diamond katana at the smithing table; the Katana Atômica's catalyst. */
    public static final DeferredItem<com.betterpvp.item.KatanaItem> NETHERITE_KATANA = katana("netherite_katana", ToolMaterial.NETHERITE, true);

    public static final List<DeferredItem<com.betterpvp.item.KatanaItem>> KATANAS =
            List.of(WOODEN_KATANA, STONE_KATANA, COPPER_KATANA, IRON_KATANA, GOLDEN_KATANA, DIAMOND_KATANA, NETHERITE_KATANA);

    public static final DeferredItem<com.betterpvp.item.StaffItem> WOODEN_STAFF = staff("wooden_staff", ToolMaterial.WOOD, false);
    public static final DeferredItem<com.betterpvp.item.StaffItem> STONE_STAFF = staff("stone_staff", ToolMaterial.STONE, false);
    public static final DeferredItem<com.betterpvp.item.StaffItem> COPPER_STAFF = staff("copper_staff", ToolMaterial.COPPER, false);
    public static final DeferredItem<com.betterpvp.item.StaffItem> IRON_STAFF = staff("iron_staff", ToolMaterial.IRON, false);
    public static final DeferredItem<com.betterpvp.item.StaffItem> GOLDEN_STAFF = staff("golden_staff", ToolMaterial.GOLD, false);
    public static final DeferredItem<com.betterpvp.item.StaffItem> DIAMOND_STAFF = staff("diamond_staff", ToolMaterial.DIAMOND, false);
    public static final DeferredItem<com.betterpvp.item.StaffItem> NETHERITE_STAFF = staff("netherite_staff", ToolMaterial.NETHERITE, true);

    public static final List<DeferredItem<com.betterpvp.item.StaffItem>> STAFFS =
            List.of(WOODEN_STAFF, STONE_STAFF, COPPER_STAFF, IRON_STAFF, GOLDEN_STAFF, DIAMOND_STAFF, NETHERITE_STAFF);

    /** Kunai (v1.2.0): 5 charges, thrown with the right button. */
    public static final DeferredItem<com.betterpvp.throwing.ThrowingWeaponItem> KUNAI = ITEMS.registerItem("kunai",
            properties -> new com.betterpvp.throwing.ThrowingWeaponItem(com.betterpvp.throwing.ThrowingWeaponItem.Kind.KUNAI, properties),
            properties -> com.betterpvp.throwing.ThrowingWeaponItem.properties(com.betterpvp.throwing.ThrowingWeaponItem.Kind.KUNAI, properties));

    /** Shuriken (v1.2.0): 10 charges, takes the Aumentar. */
    public static final DeferredItem<com.betterpvp.throwing.ThrowingWeaponItem> SHURIKEN = ITEMS.registerItem("shuriken",
            properties -> new com.betterpvp.throwing.ThrowingWeaponItem(com.betterpvp.throwing.ThrowingWeaponItem.Kind.SHURIKEN, properties),
            properties -> com.betterpvp.throwing.ThrowingWeaponItem.properties(com.betterpvp.throwing.ThrowingWeaponItem.Kind.SHURIKEN, properties));

    public static final DeferredItem<com.betterpvp.throwing.ThrowPaperItem> EXPLOSIVE_PAPER = paper("explosive_paper", com.betterpvp.throwing.ThrowPaper.Kind.EXPLOSIVE);
    public static final DeferredItem<com.betterpvp.throwing.ThrowPaperItem> INK_PAPER = paper("ink_paper", com.betterpvp.throwing.ThrowPaper.Kind.INK);
    public static final DeferredItem<com.betterpvp.throwing.ThrowPaperItem> WEB_PAPER = paper("web_paper", com.betterpvp.throwing.ThrowPaper.Kind.WEB);

    public static final List<DeferredItem<com.betterpvp.throwing.ThrowPaperItem>> PAPERS = List.of(EXPLOSIVE_PAPER, INK_PAPER, WEB_PAPER);

    /** Katana Atômica (v1.2.0): made at the Altar do Vento from a netherite katana. */
    public static final DeferredItem<com.betterpvp.item.AtomicKatanaItem> ATOMIC_KATANA = ITEMS.registerItem("atomic_katana",
            com.betterpvp.item.AtomicKatanaItem::new, com.betterpvp.item.AtomicKatanaItem::properties);

    private static DeferredItem<com.betterpvp.throwing.ThrowPaperItem> paper(String name, com.betterpvp.throwing.ThrowPaper.Kind kind) {
        return ITEMS.registerItem(name, properties -> new com.betterpvp.throwing.ThrowPaperItem(kind, properties), properties -> properties.stacksTo(16));
    }

    private static DeferredItem<com.betterpvp.item.KatanaItem> katana(String name, ToolMaterial material, boolean fireResistant) {
        return ITEMS.registerItem(name, properties -> new com.betterpvp.item.KatanaItem(material, properties),
                properties -> fireResistant ? properties.fireResistant() : properties);
    }

    private static DeferredItem<com.betterpvp.item.StaffItem> staff(String name, ToolMaterial material, boolean fireResistant) {
        return ITEMS.registerItem(name, properties -> new com.betterpvp.item.StaffItem(material, properties),
                properties -> fireResistant ? properties.fireResistant() : properties);
    }

    /** Bússola do Altar: not craftable, only in vanilla structure chests (one per altar kind, a data component). */
    public static final DeferredItem<com.betterpvp.item.AltarCompassItem> ALTAR_COMPASS = ITEMS.registerItem("altar_compass",
            com.betterpvp.item.AltarCompassItem::new, properties -> properties.stacksTo(1).rarity(Rarity.RARE));

    public static final DeferredItem<net.minecraft.world.item.BlockItem> BLOOD_ALTAR = altar("blood_altar", ModBlocks.BLOOD_ALTAR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> REAPER_ALTAR = altar("reaper_altar", ModBlocks.REAPER_ALTAR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ABYSS_ALTAR = altar("abyss_altar", ModBlocks.ABYSS_ALTAR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ROYAL_ALTAR = altar("royal_altar", ModBlocks.ROYAL_ALTAR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> EARTH_ALTAR = altar("earth_altar", ModBlocks.EARTH_ALTAR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> THUNDER_ALTAR = altar("thunder_altar", ModBlocks.THUNDER_ALTAR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> ECHO_ALTAR = altar("echo_altar", ModBlocks.ECHO_ALTAR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> DRAGON_ALTAR = altar("dragon_altar", ModBlocks.DRAGON_ALTAR);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> WIND_ALTAR = altar("wind_altar", ModBlocks.WIND_ALTAR);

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
    }

    /** The altar block item of {@code kind}. */
    public static net.minecraft.world.item.Item altarItem(com.betterpvp.altar.AltarBlock.Kind kind) {
        return switch (kind) {
            case BLOOD -> BLOOD_ALTAR.get();
            case REAPER -> REAPER_ALTAR.get();
            case ABYSS -> ABYSS_ALTAR.get();
            case ROYAL -> ROYAL_ALTAR.get();
            case EARTH -> EARTH_ALTAR.get();
            case THUNDER -> THUNDER_ALTAR.get();
            case ECHO -> ECHO_ALTAR.get();
            case DRAGON -> DRAGON_ALTAR.get();
            case WIND -> WIND_ALTAR.get();
        };
    }

    private ModItems() {}
}
