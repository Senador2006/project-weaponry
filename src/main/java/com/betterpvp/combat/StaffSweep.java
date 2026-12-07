package com.betterpvp.combat;

import java.util.ArrayList;
import java.util.List;

import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModEnchantments;
import com.betterpvp.registry.ModSounds;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;

/**
 * Varredura, the staff's right click (v1.2.0, Etapa H): {@code staff.sweepDamage} (70%) of a
 * full-strength hit on everyone in a {@code staff.sweepArc} (120°) arc in front, within the staff's
 * reach, and a strong push away that doesn't lift (lifting is the scythe's). Cooldown
 * {@code staff.sweepCooldownTicks}. A shield blocks it.
 *
 * <p>With the Dispersão perk (one use) the sweep knocks raised shields down for
 * {@code staff.shieldTicks} first, then lands, and pushes twice as hard.
 *
 * <p>The Postura enchantment (I–III): +15% damage and +10% push per level.
 */
public final class StaffSweep {
    public static final float DAMAGE_PER_LEVEL = 0.15F;
    public static final double PUSH_PER_LEVEL = 0.1;

    public static boolean canSweep(Player player, CombatState state, long grace) {
        return WeaponRules.isEnabled()
                && !player.isSpectator()
                && WeaponRules.isStaff(player.getMainHandItem())
                && !Stun.isStunned(player)
                && player.level().getGameTime() + grace >= state.staffSweepReadyAt;
    }

