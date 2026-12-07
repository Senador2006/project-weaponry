package com.betterpvp.combat;

import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.registry.ModEnchantments;
import com.betterpvp.registry.ModTags;
import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;

import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Weapon checks shared by client and server. */
public final class WeaponRules {
    public static final Identifier DUAL_WIELD_SPEED_ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "dual_wield_speed");
    /** Dual Blade: extra attack speed per level (0.10 = +10%). */
    public static final double DUAL_BLADE_PER_LEVEL = 0.10;
    /** Heavy Slash: extra damage multiplier per level at full charge. */
    public static final float HEAVY_SLASH_PER_LEVEL = 0.15F;
    /** Stab enchantment: extra damage per level. */
    public static final float STAB_DAMAGE_PER_LEVEL = 0.5F;

    public static final Identifier DUAL_PERK_SPEED_ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "dual_perk_speed");

    /** Ticks for a full heavy-attack charge: halved while the axe combo perk is active. */
    public static int heavyChargeTicks(Player player) {
        int ticks = ServerConfig.HEAVY_CHARGE_TICKS.getAsInt();
        return Combos.isPerkActive(player, ComboType.AXE) ? Math.max(1, ticks / 2) : ticks;
    }

    public static final Identifier BULWARK_FIRM_ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "bulwark_firm");
    public static final Identifier HEAVY_SLOW_ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "heavy_charge_slow");

    public static boolean isEnabled() {
        return ServerConfig.SPEC.isLoaded() && ServerConfig.WEAPONS_ENABLED.getAsBoolean();
    }

    public static boolean isSword(ItemStack stack) {
        return stack.is(ItemTags.SWORDS);
    }

    public static boolean isAxe(ItemStack stack) {
        return stack.is(ItemTags.AXES);
    }

    public static boolean isMace(ItemStack stack) {
        return stack.is(Items.MACE);
    }

    /** A mace with the Breach enchantment (the only one that closes the Ruptura swap). */
    public static boolean isBreachMace(ItemStack stack) {
        return isMace(stack) && stack.getOrDefault(DataComponents.ENCHANTMENTS, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY)
                .keySet().stream().anyMatch(enchantment -> enchantment.is(net.minecraft.world.item.enchantment.Enchantments.BREACH));
    }

    /**
     * The v0.4.0 special weapons (Ceifadora, Tridente de Sangue, Lâmina do Abismo, Rompe-Terra,
     * Martelo do Trovão, Besta Sônica, Alabarda do Dragão): none of them has a finisher, opens or
     * closes a swap.
     */
    public static boolean isSpecialWeapon(ItemStack stack) {
        return GrimReaper.isGrimReaper(stack) || BloodTrident.isBloodTrident(stack) || AbyssBlade.isAbyssBlade(stack)
                || Earthbreaker.isEarthbreaker(stack) || ThunderHammer.isThunderHammer(stack) || SonicCrossbow.isSonicCrossbow(stack)
                || DragonHalberd.isDragonHalberd(stack) || AtomicKatana.isAtomicKatana(stack);
    }

    /** Held with both hands (Lâmina do Abismo, Rompe-Terra): the off hand stays empty while it's in the main hand. */
    public static boolean isTwoHanded(ItemStack stack) {
        return AbyssBlade.isAbyssBlade(stack) || Earthbreaker.isEarthbreaker(stack);
    }

    /** Any spear (wooden to netherite). */
    public static boolean isSpear(ItemStack stack) {
        return stack.is(net.minecraft.tags.ItemTags.SPEARS);
    }

    /** Any dagger (the {@code betterpvp:daggers} tag, v0.3.0). */
    public static boolean isDagger(ItemStack stack) {
        return stack.is(ModTags.DAGGERS);
    }

    /** Any glove (the {@code betterpvp:gloves} tag, v0.3.0). */
    public static boolean isGlove(ItemStack stack) {
        return stack.is(ModTags.GLOVES);
    }

    /**
     * Gloves on both fists: a glove in the main hand and nothing in the off hand. Then the left
     * click alternates the arms (every punch is the glove's). With a shield in the off hand the
     * right fist does all the punching (Brigão).
     */
    public static boolean wearsGloves(Player player) {
        return isGlove(player.getMainHandItem()) && player.getOffhandItem().isEmpty();
    }

    /** Dupla "Brigão" (v0.3.0): a glove in the main hand, a shield in the off hand. */
    public static boolean isBrawler(Player player) {
        return isGlove(player.getMainHandItem()) && hasShieldInOffhand(player);
    }

    /** Any katana (the {@code betterpvp:katanas} tag, v1.2.0); not the Katana Atômica, which is an altar weapon. */
    public static boolean isKatana(ItemStack stack) {
        return stack.is(ModTags.KATANAS);
    }

    /** Any staff (the {@code betterpvp:staffs} tag, v1.2.0). */
    public static boolean isStaff(ItemStack stack) {
        return stack.is(ModTags.STAFFS);
    }

    /** Any scythe (the {@code betterpvp:scythes} tag, v0.3.0). */
    public static boolean isScythe(ItemStack stack) {
        return stack.is(ModTags.SCYTHES);
    }

    public static boolean isDualWielding(Player player) {
        return isSword(player.getMainHandItem()) && isSword(player.getOffhandItem());
    }

    /** Dupla "Guardião": sword in the main hand, shield in the off hand. */
    public static boolean isGuardian(Player player) {
        return isSword(player.getMainHandItem()) && hasShieldInOffhand(player);
    }

    /** Dupla "Muralha": axe in the main hand, shield in the off hand. */
    public static boolean isBulwark(Player player) {
        return isAxe(player.getMainHandItem()) && hasShieldInOffhand(player);
    }

    /** Dupla "Main-gauche": sword in the main hand, dagger in the off hand. */
    public static boolean isMainGauche(Player player) {
        return isSword(player.getMainHandItem()) && isDagger(player.getOffhandItem());
    }

    /** Dupla "Gêmeas": a dagger in each hand. */
    public static boolean isTwins(Player player) {
        return isDagger(player.getMainHandItem()) && isDagger(player.getOffhandItem());
    }

    /** Every other left click swings the off hand: two swords (Dual Wielding) or two daggers (Gêmeas). */
    public static boolean alternatesHands(Player player) {
        return isDualWielding(player) || isTwins(player);
    }

    public static boolean hasShieldInOffhand(Player player) {
        return player.getOffhandItem().is(Items.SHIELD);
    }

    /** A trident in the off hand (Gladiador): the right click throws it. */
    public static boolean hasTridentInOffhand(Player player) {
        return player.getOffhandItem().is(Items.TRIDENT);
    }

    /**
     * Stab: sword in the main hand; with a shield in the off hand it needs sneak (right click alone
     * blocks), and with a trident there too (right click alone throws it, Gladiador).
     */
    public static boolean canStab(Player player, CombatState state, long grace) {
        return isEnabled()
                && !player.isSpectator()
                && isSword(player.getMainHandItem())
                && (!(hasShieldInOffhand(player) || hasTridentInOffhand(player)) || player.isShiftKeyDown())
                && player.level().getGameTime() + grace >= state.stabReadyAt;
    }

    /**
     * Axe (or the Lâmina do Abismo, whose heavy attack is the Giro, or the Rompe-Terra, whose is the
     * Terremoto) in the main hand; allowed while idle or while holding up a shield (or any blocking item).
     */
    public static boolean canChargeHeavy(Player player) {
        return isEnabled()
                && !player.isSpectator()
                && (isAxe(player.getMainHandItem()) || AbyssBlade.holds(player) || Earthbreaker.holds(player))
                && (!player.isUsingItem() || player.getUseItem().has(DataComponents.BLOCKS_ATTACKS));
    }

    /** Damage multiplier for a heavy attack released at {@code charge} (0-1), or 0 if it doesn't fire. */
    /** Heavy attack multiplier including Heavy Slash (+0.15 per level at full charge, scaled by charge). */
    public static float heavyMultiplier(float charge, int heavySlashLevel) {
        float base = heavyMultiplier(charge);
        if (base <= 0.0F || heavySlashLevel <= 0) {
            return base;
        }
        float min = ServerConfig.HEAVY_MIN_CHARGE.get().floatValue();
        float t = min >= 1.0F ? 1.0F : (charge - min) / (1.0F - min);
        return base + t * HEAVY_SLASH_PER_LEVEL * heavySlashLevel;
    }

    public static float heavyMultiplier(float charge) {
        float min = ServerConfig.HEAVY_MIN_CHARGE.get().floatValue();
        if (charge < min) {
            return 0.0F;
        }
        float t = min >= 1.0F ? 1.0F : (charge - min) / (1.0F - min);
        float low = ServerConfig.HEAVY_MIN_MULTIPLIER.get().floatValue();
        float high = Math.max(low, ServerConfig.HEAVY_MAX_MULTIPLIER.get().floatValue());
        return low + t * (high - low);
    }

    /**
     * Keeps the dual-wield attack speed bonus and the heavy-charge slowdown in sync with the
     * player's state. Runs on the server and on the local client so prediction matches.
     */
    public static void updateAttributeModifiers(Player player, boolean heavyCharging) {
        boolean dual = isEnabled() && isDualWielding(player);
        double dualBonus = 0.0;
        if (dual) {
            // Dual Blade: +10% per level, best level of the two swords.
            int dualBlade = Math.max(
                    ModEnchantments.level(player.level(), ModEnchantments.DUAL_BLADE, player.getMainHandItem()),
                    ModEnchantments.level(player.level(), ModEnchantments.DUAL_BLADE, player.getOffhandItem()));
            dualBonus = ServerConfig.DUAL_WIELD_ATTACK_SPEED.get() + DUAL_BLADE_PER_LEVEL * dualBlade;
        }
        setModifier(player.getAttribute(Attributes.ATTACK_SPEED), DUAL_WIELD_SPEED_ID, dual, dualBonus);
        // Dual-wield combo perk: "1.8 style", no attack cooldown (target i-frames still apply).
        boolean spam = dual && Combos.isPerkActive(player, ComboType.DUAL);
        AttributeInstance speed = player.getAttribute(Attributes.ATTACK_SPEED);
        if (speed != null) {
            if (spam && !speed.hasModifier(DUAL_PERK_SPEED_ID)) {
                speed.addTransientModifier(new AttributeModifier(DUAL_PERK_SPEED_ID, 100.0, AttributeModifier.Operation.ADD_VALUE));
            } else if (!spam && speed.hasModifier(DUAL_PERK_SPEED_ID)) {
                speed.removeModifier(DUAL_PERK_SPEED_ID);
            }
        }

        // Muralha "postura firme": no knockback while charging the heavy attack behind the shield.
        // The Rompe-Terra: no knockback while charging the Terremoto.
        boolean firm = isEnabled() && heavyCharging && (isBulwark(player) && player.isBlocking() || Earthbreaker.holds(player));
        AttributeInstance knockback = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (knockback != null) {
            if (firm && !knockback.hasModifier(BULWARK_FIRM_ID)) {
                knockback.addTransientModifier(new AttributeModifier(BULWARK_FIRM_ID, 1.0, AttributeModifier.Operation.ADD_VALUE));
            } else if (!firm && knockback.hasModifier(BULWARK_FIRM_ID)) {
                knockback.removeModifier(BULWARK_FIRM_ID);
            }
        }

        boolean slow = isEnabled() && heavyCharging;
        setModifier(player.getAttribute(Attributes.MOVEMENT_SPEED), HEAVY_SLOW_ID, slow,
                slow ? -ServerConfig.HEAVY_MOVE_SLOWDOWN.get() : 0.0);
    }

    private static void setModifier(AttributeInstance instance, Identifier id, boolean active, double amount) {
        if (instance == null) {
            return;
        }
        AttributeModifier current = instance.getModifier(id);
        if (!active) {
            if (current != null) {
                instance.removeModifier(id);
            }
            return;
        }
        if (current == null || current.amount() != amount) {
            instance.removeModifier(id);
            instance.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private WeaponRules() {}
}
