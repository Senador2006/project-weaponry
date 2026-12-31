package com.betterpvp.gadget;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/**
 * An effect throwable (v1.1.0): thrown with the right button like a snowball (same sound, swing,
 * speed and arc) as a {@link ThrownGadget}, and puts all the effect throwables on the shared
 * recharge ({@link Gadgets#startSharedCooldown}). Subclasses say what the impact does.
 */
public abstract class ThrowableGadgetItem extends Item implements BagGadget {
    /** The snowball's throw. */
    private static final float POWER = 1.5F;
    private static final float INACCURACY = 1.0F;

    protected ThrowableGadgetItem(Properties properties) {
        super(properties);
    }

    /** How hard it is thrown: the snowball's by default. */
    protected float throwPower() {
        return POWER;
    }

    /** Server: it hit {@code result}'s entity. */
    public void onHitEntity(ThrownGadget gadget, ServerLevel level, EntityHitResult result) {
    }

    /** Server: it hit a block. */
    public void onHitBlock(ThrownGadget gadget, ServerLevel level, BlockHitResult result) {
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
            Gadgets.startSharedCooldown(player); // the client shows the darkened icons at once
        }
        com.betterpvp.combat.Gestures.thrown(player, hand, throwGesture());
        stack.consume(1, player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void throwFrom(ServerLevel level, Player player, ItemStack stack) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS,
                0.5F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
        ThrownGadget thrown = new ThrownGadget(level, player, stack.copyWithCount(1));
        thrown.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, throwPower(), INACCURACY);
        level.addFreshEntity(thrown);
        Gadgets.startSharedCooldown(player);
        player.awardStat(Stats.ITEM_USED.get(this));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
    }
}