    public static int cooldownTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.STAFF_SWEEP_COOLDOWN.getAsInt() : 16;
    }

    /** The STAFF_SWEEP action from the client. */
    public static void perform(ServerPlayer player, long grace) {
        CombatState state = player.getData(ModAttachments.COMBAT);
        if (!canSweep(player, state, grace)) {
            return;
        }
        ServerLevel level = player.level();
        ItemStack staff = player.getMainHandItem();
        int cooldown = cooldownTicks();
        state.staffSweepReadyAt = level.getGameTime() + cooldown;
        player.getCooldowns().addCooldown(staff, cooldown);
        ServerCombat.broadcastAnimation(player, WeaponAnimations.STAFF_SWEEP);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.HEAVY_SWING.get(), SoundSource.PLAYERS, 0.9F, 1.3F);
        Vec3 look = player.getViewVector(1.0F);
        Vec3 front = player.position().add(new Vec3(look.x, 0.0, look.z).normalize().scale(1.5));
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, front.x, player.getY(0.6), front.z, 3, 0.6, 0.1, 0.6, 0.0);

        LivingEntity aimed = ServerCombat.findTarget(player, player.entityInteractionRange());
        if (aimed != null && com.betterpvp.finisher.FinisherManager.tryStaffFinisher(player, aimed)) {
            return;
        }
        boolean ambush = Stealth.ambush(player);
        boolean perk = Combos.isPerkActive(player, ComboType.STAFF);
        boolean landed = false;
        for (LivingEntity target : targets(player)) {
            landed |= hit(player, target, ambush, perk);
        }
        if (perk && landed) {
            Combos.useCharge(player, ComboType.STAFF);
        }
    }

    /** Everyone in the arc in front, within reach and in sight. */
    public static List<LivingEntity> targets(ServerPlayer player) {
        double reach = player.entityInteractionRange();
        double halfArc = Math.toRadians((ServerConfig.SPEC.isLoaded() ? ServerConfig.STAFF_SWEEP_ARC.getAsInt() : 120) / 2.0);
        Vec3 look = player.getViewVector(1.0F);
        Vec3 flatLook = new Vec3(look.x, 0.0, look.z).normalize();
        List<LivingEntity> targets = new ArrayList<>();
        for (LivingEntity entity : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach + 1.0))) {
            if (entity == player || !entity.isAlive() || entity.isSpectator() || !entity.isPickable()
                    || (entity instanceof ArmorStand stand && stand.isMarker())
                    || !player.isWithinEntityInteractionRange(entity, 0.0) || !player.hasLineOfSight(entity)) {
                continue;
            }
            Vec3 to = entity.position().subtract(player.position());
            Vec3 flat = new Vec3(to.x, 0.0, to.z);
            if (flat.lengthSqr() > 1.0E-6 && Math.acos(Math.max(-1.0, Math.min(1.0, flat.normalize().dot(flatLook)))) > halfArc) {
                continue;
            }
            targets.add(entity);
        }
        return targets;
    }

    /** The sweep landing on {@code target}; true when it did damage. */
    public static boolean hit(ServerPlayer player, LivingEntity target, boolean crit, boolean perk) {
        ServerLevel level = player.level();
        ItemStack staff = player.getMainHandItem();
        int enchant = ModEnchantments.level(level, ModEnchantments.POSTURE, staff);
        if (perk && target.isBlocking()) {
            dropShield(target);
        }
        double fraction = ServerConfig.SPEC.isLoaded() ? ServerConfig.STAFF_SWEEP_DAMAGE.get() : 0.7;
        float base = (float) (player.getAttributeValue(Attributes.ATTACK_DAMAGE) * fraction) * (1.0F + DAMAGE_PER_LEVEL * enchant);
        if (crit) {
            base *= Stealth.AMBUSH_MULTIPLIER;
        }
        DamageSource source = player.damageSources().playerAttack(player);
        float damage = EnchantmentHelper.modifyDamage(level, staff, target, source, base);
        boolean wasBlocking = target.isBlocking();
        float healthBefore = target.getHealth();
        CombatState state = player.getData(ModAttachments.COMBAT);
        state.staffSweeping = true;
        boolean hurt;
        try {
            hurt = target.hurtServer(level, source, damage);
        } finally {
            state.staffSweeping = false;
        }
        if (wasBlocking && target.getHealth() >= healthBefore - 1.0E-4F) {
            return false;
        }
        if (!hurt) {
            return false;
        }
        push(player, target, enchant, perk);
        EnchantmentHelper.doPostAttackEffects(level, target, source);
        player.setLastHurtMob(target);
        staff.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.0F, 0.9F);
        TrainingDummy.annotate(target, Component.translatable(perk ? "betterpvp.staff.sweep_perk" : "betterpvp.staff.sweep")
                .withStyle(ChatFormatting.GREEN));
        return true;
    }

    /** Away from the player, flat: the vertical speed never goes up. */
    public static void push(ServerPlayer player, LivingEntity target, int enchant, boolean perk) {
        double strength = (ServerConfig.SPEC.isLoaded() ? ServerConfig.STAFF_SWEEP_KNOCKBACK.get() : 1.2)
                * (1.0 + PUSH_PER_LEVEL * enchant) * (perk ? 2.0 : 1.0);
        strength *= 1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        Vec3 away = target.position().subtract(player.position());
        Vec3 flat = new Vec3(away.x, 0.0, away.z);
        if (flat.lengthSqr() < 1.0E-6) {
            Vec3 look = player.getViewVector(1.0F);
            flat = new Vec3(look.x, 0.0, look.z);
        }
        flat = flat.normalize().scale(strength);
        Vec3 motion = target.getDeltaMovement();
        target.setDeltaMovement(flat.x, Math.min(motion.y, 0.0), flat.z);
        target.hurtMarked = true;
    }

    /** The perk's sweep knocks the shield down for {@code staff.shieldTicks}. */
    public static void dropShield(LivingEntity target) {
        int ticks = ServerConfig.SPEC.isLoaded() ? ServerConfig.STAFF_SHIELD_TICKS.getAsInt() : 40;
        ItemStack shield = target.getUseItem().copy();
        target.stopUsingItem();
        if (target instanceof Player blocker && !shield.isEmpty()) {
            blocker.getCooldowns().addCooldown(shield, ticks);
        }
        if (target.level() instanceof ServerLevel level) {
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SHIELD_BREAK.value(), SoundSource.PLAYERS, 0.8F, 1.1F);
        }
        if (target instanceof TrainingDummy dummy) {
            dummy.extendShieldDisable(ticks);
        }
        TrainingDummy.annotate(target, Component.translatable("betterpvp.staff.shield_down").withStyle(ChatFormatting.GREEN));
    }

    private StaffSweep() {}
}
