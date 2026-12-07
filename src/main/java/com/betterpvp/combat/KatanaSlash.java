package com.betterpvp.combat;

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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;

/**
 * Corte, the katana's right click (v1.2.0, Etapa G): a quick cut with a short step forward.
 *
 * <ul>
 * <li>Cooldown {@code katana.slashCooldownTicks} (12), half during the Iaido perk.</li>
 * <li>{@code katana.slashDamage} (80%) of a full-strength hit; the attack bar doesn't matter.</li>
 * <li>A step of up to {@code katana.slashStep} (2) blocks: it stops short of the first target in
 * line or at a wall, never through it.</li>
 * <li>Only the first target in line. Its immunity lasts as long as the cooldown, so every Corte
 * lands, but a normal hit in between can be swallowed (the two never double up).</li>
 * <li>A raised shield takes the damage and stops the step.</li>
 * <li>The Corte enchantment (I–III): +15% damage and +0.25 blocks of step per level.</li>
 * </ul>
 */
public final class KatanaSlash {
    public static final float DAMAGE_PER_LEVEL = 0.15F;
    public static final double STEP_PER_LEVEL = 0.25;
    /** How close the step brings the player to the target (from its edge). */
    private static final double STOP_SHORT = 0.9;
    private static final double STEP_RESOLUTION = 0.125;

    public static boolean canSlash(Player player, CombatState state, long grace) {
        return WeaponRules.isEnabled()
                && !player.isSpectator()
                && WeaponRules.isKatana(player.getMainHandItem())
                && !Stun.isStunned(player)
                && player.level().getGameTime() + grace >= state.katanaSlashReadyAt;
    }

    /** The Corte's cooldown right now: half while the Iaido perk is on. */
    public static int cooldownTicks(Player player) {
        int ticks = ServerConfig.SPEC.isLoaded() ? ServerConfig.KATANA_SLASH_COOLDOWN.getAsInt() : 12;
        return Combos.isPerkActive(player, ComboType.KATANA) ? Math.max(1, ticks / 2) : ticks;
    }

    /** Step length with {@code katana}. */
    public static double step(ServerLevel level, ItemStack katana) {
        double base = ServerConfig.SPEC.isLoaded() ? ServerConfig.KATANA_SLASH_STEP.get() : 2.0;
        return base + STEP_PER_LEVEL * ModEnchantments.level(level, ModEnchantments.SLASH, katana);
    }

    /** The KATANA_SLASH action from the client. */
    public static void perform(ServerPlayer player, long grace) {
        CombatState state = player.getData(ModAttachments.COMBAT);
        if (!canSlash(player, state, grace)) {
            return;
        }
        ServerLevel level = player.level();
        ItemStack katana = player.getMainHandItem();
        int cooldown = cooldownTicks(player);
        state.katanaSlashReadyAt = level.getGameTime() + cooldown;
        player.getCooldowns().addCooldown(katana, cooldown);
        ServerCombat.broadcastAnimation(player, WeaponAnimations.KATANA_SLASH);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.KATANA_SLASH.get(), SoundSource.PLAYERS, 0.9F,
                0.95F + level.getRandom().nextFloat() * 0.1F);
        boolean ambush = Stealth.ambush(player);

