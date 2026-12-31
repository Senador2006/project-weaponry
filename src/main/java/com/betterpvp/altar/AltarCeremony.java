package com.betterpvp.altar;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.ServerCombat;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.network.AltarCeremonyPayload;
import com.betterpvp.util.ServerScheduler;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The show of an altar ritual (v1.4.0): the offerings spiral into the weapon floating over the altar,
 * the lightning strikes it, and the legendary one comes down to whoever paid for it.
 *
 * <p>Nothing is at stake while it runs: everything is paid at the start and the result already exists,
 * as an item floating over the altar that only its maker can take. If the server stops, the player
 * leaves or dies in the middle, it waits there. What's seen is drawn by the clients (AltarRenderer).
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class AltarCeremony {
    /** On the result's entity: it isn't an offering. */
    private static final String RESULT_TAG = BetterPvP.MODID + ".altar_result";
    /** Where the weapon floats: over the altar's block, in blocks. */
    public static final double HEIGHT = 1.9;
    /** The maker still gets it in the hand from this far; farther away it waits over the altar. */
    private static final double DELIVER_DISTANCE = 16.0;

    private static final double SHOW_DISTANCE = 64.0;

    private static final Set<GlobalPos> RUNNING = new HashSet<>();

    /** When the lightning strikes and the weapon changes, of a ceremony of {@code ticks}. */
    public static int strikeTick(int ticks) {
        return ticks * 2 / 3;
    }

    public static boolean isRunning(ServerLevel level, BlockPos pos) {
        return RUNNING.contains(GlobalPos.of(level.dimension(), pos.immutable()));
    }

    public static boolean isResult(ItemEntity entity) {
        return entity.entityTags().contains(RESULT_TAG);
    }

    public static void start(ServerLevel level, BlockPos altar, ServerPlayer player, InteractionHand hand, ItemStack held,
                      AltarRitual ritual, Map<ItemEntity, Integer> plan, int ticks) {
        BlockPos pos = altar.immutable();
        GlobalPos key = GlobalPos.of(level.dimension(), pos);
        List<ItemStack> offerings = new ArrayList<>();
        plan.forEach((entity, count) -> offerings.add(entity.getItem().copyWithCount(count)));
        ItemStack catalyst = held.copyWithCount(1);
        ItemStack result = AltarRituals.payAndTransform(level, player, held, ritual, plan);

        ItemEntity floating = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + HEIGHT - 0.25, pos.getZ() + 0.5, result, 0.0, 0.0, 0.0);
        floating.setNoGravity(true);
        floating.setInvulnerable(true);
        floating.setUnlimitedLifetime();
        floating.setPickUpDelay(ticks + 2);
        floating.setTarget(player.getUUID());
        floating.addTag(RESULT_TAG);
        level.addFreshEntity(floating);

        RUNNING.add(key);
        AltarCeremonyPayload show = new AltarCeremonyPayload(pos, player.getId(), floating.getId(), ticks, catalyst, offerings);
        for (ServerPlayer viewer : level.players()) {
            if (viewer.distanceToSqr(floating) < SHOW_DISTANCE * SHOW_DISTANCE && viewer.connection.hasChannel(show)) {
                PacketDistributor.sendToPlayer(viewer, show);
            }
        }
        ServerCombat.broadcastAnimation(player, WeaponAnimations.TRIM_SUMMON, true); // the hands rise with the offerings
        level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8F, 0.7F);
        ServerScheduler.schedule(strikeTick(ticks), () -> AltarRituals.celebrate(level, pos, player));
        ServerScheduler.schedule(ticks, () -> {
            RUNNING.remove(key);
            deliver(level, pos, player, hand, floating);
        });
    }

    private static void deliver(ServerLevel level, BlockPos pos, ServerPlayer player, InteractionHand hand, ItemEntity floating) {
        ItemStack result = floating.getItem();
        if (floating.isRemoved() || result.isEmpty()) {
            return;
        }
        AltarRituals.done(level, pos, player, result);
        floating.setNoPickUpDelay();
        if (player.isRemoved() || !player.isAlive() || player.level() != level
                || player.position().distanceToSqr(Vec3.atCenterOf(pos)) > DELIVER_DISTANCE * DELIVER_DISTANCE) {
            return; // it waits
        }
        ItemStack given = result.copy();
        if (AltarRituals.give(player, hand, given)) {
            player.take(floating, 1); // seen flying to the player
            floating.discard();
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(),
                    SoundSource.PLAYERS, 1.0F, 0.8F);
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        RUNNING.clear();
    }

    private AltarCeremony() {}
}
