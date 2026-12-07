package com.betterpvp.item;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;

/**
 * Katana (v1.2.0, Etapa G): a fast front-on blade. Close to the sword in damage per second
 * (10 against 9.6 at iron) but faster and lighter; its right click is the Corte, a quick cut with a
 * short step forward ({@link com.betterpvp.combat.KatanaSlash}). Held like a sword; on the back,
 * sheathed (BackSlot).
 *
 * <p>Numbers at the iron tier: 5 damage, 2.0 attacks/s, 3 blocks of reach ({@code weapons.katana.*}).
 * Wood/gold 3, stone/copper 4, diamond 6, netherite 7. At 2.0/s a swing comes every 10 ticks, so the
 * vanilla immunity already lets every normal hit in (no dagger rule).
 */
public class KatanaItem extends TieredWeaponItem {
    public static final Stats DEFAULTS = new Stats(5.0F, 2.0F, 3.0F);
    public static final Identifier REACH_ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "katana_reach");

    public KatanaItem(ToolMaterial material, Item.Properties properties) {
        super(material, properties, DEFAULTS, REACH_ID);
    }

    @Override
    protected Stats configured() {
        return new Stats(ServerConfig.KATANA_DAMAGE.get().floatValue(), ServerConfig.KATANA_ATTACK_SPEED.get().floatValue(),
                ServerConfig.KATANA_REACH.get().floatValue());
    }
}
