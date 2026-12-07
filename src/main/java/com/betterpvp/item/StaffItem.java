package com.betterpvp.item;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;

/**
 * Bastão (v1.2.0, Etapa H): the ninja's long weapon. Little damage, 4 blocks of reach, and a right
 * click that clears space: the Varredura ({@link com.betterpvp.combat.StaffSweep}), a wide sweep
 * that pushes everyone in front away (never up: that's the scythe). Held by the bottom end like the
 * spear; upright on the back.
 *
 * <p>Numbers at the iron tier: 4 damage, 1.6 attacks/s, 4 blocks of reach ({@code weapons.staff.*}).
 * Wood/gold 2, stone/copper 3, diamond 5, netherite 6.
 */
public class StaffItem extends TieredWeaponItem {
    public static final Stats DEFAULTS = new Stats(4.0F, 1.6F, 4.0F);
    public static final Identifier REACH_ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "staff_reach");

    public StaffItem(ToolMaterial material, Item.Properties properties) {
        super(material, properties, DEFAULTS, REACH_ID);
    }

    @Override
    protected Stats configured() {
        return new Stats(ServerConfig.STAFF_DAMAGE.get().floatValue(), ServerConfig.STAFF_ATTACK_SPEED.get().floatValue(),
                ServerConfig.STAFF_REACH.get().floatValue());
    }
}