        double step = step(level, katana);
        LivingEntity target = ServerCombat.findTarget(player, player.entityInteractionRange() + step);
        boolean shielded = target != null && facesShield(target, player);
        if (!shielded) {
            stepToward(player, target, step);
        }
        if (target == null || !player.isWithinEntityInteractionRange(target, 0.5)) {
            return; // cut the air
        }
        if (com.betterpvp.finisher.FinisherManager.tryKatanaFinisher(player, target)) {
            return;
        }
        hit(player, target, ambush, cooldown);
    }

    /** Whether {@code target} has a raised shield turned to {@code from}. */
    public static boolean facesShield(LivingEntity target, Entity from) {
        if (!target.isBlocking()) {
            return false;
        }
        Vec3 look = target.getViewVector(1.0F);
        Vec3 to = from.position().subtract(target.position());
        Vec3 flat = new Vec3(to.x, 0.0, to.z);
        return flat.lengthSqr() < 1.0E-6 || new Vec3(look.x, 0.0, look.z).normalize().dot(flat.normalize()) > 0.0;
    }

    /**
     * Moves {@code player} up to {@code max} blocks along its flat look (toward {@code target} when
     * there is one, stopping short of it), as far as the way is free. Returns the distance walked.
     */
    public static double stepToward(ServerPlayer player, LivingEntity target, double max) {
        Vec3 look = player.getViewVector(1.0F);
        Vec3 direction = new Vec3(look.x, 0.0, look.z);
        if (target != null) {
            Vec3 to = target.position().subtract(player.position());
            direction = new Vec3(to.x, 0.0, to.z);
            double gap = direction.length() - target.getBbWidth() / 2.0 - player.getBbWidth() / 2.0 - STOP_SHORT;
            max = Math.min(max, Math.max(0.0, gap));
        }
        if (direction.lengthSqr() < 1.0E-6 || max <= 0.0) {
            return 0.0;
        }
        return slide(player, direction.normalize(), max);
    }

    /** Moves {@code player} along {@code direction} (unit, flat) up to {@code max}, stopping before a wall. */
    public static double slide(ServerPlayer player, Vec3 direction, double max) {
        double free = 0.0;
        for (double d = STEP_RESOLUTION; d <= max + 1.0E-6; d += STEP_RESOLUTION) {
            if (!player.level().noCollision(player, player.getBoundingBox().move(direction.scale(d)))) {
                break;
            }
            free = d;
        }
        if (free <= 0.0) {
            return 0.0;
        }
        Vec3 to = player.position().add(direction.scale(free));
        player.teleportTo(to.x, to.y, to.z);
        player.resetFallDistance();
        return free;
    }

    /** The Corte landing on {@code target}. */
    public static void hit(ServerPlayer player, LivingEntity target, boolean crit, int cooldown) {
        ServerLevel level = player.level();
        ItemStack katana = player.getMainHandItem();
        int enchant = ModEnchantments.level(level, ModEnchantments.SLASH, katana);
        double fraction = ServerConfig.SPEC.isLoaded() ? ServerConfig.KATANA_SLASH_DAMAGE.get() : 0.8;
        float base = (float) (player.getAttributeValue(Attributes.ATTACK_DAMAGE) * fraction) * (1.0F + DAMAGE_PER_LEVEL * enchant);
        if (crit) {
            base *= Stealth.AMBUSH_MULTIPLIER;
        }
        DamageSource source = player.damageSources().playerAttack(player);
        float damage = EnchantmentHelper.modifyDamage(level, katana, target, source, base);
        boolean wasBlocking = target.isBlocking();
        float healthBefore = target.getHealth();
        CombatState state = player.getData(ModAttachments.COMBAT);
        state.katanaSlashing = true;
        boolean hurt;
        try {
            hurt = target.hurtServer(level, source, damage);
        } finally {
            state.katanaSlashing = false;
        }
        if (wasBlocking && target.getHealth() >= healthBefore - 1.0E-4F) {
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.8F, 1.3F);
            return;
        }
        if (!hurt) {
            return;
        }
        // immune for as long as the cooldown: the next Corte lands, a normal hit in between may not
        target.invulnerableTime = Math.max(target.invulnerableTime, 10 + cooldown);
        EnchantmentHelper.doPostAttackEffects(level, target, source);
        player.setLastHurtMob(target);
        katana.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY(0.6), target.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 6, 0.2, 0.2, 0.2, 0.2);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8F, 1.4F);
        TrainingDummy.annotate(target, Component.translatable("betterpvp.katana.slash").withStyle(ChatFormatting.WHITE));
    }

    private KatanaSlash() {}
}
