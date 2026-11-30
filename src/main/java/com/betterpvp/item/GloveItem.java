package com.betterpvp.item;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;

/**
 * Luva (v0.3.0, Etapa F): one item for the pair. Held in the main hand, it's worn on both fists
 * (the client draws it on the empty off hand too) and the left click alternates the arms. The
 * weakest, fastest hit: 3 damage, 3 attacks/s and 2.5 blocks of reach at the iron tier
 * ({@code weapons.glove.*}). Wood/gold 1, stone/copper 2, diamond 4, netherite 5.
 */
public class GloveItem extends TieredWeaponItem {
    public static final Stats DEFAULTS = new Stats(3.0F, 3.0F, 2.5F);
    public static final Identifier REACH_ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "glove_reach");

    public GloveItem(ToolMaterial material, Item.Properties properties) {
        super(material, properties, DEFAULTS, REACH_ID);
    }

    @Override
    protected Stats configured() {
        return new Stats(ServerConfig.GLOVE_DAMAGE.get().floatValue(), ServerConfig.GLOVE_ATTACK_SPEED.get().floatValue(),
                ServerConfig.GLOVE_REACH.get().floatValue());
    }
}
