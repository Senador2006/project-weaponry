package com.betterpvp.trim;

import org.jspecify.annotations.Nullable;

import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.core.particles.ParticleTypes;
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
 * Explorador (Wayfinder, tier II — trail ruins, the pattern looks like a compass rose): "Passo do
 * Viajante". A <b>teleport</b> of {@code wayfinder.distance} where the player looks, stopping
 * before a solid block, without fall damage. It stores {@code charges} uses (2) that can go one
 * right after the other; each one recharges on its own. In, out, through.
 */
public final class WayfinderAbility implements TrimAbility {
    private static final int TRAIL_COLOR = 0xE8C46A;

    @Override
    public int tier() {
        return 2;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_POINT;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.COMPASS;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.WAYFINDER;
    }

    @Override
    public int charges() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.WAYFINDER_CHARGES.getAsInt() : 2;
    }

    @Override
    public boolean isMovement() {
        return true;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        Vec3 to = destination(player, ServerConfig.SPEC.isLoaded() ? ServerConfig.WAYFINDER_DISTANCE.get() : 8.0);
        if (to == null) {
            return false; // a wall right in front: nothing happens, no charge spent
        }
        ServerLevel level = player.level();
        Vec3 from = player.position();
        Vec3 chest = new Vec3(0.0, 0.95, 0.0);
        TrimVisuals.ray(level, from.add(chest), to.add(chest), TRAIL_COLOR, 0.16, 10);
        TrimVisuals.hoop(level, from.add(chest), to.subtract(from), 1.3, TRAIL_COLOR, 0);
        LegendaryEffects.shockRing(level, to, 1.8, TRAIL_COLOR, 0);
        TrimVisuals.motes(level, from.add(chest), 14, 0.35, 0.8, TRAIL_COLOR, 0.1);
        ParticleBurst.of(ParticleTypes.REVERSE_PORTAL, 12, 0.3, 0.8, 0.3, 0.05).at(from.x, from.y + 1.0, from.z).send(level);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 1.5F);
        player.teleportTo(to.x, to.y, to.z);
        player.resetFallDistance();
        ParticleBurst.of(ParticleTypes.REVERSE_PORTAL, 12, 0.3, 0.8, 0.3, 0.05).at(to.x, to.y + 1.0, to.z).send(level);
        level.playSound(null, to.x, to.y, to.z, SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, 1.0F, 1.2F);
        return true;
    }

    /**
     * Where the teleport lands: up to {@code distance} along the look, short of the first block in
     * the way, at the farthest spot where the player fits. Null when it can't move a block.
     */
    public static @Nullable Vec3 destination(ServerPlayer player, double distance) {
        ServerLevel level = player.level();
        Vec3 look = player.getLookAngle();
        Vec3 eyes = player.getEyePosition();
        BlockHitResult wall = level.clip(new ClipContext(eyes, eyes.add(look.scale(distance)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        double max = wall.getType() == HitResult.Type.MISS ? distance : eyes.distanceTo(wall.getLocation()) - 0.4;
        for (double d = max; d >= 1.0; d -= 0.25) {
            Vec3 move = look.scale(d);
            if (level.noCollision(player, player.getBoundingBox().move(move))) {
                return player.position().add(move);
            }
        }
        return null;
    }
}
