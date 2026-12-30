package com.betterpvp.trim;

import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Fluxo (Flow, tier III — the ominous vault of the trial chambers, the Breeze and the wind):
 * "Turbilhão". A <b>tornado</b> where the player aims (up to {@code flow.range}, on the ground
 * under that spot), of {@code flow.radius}, for {@code flow.durationTicks}: it pulls enemies to its
 * middle and lifts them a little, hurts them, and throws projectiles back out. Area control: it
 * gathers the enemy team for the player's team to punish. The recharge starts when it dies down.
 */
public final class FlowAbility implements TrimAbility {
    /** How far down from the aimed spot it looks for the ground. */
    private static final int GROUND_SEARCH = 8;

    @Override
    public int tier() {
        return 3;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_WHIRL;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.SPIRAL;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.FLOW;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.FLOW_DURATION.getAsInt() : 120;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        ServerLevel level = player.level();
        Vec3 at = target(player, ServerConfig.SPEC.isLoaded() ? ServerConfig.FLOW_RANGE.get() : 16.0);
        double radius = ServerConfig.SPEC.isLoaded() ? ServerConfig.FLOW_RADIUS.get() : 3.0;
        FlowTornado tornado = FlowTornado.spawn(level, player, at, radius, durationTicks() + 5);
        state.linked = tornado.getId();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 1.0F, 0.8F);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        if (!(player.level().getEntity(state.linked) instanceof FlowTornado tornado) || tornado.isRemoved()) {
            state.finished = true;
        }
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        if (player.level().getEntity(state.linked) instanceof FlowTornado tornado) {
            tornado.discard();
        }
    }

    /** The spot: the first block along the look (or the end of the range), dropped to the ground below it. */
    public static Vec3 target(ServerPlayer player, double range) {
        ServerLevel level = player.level();
        Vec3 eyes = player.getEyePosition();
        Vec3 end = eyes.add(player.getLookAngle().scale(range));
        BlockHitResult hit = level.clip(new ClipContext(eyes, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 spot = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation().add(player.getLookAngle().scale(-0.3));
        BlockPos pos = BlockPos.containing(spot);
        for (int i = 0; i <= GROUND_SEARCH; i++) {
            BlockPos below = pos.below(i + 1);
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                return new Vec3(spot.x, below.getY() + 1.0, spot.z);
            }
        }
        return spot;
    }
}
