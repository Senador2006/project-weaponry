package com.betterpvp.trim;

import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Moldador (Shaper, tier II — trail ruins, the shaped clay of what were buildings): "Torre de
 * Barro". A {@link ClayTower} rises under the player in half a second and carries it up: a high,
 * covered spot for {@code shaper.durationTicks} (the Ascendente throws up and falls; the Moldador
 * <b>stays</b> up). It needs firm ground and {@code towerHeight + 2} free blocks over the 3 × 3;
 * without room it doesn't rise and the recharge isn't spent.
 */
public final class ShaperAbility implements TrimAbility {
    @Override
    public int tier() {
        return 2;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_SLAM;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.TOWER;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.SHAPER;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.SHAPER_DURATION.getAsInt() : 240;
    }

    @Override
    public boolean isMovement() {
        return true;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        ServerLevel level = player.level();
        int height = towerHeight();
        BlockPos ground = groundUnder(player);
        if (ground == null || !hasRoom(level, ground.above(), height + 2)) {
            player.sendOverlayMessage(Component.translatable("betterpvp.trim.shaper.no_room").withStyle(ChatFormatting.GRAY));
            return false;
        }
        double groundY = ground.getY() + 1.0;
        float health = (float) (ServerConfig.SPEC.isLoaded() ? ServerConfig.SHAPER_TOWER_HEALTH.get() : 40.0);
        ClayTower tower = ClayTower.raise(level, player, ground.getX() + 0.5, groundY, ground.getZ() + 0.5, height, durationTicks(), health);
        state.linked = tower.getId();
        // the tower carries the player up: thrown to just over its top, it lands on it as it finishes rising
        player.setDeltaMovement(0.0, RaiserAbility.launchSpeed(height + 0.6), 0.0);
        player.hurtMarked = true;
        player.resetFallDistance();
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        if (!(player.level().getEntity(state.linked) instanceof ClayTower tower) || tower.isRemoved()) {
            state.finished = true; // broken: the ability (and its recharge) ends with it
        } else if (age > ClayTower.RISE_TICKS) {
            player.resetFallDistance(); // standing on an entity never "lands"
        }
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        if (player.level().getEntity(state.linked) instanceof ClayTower tower) {
            tower.collapse();
        }
    }

    /** The firm block right under the player's feet (its top face full), or null in the air. */
    public static @org.jspecify.annotations.Nullable BlockPos groundUnder(ServerPlayer player) {
        BlockPos below = BlockPos.containing(player.getX(), player.getY() - 0.2, player.getZ());
        ServerLevel level = player.level();
        if (player.getY() - (below.getY() + 1.0) > 0.5 || !level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
            return null;
        }
        return below;
    }

    /** Whether the 3 × 3 columns from {@code base} up, {@code blocks} high, have nothing to collide with. */
    public static boolean hasRoom(ServerLevel level, BlockPos base, int blocks) {
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-1, 0, -1), base.offset(1, blocks - 1, 1))) {
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static int towerHeight() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.SHAPER_TOWER_HEIGHT.getAsInt() : 4;
    }
}
