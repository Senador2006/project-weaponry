package com.betterpvp.gadget;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Enredado (Novelo de Teia, v1.1.0): web around the legs. Slower ({@code webSpeedPenalty}), no
 * jump, and no Dash, Double Jump or Slide ({@code MovementRules}, on both sides: the state is
 * synced). It ends on time, or at once when the target takes a <b>hit</b> (anything with a direct
 * source: an attack or a projectile; the Sangramento's ticks have none, so they don't free it).
 * Bosses ({@link Gadgets#isImmune}) are never held.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class Entangle {
    private static final Identifier SLOW = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "entangled_slow");
    private static final Identifier NO_JUMP = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "entangled_no_jump");
    static final BlockParticleOption WEB = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState());

    public static boolean isEntangled(LivingEntity entity) {
        return entity.hasData(ModAttachments.ENTANGLED_UNTIL)
                && entity.level().getGameTime() < entity.getData(ModAttachments.ENTANGLED_UNTIL);
    }

    /**
     * Entangles {@code target} for the configured time (renews it, never shortens it). False when it
     * can't be held (a boss, a spectator, dead).
     */
    public static boolean apply(LivingEntity target, @Nullable Entity cause) {
        return apply(target, cause, ServerConfig.SPEC.isLoaded() ? ServerConfig.WEB_TICKS.getAsInt() : 40);
    }

    /** Entangles {@code target} for {@code ticks} (the Papel de Teia's short hold, v1.2.0). */
    public static boolean apply(LivingEntity target, @Nullable Entity cause, int ticks) {
        if (!(target.level() instanceof ServerLevel level) || Gadgets.isImmune(target) || target.isSpectator() || !target.isAlive()) {
            return false;
        }
        long until = level.getGameTime() + ticks;
        long current = target.hasData(ModAttachments.ENTANGLED_UNTIL) ? target.getData(ModAttachments.ENTANGLED_UNTIL) : 0L;
        target.setData(ModAttachments.ENTANGLED_UNTIL, Math.max(current, until));
        double penalty = ServerConfig.SPEC.isLoaded() ? ServerConfig.WEB_SPEED_PENALTY.get() : 0.7;
        modify(target.getAttribute(Attributes.MOVEMENT_SPEED), SLOW, -penalty);
        modify(target.getAttribute(Attributes.JUMP_STRENGTH), NO_JUMP, -1.0);
        target.setSprinting(false);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 1.0F, 0.7F);
        burst(level, target, 14);
        TrainingDummy.annotate(target, Component.translatable("betterpvp.web.entangled", String.format("%.1f", ticks / 20.0))
                .withStyle(ChatFormatting.WHITE));
        return true;
    }

    /** Frees {@code target} now (time over, a hit, or death). */
    public static void release(LivingEntity target) {
        // 0 first (synced, so the player's client frees the Dash at once); removed on the next tick
        target.setData(ModAttachments.ENTANGLED_UNTIL, 0L);
        AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(SLOW);
        }
        AttributeInstance jump = target.getAttribute(Attributes.JUMP_STRENGTH);
        if (jump != null) {
            jump.removeModifier(NO_JUMP);
        }
    }

    private static void modify(@Nullable AttributeInstance attribute, Identifier id, double amount) {
        if (attribute != null) {
            attribute.removeModifier(id);
            attribute.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void burst(ServerLevel level, LivingEntity target, int count) {
        ParticleBurst.of(WEB, count, target.getBbWidth() * 0.4, 0.15, target.getBbWidth() * 0.4, 0.0)
                .at(target.getX(), target.getY() + 0.25, target.getZ()).send(level);
    }

    @SubscribeEvent
    static void onEntityTick(EntityTickEvent.Pre event) {
        // hasData first: getData would create the attachment on every entity in the world.
        if (event.getEntity().level().isClientSide() || !(event.getEntity() instanceof LivingEntity living)
                || !living.hasData(ModAttachments.ENTANGLED_UNTIL)) {
            return;
        }
        if (living.getData(ModAttachments.ENTANGLED_UNTIL) == 0L) {
            living.removeData(ModAttachments.ENTANGLED_UNTIL); // released last tick; the client already has the 0
            return;
        }
        if (!isEntangled(living) || !living.isAlive()) {
            release(living);
            return;
        }
        if (living.isSprinting()) {
            living.setSprinting(false);
        }
        if (living.tickCount % 10 == 0 && living.level() instanceof ServerLevel level) {
            burst(level, living, 3); // the web on the legs
        }
    }

    /** A hit cuts the web. */
    @SubscribeEvent
    static void onDamaged(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (!victim.level().isClientSide() && event.getHealthDamage() > 0.0F && event.getSource().getDirectEntity() != null
                && victim.hasData(ModAttachments.ENTANGLED_UNTIL)) {
            release(victim);
            victim.level().playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.SHEARS_SNIP, SoundSource.PLAYERS, 0.8F, 1.0F);
        }
    }

    private Entangle() {}
}
