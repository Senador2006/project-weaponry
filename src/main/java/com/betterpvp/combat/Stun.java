package com.betterpvp.combat;

import com.betterpvp.BetterPvP;
import com.betterpvp.registry.ModAttachments;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Stunned (Quick Swap: Quebra-Guarda and Arpão): for a short time the target can't jump, can't
 * block with a shield and moves very slowly. Server side; the slowness and the jump modifier are
 * synced to players by vanilla (effect and attribute), so their own client obeys too.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class Stun {
    private static final Identifier NO_JUMP = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "stun_no_jump");
    /** Slowness IV: -60% speed. */
    private static final int SLOWNESS_AMPLIFIER = 3;

    /** Stuns {@code target} for {@code ticks} (keeps the longer one if it's already stunned). */
    public static void apply(LivingEntity target, int ticks) {
        if (ticks <= 0 || !(target.level() instanceof ServerLevel level)) {
            return;
        }
        long until = level.getGameTime() + ticks;
        long current = target.hasData(ModAttachments.STUNNED_UNTIL) ? target.getData(ModAttachments.STUNNED_UNTIL) : 0L;
        target.setData(ModAttachments.STUNNED_UNTIL, Math.max(current, until));
        if (target.getUseItem().has(DataComponents.BLOCKS_ATTACKS)) {
            target.stopUsingItem();
        }
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, SLOWNESS_AMPLIFIER, false, true));
        AttributeInstance jump = target.getAttribute(Attributes.JUMP_STRENGTH);
        if (jump != null) {
            jump.removeModifier(NO_JUMP);
            jump.addTransientModifier(new AttributeModifier(NO_JUMP, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(1.05), target.getZ(), 12, 0.3, 0.1, 0.3, 0.05);
        com.betterpvp.dummy.TrainingDummy.annotate(target, net.minecraft.network.chat.Component.translatable("betterpvp.dummy.stunned")
                .withStyle(net.minecraft.ChatFormatting.YELLOW));
    }

    public static boolean isStunned(LivingEntity entity) {
        return entity.hasData(ModAttachments.STUNNED_UNTIL)
                && entity.level().getGameTime() < entity.getData(ModAttachments.STUNNED_UNTIL);
    }

    @SubscribeEvent
    static void onEntityTick(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();
        // hasData first: getData would create the attachment on every entity in the world.
        if (entity.level().isClientSide() || !(entity instanceof LivingEntity living) || !living.hasData(ModAttachments.STUNNED_UNTIL)) {
            return;
        }
        long now = living.level().getGameTime();
        if (living.getData(ModAttachments.STUNNED_UNTIL) == 0L) {
            living.removeData(ModAttachments.STUNNED_UNTIL); // ended last tick; the client already has the 0
            return;
        }
        if (now >= living.getData(ModAttachments.STUNNED_UNTIL) || !living.isAlive()) {
            // 0 first (synced, so the player's client frees the Dash at once); removed on the next tick
            living.setData(ModAttachments.STUNNED_UNTIL, 0L);
            AttributeInstance jump = living.getAttribute(Attributes.JUMP_STRENGTH);
            if (jump != null) {
                jump.removeModifier(NO_JUMP);
            }
            return;
        }
        if (living.getUseItem().has(DataComponents.BLOCKS_ATTACKS)) {
            living.stopUsingItem();
        }
        if (now % 5 == 0 && living.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CRIT, living.getX(), living.getY(1.1), living.getZ(), 3, 0.25, 0.05, 0.25, 0.02);
        }
    }

    /** No raising a shield while stunned. */
    @SubscribeEvent
    static void onUseItemStart(LivingEntityUseItemEvent.Start event) {
        if (event.getItem().has(DataComponents.BLOCKS_ATTACKS) && !event.getEntity().level().isClientSide() && isStunned(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    private Stun() {}
}
