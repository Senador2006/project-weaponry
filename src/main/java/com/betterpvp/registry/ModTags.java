package com.betterpvp.registry;

import com.betterpvp.BetterPvP;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** The mod's tags (items, and one damage type tag). Weapon rules, combos and enchantments look at these, not at the items (v0.3.0, Etapa A). */
public final class ModTags {
    /** Every dagger tier; other mods can add their daggers here. */
    public static final TagKey<Item> DAGGERS = item("daggers");
    /** Every scythe tier. */
    public static final TagKey<Item> SCYTHES = item("scythes");
    /** Every glove tier. */
    public static final TagKey<Item> GLOVES = item("gloves");
    /** Every katana tier (v1.2.0); not the Katana Atômica. */
    public static final TagKey<Item> KATANAS = item("katanas");
    /** Every staff tier (v1.2.0). */
    public static final TagKey<Item> STAFFS = item("staffs");

    /** Damage the Alabarda do Dragão (as an item on the ground) doesn't take: fire, explosions, cactus, lightning... */
    public static final TagKey<net.minecraft.world.damagesource.DamageType> DRAGON_HALBERD_RESISTS =
            TagKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(BetterPvP.MODID, "dragon_halberd_resists"));

    /** Battle Gadgets: bosses and big mobs that the control gadgets (web, ink) don't hold or blind; they only take the damage. */
    public static final TagKey<net.minecraft.world.entity.EntityType<?>> GADGET_IMMUNE =
            TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(BetterPvP.MODID, "gadget_immune"));

    /** Bolsa de Combate (v1.1.0): the gadgets a bag holds (thrown with the key). */
    public static final TagKey<Item> COMBAT_BAG_GADGETS = item("combat_bag_gadgets");

    private static TagKey<Item> item(String name) {
        return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(BetterPvP.MODID, name));
    }

    private ModTags() {}
}
