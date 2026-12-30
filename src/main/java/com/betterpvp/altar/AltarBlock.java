package com.betterpvp.altar;

import java.util.function.Supplier;

import com.betterpvp.BetterPvP;
import com.betterpvp.registry.ModParticles;
import com.mojang.serialization.Codec;

import io.netty.buffer.ByteBuf;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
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
 * <li>Altar do Vento: Katana Atômica (v1.2.0, on top of the Torre do Vento).</li>
 * </ul>
 *
 * Use it holding a ritual's catalyst with the offerings dropped on top; with an empty hand it lists
 * its rituals.
 */
public class AltarBlock extends Block {
    /** How an altar looks and feels: title colour and the particles rising from its basin. */
    public enum Kind implements StringRepresentable {
        BLOOD(ChatFormatting.DARK_RED, 0xC0182B, () -> ModParticles.BLOOD.get()),
        REAPER(ChatFormatting.DARK_AQUA, 0x7A2BD0, () -> ModParticles.REAPER_SOUL.get()),
        ABYSS(ChatFormatting.DARK_RED, 0xF0601E, () -> ModParticles.ABYSS_MOTE.get()),
        ROYAL(ChatFormatting.GOLD, 0xF5C842, () -> ModParticles.CROWN_GLINT.get()),
        EARTH(ChatFormatting.YELLOW, 0xB8823A, () -> ModParticles.AMBER_EMBER.get()),
        THUNDER(ChatFormatting.AQUA, 0x57D6FF, () -> ModParticles.THUNDER_ARC.get()),
        ECHO(ChatFormatting.DARK_AQUA, 0x18A89A, () -> ParticleTypes.SCULK_CHARGE_POP),
        DRAGON(ChatFormatting.LIGHT_PURPLE, 0xE46FD6, () -> ModParticles.DRAGON_FLAME.get()),
        /** v1.2.0: on the terrace of the Torre do Vento. */
        WIND(ChatFormatting.GREEN, 0x9CE8C0, () -> ParticleTypes.CHERRY_LEAVES);

        public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);
        public static final StreamCodec<ByteBuf, Kind> STREAM_CODEC =
                ByteBufCodecs.VAR_INT.map(i -> values()[Math.floorMod(i, values().length)], Kind::ordinal);

        public final ChatFormatting color;
        /** A colour of its own (two altars share each chat colour): the Bússola do Altar's rim. */
        public final int rgb;
        private final Supplier<ParticleOptions> particle;

        Kind(ChatFormatting color, int rgb, Supplier<ParticleOptions> particle) {
            this.color = color;
            this.rgb = rgb;
            this.particle = particle;
        }

        public ParticleOptions particle() {
            return particle.get();
        }

        /** {@code blood}, {@code reaper}... */
        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        /** The altar's structure: {@code betterpvp:<kind>_altar}; the Altar do Vento's is the Torre do Vento. */
        public ResourceKey<Structure> structure() {
            String path = this == WIND ? "wind_tower" : getSerializedName() + "_altar";
            return ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(BetterPvP.MODID, path));
        }

        /** The altar block's name ("Altar de Sangue"). */
        public Component displayName() {
            return Component.translatable("block." + BetterPvP.MODID + "." + getSerializedName() + "_altar");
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
