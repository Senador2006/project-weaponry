package com.betterpvp.client.codex;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.client.ModKeyMappings;
import com.betterpvp.client.codex.CodexEntry.KeyHint;
import com.betterpvp.client.codex.CodexEntry.Look;
import com.betterpvp.registry.ModItems;
import com.betterpvp.trim.TrimAbilities;
import com.betterpvp.trim.TrimAbility;
import com.betterpvp.trim.TrimCombo;
import com.betterpvp.trim.TrimCombos;
import com.betterpvp.trim.TrimSets;

import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimMaterials;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.neoforged.fml.ModList;

/**
 * Every feature the {@link CodexScreen} shows. The written ones have their text in the translations
 * ({@code guide.betterpvp.e.<id>} and {@code .desc}); the 18 trims and the combinations are read
 * from the game itself (names, abilities, pieces, the server's recharges), so a new trim or
 * combination shows up here without touching this file.
 */
public final class CodexCatalog {
    private static @Nullable List<CodexEntry> entries;

    /** The version the NOVO badge and the Novidades tab are about: this mod's. */
    public static String currentVersion() {
        return ModList.get().getModContainerById(BetterPvP.MODID)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("1.3.3");
    }

    public static List<CodexEntry> entries() {
        if (entries == null) {
            entries = build();
        }
        return entries;
    }

    public static @Nullable CodexEntry byId(String id) {
        for (CodexEntry entry : entries()) {
            if (entry.id().equals(id)) {
                return entry;
            }
        }
        return null;
    }

    /** The entries of {@code category}; {@link CodexCategory#NEW} = new in or changed by the current version. */
    public static List<CodexEntry> of(CodexCategory category) {
        String version = currentVersion();
        List<CodexEntry> list = new ArrayList<>();
        for (CodexEntry entry : entries()) {
            if (category == CodexCategory.NEW ? entry.since().equals(version) || entry.isUpdated() : entry.category() == category) {
                list.add(entry);
            }
        }
        return list;
    }

    public static boolean isNew(CodexEntry entry) {
        return entry.since().equals(currentVersion());
    }

    // ---- keys ----

    private static KeyHint mod(KeyMapping key, String label) {
        return new KeyHint(() -> key, label);
    }

    private static KeyHint use(String label) {
        return new KeyHint(() -> Minecraft.getInstance().options.keyUse, label);
    }

    private static KeyHint attack() {
        return new KeyHint(() -> Minecraft.getInstance().options.keyAttack, "attack");
    }

    private static KeyHint jump() {
        return new KeyHint(() -> Minecraft.getInstance().options.keyJump, "jump_air");
    }

    private static KeyHint sneak(String label) {
        return new KeyHint(() -> Minecraft.getInstance().options.keyShift, label);
    }

    // ---- the list ----

    private static Supplier<ItemStack> stack(Item item) {
        return () -> new ItemStack(item);
    }

    private static Supplier<ItemStack> stack(Supplier<? extends Item> item) {
        return () -> new ItemStack(item.get());
    }

