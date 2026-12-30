package com.betterpvp.trim;

import java.util.List;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/**
 * Um Contra Cem (v1.3.2; Fluxo de ametista nas 4): the more enemies around (players and hostile
 * mobs within the radius), the stronger: a level of Resistance and of Strength for every
 * {@code enemiesPerLevel} of them (1 since v1.3.3), up to {@code maxLevel}.
 * Counted twice a second; the effects last a little longer than that, so they follow the crowd.
 */
public final class OneVsHundredAbility implements TrimAbility {
    public static final String NAME = "one_vs_hundred";
    public static final String ID = BetterPvP.MODID + ":" + NAME;
    private static final int COLOR = 0x9B4DFF;
    private static final int COUNT_EVERY = 10;

    @Override
    public int tier() {
        return 5;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_ROAR;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.SWORDS;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.ONE_VS_HUNDRED;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.ONE_VS_HUNDRED_DURATION.getAsInt() : 240;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RAID_HORN.value(), SoundSource.PLAYERS, 0.6F, 1.4F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.0F, 0.8F);
        TrimVisuals.fireRing(level, player.position(), 0.8, 24, COLOR, 0.28);
        LegendaryEffects.shockRing(level, player.position(), 4.5, COLOR, 0);
        LegendaryEffects.shockRing(level, player.position(), 2.8, 0xD9B8FF, 4);
        update(player, -1);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        if (age % COUNT_EVERY == 0) {
            update(player, age);
        }
    }

    /** Counts the crowd and gives the levels it is worth; returns the level. */
    public static int update(ServerPlayer player, int age) {
        List<LivingEntity> crowd = crowd(player);
        int level = level(crowd.size());
        if (level > 0) {
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, COUNT_EVERY + 10, level - 1, true, true, true));
            player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, COUNT_EVERY + 10, level - 1, true, true, true));
            TrimVisuals.flames(player.level(), player.position().add(0.0, 0.5, 0.0), 4 * level, 0.45, 0.45, COLOR, 0.13 + level * 0.03);
            for (LivingEntity enemy : crowd.subList(0, Math.min(crowd.size(), 6))) { // each one of them feeds it
                TrimVisuals.ray(player.level(), TrimVisuals.middle(enemy), player.position().add(0.0, 0.9, 0.0), COLOR, 0.05, 9);
            }
        }
        if (age < 0 || age % 40 == 0) {
            player.sendOverlayMessage(Component.translatable("betterpvp.trim.one_vs_hundred.level", level).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        return level;
    }

    /** Enemy players and hostile mobs (and training dummies, to test with) inside the radius. */
    public static int enemies(ServerPlayer player) {
        return crowd(player).size();
    }

    private static List<LivingEntity> crowd(ServerPlayer player) {
        double radius = ServerConfig.SPEC.isLoaded() ? ServerConfig.ONE_VS_HUNDRED_RADIUS.get() : 8.0;
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
                entity -> entity.distanceToSqr(player) <= radius * radius && counts(player, entity));
    }

    private static boolean counts(ServerPlayer player, Entity entity) {
        return TrimTargets.isEnemy(player, entity) && (entity instanceof Player || entity instanceof Enemy || entity instanceof TrainingDummy);
    }

    public static int level(int enemies) {
        int per = ServerConfig.SPEC.isLoaded() ? ServerConfig.ONE_VS_HUNDRED_ENEMIES_PER_LEVEL.getAsInt() : 1;
        int max = ServerConfig.SPEC.isLoaded() ? ServerConfig.ONE_VS_HUNDRED_MAX_LEVEL.getAsInt() : 3;
        return Math.min(max, enemies / per);
    }
}
