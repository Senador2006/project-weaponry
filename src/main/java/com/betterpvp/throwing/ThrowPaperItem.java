package com.betterpvp.throwing;

import java.util.function.Consumer;

import com.betterpvp.config.ServerConfig;
import com.betterpvp.gadget.Gadgets;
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
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * A paper for the throwing weapons (v1.2.0, Etapa E): with it in one hand and a kunai or shuriken in
 * the other, the right button wraps it ({@link ThrowPaper}: the next {@code paperThrows} throws carry
 * it). Like the Revestimentos: one paper per weapon, a new one replaces it. The Papel Explosivo only
 * goes on the kunai; on the shuriken it is refused and not spent.
 */
public class ThrowPaperItem extends Item {
    private final ThrowPaper.Kind kind;

    public ThrowPaperItem(ThrowPaper.Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public ThrowPaper.Kind kind() {
        return kind;
    }

    /** Whether {@code kind} can go on {@code weapon}. */
    public static boolean accepts(ItemStack weapon, ThrowPaper.Kind kind) {
        if (!(weapon.getItem() instanceof ThrowingWeaponItem throwing)) {
            return false;
        }
        return kind != ThrowPaper.Kind.EXPLOSIVE || throwing.kind() == ThrowingWeaponItem.Kind.KUNAI;
    }

    public static int paperThrows() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.PAPER_THROWS.getAsInt() : 3;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack paper = player.getItemInHand(hand);
        ItemStack weapon = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (Gadgets.refuseIfDisabled(player)) {
            return InteractionResult.FAIL;
        }
        if (!accepts(weapon, kind)) {
            if (player instanceof ServerPlayer serverPlayer) {
                String why = ThrowingWeaponItem.isThrowingWeapon(weapon) ? "kunai_only" : "no_weapon";
                serverPlayer.sendOverlayMessage(Component.translatable("betterpvp.paper." + why).withStyle(ChatFormatting.GRAY));
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            int throwsLeft = paperThrows();
            weapon.set(ModDataComponents.THROW_PAPER.get(), new ThrowPaper(kind, throwsLeft));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.2F);
            player.awardStat(Stats.ITEM_USED.get(this));
            paper.consume(1, player);
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendOverlayMessage(Component.translatable("betterpvp.paper.applied", kind.displayName(), weapon.getHoverName(), throwsLeft)
                        .withStyle(kind.color));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        builder.accept(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("betterpvp.paper.how").withStyle(ChatFormatting.DARK_GRAY));
    }
}
