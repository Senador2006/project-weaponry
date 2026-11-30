package com.betterpvp.movement;

import com.betterpvp.BetterPvP;
import com.betterpvp.registry.ModEnchantments;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

/**
 * Silencioso (boots, v0.3.0): the player's footsteps make no sound, walking, running or in the
 * dagger stealth (whose steps are otherwise audible on purpose).
 *
 * <p>Footsteps are played at the player's exact position with the step sound of the block it
 * stands on, so a sound like that is cancelled when a player wearing Silent boots stands there.
 * Runs on both sides: the server stops the sound going to other players, the client stops the
 * player's own steps.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class SilentSteps {
    /** How close the sound must be to the player's position (steps are played exactly there). */
    private static final double SAME_SPOT_SQR = 1.0E-4;

    public static boolean isSilent(Player player) {
        return ModEnchantments.level(player, ModEnchantments.SILENT, EquipmentSlot.FEET) > 0;
    }

    @SubscribeEvent
    static void onSound(PlayLevelSoundEvent.AtPosition event) {
        Holder<SoundEvent> sound = event.getSound();
        if (sound == null) {
            return;
        }
        Level level = event.getLevel();
        Vec3 at = event.getPosition();
        for (Player player : level.players()) {
            if (player.position().distanceToSqr(at) <= SAME_SPOT_SQR && isStepSound(level, player, sound.value())
                    && isSilent(player)) {
                event.setCanceled(true);
                return;
            }
        }
    }

    /** The step sound of the block under the player, or of the block at its feet (carpet, snow). */
    private static boolean isStepSound(Level level, Player player, SoundEvent sound) {
        return stepOf(level, player.getOnPos(), player) == sound || stepOf(level, player.blockPosition(), player) == sound;
    }

    private static SoundEvent stepOf(Level level, BlockPos pos, Player player) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() ? null : state.getSoundType(level, pos, player).getStepSound();
    }

    private SilentSteps() {}
}