    private static List<CodexEntry> build() {
        List<CodexEntry> list = new ArrayList<>();
        String base = "1.0.0";

        // Movement
        list.add(new CodexEntry("dash", CodexCategory.MOVEMENT, base, stack(Items.FEATHER))
                .keys(mod(ModKeyMappings.DASH, "dash")).related("double_jump", "slide", "enchantments")
                .look(() -> Look.armor(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.IRON_BOOTS))));
        list.add(new CodexEntry("double_jump", CodexCategory.MOVEMENT, base, stack(Items.RABBIT_FOOT))
                .keys(jump()).related("dash", "mace_chain")
                .look(() -> Look.armor(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.DIAMOND_BOOTS))));
        list.add(new CodexEntry("slide", CodexCategory.MOVEMENT, base, stack(Items.LEATHER_LEGGINGS))
                .keys(sneak("slide")).related("dash", "dripstone_shards")
                .look(() -> Look.armor(ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.IRON_LEGGINGS), ItemStack.EMPTY)));

        // Combat
        list.add(new CodexEntry("stab", CodexCategory.COMBAT, base, stack(Items.IRON_SWORD))
                .keys(use("use"), sneak("use_shield")).related("dual_wield", "combos", "finishers"));
        list.add(new CodexEntry("dual_wield", CodexCategory.COMBAT, base, stack(Items.DIAMOND_SWORD))
                .keys(attack()).related("stab", "duos")
                .look(() -> Look.dual(new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.IRON_SWORD))));
        list.add(new CodexEntry("mace_chain", CodexCategory.COMBAT, base, stack(Items.MACE))
                .keys(use("use")).related("double_jump", "combos"));
        list.add(new CodexEntry("heavy_attack", CodexCategory.COMBAT, base, stack(Items.IRON_AXE))
                .keys(mod(ModKeyMappings.HEAVY_ATTACK, "heavy")).related("abyss_blade", "earthbreaker"));
        list.add(new CodexEntry("parry", CodexCategory.COMBAT, base, stack(Items.SHIELD))
                .keys(mod(ModKeyMappings.PARRY, "parry")).related("combos")
                .look(() -> Look.holding(new ItemStack(Items.NETHERITE_SWORD))));
        list.add(new CodexEntry("back_slot", CodexCategory.COMBAT, base, stack(ModItems.IRON_KATANA))
                .keys(mod(ModKeyMappings.BACK_SLOT, "back_slot")).related("duos", "katana"));
        list.add(new CodexEntry("combos", CodexCategory.COMBAT, base, stack(Items.EXPERIENCE_BOTTLE))
                .related("finishers", "duos").look(null));
        list.add(new CodexEntry("finishers", CodexCategory.COMBAT, base, stack(Items.WITHER_SKELETON_SKULL))
                .keys(attack()).related("combos").look(null));
        list.add(new CodexEntry("duos", CodexCategory.COMBAT, base, stack(ModItems.IRON_DAGGER))
                .keys(mod(ModKeyMappings.BACK_SLOT, "back_slot")).related("dagger", "glove", "trident", "back_slot")
                .look(() -> Look.dual(new ItemStack(Items.IRON_SWORD), new ItemStack(ModItems.IRON_DAGGER.get()))));
        list.add(new CodexEntry("bleeding", CodexCategory.COMBAT, base, stack(ModItems.BANDAGE))
                .keys(use("use")).related("scythe", "coatings", "flint_dart"));
        list.add(new CodexEntry("enchantments", CodexCategory.COMBAT, base, stack(Items.ENCHANTED_BOOK))
                .related("shuriken", "wind_tower").look(null));

        // Weapons
        list.add(new CodexEntry("dagger", CodexCategory.WEAPONS, base, stack(ModItems.IRON_DAGGER))
                .keys(sneak("sneak")).related("duos", "ink_pouch", "glow_ink_pouch"));
        list.add(new CodexEntry("scythe", CodexCategory.WEAPONS, base, stack(ModItems.IRON_SCYTHE))
                .keys(use("use")).related("bleeding", "grim_reaper", "duos"));
        list.add(new CodexEntry("glove", CodexCategory.WEAPONS, base, stack(ModItems.IRON_GLOVE))
                .keys(use("use")).related("duos"));
        list.add(new CodexEntry("katana", CodexCategory.WEAPONS, "1.2.0", stack(ModItems.IRON_KATANA))
                .keys(use("use")).related("atomic_katana", "back_slot"));
        list.add(new CodexEntry("staff", CodexCategory.WEAPONS, "1.2.0", stack(ModItems.IRON_STAFF))
                .keys(use("use")).related("katana"));
        list.add(new CodexEntry("kunai", CodexCategory.WEAPONS, "1.2.0", stack(ModItems.KUNAI))
                .keys(use("use")).related("shuriken", "papers"));
        list.add(new CodexEntry("shuriken", CodexCategory.WEAPONS, "1.2.0", stack(ModItems.SHURIKEN))
                .keys(use("use")).related("kunai", "papers", "wind_tower"));
        list.add(new CodexEntry("papers", CodexCategory.WEAPONS, "1.2.0", stack(ModItems.EXPLOSIVE_PAPER))
                .keys(use("use")).related("kunai", "shuriken")
                .look(() -> Look.dual(new ItemStack(ModItems.KUNAI.get()), new ItemStack(ModItems.EXPLOSIVE_PAPER.get()))));
        list.add(new CodexEntry("spear", CodexCategory.WEAPONS, base, stack(Items.IRON_SPEAR))
                .keys(use("use")).related("dragon_halberd", "finishers"));
        list.add(new CodexEntry("bow", CodexCategory.WEAPONS, base, stack(Items.BOW)).related("combos", "enchantments"));
        list.add(new CodexEntry("crossbow", CodexCategory.WEAPONS, base, stack(Items.CROSSBOW)).related("sonic_crossbow", "enchantments"));
        list.add(new CodexEntry("trident", CodexCategory.WEAPONS, base, stack(Items.TRIDENT)).related("duos", "blood_trident", "rare_drops"));
        list.add(new CodexEntry("rare_drops", CodexCategory.WEAPONS, "1.3.3", stack(Items.HEAVY_CORE)).related("mace_chain", "trident")
                .look(() -> Look.dual(new ItemStack(Items.MACE), new ItemStack(Items.TRIDENT))));

        // Gadgets
        list.add(new CodexEntry("combat_bag", CodexCategory.GADGETS, "1.1.0", stack(ModItems.COMBAT_BAG))
                .keys(mod(ModKeyMappings.GADGET_THROW, "throw"), mod(ModKeyMappings.GADGET_CYCLE, "cycle"))
                .related("flint_dart", "web_ball", "ink_pouch")
                .look(() -> Look.dual(new ItemStack(Items.IRON_SWORD), new ItemStack(ModItems.COMBAT_BAG.get()))));
        list.add(new CodexEntry("flint_dart", CodexCategory.GADGETS, "1.1.0", stack(ModItems.FLINT_DART))
                .keys(use("use")).related("combat_bag", "bleeding"));
        list.add(new CodexEntry("web_ball", CodexCategory.GADGETS, "1.1.0", stack(ModItems.WEB_BALL))
                .keys(use("use")).related("dripstone_shards", "honey_flask"));
        list.add(new CodexEntry("ink_pouch", CodexCategory.GADGETS, "1.1.0", stack(ModItems.INK_POUCH))
                .keys(use("use")).related("dagger", "glow_ink_pouch"));
        list.add(new CodexEntry("glow_ink_pouch", CodexCategory.GADGETS, "1.1.0", stack(ModItems.GLOW_INK_POUCH))
                .keys(use("use")).related("ink_pouch", "dagger"));
        list.add(new CodexEntry("dripstone_shards", CodexCategory.GADGETS, "1.1.0", stack(ModItems.DRIPSTONE_SHARDS))
                .keys(use("use")).related("web_ball", "honey_flask", "slide"));
        list.add(new CodexEntry("coatings", CodexCategory.GADGETS, "1.1.0", stack(ModItems.INCENDIARY_COATING))
                .keys(use("use")).related("whetstone", "bleeding")
                .look(() -> Look.dual(new ItemStack(Items.IRON_SWORD), new ItemStack(ModItems.SERRATED_COATING.get()))));
        list.add(new CodexEntry("honey_flask", CodexCategory.GADGETS, "1.1.0", stack(ModItems.HONEY_FLASK))
                .keys(use("use")).related("web_ball", "dripstone_shards"));
        list.add(new CodexEntry("whetstone", CodexCategory.GADGETS, "1.1.0", stack(ModItems.WHETSTONE))
                .keys(use("use")).related("coatings")
                .look(() -> Look.dual(new ItemStack(ModItems.WHETSTONE.get()), new ItemStack(Items.IRON_AXE))));
        list.add(new CodexEntry("altar_compass", CodexCategory.GADGETS, "1.1.0", stack(ModItems.ALTAR_COMPASS))
                .related("altars", "wind_tower"));

        // Altars and legendaries
        list.add(new CodexEntry("altars", CodexCategory.LEGENDARY, base, stack(ModItems.BLOOD_ALTAR))
                .related("altar_compass", "wind_tower").look(null));
        list.add(new CodexEntry("blood_trident", CodexCategory.LEGENDARY, base, stack(ModItems.BLOOD_TRIDENT)).related("altars", "bleeding"));
        list.add(new CodexEntry("grim_reaper", CodexCategory.LEGENDARY, base, stack(ModItems.GRIM_REAPER)).keys(use("use")).related("altars", "scythe"));
        list.add(new CodexEntry("abyss_blade", CodexCategory.LEGENDARY, base, stack(ModItems.ABYSS_BLADE))
                .keys(mod(ModKeyMappings.HEAVY_ATTACK, "heavy")).related("altars", "heavy_attack"));
        list.add(new CodexEntry("earthbreaker", CodexCategory.LEGENDARY, base, stack(ModItems.EARTHBREAKER))
                .keys(mod(ModKeyMappings.HEAVY_ATTACK, "heavy")).related("altars", "heavy_attack"));
        list.add(new CodexEntry("thunder_hammer", CodexCategory.LEGENDARY, base, stack(ModItems.THUNDER_HAMMER)).keys(use("use")).related("altars"));
        list.add(new CodexEntry("sonic_crossbow", CodexCategory.LEGENDARY, base, stack(ModItems.SONIC_CROSSBOW)).related("altars", "crossbow"));
        list.add(new CodexEntry("dragon_halberd", CodexCategory.LEGENDARY, base, stack(ModItems.DRAGON_HALBERD))
                .keys(use("use")).related("altars", "spear"));
        list.add(new CodexEntry("crown", CodexCategory.LEGENDARY, base, stack(ModItems.CROWN)).updated("1.4.0").related("altars")
                .look(() -> Look.armor(new ItemStack(ModItems.CROWN.get()), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY)));
        list.add(new CodexEntry("atomic_katana", CodexCategory.LEGENDARY, "1.2.0", stack(ModItems.ATOMIC_KATANA))
                .keys(use("use")).related("wind_tower", "katana"));
        list.add(new CodexEntry("wind_tower", CodexCategory.LEGENDARY, "1.2.0", stack(ModItems.WIND_ALTAR))
                .related("atomic_katana", "altar_compass", "papers").look(null));

        // Trims
        list.add(new CodexEntry("trims_intro", CodexCategory.TRIMS, "1.3.0", stack(Items.SMITHING_TABLE))
                .keys(mod(ModKeyMappings.TRIM_ABILITY, "trim")).related("combos_intro")
                .look(() -> trimLook(TrimPatterns.SENTRY, TrimMaterials.COPPER, ARMOR_IRON)));
        trims(list);

        // Combinations
        list.add(new CodexEntry("combos_intro", CodexCategory.COMBOS, "1.3.1", stack(Items.AMETHYST_SHARD))
                .keys(mod(ModKeyMappings.TRIM_ABILITY, "trim")).related("trims_intro", "karma").look(null));
        combos(list);
        list.add(new CodexEntry("karma", CodexCategory.COMBOS, "1.3.1", stack(Items.WITHER_ROSE))
                .related("custos_legis", "commands").look(null));

        // Server and training
        list.add(new CodexEntry("training_dummy", CodexCategory.SERVER, base, stack(ModItems.TRAINING_DUMMY))
                .related("commands", "combos").look(null));
        list.add(new CodexEntry("commands", CodexCategory.SERVER, "1.2.0", stack(Items.COMMAND_BLOCK))
                .updated("1.3.1").related("karma", "training_dummy").look(null));
        list.add(new CodexEntry("server_config", CodexCategory.SERVER, base, stack(Items.WRITABLE_BOOK)).look(null));
        return list;
    }

    // ---- trims and combinations, read from the game ----

    private static final Item[] ARMOR_IRON = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};
    private static final Item[] ARMOR_GOLD = {Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS};
    private static final Item[] ARMOR_DIAMOND = {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};
    private static final Item[] ARMOR_NETHERITE = {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};

    /** The trims rebalanced by a version: the AJUSTADO badge while it is the current one. */
    private static final Map<ResourceKey<TrimPattern>, String> UPDATED_TRIMS = Map.of(TrimPatterns.VEX, "1.3.1", TrimPatterns.WARD, "1.3.1",
            TrimPatterns.EYE, "1.3.3");

    /** The combinations rebalanced by a version: the AJUSTADO badge while it is the current one. */
    private static final Map<String, String> UPDATED_COMBOS = Map.of("one_vs_hundred", "1.3.3", "orbital_cannon", "1.4.0");

    /** The version that added each combination (the 1.3.1 ones aren't listed). */
    private static final Map<String, String> COMBO_SINCE = Map.of("time_eye", "1.3.2", "blizzard", "1.3.2", "orbital_cannon", "1.3.2", "blood_god", "1.3.2",
            "perfect_guard", "1.3.2", "one_vs_hundred", "1.3.2", "right_hand", "1.3.2", "deadly_joke", "1.3.2",
            "horse_gambler", "1.3.3", "copycat", "1.3.3");

    private static void trims(List<CodexEntry> list) {
        List<Map.Entry<ResourceKey<TrimPattern>, TrimAbility>> trims = new ArrayList<>(TrimAbilities.all().entrySet());
        trims.sort(Comparator.comparingInt((Map.Entry<ResourceKey<TrimPattern>, TrimAbility> e) -> e.getValue().tier())
                .thenComparing(e -> e.getKey().identifier().getPath()));
        for (Map.Entry<ResourceKey<TrimPattern>, TrimAbility> trim : trims) {
            ResourceKey<TrimPattern> pattern = trim.getKey();
            TrimAbility ability = trim.getValue();
            String name = TrimSets.name(pattern);
            ResourceKey<TrimMaterial> material = switch (ability.tier()) {
                case 1 -> TrimMaterials.COPPER;
                case 2 -> TrimMaterials.EMERALD;
                case 3 -> TrimMaterials.LAPIS;
                case 4 -> TrimMaterials.AMETHYST;
                default -> TrimMaterials.GOLD;
            };
            Item[] armor = switch (ability.tier()) {
                case 1, 2 -> ARMOR_IRON;
                case 3, 4 -> ARMOR_DIAMOND;
                default -> ARMOR_NETHERITE;
            };
            CodexEntry entry = new CodexEntry("trim_" + name, CodexCategory.TRIMS, "1.3.0", stack(TrimSets.template(pattern)))
                    .title(() -> Component.translatable("betterpvp.trim.name." + name))
                    .subtitle(() -> abilityName(name))
                    .paragraphs(() -> List.of(Component.translatable("betterpvp.trim.ability." + name + ".desc"),
                            Component.translatable("guide.betterpvp.ui.trim_how").withStyle(ChatFormatting.DARK_GRAY)))
                    .facts(() -> abilityFacts(ability))
                    .keys(mod(ModKeyMappings.TRIM_ABILITY, "trim")).related("trims_intro", "combos_intro")
                    .look(() -> trimLook(pattern, material, armor));
            String updatedIn = UPDATED_TRIMS.get(pattern);
            if (updatedIn != null) {
                entry.updated(updatedIn);
            }
            list.add(entry);
        }
    }

    private static void combos(List<CodexEntry> list) {
        for (TrimCombo combo : TrimCombos.all()) {
            String name = combo.name();
            Item[] armor = switch (name) {
                case "inferno" -> ARMOR_NETHERITE;
                case "storm" -> ARMOR_IRON;
                case "custos_legis" -> ARMOR_GOLD;
                case "time_eye" -> ARMOR_IRON;
                case "orbital_cannon" -> ARMOR_NETHERITE;
                case "blood_god" -> ARMOR_GOLD;
                case "perfect_guard" -> ARMOR_IRON;
                case "right_hand" -> ARMOR_GOLD;
                case "one_vs_hundred" -> ARMOR_NETHERITE;
                case "horse_gambler" -> ARMOR_GOLD;
                case "copycat" -> new Item[] {Items.IRON_HELMET, Items.DIAMOND_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.GOLDEN_BOOTS};
                default -> ARMOR_DIAMOND;
            };
            CodexEntry entry = new CodexEntry(name, CodexCategory.COMBOS, COMBO_SINCE.getOrDefault(name, "1.3.1"), stack(combo.icon()))
                    .title(() -> Component.translatable("betterpvp.trim.name." + name))
                    .subtitle(() -> abilityName(name))
                    .paragraphs(() -> List.of(Component.translatable("betterpvp.trim.ability." + name + ".desc"),
                            Component.translatable("guide.betterpvp.ui.combo_how").withStyle(ChatFormatting.DARK_GRAY)))
                    .facts(() -> {
                        List<Component> facts = new ArrayList<>(abilityFacts(combo.ability()));
                        facts.add(Component.translatable("guide.betterpvp.ui.pieces").withStyle(ChatFormatting.GRAY));
                        String[] slots = {"head", "chest", "legs", "feet"};
                        for (int i = 0; i < slots.length; i++) {
                            TrimCombo.Piece piece = combo.pieces().get(i);
                            facts.add(Component.literal(" ")
                                    .append(Component.translatable("guide.betterpvp.ui.slot." + slots[i]).withStyle(ChatFormatting.GRAY))
                                    .append(Component.literal(": ").withStyle(ChatFormatting.DARK_GRAY))
                                    .append(Component.translatable("betterpvp.trim.name." + TrimSets.name(piece.pattern())).withStyle(ChatFormatting.WHITE))
                                    .append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                                    .append(materialName(piece.material())));
                        }
                        return facts;
                    })
                    .keys(mod(ModKeyMappings.TRIM_ABILITY, "trim"))
                    .look(() -> {
                        ItemStack[] pieces = new ItemStack[4];
                        for (int i = 0; i < 4; i++) {
                            TrimCombo.Piece piece = combo.pieces().get(i);
                            pieces[i] = trimmed(armor[i], piece.pattern(), piece.material());
                        }
                        return Look.armor(pieces[0], pieces[1], pieces[2], pieces[3]);
                    });
            String updatedIn = UPDATED_COMBOS.get(name);
            if (updatedIn != null) {
                entry.updated(updatedIn);
            }
            if (name.equals("custos_legis")) {
                entry.related("karma", "commands", "combos_intro");
            } else {
                entry.related("combos_intro", "trims_intro");
            }
            list.add(entry);
        }
    }

    /** "Onda [Y]": the ability's name with the player's trim key. */
    private static Component abilityName(String name) {
        return Component.translatable("betterpvp.trim.ability." + name, ModKeyMappings.TRIM_ABILITY.getTranslatedKeyMessage());
    }

    /** Tier, recharge, duration and charges, as the server in use has them. */
    private static List<Component> abilityFacts(TrimAbility ability) {
        List<Component> facts = new ArrayList<>();
        facts.add(Component.translatable("guide.betterpvp.ui.tier", roman(ability.tier()),
                Component.translatable("betterpvp.trim.tier." + ability.tier())).withStyle(ChatFormatting.AQUA));
        MutableComponent timing = Component.translatable("guide.betterpvp.ui.recharge", seconds(ability.cooldownTicks()));
        timing.append(Component.literal(" · "));
        int duration = ability.shownDurationTicks();
        timing.append(duration > 0
                ? Component.translatable("guide.betterpvp.ui.duration", seconds(duration))
                : duration < 0 ? Component.translatable("guide.betterpvp.ui.duration_varies")
                : Component.translatable("guide.betterpvp.ui.instant"));
        if (ability.charges() > 1) {
            timing.append(Component.literal(" · ")).append(Component.translatable("guide.betterpvp.ui.charges", ability.charges()));
        }
        facts.add(timing.withStyle(ChatFormatting.GOLD));
        if (!ability.isEnabled()) {
            facts.add(Component.translatable("guide.betterpvp.ui.disabled").withStyle(ChatFormatting.RED));
        }
        return facts;
    }

    private static String seconds(int ticks) {
        return ticks % 20 == 0 ? String.valueOf(ticks / 20) : String.format(java.util.Locale.ROOT, "%.1f", ticks / 20.0);
    }

    private static String roman(int tier) {
        return switch (tier) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            default -> "V";
        };
    }

    private static Look trimLook(ResourceKey<TrimPattern> pattern, ResourceKey<TrimMaterial> material, Item[] armor) {
        return Look.armor(trimmed(armor[0], pattern, material), trimmed(armor[1], pattern, material),
                trimmed(armor[2], pattern, material), trimmed(armor[3], pattern, material));
    }

    /** {@code item} with the trim, when the world's registries have it (the guide is only opened in a world). */
    private static ItemStack trimmed(Item item, ResourceKey<TrimPattern> pattern, ResourceKey<TrimMaterial> material) {
        ItemStack stack = new ItemStack(item);
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            HolderLookup.Provider registries = level.registryAccess();
            try {
                stack.set(DataComponents.TRIM, new ArmorTrim(registries.lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(material),
                        registries.lookupOrThrow(Registries.TRIM_PATTERN).getOrThrow(pattern)));
            } catch (RuntimeException missing) {
                // a datapack removed it: the bare armor still shows
            }
        }
        return stack;
    }

    /** The material's own name in its own color ("Redstone Material" in red), or its id. */
    private static Component materialName(ResourceKey<TrimMaterial> material) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            try {
                return level.registryAccess().lookupOrThrow(Registries.TRIM_MATERIAL).getOrThrow(material).value().description();
            } catch (RuntimeException missing) {
                // fall through
            }
        }
        return Component.literal(material.identifier().getPath());
    }

    private CodexCatalog() {}
}
