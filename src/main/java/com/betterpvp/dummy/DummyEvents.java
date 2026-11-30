package com.betterpvp.dummy;

import com.betterpvp.BetterPvP;

import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;

/**
 * Feeds the training dummy what it can't see from its own hurt code: the attacker's attack
 * charge (read before the attack resets it), whether the hit was a crit, and the final damage
 * after armor.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class DummyEvents {

    /** Lowest priority: other mods' changes (e.g. a carried-over swap charge) come first. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onAttack(AttackEntityEvent event) {
        if (!event.isCanceled() && event.getTarget() instanceof TrainingDummy dummy && !dummy.level().isClientSide()) {
            dummy.captureAttack(event.getEntity(), event.getEntity().getAttackStrengthScale(0.5F));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onCrit(CriticalHitEvent event) {
        if (event.getTarget() instanceof TrainingDummy dummy && !dummy.level().isClientSide()) {
            dummy.captureCrit(event.isCriticalHit());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof TrainingDummy dummy && !dummy.level().isClientSide()) {
            dummy.captureDealt(event.getInflictedDamage());
        }
    }

    private DummyEvents() {}
}
