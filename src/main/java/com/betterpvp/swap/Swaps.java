package com.betterpvp.swap;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponRules;
import com.betterpvp.combo.ComboEvents;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.SwapConfig;
import com.betterpvp.config.SwapConfig.VanillaSwap;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.registry.ModAttachments;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Quick Swap (docs/atualizacoes/v0.2.0, Etapas B/D): the mod's own version of vanilla's
 * "attribute swapping".
 *
 * <ol>
 * <li><b>Opening:</b> weapon A does its pair's opening action ({@link #open}).</li>
 * <li><b>Window:</b> within the pair's window, the player switches to weapon B (any slot, scroll
 * or the F key) and hits.</li>
 * <li><b>Carried charge:</b> that hit uses A's attack charge (vanilla resets it on the switch).</li>
 * <li><b>Effect:</b> if the pair is off its Reload Time (and no other swap effect happened in the
 * last minTicksBetweenEffects), the hit ignores the opening's i-frames, adds comboBonus to B's
 * combo, triggers the pair's effect ({@link SwapEffects}) and a sound + particles everyone can
 * see. During the Reload Time only the carried charge is left.</li>
 * </ol>
 *
 * Where each pair opens: Ruptura and Quebra-Guarda here (melee hits, shield block); Meteoro in
 * SpearMechanics (lunge) and here (a spear charge that lands); Alcance here (a spear jab that
 * lands); Abordagem in ServerMovement (grapple arrival); Ceifa in Uppercut. The old Arpão
 * (trident → sword) is now the Gladiador dupla, and Âncora (mace → spear) was removed in 0.3.0.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class Swaps {
    /** Alcance: the extra reach while its window is open. */
    static final Identifier REACH_MODIFIER = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "swap_reach");

    public static SwapData data(Player player) {
        return player.getData(ModAttachments.SWAPS);
    }

    public static Component name(SwapPair pair) {
        return Component.translatable("betterpvp.swap." + pair.configName).withColor(pair.color & 0xFFFFFF);
    }

    // ------------------------------------------------------------------ opening

    /** Opens {@code pair}'s window now. {@code charge}: weapon A's attack charge, carried to B. */
    public static void open(ServerPlayer player, SwapPair pair, float charge, @Nullable Entity target) {
        open(player, pair, charge, target, 0.0F);
    }

    /** As {@link #open(ServerPlayer, SwapPair, float, Entity)}, with a number for the effect (Meteoro: blocks of fall). */
    public static void open(ServerPlayer player, SwapPair pair, float charge, @Nullable Entity target, float power) {
        if (!SwapConfig.enabled(pair) || WeaponRules.isSpecialWeapon(player.getMainHandItem())) { // v0.4.0: no swaps
            return;
        }
        SwapData data = data(player);
        int i = pair.ordinal();
        long now = player.level().getGameTime();
        data.openTick[i] = now;
        data.openCharge[i] = charge;
        data.openTarget[i] = target == null ? -1 : target.getId();
        data.openPower[i] = power;
        if (pair == SwapPair.REACH) {
            setReachBonus(player, !data.isReloading(pair, now) ? SwapConfig.reachBonus() : 0.0);
        }
        player.syncData(ModAttachments.SWAPS);
        if (target != null) {
            TrainingDummy.annotate(target, Component.translatable("betterpvp.swap.opens", name(pair)));
        }
    }

    /** Openings that come from a melee attack with weapon A. */
    private static void openOnAttack(ServerPlayer player, ItemStack held, LivingEntity target, float charge) {
        if (SwapPair.RUPTURE.opener.test(held) && charge >= SwapConfig.ruptureMinCharge()) {
            open(player, SwapPair.RUPTURE, charge, target);
        }
        if (SwapPair.GUARD_BREAK.opener.test(held) && player.getData(ModAttachments.COMBAT).pendingDamageMultiplier != 1.0F) {
            open(player, SwapPair.GUARD_BREAK, 1.0F, target); // a heavy attack that lands
        }
    }

    /** Quebra-Guarda also opens when an axe hit lands on a raised shield (vanilla disables it). */
    @SubscribeEvent
    static void onShieldBlock(LivingShieldBlockEvent event) {
        if (!event.getBlocked() || event.getEntity().level().isClientSide()
                || !(event.getDamageSource().getEntity() instanceof ServerPlayer attacker)
                || event.getDamageSource().getDirectEntity() != attacker || !WeaponRules.isAxe(attacker.getMainHandItem())) {
            return;
        }
        SwapData data = data(attacker);
        float charge = data.lastAttackTick == attacker.level().getGameTime() ? data.lastAttackCharge : 1.0F;
        open(attacker, SwapPair.GUARD_BREAK, charge, event.getEntity());
    }

    /** The pair whose window is open for a hit with {@code held} now (the most recent one), or null. */
    public static @Nullable SwapPair openWindowFor(Player player, ItemStack held, long now) {
        if (!SwapConfig.enabled() || WeaponRules.isSpecialWeapon(held)) {
            return null;
        }
        SwapData data = data(player);
        SwapPair best = null;
        long bestTick = -1L;
        for (SwapPair pair : SwapPair.VALUES) {
            // B must be a different weapon from A: the player actually swapped.
            if (SwapConfig.enabled(pair) && pair.closer.test(held) && !pair.opener.test(held)
                    && data.isOpen(pair, now, SwapConfig.window(pair)) && data.openTick[pair.ordinal()] > bestTick) {
                best = pair;
                bestTick = data.openTick[pair.ordinal()];
            }
        }
        return best;
    }

    /** Makes the next attack use {@code charge} (0-1) with the weapon now in hand. */
    public static void setCharge(Player player, float charge) {
        player.attackStrengthTicker = (int) Math.ceil(charge * player.getCurrentItemAttackStrengthDelay());
    }

    /** Alcance: the player's entity reach while the window is open (0 removes it). */
    static void setReachBonus(Player player, double bonus) {
        AttributeInstance reach = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        if (reach == null) {
            return;
        }
        reach.removeModifier(REACH_MODIFIER);
        if (bonus > 0.0) {
            reach.addTransientModifier(new AttributeModifier(REACH_MODIFIER, bonus, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    // ------------------------------------------------------------------ the swap hit

    /**
     * Before the attack is resolved: a hit with B inside an open window carries A's charge (and
     * maybe triggers the effect); any other same-tick swap is handled per the config.
     */
    @SubscribeEvent
    static void onAttack(AttackEntityEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)
                || !(event.getTarget() instanceof LivingEntity target) || !SwapConfig.enabled()) {
            return;
        }
        long now = player.level().getGameTime();
        SwapData data = data(player);
        ItemStack held = player.getMainHandItem();
        VanillaSwap mode = SwapConfig.vanillaSwap();
        boolean swappedThisTick = !ItemStack.isSameItem(data.lastTickMainHand, held);

        SwapPair pair = openWindowFor(player, held, now);
        if (pair != null) {
            swapHit(player, data, pair, target, now, mode);
        } else if (swappedThisTick && mode != VanillaSwap.VANILLA) {
            // Vanilla's 1-tick attribute swap outside the pairs: the new weapon starts from zero.
            player.attackStrengthTicker = 0;
            TrainingDummy.annotate(target, Component.translatable("betterpvp.swap.vanilla_blocked").withStyle(ChatFormatting.DARK_GRAY));
        }
        float charge = player.getAttackStrengthScale(0.5F);
        data.lastAttackCharge = charge;
        data.lastAttackTick = now;
        openOnAttack(player, held, target, charge);
    }

    /**
     * Spear hits (jabs and charges) don't go through the attack event: a jab that lands opens
     * Alcance, and a charge that lands opens Meteoro (worth {@code meteor.chargeFallBlocks} of fall).
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onSpearHit(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || !(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || event.getSource().getDirectEntity() != attacker || !SwapConfig.enabled()) {
            return;
        }
        ItemStack held = attacker.getMainHandItem();
        if (!WeaponRules.isSpear(held)) {
            return;
        }
        if (attacker.isUsingItem()) {
            open(attacker, SwapPair.METEOR, 1.0F, victim, (float) SwapConfig.meteorChargeFall());
        } else {
            open(attacker, SwapPair.REACH, 1.0F, victim);
        }
    }

    private static void swapHit(ServerPlayer player, SwapData data, SwapPair pair, LivingEntity target, long now, VanillaSwap mode) {
        int i = pair.ordinal();
        float charge = data.openCharge[i];
        long tickInWindow = now - data.openTick[i];
        int openTarget = data.openTarget[i];
        data.openTick[i] = -1L; // one hit per opening

        if (mode != VanillaSwap.BLOCK) {
            setCharge(player, charge);
        }
        boolean effect = !data.isReloading(pair, now) && now - data.lastEffect >= SwapConfig.minTicksBetweenEffects();
        data.pendingPair = pair;
        data.pendingTarget = target.getId();
        data.pendingTick = now;
        data.pendingEffect = effect;
        data.pendingElapsed = (int) tickInWindow;
        data.pendingPower = data.openPower[i];

        MutableComponent note = Component.translatable("betterpvp.swap.hit", name(pair), tickInWindow, SwapConfig.window(pair));
        if (effect) {
            data.lastEffect = now;
            int reload = SwapConfig.reload(pair);
            data.reloadEnd[i] = now + reload;
            data.reloadTotal[i] = reload;
            if (SwapConfig.bypassOpeningIframes() && target.getId() == openTarget) {
                target.invulnerableTime = 0;
            }
            signal(player, target, pair);
            SwapEffects.beforeHit(pair, player, target, data);
        } else {
            note.append(" ").append(Component.translatable("betterpvp.swap.reloading").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (pair == SwapPair.REACH) {
            setReachBonus(player, 0.0); // the hit already passed the reach check
        }
        if (mode != VanillaSwap.BLOCK) {
            note.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.translatable("betterpvp.swap.carried", Math.round(charge * 100.0F)).withStyle(ChatFormatting.AQUA));
        }
        TrainingDummy.annotate(target, note);
        player.syncData(ModAttachments.SWAPS);
    }

    /** The cue the other player reacts to (a parry fits in the reaction time): sound + colored sparks. */
    private static void signal(ServerPlayer player, LivingEntity target, SwapPair pair) {
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), pair.sound.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        DustParticleOptions dust = new DustParticleOptions(pair.color & 0xFFFFFF, 1.4F);
        level.sendParticles(dust, target.getX(), target.getY(0.6), target.getZ(), 16, 0.35, 0.45, 0.35, 0.0);
        level.sendParticles(dust, player.getX(), player.getY(0.6), player.getZ(), 8, 0.3, 0.3, 0.3, 0.0);
    }

    /** True while {@code attacker}'s hit on {@code victim} this tick is a swap hit with its effect. */
    static boolean isEffectHit(Player attacker, Entity victim) {
        SwapData data = data(attacker);
        return data.pendingEffect && data.pendingPair != null && data.pendingTarget == victim.getId()
                && data.pendingTick == attacker.level().getGameTime();
    }

    /** Abordagem: the hit is a heavy attack, which never crits on top. */
    @SubscribeEvent
    static void onCriticalHit(CriticalHitEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || !isEffectHit(player, event.getTarget())) {
            return;
        }
        if (data(player).pendingPair == SwapPair.BOARDING) {
            event.setCriticalHit(false);
        }
    }

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || !(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || event.getSource().getDirectEntity() != attacker || !isEffectHit(attacker, victim)) {
            return;
        }
        SwapEffects.onIncomingDamage(data(attacker), attacker, victim, event);
    }

    /** The swap hit counts comboBonus hits for weapon B's combo, then the pair's after-hit effect. */
    @SubscribeEvent
    static void onDamageDealt(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || event.getHealthDamage() <= 0.0F
                || !(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || event.getSource().getDirectEntity() != attacker || !isEffectHit(attacker, victim)) {
            return;
        }
        SwapData data = data(attacker);
        data.pendingEffect = false;
        SwapPair pair = data.pendingPair;
        // Abordagem's axe hit is a heavy attack (the only axe hits that count). The normal hit
        // already counted one otherwise.
        ComboType override = pair == SwapPair.BOARDING ? ComboType.AXE : null;
        ComboType type = override != null ? override : ComboEvents.meleeCombo(attacker);
        if (type != null) {
            for (int i = override != null ? 0 : 1; i < SwapConfig.comboBonus(); i++) {
                Combos.hit(attacker, type, victim);
            }
        }
        SwapEffects.afterHit(pair, attacker, victim, data);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        SwapData data = data(player);
        data.lastTickMainHand = player.getMainHandItem();
        // Alcance: the extra reach only lasts while the window is open.
        AttributeInstance reach = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        if (reach != null && reach.hasModifier(REACH_MODIFIER)
                && !data.isOpen(SwapPair.REACH, player.level().getGameTime(), SwapConfig.window(SwapPair.REACH))) {
            reach.removeModifier(REACH_MODIFIER);
        }
    }

    private Swaps() {}
}
