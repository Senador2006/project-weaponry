package com.betterpvp.combat;

import com.betterpvp.registry.ModSounds;
import com.betterpvp.combo.ComboEvents;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.util.ServerScheduler;
import com.betterpvp.BetterPvP;
import com.betterpvp.movement.MovementState;
import com.betterpvp.network.GrapplePayload;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModEnchantments;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Effects of the enchantments that hook into vanilla events: Pull (trident), Fast Pull (bow),
 * Grappling Hook and Double Arrow (crossbow), Wall and Disable (shield).
 * The sword/axe/mace/armor ones are applied where those mechanics live.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class EnchantmentEffects {
    /** Arrow flags stored in {@link ModAttachments#ARROW_FLAGS}. */
    public static final int FLAG_GRAPPLE = 1;
    public static final int FLAG_SECOND_ARROW = 2;

    private static final int DOUBLE_ARROW_DELAY_TICKS = 4;
    private static final float CROSSBOW_ARROW_SPEED = 3.15F;
    /** Vanilla shield disable time (axe hit: 5 s). */
    private static final int SHIELD_DISABLE_TICKS = 100;
    /** Grapple: how long after the bolt lands the server accepts "grapple ended" (fall reset). */
    private static final int GRAPPLE_WINDOW_TICKS = 80;

    private static void schedule(int ticks, Runnable task) {
        ServerScheduler.schedule(ticks, task);
    }

    // ------------------------------------------------------------------ crossbow: tag arrows on spawn

    @SubscribeEvent
    static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level)
                || !(event.getEntity() instanceof AbstractArrow arrow) || arrow instanceof ThrownTrident
                || !(arrow.getOwner() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack weapon = arrow.getWeaponItem();
        if (weapon == null || !(weapon.getItem() instanceof net.minecraft.world.item.CrossbowItem)) { // the Besta Sônica too
            return;
        }
        int flags = arrow.getData(ModAttachments.ARROW_FLAGS);
        if (ModEnchantments.level(level, ModEnchantments.GRAPPLING_HOOK, weapon) > 0) {
            arrow.setData(ModAttachments.ARROW_FLAGS, flags | FLAG_GRAPPLE);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.GRAPPLE_FIRE.get(),
                    SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        if ((flags & FLAG_SECOND_ARROW) == 0 && ModEnchantments.level(level, ModEnchantments.DOUBLE_ARROW, weapon) > 0) {
            ItemStack weaponCopy = weapon.copy();
            schedule(DOUBLE_ARROW_DELAY_TICKS, () -> fireSecondArrow(player, weaponCopy));
        }
    }

    /** Double Arrow: a second arrow from the player's current aim, using one more arrow from the inventory. */
    private static void fireSecondArrow(ServerPlayer player, ItemStack crossbow) {
        if (!player.isAlive() || !(player.getMainHandItem().getItem() instanceof net.minecraft.world.item.CrossbowItem)
                && !(player.getOffhandItem().getItem() instanceof net.minecraft.world.item.CrossbowItem)) {
            return;
        }
        ItemStack ammo = player.getProjectile(crossbow);
        if (ammo.isEmpty() || !(ammo.getItem() instanceof ArrowItem arrowItem)) {
            return; // no arrow left: no second shot
        }
        boolean creative = player.hasInfiniteMaterials();
        ItemStack single = ammo.copyWithCount(1);
        if (!creative) {
            ammo.shrink(1);
        }
        ServerLevel level = player.level();
        AbstractArrow arrow = arrowItem.createArrow(level, single, player, crossbow);
        arrow.setData(ModAttachments.ARROW_FLAGS, FLAG_SECOND_ARROW);
        if (creative) {
            arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        }
        arrow.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, CROSSBOW_ARROW_SPEED, 1.0F);
        level.addFreshEntity(arrow);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1.0F, 1.2F);
    }

    // ------------------------------------------------------------------ impacts: grapple + trident pull

    @SubscribeEvent
    static void onProjectileImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile().level() instanceof ServerLevel level)) {
            return;
        }
        HitResult hit = event.getRayTraceResult();

        // Double Arrow: the second arrow lands 4 ticks after the first, still inside the target's
        // hurt cooldown (10 ticks), so vanilla would refuse the damage and bounce the arrow off.
        if (event.getProjectile() instanceof AbstractArrow second && hit instanceof EntityHitResult secondHit
                && secondHit.getEntity() instanceof LivingEntity target && second.hasData(ModAttachments.ARROW_FLAGS)
                && (second.getData(ModAttachments.ARROW_FLAGS) & FLAG_SECOND_ARROW) != 0) {
            target.invulnerableTime = 0;
        }

        // Grappling Hook: the bolt stuck in a block pulls its shooter there.
        if (event.getProjectile() instanceof AbstractArrow arrow && hit.getType() == HitResult.Type.BLOCK
                && arrow.hasData(ModAttachments.ARROW_FLAGS) && (arrow.getData(ModAttachments.ARROW_FLAGS) & FLAG_GRAPPLE) != 0
                && arrow.getOwner() instanceof ServerPlayer player && player.level() == level) {
            MovementState movement = player.getData(ModAttachments.MOVEMENT);
            movement.grappleAllowedUntil = level.getGameTime() + GRAPPLE_WINDOW_TICKS;
            PacketDistributor.sendToPlayer(player, new GrapplePayload(hit.getLocation()));
            ServerCombat.broadcastAnimation(player, WeaponAnimations.GRAPPLE_FLY); // the others see the pose
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_LOADING_END.value(),
                    SoundSource.PLAYERS, 0.5F, 1.4F);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.GRAPPLE_REEL.get(),
                    SoundSource.PLAYERS, 1.0F, 1.0F);
        }

        // Pull: a Loyalty trident hitting a mob drags it toward the thrower (after the hit's knockback).
        if (event.getProjectile() instanceof ThrownTrident trident && hit instanceof EntityHitResult entityHit
                && entityHit.getEntity() instanceof LivingEntity target
                && trident.getOwner() instanceof Player owner && target != owner) {
            ItemStack tridentItem = trident.getWeaponItem();
            if (tridentItem != null
                    && ModEnchantments.level(level, ModEnchantments.PULL, tridentItem) > 0
                    && ModEnchantments.level(level, Enchantments.LOYALTY, tridentItem) > 0) {
                schedule(1, () -> pullToward(target, owner, trident));
            }
        }
    }

    private static void pullToward(LivingEntity target, Entity owner, ThrownTrident trident) {
        // The Gladiador's trident (thrown from the off hand) leaves the trident's own combo alone, and
        // the Tridente de Sangue has its own combo (its throw already counted when it hit).
        boolean gladiator = Gladiator.isGladiatorThrow(trident);
        boolean blood = trident instanceof BloodThrownTrident;
        boolean freeze = !gladiator && !blood && owner instanceof ServerPlayer player && Combos.useCharge(player, ComboType.TRIDENT);
        if (!target.isAlive() || !owner.isAlive() || target.level() != owner.level()) {
            return;
        }
        Vec3 toOwner = owner.position().subtract(target.position());
        Vec3 horizontal = new Vec3(toOwner.x, 0.0, toOwner.z);
        double distance = horizontal.length();
        if (distance < 1.5) {
            return;
        }
        // About 70% of the way: airborne mobs travel roughly 6-7x their launch speed.
        double speed = Math.min(2.0, Math.max(0.3, distance * 0.106));
        Vec3 velocity = horizontal.scale(speed / distance).add(0.0, 0.4 + Math.max(0.0, toOwner.y) * 0.05, 0.0);
        if (freeze) {
            // Trident perk: lift the target up, then freeze it in the air.
            velocity = velocity.scale(0.5).add(0.0, 0.3, 0.0);
        }
        target.setDeltaMovement(velocity);
        target.hurtMarked = true;
        if (owner instanceof ServerPlayer player) {
            if (gladiator) {
                Gladiator.onPull(player, target, trident); // Arpão: the pulled target can be hit with the sword
            } else if (freeze) {
                ComboEvents.freezeAfterPull(target);
            } else if (!blood) {
                Combos.hit(player, ComboType.TRIDENT, target); // a successful Pull counts for the trident combo
            }
        }
        target.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.TRIDENT_RIPTIDE_1.value(),
                SoundSource.PLAYERS, 0.6F, 1.5F);
    }

    // ------------------------------------------------------------------ bow: Fast Pull

    /** Fast Pull: the bow counts as drawn 15% faster per level (a full-power shot needs less time). */
    @SubscribeEvent
    static void onArrowLoose(ArrowLooseEvent event) {
        int level = ModEnchantments.level(event.getLevel(), ModEnchantments.FAST_PULL, event.getBow());
        if (level > 0 && event.getCharge() > 0) {
            float factor = 1.0F / Math.max(0.2F, 1.0F - 0.15F * level);
            event.setCharge(Math.round(event.getCharge() * factor));
        }
    }

    // ------------------------------------------------------------------ shield: Wall + Disable

    /** Wall: pushes back whoever hit the shield in melee. */
    @SubscribeEvent
    static void onShieldBlock(LivingShieldBlockEvent event) {
        LivingEntity blocker = event.getEntity();
        if (!event.getBlocked() || blocker.level().isClientSide()
                || !(event.getDamageSource().getDirectEntity() instanceof LivingEntity attacker)
                || event.getDamageSource().getEntity() != attacker) {
            return; // projectiles and explosions don't count
        }
        int level = ModEnchantments.level(blocker.level(), ModEnchantments.WALL, blocker.getUseItem());
        if (level > 0) {
            double strength = 0.2 + 0.3 * level; // 0.5 / 0.8 / 1.1
            attacker.knockback(strength, blocker.getX() - attacker.getX(), blocker.getZ() - attacker.getZ(),
                    event.getDamageSource(), 0.0F);
            attacker.hurtMarked = true;
        }
    }

    /** Disable: when an axe disables the shield, shorten the cooldown by 25% per level. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) {
            return;
        }
        CombatState state = player.getData(ModAttachments.COMBAT);
        boolean anyOnCooldown = false;
        for (ItemStack stack : new ItemStack[] {player.getMainHandItem(), player.getOffhandItem()}) {
            if (!stack.is(Items.SHIELD) || !player.getCooldowns().isOnCooldown(stack)) {
                continue;
            }
            anyOnCooldown = true;
            int level = ModEnchantments.level(player.level(), ModEnchantments.DISABLE, stack);
            if (level > 0 && !state.shieldCooldownAdjusted) {
                int ticks = Math.round(SHIELD_DISABLE_TICKS * Math.max(0.0F, 1.0F - 0.25F * level));
                player.getCooldowns().addCooldown(stack, Math.max(1, ticks));
                state.shieldCooldownAdjusted = true;
            }
        }
        if (!anyOnCooldown) {
            state.shieldCooldownAdjusted = false;
        }
    }

    private EnchantmentEffects() {}
}
