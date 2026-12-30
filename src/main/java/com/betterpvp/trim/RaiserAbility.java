package com.betterpvp.trim;

import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Ascendente (Raiser, tier II — trail ruins, a figure with its arms up): "Ascensão". The ground
 * throws the player <b>{@code raiser.height} blocks up</b>, with Slow Falling for
 * {@code slowFallTicks}; enemies within {@code pushRadius} of the spot are thrown away. The
 * Selvagem climbs walls; the Ascendente goes up from anywhere.
 */
public final class RaiserAbility implements TrimAbility {
    /** Player gravity and air drag (vanilla), to find the launch speed for a height. */
    private static final double GRAVITY = 0.08;
    private static final double DRAG = 0.98;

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
        return TrimSymbol.ARROW;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.RAISER;
    }

    @Override
    public boolean isMovement() {
        return true;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        ServerLevel level = player.level();
        double height = ServerConfig.SPEC.isLoaded() ? ServerConfig.RAISER_HEIGHT.get() : 10.0;
        int slowFall = ServerConfig.SPEC.isLoaded() ? ServerConfig.RAISER_SLOW_FALL_TICKS.getAsInt() : 120;
        Vec3 spot = player.position();
        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(motion.x, launchSpeed(height), motion.z);
        player.hurtMarked = true;
        player.resetFallDistance();
        TrimEffects.give(player, MobEffects.SLOW_FALLING, 1, slowFall);
        throwAway(player, spot);
        groundBurst(level, spot);
        return true;
    }

    /** Vertical speed that reaches {@code height} blocks with vanilla gravity and drag. */
    public static double launchSpeed(double height) {
        double low = 0.0;
        double high = 6.0;
        for (int i = 0; i < 40; i++) {
            double mid = (low + high) / 2.0;
            if (apex(mid) < height) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return high;
    }

    private static double apex(double speed) {
        double y = 0.0;
        for (double v = speed; v > 0.0; v = (v - GRAVITY) * DRAG) {
            y += v;
        }
        return y;
    }

    /** Enemies near the spot are thrown away from it (bosses too: it's a push, not a hold). */
    private static void throwAway(ServerPlayer player, Vec3 spot) {
        double radius = ServerConfig.SPEC.isLoaded() ? ServerConfig.RAISER_PUSH_RADIUS.get() : 3.0;
        double strength = ServerConfig.SPEC.isLoaded() ? ServerConfig.RAISER_PUSH_STRENGTH.get() : 1.0;
        if (radius <= 0.0 || strength <= 0.0) {
            return;
        }
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, new AABB(spot, spot).inflate(radius, 2.0, radius),
                e -> TrimTargets.isEnemy(player, e) && horizontalDistance(e.position(), spot) <= radius)) {
            Vec3 away = new Vec3(target.getX() - spot.x, 0.0, target.getZ() - spot.z);
            away = away.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
            target.push(away.x * strength, 0.4 * strength, away.z * strength);
            target.hurtMarked = true;
            TrainingDummy.annotate(target, Component.translatable("betterpvp.trim.raiser.hit").withStyle(ChatFormatting.GREEN));
        }
    }

    private static double horizontalDistance(Vec3 a, Vec3 b) {
        double dx = a.x - b.x;
        double dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** The ground bursting up: its own block's particles in a ring and a column. */
    private static void groundBurst(ServerLevel level, Vec3 spot) {
        BlockState ground = level.getBlockState(BlockPos.containing(spot.x, spot.y - 0.5, spot.z));
        if (ground.isAir()) {
            ground = Blocks.DIRT.defaultBlockState();
        }
        BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, ground);
        ParticleBurst burst = ParticleBurst.of(dust, 0, 0.0, 0.0, 0.0, 0.6);
        for (int i = 0; i < 24; i++) {
            double angle = Math.PI * 2.0 * i / 24.0;
            burst.at(spot.x + Math.cos(angle) * 1.2, spot.y + 0.1, spot.z + Math.sin(angle) * 1.2, Math.cos(angle) * 0.4, 1.0, Math.sin(angle) * 0.4);
        }
        burst.send(level);
        ParticleBurst.of(dust, 30, 0.3, 1.5, 0.3, 0.2).at(spot.x, spot.y + 1.0, spot.z).send(level);
        for (int i = 0; i < 6; i++) { // the gust that carries it up
            TrimVisuals.wind(level, spot.add(0.0, 0.2 + i * 1.3, 0.0), 1.7 - i * 0.14, i % 2 == 0 ? 0xDFF7E4 : 0xA9E6BE, 0.6, i);
        }
        LegendaryEffects.shockRing(level, spot, 3.2, 0xDFF7E4, 0);
        LegendaryEffects.shockRing(level, spot, 2.0, 0xA9E6BE, 3);
        level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 1.0F, 0.8F);
        level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 1.0F, 0.7F);
    }
}
