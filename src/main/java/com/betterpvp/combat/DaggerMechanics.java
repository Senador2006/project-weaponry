package com.betterpvp.combat;

import com.betterpvp.BetterPvP;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.ComboConfig;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModSounds;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.registry.ModEnchantments;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Server rules of the dagger (v0.3.0, Etapa B).
 *
 * <p><b>Short i-frames:</b> after a hit the target ignores weaker melee hits while its
 * {@code invulnerableTime} is above 10 (vanilla sets 20, so 10 ticks). A dagger swings every ~8
 * ticks and would lose most of its damage to that, so a dagger hit leaves only
 * {@code weapons.dagger.iframeTicks} (6) ticks of immunity.
 *
 * <p><b>Backstabbing (I-III):</b> a dagger hit in the target's back ({@link Backstab}) deals +15%
 * per level. The training dummy notes every hit in the back, enchanted or not.
 *
 * <p><b>Golpe Mortal</b> (combo {@link ComboType#DAGGER}, counted in ComboEvents): 3 hits in the
 * back unlock a 15 s perk. The first dagger hit during it takes half the target's current health
 * (a third from the front), at most 20 on mobs with more than 100 max health. The perk stays on
 * after that, so the finisher can still come out on a later hit.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class DaggerMechanics {
    /** {@code invulnerableTime} above this blocks damage (LivingEntity#hurtServer). */
    private static final int IFRAME_THRESHOLD = 10;
    /** Backstabbing: extra damage per level for a dagger hit in the back. */
    public static final float BACKSTABBING_PER_LEVEL = 0.15F;
    /** Golpe Mortal: mobs with more max health than this get the damage cap. */
    private static final float BOSS_HEALTH = 100.0F;

    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (!WeaponRules.isEnabled() || !isDaggerMelee(source) || !(source.getEntity() instanceof Player attacker)
                || com.betterpvp.finisher.FinisherManager.isInFinisher(attacker)) {
            return; // (a finisher's killing blow is just that)
        }
        event.getContainer().setPostAttackInvulnerabilityTicks(IFRAME_THRESHOLD + ServerConfig.DAGGER_IFRAME_TICKS.getAsInt());

        LivingEntity target = event.getEntity();
        boolean behind = Backstab.isBehind(target, attacker);
        if (behind) {
            float multiplier = backstabMultiplier(attacker.level(), attacker.getMainHandItem());
            event.setAmount(event.getAmount() * multiplier);
            TrainingDummy.annotate(target, multiplier > 1.0F
                    ? Component.translatable("betterpvp.dagger.backstab.bonus", Math.round((multiplier - 1.0F) * 100.0F))
                            .withStyle(ChatFormatting.DARK_PURPLE)
                    : Component.translatable("betterpvp.dagger.backstab").withStyle(ChatFormatting.DARK_PURPLE));
        }
        if (attacker instanceof ServerPlayer player && takeDeadlyStrike(player)) {
            deadlyStrike(event, player, target, behind);
        }
    }

    // ------------------------------------------------------------------ Golpe Mortal (combo perk)

    /** Whether the perk's strike is still there (and uses it up): one strike per perk. */
    private static boolean takeDeadlyStrike(ServerPlayer player) {
        if (!Combos.isPerkActive(player, ComboType.DAGGER)) {
            return false;
        }
        CombatState state = player.getData(ModAttachments.COMBAT);
        long perkEnd = Combos.data(player).phaseEnd[ComboType.DAGGER.ordinal()];
        if (state.deadlyStrikeSpentFor == perkEnd) {
            return false;
        }
        state.deadlyStrikeSpentFor = perkEnd;
        return true;
    }

    /** Damage of the strike: a share of the target's current health (so it never kills alone), capped on bosses. */
    public static float deadlyStrikeDamage(LivingEntity target, boolean behind) {
        float damage = target.getHealth() * (float) (behind ? ComboConfig.daggerStrikeBack() : ComboConfig.daggerStrikeFront());
        if (target.getMaxHealth() > BOSS_HEALTH) {
            damage = Math.min(damage, (float) ComboConfig.daggerStrikeBossCap());
        }
        return damage;
    }

    /**
     * Golpe Mortal: this hit becomes a share of the target's current health, ignoring armor and
     * Protection (it's a percentage) and the target's i-frames. Resistance still counts.
     */
    private static void deadlyStrike(LivingIncomingDamageEvent event, ServerPlayer player, LivingEntity target, boolean behind) {
        event.setAmount(deadlyStrikeDamage(target, behind));
        event.getContainer().addModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> 0.0F);
        event.getContainer().addModifier(DamageContainer.Reduction.ENCHANTMENTS, (container, reduction) -> 0.0F);
        target.invulnerableTime = 0;
        ServerLevel level = player.level();
        level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.DAGGER_BACKSTAB.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY(0.6), target.getZ(), 10, 0.3, 0.4, 0.3, 0.2);
        level.sendParticles(ParticleTypes.SQUID_INK, target.getX(), target.getY(0.6), target.getZ(), 12, 0.2, 0.3, 0.2, 0.05);
        TrainingDummy.annotate(target, Component.translatable("betterpvp.dagger.deadly_strike")
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
    }

    /** Backstabbing: x1.15 / x1.30 / x1.45 for a hit in the back (x1 without the enchantment). */
    public static float backstabMultiplier(Level level, ItemStack dagger) {
        return 1.0F + BACKSTABBING_PER_LEVEL * ModEnchantments.level(level, ModEnchantments.BACKSTABBING, dagger);
    }

    /** A melee hit by a player with a dagger in the main hand (an off-hand attack swaps the hands while it runs). */
    public static boolean isDaggerMelee(DamageSource source) {
        return source.is(DamageTypes.PLAYER_ATTACK) && source.isDirect()
                && source.getEntity() instanceof Player attacker && WeaponRules.isDagger(attacker.getMainHandItem());
    }

    private DaggerMechanics() {}
}
