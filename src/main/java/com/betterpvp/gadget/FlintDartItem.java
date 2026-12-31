package com.betterpvp.gadget;

import java.util.function.Consumer;

import com.betterpvp.config.ServerConfig;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Dardo de Sílex (v1.1.0): thrown by hand with the right button, no bow needed. Fast and light;
 * from behind it makes the target bleed ({@link FlintDart}). Its own short recharge
 * ({@code dartCooldownTicks}), not the one the effect throwables share.
 */
public class FlintDartItem extends Item implements BagGadget {
    public FlintDartItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (Gadgets.refuseIfDisabled(player)) {
            return InteractionResult.FAIL;
        }
        if (level instanceof ServerLevel serverLevel) {
            throwFrom(serverLevel, player, stack);
        } else {
            startCooldown(player, stack);
        }
        com.betterpvp.combat.Gestures.thrown(player, hand, throwGesture());
        stack.consume(1, player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public net.minecraft.resources.Identifier throwGesture() {
        return com.betterpvp.combat.WeaponAnimations.THROW_OVER;
    }

    @Override
    public void throwFrom(ServerLevel level, Player player, ItemStack stack) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS,
                0.5F, 1.6F + level.getRandom().nextFloat() * 0.2F);
        FlintDart dart = new FlintDart(level, player, stack.copyWithCount(1));
        if (player.hasInfiniteMaterials()) {
            dart.pickup = AbstractArrow.Pickup.CREATIVE_ONLY; // creative: no free stacks on the ground
        }
        dart.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, FlintDart.SPEED, 0.5F);
        level.addFreshEntity(dart);
        startCooldown(player, stack);
        player.awardStat(Stats.ITEM_USED.get(this));
    }

    private static void startCooldown(Player player, ItemStack stack) {
        int cooldown = ServerConfig.SPEC.isLoaded() ? ServerConfig.DART_COOLDOWN.getAsInt() : 8;
        if (cooldown > 0) {
            player.getCooldowns().addCooldown(stack, cooldown);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable("item.betterpvp.flint_dart.desc").withStyle(ChatFormatting.GRAY));
    }
}
