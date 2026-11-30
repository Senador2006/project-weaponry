package com.betterpvp.combat;

import com.betterpvp.BetterPvP;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModSounds;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;

/**
 * Dupla "Gladiador" (sword in the main hand, trident in the off hand; 0.3.0, replaces the old
 * Arpão swap).
 *
 * <ul>
 * <li><b>Throw:</b> the right click throws the off-hand trident (Shift + right click stabs, like
 * with a shield). The trident comes back to the off hand when it is picked up (Loyalty or not).</li>
 * <li><b>Arpão:</b> when that trident's Pull drags a target in, a sword hit on it within
 * {@code gladiator.harpoonWindowTicks} stuns it ({@code harpoonStunTicks}) and is a crit (×1.5).
 * Then the Arpão reloads ({@code harpoonReloadTicks}).</li>
 * <li><b>Combo:</b> every Arpão counts. The dupla replaces the sword's and the trident's combos
 * (its Pulls don't count for the trident, and the trident's freeze doesn't apply).</li>
 * <li><b>Perk (Maré):</b> the trident is back in the off hand the moment it pulls, and the Arpão
 * doesn't reload.</li>
 * </ul>
 * The finisher is the sword's.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class Gladiator {
    private static final String THROWN_TAG = BetterPvP.MODID + ":gladiator";
    private static final float CRIT_MULTIPLIER = 1.5F;
    private static final int COLOR = ComboType.GLADIATOR.color & 0xFFFFFF;

    /**
     * Gladiador set up: a sword in the main hand and a trident in the off hand, or the off hand
     * empty while that trident is out (it was thrown from there).
     */
    public static boolean isGladiator(Player player) {
        if (!WeaponRules.isSword(player.getMainHandItem())) {
            return false;
        }
        ItemStack off = player.getOffhandItem();
        if (off.is(Items.TRIDENT)) {
            return true;
        }
        if (!off.isEmpty()) {
            return false;
        }
        if (player.level().isClientSide()) {
            // The client doesn't know which hand threw it: any trident of this player still out.
            return !player.level().getEntitiesOfClass(ThrownTrident.class, player.getBoundingBox().inflate(64.0),
                    trident -> trident.getOwner() == player).isEmpty();
        }
        return player.getData(ModAttachments.COMBAT).gladiatorTrident != -1;
    }

    /** Whether this trident entity was thrown from a Gladiador's off hand. */
    public static boolean isGladiatorThrow(ThrownTrident trident) {
        return trident.getPersistentData().getBooleanOr(THROWN_TAG, false);
    }

    // ------------------------------------------------------------------ the trident in the off hand

    /** A trident thrown from the off hand, with a sword in the main hand: it's the Gladiador's. */
    @SubscribeEvent
    static void onTridentThrown(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof ThrownTrident trident)
                || trident instanceof BloodThrownTrident // special weapons don't make duplas
                || !(trident.getOwner() instanceof ServerPlayer player) || event.loadedFromDisk()
                || !player.isUsingItem() || player.getUsedItemHand() != InteractionHand.OFF_HAND
                || !WeaponRules.isSword(player.getMainHandItem())) {
            return;
        }
        markThrow(player, trident);
    }

    /** Marks {@code trident} as thrown from {@code player}'s off hand (it comes back there). */
    public static void markThrow(ServerPlayer player, ThrownTrident trident) {
        trident.getPersistentData().putBoolean(THROWN_TAG, true);
        player.getData(ModAttachments.COMBAT).gladiatorTrident = trident.getId();
    }

    /** The Gladiador's trident was picked up: back to the off hand, if it's free. */
    @SubscribeEvent
    static void onTridentGone(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof ThrownTrident trident)
                || !isGladiatorThrow(trident) || !(trident.getOwner() instanceof ServerPlayer player)) {
            return;
        }
        CombatState state = player.getData(ModAttachments.COMBAT);
        if (state.gladiatorTrident == trident.getId()) {
            state.gladiatorTrident = -1;
        }
        if (trident.getRemovalReason() != Entity.RemovalReason.DISCARDED || !player.getOffhandItem().isEmpty()) {
            return;
        }
        // tryPickup already put it in the inventory (first free slot) before discarding the entity.
        ItemStack thrown = trident.getWeaponItem();
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack != player.getOffhandItem() && ItemStack.isSameItemSameComponents(stack, thrown)) {
                inventory.setItem(slot, ItemStack.EMPTY);
                player.setItemSlot(EquipmentSlot.OFFHAND, stack);
                return;
            }
        }
    }

    // ------------------------------------------------------------------ Arpão

    /**
     * The Pull dragged {@code target} toward {@code player} (EnchantmentEffects). With a
     * Gladiador's trident, the target is hooked for the Arpão; with the perk, the trident is back
     * in the off hand at once. Returns whether it was a Gladiador's trident (then the trident's
     * own combo is left alone).
     */
    public static boolean onPull(ServerPlayer player, LivingEntity target, ThrownTrident trident) {
        if (!isGladiatorThrow(trident)) {
            return false;
        }
        CombatState state = player.getData(ModAttachments.COMBAT);
        state.harpoonTarget = target.getId();
        state.harpoonUntil = player.level().getGameTime() + ServerConfig.GLADIATOR_HARPOON_WINDOW.getAsInt();
        TrainingDummy.annotate(target, Component.translatable("betterpvp.gladiator.hooked").withColor(COLOR));
        if (Combos.isPerkActive(player, ComboType.GLADIATOR) && player.getOffhandItem().isEmpty() && !trident.isRemoved()) {
            // Maré: the trident comes right back to the hand.
            player.setItemSlot(EquipmentSlot.OFFHAND, trident.getWeaponItem().copy());
            trident.discard();
        }
        return true;
    }

    /** A sword hit on the hooked target, inside the window and off the reload, is an Arpão. */
    @SubscribeEvent
    static void onAttack(AttackEntityEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)
                || !(event.getTarget() instanceof LivingEntity target) || !WeaponRules.isSword(player.getMainHandItem())) {
            return;
        }
        CombatState state = player.getData(ModAttachments.COMBAT);
        long now = player.level().getGameTime();
        if (state.harpoonTarget != target.getId() || now > state.harpoonUntil) {
            return;
        }
        if (now < state.harpoonReadyAt && !Combos.isPerkActive(player, ComboType.GLADIATOR)) {
            TrainingDummy.annotate(target, Component.translatable("betterpvp.gladiator.reloading").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        state.harpoonTarget = -1;
        state.harpoonHitTarget = target.getId();
        state.harpoonHitTick = now;
    }

    private static boolean isPendingHarpoon(Player player, Entity target) {
        CombatState state = player.getData(ModAttachments.COMBAT);
        return target != null && state.harpoonHitTarget == target.getId() && state.harpoonHitTick == player.level().getGameTime();
    }

    @SubscribeEvent
    static void onCriticalHit(CriticalHitEvent event) {
        if (!event.getEntity().level().isClientSide() && isPendingHarpoon(event.getEntity(), event.getTarget())) {
            event.setCriticalHit(true);
            event.setDamageMultiplier(Math.max(CRIT_MULTIPLIER, event.getDamageMultiplier()));
        }
    }

    /** The Arpão landed: stun, reload, and it counts for the combo. */
    @SubscribeEvent
    static void onHarpoonLanded(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide() || event.getHealthDamage() <= 0.0F
                || !(event.getSource().getEntity() instanceof ServerPlayer player) || event.getSource().getDirectEntity() != player
                || !event.getSource().is(DamageTypes.PLAYER_ATTACK) || !isPendingHarpoon(player, target)) {
            return;
        }
        CombatState state = player.getData(ModAttachments.COMBAT);
        state.harpoonHitTarget = -1;
        state.harpoonReadyAt = player.level().getGameTime() + ServerConfig.GLADIATOR_HARPOON_RELOAD.getAsInt();
        Stun.apply(target, ServerConfig.GLADIATOR_HARPOON_STUN.getAsInt());
        Combos.hit(player, ComboType.GLADIATOR, target);
        ServerLevel level = player.level();
        level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.GLADIATOR_HARPOON.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        level.sendParticles(new DustParticleOptions(COLOR, 1.4F), target.getX(), target.getY(0.6), target.getZ(), 16, 0.35, 0.45, 0.35, 0.0);
        TrainingDummy.annotate(target, Component.translatable("betterpvp.gladiator.harpoon").withColor(COLOR));
    }

    private Gladiator() {}
}
