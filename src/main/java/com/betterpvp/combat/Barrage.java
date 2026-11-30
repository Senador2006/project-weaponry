package com.betterpvp.combat;

import com.betterpvp.BetterPvP;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.ComboConfig;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.finisher.FinisherManager;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModSounds;
import com.betterpvp.util.ServerScheduler;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Barragem, the glove's combo (v0.3.0, Etapa F; counted in ComboEvents): 7 punches, interruptible.
 * Perk (10 s, one use): the next punch that lands unleashes a barrage on the target:
 * {@code glove.barrageHits} (8) punches in a second, {@code glove.barrageDamage} (30%) of a punch
 * each, through the i-frames and with almost no knockback ({@code glove.barrageKnockback}); the
 * target is slowed while it lasts so it can't get away. While the perk is on, the Soco Pesado
 * pushes less too ({@code glove.perkHeavyKnockback}, in HeavyPunch). RT 40 s.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class Barrage {
    /** The barrage lasts this long; the punches are spread evenly over it. */
    private static final int DURATION_TICKS = 20;

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide() || event.getHealthDamage() <= 0.0F || !GloveMechanics.isPunch(event.getSource())
                || !(event.getSource().getEntity() instanceof ServerPlayer player) || player == target
                || player.getData(ModAttachments.COMBAT).barraging || FinisherManager.isInFinisher(player)
                || !perkWasOn(player)) {
            return;
        }
        if (Combos.useCharge(player, ComboType.GLOVE)) {
            start(player, target);
        }
    }

    /** The perk was already on before this tick (the punch that completes the combo doesn't use it). */
    private static boolean perkWasOn(ServerPlayer player) {
        if (!Combos.isPerkActive(player, ComboType.GLOVE)) {
            return false;
        }
        long start = Combos.data(player).phaseEnd[ComboType.GLOVE.ordinal()] - ComboConfig.get(ComboType.GLOVE).perkTicks().get();
        return start < player.level().getGameTime();
    }

    /** Unleashes the barrage on {@code target}. */
    public static void start(ServerPlayer player, LivingEntity target) {
        int hits = ServerConfig.GLOVE_BARRAGE_HITS.getAsInt();
        // Can't run away mid-barrage.
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, DURATION_TICKS + 4, 3, false, false, true), player);
        ServerLevel level = player.level();
        level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.GLOVE_BARRAGE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        TrainingDummy.annotate(target, Component.translatable("betterpvp.glove.barrage").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        for (int i = 0; i < hits; i++) {
            int index = i;
            ServerScheduler.schedule(1 + Math.round((float) i * DURATION_TICKS / hits), () -> punch(player, target, index));
        }
    }

    /** One punch of the barrage, ignoring the target's i-frames. */
    private static void punch(ServerPlayer player, LivingEntity target, int index) {
        if (!target.isAlive() || target.isRemoved() || player.isRemoved() || !player.isAlive() || player.level() != target.level()
                || FinisherManager.isInFinisher(player) || FinisherManager.isInFinisher(target)) {
            return;
        }
        ServerLevel level = player.level();
        CombatState state = player.getData(ModAttachments.COMBAT);
        float damage = (float) (player.getAttributeValue(Attributes.ATTACK_DAMAGE) * ServerConfig.GLOVE_BARRAGE_DAMAGE.get());
        target.invulnerableTime = 0;
        state.barraging = true;
        try {
            // Hardly any push: the target stays in front of the fists for the whole barrage.
            GloveMechanics.withKnockbackScale(ServerConfig.GLOVE_BARRAGE_KNOCKBACK.get().floatValue(),
                    () -> target.hurtServer(level, player.damageSources().playerAttack(player), damage));
        } finally {
            state.barraging = false;
        }
        target.invulnerableTime = 0;
        player.swing(index % 2 == 0 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, true);
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.5 + 0.1 * (index % 3)), target.getZ(),
                4, 0.25, 0.2, 0.25, 0.3);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), ModSounds.GLOVE_JAB.get(), SoundSource.PLAYERS, 0.8F,
                1.0F + 0.06F * index);
    }

    private Barrage() {}
}
