package com.betterpvp.item;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

/**
 * Foice (v0.3.0, Etapa D): damage and swing between the sword and the axe, half a block more
 * reach, and a sweep (like the sword's) over a wider arc.
 *
 * <p>Numbers at the iron tier: 7.5 damage, 1.2 attacks/s, 3.5 blocks of reach
 * ({@code weapons.scythe.*}). Wood/gold 5.5, stone/copper 6.5, diamond 8.5, netherite 9.5.
 */
public class ScytheItem extends TieredWeaponItem {
    public static final Stats DEFAULTS = new Stats(7.5F, 1.2F, 3.5F);
    public static final Identifier REACH_ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "scythe_reach");
    /** The sword sweeps whatever is within 1 block of the target (sideways); the scythe within this. */
    private static final double SWEEP_SPREAD = 2.0;

    public ScytheItem(ToolMaterial material, Item.Properties properties) {
        super(material, properties, DEFAULTS, REACH_ID);
    }

    /** A scythe with its own numbers (the Ceifadora). */
    protected ScytheItem(ToolMaterial material, Item.Properties properties, Stats defaults) {
        super(material, properties, defaults, REACH_ID);
    }

    @Override
    protected Stats configured() {
        return new Stats(ServerConfig.SCYTHE_DAMAGE.get().floatValue(), ServerConfig.SCYTHE_ATTACK_SPEED.get().floatValue(),
                ServerConfig.SCYTHE_REACH.get().floatValue());
    }

    /** Sweeps like a sword (Sweeping Edge works too). */
    @Override
    public boolean canPerformAction(ItemInstance stack, ItemAbility itemAbility) {
        return itemAbility == ItemAbilities.SWORD_SWEEP || super.canPerformAction(stack, itemAbility);
    }

    /** A wider arc than the sword's; still only what's within reach of the player gets hit. */
    @Override
    public AABB getSweepHitBox(ItemStack stack, Player player, Entity target) {
        return target.getBoundingBox().inflate(SWEEP_SPREAD, 0.25, SWEEP_SPREAD);
    }
}
