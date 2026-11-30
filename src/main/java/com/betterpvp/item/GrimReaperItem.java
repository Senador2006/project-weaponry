package com.betterpvp.item;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Ceifadora / Grim Reaper (v0.4.0): an improved scythe. It is in {@code #betterpvp:scythes}, so it
 * sweeps, uppercuts and takes the scythe enchantments; the rest (Sangramento on the uppercut, its
 * own cooldown, the combo "Juízo" and the Corte Ceifador) is in {@link com.betterpvp.combat.GrimReaper}.
 * Made at the Altar de Sangue from a netherite scythe (its enchantments carry over).
 *
 * <p>10 damage (netherite scythe 9.5), 1.2 attacks/s, 3.5 blocks of reach, 2200 durability,
 * fire resistant. These numbers are fixed (not in the scythe config).
 */
public class GrimReaperItem extends ScytheItem {
    public static final int DURABILITY = 2200;
    public static final Stats STATS = new Stats(10.0F, 1.2F, 3.5F);
    /**
     * Netherite, with its own durability and the iron tier's damage bonus: the weapon's numbers are
     * given at the iron tier, so with it {@link #STATS} are the final numbers.
     */
    public static final ToolMaterial MATERIAL = new ToolMaterial(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, DURABILITY,
            ToolMaterial.NETHERITE.speed(), ToolMaterial.IRON.attackDamageBonus(), ToolMaterial.NETHERITE.enchantmentValue(),
            ItemTags.NETHERITE_TOOL_MATERIALS);

    public GrimReaperItem(Item.Properties properties) {
        super(MATERIAL, properties, STATS);
    }

    public static Item.Properties properties(Item.Properties properties) {
        return properties.rarity(Rarity.EPIC).fireResistant();
    }

    @Override
    protected Stats configured() {
        return STATS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.betterpvp.grim_reaper.desc").withStyle(ChatFormatting.DARK_GRAY));
        builder.accept(Component.translatable("item.betterpvp.grim_reaper.uppercut").withStyle(ChatFormatting.GRAY));
    }
}
