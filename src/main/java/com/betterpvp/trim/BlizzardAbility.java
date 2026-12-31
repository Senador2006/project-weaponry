package com.betterpvp.trim;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.registry.ModParticles;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * Nevasca (v1.3.2; Ala, Costa, Ala, Costa, all diamond): a snowstorm that moves with the player.
 * Every enemy inside freezes as in powder snow (slower and slower, the frozen screen, then 1
 * damage every 2 s once fully frozen; leather keeps it out, as in vanilla), and the water under
 * the player turns to ice that melts by itself, like Frost Walker. No price.
 */
public final class BlizzardAbility implements TrimAbility {
    public static final String NAME = "blizzard";
    public static final String ID = BetterPvP.MODID + ":" + NAME;
    private static final int ICE = 0xBDE9FF;

    @Override
    public int tier() {
        return 5;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_WHIRL;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.SNOWFLAKE;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.BLIZZARD;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.BLIZZARD_DURATION.getAsInt() : 200;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.POWDER_SNOW_BREAK, SoundSource.PLAYERS, 1.2F, 0.6F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1.0F, 0.7F);
        ParticleBurst.of(ModParticles.TRIM_SNOW.get(), 60, 1.2, 1.0, 1.2, 0.12).at(player.getX(), player.getY() + 1.0, player.getZ()).send(level);
        LegendaryEffects.shockRing(level, player.position(), radius(), ICE, 0);
        LegendaryEffects.shockRing(level, player.position(), radius() * 0.6, 0xFFFFFF, 4);
        freezeAround(player);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        freezeAround(player);
        freezeWater(player);
        if (age % 2 == 0) {
            snow(player.level(), player, radius());
        }
        if (age % 6 == 0) {
            TrimVisuals.wind(player.level(), player.position().add(0.0, 0.25, 0.0), radius(), ICE, 0.16, 0);
            TrimVisuals.wind(player.level(), player.position().add(0.0, 2.6 + player.getRandom().nextDouble(), 0.0), radius() * 0.85, 0xFFFFFF, 0.2, 3);
        }
        if (age % 8 == 0) {
            TrimVisuals.perimeter(player.level(), player.position(), radius(), ICE);
        }
        if (age % 30 == 0) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.POWDER_SNOW_STEP, SoundSource.PLAYERS, 0.8F, 0.5F);
        }
    }

    /** The enemies inside get colder each tick (vanilla thaws 2 a tick out of powder snow). */
    private static void freezeAround(ServerPlayer player) {
        double radius = radius();
        ServerLevel level = player.level();
        int seconds = ServerConfig.SPEC.isLoaded() ? ServerConfig.BLIZZARD_FREEZE_SECONDS.getAsInt() : 2;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
                entity -> entity.distanceToSqr(player) <= radius * radius && TrimTargets.isEnemy(player, entity))) {
            if (TrimTargets.resistsControl(target) || !target.canFreeze()) {
                continue;
            }
            int full = target.getTicksRequiredToFreeze();
            int frozen = target.getTicksFrozen();
            boolean was = target.isFullyFrozen();
            // full in `seconds`, on top of the 2 a tick vanilla takes back; a little over, so it stays frozen
            target.setTicksFrozen(Math.min(full + 20, frozen + 2 + Mth.ceil(full / (seconds * 20.0))));
            if (!was && target.isFullyFrozen()) {
                ParticleBurst.of(ModParticles.TRIM_SNOW.get(), 20, 0.3, 0.6, 0.3, 0.06).at(target.getX(), target.getY(0.6), target.getZ()).send(level);
                LegendaryEffects.shockRing(level, target.position(), 1.4, ICE, 0);
                TrimVisuals.symbol(level, target, TrimSymbol.SNOWFLAKE, ICE, 0.24);
                level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.5F, 1.6F);
                TrainingDummy.annotate(target, Component.translatable("betterpvp.trim.blizzard.frozen").withStyle(ChatFormatting.AQUA));
            }
        }
    }

    /** Frost Walker: still water under the player turns to frosted ice, which melts by itself. */
    private static void freezeWater(ServerPlayer player) {
        int radius = ServerConfig.SPEC.isLoaded() ? ServerConfig.BLIZZARD_ICE_RADIUS.getAsInt() : 3;
        if (radius <= 0 || !player.onGround()) { // like Frost Walker: only walking, not swimming
            return;
        }
        ServerLevel level = player.level();
        BlockPos center = player.blockPosition().below();
        BlockState ice = Blocks.FROSTED_ICE.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, 0, -radius), center.offset(radius, 0, radius))) {
            if (pos.distToCenterSqr(player.getX(), pos.getY() + 0.5, player.getZ()) >= radius * radius) {
                continue;
            }
            BlockState here = level.getBlockState(pos);
            if (here.is(Blocks.WATER) && here.getValue(LiquidBlock.LEVEL) == 0 && level.getBlockState(pos.above()).isAir()
                    && ice.canSurvive(level, pos) && level.isUnobstructed(ice, pos, CollisionContext.empty())) {
                BlockPos at = pos.immutable();
                level.setBlockAndUpdate(at, ice);
                level.scheduleTick(at, Blocks.FROSTED_ICE, Mth.nextInt(player.getRandom(), 60, 120));
            }
        }
    }

    /** Snowflakes falling over the whole circle, from a little above the ground. */
    private static void snow(ServerLevel level, ServerPlayer player, double radius) {
        ParticleBurst flakes = ParticleBurst.of(ModParticles.TRIM_SNOW.get(), 1, 0.0, 0.0, 0.0, 0.03);
        int count = (int) Math.min(40, radius * radius * 0.5);
        for (int i = 0; i < count; i++) {
            double angle = player.getRandom().nextDouble() * Math.PI * 2.0;
            double distance = Math.sqrt(player.getRandom().nextDouble()) * radius;
            double x = player.getX() + Math.cos(angle) * distance;
            double z = player.getZ() + Math.sin(angle) * distance;
            double ground = Math.max(player.getY() - 3.0, level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z)));
            flakes.at(x, ground + 2.0 + player.getRandom().nextDouble() * 3.0, z);
        }
        flakes.send(level);
    }

    private static double radius() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.BLIZZARD_RADIUS.get() : 8.0;
    }
}
