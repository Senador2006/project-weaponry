package com.betterpvp.item;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;

/**
 * Adaga (v0.3.0, Etapa B): a short blade with less damage and a faster swing than the sword, and
 * a bit less reach. Held in a reversed grip (the item model does that, see
 * {@code models/item/dagger.json}).
 *
 * <p>Numbers at the iron tier (docs/atualizacoes/v0.3.0): 4 damage, 2.4 attacks/s, 2.5 blocks of
 * reach ({@code weapons.dagger.*}). Wood/gold 2, stone/copper 3, diamond 5, netherite 6.
 */
public class DaggerItem extends TieredWeaponItem {
    public static final Stats DEFAULTS = new Stats(4.0F, 2.4F, 2.5F);
    public static final Identifier REACH_ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "dagger_reach");

    public DaggerItem(ToolMaterial material, Item.Properties properties) {
        super(material, properties, DEFAULTS, REACH_ID);
    }

    @Override
    protected Stats configured() {
        return new Stats(ServerConfig.DAGGER_DAMAGE.get().floatValue(), ServerConfig.DAGGER_ATTACK_SPEED.get().floatValue(),
                ServerConfig.DAGGER_REACH.get().floatValue());
    }
}
