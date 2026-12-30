package com.betterpvp.trim;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Braço Direito (v1.3.2; Anfitrião e Duna de ouro, alternados), the loyal second in command: links
 * the player to the nearest ally (a player of the same team) within range. While linked, part of
 * the damage the ally takes goes to the player instead (who has Resistance for it), and each time
 * the ally is hit the player dashes to them. Without an ally near it can't be used (no recharge spent).
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class RightHandAbility implements TrimAbility {
    public static final String NAME = "right_hand";
    public static final String ID = BetterPvP.MODID + ":" + NAME;
    private static final int COLOR = 0xF2C14E;
    private static final int DASH_EVERY = 20;
    /** Owner → the ally they guard. */
    private static final Map<UUID, UUID> LINKS = new HashMap<>();
    private static final Map<UUID, Long> NEXT_DASH = new HashMap<>();
    /** The redirected damage is being dealt (no redirecting it again). */
    private static boolean sharing;

    @Override
    public int tier() {
        return 5;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_GUARD;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.FIST;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.RIGHT_HAND;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.RIGHT_HAND_DURATION.getAsInt() : 300;
    }

    @Override
    public @Nullable Component refusal(ServerPlayer player) {
        return nearestAlly(player) == null ? Component.translatable("betterpvp.trim.right_hand.no_ally") : null;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        ServerPlayer ally = nearestAlly(player);
        if (ally == null) {
            return false;
        }
        LINKS.put(player.getUUID(), ally.getUUID());
        int resistance = resistanceLevel();
        if (resistance > 0) {
            TrimEffects.give(player, MobEffects.RESISTANCE, resistance, durationTicks());
        }
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_GOLD.value(), SoundSource.PLAYERS, 1.2F, 0.8F);
        level.playSound(null, ally.getX(), ally.getY(), ally.getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.8F, 1.4F);
        tether(level, player, ally);
        for (ServerPlayer one : List.of(player, ally)) {
            LegendaryEffects.shockRing(level, one.position(), 2.0, COLOR, 0);
            TrimVisuals.motes(level, TrimVisuals.middle(one), 14, 0.5, 0.8, COLOR, 0.1);
        }
        TrimVisuals.symbol(level, ally, TrimSymbol.SHIELD, COLOR, 0.32);
        ally.sendOverlayMessage(Component.translatable("betterpvp.trim.right_hand.guarded", player.getDisplayName()).withStyle(ChatFormatting.GOLD));
        player.sendOverlayMessage(Component.translatable("betterpvp.trim.right_hand.guarding", ally.getDisplayName()).withStyle(ChatFormatting.GOLD));
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        ServerPlayer ally = ally(player);
        if (ally != null && age % 3 == 0) {
            tether(player.level(), player, ally);
        }
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        LINKS.remove(player.getUUID());
        NEXT_DASH.remove(player.getUUID());
        int resistance = resistanceLevel();
        if (resistance > 0) {
            TrimEffects.takeBack(player, MobEffects.RESISTANCE, resistance, state.activeEnd - player.level().getGameTime());
        }
    }

    /** The closest living player of the same team within range. */
    public static @Nullable ServerPlayer nearestAlly(ServerPlayer player) {
        double range = range();
        ServerPlayer best = null;
        double bestDistance = range * range;
        for (ServerPlayer other : player.level().players()) {
            double distance = other.distanceToSqr(player);
            if (other != player && other.isAlive() && !other.isSpectator() && player.isAlliedTo(other) && distance <= bestDistance) {
                best = other;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** The ally {@code player} guards, while the link holds (alive, same level, within twice the range). */
    public static @Nullable ServerPlayer ally(ServerPlayer player) {
        UUID id = LINKS.get(player.getUUID());
        if (id == null || !ServerTrims.isActive(player, ID)) {
            return null;
        }
        ServerPlayer ally = player.level().getServer().getPlayerList().getPlayer(id);
        double reach = range() * 2.0;
        return ally != null && ally.isAlive() && ally.level() == player.level() && ally.distanceToSqr(player) <= reach * reach ? ally : null;
    }

    /** Whoever guards {@code ally} now, if anyone. */
    private static @Nullable ServerPlayer guardOf(ServerPlayer ally) {
        for (Map.Entry<UUID, UUID> link : LINKS.entrySet()) {
            if (link.getValue().equals(ally.getUUID())) {
                ServerPlayer owner = ally.level().getServer().getPlayerList().getPlayer(link.getKey());
                if (owner != null && owner.isAlive() && ally(owner) == ally) {
                    return owner;
                }
            }
        }
        return null;
    }

    /** Part of the ally's damage goes to the guard (after the ally's own reductions ran, LOW). */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (sharing || !(event.getEntity() instanceof ServerPlayer ally) || event.getAmount() <= 0.0F) {
            return;
        }
        ServerPlayer guard = guardOf(ally);
        if (guard == null || event.getSource().getEntity() == guard) {
            return;
        }
        double share = ServerConfig.SPEC.isLoaded() ? ServerConfig.RIGHT_HAND_SHARE.get() : 0.5;
        float taken = (float) (event.getAmount() * share);
        event.setAmount(event.getAmount() - taken);
        sharing = true;
        try {
            guard.hurtServer(guard.level(), guard.damageSources().generic(), taken);
        } finally {
            sharing = false;
        }
        TrimVisuals.ray(guard.level(), ally.position().add(0.0, 1.0, 0.0), guard.position().add(0.0, 1.0, 0.0), 0xFF6A4A, 0.16, 7); // the wound it takes over
        TrimVisuals.burst(guard.level(), ally, 10, COLOR, 0.1, 0.15);
        dash(guard, ally);
    }

    /** Toward the ally, at most once a second, if not already at their side. */
    private static void dash(ServerPlayer guard, ServerPlayer ally) {
        long now = guard.level().getGameTime();
        if (guard.distanceToSqr(ally) < 9.0 || now < NEXT_DASH.getOrDefault(guard.getUUID(), 0L)) {
            return;
        }
        NEXT_DASH.put(guard.getUUID(), now + DASH_EVERY);
        Vec3 to = ally.position().subtract(guard.position());
        Vec3 push = new Vec3(to.x, 0.0, to.z).normalize().scale(Math.min(1.6, 0.4 + to.horizontalDistance() * 0.12));
        guard.setDeltaMovement(push.x, 0.35, push.z);
        guard.hurtMarked = true;
        TrimVisuals.hoop(guard.level(), guard.position().add(0.0, 0.9, 0.0).subtract(push.scale(0.4)), push, 1.0, COLOR, 0);
        guard.level().playSound(null, guard.getX(), guard.getY(), guard.getZ(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 0.8F, 1.2F);
    }

    /** A golden bond between the two. */
    private static void tether(ServerLevel level, ServerPlayer player, ServerPlayer ally) {
        TrimVisuals.ray(level, player.position().add(0.0, 1.0, 0.0), ally.position().add(0.0, 1.0, 0.0), COLOR, 0.07, 5);
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        LINKS.clear();
        NEXT_DASH.clear();
    }

    private static double range() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.RIGHT_HAND_RANGE.get() : 16.0;
    }

    private static int resistanceLevel() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.RIGHT_HAND_RESISTANCE_LEVEL.getAsInt() : 2;
    }
}
