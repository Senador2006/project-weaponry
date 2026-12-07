package com.betterpvp.registry;

import com.betterpvp.BetterPvP;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

/**
 * Keys of the mod's enchantments. The enchantments themselves are data-driven
 * (data/betterpvp/enchantment/*.json); the code reads their levels to apply the effects.
 */
public final class ModEnchantments {
    // Sword
    public static final ResourceKey<Enchantment> DUAL_BLADE = key("dual_blade");
    public static final ResourceKey<Enchantment> REACH = key("reach"); // pure attribute, no code
    public static final ResourceKey<Enchantment> STAB = key("stab");
    // Dagger (v0.3.0, Ancient Cities only)
    public static final ResourceKey<Enchantment> BACKSTABBING = key("backstabbing");
    // Scythe (v0.3.0)
    public static final ResourceKey<Enchantment> UPPERCUT = key("uppercut");
    // Glove (v0.3.0)
    public static final ResourceKey<Enchantment> BOXING = key("boxing");
    // Katana (v1.2.0): the Corte reaches further and hits harder
    public static final ResourceKey<Enchantment> SLASH = key("slash");
    // Staff (v1.2.0): the Varredura hits harder and pushes further
    public static final ResourceKey<Enchantment> POSTURE = key("posture");
    // Shuriken (v1.2.0, treasure, Torre do Vento only): more shurikens per throw
    public static final ResourceKey<Enchantment> AUGMENT = key("augment");
    // Axe
    public static final ResourceKey<Enchantment> HEAVY_SLASH = key("heavy_slash");
    // Mace
    public static final ResourceKey<Enchantment> CHAIN = key("chain");
    // Trident
    public static final ResourceKey<Enchantment> PULL = key("pull");
    // Bow
    public static final ResourceKey<Enchantment> FAST_PULL = key("fast_pull");
    // Crossbow
    public static final ResourceKey<Enchantment> GRAPPLING_HOOK = key("grappling_hook");
    public static final ResourceKey<Enchantment> DOUBLE_ARROW = key("double_arrow");
    // Shield
    public static final ResourceKey<Enchantment> WALL = key("wall");
    public static final ResourceKey<Enchantment> DISABLE = key("disable");
    // Armor
    public static final ResourceKey<Enchantment> DOUBLE_JUMP = key("double_jump");
    public static final ResourceKey<Enchantment> DASH = key("dash");
    public static final ResourceKey<Enchantment> SLIDE = key("slide");
    /** Boots, v0.3.0 (Ancient Cities only): no footstep sounds. */
    public static final ResourceKey<Enchantment> SILENT = key("silent");

    private static ResourceKey<Enchantment> key(String name) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(BetterPvP.MODID, name));
    }

    /** Level of {@code enchantment} on {@code stack}, or 0 (also when the stack is empty). */
    public static int level(Level level, ResourceKey<Enchantment> enchantment, ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(enchantment)
                .map(holder -> EnchantmentHelper.getItemEnchantmentLevel(holder, stack))
                .orElse(0);
    }

    /** Level of {@code enchantment} on the item {@code entity} wears in {@code slot}. */
    public static int level(LivingEntity entity, ResourceKey<Enchantment> enchantment, EquipmentSlot slot) {
        return level(entity.level(), enchantment, entity.getItemBySlot(slot));
    }

    private ModEnchantments() {}
}
