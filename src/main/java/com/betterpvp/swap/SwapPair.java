package com.betterpvp.swap;

import java.util.function.Predicate;
import java.util.function.Supplier;

import com.betterpvp.combat.WeaponRules;
import com.betterpvp.registry.ModSounds;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Quick Swap pairs (docs/atualizacoes/v0.2.0, Etapas B/D): weapon A opens a window, weapon B
 * closes it with a hit. Defaults are the design values; every number is also in the server
 * config (swaps.&lt;name&gt;).
 *
 * <p>A new pair needs: an entry here, what opens it (a call to {@link Swaps#open}) and its effect
 * ({@link SwapEffects}).
 */
public enum SwapPair {
    /**
     * Espada → Mace. Opens: a sword hit with a full charge. Closes: only a mace with Breach.
     * Effect: the mace ignores part of the armor, on top of Breach.
     */
    RUPTURE("rupture", WeaponRules::isSword, WeaponRules::isBreachMace, 6, 200, 0xFFD94B3B, ModSounds.SWAP_RUPTURE),
    /** Machado → Mace. Opens: an axe disables a shield, or a heavy attack lands. Effect: stun + longer shield disable. */
    GUARD_BREAK("guardBreak", WeaponRules::isAxe, WeaponRules::isMace, 8, 300, 0xFFE08A2C, ModSounds.SWAP_GUARD_BREAK),
    /**
     * Lança → Mace. Opens: a lunge, or a spear charge that lands. Effect: the opening counts as a
     * fall for the smash, plus the chain's shockwave.
     */
    METEOR("meteor", WeaponRules::isSpear, WeaponRules::isMace, 10, 240, 0xFFB070FF, ModSounds.SWAP_METEOR),
    /** Lança → Espada. Opens: a spear jab that lands. Effect: the sword hit has the spear's reach. */
    REACH("reach", WeaponRules::isSpear, WeaponRules::isSword, 6, 80, 0xFF5FD7E8, ModSounds.SWAP_REACH),
    /** Besta → Machado. Opens: arriving with the Grappling Hook. Effect: a full heavy attack without charging. */
    BOARDING("boarding", stack -> stack.is(Items.CROSSBOW), WeaponRules::isAxe, 10, 400, 0xFFE8D25A, ModSounds.SWAP_BOARDING),
    /**
     * Foice → Adaga (v0.3.0). Opens: an uppercut that lands. Effect: the target in the air can't
     * block, and the dagger hit counts as in the back (Backstabbing and the dagger's combo).
     */
    REAP("reap", WeaponRules::isScythe, WeaponRules::isDagger, 12, 200, 0xFFB3262E, ModSounds.SWAP_REAP);

    public final String configName;
    /** Weapon A (opens the window). */
    public final Predicate<ItemStack> opener;
    /** Weapon B (closes it with a hit). */
    public final Predicate<ItemStack> closer;
    public final int defaultWindow;
    public final int defaultReload;
    /** Signal and HUD color (ARGB). */
    public final int color;
    public final Supplier<SoundEvent> sound;

    SwapPair(String configName, Predicate<ItemStack> opener, Predicate<ItemStack> closer, int window, int reload, int color,
             Supplier<SoundEvent> sound) {
        this.configName = configName;
        this.opener = opener;
        this.closer = closer;
        this.defaultWindow = window;
        this.defaultReload = reload;
        this.color = color;
        this.sound = sound;
    }

    /** The item drawn on the HUD for this pair (weapon B). */
    public ItemStack icon() {
        return new ItemStack(switch (this) {
            case RUPTURE, GUARD_BREAK, METEOR -> Items.MACE;
            case REACH -> Items.IRON_SWORD;
            case BOARDING -> Items.IRON_AXE;
            case REAP -> com.betterpvp.registry.ModItems.IRON_DAGGER.get();
        });
    }

    public static final SwapPair[] VALUES = values();
}
