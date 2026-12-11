package com.betterpvp.trim;

import java.util.UUID;

import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

/**
 * A copy of the Piada Mortal's player (v1.3.2): a vanilla mannequin (so every client draws it,
 * with the player's skin, armor and items, and no "Mannequin" label) that runs off in a straight
 * line. It can't be hurt: whoever hits it gets confetti in the face, Blindness, and loses some
 * health to the player; then it vanishes. It is never saved, and it goes away on its own.
 */
public final class ClownDecoy extends Mannequin {
    private static final int[] CONFETTI = {0xE53935, 0xFDD835, 0x1E88E5, 0x43A047, 0xFFFFFF};
    private final UUID owner;
    private final Vec3 run;
    private int life;

    public ClownDecoy(ServerPlayer owner, Vec3 run, int life) {
        super(owner.level());
        this.owner = owner.getUUID();
        this.run = run;
        this.life = life;
        CompoundTag look = new CompoundTag();
        look.putBoolean("hide_description", true);
        this.readAdditionalSaveData(TagValueInput.create(ProblemReporter.DISCARDING, owner.level().registryAccess(), look));
        this.applyImplicitComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(owner.getGameProfile()));
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setItemSlot(slot, owner.getItemBySlot(slot).copy());
        }
        this.snapTo(owner.getX(), owner.getY(), owner.getZ(), (float) (Mth.atan2(run.z, run.x) * Mth.RAD_TO_DEG) - 90.0F, 0.0F);
        this.setYHeadRot(this.getYRot());
        this.setYBodyRot(this.getYRot());
    }

    public UUID owner() {
        return owner;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(owner);
        if (--life <= 0 || player == null || !player.isAlive()) {
            poof(level);
            return;
        }
        // running, with gravity; a wall in front: a hop over it
        Vec3 motion = this.getDeltaMovement();
        this.setDeltaMovement(run.x, this.horizontalCollision && this.onGround() ? 0.42 : motion.y, run.z);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(owner);
        if (source.getEntity() instanceof LivingEntity attacker && attacker != player && player != null) {
            prank(level, player, attacker);
            poof(level);
        }
        return false;
    }

    /** Confetti, Blindness, and some of the attacker's health for the player (the Lifesteal). */
    private void prank(ServerLevel level, ServerPlayer player, LivingEntity attacker) {
        int blindness = ServerConfig.SPEC.isLoaded() ? ServerConfig.DEADLY_JOKE_BLINDNESS.getAsInt() : 60;
        float drain = ServerConfig.SPEC.isLoaded() ? ServerConfig.DEADLY_JOKE_DRAIN.get().floatValue() : 1.0F;
        if (blindness > 0) {
            attacker.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, blindness, 0, false, true, true), player);
        }
        if (drain > 0.0F) {
            attacker.invulnerableTime = 0;
            attacker.hurtServer(level, player.damageSources().indirectMagic(this, player), drain);
            player.heal(drain);
        }
        for (int color : CONFETTI) {
            ParticleBurst.of(new DustParticleOptions(color, 1.2F), 8, 0.4, 0.4, 0.4, 0.0).at(attacker.getX(), attacker.getEyeY(), attacker.getZ()).send(level);
        }
        level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(), SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.PLAYERS, 1.0F, 1.2F);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 1.0F, 0.5F);
        TrainingDummy.annotate(attacker, Component.translatable("betterpvp.trim.deadly_joke.pranked").withStyle(ChatFormatting.RED));
    }

    /** Gone in a puff of confetti. */
    public void poof(ServerLevel level) {
        level.sendParticles(ParticleTypes.FIREWORK, getX(), getY(0.6), getZ(), 20, 0.3, 0.5, 0.3, 0.1);
        level.sendParticles(ParticleTypes.POOF, getX(), getY(0.5), getZ(), 8, 0.3, 0.5, 0.3, 0.02);
        this.discard();
    }

    @Override
    public void die(DamageSource source) {
        if (this.level() instanceof ServerLevel level) {
            poof(level);
        }
    }

    @Override
    protected void dropEquipment(ServerLevel level) {
        // copies: nothing to drop
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
