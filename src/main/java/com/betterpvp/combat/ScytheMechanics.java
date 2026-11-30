package com.betterpvp.combat;

import com.betterpvp.BetterPvP;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.ComboConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.finisher.FinisherManager;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Colheita, the scythe's combo (v0.3.0, Etapa D; counted in ComboEvents, uppercuts included): 5
 * hits, interruptible. Perk (10 s, one use): the next scythe hit that lands makes the target bleed
 * (Sangramento). RT 30 s.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class ScytheMechanics {

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide() || event.getHealthDamage() <= 0.0F
                || !(event.getSource().getEntity() instanceof ServerPlayer player) || event.getSource().getDirectEntity() != player
                || player == target || !WeaponRules.isScythe(player.getMainHandItem()) || FinisherManager.isInFinisher(player)
                || !perkWasOn(player)) {
            return;
        }
        if (Combos.useCharge(player, ComboType.SCYTHE)) {
            Bleeding.apply(target, player);
            target.level().playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_CRIT,
                    SoundSource.PLAYERS, 0.8F, 0.6F);
            TrainingDummy.annotate(target, Component.translatable("betterpvp.scythe.harvest").withStyle(ChatFormatting.DARK_RED));
        }
    }

    /**
     * The perk was already on before this tick: the hit that completes the combo starts the perk
     * and must not use it up itself.
     */
    private static boolean perkWasOn(ServerPlayer player) {
        if (!Combos.isPerkActive(player, ComboType.SCYTHE)) {
            return false;
        }
        long start = Combos.data(player).phaseEnd[ComboType.SCYTHE.ordinal()] - ComboConfig.get(ComboType.SCYTHE).perkTicks().get();
        return start < player.level().getGameTime();
    }

    private ScytheMechanics() {}
}
