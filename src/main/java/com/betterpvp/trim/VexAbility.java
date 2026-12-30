package com.betterpvp.trim;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Vex (tier II — woodland mansions, the Evoker): "Invocar Vexes". {@code vex.count} allied vexes
 * for {@code vex.durationTicks}, each hitting once a second ({@code vex.attackIntervalTicks}). They go for the player's target (the last one it hit or that hit
 * it), fly through walls, never turn on the player or its allies, and hit players for half. Pressure:
 * the enemy has to split its attention. They vanish when it ends, and are never saved.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class VexAbility implements TrimAbility {
    /** Tag on a summoned vex, so one saved by accident (chunk unloaded) is removed when it loads. */
    public static final String TAG = "betterpvp.trim_vex";
    /** How long after a hit the player's last target / attacker still counts. */
    private static final int TARGET_MEMORY = 200;
    private static final double TARGET_RANGE = 24.0;

    /** Summoned vex (entity UUID) → who summoned it. Server only, few at a time. */
    private static final Map<UUID, UUID> SUMMONERS = new HashMap<>();
    /** Summoned vex (entity UUID) → the game time it may hit again ({@code vex.attackIntervalTicks}). */
    private static final Map<UUID, Long> NEXT_ATTACK = new HashMap<>();

    private static final int SPIRIT = 0x9CC2EC;

    @Override
    public int tier() {
        return 2;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_SUMMON;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.GHOST;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.VEX;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.VEX_DURATION.getAsInt() : 300;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        ServerLevel level = player.level();
        int count = ServerConfig.SPEC.isLoaded() ? ServerConfig.VEX_COUNT.getAsInt() : 6;
        for (int i = 0; i < count; i++) {
            Vex vex = EntityTypes.VEX.create(level, EntitySpawnReason.MOB_SUMMONED);
            if (vex == null) {
                continue;
            }
            double angle = Math.PI * 2.0 * i / count;
            Vec3 at = player.position().add(Math.cos(angle) * 1.2, 1.2, Math.sin(angle) * 1.2);
            vex.snapTo(at.x, at.y, at.z, player.getYRot(), 0.0F);
            vex.setBoundOrigin(player.blockPosition());
            vex.setLimitedLife(durationTicks() + 20); // vanilla's own timer, in case it outlives the ability
            vex.addTag(TAG);
            SUMMONERS.put(vex.getUUID(), player.getUUID());
            if (level.addFreshEntity(vex)) {
                state.touched.add(vex.getId());
                TrimVisuals.flames(level, at, 8, 0.25, 0.3, SPIRIT, 0.22);
                TrimVisuals.motes(level, at, 5, 0.3, 0.3, 0xFFFFFF, 0.08);
            } else {
                SUMMONERS.remove(vex.getUUID());
            }
        }
        if (state.touched.isEmpty()) {
            return false; // nothing came (peaceful): no recharge spent
        }
        LegendaryEffects.shockRing(level, player.position(), 2.8, SPIRIT, 0);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        ServerLevel level = player.level();
        boolean retarget = age % 5 == 0;
        LivingEntity target = retarget ? targetOf(player) : null;
        boolean anyAlive = false;
        for (int id : state.touched) {
            if (!(level.getEntity(id) instanceof Vex vex) || !vex.isAlive()) {
                continue;
            }
            anyAlive = true;
            if (retarget) {
                vex.setBoundOrigin(player.blockPosition().above());
                if (target != null && vex.getTarget() != target) {
                    vex.setTarget(target);
                } else if (target == null && vex.getTarget() != null && !TrimTargets.isEnemy(player, vex.getTarget())) {
                    vex.setTarget(null);
                }
            }
            charge(level, vex);
        }
        if (retarget && !anyAlive) {
            state.finished = true; // all killed: the recharge starts now
        }
    }

    /**
     * The vanilla vex only charges again after drifting 2 blocks away and a dice roll, so its next
     * hit can take seconds. A trim vex whose interval is over flies straight at its target and hits
     * on contact; the interval itself is kept in {@link #onIncomingDamage}, for vanilla's hits too.
     */
    private static void charge(ServerLevel level, Vex vex) {
        LivingEntity target = vex.getTarget();
        if (target == null || !target.isAlive() || level.getGameTime() < NEXT_ATTACK.getOrDefault(vex.getUUID(), 0L)) {
            return;
        }
        if (vex.getBoundingBox().inflate(0.2).intersects(target.getBoundingBox())) {
            vex.doHurtTarget(level, target);
            vex.setIsCharging(false);
            return;
        }
        Vec3 eyes = target.getEyePosition();
        vex.getMoveControl().setWantedPosition(eyes.x, eyes.y, eyes.z, 1.0);
        if (!vex.isCharging()) {
            vex.setIsCharging(true);
            vex.playSound(SoundEvents.VEX_CHARGE, 1.0F, 1.0F);
        }
    }

    private static int attackInterval() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.VEX_ATTACK_INTERVAL.getAsInt() : 20;
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        ServerLevel level = player.level();
        for (int id : state.touched) {
            if (level.getEntity(id) instanceof Vex vex) {
                ParticleBurst.of(ParticleTypes.POOF, 6, 0.2, 0.2, 0.2, 0.02).at(vex.getX(), vex.getY(0.5), vex.getZ()).send(level);
                SUMMONERS.remove(vex.getUUID());
                NEXT_ATTACK.remove(vex.getUUID());
                vex.discard();
            }
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.VEX_DEATH, SoundSource.PLAYERS, 0.6F, 1.2F);
    }

    /** The player's target: who it hit last, or else who hit it last, if still an enemy close by. */
    public static @Nullable LivingEntity targetOf(ServerPlayer player) {
        int now = player.tickCount;
        LivingEntity hit = player.getLastHurtMob();
        if (hit != null && now - player.getLastHurtMobTimestamp() <= TARGET_MEMORY && valid(player, hit)) {
            return hit;
        }
        LivingEntity attacker = player.getLastHurtByMob();
        if (attacker != null && now - player.getLastHurtByMobTimestamp() <= TARGET_MEMORY && valid(player, attacker)) {
            return attacker;
        }
        return null;
    }

    private static boolean valid(ServerPlayer player, LivingEntity target) {
        return TrimTargets.isEnemy(player, target) && target.distanceToSqr(player) <= TARGET_RANGE * TARGET_RANGE;
    }

    /** Who summoned {@code entity}, if it is a trim vex. */
    public static @Nullable UUID summoner(Entity entity) {
        return SUMMONERS.isEmpty() ? null : SUMMONERS.get(entity.getUUID());
    }

    /** Whether {@code entity} is a vex {@code player} summoned. */
    public static boolean isSummonedBy(Entity entity, Player player) {
        return player.getUUID().equals(summoner(entity));
    }

    /** A trim vex never picks its summoner, the summoner's allies or another of its vexes. */
    @SubscribeEvent
    static void onChangeTarget(LivingChangeTargetEvent event) {
        UUID owner = summoner(event.getEntity());
        LivingEntity target = event.getNewAboutToBeSetTarget();
        if (owner == null || target == null || !(event.getEntity().level() instanceof ServerLevel level)) {
            return;
        }
        Player summoner = level.getPlayerByUUID(owner);
        if (summoner == null || !TrimTargets.isEnemy(summoner, target)) {
            event.setCanceled(true);
        }
    }

    /** A trim vex hits players for {@code playerDamageMultiplier}, and never its summoner's side. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        Entity attacker = event.getSource().getEntity();
        UUID owner = attacker == null ? null : summoner(attacker);
        if (owner == null || !(event.getEntity().level() instanceof ServerLevel level)) {
            return;
        }
        Player summoner = level.getPlayerByUUID(owner);
        if (summoner == null || !TrimTargets.isEnemy(summoner, event.getEntity())) {
            event.setCanceled(true);
            return;
        }
        // one hit per interval, whether it came from the charge above or from vanilla's own goal
        long now = level.getGameTime();
        if (now < NEXT_ATTACK.getOrDefault(attacker.getUUID(), 0L)) {
            event.setCanceled(true);
            return;
        }
        NEXT_ATTACK.put(attacker.getUUID(), now + attackInterval());
        if (attacker instanceof Vex vex) {
            vex.setIsCharging(false);
        }
        if (event.getEntity() instanceof Player) {
            event.setAmount((float) (event.getAmount() * (ServerConfig.SPEC.isLoaded() ? ServerConfig.VEX_PLAYER_DAMAGE.get() : 0.5)));
        }
    }

    /** A trim vex loaded from disk (its chunk was saved while it lived) has no summoner any more: gone. */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity() instanceof Vex vex && vex.entityTags().contains(TAG)
                && !SUMMONERS.containsKey(vex.getUUID())) {
            event.setCanceled(true);
        }
    }

    /** A trim vex gone for good (killed, timed out, discarded): forget it. */
    @SubscribeEvent
    static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof Vex vex && vex.isRemoved() && vex.getRemovalReason() != null
                && vex.getRemovalReason().shouldDestroy()) {
            SUMMONERS.remove(vex.getUUID());
            NEXT_ATTACK.remove(vex.getUUID());
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        SUMMONERS.clear();
        NEXT_ATTACK.clear();
    }
}
