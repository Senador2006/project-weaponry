package com.betterpvp.altar;

import java.util.function.Supplier;

import com.betterpvp.registry.ModParticles;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A ritual altar (v0.4.0): a pedestal where the rituals of {@link AltarRituals} are done. Each
 * special item has its own altar (the ritual's {@code "altar"}), found only in its own structure:
 *
 * <ul>
 * <li>Altar de Sangue: Tridente de Sangue.</li>
 * <li>Altar do Ceifador: Ceifadora.</li>
 * <li>Altar do Abismo: Lâmina do Abismo.</li>
 * <li>Altar Real: Coroa.</li>
 * <li>Altar da Terra: Rompe-Terra.</li>
 * <li>Altar do Trovão: Martelo do Trovão.</li>
 * <li>Altar do Eco: Besta Sônica.</li>
 * <li>Altar do Dragão: Alabarda do Dragão.</li>
 * </ul>
 *
 * Use it holding a ritual's catalyst with the offerings dropped on top; with an empty hand it lists
 * its rituals.
 */
public class AltarBlock extends Block {
    /** How an altar looks and feels: title colour and the particles rising from its basin. */
    public enum Kind {
        BLOOD(ChatFormatting.DARK_RED, () -> ModParticles.BLOOD.get()),
        REAPER(ChatFormatting.DARK_AQUA, () -> ParticleTypes.SCULK_SOUL),
        ABYSS(ChatFormatting.DARK_RED, () -> ParticleTypes.SMALL_FLAME),
        ROYAL(ChatFormatting.GOLD, () -> ParticleTypes.WAX_ON),
        EARTH(ChatFormatting.YELLOW, () -> ParticleTypes.DUST_PLUME),
        THUNDER(ChatFormatting.AQUA, () -> ParticleTypes.ELECTRIC_SPARK),
        ECHO(ChatFormatting.DARK_AQUA, () -> ParticleTypes.SCULK_CHARGE_POP),
        DRAGON(ChatFormatting.LIGHT_PURPLE, () -> ParticleTypes.REVERSE_PORTAL);

        public final ChatFormatting color;
        private final Supplier<ParticleOptions> particle;

        Kind(ChatFormatting color, Supplier<ParticleOptions> particle) {
            this.color = color;
            this.particle = particle;
        }

        public ParticleOptions particle() {
            return particle.get();
        }
    }

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(1.0, 0.0, 1.0, 15.0, 4.0, 15.0),   // base
            Block.box(4.0, 4.0, 4.0, 12.0, 12.0, 12.0),  // column
            Block.box(0.0, 12.0, 0.0, 16.0, 16.0, 16.0)); // basin

    private final Kind kind;

    public AltarBlock(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hitResult) {
        if (stack.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            // The client can't know the rituals: let the server decide (no swing guess).
            return InteractionResult.SUCCESS;
        }
        return switch (AltarRituals.tryRitual(serverLevel, pos, serverPlayer, hand, stack)) {
            case DONE -> InteractionResult.SUCCESS_SERVER;
            case FAILED -> InteractionResult.FAIL;
            case NO_RITUAL -> InteractionResult.TRY_WITH_EMPTY_HAND;
        };
    }

    /** Empty hand: what this altar can do. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendSystemMessage(getName().copy().withStyle(kind.color, ChatFormatting.BOLD));
            serverPlayer.sendSystemMessage(Component.translatable("betterpvp.altar.how").withStyle(ChatFormatting.GRAY));
            for (AltarRitual ritual : AltarRituals.forAltar(this)) {
                serverPlayer.sendSystemMessage(Component.literal(" • ").withStyle(kind.color).append(AltarRituals.describe(ritual)));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(4) == 0) {
            level.addParticle(kind.particle(), pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 1.02,
                    pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0.0, kind == Kind.BLOOD ? 0.0 : 0.02, 0.0);
        }
    }
}
