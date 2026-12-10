package com.betterpvp.trim;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Inferno (combination, v1.3.1 — Costela de redstone no capacete e no peitoral, Costela de ouro na
 * calça, Silêncio de ouro nas botas): for {@code inferno.durationTicks} the player has
 * <b>Resistance II</b> and <b>Strength II</b>, and <b>every hit sets the enemy on fire</b>: melee,
 * arrows, crossbow bolts, tridents (anything whose damage comes from the player). Its projectiles
 * leave burning.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class InfernoAbility implements TrimAbility {
    public static final String NAME = "inferno";
    public static final String ID = BetterPvP.MODID + ":" + NAME;

    @Override
    public int tier() {
        return 5;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.INFERNO;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.INFERNO_DURATION.getAsInt() : 400;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        TrimEffects.give(player, MobEffects.RESISTANCE, resistanceLevel(), durationTicks());
        TrimEffects.give(player, MobEffects.STRENGTH, strengthLevel(), durationTicks());
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0F, 0.7F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.8F, 0.8F);
        ParticleBurst.of(ParticleTypes.FLAME, 40, 0.8, 0.8, 0.8, 0.08).at(player.getX(), player.getY() + 1.0, player.getZ()).send(level);
        ParticleBurst.of(ParticleTypes.LAVA, 8, 0.5, 0.3, 0.5, 0.0).at(player.getX(), player.getY() + 0.5, player.getZ()).send(level);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        if (age % 3 == 0) {
            ParticleBurst.of(ParticleTypes.FLAME, 2, 0.3, 0.1, 0.3, 0.01).at(player.getX(), player.getY() + 0.1, player.getZ())
                    .send(player.level());
        }
        if (age % 8 == 0) {
            ParticleBurst.of(ParticleTypes.SMALL_FLAME, 2, 0.35, 0.5, 0.35, 0.01).at(player.getX(), player.getY() + 1.0, player.getZ())
                    .send(player.level());
        }
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        long left = state.activeEnd - player.level().getGameTime();
        TrimEffects.takeBack(player, MobEffects.RESISTANCE, resistanceLevel(), left);
        TrimEffects.takeBack(player, MobEffects.STRENGTH, strengthLevel(), left);
    }

    /** Whether {@code entity} is a player running the Inferno now. */
    public static boolean active(Entity entity) {
        return entity instanceof ServerPlayer player && ServerTrims.isActive(player, ID);
    }

    /** Every hit of the player (melee, arrow, bolt, trident...) sets the enemy on fire. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || !active(player) || !TrimTargets.isEnemy(player, target)) {
            return;
        }
        int seconds = ServerConfig.SPEC.isLoaded() ? ServerConfig.INFERNO_FIRE_SECONDS.getAsInt() : 5;
        target.igniteForSeconds(seconds);
        ParticleBurst.of(ParticleTypes.FLAME, 10, 0.3, 0.5, 0.3, 0.04).at(target.getX(), target.getY(0.5), target.getZ())
                .send(player.level());
        TrainingDummy.annotate(target, Component.translatable("betterpvp.trim.inferno.hit", seconds).withStyle(ChatFormatting.GOLD));
    }

    /** Its projectiles leave burning (an arrow on fire also sets on fire what it hits, like Flame). */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() && event.getEntity() instanceof Projectile projectile && active(projectile.getOwner())) {
            projectile.igniteForSeconds(100.0F);
        }
    }

    private static int resistanceLevel() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.INFERNO_RESISTANCE_LEVEL.getAsInt() : 2;
    }

    private static int strengthLevel() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.INFERNO_STRENGTH_LEVEL.getAsInt() : 2;
    }
}
