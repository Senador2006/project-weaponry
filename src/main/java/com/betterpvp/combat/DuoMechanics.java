package com.betterpvp.combat;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModSounds;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;

/**
 * Duplas de empunhadura (docs/atualizacoes/v0.2.0, Etapa E): a weapon in each hand.
 *
 * <ul>
 * <li><b>Guardião</b> (sword + shield): a stab or a normal attack right after blocking a melee
 * hit is a counter-attack (crit; the stab starts no cooldown, the normal attack hits at full
 * charge) and counts for its combo. Perk: blocked melee
 * hits deal part of their damage back to the attacker.</li>
 * <li><b>Muralha</b> (axe + shield): charging the heavy attack behind the shield, the player
 * takes no knockback ("postura firme", in WeaponRules); heavy attacks charged that way count for
 * its combo. Perk: releasing such a heavy attack is a shield charge forward that pushes and
 * disables the shields of whoever is in the way.</li>
 * <li><b>Main-gauche</b> (sword + dagger, v0.3.0): the off-hand dagger charges the stealth, and
 * hits in the back (swing or stab) get its Backstabbing. A full-strength sword hit exposes the
 * target; a stab on it right after is a Finta: it counts as in the back (Backstabbing, goes around
 * the shield) and counts for the combo. Perk (Passo das Sombras): every Finta makes the player
 * vanish (Stealth.vanish).</li>
 * <li><b>Brigão</b> (glove + shield, v0.3.0): blocking a melee hit clears the Soco Pesado's
 * cooldown, and a Soco Pesado that lands within {@code brawler.counterWindowTicks} of the block counts
 * for its combo (HeavyPunch). Perk: the Soco Pesado goes through a raised shield and disables it
 * for {@code brawler.shieldDisableTicks}. With the shield, only the right fist punches.</li>
 * <li><b>Gêmeas</b> (dagger + dagger, v0.3.0): the hands alternate like Dual Wielding (ClientCombat)
 * and the stealth charges faster (Stealth). Hits in the back count for its combo (ComboEvents).
 * Perk: hits in the back apply Sangramento.</li>
 * </ul>
 * The stab and the heavy attack themselves are in ServerCombat.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class DuoMechanics {
    /** Vanilla shield disable time (axe hit: 5 s). */
    private static final int SHIELD_DISABLE_TICKS = 100;
    /** Any value above the weapon's cooldown means a full-strength swing. */
    private static final int FULL_ATTACK_STRENGTH = 1000;

    // ------------------------------------------------------------------ Guardião

    /** A melee hit blocked with a shield: remember it for the counter, reflect it with the perk. */
    @SubscribeEvent
    static void onShieldBlock(LivingShieldBlockEvent event) {
        if (!event.getBlocked() || !(event.getEntity() instanceof ServerPlayer blocker)
                || !(event.getDamageSource().getDirectEntity() instanceof LivingEntity attacker)
                || event.getDamageSource().getEntity() != attacker || attacker == blocker) {
            return; // projectiles and explosions don't count
        }
        onBlocked(blocker, attacker, event.getOriginalBlockedDamage());
    }

    public static void onBlocked(ServerPlayer blocker, LivingEntity attacker, float blockedDamage) {
        blocker.getData(ModAttachments.COMBAT).lastBlockTick = blocker.level().getGameTime();
        if (WeaponRules.isBrawler(blocker)) {
            // Brigão: blocking readies the next Soco Pesado (its cooldown is cleared).
            CombatState state = blocker.getData(ModAttachments.COMBAT);
            state.heavyPunchReadyAt = 0L;
            ItemStack glove = blocker.getMainHandItem();
            blocker.getCooldowns().removeCooldown(blocker.getCooldowns().getCooldownGroup(glove));
        }
        if (WeaponRules.isGuardian(blocker) && Combos.isPerkActive(blocker, ComboType.GUARDIAN)) {
            float reflected = (float) (blockedDamage * ServerConfig.GUARDIAN_REFLECT.get());
            if (reflected > 0.0F) {
                attacker.invulnerableTime = 0;
                attacker.hurtServer(blocker.level(), blocker.damageSources().thorns(blocker), reflected);
                blocker.level().sendParticles(ParticleTypes.ENCHANTED_HIT, attacker.getX(), attacker.getY(0.6), attacker.getZ(),
                        10, 0.3, 0.3, 0.3, 0.1);
            }
        }
    }

    /** Whether an attack (stab or normal) right now is a Guardião counter-attack. */
    public static boolean isCounter(Player player, long now) {
        return WeaponRules.isGuardian(player)
                && now - player.getData(ModAttachments.COMBAT).lastBlockTick <= ServerConfig.GUARDIAN_COUNTER_WINDOW.getAsInt();
    }

    /**
     * Guardião with a normal attack (left click): right after blocking, the swing is a
     * counter-attack too. It hits at full charge ("no cooldown") and as a crit; it counts when it
     * lands (onCounterDamage).
     */
    @SubscribeEvent
    static void onAttack(AttackEntityEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)
                || !(event.getTarget() instanceof LivingEntity target)) {
            return;
        }
        long now = player.level().getGameTime();
        if (!isCounter(player, now)) {
            return;
        }
        CombatState state = player.getData(ModAttachments.COMBAT);
        state.counterTarget = target.getId();
        state.counterTick = now;
        player.attackStrengthTicker = Math.max(player.attackStrengthTicker, FULL_ATTACK_STRENGTH);
    }

    private static boolean isPendingCounter(Player player, net.minecraft.world.entity.Entity target) {
        CombatState state = player.getData(ModAttachments.COMBAT);
        return target != null && state.counterTarget == target.getId() && state.counterTick == player.level().getGameTime();
    }

    @SubscribeEvent
    static void onCriticalHit(CriticalHitEvent event) {
        if (!event.getEntity().level().isClientSide() && isPendingCounter(event.getEntity(), event.getTarget())) {
            event.setCriticalHit(true);
            event.setDamageMultiplier(Math.max(ServerConfig.GUARDIAN_COUNTER_MULTIPLIER.get().floatValue(), event.getDamageMultiplier()));
        }
    }

    @SubscribeEvent
    static void onCounterDamage(LivingDamageEvent.Post event) {
        if (event.getHealthDamage() <= 0.0F || !(event.getSource().getEntity() instanceof ServerPlayer player)
                || event.getSource().getDirectEntity() != player || !isPendingCounter(player, event.getEntity())) {
            return;
        }
        player.getData(ModAttachments.COMBAT).counterTarget = -1;
        onCounterHit(player, event.getEntity());
    }

    /** A counter-attack landed: it counts for Guardião and uses up the block. */
    public static void onCounterHit(ServerPlayer player, LivingEntity target) {
        player.getData(ModAttachments.COMBAT).lastBlockTick = Long.MIN_VALUE / 2;
        Combos.hit(player, ComboType.GUARDIAN, target);
        ServerLevel level = player.level();
        level.sendParticles(ParticleTypes.ENCHANTED_HIT, target.getX(), target.getY(0.6), target.getZ(), 14, 0.3, 0.3, 0.3, 0.2);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.GUARDIAN_COUNTER.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        TrainingDummy.annotate(target, net.minecraft.network.chat.Component.translatable("betterpvp.duo.counter")
                .withColor(ComboType.GUARDIAN.color & 0xFFFFFF));
    }

    // ------------------------------------------------------------------ Muralha

    /**
     * Which combo a landed heavy attack counts for: Muralha if it was charged behind the shield,
     * nothing if Muralha is set up but it wasn't (the dupla replaces the axe combo), else the axe.
     */
    public static @Nullable ComboType heavyCombo(Player player, boolean chargedBlocking) {
        if (WeaponRules.isBulwark(player)) {
            return chargedBlocking ? ComboType.BULWARK : null;
        }
        return ComboType.AXE;
    }

    /**
     * Muralha perk: a shield charge. The player lunges forward; everyone in front is pushed away
     * and, if blocking, has the shield disabled.
     */
    public static void shieldCharge(ServerPlayer player) {
        ServerLevel level = player.level();
        Vec3 look = player.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z);
        if (flat.lengthSqr() < 1.0E-4) {
            return;
        }
        flat = flat.normalize();
        double speed = ServerConfig.BULWARK_CHARGE_SPEED.get();
        player.setDeltaMovement(flat.x * speed, Math.max(0.1, player.getDeltaMovement().y), flat.z * speed);
        player.hurtMarked = true;

        double reach = ServerConfig.BULWARK_CHARGE_REACH.get();
        AABB path = player.getBoundingBox().expandTowards(flat.scale(reach)).inflate(0.6, 0.2, 0.6);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, path, e -> e != player && e.isAlive() && !e.isSpectator())) {
            disableShield(target);
            target.knockback(1.2, -flat.x, -flat.z, player.damageSources().playerAttack(player), 0.0F);
            target.hurtMarked = true;
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.BULWARK_CHARGE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(0.3), player.getZ(), 10, 0.3, 0.1, 0.3, 0.05);
    }

    // ------------------------------------------------------------------ Main-gauche

    /** Minimum charge of the sword swing that opens a Finta. */
    public static final float FEINT_MIN_CHARGE = 0.9F;

    /** A full-strength sword swing with Main-gauche set up: if it lands, it exposes the target (onMainGaucheLanded). */
    @SubscribeEvent
    static void onMainGaucheSwing(AttackEntityEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)
                || !(event.getTarget() instanceof LivingEntity target) || !WeaponRules.isMainGauche(player)
                || player.getAttackStrengthScale(0.5F) < FEINT_MIN_CHARGE) {
            return;
        }
        CombatState state = player.getData(ModAttachments.COMBAT);
        state.feintSwingTarget = target.getId();
        state.feintSwingTick = player.level().getGameTime();
    }

    /** Finta: a Main-gauche stab on the target its sword just exposed. It counts as a hit in the back. */
    public static boolean isFeint(Player player, LivingEntity target) {
        CombatState state = player.getData(ModAttachments.COMBAT);
        return state.stabbing && WeaponRules.isMainGauche(player)
                && state.exposedTarget == target.getId() && player.level().getGameTime() <= state.exposedUntil;
    }

    /** Main-gauche melee hit by this player (a sword swing or a stab), not a projectile or a thorn. */
    private static @Nullable ServerPlayer mainGaucheAttacker(DamageSource source) {
        return source.getEntity() instanceof ServerPlayer player && source.getDirectEntity() == player
                && source.is(DamageTypes.PLAYER_ATTACK) && WeaponRules.isMainGauche(player) ? player : null;
    }

    /**
     * Main-gauche hits that count as in the back get the off-hand dagger's Backstabbing: real hits
     * in the back (swing or stab) and every Finta.
     */
    @SubscribeEvent
    static void onMainGaucheHit(LivingIncomingDamageEvent event) {
        ServerPlayer player = mainGaucheAttacker(event.getSource());
        if (player == null) {
            return;
        }
        LivingEntity target = event.getEntity();
        boolean feint = isFeint(player, target);
        if (!feint && !Backstab.isBehind(target, player)) {
            return;
        }
        float multiplier = DaggerMechanics.backstabMultiplier(player.level(), player.getOffhandItem());
        event.setAmount(event.getAmount() * multiplier);
        int color = ComboType.MAIN_GAUCHE.color & 0xFFFFFF;
        Component label = multiplier > 1.0F
                ? Component.translatable("betterpvp.dagger.backstab.bonus", Math.round((multiplier - 1.0F) * 100.0F))
                : Component.translatable("betterpvp.dagger.backstab");
        TrainingDummy.annotate(target, feint
                ? Component.translatable("betterpvp.duo.feint").append(" ").append(label).withColor(color)
                : label.copy().withColor(color));
    }

    /** A Finta goes around the shield: the sword opened the guard. Before Guardião's block. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onFeintBlocked(LivingShieldBlockEvent event) {
        ServerPlayer player = mainGaucheAttacker(event.getDamageSource());
        if (event.getBlocked() && player != null && isFeint(player, event.getEntity())) {
            event.setBlocked(false);
        }
    }

    /** The full-strength swing landed (exposes the target), or the Finta landed (counts, and the perk vanishes). */
    @SubscribeEvent
    static void onMainGaucheLanded(LivingDamageEvent.Post event) {
        ServerPlayer player = mainGaucheAttacker(event.getSource());
        if (player == null || event.getHealthDamage() <= 0.0F) {
            return;
        }
        LivingEntity target = event.getEntity();
        CombatState state = player.getData(ModAttachments.COMBAT);
        ServerLevel level = player.level();
        long now = level.getGameTime();
        if (isFeint(player, target)) {
            state.exposedTarget = -1;
            onFeint(player, target);
        } else if (!state.stabbing && state.feintSwingTarget == target.getId() && state.feintSwingTick == now) {
            state.feintSwingTarget = -1;
            state.exposedTarget = target.getId();
            state.exposedUntil = now + ServerConfig.MAIN_GAUCHE_FEINT_WINDOW.getAsInt();
            level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 8, 0.3, 0.3, 0.3, 0.1);
            TrainingDummy.annotate(target, Component.translatable("betterpvp.duo.exposed")
                    .withColor(ComboType.MAIN_GAUCHE.color & 0xFFFFFF));
        }
    }

    private static void onFeint(ServerPlayer player, LivingEntity target) {
        ServerLevel level = player.level();
        level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.DAGGER_BACKSTAB.get(), SoundSource.PLAYERS, 1.0F, 1.2F);
        level.sendParticles(ParticleTypes.ENCHANTED_HIT, target.getX(), target.getY(0.6), target.getZ(), 12, 0.3, 0.3, 0.3, 0.2);
        Combos.hit(player, ComboType.MAIN_GAUCHE, target);
        // Passo das Sombras: the Finta that completes the combo already vanishes.
        if (Combos.isPerkActive(player, ComboType.MAIN_GAUCHE)) {
            Stealth.vanish(player, ServerConfig.MAIN_GAUCHE_VANISH_TICKS.getAsInt());
        }
    }

    // ------------------------------------------------------------------ Gêmeas

    /** Gêmeas perk: dagger hits in the back that land make the target bleed. */
    @SubscribeEvent
    static void onTwinsHit(LivingDamageEvent.Post event) {
        DamageSource source = event.getSource();
        LivingEntity target = event.getEntity();
        if (event.getHealthDamage() <= 0.0F || !DaggerMechanics.isDaggerMelee(source)
                || !(source.getEntity() instanceof ServerPlayer player) || !WeaponRules.isTwins(player)
                || !Combos.isPerkActive(player, ComboType.TWINS) || !Backstab.isBehind(target, player)) {
            return;
        }
        Bleeding.apply(target, player);
    }

    /** Lowers {@code target}'s shield for the vanilla disable time. */
    public static void disableShield(LivingEntity target) {
        ItemStack used = target.getUseItem();
        boolean blocking = used.has(DataComponents.BLOCKS_ATTACKS);
        if (target instanceof TrainingDummy dummy) {
            if (blocking) {
                dummy.stopUsingItem();
                dummy.extendShieldDisable(SHIELD_DISABLE_TICKS);
            }
            return;
        }
        if (!blocking) {
            return;
        }
        target.stopUsingItem();
        if (target instanceof Player player) {
            player.getCooldowns().addCooldown(used, SHIELD_DISABLE_TICKS);
        }
        target.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SHIELD_BREAK.value(),
                SoundSource.PLAYERS, 0.8F, 0.8F + target.level().getRandom().nextFloat() * 0.4F);
    }

    private DuoMechanics() {}
}
