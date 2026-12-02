package com.betterpvp.gadget;

import java.util.function.Consumer;

import com.betterpvp.config.ServerConfig;
import com.betterpvp.registry.ModDataComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * A Revestimento de Lâmina (v1.1.0): with it in one hand and a melee weapon in the other, the right
 * button coats the weapon ({@link BladeCoating}: the next {@code coatingHits} hits carry the effect).
 * Gives the glass bottle back. Not on the special weapons of the altars.
 */
public class BladeCoatingItem extends Item {
    private final BladeCoating.Kind kind;

    public BladeCoatingItem(BladeCoating.Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public BladeCoating.Kind kind() {
        return kind;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack coating = player.getItemInHand(hand);
        ItemStack weapon = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (Gadgets.refuseIfDisabled(player)) {
            return InteractionResult.FAIL;
        }
        if (!BladeCoating.canCoat(weapon)) {
            if (player instanceof ServerPlayer serverPlayer) {
                String why = !weapon.isEmpty() && com.betterpvp.combat.WeaponRules.isSpecialWeapon(weapon) ? "special" : "no_weapon";
                serverPlayer.sendOverlayMessage(Component.translatable("betterpvp.coating." + why).withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            int hits = ServerConfig.SPEC.isLoaded() ? ServerConfig.COATING_HITS.getAsInt() : 5;
            weapon.set(ModDataComponents.BLADE_COATING.get(), new BladeCoating(kind, hits));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.8F, 1.3F);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.HONEY_DRINK.value(), SoundSource.PLAYERS, 0.5F, 1.4F);
            player.awardStat(Stats.ITEM_USED.get(this));
            if (!player.hasInfiniteMaterials()) {
                coating.shrink(1);
                ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
                if (!player.getInventory().add(bottle)) {
                    player.drop(bottle, false);
                }
            }
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("betterpvp.coating.applied", kind.displayName(), weapon.getHoverName(), hits)
                        .withStyle(kind.color));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("betterpvp.coating.how").withStyle(ChatFormatting.DARK_GRAY));
    }
}
