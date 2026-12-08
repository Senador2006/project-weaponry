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
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/**
 * Costela (Rib, tier III — the Nether fortress, the wither skeleton): "Toque Murcho". For
 * {@code rib.durationTicks}, every melee hit gives <b>Wither II for 4 s</b> (renewed, never added
 * up), and the player takes no fire damage and gets no Wither. Steady damage: it beats healing
 * by Regeneration (the Wither takes more than it heals).
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class RibAbility implements TrimAbility {
    @Override
    public int tier() {
        return 3;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.RIB;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.RIB_DURATION.getAsInt() : 300;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        player.removeEffect(MobEffects.WITHER);
        player.clearFire();
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITHER_SKELETON_AMBIENT, SoundSource.PLAYERS, 1.2F, 0.7F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.6F, 0.6F);
        ParticleBurst.of(ParticleTypes.SOUL_FIRE_FLAME, 20, 0.4, 0.6, 0.4, 0.03).at(player.getX(), player.getY() + 1.0, player.getZ()).send(level);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        if (player.isOnFire()) {
            player.clearFire();
        }
        if (age % 4 == 0) {
            ParticleBurst.of(ParticleTypes.SMOKE, 2, 0.3, 0.5, 0.3, 0.01).at(player.getX(), player.getY() + 1.0, player.getZ())
                    .send(player.level());
        }
    }

    /** Whether {@code entity} is a player running the Costela now. */
    public static boolean isActive(LivingEntity entity) {
        return entity instanceof ServerPlayer player && ServerTrims.isActive(player, TrimPatterns.RIB);
    }

    /** A melee hit of the player (its own attack, not an arrow or a spell). */
    private static boolean isMelee(DamageSource source, ServerPlayer player) {
        return source.is(DamageTypes.PLAYER_ATTACK) && source.isDirect() && source.getEntity() == player;
    }

    /** The wither touch on the victim; fire and Wither damage don't reach the player. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (isActive(victim) && (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypes.WITHER))) {
            event.setCanceled(true);
            return;
        }
        if (event.isCanceled() || !(source.getEntity() instanceof ServerPlayer player) || !isMelee(source, player) || !isActive(player)
                || !TrimTargets.isEnemy(player, victim)) {
            return;
        }
        int level = ServerConfig.SPEC.isLoaded() ? ServerConfig.RIB_WITHER_LEVEL.getAsInt() : 2;
        int ticks = ServerConfig.SPEC.isLoaded() ? ServerConfig.RIB_WITHER_TICKS.getAsInt() : 80;
        // renewed: the new one replaces a weaker or shorter one, never stacks on it
        victim.addEffect(new MobEffectInstance(MobEffects.WITHER, ticks, level - 1), player);
        ParticleBurst.of(ParticleTypes.SMOKE, 8, 0.2, 0.4, 0.2, 0.02).at(victim.getX(), victim.getY(0.6), victim.getZ())
                .send(player.level());
        TrainingDummy.annotate(victim, Component.translatable("betterpvp.trim.rib.hit",
                Component.translatable("enchantment.level." + level)).withStyle(ChatFormatting.DARK_GRAY));
    }

    /** No Wither (a wither skeleton's hit, a Wither rose, the boss) while it runs. */
    @SubscribeEvent
    static void onEffectApplicable(MobEffectEvent.Applicable event) {
        if (event.getEffectInstance().is(MobEffects.WITHER) && isActive(event.getEntity())) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }
}
