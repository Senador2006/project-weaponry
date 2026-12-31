package com.betterpvp.combat;

import java.util.ArrayList;
import java.util.List;

import com.betterpvp.BetterPvP;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.item.SonicCrossbowItem;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.PlaneParticleOptions;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModParticles;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Besta Sônica (v0.4.0), everything but the item ({@link SonicCrossbowItem}):
 *
 * <ul>
 * <li><b>Onda sônica</b>: when it's ready, the next shot is a sonic wave instead of its arrows. The
 * wave goes {@code sonicCrossbow.waveRange} blocks straight where the arrow was going, <b>through
 * blocks and enemies</b>, and deals {@code sonicCrossbow.waveDamage} of true damage (no armor,
 * Protection nor shield; {@code betterpvp:sonic_wave}) with a strong push, like the Warden's. Then
 * it recharges ({@code sonicCrossbow.waveCooldownTicks}); the shots in between are normal arrows.</li>
 * <li><b>Combo</b> ({@link ComboType#SONIC_CROSSBOW}, interruptible): its arrows that hit (through
 * {@code ComboEvents.arrowCombo}, which also resets it on a miss) and its waves that hit anyone, 1
 * per wave.</li>
 * <li><b>Perk</b> (one use): the next shot fires three waves in a fan, whether the wave is ready or
 * not (it doesn't use the wave's recharge).</li>
 * <li><b>No finisher</b>, like every special weapon.</li>
 * </ul>
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class SonicCrossbow {
    public static final ResourceKey<DamageType> WAVE_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(BetterPvP.MODID, "sonic_wave"));
    /** Half the wave's thickness, in blocks (a bit wider than an arrow). */
    private static final double WAVE_RADIUS = 0.6;

    public static boolean isSonicCrossbow(ItemStack stack) {
        return stack != null && stack.getItem() instanceof SonicCrossbowItem;
    }

    public static boolean holds(Player player) {
        return isSonicCrossbow(player.getMainHandItem()) || isSonicCrossbow(player.getOffhandItem());
    }

    /** Whether the next shot of {@code player} is a wave (both sides read the synced cooldown only on the server). */
    public static boolean waveReady(Player player) {
        return player.level().getGameTime() >= player.getData(ModAttachments.COMBAT).sonicReadyAt;
    }

    // ------------------------------------------------------------------ the shot

    /**
     * An arrow shot by the Besta Sônica joins the world: with the wave ready (or the perk on) it
     * doesn't, and a wave goes in its place. The other arrows of the same volley (Multishot) are
     * dropped too: one volley, one wave (or one fan).
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || event.getLevel().isClientSide()
                || !(event.getEntity() instanceof AbstractArrow arrow) || arrow instanceof ThrownTrident
                || !(arrow.getOwner() instanceof ServerPlayer shooter) || !isSonicCrossbow(arrow.getWeaponItem())) {
            return;
        }
        CombatState state = shooter.getData(ModAttachments.COMBAT);
        long now = shooter.level().getGameTime();
        if (state.sonicShotTick == now) {
            event.setCanceled(true); // the rest of a volley that already became a wave
            return;
        }
        Vec3 dir = arrow.getDeltaMovement().lengthSqr() > 1.0E-6 ? arrow.getDeltaMovement().normalize() : shooter.getViewVector(1.0F);
        if (Combos.useCharge(shooter, ComboType.SONIC_CROSSBOW)) {
            state.sonicShotTick = now;
            event.setCanceled(true);
            fan(shooter, dir);
        } else if (now >= state.sonicReadyAt) {
            state.sonicShotTick = now;
            state.sonicReadyAt = now + ServerConfig.SONIC_WAVE_COOLDOWN.getAsInt();
            state.sonicReadyNoticed = false;
            event.setCanceled(true);
            LivingEntity first = wave(shooter, dir);
            if (first != null) {
                countWave(shooter, first);
            }
        }
    }

    /** The perk: three waves, the middle one where the arrow was going. They count nothing (perk). */
    public static void fan(ServerPlayer shooter, Vec3 dir) {
        double angle = Math.toRadians(ServerConfig.SONIC_FAN_ANGLE.get());
        for (int i = -1; i <= 1; i++) {
            wave(shooter, dir.yRot((float) (angle * i)));
        }
    }

    private static void countWave(ServerPlayer shooter, LivingEntity target) {
        if (Combos.isPerkActive(shooter, ComboType.SONIC_CROSSBOW)) {
            return;
        }
        Combos.hit(shooter, ComboType.SONIC_CROSSBOW, target);
        if (Combos.isPerkActive(shooter, ComboType.SONIC_CROSSBOW)) {
            shooter.sendOverlayMessage(Component.translatable("betterpvp.sonic_crossbow.perk").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
        }
    }

    /**
     * A sonic wave from {@code shooter}'s eyes along {@code dir}: through blocks, hitting every enemy
     * on its way once. Returns the first enemy it hurt (null: nobody).
     */
    public static LivingEntity wave(ServerPlayer shooter, Vec3 dir) {
        ServerLevel level = shooter.level();
        double range = ServerConfig.SONIC_WAVE_RANGE.get();
        Vec3 direction = dir.normalize();
        Vec3 start = shooter.getEyePosition().add(0.0, -0.1, 0.0);
        Vec3 end = start.add(direction.scale(range));
        // Rings across the path, wider the farther, opening one after the other; the first is past the shooter's face.
        ParticleBurst beam = ParticleBurst.of(PlaneParticleOptions.across(ModParticles.SONIC_RING.get(), direction, WAVE_RADIUS + 0.7),
                0, 0.0, 0.0, 0.0, 1.0);
        for (double d = 1.6; d <= range; d += 1.3) {
            beam.at(start.x + direction.x * d, start.y + direction.y * d, start.z + direction.z * d, d * 0.35, 0.45 + 0.55 * d / range, 0.0);
        }
        beam.send(level);
        level.playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 2.0F, 1.2F);

        List<LivingEntity> hit = new ArrayList<>();
        AABB area = new AABB(start, end).inflate(WAVE_RADIUS + 1.0);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != shooter && e.isAlive() && !e.isSpectator()
                && !shooter.isAlliedTo(e) && !(e instanceof ArmorStand stand && stand.isMarker()))) {
            if (target.getBoundingBox().inflate(WAVE_RADIUS).contains(start) || target.getBoundingBox().inflate(WAVE_RADIUS).clip(start, end).isPresent()) {
                hit.add(target);
            }
        }
        DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(WAVE_DAMAGE),
                null, shooter, start);
        float damage = ServerConfig.SONIC_WAVE_DAMAGE.get().floatValue();
        double push = ServerConfig.SONIC_WAVE_KNOCKBACK.get();
        LivingEntity first = null;
        for (LivingEntity target : hit) {
            if (damage > 0.0F && target.hurtServer(level, source, damage)) {
                first = first == null ? target : first;
                // It rings through whoever it hits.
                LegendaryEffects.plane(level, PlaneParticleOptions.across(ModParticles.SONIC_RING.get(), direction, 1.5),
                        target.getBoundingBox().getCenter(), target.distanceTo(shooter) * 0.35, 1.0, 0.0);
                level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, target.getX(), target.getY(0.5), target.getZ(), 8, 0.3, 0.4, 0.3, 0.06);
                TrainingDummy.annotate(target, Component.translatable("betterpvp.sonic_crossbow.wave").withStyle(ChatFormatting.DARK_AQUA));
            }
            double resist = 1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
            if (resist > 0.0 && push > 0.0) {
                Vec3 flat = new Vec3(direction.x, 0.0, direction.z);
                flat = flat.lengthSqr() > 1.0E-6 ? flat.normalize() : Vec3.ZERO;
                target.push(flat.x * push * resist, 0.5 * resist, flat.z * push * resist);
                target.hurtMarked = true;
            }
        }
        return first;
    }

    // ------------------------------------------------------------------ ready again

    /** Tells the holder when the wave is ready again. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        CombatState state = player.getData(ModAttachments.COMBAT);
        if (state.sonicReadyNoticed || !waveReady(player)) {
            return;
        }
        state.sonicReadyNoticed = true;
        if (holds(player)) {
            player.sendOverlayMessage(Component.translatable("betterpvp.sonic_crossbow.ready").withStyle(ChatFormatting.DARK_AQUA));
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SCULK_CLICKING, SoundSource.PLAYERS, 0.8F, 1.2F);
        }
    }

    private SonicCrossbow() {}
}
