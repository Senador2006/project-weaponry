package com.betterpvp.trim;

import org.jspecify.annotations.Nullable;

import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Olho (Eye, tier II — strongholds, the Eye of Ender): a steady <b>laser</b> where the player
 * looks, for {@code eye.durationTicks}, up to {@code eye.range} and stopping at the first solid
 * block. Every half second it hits the first enemy on the line: a little damage and
 * {@code durabilityPerHit} off <b>each armor piece</b> (Unbreaking and Mending work as always). A
 * shield raised towards the beam takes the wear instead, and no damage. The player gets Slowness VI
 * meanwhile: step out of the line, put a block in the way, or raise a shield.
 */
public final class EyeAbility implements TrimAbility {
    private static final int HIT_EVERY = 10;
    private static final int BEAM_COLOR = 0xB24CFF;

    @Override
    public int tier() {
        return 2;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_POINT;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.EYE;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.EYE;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.EYE_DURATION.getAsInt() : 200;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        TrimEffects.give(player, MobEffects.SLOWNESS, slownessLevel(), durationTicks());
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDER_EYE_LAUNCH, SoundSource.PLAYERS, 1.2F, 0.6F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GUARDIAN_ATTACK, SoundSource.PLAYERS, 0.8F, 1.4F);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        ServerLevel level = player.level();
        Beam beam = trace(player);
        if (age % 2 == 0) {
            draw(level, hand(player), beam.end());
        }
        if (age % HIT_EVERY == 0 && beam.target() != null) {
            hit(player, beam.target());
        }
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        TrimEffects.takeBack(player, MobEffects.SLOWNESS, slownessLevel(), state.activeEnd - player.level().getGameTime());
    }

    /** Where the beam ends and the enemy it hits first (null if none). */
    public record Beam(Vec3 end, @Nullable LivingEntity target) {}

    /** The beam from {@code player}'s eyes along its look, to the first block or enemy. */
    public static Beam trace(ServerPlayer player) {
        ServerLevel level = player.level();
        double range = ServerConfig.SPEC.isLoaded() ? ServerConfig.EYE_RANGE.get() : 16.0;
        Vec3 from = player.getEyePosition();
        Vec3 to = from.add(player.getLookAngle().scale(range));
        BlockHitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (block.getType() != HitResult.Type.MISS) {
            to = block.getLocation();
        }
        LivingEntity target = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1.0),
                e -> TrimTargets.isEnemy(player, e))) {
            var hit = candidate.getBoundingBox().inflate(0.3).clip(from, to);
            if (hit.isPresent() && from.distanceToSqr(hit.get()) < best) {
                best = from.distanceToSqr(hit.get());
                target = candidate;
            }
        }
        return new Beam(target == null ? to : from.add(to.subtract(from).normalize().scale(Math.sqrt(best))), target);
    }

    /** One hit of the beam: damage and wear, or only wear on a shield raised towards it. */
    public static void hit(ServerPlayer player, LivingEntity target) {
        ServerLevel level = player.level();
        int wear = ServerConfig.SPEC.isLoaded() ? ServerConfig.EYE_DURABILITY_PER_HIT.getAsInt() : 6;
        ItemStack shield = target.getItemBlockingWith();
        Vec3 toPlayer = player.position().subtract(target.position());
        boolean blocked = shield != null && target.getViewVector(1.0F).dot(new Vec3(toPlayer.x, 0.0, toPlayer.z).normalize()) > 0.0;
        if (blocked) {
            if (wear > 0) {
                InteractionHand hand = target.getUsedItemHand();
                shield.hurtAndBreak(wear, target, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            }
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8F, 1.3F);
            TrainingDummy.annotate(target, Component.translatable("betterpvp.trim.eye.blocked", wear).withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            float damage = (float) ((ServerConfig.SPEC.isLoaded() ? ServerConfig.EYE_DAMAGE_PER_SECOND.get() : 4.0) * HIT_EVERY / 20.0);
            if (damage > 0.0F) {
                target.hurtServer(level, player.damageSources().indirectMagic(player, player), damage);
            }
            if (wear > 0) {
                for (EquipmentSlot slot : TrimSets.ARMOR) {
                    ItemStack piece = target.getItemBySlot(slot);
                    if (!piece.isEmpty() && piece.isDamageableItem()) {
                        piece.hurtAndBreak(wear, target, slot);
                    }
                }
            }
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1.0F, 0.8F);
            TrainingDummy.annotate(target, Component.translatable("betterpvp.trim.eye.hit", wear).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        TrimVisuals.burst(level, target, 12, BEAM_COLOR, 0.1, 0.18);
    }

    /** Where the beam leaves from: the hand raised in front, out of the way of the player's own aim. */
    private static Vec3 hand(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 right = Vec3.directionFromRotation(0.0F, player.getYRot() + 90.0F);
        return player.getEyePosition().add(look.scale(0.7)).add(right.scale(0.32)).add(0.0, -0.36, 0.0);
    }

    /** The purple beam, thick and thin in turns, and a swirl of portal where it ends. */
    private static void draw(ServerLevel level, Vec3 from, Vec3 to) {
        TrimVisuals.ray(level, from, to, BEAM_COLOR, level.getGameTime() % 4 < 2 ? 0.2 : 0.14, 4);
        TrimVisuals.motes(level, to, 3, 0.15, 0.15, TrimVisuals.paler(BEAM_COLOR, 0.4), 0.09);
        ParticleBurst.of(ParticleTypes.REVERSE_PORTAL, 2, 0.1, 0.1, 0.1, 0.05).at(to.x, to.y, to.z).send(level);
    }

    private static int slownessLevel() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.EYE_SLOWNESS_LEVEL.getAsInt() : 6;
    }
}
