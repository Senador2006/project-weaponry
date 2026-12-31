package com.betterpvp.item;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.registry.ModParticles;
import com.betterpvp.util.ServerScheduler;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorMaterials;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Coroa / Crown (v0.4.0): a special head item, not a weapon. Worn on the head it gives
 * {@code crown.maxHearts} hearts in all (40 max health) and a permanent Speed I. Both come from the
 * item's own attribute modifiers, so milk can't take them and they end the moment it leaves the head
 * (vanilla lowers the health to the new max).
 *
 * <p>Since v1.4.0 it also protects like a netherite helmet (same armor, toughness, knockback
 * resistance, durability and repair) and takes every helmet enchantment, on the enchanting table or
 * the anvil. That comes from the {@code #minecraft:enchantable/*} tags and not from
 * {@code #minecraft:head_armor}: the latter would also let it take trims, which it doesn't.
 *
 * <p>Putting it on fills the new hearts. Swapping it off and on can't be used to heal: within
 * {@code crown.refillCooldownTicks} of taking it off, putting it back only returns the health the
 * crown took with it.
 *
 * <p>Drawn on the head with the model's {@code head} display (it has no equipment asset, so the
 * custom head layer renders the item model, like a carved pumpkin).
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public class CrownItem extends Item {
    public static final Identifier HEALTH_ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "crown_health");
    public static final Identifier ARMOR_ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "crown_armor");
    public static final Identifier SPEED_ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "crown_speed");
    /** Vanilla max health (10 hearts): the crown adds up to {@code crown.maxHearts}. */
    private static final double BASE_HEALTH = 20.0;
    /** Speed per level, like the Speed effect. */
    private static final double SPEED_PER_LEVEL = 0.2;
    public static final int DEFAULT_HEARTS = 20;
    public static final int DEFAULT_SPEED = 1;

    /** Whose protection, durability, enchantability and repair items the crown has. */
    public static final ArmorMaterial MATERIAL = ArmorMaterials.NETHERITE;

    /** Player -> {tick the crown came off, health it took with it}. */
    private static final Map<UUID, double[]> TAKEN_OFF = new HashMap<>();

    public CrownItem(Item.Properties properties) {
        super(properties);
    }

    public static Item.Properties properties(Item.Properties properties) {
        return properties.durability(ArmorType.HELMET.getDurability(MATERIAL.durability())).rarity(Rarity.EPIC).fireResistant()
                .enchantable(MATERIAL.enchantmentValue()).repairable(MATERIAL.repairIngredient())
                .component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD)
                        .setEquipSound(SoundEvents.ARMOR_EQUIP_GOLD).build())
                .attributes(attributes(DEFAULT_HEARTS, DEFAULT_SPEED));
    }

    public static boolean isCrown(ItemStack stack) {
        return stack.getItem() instanceof CrownItem;
    }

    /** Max health the crown adds for {@code hearts} hearts in all. */
    public static double healthBonus(int hearts) {
        return Math.max(0.0, hearts * 2.0 - BASE_HEALTH);
    }

    static ItemAttributeModifiers attributes(int hearts, int speedLevel) {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ARMOR, armor(MATERIAL.defense().getOrDefault(ArmorType.HELMET, 0)), EquipmentSlotGroup.HEAD)
                .add(Attributes.ARMOR_TOUGHNESS, armor(MATERIAL.toughness()), EquipmentSlotGroup.HEAD)
                .add(Attributes.KNOCKBACK_RESISTANCE, armor(MATERIAL.knockbackResistance()), EquipmentSlotGroup.HEAD)
                .add(Attributes.MAX_HEALTH, new AttributeModifier(HEALTH_ID, healthBonus(hearts), AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.HEAD)
                .add(Attributes.MOVEMENT_SPEED, new AttributeModifier(SPEED_ID, SPEED_PER_LEVEL * speedLevel,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), EquipmentSlotGroup.HEAD)
                .build();
    }

    private static AttributeModifier armor(double value) {
        return new AttributeModifier(ARMOR_ID, value, AttributeModifier.Operation.ADD_VALUE);
    }

    private static int hearts() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.CROWN_MAX_HEARTS.getAsInt() : DEFAULT_HEARTS;
    }

    /** The server config's numbers, when they differ from the defaults (the config is synced, so tooltips match). */
    @SubscribeEvent
    static void onAttributes(ItemAttributeModifierEvent event) {
        if (!isCrown(event.getItemStack()) || !ServerConfig.SPEC.isLoaded()) {
            return;
        }
        int hearts = ServerConfig.CROWN_MAX_HEARTS.getAsInt();
        int speed = ServerConfig.CROWN_SPEED_LEVEL.getAsInt();
        if (hearts == DEFAULT_HEARTS && speed == DEFAULT_SPEED) {
            return;
        }
        for (ItemAttributeModifiers.Entry entry : attributes(hearts, speed).modifiers()) {
            event.replaceModifier(entry.attribute(), entry.modifier(), entry.slot());
        }
    }

    /** Fills the new hearts when it goes on; remembers what it took when it comes off. */
    @SubscribeEvent
    static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (event.getSlot() != EquipmentSlot.HEAD || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        boolean was = isCrown(event.getFrom());
        boolean is = isCrown(event.getTo());
        long now = player.level().getGameTime();
        double bonus = healthBonus(hearts());
        if (was && !is) {
            // The modifiers are still on: everything above the max without the crown is lost now.
            double taken = Math.max(0.0, player.getHealth() - (player.getMaxHealth() - bonus));
            TAKEN_OFF.put(player.getUUID(), new double[] {now, taken});
        } else if (is && !was) {
            // Crowned: a ring of gold opens at the feet and twinkles rise around the head.
            LegendaryEffects.shockRing(player.level(), player.position(), 1.6, LegendaryEffects.GOLD, 0);
            LegendaryEffects.circle(player.level(), ModParticles.CROWN_GLINT.get(), player.getEyePosition().add(0.0, 0.15, 0.0), 0.45, 16, 0.03, 0.05);
            double[] off = TAKEN_OFF.remove(player.getUUID());
            int cooldown = ServerConfig.CROWN_REFILL_COOLDOWN.getAsInt();
            float heal = (float) (off != null && now - (long) off[0] < cooldown ? off[1] : bonus);
            if (heal > 0.0F) {
                // The max health goes up right after this event: heal once it has.
                ServerScheduler.schedule(1, () -> {
                    if (player.isAlive() && isCrown(player.getItemBySlot(EquipmentSlot.HEAD))) {
                        player.heal(heal);
                    }
                });
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        TAKEN_OFF.clear();
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.betterpvp.crown.desc").withStyle(ChatFormatting.GOLD));
    }
}
