package com.betterpvp.item;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

/**
 * The mod's melee weapons that come in tiers like the sword (v0.3.0, Etapa A): wood to diamond at
 * the crafting table, netherite at the smithing table.
 *
 * <p>Each weapon has its numbers at the iron tier ({@link Stats}): damage, attacks per second and
 * reach. The other tiers add the material's damage bonus like the sword does. The registered
 * values are the defaults; {@link #onAttributes} swaps in the server config's numbers when they
 * differ (the config is synced, so tooltips match).
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public abstract class TieredWeaponItem extends Item {
    /** Damage at the iron tier, attacks per second, attack reach in blocks. */
    public record Stats(float damage, float speed, float reach) {}

    /** Vanilla player values the item modifiers add to. */
    private static final float PLAYER_DAMAGE = 1.0F;
    private static final float PLAYER_SPEED = 4.0F;
    private static final float PLAYER_REACH = 3.0F;

    private final ToolMaterial material;
    private final Stats defaults;
    private final Identifier reachId;

    protected TieredWeaponItem(ToolMaterial material, Item.Properties properties, Stats defaults, Identifier reachId) {
        super(material.applySwordProperties(properties, 0.0F, 0.0F).attributes(attributes(material, defaults, reachId)));
        this.material = material;
        this.defaults = defaults;
        this.reachId = reachId;
    }

    public ToolMaterial material() {
        return material;
    }

    /** The numbers from the server config (only read while it's loaded). */
    protected abstract Stats configured();

    /** Main-hand modifiers for {@code material} with {@code stats} at the iron tier. */
    static ItemAttributeModifiers attributes(ToolMaterial material, Stats stats, Identifier reachId) {
        float damage = stats.damage() + material.attackDamageBonus() - ToolMaterial.IRON.attackDamageBonus();
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, damage - PLAYER_DAMAGE, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED,
                        new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, stats.speed() - PLAYER_SPEED, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ENTITY_INTERACTION_RANGE,
                        new AttributeModifier(reachId, stats.reach() - PLAYER_REACH, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }

    @SubscribeEvent
    static void onAttributes(ItemAttributeModifierEvent event) {
        if (!(event.getItemStack().getItem() instanceof TieredWeaponItem weapon) || !ServerConfig.SPEC.isLoaded()) {
            return;
        }
        Stats stats = weapon.configured();
        if (stats.equals(weapon.defaults)) {
            return;
        }
        for (ItemAttributeModifiers.Entry entry : attributes(weapon.material, stats, weapon.reachId).modifiers()) {
            event.replaceModifier(entry.attribute(), entry.modifier(), entry.slot());
        }
    }
}
