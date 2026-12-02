package com.betterpvp.gadget;

import java.util.List;
import java.util.function.Supplier;

import com.betterpvp.config.ServerConfig;
import com.betterpvp.registry.ModTags;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/**
 * Rules shared by the Battle Gadgets (v1.1.0): the on/off switch, the recharge shared by the
 * effect throwables, and which entities the control gadgets can't hold or blind.
 */
public final class Gadgets {
    /**
     * The effect throwables that share one recharge (ink pouches, web ball, dripstone shards): using
     * one puts them all on cooldown. Each gadget adds itself here when it is made; the Flint Darts
     * have their own recharge and aren't in it.
     */
    private static final List<Supplier<? extends Item>> SHARED_COOLDOWN = new java.util.ArrayList<>();

    public static void sharesCooldown(Supplier<? extends Item> item) {
        SHARED_COOLDOWN.add(item);
    }

    public static boolean isEnabled() {
        return !ServerConfig.SPEC.isLoaded() || ServerConfig.GADGETS_ENABLED.getAsBoolean();
    }

    /** Server: tells {@code player} the gadgets are off on this server; true when they are (the use is refused). */
    public static boolean refuseIfDisabled(Player player) {
        if (isEnabled()) {
            return false;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendOverlayMessage(Component.translatable("betterpvp.gadget.disabled").withStyle(ChatFormatting.GRAY));
        }
        return true;
    }

    /**
     * Starts the shared recharge on every effect throwable at once. It is one vanilla cooldown per
     * item (the cooldown group of an item without a {@code use_cooldown} component is its id), so
     * each shows the darkened icon and the server syncs it like the ender pearl's.
     */
    public static void startSharedCooldown(Player player) {
        int ticks = ServerConfig.SPEC.isLoaded() ? ServerConfig.GADGET_THROW_COOLDOWN.getAsInt() : 30;
        if (ticks <= 0) {
            return;
        }
        for (Supplier<? extends Item> item : SHARED_COOLDOWN) {
            player.getCooldowns().addCooldown(BuiltInRegistries.ITEM.getKey(item.get()), ticks);
        }
    }

    /** Bosses and big mobs ({@code #betterpvp:gadget_immune}): the control gadgets only damage them. */
    public static boolean isImmune(Entity entity) {
        return entity.getType().builtInRegistryHolder().is(ModTags.GADGET_IMMUNE);
    }

    private Gadgets() {}
}
