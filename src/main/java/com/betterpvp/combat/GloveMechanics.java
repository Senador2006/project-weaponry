package com.betterpvp.combat;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.finisher.FinisherManager;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModEnchantments;
import com.betterpvp.registry.ModSounds;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Server rules of the glove (v0.3.0, Etapa F).
 *
 * <ul>
 * <li><b>Short i-frames:</b> a punch leaves {@code weapons.glove.iframeTicks} (5) ticks of
 * immunity instead of 10, so 3 punches a second keep their damage (like the dagger's rule).</li>
 * <li><b>Boxing (I-III):</b> +0.5 damage per level on every punch (jabs and the Soco Pesado).</li>
 * </ul>
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class GloveMechanics {
    /** {@code invulnerableTime} above this blocks damage (LivingEntity#hurtServer). */
    private static final int IFRAME_THRESHOLD = 10;
    public static final float BOXING_PER_LEVEL = 0.5F;

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (!WeaponRules.isEnabled() || !isPunch(source) || !(source.getEntity() instanceof Player attacker)
                || FinisherManager.isInFinisher(attacker)) {
            return;
        }
        event.getContainer().setPostAttackInvulnerabilityTicks(IFRAME_THRESHOLD + ServerConfig.GLOVE_IFRAME_TICKS.getAsInt());
        int boxing = ModEnchantments.level(attacker.level(), ModEnchantments.BOXING, attacker.getMainHandItem());
        if (boxing > 0) {
            event.setAmount(event.getAmount() + BOXING_PER_LEVEL * boxing);
        }
    }

    /** A light thud on every jab that lands (the Soco Pesado has its own sound). */
    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide() || event.getHealthDamage() <= 0.0F || !isPunch(event.getSource())
                || !(event.getSource().getEntity() instanceof ServerPlayer player)
                || player.getData(ModAttachments.COMBAT).heavyPunching || player.getData(ModAttachments.COMBAT).barraging) {
            return;
        }
        target.level().playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.GLOVE_JAB.get(), SoundSource.PLAYERS,
                0.7F, 0.9F + target.getRandom().nextFloat() * 0.2F);
    }

    /** A melee hit by a player with a glove in the main hand. */
    public static boolean isPunch(DamageSource source) {
        return source.is(DamageTypes.PLAYER_ATTACK) && source.isDirect()
                && source.getEntity() instanceof Player attacker && WeaponRules.isGlove(attacker.getMainHandItem());
    }

    /** Knockback multiplier while a glove hit of the Barragem perk is being dealt (1 = untouched). */
    private static float knockbackScale = 1.0F;

    /** Runs {@code hit} with every knockback it causes scaled by {@code scale} (server thread only). */
    public static void withKnockbackScale(float scale, Runnable hit) {
        float previous = knockbackScale;
        knockbackScale = scale;
        try {
            hit.run();
        } finally {
            knockbackScale = previous;
        }
    }

    @SubscribeEvent
    static void onKnockBack(net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent event) {
        if (knockbackScale != 1.0F && !event.getEntity().level().isClientSide()) {
            event.setStrength(event.getStrength() * knockbackScale);
        }
    }

    private GloveMechanics() {}
}
