package com.betterpvp.trim;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Canhão Orbital (v1.3.2; Torre, Moldador, Elevador e Sentinela, all amethyst): marks the block the
 * player looks at (or the ground under the end of their sight) with a red ring and a beam from the
 * sky; after a moment TNT falls on it in rings (64 by default, out to 12 blocks), credited to the player. No price but a long
 * recharge. Whether the explosions break blocks is up to the config.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class OrbitalCannonAbility implements TrimAbility {
    public static final String NAME = "orbital_cannon";
    public static final String ID = BetterPvP.MODID + ":" + NAME;
    /** The tag on its TNT, so the explosion knows whether to keep the blocks. */
    public static final String TNT_TAG = "betterpvp.orbital_tnt";
    private static final int COLOR = 0xE0303A;
    private static final double DROP_HEIGHT = 24.0;
    /** Where each player's strike will fall. */
    private static final Map<UUID, Vec3> TARGETS = new HashMap<>();

    @Override
    public int tier() {
        return 5;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.ORBITAL_CANNON;
    }

    @Override
    public int durationTicks() {
        int ringDelay = ServerConfig.SPEC.isLoaded() ? ServerConfig.ORBITAL_CANNON_RING_DELAY.getAsInt() : 3;
        return delay() + 50 + rings().size() * ringDelay; // the warning, then the TNT falling and going off
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        Vec3 target = aim(player);
        TARGETS.put(player.getUUID(), target);
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 0.6F);
        level.playSound(null, target.x, target.y, target.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.0F, 0.5F);
        mark(level, target);
        if (delay() == 0) {
            fire(player, target);
        }
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        Vec3 target = TARGETS.get(player.getUUID());
        if (target == null) {
            return;
        }
        int delay = delay();
        ServerLevel level = player.level();
        if (age < delay && age % 4 == 0) {
            mark(level, target);
            if (age % 20 == 0) {
                level.playSound(null, target.x, target.y, target.z, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 2.0F, 0.5F + age / (float) Math.max(1, delay));
            }
        } else if (age == delay && delay > 0) {
            fire(player, target);
        }
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        TARGETS.remove(player.getUUID());
    }

    /** The block hit within range, or the ground under the end of the player's sight. */
    public static Vec3 aim(ServerPlayer player) {
        double range = ServerConfig.SPEC.isLoaded() ? ServerConfig.ORBITAL_CANNON_RANGE.get() : 40.0;
        HitResult hit = player.pick(range, 1.0F, false);
        if (hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult block) {
            return Vec3.atBottomCenterOf(block.getBlockPos().above());
        }
        Vec3 end = player.getEyePosition().add(player.getViewVector(1.0F).scale(range));
        int ground = player.level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(end.x), Mth.floor(end.z));
        return new Vec3(end.x, ground, end.z);
    }

    /**
     * Drops the TNT in rings around {@code target}, like the orbital strike cannons: one on the mark,
     * then rings every {@code ringSpacing} blocks out to {@code radius}, with a TNT every
     * {@code ringSpacing} blocks along each. They all fall together, and each ring goes off
     * {@code ringDelayTicks} after the one inside it, so the blast spreads out from the middle.
     */
    public static List<PrimedTnt> fire(ServerPlayer player, Vec3 target) {
        ServerLevel level = player.level();
        double top = Math.min(target.y + DROP_HEIGHT, level.getMaxY() - 1.0);
        List<PrimedTnt> dropped = new ArrayList<>();
        List<double[]> rings = rings();
        int ringDelay = ServerConfig.SPEC.isLoaded() ? ServerConfig.ORBITAL_CANNON_RING_DELAY.getAsInt() : 3;
        for (int ring = 0; ring < rings.size(); ring++) {
            double radius = rings.get(ring)[0];
            int count = (int) rings.get(ring)[1];
            double offset = ring % 2 == 0 ? 0.0 : Math.PI / count; // every other ring turned half a step
            for (int i = 0; i < count; i++) {
                double angle = offset + Math.PI * 2.0 * i / count;
                PrimedTnt tnt = new PrimedTnt(level, target.x + Math.cos(angle) * radius, top, target.z + Math.sin(angle) * radius, player);
                tnt.setDeltaMovement(0.0, -1.6, 0.0); // straight down, no random push
                tnt.setFuse(22 + ring * ringDelay); // it lands, then the rings go off from the middle out
                tnt.addTag(TNT_TAG);
                level.addFreshEntity(tnt);
                dropped.add(tnt);
            }
        }
        level.playSound(null, target.x, target.y, target.z, SoundEvents.TNT_PRIMED, SoundSource.PLAYERS, 4.0F, 0.6F);
        level.playSound(null, target.x, top, target.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 6.0F, 0.5F);
        return dropped;
    }

    /** {radius, TNT} of each ring, from the middle (one TNT) out. */
    public static List<double[]> rings() {
        double radius = ServerConfig.SPEC.isLoaded() ? ServerConfig.ORBITAL_CANNON_RADIUS.get() : 12.0;
        double spacing = ServerConfig.SPEC.isLoaded() ? ServerConfig.ORBITAL_CANNON_RING_SPACING.get() : 3.0;
        int count = Math.max(1, (int) Math.round(radius / spacing));
        List<double[]> rings = new ArrayList<>();
        rings.add(new double[] {0.0, 1});
        for (int k = 1; k <= count; k++) {
            double r = radius * k / count;
            rings.add(new double[] {r, Math.max(6, Math.round(Math.PI * 2.0 * r / spacing))});
        }
        return rings;
    }

    /** The rings in red on the ground (the outer one thicker) and a beam down from the sky. */
    private static void mark(ServerLevel level, Vec3 target) {
        List<double[]> rings = rings();
        for (int ring = 1; ring < rings.size(); ring++) {
            double radius = rings.get(ring)[0];
            boolean outer = ring == rings.size() - 1;
            int points = (int) Math.min(outer ? 140 : 70, radius * (outer ? 8 : 4));
            ParticleBurst burst = ParticleBurst.of(new DustParticleOptions(outer ? COLOR : 0x8A1A20, outer ? 1.8F : 1.0F), 1, 0.0, 0.0, 0.0, 0.0);
            for (int i = 0; i < points; i++) {
                double angle = Math.PI * 2.0 * i / points;
                burst.at(target.x + Math.cos(angle) * radius, target.y + 0.15, target.z + Math.sin(angle) * radius);
            }
            burst.send(level);
        }
        ParticleBurst beam = ParticleBurst.of(ParticleTypes.END_ROD, 1, 0.05, 0.0, 0.05, 0.0);
        for (double y = 0.0; y < DROP_HEIGHT; y += 1.5) {
            beam.at(target.x, target.y + y, target.z);
        }
        beam.send(level);
    }

    public static boolean isOrbitalTnt(Entity entity) {
        return entity instanceof PrimedTnt && entity.entityTags().contains(TNT_TAG);
    }

    /** Its explosions keep the blocks if the config says so. */
    @SubscribeEvent
    static void onDetonate(ExplosionEvent.Detonate event) {
        if (isOrbitalTnt(event.getExplosion().getDirectSourceEntity()) && !breaksBlocks()) {
            event.getAffectedBlocks().clear();
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        TARGETS.clear();
    }

    public static boolean breaksBlocks() {
        return !ServerConfig.SPEC.isLoaded() || ServerConfig.ORBITAL_CANNON_BREAK_BLOCKS.getAsBoolean();
    }

    private static int delay() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.ORBITAL_CANNON_DELAY.getAsInt() : 40;
    }
}
