package com.betterpvp.combat;

import com.betterpvp.BetterPvP;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.finisher.FinisherManager;
import com.betterpvp.item.BloodTridentItem;
import com.betterpvp.registry.ModEffects;
import com.betterpvp.registry.ModParticles;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

/**
 * Tridente de Sangue (v0.4.0): the combo "Sangria" and the thrown damage.
 *
 * <ul>
 * <li><b>Combo</b> ({@link ComboType#BLOOD_TRIDENT}, interruptible): 3 hits with the blood trident,
 * melee or thrown (a throw that pulls is one hit). Taking damage or a throw that hits nothing
 * resets it.</li>
 * <li><b>Perk</b> (one use, 15 s at most): the next hit steals {@code bloodTrident.stolenHearts}
 * max hearts from the target for {@code bloodTrident.stealTicks} (the attacker gains them, healed)
 * and makes it bleed.</li>
 * <li><b>No finisher.</b></li>
 * </ul>
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class BloodTrident {
    /** Never steals the target below this max health (1 heart). */
    private static final float MIN_MAX_HEALTH = 2.0F;

    public static boolean isBloodTrident(ItemStack stack) {
        return stack.getItem() instanceof BloodTridentItem;
    }

    // ------------------------------------------------------------------ thrown damage

    /** The thrown blood trident hits harder than the vanilla one (8, hard-coded in ThrownTrident). */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!event.getEntity().level().isClientSide() && event.getSource().getDirectEntity() instanceof BloodThrownTrident) {
            event.setAmount(event.getAmount() + ServerConfig.BLOOD_TRIDENT_THROWN_BONUS.get().floatValue());
        }
    }

    // ------------------------------------------------------------------ combo + perk

    @SubscribeEvent
    static void onDamageDealt(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || event.getHealthDamage() <= 0.0F) {
            return;
        }
        DamageSource source = event.getSource();
        if (!(source.getEntity() instanceof ServerPlayer attacker) || attacker == victim || FinisherManager.isInFinisher(attacker)) {
            return;
        }
        Entity direct = source.getDirectEntity();
        boolean melee = direct == attacker && isBloodTrident(attacker.getMainHandItem());
        if (!melee && !(direct instanceof BloodThrownTrident)) {
            return;
        }
        onHit(attacker, victim);
    }

    /** A blood trident hit (melee or thrown) that dealt damage: uses the perk, or counts for the combo. */
    public static void onHit(ServerPlayer attacker, LivingEntity victim) {
        // The perk is checked before counting: the hit that completes the combo doesn't use it up.
        if (Combos.isPerkActive(attacker, ComboType.BLOOD_TRIDENT)) {
            if (Combos.useCharge(attacker, ComboType.BLOOD_TRIDENT)) {
                drain(attacker, victim);
            }
        } else {
            Combos.hit(attacker, ComboType.BLOOD_TRIDENT, victim);
        }
    }

    /** A thrown blood trident that hits a block without having hit anyone: a missed throw. */
    @SubscribeEvent
    static void onImpact(ProjectileImpactEvent event) {
        if (event.getProjectile() instanceof BloodThrownTrident trident && !trident.level().isClientSide()
                && event.getRayTraceResult().getType() == HitResult.Type.BLOCK && !trident.landedHit()
                && trident.getOwner() instanceof ServerPlayer owner) {
            Combos.interrupt(owner, ComboType.BLOOD_TRIDENT);
        }
    }

    /**
     * The perk: {@code victim} loses max hearts for a while and {@code attacker} gains them (and
     * the health that comes with them), and the victim bleeds.
     */
    public static void drain(ServerPlayer attacker, LivingEntity victim) {
        int ticks = ServerConfig.BLOOD_TRIDENT_STEAL_TICKS.getAsInt();
        int hearts = stealableHearts(victim, ServerConfig.BLOOD_TRIDENT_STOLEN_HEARTS.getAsInt());
        if (hearts > 0) {
            victim.addEffect(new MobEffectInstance(ModEffects.HEARTS_STOLEN, ticks, hearts - 1), attacker);
            attacker.addEffect(new MobEffectInstance(ModEffects.HEARTS_GAINED, ticks, hearts - 1), attacker);
            attacker.heal((float) (hearts * StolenHeartsEffect.HEALTH_PER_LEVEL));
        }
        Bleeding.apply(victim, attacker);

        ServerLevel level = attacker.level();
        level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.2F, 0.7F);
        level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 0.8F, 0.6F);
        // A stream of blood from the target to the attacker.
        Vec3 from = victim.position().add(0.0, victim.getBbHeight() * 0.6, 0.0);
        Vec3 to = attacker.position().add(0.0, attacker.getBbHeight() * 0.6, 0.0);
        com.betterpvp.util.ParticleBurst stream = com.betterpvp.util.ParticleBurst.of(ModParticles.BLOOD.get(), 2, 0.05, 0.05, 0.05, 0.0);
        for (int i = 0; i <= 12; i++) {
            Vec3 p = from.lerp(to, i / 12.0);
            stream.at(p.x, p.y, p.z);
        }
        stream.send(level);
        TrainingDummy.annotate(victim, Component.translatable("betterpvp.blood_trident.drain", hearts).withStyle(ChatFormatting.DARK_RED));
        attacker.sendOverlayMessage(Component.translatable("betterpvp.blood_trident.drain", hearts).withStyle(ChatFormatting.DARK_RED));
    }

    /**
     * How many hearts can be taken from {@code victim}: up to {@code wanted}, never below 1 heart of
     * max health. Hearts it already lost to the perk don't count against it (a new drain replaces
     * the old one).
     */
    static int stealableHearts(LivingEntity victim, int wanted) {
        float max = victim.getMaxHealth();
        MobEffectInstance current = victim.getEffect(ModEffects.HEARTS_STOLEN);
        if (current != null) {
            max += (float) ((current.getAmplifier() + 1) * StolenHeartsEffect.HEALTH_PER_LEVEL);
        }
        int room = (int) Math.floor((max - MIN_MAX_HEALTH) / StolenHeartsEffect.HEALTH_PER_LEVEL);
        return Math.max(0, Math.min(wanted, room));
    }

    // ------------------------------------------------------------------ the stolen hearts only end with their time

    /** Milk, totems and the like don't give the hearts back: only the time does. */
    @SubscribeEvent
    static void onEffectRemoved(MobEffectEvent.Remove event) {
        Holder<MobEffect> effect = event.getEffect();
        MobEffectInstance instance = event.getEffectInstance();
        if ((effect.is(ModEffects.HEARTS_STOLEN) || effect.is(ModEffects.HEARTS_GAINED))
                && instance != null && !instance.endsWithin(0) && event.getEntity().isAlive() && !GrimReaper.isStealing()) {
            event.setCanceled(true);
        }
    }

    private BloodTrident() {}
}
