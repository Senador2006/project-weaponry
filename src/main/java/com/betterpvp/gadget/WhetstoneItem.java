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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Pedra de Amolar (v1.1.0): with it in one hand and a melee weapon in the other, the right button
 * sharpens the weapon ({@link Sharpening}: the next {@code whetstoneHits} hits do
 * {@code whetstoneDamage} more). It isn't used up: it wears like a tool, one use per sharpening.
 * Sharpening again starts the count over. Not on the special weapons of the altars.
 */
public class WhetstoneItem extends Item {
    /** Sharpenings a stone lasts. */
    public static final int USES = 16;

    public WhetstoneItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stone = player.getItemInHand(hand);
        InteractionHand weaponHand = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack weapon = player.getItemInHand(weaponHand);
        if (Gadgets.refuseIfDisabled(player)) {
            return InteractionResult.FAIL;
        }
        if (!BladeCoating.canCoat(weapon)) {
            if (player instanceof ServerPlayer serverPlayer) {
                String why = !weapon.isEmpty() && com.betterpvp.combat.WeaponRules.isSpecialWeapon(weapon) ? "special" : "no_weapon";
                serverPlayer.sendOverlayMessage(Component.translatable("betterpvp.whetstone." + why).withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            int hits = ServerConfig.SPEC.isLoaded() ? ServerConfig.WHETSTONE_HITS.getAsInt() : 10;
            weapon.set(ModDataComponents.SHARPENED.get(), hits);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.7F, 1.4F);
            player.awardStat(Stats.ITEM_USED.get(this));
            stone.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("betterpvp.whetstone.applied", weapon.getHoverName(),
                        String.format("%.1f", Sharpening.bonus()), hits).withStyle(ChatFormatting.WHITE));
            }
        }
        player.getCooldowns().addCooldown(stone, 10); // no sharpening twice by holding the button
        return InteractionResult.SUCCESS;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.betterpvp.whetstone.desc").withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("betterpvp.whetstone.how").withStyle(ChatFormatting.DARK_GRAY));
    }
}
