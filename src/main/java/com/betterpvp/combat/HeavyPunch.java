package com.betterpvp.combat;

import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModSounds;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * Soco Pesado, the glove's action (v0.3.0, Etapa F): right click throws a wound-up straight right
 * for 250% of a full-strength punch with a strong knockback. Cooldown 2 s. Boxing adds to it like
 * to every punch (GloveMechanics).
 */
public final class HeavyPunch {

    /** Glove in the main hand and the cooldown over ({@code grace} ticks early for the client's prediction). */
    public static boolean canPunch(Player player, CombatState state, long grace) {
        return WeaponRules.isEnabled()
                && !player.isSpectator()
                && WeaponRules.isGlove(player.getMainHandItem())
                && player.level().getGameTime() + grace >= state.heavyPunchReadyAt;
    }

    public static int cooldownTicks() {
        return ServerConfig.GLOVE_HEAVY_COOLDOWN.getAsInt();
    }

    /** The HEAVY_PUNCH action from the client: swings and hits whatever the player aims at. */
    public static void perform(ServerPlayer player, long grace) {
        CombatState state = player.getData(ModAttachments.COMBAT);
        if (!canPunch(player, state, grace)) {
            return;
        }
        ServerLevel level = player.level();
        state.heavyPunchReadyAt = level.getGameTime() + cooldownTicks();
        player.getCooldowns().addCooldown(player.getMainHandItem(), cooldownTicks());
        ServerCombat.broadcastAnimation(player, WeaponAnimations.GLOVE_HEAVY);
        boolean ambush = Stealth.ambush(player);

        LivingEntity target = ServerCombat.findTarget(player, player.entityInteractionRange());
        if (target != null) {
            if (!com.betterpvp.finisher.FinisherManager.tryGloveFinisher(player, target)) {
                hit(player, target, ambush);
            }
        } else {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.FINISHER_WHOOSH.get(),
                    SoundSource.PLAYERS, 0.5F, 1.6F); // swung at the air
        }
    }

    /** The Soco Pesado landing on {@code target}. */
    public static void hit(ServerPlayer player, LivingEntity target, boolean crit) {
        ServerLevel level = player.level();
        ItemStack glove = player.getMainHandItem();
        float base = (float) (player.getAttributeValue(Attributes.ATTACK_DAMAGE) * ServerConfig.GLOVE_HEAVY_DAMAGE.get());
        if (crit) {
            base *= Stealth.AMBUSH_MULTIPLIER;
        }
        DamageSource source = player.damageSources().playerAttack(player);
        float damage = EnchantmentHelper.modifyDamage(level, glove, target, source, base);
        CombatState state = player.getData(ModAttachments.COMBAT);
        long now = level.getGameTime();
        boolean afterBlock = WeaponRules.isBrawler(player)
                && now - state.lastBlockTick <= ServerConfig.BRAWLER_COUNTER_WINDOW.getAsInt();
        if (WeaponRules.isBrawler(player) && Combos.isPerkActive(player, ComboType.BRAWLER) && target.isBlocking()) {
            // Brigão perk: through the guard, and the shield stays down.
            breakGuard(target, ServerConfig.BRAWLER_SHIELD_DISABLE.getAsInt());
        }
        // Barragem perk: a soft push, so the barrage this punch starts doesn't miss the target.
        float knockbackScale = Combos.isPerkActive(player, ComboType.GLOVE)
                ? ServerConfig.GLOVE_PERK_HEAVY_KNOCKBACK.get().floatValue() : 1.0F;
        state.heavyPunching = true;
        boolean[] hurtBox = new boolean[1];
        try {
            GloveMechanics.withKnockbackScale(knockbackScale, () -> hurtBox[0] = target.hurtServer(level, source, damage));
        } finally {
            state.heavyPunching = false;
        }
        boolean hurt = hurtBox[0];
        if (!hurt) {
            return;
        }
        if (afterBlock) {
            state.lastBlockTick = Long.MIN_VALUE / 2; // one counted punch per block
            Combos.hit(player, ComboType.BRAWLER, target);
            TrainingDummy.annotate(target, Component.translatable("betterpvp.duo.counter").withColor(ComboType.BRAWLER.color & 0xFFFFFF));
        }
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        target.knockback(ServerConfig.GLOVE_HEAVY_KNOCKBACK.get() * knockbackScale, Mth.sin(yaw), -Mth.cos(yaw), source, damage);
        EnchantmentHelper.doPostAttackEffects(level, target, source);
        player.setLastHurtMob(target);
        glove.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 12, 0.2, 0.3, 0.2, 0.4);
        level.sendParticles(ParticleTypes.EXPLOSION, target.getX(), target.getY(0.6), target.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.GLOVE_HEAVY.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        TrainingDummy.annotate(target, Component.translatable("betterpvp.glove.heavy").withStyle(ChatFormatting.GOLD));
    }

    /** The shield is knocked aside and can't be raised for {@code ticks}. */
    public static void breakGuard(LivingEntity target, int ticks) {
        ItemStack shield = target.getUseItem().copy();
        target.stopUsingItem();
        if (target instanceof Player blocker && !shield.isEmpty()) {
            blocker.getCooldowns().addCooldown(shield, ticks);
        }
        if (target instanceof TrainingDummy dummy) {
            dummy.extendShieldDisable(ticks);
        }
        target.level().playSound(null, target.getX(), target.getY(), target.getZ(), net.minecraft.sounds.SoundEvents.SHIELD_BREAK.value(),
                SoundSource.PLAYERS, 1.0F, 0.8F);
        TrainingDummy.annotate(target, Component.translatable("betterpvp.glove.guard_broken").withStyle(ChatFormatting.GOLD));
    }

    private HeavyPunch() {}
}
