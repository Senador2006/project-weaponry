package com.betterpvp.item;

import java.util.Optional;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import com.betterpvp.altar.AltarBlock;
import com.betterpvp.altar.AltarLocator;
import com.betterpvp.registry.ModDataComponents;
import com.betterpvp.registry.ModItems;

import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Bússola do Altar: points to the nearest altar of its kind ({@link ModDataComponents#ALTAR_COMPASS}).
 * Not craftable: it only comes from chests of vanilla structures (loot_modifiers/altar_compass_*).
 * <p>
 * It aims by itself: while it is in a player's inventory it asks {@link AltarLocator} every
 * {@link #AUTO_AIM_TICKS} for the nearest altar (a search spread over several ticks; the answer is
 * cached per region, so asking again while the player stays around costs nothing, and walking into
 * a new region re-aims it). Using it does the same at once and says how far the altar is.
 * The target is stored as a vanilla untracked {@code lodestone_tracker}, so the needle is the vanilla
 * compass's; it only changes when a nearer altar is found, never goes back to spinning.
 */
public class AltarCompassItem extends Item {
    /** Between two searches with the same compass. */
    private static final int COOLDOWN_TICKS = 40;
    /** How often a carried compass asks for its altar (staggered by kind, so 8 compasses don't ask together). */
    static final int AUTO_AIM_TICKS = 40;

    public AltarCompassItem(Properties properties) {
        super(properties);
    }

    /** A compass that looks for the {@code kind} altar. */
    public static ItemStack of(AltarBlock.Kind kind) {
        ItemStack stack = new ItemStack(ModItems.ALTAR_COMPASS.get());
        stack.set(ModDataComponents.ALTAR_COMPASS.get(), kind);
        return stack;
    }

    public static AltarBlock.@Nullable Kind kind(ItemStack stack) {
        return stack.get(ModDataComponents.ALTAR_COMPASS.get());
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        AltarBlock.Kind kind = kind(stack);
        if (kind == null) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }
        player.getCooldowns().addCooldown(stack, COOLDOWN_TICKS);
        serverPlayer.sendOverlayMessage(Component.translatable("item.betterpvp.altar_compass.searching", kind.displayName())
                .withStyle(kind.color));
        AltarLocator.locate(serverLevel, player.blockPosition(), kind, player.getUUID(), result -> answer(serverPlayer, serverLevel, kind, result, true));
        return InteractionResult.SUCCESS;
    }

    /** Carried: aims by itself, quietly. */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        AltarBlock.Kind kind = kind(stack);
        if (kind == null || !(owner instanceof ServerPlayer player) || player.isSpectator()
                || (player.tickCount + kind.ordinal() * 5) % AUTO_AIM_TICKS != 0) {
            return;
        }
        AltarLocator.locate(level, player.blockPosition(), kind, player.getUUID(), result -> answer(player, level, kind, result, false));
    }

    private static void answer(ServerPlayer player, ServerLevel searched, AltarBlock.Kind kind, AltarLocator.Result result, boolean asked) {
        if (player.hasDisconnected() || player.level() != searched) {
            return; // left (or changed dimension) while it searched
        }
        if (!asked) {
            if (result.outcome() == AltarLocator.Outcome.FOUND) {
                aimAll(player, kind, result.pos());
            }
            return;
        }
        switch (result.outcome()) {
            case FOUND -> {
                GlobalPos pos = result.pos();
                aimAll(player, kind, pos);
                int blocks = (int) Math.sqrt(player.blockPosition().distSqr(pos.pos().atY(player.getBlockY())));
                player.sendOverlayMessage(Component.translatable("item.betterpvp.altar_compass.found", kind.displayName(), blocks)
                        .withStyle(kind.color));
                searched.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LODESTONE_COMPASS_LOCK,
                        SoundSource.PLAYERS, 1.0F, 1.0F);
            }
            case NOT_FOUND -> player.sendOverlayMessage(Component.translatable("item.betterpvp.altar_compass.not_found", kind.displayName())
                    .withStyle(ChatFormatting.GRAY));
            case WRONG_DIMENSION -> player.sendOverlayMessage(Component.translatable("item.betterpvp.altar_compass.wrong_dimension")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    /** Every compass of {@code kind} the player carries now points at {@code target}. */
    static void aimAll(ServerPlayer player, AltarBlock.Kind kind, GlobalPos target) {
        LodestoneTracker tracker = new LodestoneTracker(Optional.of(target), false);
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(ModItems.ALTAR_COMPASS.get()) && kind(stack) == kind && !tracker.equals(stack.get(DataComponents.LODESTONE_TRACKER))) {
                stack.set(DataComponents.LODESTONE_TRACKER, tracker); // only when it changes: no needless slot sync
            }
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        AltarBlock.Kind kind = kind(stack);
        return kind == null ? super.getName(stack) : Component.translatable("item.betterpvp.altar_compass.of", kind.displayName());
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(DataComponents.LODESTONE_TRACKER) || super.isFoil(stack);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        AltarBlock.Kind kind = kind(stack);
        if (kind == null) {
            return;
        }
        builder.accept(Component.translatable("item.betterpvp.altar_compass.where." + kind.getSerializedName()).withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("item.betterpvp.altar_compass.how").withStyle(ChatFormatting.DARK_GRAY));
    }
}
