package com.betterpvp.client.finisher;

import com.betterpvp.registry.ModSounds;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.PoseStack;
import com.betterpvp.finisher.AxeFinisherTimeline;
import com.betterpvp.finisher.MaceFinisherTimeline;
import com.betterpvp.finisher.BowFinisherTimeline;
import com.betterpvp.finisher.CartFinisherTimeline;
import com.betterpvp.finisher.TridentFinisherTimeline;
import com.betterpvp.finisher.CrossbowFinisherTimeline;
import com.betterpvp.finisher.SpearFinisherTimeline;
import com.betterpvp.finisher.StabFinisherTimeline;
import com.betterpvp.finisher.GuardianFinisherTimeline;
import com.betterpvp.finisher.BulwarkFinisherTimeline;
import com.betterpvp.finisher.MaceChainFinisherTimeline;
import com.betterpvp.finisher.DaggerFinisherTimeline;
import com.betterpvp.finisher.ScytheFinisherTimeline;
import com.betterpvp.finisher.GloveFinisherTimeline;
import com.betterpvp.finisher.KatanaFinisherTimeline;
import com.betterpvp.finisher.StaffFinisherTimeline;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.betterpvp.BetterPvP;
import com.betterpvp.client.animation.ModAnimations;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.finisher.FinisherManager;
import com.betterpvp.finisher.Cinema;
import com.betterpvp.finisher.DualFinisherTimeline;
import com.betterpvp.finisher.FinisherTimeline;
import com.betterpvp.finisher.FinisherTimeline.CameraShot;
import com.betterpvp.finisher.FinisherTimeline.Pose;
import com.betterpvp.finisher.FinisherType;
import com.betterpvp.finisher.SwordFinisherTimeline;
import com.betterpvp.network.FinisherPayload;

import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.util.Mth;
import net.minecraft.util.TriState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Client side of the finisher cutscene. Every client that knows about a finisher places the two
 * actors along the shared script and plays their animations/sounds; the attacker's and the
 * target's own clients also take over the camera (an invisible Marker entity moved shot by shot),
 * hide the HUD, add cinema bars and the black screen.
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class FinisherClient {
    private static final Identifier OVERLAY = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "finisher_overlay");
    /** Height of each cinema bar, as a fraction of the screen. */
    private static final float BAR_FRACTION = 0.11F;
    /** If the end message never arrives, give up this many ticks after the script ends. */
    private static final int SAFETY_TICKS = 40;

    private static final Map<Integer, Active> ACTIVE = new HashMap<>();
    /** Entities whose head an axe finisher put in the ground → game time of the impact. */
    private static final Map<Integer, Long> BURIED = new HashMap<>();
    private static final int BURIED_TICKS = 40;
    private static Active cinematic;
    /** The finisher (and its tick) whose events are running, for the shared effects of a blow. */
    private static Active scripted;
    private static int scriptedTick;
    /** The camera leaves the attacker's eyes and flies to the first shot in this many ticks. */
    private static final float OPENING_TICKS = 7.0F;
    private static final float EYES_FOV = 70.0F;
    /** Game time the black screen started fading out (after a cutscene), or -1. */
    private static long fadeStart = -1;
    private static int fadeTicks;
    private static final Identifier INVERT = Identifier.withDefaultNamespace("invert");
    private static boolean inverted;

    private static final class Active {
        final int attackerId;
        final int targetId;
        final FinisherType type;
        final FinisherTimeline timeline;
        final long start;
        int lastTick = -1;
        int lastScene = -1;
        Marker camera;
        CameraType previousCameraType;
        Component previousName;
        boolean previousNameVisible;
        boolean renamed;
        /** Whether we forced the attacker into crouching (to undo it). */
        boolean crouched;
        /** Client-only scenery entities (arrow, TNT minecart) by prop slot. */
        final Map<Integer, Entity> props = new HashMap<>();

        Active(FinisherPayload payload) {
            this.attackerId = payload.attackerId();
            this.targetId = payload.targetId();
            this.type = FinisherType.byId(payload.finisherType());
            this.timeline = FinisherTimeline.create(type, payload.anchor(), payload.yaw(), payload.targetPos(), payload.propOrigin());
            this.start = payload.startTime();
        }

        float time(ClientLevel level, float partialTick) {
            return level.getGameTime() - start + partialTick;
        }
    }

    // ------------------------------------------------------------------ start / end

    public static void handle(FinisherPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }
        if (!payload.start()) {
            Active active = ACTIVE.get(payload.attackerId());
            if (active != null) {
                end(active);
            }
            return;
        }
        Active previous = ACTIVE.remove(payload.attackerId());
        if (previous != null) {
            end(previous);
        }
        Active active = new Active(payload);
        ACTIVE.put(active.attackerId, active);
        int me = minecraft.player.getId();
        if (me == active.attackerId || me == active.targetId) {
            startCinematic(minecraft, active);
        }
    }

    private static void startCinematic(Minecraft minecraft, Active active) {
        if (cinematic != null) {
            stopCinematic(minecraft, cinematic);
        }
        cinematic = active;
        fadeStart = -1;
        active.previousCameraType = minecraft.options.getCameraType();
        minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        active.camera = new Marker(EntityTypes.MARKER, minecraft.level);
        moveCamera(active, 0.0F, true);
        minecraft.setCameraEntity(active.camera);
        cutEyeHeight(minecraft, 0.0F);
    }

    /** The camera drifts from the last entity's eye height to the new one's: a cutscene cuts instead. */
    private static void cutEyeHeight(Minecraft minecraft, float height) {
        net.minecraft.client.Camera camera = minecraft.gameRenderer.mainCamera();
        camera.eyeHeight = height;
        camera.eyeHeightOld = height;
    }

    private static void stopCinematic(Minecraft minecraft, Active active) {
        if (cinematic != active) {
            return;
        }
        cinematic = null;
        setInverted(minecraft, false);
        if (minecraft.player != null) {
            minecraft.setCameraEntity(minecraft.player);
            cutEyeHeight(minecraft, minecraft.player.getEyeHeight());
        }
        if (active.previousCameraType != null) {
            minecraft.options.setCameraType(active.previousCameraType);
        }
        fadeTicks = active.timeline.fadeOutTicks();
        fadeStart = fadeTicks > 0 && minecraft.level != null ? minecraft.level.getGameTime() : -1;
    }

    private static void end(Active active) {
        ACTIVE.remove(active.attackerId);
        Impact.forget(active.targetId);
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null) {
            removeProps(minecraft.level, active);
        }
        stopCinematic(minecraft, active);
        restoreName(minecraft, active);
        if (minecraft.level != null) {
            if (minecraft.level.getEntity(active.attackerId) instanceof Player attacker) {
                ModAnimations.stop(attacker);
                if (active.crouched) {
                    attacker.setForcedPose(null);
                }
            }
            if (minecraft.level.getEntity(active.targetId) instanceof Avatar target) {
                ModAnimations.stop(target);
            }
        }
    }

    /** True while the local player is in a finisher cutscene (inputs and abilities are locked). */
    public static boolean isLocalCinematic() {
        return cinematic != null;
    }

    // ------------------------------------------------------------------ tick: script events + camera

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        if (!ACTIVE.isEmpty()) {
            List<Active> expired = new ArrayList<>();
            for (Active active : ACTIVE.values()) {
                int t = (int) (level.getGameTime() - active.start);
                for (int k = active.lastTick + 1; k <= t; k++) {
                    scriptEvent(minecraft, level, active, k);
                }
                active.lastTick = Math.max(active.lastTick, t);
                updateProps(level, active, t);
                if (t >= active.timeline.end() + SAFETY_TICKS) {
                    expired.add(active);
                } else if (t >= active.timeline.end() && cinematic == active) {
                    stopCinematic(minecraft, active); // back to the game right on time
                }
                if (cinematic == active) {
                    moveCamera(active, t, false);
                }
            }
            expired.forEach(FinisherClient::end);
        }
        if (!BURIED.isEmpty()) {
            BURIED.entrySet().removeIf(entry -> level.getGameTime() - entry.getValue() > BURIED_TICKS
                    || level.getEntity(entry.getKey()) == null);
        }
        markFinishableTargets(minecraft, level);
    }

    /** One-shot things that happen at a given tick of the script. */
    private static void scriptEvent(Minecraft minecraft, ClientLevel level, Active active, int tick) {
        scripted = active;
        scriptedTick = tick;
        Entity attacker = level.getEntity(active.attackerId);
        Entity target = level.getEntity(active.targetId);
        if (tick == 0) {
            sound(level, attacker, ModSounds.FINISHER_START.get(), 0.9F, 1.0F);
        }
        if (tick == active.timeline.kill()) {
            sound(level, target, ModSounds.FINISHER_KILL.get(), 1.0F, 1.0F);
        }
        if (tick == active.timeline.end()) {
            if (attacker instanceof Player p) {
                ModAnimations.stop(p);
            }
            if (target instanceof Avatar p) {
                ModAnimations.stop(p);
            }
        }
        switch (active.type) {
            case SWORD -> swordEvent(minecraft, level, active, tick, attacker, target);
            case DUAL -> dualEvent(level, active, tick, attacker, target);
            case AXE -> axeEvent(level, active, tick, attacker, target);
            case MACE -> maceEvent(level, active, tick, attacker, target);
            case BOW -> bowEvent(level, active, tick, attacker, target);
            case CART -> cartEvent(level, active, tick, attacker, target);
            case TRIDENT -> tridentEvent(level, active, tick, attacker, target);
            case CROSSBOW -> crossbowEvent(level, active, tick, attacker, target);
            case SPEAR -> spearEvent(level, active, tick, attacker, target);
            case SWORD_STAB -> stabEvent(level, tick, attacker, target);
            case MACE_CHAIN -> maceChainEvent(level, active, tick, attacker, target);
            case GUARDIAN -> guardianEvent(level, tick, attacker, target);
            case BULWARK -> bulwarkEvent(level, tick, attacker, target);
            case DAGGER -> daggerEvent(level, active, tick, attacker, target);
            case SCYTHE -> scytheEvent(level, active, tick, attacker, target);
            case GLOVE -> gloveEvent(level, active, tick, attacker, target);
            case KATANA -> katanaEvent(level, active, tick, attacker, target);
            case STAFF -> staffEvent(level, active, tick, attacker, target);
        }
    }

    /** Guardiao: the blow rings off the shield, the shield bash, the riposte through. */
    private static void guardianEvent(ClientLevel level, int tick, Entity attacker, Entity target) {
        switch (tick) {
            case 0 -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_GUARDIAN_GUARD, 2);
                }
            }
            case GuardianFinisherTimeline.LUNGE -> sound(level, target, ModSounds.FINISHER_WHOOSH.get(), 0.8F, 0.8F); // the last attack
            case GuardianFinisherTimeline.BLOCK -> {
                sound(level, attacker, SoundEvents.SHIELD_BLOCK.value(), 1.2F, 0.8F);
                sound(level, attacker, ModSounds.GUARDIAN_COUNTER.get(), 0.8F, 0.8F);
                sound(level, attacker, SoundEvents.ANVIL_LAND, 0.35F, 1.6F);
                if (attacker != null && target != null) {
                    // Sparks off the shield face, between the two.
                    Vec3 toward = target.position().subtract(attacker.position()).multiply(1.0, 0.0, 1.0).normalize();
                    Vec3 shield = attacker.position().add(toward.scale(0.6)).add(0.0, 1.2, 0.0);
                    for (int i = 0; i < 14; i++) {
                        double sx = (level.getRandom().nextDouble() - 0.5) * 0.5;
                        double sy = level.getRandom().nextDouble() * 0.35;
                        level.addParticle(i % 2 == 0 ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.CRIT,
                                shield.x, shield.y, shield.z, toward.x * 0.3 + sx, sy, toward.z * 0.3 - sx);
                    }
                }
            }
            case GuardianFinisherTimeline.BASH - 4 -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_GUARDIAN_BASH, 1);
                }
            }
            case GuardianFinisherTimeline.BASH -> {
                sound(level, target, SoundEvents.SHIELD_BLOCK.value(), 1.0F, 0.55F);
                sound(level, target, ModSounds.FINISHER_IMPACT.get(), 0.8F, 1.3F);
                sound(level, target, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.8F);
                hitEffects(level, target, 0);
            }
            case GuardianFinisherTimeline.RIPOSTE - 4 -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_GUARDIAN_RIPOSTE, 1);
                }
                sound(level, attacker, ModSounds.FINISHER_SLOWMO.get(), 0.6F, 1.3F);
            }
            case GuardianFinisherTimeline.RIPOSTE -> {
                sound(level, target, ModSounds.PIERCE.get(), 1.0F, 0.9F);
                sound(level, target, ModSounds.STAB.get(), 0.9F, 0.8F);
                sound(level, target, ModSounds.FINISHER_SLASH.get(), 0.7F, 0.7F);
                hitEffects(level, target, 0);
                if (attacker != null && target != null) {
                    // Out through the back.
                    Vec3 through = target.position().subtract(attacker.position()).multiply(1.0, 0.0, 1.0).normalize();
                    Vec3 back = target.position().add(0.0, target.getBbHeight() * 0.6, 0.0).add(through.scale(0.35));
                    for (int i = 0; i < 12; i++) {
                        double spread = (level.getRandom().nextDouble() - 0.5) * 0.25;
                        level.addParticle(i % 2 == 0 ? blood() : ParticleTypes.CRIT, back.x, back.y, back.z,
                                through.x * 0.4 + spread, (level.getRandom().nextDouble() - 0.2) * 0.2, through.z * 0.4 - spread);
                    }
                }
            }
            case GuardianFinisherTimeline.WIDE + 6 -> {
                sound(level, target, SoundEvents.PLAYER_BIG_FALL, 1.0F, 0.8F); // the body hits the ground
                if (target != null) {
                    ring(level, target.position(), ParticleTypes.CLOUD, 12, 0.06);
                }
            }
            default -> {
            }
        }
    }

    /** Muralha: the shield charge, the enemy sent flying, the chop that splits the ground. */
    private static void bulwarkEvent(ClientLevel level, int tick, Entity attacker, Entity target) {
        switch (tick) {
            case 0 -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_BULWARK_CHARGE, 2);
                }
                sound(level, attacker, ModSounds.BULWARK_CHARGE.get(), 1.0F, 0.9F);
            }
            case 3, 7, 10, 13 -> {
                sound(level, attacker, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.5F, 0.7F); // heavy steps
                if (attacker != null) {
                    BlockState below = level.getBlockState(attacker.blockPosition().below());
                    if (!below.isAir()) {
                        ring(level, attacker.position(), new BlockParticleOption(ParticleTypes.BLOCK, below), 6, 0.08);
                    }
                }
            }
            case BulwarkFinisherTimeline.IMPACT -> {
                sound(level, target, SoundEvents.SHIELD_BLOCK.value(), 1.3F, 0.5F);
                sound(level, target, ModSounds.FINISHER_IMPACT.get(), 1.1F, 0.9F);
                sound(level, target, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.6F);
                sound(level, target, SoundEvents.ANVIL_LAND, 0.4F, 0.7F);
                hitEffects(level, target, 0);
                if (target != null) {
                    shockwave(level, target.position(), 2.0);
                }
            }
            case BulwarkFinisherTimeline.LANDED -> {
                sound(level, target, SoundEvents.PLAYER_BIG_FALL, 1.1F, 0.7F);
                if (target != null) {
                    ring(level, target.position(), ParticleTypes.CLOUD, 16, 0.08);
                }
            }
            case BulwarkFinisherTimeline.ABOVE + 2, BulwarkFinisherTimeline.ABOVE + 7 ->
                    sound(level, attacker, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.4F, 0.8F);
            case BulwarkFinisherTimeline.RAISE -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_BULWARK_RAISE, 2);
                }
                sound(level, attacker, ModSounds.FINISHER_HEARTBEAT.get(), 1.0F, 0.75F);
            }
            case BulwarkFinisherTimeline.CHOP - 3 -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_BULWARK_CHOP, 1);
                }
                sound(level, attacker, ModSounds.HEAVY_SWING.get(), 1.0F, 0.7F);
            }
            case BulwarkFinisherTimeline.CHOP -> {
                sound(level, target, ModSounds.HEAVY_HIT.get(), 1.2F, 0.8F);
                sound(level, target, ModSounds.GROUND_SLAM.get(), 1.1F, 1.0F);
                sound(level, target, SoundEvents.MACE_SMASH_GROUND_HEAVY, 0.9F, 0.8F);
                if (target != null) {
                    groundCrack(level, target.position(), 6, 2.4);
                }
                hitEffects(level, target, 1);
            }
            default -> {
            }
        }
    }

    /** Glow of the dual-wield cuts. */
    private static final DustParticleOptions DUAL_GLOW = new DustParticleOptions(0x5EC4FF, 1.3F);
    private static final DustParticleOptions DUAL_CORE = new DustParticleOptions(0xEAF8FF, 0.8F);

    /** Dual wield: coil, weaving dash, spin, 16-hit barrage, the X through the enemy's eyes. */
    private static void dualEvent(ClientLevel level, Active active, int tick, Entity attacker, Entity target) {
        DualFinisherTimeline dual = (DualFinisherTimeline) active.timeline;
        Vec3 from = dual.attacker(tick).pos();
        Vec3 enemy = dual.target(tick).pos();
        Vec3 toward = enemy.subtract(from).multiply(1.0, 0.0, 1.0).normalize();
        switch (tick) {
            case 0 -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_DUAL_READY, 2);
                }
                sound(level, attacker, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.6F, 0.7F); // gripping the hilts
            }
            case DualFinisherTimeline.BURST -> {
                soundAt(level, from, ModSounds.DUAL_DASH.get(), 1.0F, 1.0F);
                ring(level, from, ParticleTypes.CLOUD, 14, 0.18);
                level.addParticle(ParticleTypes.GUST, from.x, from.y + 0.3, from.z, 0.0, 0.0, 0.0);
            }
            case DualFinisherTimeline.SPIN -> soundAt(level, from, ModSounds.DUAL_SPIN.get(), 1.0F, 1.0F);
            case DualFinisherTimeline.BARRAGE_START -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_DUAL_BARRAGE, 1);
                }
            }
            case DualFinisherTimeline.SPIN_2 -> soundAt(level, from, ModSounds.DUAL_SPIN.get(), 0.9F, 1.25F);
            case DualFinisherTimeline.CROSS -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_DUAL_CROSS, 1);
                }
                soundAt(level, from, ModSounds.DUAL_CROSS.get(), 1.0F, 1.0F); // its X lands 0.2 s later, on the kill
            }
            case DualFinisherTimeline.KILL -> {
                Vec3 eye = enemy.add(0.0, target != null ? target.getEyeHeight() : 1.62, 0.0);
                Vec3 center = eye.subtract(toward.scale(0.75)).add(0.0, -0.35, 0.0);
                slashLine(level, center, toward, 34.0F, 3.2, 46, true);
                slashLine(level, center, toward, -34.0F, 3.2, 46, true);
                Vec3 side = new Vec3(-toward.z, 0.0, toward.x);
                for (int i = 0; i < 24; i++) {
                    double a = i * Math.PI * 2.0 / 24;
                    Vec3 v = side.scale(Math.cos(a) * 0.5).add(0.0, Math.sin(a) * 0.5, 0.0);
                    level.addParticle(ParticleTypes.ELECTRIC_SPARK, center.x, center.y, center.z, v.x, v.y, v.z);
                    level.addParticle(ParticleTypes.END_ROD, center.x, center.y, center.z, v.x * 0.4, v.y * 0.4, v.z * 0.4);
                }
                soundAt(level, eye, ModSounds.FINISHER_KILL.get(), 1.0F, 1.1F);
                soundAt(level, eye, ModSounds.FINISHER_IMPACT.get(), 1.0F, 0.9F);
                soundAt(level, eye, SoundEvents.PLAYER_ATTACK_STRONG, 1.0F, 0.7F);
                hitEffects(level, target, 4);
            }
            case DualFinisherTimeline.KILL + 9 ->
                    soundAt(level, enemy, SoundEvents.PLAYER_BIG_FALL, 1.0F, 0.8F); // the enemy's view hits the ground
            case DualFinisherTimeline.FLICK -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_DUAL_END, 3);
                }
            }
            case DualFinisherTimeline.FLICK + 7 -> {
                // Both blades flicked clean.
                soundAt(level, from, ModSounds.FINISHER_WHOOSH.get(), 0.7F, 1.9F);
                soundAt(level, from, ModSounds.DUAL_SLASH.get(), 0.35F, 1.6F);
            }
            case DualFinisherTimeline.TURN + 2, DualFinisherTimeline.TURN + 6 ->
                    soundAt(level, from, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.4F, 0.8F); // turning away
            default -> {
            }
        }
        if (tick > DualFinisherTimeline.BURST && tick <= DualFinisherTimeline.SPIN + 1) {
            // Dash trail: dust at the feet and blue streaks left behind at blade height.
            level.addParticle(ParticleTypes.CLOUD, from.x, from.y + 0.1, from.z, -toward.x * 0.1, 0.02, -toward.z * 0.1);
            level.addParticle(DUAL_GLOW, from.x, from.y + 0.7, from.z, 0.0, 0.0, 0.0);
            level.addParticle(ParticleTypes.END_ROD, from.x, from.y + 0.9, from.z, -toward.x * 0.05, 0.0, -toward.z * 0.05);
        }
        boolean spinning = tick > DualFinisherTimeline.SPIN && tick < DualFinisherTimeline.BARRAGE_START
                || tick >= DualFinisherTimeline.SPIN_2 && tick < DualFinisherTimeline.SPIN_2 + 3;
        if (spinning) {
            // A wheel of light around the player.
            for (int i = 0; i < 6; i++) {
                double a = (tick * 1.3 + i) * Math.PI / 3.0;
                level.addParticle(DUAL_GLOW, from.x + Math.cos(a) * 1.1, from.y + 1.05, from.z + Math.sin(a) * 1.1, 0.0, 0.0, 0.0);
            }
        }
        int hit = DualFinisherTimeline.hitIndex(tick);
        if (hit >= 0) {
            barrageHit(level, hit, toward, enemy, target);
        }
    }

    /** One barrage hit: a glowing cut across the enemy, and a sound that climbs with the combo. */
    private static void barrageHit(ClientLevel level, int hit, Vec3 toward, Vec3 enemy, Entity target) {
        DualFinisherTimeline.Strike strike = DualFinisherTimeline.strike(hit);
        double height = target != null ? target.getBbHeight() * 0.62 : 1.1;
        Vec3 chest = enemy.add(0.0, height, 0.0).subtract(toward.scale(0.3));
        float climb = (float) hit / (DualFinisherTimeline.HITS.length - 1);
        float pitch = 0.92F + 0.35F * climb + (strike.left() && !strike.right() ? 0.06F : 0.0F);
        soundAt(level, chest, ModSounds.DUAL_SLASH.get(), 0.9F, pitch);
        if (strike.thrust()) {
            soundAt(level, chest, SoundEvents.PLAYER_ATTACK_STRONG, 0.55F, 1.1F + 0.3F * climb);
            // Pierces: sparks bursting out of the back.
            for (int i = 0; i < 8; i++) {
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, chest.x, chest.y, chest.z,
                        toward.x * 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.3, (level.getRandom().nextDouble() - 0.3) * 0.3,
                        toward.z * 0.5 + (level.getRandom().nextDouble() - 0.5) * 0.3);
            }
            slashLine(level, chest, toward, strike.angle(), 0.6, 8, false);
        } else {
            if (hit % 2 == 0) {
                soundAt(level, chest, SoundEvents.PLAYER_ATTACK_SWEEP, 0.45F, 1.2F + 0.4F * climb);
            }
            slashLine(level, chest, toward, strike.angle(), 1.3, 18, false);
            if (strike.left() && strike.right()) {
                slashLine(level, chest.add(0.0, 0.25, 0.0), toward, -strike.angle(), 1.3, 18, false);
            }
        }
        if (hit % 3 == 1) {
            soundAt(level, chest, SoundEvents.PLAYER_ATTACK_CRIT, 0.5F, 1.0F + 0.5F * climb);
        }
        hitEffects(level, target, 0);
    }

    /**
     * A streak of glowing particles across {@code center}, in the plane facing {@code toward}:
     * {@code angle} 0 = level, 90 = vertical.
     */
    private static void slashLine(ClientLevel level, Vec3 center, Vec3 toward, float angle, double length, int points, boolean big) {
        Vec3 side = new Vec3(-toward.z, 0.0, toward.x);
        double a = Math.toRadians(angle);
        Vec3 dir = side.scale(Math.cos(a)).add(0.0, Math.sin(a), 0.0);
        double drift = big ? 0.06 : 0.03;
        for (int i = 0; i < points; i++) {
            double f = (i / (double) (points - 1) - 0.5) * length;
            Vec3 p = center.add(dir.scale(f));
            level.addParticle(DUAL_GLOW, p.x, p.y, p.z, 0.0, 0.0, 0.0);
            if (i % 2 == 0) {
                level.addParticle(DUAL_CORE, p.x, p.y, p.z, 0.0, 0.0, 0.0);
            }
            if (i % 3 == 0 || big) {
                level.addParticle(ParticleTypes.END_ROD, p.x, p.y, p.z, dir.x * drift, dir.y * drift, dir.z * drift);
            }
            if (big && i % 4 == 0) {
                level.addParticle(ParticleTypes.SWEEP_ATTACK, p.x, p.y, p.z, 0.0, 0.0, 0.0);
            }
        }
    }

    /** Axe: crouch, slow-motion leap, slam the enemy's head into the ground. */
    private static void axeEvent(ClientLevel level, Active active, int tick, Entity attacker, Entity target) {
        switch (tick) {
            case 0 -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_AXE_CROUCH, 2);
                }
            }
            case AxeFinisherTimeline.LEAP -> {
                sound(level, attacker, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.8F, 0.7F);
                if (attacker != null) {
                    ring(level, attacker.position(), ParticleTypes.CLOUD, 16, 0.08);
                }
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_AXE_RAISE, 2);
                }
            }
            case AxeFinisherTimeline.HEARTBEAT, AxeFinisherTimeline.HEARTBEAT + 8 ->
                    sound(level, attacker, ModSounds.FINISHER_HEARTBEAT.get(), 1.0F, 0.75F);
            case AxeFinisherTimeline.DIVE -> {
                sound(level, attacker, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.5F);
                sound(level, attacker, ModSounds.DIVE.get(), 0.9F, 1.6F);
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_AXE_SLAM, 1);
                }
            }
            case AxeFinisherTimeline.SLOW -> sound(level, attacker, ModSounds.FINISHER_SLOWMO.get(), 1.0F, 1.0F);
            case AxeFinisherTimeline.IMPACT -> {
                sound(level, target, ModSounds.GROUND_SLAM.get(), 1.2F, 1.0F);
                sound(level, target, ModSounds.FINISHER_IMPACT.get(), 1.0F, 0.9F);
                if (target != null) {
                    groundCrack(level, target.position(), 7, 2.6);
                }
                sound(level, target, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.0F, 0.8F);
                sound(level, target, SoundEvents.PLAYER_ATTACK_STRONG, 1.0F, 0.6F);
                sound(level, target, SoundEvents.ANVIL_LAND, 0.5F, 0.5F);
                sound(level, target, SoundEvents.GENERIC_EXPLODE.value(), 0.3F, 1.6F);
                if (target != null) {
                    BURIED.put(target.getId(), level.getGameTime());
                    Vec3 ground = target.position();
                    ring(level, ground, ParticleTypes.CLOUD, 24, 0.12);
                    BlockState below = level.getBlockState(target.blockPosition().below());
                    if (!below.isAir()) {
                        ring(level, ground, new BlockParticleOption(ParticleTypes.BLOCK, below), 24, 0.2);
                    }
                }
            }
            default -> {
            }
        }
    }

    /** Mace: dazing blow, the player launches out of sight, falls from the sky onto the enemy. */
    private static void maceEvent(ClientLevel level, Active active, int tick, Entity attacker, Entity target) {
        switch (tick) {
            case 0 -> {
                // The blow that leaves the enemy dazed.
                sound(level, target, SoundEvents.MACE_SMASH_AIR, 1.0F, 1.2F);
                sound(level, target, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.8F);
                sound(level, target, SoundEvents.BELL_RESONATE, 0.5F, 1.9F); // ears ringing
                if (attacker instanceof LivingEntity living) {
                    living.swing(InteractionHand.MAIN_HAND);
                }
                hitEffects(level, target, 0);
            }
            case MaceFinisherTimeline.LAUNCH -> {
                sound(level, attacker, SoundEvents.WIND_CHARGE_BURST.value(), 1.0F, 0.8F);
                sound(level, attacker, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.7F, 0.6F);
                if (attacker != null) {
                    ring(level, attacker.position(), ParticleTypes.CLOUD, 20, 0.15);
                    level.addParticle(ParticleTypes.GUST_EMITTER_SMALL, attacker.getX(), attacker.getY(), attacker.getZ(), 0.0, 0.0, 0.0);
                }
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_MACE_FALL, 3);
                }
            }
            case MaceFinisherTimeline.FALL -> {
                sound(level, target, ModSounds.FINISHER_WHOOSH.get(), 1.0F, 0.6F);
                sound(level, target, ModSounds.DIVE.get(), 1.0F, 1.0F);
            }
            case MaceFinisherTimeline.SLAM_POSE -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_AXE_SLAM, 1);
                }
            }
            case MaceFinisherTimeline.IMPACT -> {
                sound(level, target, ModSounds.GROUND_SLAM.get(), 1.4F, 0.85F);
                sound(level, target, ModSounds.FINISHER_IMPACT.get(), 1.2F, 0.8F);
                if (target != null) {
                    groundCrack(level, target.position(), 9, 3.4);
                    shockwave(level, target.position(), 3.5);
                }
                sound(level, target, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.0F, 0.7F);
                sound(level, target, SoundEvents.GENERIC_EXPLODE.value(), 0.6F, 0.8F);
                sound(level, target, SoundEvents.ANVIL_LAND, 0.4F, 0.6F);
                sound(level, target, SoundEvents.WIND_CHARGE_BURST.value(), 0.8F, 0.6F);
                if (target != null) {
                    Vec3 ground = target.position();
                    ring(level, ground, ParticleTypes.CLOUD, 32, 0.25);
                    ring(level, ground, ParticleTypes.CLOUD, 20, 0.12);
                    BlockState below = level.getBlockState(target.blockPosition().below());
                    if (!below.isAir()) {
                        ring(level, ground, new BlockParticleOption(ParticleTypes.BLOCK, below), 32, 0.3);
                    }
                    level.addParticle(ParticleTypes.EXPLOSION, ground.x, ground.y + 0.5, ground.z, 0.0, 0.0, 0.0);
                    hitEffects(level, target, 0);
                }
            }
            default -> {
            }
        }
        if (tick > 0 && tick < MaceFinisherTimeline.POV && tick % 2 == 0 && target != null) {
            // "Seeing stars": a few sparks circling the dazed head.
            double eye = target.getEyeHeight() + 0.45;
            for (int i = 0; i < 3; i++) {
                double angle = tick * 0.35 + i * (Math.PI * 2.0 / 3.0);
                level.addParticle(ParticleTypes.CRIT, target.getX() + Math.cos(angle) * 0.45, target.getY() + eye,
                        target.getZ() + Math.sin(angle) * 0.45, 0.0, 0.02, 0.0);
            }
        }
        if (tick >= MaceFinisherTimeline.FALL && tick < MaceFinisherTimeline.IMPACT && attacker != null) {
            // Speed lines: air streaking up past the falling player.
            for (int i = 0; i < 4; i++) {
                level.addParticle(ParticleTypes.CLOUD, attacker.getX() + (level.getRandom().nextDouble() - 0.5) * 1.6,
                        attacker.getY() + level.getRandom().nextDouble() * 2.0,
                        attacker.getZ() + (level.getRandom().nextDouble() - 0.5) * 1.6, 0.0, 0.9, 0.0);
            }
        }
    }

    /** Bow: draw, slow-motion arrow cam, hit. */
    private static void bowEvent(ClientLevel level, Active active, int tick, Entity attacker, Entity target) {
        switch (tick) {
            case 0 -> {
                sound(level, attacker, SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 0.8F, 0.5F); // string creaking
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_BOW_DRAW, 3);
                }
            }
            case 8, BowFinisherTimeline.CLOSE -> sound(level, attacker, ModSounds.FINISHER_HEARTBEAT.get(), 1.0F, 0.8F);
            case BowFinisherTimeline.RELEASE -> {
                sound(level, attacker, ModSounds.BOW_RELEASE.get(), 1.0F, 1.0F);
                sound(level, attacker, ModSounds.FINISHER_SLOWMO.get(), 0.8F, 1.2F);
                sound(level, attacker, SoundEvents.ARROW_SHOOT, 1.0F, 0.7F);
                sound(level, attacker, SoundEvents.CROSSBOW_SHOOT, 0.6F, 1.4F);
            }
            case BowFinisherTimeline.WHOOSH -> soundAt(level, propPos(active, 0), ModSounds.FINISHER_WHOOSH.get(), 0.8F, 1.6F);
            case BowFinisherTimeline.IMPACT -> {
                sound(level, target, ModSounds.ARROW_IMPACT.get(), 1.2F, 0.9F);
                sound(level, target, ModSounds.FINISHER_IMPACT.get(), 0.7F, 1.3F);
                sound(level, target, SoundEvents.ARROW_HIT_PLAYER, 1.0F, 0.8F);
                sound(level, target, SoundEvents.ARROW_HIT, 1.0F, 0.7F);
                sound(level, target, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.9F);
                hitEffects(level, target, 0);
            }
            case BowFinisherTimeline.REVERSE -> {
                if (attacker instanceof Player p) {
                    ModAnimations.stop(p); // lowers the bow
                }
            }
            default -> {
            }
        }
        if (tick > BowFinisherTimeline.RELEASE && tick < BowFinisherTimeline.IMPACT) {
            Vec3 arrow = propPos(active, 0);
            if (arrow != null) {
                // A spiralling trail of light behind the arrow.
                level.addParticle(ParticleTypes.CRIT, arrow.x, arrow.y, arrow.z, 0.0, 0.0, 0.0);
                double a = tick * 1.1;
                glint(level, arrow.x + Math.cos(a) * 0.12, arrow.y + Math.sin(a) * 0.12, arrow.z, 0.0, 0.0, 0.0);
                level.addParticle(ParticleTypes.CLOUD, arrow.x, arrow.y, arrow.z, 0.0, 0.0, 0.0);
            }
        }
    }

    /** CartPvP: TNT minecart rushes in and launches, flaming arrow, boom above the enemy. */
    private static void cartEvent(ClientLevel level, Active active, int tick, Entity attacker, Entity target) {
        CartFinisherTimeline cart = (CartFinisherTimeline) active.timeline;
        switch (tick) {
            case 0 -> {
                if (cart.fromShotCart()) {
                    // The arrow that started it all hits the cart.
                    Vec3 at = cart.cartAt(0.0F);
                    soundAt(level, at, SoundEvents.ARROW_HIT, 1.0F, 1.0F);
                    soundAt(level, at, SoundEvents.FIRECHARGE_USE, 0.8F, 1.0F);
                    level.addParticle(ParticleTypes.FLAME, at.x, at.y + 0.6, at.z, 0.0, 0.05, 0.0);
                } else {
                    soundAt(level, cart.cartAt(4.0F), SoundEvents.MINECART_RIDING, 1.0F, 1.3F);
                }
            }
            case CartFinisherTimeline.LAUNCH -> {
                Vec3 at = cart.cartAt(CartFinisherTimeline.LAUNCH);
                soundAt(level, at, SoundEvents.DISPENSER_LAUNCH, 1.0F, 0.6F);
                soundAt(level, at, SoundEvents.WIND_CHARGE_BURST.value(), 0.8F, 0.8F);
                ring(level, at, ParticleTypes.CLOUD, 16, 0.12);
            }
            default -> {
            }
        }
        if (tick == cart.primedTick()) {
            soundAt(level, cart.cartAt(tick), SoundEvents.TNT_PRIMED, 1.0F, 1.0F);
        }
        switch (tick) {
            case CartFinisherTimeline.DRAW -> {
                sound(level, attacker, SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 0.8F, 0.6F);
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_BOW_DRAW, 2);
                }
            }
            case CartFinisherTimeline.SHOOT -> {
                sound(level, attacker, ModSounds.BOW_RELEASE.get(), 1.0F, 1.1F);
                sound(level, attacker, SoundEvents.ARROW_SHOOT, 1.0F, 0.8F);
                sound(level, attacker, SoundEvents.FIRECHARGE_USE, 0.7F, 1.2F);
            }
            case CartFinisherTimeline.IMPACT -> {
                soundAt(level, ((CartFinisherTimeline) active.timeline).blastPoint(), ModSounds.FINISHER_IMPACT.get(), 1.2F, 0.85F);
                Vec3 blast = cart.blastPoint();
                soundAt(level, blast, SoundEvents.GENERIC_EXPLODE.value(), 2.0F, 0.7F);
                soundAt(level, blast, SoundEvents.GENERIC_EXPLODE.value(), 1.5F, 1.0F);
                soundAt(level, blast, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.0F, 0.8F);
                soundAt(level, blast, ModSounds.GROUND_SLAM.get(), 1.5F, 0.6F);
                // A ring of fire and a ring of smoke blasting outward.
                for (int i = 0; i < 40; i++) {
                    double a = i * Math.PI * 2.0 / 40;
                    level.addParticle(ParticleTypes.FLAME, blast.x, blast.y, blast.z, Math.cos(a) * 0.55, 0.02, Math.sin(a) * 0.55);
                    level.addParticle(ParticleTypes.LARGE_SMOKE, blast.x, blast.y, blast.z, Math.cos(a) * 0.35, 0.05, Math.sin(a) * 0.35);
                }
                for (int i = 0; i < 16; i++) {
                    level.addParticle(ParticleTypes.FIREWORK, blast.x, blast.y, blast.z,
                            (level.getRandom().nextDouble() - 0.5) * 0.9, (level.getRandom().nextDouble() - 0.3) * 0.9, (level.getRandom().nextDouble() - 0.5) * 0.9);
                }
                level.addParticle(ParticleTypes.EXPLOSION_EMITTER, blast.x, blast.y, blast.z, 0.0, 0.0, 0.0);
                for (int i = 0; i < 30; i++) {
                    double vx = (level.getRandom().nextDouble() - 0.5) * 0.6;
                    double vy = (level.getRandom().nextDouble() - 0.3) * 0.5;
                    double vz = (level.getRandom().nextDouble() - 0.5) * 0.6;
                    level.addParticle(i % 3 == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.FLAME, blast.x, blast.y, blast.z, vx, vy, vz);
                }
                hitEffects(level, target, 0);
            }
            case CartFinisherTimeline.IMPACT + 6 -> {
                if (attacker instanceof Player p) {
                    ModAnimations.stop(p);
                }
            }
            default -> {
            }
        }
        if (tick < CartFinisherTimeline.LAUNCH && tick % 2 == 0 && !cart.fromShotCart()) {
            // Sparks from the wheels.
            Vec3 at = cart.cartAt(tick);
            level.addParticle(ParticleTypes.CRIT, at.x, at.y + 0.1, at.z, 0.0, 0.15, 0.0);
        }
        if (tick >= cart.primedTick() && tick < CartFinisherTimeline.IMPACT) {
            Vec3 at = cart.cartAt(tick);
            level.addParticle(ParticleTypes.SMOKE, at.x, at.y + 0.9, at.z, 0.0, 0.02, 0.0); // lit fuse
        }
        if (tick > CartFinisherTimeline.SHOOT && tick < CartFinisherTimeline.IMPACT) {
            Vec3 arrow = propPos(active, 1);
            if (arrow != null) {
                level.addParticle(ParticleTypes.FLAME, arrow.x, arrow.y, arrow.z, 0.0, 0.0, 0.0);
            }
        }
    }

    /** Trident: dazed, hit and yanked, the player lets the enemy fly past, the trident comes back. */
    private static void tridentEvent(ClientLevel level, Active active, int tick, Entity attacker, Entity target) {
        TridentFinisherTimeline trident = (TridentFinisherTimeline) active.timeline;
        switch (tick) {
            case 0 -> {
                sound(level, target, SoundEvents.BELL_RESONATE, 0.5F, 1.9F); // ears ringing
                hitEffects(level, target, 0);
            }
            case TridentFinisherTimeline.THROWN_IN -> soundAt(level, trident.enemyAt(0.0F), SoundEvents.TRIDENT_THROW.value(), 1.0F, 0.9F);
            case TridentFinisherTimeline.HIT -> {
                sound(level, target, SoundEvents.TRIDENT_HIT, 1.0F, 0.8F);
                sound(level, target, SoundEvents.PLAYER_ATTACK_CRIT, 0.8F, 0.9F);
                hitEffects(level, target, 0);
            }
            case TridentFinisherTimeline.PULL -> {
                sound(level, target, SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.0F, 1.4F);
                sound(level, target, SoundEvents.TRIDENT_RETURN, 1.0F, 0.7F);
                if (target != null) {
                    ring(level, target.position(), ParticleTypes.CLOUD, 12, 0.1);
                }
            }
            case TridentFinisherTimeline.REACH -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_TRIDENT_PULL, 3);
                }
            }
            case TridentFinisherTimeline.DODGE -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_TRIDENT_LETGO, 2);
                }
            }
            case TridentFinisherTimeline.PASS -> soundAt(level, trident.enemyAt(TridentFinisherTimeline.PASS), ModSounds.FINISHER_WHOOSH.get(), 1.0F, 1.3F);
            case TridentFinisherTimeline.KILL -> {
                // Far behind the player's back: the crash, and lightning finds the trident in it.
                Vec3 crash = trident.enemyAt(TridentFinisherTimeline.KILL);
                net.minecraft.world.entity.LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.LOAD);
                if (bolt != null) {
                    bolt.setVisualOnly(true);
                    bolt.setId(PROP_ID_BASE - active.attackerId * 8 - 7);
                    bolt.setPos(crash);
                    level.addEntity(bolt);
                }
                soundAt(level, crash, SoundEvents.TRIDENT_THUNDER.value(), 1.0F, 1.0F);
                for (int i = 0; i < 20; i++) {
                    level.addParticle(ParticleTypes.ELECTRIC_SPARK, crash.x, crash.y + 0.3, crash.z,
                            (level.getRandom().nextDouble() - 0.5) * 0.8, level.getRandom().nextDouble() * 0.6, (level.getRandom().nextDouble() - 0.5) * 0.8);
                }
                soundAt(level, crash, SoundEvents.PLAYER_BIG_FALL, 1.0F, 0.7F);
                soundAt(level, crash, SoundEvents.MACE_SMASH_GROUND, 0.8F, 0.6F);
                ring(level, crash, ParticleTypes.CLOUD, 14, 0.1);
            }
            case TridentFinisherTimeline.RETURN -> {
                soundAt(level, propPos(active, 0), SoundEvents.TRIDENT_RETURN, 1.0F, 1.0F);
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_TRIDENT_CATCH, 4);
                }
            }
            case TridentFinisherTimeline.CATCH -> {
                sound(level, attacker, SoundEvents.ITEM_PICKUP, 0.8F, 0.8F);
                sound(level, attacker, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.8F, 1.3F);
                if (attacker != null) {
                    // Crackling with what's left of the storm, dripping sea water.
                    Vec3 hand = attacker.position().add(0.0, 1.3, 0.0);
                    for (int i = 0; i < 14; i++) {
                        level.addParticle(ParticleTypes.ELECTRIC_SPARK, hand.x, hand.y, hand.z,
                                (level.getRandom().nextDouble() - 0.5) * 0.5, (level.getRandom().nextDouble() - 0.3) * 0.5, (level.getRandom().nextDouble() - 0.5) * 0.5);
                        level.addParticle(ParticleTypes.SPLASH, hand.x, hand.y, hand.z, 0.0, 0.05, 0.0);
                    }
                }
                sound(level, attacker, SoundEvents.TRIDENT_HIT_GROUND, 0.5F, 1.4F);
            }
            default -> {
            }
        }
        if (tick > 0 && tick < TridentFinisherTimeline.HIT_SCENE && tick % 2 == 0 && target != null) {
            // "Seeing stars" over the dazed head.
            double eye = target.getEyeHeight() + 0.45;
            for (int i = 0; i < 3; i++) {
                double angle = tick * 0.35 + i * (Math.PI * 2.0 / 3.0);
                level.addParticle(ParticleTypes.CRIT, target.getX() + Math.cos(angle) * 0.45, target.getY() + eye,
                        target.getZ() + Math.sin(angle) * 0.45, 0.0, 0.02, 0.0);
            }
        }
        if (tick > TridentFinisherTimeline.PULL && tick < TridentFinisherTimeline.GONE) {
            // Water trail behind the yanked enemy.
            Vec3 at = trident.enemyAt(tick);
            for (int i = 0; i < 3; i++) {
                level.addParticle(ParticleTypes.SPLASH, at.x + (level.getRandom().nextDouble() - 0.5) * 0.6, at.y + 1.0,
                        at.z + (level.getRandom().nextDouble() - 0.5) * 0.6, 0.0, 0.05, 0.0);
            }
            level.addParticle(ParticleTypes.BUBBLE_POP, at.x, at.y + 1.1, at.z, 0.0, 0.0, 0.0);
        }
        if (tick > TridentFinisherTimeline.RETURN && tick < TridentFinisherTimeline.CATCH) {
            Vec3 at = propPos(active, 0);
            if (at != null) {
                level.addParticle(ParticleTypes.SPLASH, at.x, at.y, at.z, 0.0, 0.0, 0.0);
            }
        }
    }

    /** Crossbow: crouch and load, leg, reload, shoulder, through the sights, head. */
    private static void crossbowEvent(ClientLevel level, Active active, int tick, Entity attacker, Entity target) {
        switch (tick) {
            case 0 -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_CROSSBOW_RELOAD, 3);
                }
            }
            case CrossbowFinisherTimeline.LOAD_1, CrossbowFinisherTimeline.RELOAD ->
                    sound(level, attacker, SoundEvents.CROSSBOW_LOADING_START.value(), 1.0F, 1.0F);
            case CrossbowFinisherTimeline.LOAD_2, CrossbowFinisherTimeline.RELOAD_2 ->
                    sound(level, attacker, SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 1.0F, 1.0F);
            case CrossbowFinisherTimeline.LOAD_3, CrossbowFinisherTimeline.RELOAD_3 -> {
                sound(level, attacker, SoundEvents.CROSSBOW_LOADING_END.value(), 1.0F, 1.0F);
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_CROSSBOW_AIM, 2);
                }
            }
            case CrossbowFinisherTimeline.SHOT_1, CrossbowFinisherTimeline.SHOT_2, CrossbowFinisherTimeline.SHOT_3 -> {
                sound(level, attacker, SoundEvents.CROSSBOW_SHOOT, 1.0F, tick == CrossbowFinisherTimeline.SHOT_3 ? 0.8F : 1.0F);
                if (tick == CrossbowFinisherTimeline.SHOT_1 || tick == CrossbowFinisherTimeline.SHOT_2) {
                    // back to loading right after the shot
                    if (attacker instanceof Player p && tick == CrossbowFinisherTimeline.SHOT_1) {
                        ModAnimations.play(p, WeaponAnimations.FINISHER_CROSSBOW_RELOAD, 4);
                    }
                }
            }
            case CrossbowFinisherTimeline.HIT_1 -> {
                sound(level, target, ModSounds.ARROW_IMPACT.get(), 1.0F, 1.0F);
                sound(level, target, SoundEvents.ARROW_HIT, 1.0F, 0.8F);
                sound(level, target, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.8F, 0.7F);
                hitEffects(level, target, 0);
            }
            case CrossbowFinisherTimeline.HIT_2 -> {
                sound(level, target, ModSounds.ARROW_IMPACT.get(), 1.0F, 0.9F);
                sound(level, target, SoundEvents.ARROW_HIT, 1.0F, 0.9F);
                sound(level, target, SoundEvents.PLAYER_ATTACK_STRONG, 0.8F, 0.8F);
                hitEffects(level, target, 0);
            }
            case CrossbowFinisherTimeline.HEARTBEAT, CrossbowFinisherTimeline.HEARTBEAT + 5 ->
                    sound(level, attacker, ModSounds.FINISHER_HEARTBEAT.get(), 1.0F, 0.8F);
            case CrossbowFinisherTimeline.HIT_3 -> {
                sound(level, target, ModSounds.ARROW_IMPACT.get(), 1.3F, 0.75F);
                sound(level, target, ModSounds.FINISHER_KILL.get(), 0.9F, 1.2F);
                sound(level, target, SoundEvents.ARROW_HIT_PLAYER, 1.0F, 0.8F);
                sound(level, target, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.9F);
                hitEffects(level, target, 0);
            }
            case CrossbowFinisherTimeline.STAND -> {
                if (attacker instanceof Player p) {
                    ModAnimations.stop(p);
                }
            }
            default -> {
            }
        }
        for (int slot = 0; slot < 3; slot++) {
            Vec3 bolt = propPos(active, slot);
            int[] flying = {CrossbowFinisherTimeline.SHOT_1, CrossbowFinisherTimeline.HIT_1,
                    CrossbowFinisherTimeline.SHOT_2, CrossbowFinisherTimeline.HIT_2,
                    CrossbowFinisherTimeline.SHOT_3, CrossbowFinisherTimeline.HIT_3};
            if (bolt != null && tick > flying[slot * 2] && tick < flying[slot * 2 + 1]) {
                level.addParticle(ParticleTypes.CRIT, bolt.x, bolt.y, bolt.z, 0.0, 0.0, 0.0);
                glint(level, bolt.x, bolt.y, bolt.z, 0.0, 0.0, 0.0);
            }
        }
    }

    /** Spear: vanish, the enemy looks around, charge from behind, run through, pose. */
    private static void spearEvent(ClientLevel level, Active active, int tick, Entity attacker, Entity target) {
        SpearFinisherTimeline spear = (SpearFinisherTimeline) active.timeline;
        switch (tick) {
            case 0 -> {
                // The player is gone in a gust.
                Vec3 at = spear.vanishPoint();
                soundAt(level, at, SoundEvents.LUNGE_1.value(), 1.0F, 0.9F);
                soundAt(level, at, SoundEvents.WIND_CHARGE_BURST.value(), 0.6F, 1.3F);
                ring(level, at, ParticleTypes.CLOUD, 16, 0.12);
            }
            case 8, 18 -> sound(level, target, ModSounds.FINISHER_HEARTBEAT.get(), 1.0F, 0.85F);
            case SpearFinisherTimeline.CHARGE -> {
                soundAt(level, spear.chargeFrom(), ModSounds.DUAL_DASH.get(), 1.0F, 0.8F);
                soundAt(level, spear.chargeFrom(), SoundEvents.LUNGE_2.value(), 1.0F, 0.8F);
                soundAt(level, spear.chargeFrom(), SoundEvents.SPEAR_USE.value(), 1.0F, 0.9F);
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_SPEAR_CHARGE, 1);
                }
            }
            case SpearFinisherTimeline.IMPACT - 2 -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_SPEAR_THRUST, 1);
                }
            }
            case SpearFinisherTimeline.IMPACT -> {
                sound(level, target, ModSounds.PIERCE.get(), 1.2F, 0.75F);
                sound(level, target, ModSounds.FINISHER_IMPACT.get(), 0.9F, 1.1F);
                sound(level, target, SoundEvents.SPEAR_HIT.value(), 1.0F, 0.8F);
                sound(level, target, SoundEvents.PLAYER_ATTACK_STRONG, 1.0F, 0.7F);
                sound(level, target, SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 0.9F);
                hitEffects(level, target, 0);
                if (target != null) {
                    // Sparks bursting out of the front of the chest.
                    Vec3 chest = target.position().add(0.0, target.getBbHeight() * 0.6, 0.0);
                    Vec3 out = FinisherTimeline.forward(target.getYRot());
                    for (int i = 0; i < 12; i++) {
                        level.addParticle(ParticleTypes.CRIT, chest.x, chest.y, chest.z,
                                out.x * 0.6 + (level.getRandom().nextDouble() - 0.5) * 0.3, (level.getRandom().nextDouble() - 0.3) * 0.3,
                                out.z * 0.6 + (level.getRandom().nextDouble() - 0.5) * 0.3);
                    }
                    for (int i = 0; i < 6; i++) {
                        level.addParticle(ParticleTypes.DAMAGE_INDICATOR, chest.x, chest.y, chest.z,
                                out.x * 0.2, 0.1, out.z * 0.2);
                    }
                }
            }
            case SpearFinisherTimeline.KILL -> {
                sound(level, attacker, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8F, 0.6F);
                sound(level, attacker, SoundEvents.BREEZE_SLIDE, 0.9F, 0.7F); // feet skidding
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_SPEAR_POSE, 1);
                }
            }
            case SpearFinisherTimeline.PLANT -> {
                // The front foot stamps down and the slide stops.
                Vec3 at = spear.posePoint();
                soundAt(level, at, SoundEvents.PLAYER_BIG_FALL, 1.0F, 0.75F);
                soundAt(level, at, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.7F, 0.7F);
                ring(level, at, ParticleTypes.CLOUD, 14, 0.08);
            }
            default -> {
            }
        }
        if (tick > SpearFinisherTimeline.KILL && tick < SpearFinisherTimeline.PLANT && attacker != null) {
            // Dust kicked up by the skid.
            level.addParticle(ParticleTypes.CLOUD, attacker.getX(), attacker.getY() + 0.1, attacker.getZ(), 0.0, 0.03, 0.0);
        }
        if (tick > SpearFinisherTimeline.CHARGE && tick < SpearFinisherTimeline.IMPACT && attacker != null) {
            // Speed trail behind the charging player.
            level.addParticle(ParticleTypes.CLOUD, attacker.getX(), attacker.getY() + 0.3, attacker.getZ(), 0.0, 0.02, 0.0);
            level.addParticle(ParticleTypes.CRIT, attacker.getX(), attacker.getY() + 1.2, attacker.getZ(), 0.0, 0.0, 0.0);
        }
    }

    /**
     * Blood specks (hidden with showBlood=false, see BloodParticles). Read when used, not in a
     * static field: this class loads before the particle type is registered.
     */
    private static net.minecraft.core.particles.SimpleParticleType blood() {
        return com.betterpvp.registry.ModParticles.BLOOD.get();
    }

    /** Glove: a slow-motion barrage, the final punch loaded in close-up, the punch that sends it flying. */
    private static void gloveEvent(ClientLevel level, Active active, int tick, Entity attacker, Entity target) {
        GloveFinisherTimeline glove = (GloveFinisherTimeline) active.timeline;
        if (GloveFinisherTimeline.isBarrageHit(tick)) {
            int n = (tick - GloveFinisherTimeline.FIRST_HIT) / GloveFinisherTimeline.HIT_EVERY;
            sound(level, target, ModSounds.GLOVE_JAB.get(), 1.0F, 0.85F + 0.04F * n);
            blow(level, target);
            if (target != null) {
                // A spark of impact somewhere on the body each time.
                double up = target.getBbHeight() * (0.35 + 0.12 * (n % 5));
                double side = (n % 2 == 0 ? 0.22 : -0.22);
                Vec3 sideways = FinisherTimeline.forward(target.getYRot() + 90.0F);
                Vec3 at = target.position().add(0.0, up, 0.0).add(sideways.scale(side));
                level.addParticle(ParticleTypes.CRIT, at.x, at.y, at.z, 0.0, 0.05, 0.0);
                level.addParticle(ParticleTypes.CRIT, at.x, at.y, at.z, (level.getRandom().nextDouble() - 0.5) * 0.3, 0.1,
                        (level.getRandom().nextDouble() - 0.5) * 0.3);
                level.addParticle(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 0.0, 0.0, 0.0);
            }
        }
        switch (tick) {
            case 0 -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_GLOVE_BARRAGE, 2);
                }
                sound(level, attacker, ModSounds.GLOVE_BARRAGE.get(), 1.0F, 0.8F);
                sound(level, attacker, ModSounds.FINISHER_SLOWMO.get(), 0.6F, 1.0F);
            }
            case GloveFinisherTimeline.FINAL_ANIM -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_GLOVE_FINAL, 3);
                }
                sound(level, attacker, ModSounds.FINISHER_HEARTBEAT.get(), 1.0F, 0.8F);
            }
            case GloveFinisherTimeline.FINAL_ANIM + 7 -> sound(level, attacker, ModSounds.FINISHER_HEARTBEAT.get(), 1.0F, 0.8F);
            case GloveFinisherTimeline.PUNCH -> {
                sound(level, target, ModSounds.GLOVE_HEAVY.get(), 1.2F, 0.8F);
                blow(level, target);
                sound(level, target, ModSounds.FINISHER_IMPACT.get(), 1.0F, 1.0F);
                sound(level, target, ModSounds.PARRY_SUCCESS.get(), 0.5F, 0.7F);
                if (target != null) {
                    Vec3 face = target.position().add(0.0, target.getEyeHeight(), 0.0);
                    level.addParticle(ParticleTypes.EXPLOSION, face.x, face.y, face.z, 0.0, 0.0, 0.0);
                    for (int i = 0; i < 10; i++) {
                        level.addParticle(blood(), face.x, face.y, face.z, (level.getRandom().nextDouble() - 0.5) * 0.3,
                                level.getRandom().nextDouble() * 0.2, (level.getRandom().nextDouble() - 0.5) * 0.3);
                    }
                }
            }
            case GloveFinisherTimeline.LANDED -> {
                if (target != null) {
                    soundAt(level, target.position(), SoundEvents.PLAYER_BIG_FALL, 1.1F, 0.7F);
                    ring(level, target.position(), ParticleTypes.CLOUD, 12, 0.08);
                }
            }
            default -> {
            }
        }
    }

    /** Katana (v1.2.0): through the enemy in a streak, a long wait with the blade out, the sheath, and only then the cut. */
    private static void katanaEvent(ClientLevel level, Active active, int tick, Entity attacker, Entity target) {
        KatanaFinisherTimeline katana = (KatanaFinisherTimeline) active.timeline;
        switch (tick) {
            case KatanaFinisherTimeline.DRAW -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_KATANA_THROUGH, 1);
                }
                sound(level, attacker, ModSounds.IAI.get(), 1.0F, 1.0F);
            }
            case KatanaFinisherTimeline.THROUGH -> {
                sound(level, target, ModSounds.FINISHER_WHOOSH.get(), 1.0F, 1.3F);
                if (target != null) {
                    Vec3 chest = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
                    level.addParticle(ParticleTypes.SWEEP_ATTACK, chest.x, chest.y, chest.z, 0.0, 0.0, 0.0);
                    glint(level, chest.x, chest.y, chest.z, 0.0, 0.0, 0.0);
                }
            }
            case KatanaFinisherTimeline.ARRIVED -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_KATANA_WAIT, 3);
                }
            }
            case KatanaFinisherTimeline.BEHIND + 4, KatanaFinisherTimeline.BEHIND + 12, KatanaFinisherTimeline.BEHIND + 20 ->
                    sound(level, attacker, ModSounds.FINISHER_HEARTBEAT.get(), 1.0F, 0.75F);
            case KatanaFinisherTimeline.SHEATHE_START -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_KATANA_SHEATHE, 2);
                }
                sound(level, attacker, ModSounds.SHEATHE.get(), 1.0F, 1.0F);
            }
            case KatanaFinisherTimeline.SHEATHE -> {
                Vec3 at = katana.targetPos();
                soundAt(level, at, ModSounds.FINISHER_SLASH.get(), 1.2F, 1.1F);
                soundAt(level, at, ModSounds.FINISHER_IMPACT.get(), 0.9F, 1.2F);
                hitEffects(level, target, 0);
                if (target != null) {
                    Vec3 chest = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
                    for (int i = 0; i < 18; i++) {
                        level.addParticle(blood(), chest.x, chest.y, chest.z, (level.getRandom().nextDouble() - 0.5) * 0.35,
                                level.getRandom().nextDouble() * 0.2, (level.getRandom().nextDouble() - 0.5) * 0.35);
                    }
                }
            }
            default -> {
            }
        }
    }

    /** Bastão (v1.2.0): four strikes on the body, then the sweep that sends it flying. */
    private static void staffEvent(ClientLevel level, Active active, int tick, Entity attacker, Entity target) {
        if (StaffFinisherTimeline.isStrike(tick)) {
            blow(level, target);
            sound(level, target, ModSounds.GLOVE_JAB.get(), 1.0F, 0.7F);
            sound(level, target, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.7F, 1.2F);
            if (target != null) {
                Vec3 at = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
                level.addParticle(ParticleTypes.CRIT, at.x, at.y, at.z, 0.0, 0.1, 0.0);
                level.addParticle(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 0.0, 0.0, 0.0);
            }
        }
        switch (tick) {
            case StaffFinisherTimeline.STRIKES_ANIM -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_STAFF_STRIKES, 2);
                }
            }
            case StaffFinisherTimeline.SWEEP_ANIM -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_STAFF_SWEEP, 2);
                }
                sound(level, attacker, ModSounds.HEAVY_SWING.get(), 1.0F, 0.9F);
                sound(level, attacker, ModSounds.FINISHER_WHOOSH.get(), 0.9F, 0.8F);
            }
            case StaffFinisherTimeline.SWEEP -> {
                sound(level, target, ModSounds.HEAVY_HIT.get(), 1.1F, 0.9F);
                sound(level, target, ModSounds.FINISHER_IMPACT.get(), 1.0F, 1.0F);
                hitEffects(level, target, 0);
                if (target != null) {
                    ring(level, target.position(), ParticleTypes.CLOUD, 12, 0.1);
                }
            }
            default -> {
            }
        }
    }

    /** Scythe: strides in, hooks the enemy up on the blade, swings it over and smashes it down. */
    private static void scytheEvent(ClientLevel level, Active active, int tick, Entity attacker, Entity target) {
        ScytheFinisherTimeline scythe = (ScytheFinisherTimeline) active.timeline;
        switch (tick) {
            case 3, 8 -> sound(level, attacker, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.4F, 0.8F); // strides
            case ScytheFinisherTimeline.HOOK_SWING -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.SCYTHE_UPPERCUT, 1);
                }
                sound(level, attacker, ModSounds.SCYTHE_UPPERCUT.get(), 1.0F, 0.85F);
            }
            case ScytheFinisherTimeline.HOOK -> {
                sound(level, target, ModSounds.PIERCE.get(), 1.0F, 0.8F);
                sound(level, target, ModSounds.FINISHER_IMPACT.get(), 0.8F, 1.1F);
                sound(level, target, SoundEvents.PLAYER_ATTACK_STRONG, 1.0F, 0.7F);
                hitEffects(level, target, 0);
                if (target != null) {
                    Vec3 belly = target.position().add(0.0, target.getBbHeight() * 0.45, 0.0);
                    for (int i = 0; i < 14; i++) {
                        level.addParticle(blood(), belly.x, belly.y, belly.z, (level.getRandom().nextDouble() - 0.5) * 0.25,
                                0.1 + level.getRandom().nextDouble() * 0.2, (level.getRandom().nextDouble() - 0.5) * 0.25);
                    }
                }
            }
            case ScytheFinisherTimeline.HOOK + 4 -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_SCYTHE_LIFT, 3);
                }
            }
            case ScytheFinisherTimeline.RAISED, ScytheFinisherTimeline.RAISED + 8 ->
                    sound(level, target, ModSounds.FINISHER_HEARTBEAT.get(), 1.0F, 0.8F);
            case ScytheFinisherTimeline.SLAM_SWING -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_SCYTHE_SLAM, 1);
                }
                sound(level, attacker, ModSounds.HEAVY_SWING.get(), 1.0F, 0.8F);
                sound(level, attacker, ModSounds.FINISHER_WHOOSH.get(), 0.9F, 0.7F);
            }
            case ScytheFinisherTimeline.SLAM -> {
                Vec3 at = scythe.targetPos();
                soundAt(level, at, ModSounds.GROUND_SLAM.get(), 1.2F, 0.9F);
                soundAt(level, at, ModSounds.HEAVY_HIT.get(), 1.1F, 0.8F);
                soundAt(level, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.0F, 0.8F);
                ring(level, at, ParticleTypes.CLOUD, 18, 0.12);
                ring(level, at, ParticleTypes.CAMPFIRE_COSY_SMOKE, 8, 0.03);
                for (int i = 0; i < 12; i++) {
                    level.addParticle(blood(), at.x, at.y + 0.3, at.z, (level.getRandom().nextDouble() - 0.5) * 0.4,
                            level.getRandom().nextDouble() * 0.25, (level.getRandom().nextDouble() - 0.5) * 0.4);
                }
            }
            default -> {
            }
        }
        if (tick > ScytheFinisherTimeline.HOOK && tick < ScytheFinisherTimeline.SLAM && target != null && tick % 4 == 0) {
            // Dripping off the blade while it hangs there.
            level.addParticle(blood(), target.getX(), target.getY() + 0.6, target.getZ(), 0.0, -0.05, 0.0);
        }
    }

    /**
     * Dagger: gone into the shadows, the enemy searches, the player creeps up behind it, a hand
     * over its mouth and three stabs in the back, it drops, the player vanishes again.
     */
    private static void daggerEvent(ClientLevel level, Active active, int tick, Entity attacker, Entity target) {
        DaggerFinisherTimeline dagger = (DaggerFinisherTimeline) active.timeline;
        switch (tick) {
            case 0 -> {
                // Melts into the shadows where they stood.
                Vec3 at = attacker != null ? attacker.position() : dagger.sneakFrom();
                soundAt(level, at, ModSounds.DAGGER_STEALTH_IN.get(), 1.0F, 0.9F);
                ring(level, at, ParticleTypes.LARGE_SMOKE, 12, 0.04);
            }
            case 8, 20 -> sound(level, target, ModSounds.FINISHER_HEARTBEAT.get(), 1.0F, 0.85F);
            case DaggerFinisherTimeline.SNEAK -> {
                soundAt(level, dagger.sneakFrom(), ModSounds.DAGGER_STEALTH_OUT.get(), 0.6F, 0.8F);
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_DAGGER_SNEAK, 3);
                }
            }
            case DaggerFinisherTimeline.SNEAK + 5, DaggerFinisherTimeline.SNEAK + 11, DaggerFinisherTimeline.SNEAK + 17 ->
                    sound(level, attacker, SoundEvents.WOOL_STEP, 0.25F, 0.8F); // soft steps
            case DaggerFinisherTimeline.GRAB - 1 -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_DAGGER_STAB, 1);
                }
            }
            case DaggerFinisherTimeline.GRAB -> {
                // The hand clamps over the mouth: a muffled grunt.
                sound(level, target, SoundEvents.PLAYER_ATTACK_WEAK, 0.9F, 0.6F);
                sound(level, target, SoundEvents.WOOL_PLACE, 1.0F, 0.6F);
                sound(level, target, ModSounds.FINISHER_SLOWMO.get(), 0.5F, 1.4F);
            }
            case DaggerFinisherTimeline.STAB_1, DaggerFinisherTimeline.STAB_2, DaggerFinisherTimeline.STAB_3 -> {
                boolean last = tick == DaggerFinisherTimeline.STAB_3;
                sound(level, target, ModSounds.DAGGER_BACKSTAB.get(), last ? 1.1F : 0.8F, last ? 0.85F : 1.05F);
                sound(level, target, ModSounds.PIERCE.get(), 0.7F, 1.2F);
                if (last) {
                    sound(level, target, ModSounds.FINISHER_IMPACT.get(), 0.8F, 1.2F);
                }
                hitEffects(level, target, 0);
                if (attacker != null && target != null) {
                    // Blood from the back, toward the player.
                    Vec3 toPlayer = attacker.position().subtract(target.position()).multiply(1.0, 0.0, 1.0).normalize();
                    Vec3 back = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0).add(toPlayer.scale(0.25));
                    for (int i = 0; i < (last ? 14 : 8); i++) {
                        double spread = (level.getRandom().nextDouble() - 0.5) * 0.3;
                        level.addParticle(blood(), back.x, back.y, back.z, toPlayer.x * 0.2 + spread,
                                (level.getRandom().nextDouble() - 0.4) * 0.2, toPlayer.z * 0.2 - spread);
                    }
                }
            }
            case DaggerFinisherTimeline.KILL + 10 -> sound(level, target, SoundEvents.PLAYER_BIG_FALL, 1.0F, 0.8F); // face down
            case DaggerFinisherTimeline.VANISH -> {
                Vec3 at = dagger.behindPoint();
                soundAt(level, at, ModSounds.DAGGER_STEALTH_IN.get(), 1.0F, 1.0F);
                ring(level, at, ParticleTypes.LARGE_SMOKE, 14, 0.05);
                for (int i = 0; i < 10; i++) {
                    level.addParticle(ParticleTypes.SMOKE, at.x + (level.getRandom().nextDouble() - 0.5) * 0.6,
                            at.y + level.getRandom().nextDouble() * 1.8, at.z + (level.getRandom().nextDouble() - 0.5) * 0.6, 0.0, 0.02, 0.0);
                }
                if (attacker instanceof Player p) {
                    ModAnimations.stop(p);
                }
            }
            default -> {
            }
        }
    }

    /** Sword stab: walk up, plunge the sword in, close-up, pull it out and walk on. */
    private static void stabEvent(ClientLevel level, int tick, Entity attacker, Entity target) {
        switch (tick) {
            case 0 -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_STAB_WALK, 3);
                }
            }
            case 4, 9 -> sound(level, attacker, SoundEvents.ARMOR_EQUIP_IRON.value(), 0.35F, 0.8F); // footsteps and gear
            case StabFinisherTimeline.THRUST -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_STAB_PLUNGE, 1);
                }
            }
            case StabFinisherTimeline.PLUNGE -> {
                sound(level, target, ModSounds.PIERCE.get(), 1.0F, 0.9F);
                sound(level, target, ModSounds.STAB.get(), 0.8F, 0.85F);
                sound(level, target, ModSounds.FINISHER_IMPACT.get(), 0.7F, 1.2F);
                hitEffects(level, target, 0);
                if (attacker != null && target != null) {
                    // Through and out the back: sparks and blood from behind.
                    Vec3 through = target.position().subtract(attacker.position()).multiply(1.0, 0.0, 1.0).normalize();
                    Vec3 back = target.position().add(0.0, target.getBbHeight() * 0.6, 0.0).add(through.scale(0.35));
                    for (int i = 0; i < 10; i++) {
                        double spread = (level.getRandom().nextDouble() - 0.5) * 0.25;
                        level.addParticle(i % 2 == 0 ? blood() : ParticleTypes.CRIT, back.x, back.y, back.z,
                                through.x * 0.35 + spread, (level.getRandom().nextDouble() - 0.2) * 0.2, through.z * 0.35 - spread);
                    }
                }
            }
            case StabFinisherTimeline.CLOSE_UP + 2, StabFinisherTimeline.CLOSE_UP + 12 ->
                    sound(level, target, ModSounds.FINISHER_HEARTBEAT.get(), 1.0F, 0.85F);
            case StabFinisherTimeline.PULL -> {
                sound(level, target, ModSounds.FINISHER_SLASH.get(), 0.9F, 0.75F);
                sound(level, target, ModSounds.PIERCE.get(), 0.6F, 1.3F);
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_STAB_PULL, 1);
                }
                if (target instanceof LivingEntity living) {
                    hitEffects(level, living, 0);
                }
            }
            case StabFinisherTimeline.PULL + 5 -> {
                // The blood flick: a red arc off the blade, and a sharp swish.
                sound(level, attacker, ModSounds.FINISHER_WHOOSH.get(), 0.7F, 1.8F);
                if (attacker != null) {
                    Vec3 side = attacker.getLookAngle().cross(new Vec3(0.0, 1.0, 0.0)).normalize();
                    for (int i = 0; i < 9; i++) {
                        double a = i / 8.0;
                        Vec3 p = attacker.position().add(side.scale(0.5 + 0.5 * a)).add(0.0, 1.0 - 0.8 * a, 0.0);
                        level.addParticle(blood(), p.x, p.y, p.z, side.x * 0.15, -0.05, side.z * 0.15);
                    }
                }
            }
            case StabFinisherTimeline.KILL + 6 -> sound(level, target, SoundEvents.PLAYER_BIG_FALL, 0.9F, 0.8F); // the body drops
            case StabFinisherTimeline.WALK_ON -> {
                // The pull is a one-shot (rip out + blood flick); keep walking on with the loop.
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_STAB_WALK, 2);
                }
            }
            default -> {
            }
        }
    }

    /** Mace chain: slow-motion mace to the face, the enemy falls, raise and slam. */
    private static void maceChainEvent(ClientLevel level, Active active, int tick, Entity attacker, Entity target) {
        MaceChainFinisherTimeline chain = (MaceChainFinisherTimeline) active.timeline;
        switch (tick) {
            case 0 -> {
                soundAt(level, chain.maceAt(0.0F), ModSounds.MACE_THROW.get(), 1.0F, 0.7F);
                soundAt(level, chain.maceAt(0.0F), ModSounds.FINISHER_SLOWMO.get(), 0.9F, 1.0F);
            }
            case 12 -> sound(level, target, ModSounds.FINISHER_HEARTBEAT.get(), 1.0F, 0.8F);
            case MaceChainFinisherTimeline.HIT -> {
                sound(level, target, SoundEvents.MACE_SMASH_AIR, 1.0F, 0.8F);
                sound(level, target, ModSounds.HEAVY_HIT.get(), 1.0F, 1.1F);
                sound(level, target, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.7F);
                hitEffects(level, target, 0);
            }
            case MaceChainFinisherTimeline.HIT + 2 -> soundAt(level, chain.maceAt(MaceChainFinisherTimeline.HIT), ModSounds.MACE_THROW.get(), 0.8F, 1.2F);
            case MaceChainFinisherTimeline.GROUND -> {
                sound(level, target, SoundEvents.PLAYER_BIG_FALL, 1.0F, 0.8F);
                if (target != null) {
                    ring(level, target.position(), ParticleTypes.CLOUD, 12, 0.08);
                }
            }
            case MaceChainFinisherTimeline.RAISE -> {
                sound(level, attacker, ModSounds.MACE_THROW.get(), 1.0F, 0.8F);
                sound(level, attacker, ModSounds.FINISHER_WHOOSH.get(), 0.8F, 0.7F);
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_MACE_RAISE, 1); // the whip
                }
            }
            case MaceChainFinisherTimeline.SLAM -> {
                sound(level, target, ModSounds.DIVE.get(), 0.9F, 1.9F);
                soundAt(level, chain.maceAt(MaceChainFinisherTimeline.SLAM), ModSounds.HEAVY_SWING.get(), 1.2F, 0.6F);
                soundAt(level, chain.maceAt(MaceChainFinisherTimeline.SLAM), ModSounds.FINISHER_WHOOSH.get(), 1.0F, 1.3F);
            }
            case MaceChainFinisherTimeline.IMPACT -> {
                sound(level, target, ModSounds.GROUND_SLAM.get(), 1.4F, 0.8F);
                sound(level, target, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.0F, 0.6F);
                if (target != null) {
                    groundCrack(level, target.position(), 8, 3.0);
                    shockwave(level, target.position(), 3.0);
                }
                sound(level, target, ModSounds.FINISHER_IMPACT.get(), 1.3F, 0.75F);
                sound(level, target, SoundEvents.GENERIC_EXPLODE.value(), 0.5F, 0.7F);
                if (target != null) {
                    Vec3 ground = target.position();
                    level.addParticle(ParticleTypes.EXPLOSION, ground.x, ground.y + 0.3, ground.z, 0.0, 0.0, 0.0);
                    ring(level, ground, ParticleTypes.CLOUD, 36, 0.3);
                    BlockState below = level.getBlockState(target.blockPosition().below());
                    if (!below.isAir()) {
                        ring(level, ground, new BlockParticleOption(ParticleTypes.BLOCK, below), 28, 0.28);
                    }
                    hitEffects(level, target, 0);
                }
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ props (client-only entities)

    /** Ids far below anything the server hands out, unique per finisher and slot. */
    private static final int PROP_ID_BASE = -1_000_000;

    private static void updateProps(ClientLevel level, Active active, float t) {
        List<FinisherTimeline.Prop> wanted = t > active.timeline.end() ? List.of() : active.timeline.props(t);
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (FinisherTimeline.Prop prop : wanted) {
            seen.add(prop.slot());
            Entity entity = active.props.get(prop.slot());
            boolean fresh = entity == null || entity.isRemoved();
            if (fresh) {
                entity = createProp(level, prop.kind());
                if (entity == null) {
                    continue;
                }
                entity.setId(PROP_ID_BASE - active.attackerId * 8 - prop.slot());
                if (entity instanceof net.minecraft.world.entity.projectile.Projectile projectile
                        && level.getEntity(active.attackerId) instanceof Player owner) {
                    projectile.setOwner(owner); // the mace chain is drawn to its owner's hand
                }
            }
            entity.setPos(prop.pos());
            entity.setDeltaMovement(Vec3.ZERO);
            entity.setYRot(prop.yaw());
            entity.setXRot(prop.pitch());
            if (fresh) {
                entity.setOldPosAndRot();
                level.addEntity(entity);
                active.props.put(prop.slot(), entity);
            }
            entity.setSharedFlagOnFire(prop.burning());
        }
        active.props.entrySet().removeIf(entry -> {
            if (seen.contains(entry.getKey())) {
                return false;
            }
            level.removeEntity(entry.getValue().getId(), Entity.RemovalReason.DISCARDED);
            return true;
        });
    }

    private static Entity createProp(ClientLevel level, FinisherTimeline.PropKind kind) {
        Entity entity = switch (kind) {
            case ARROW -> {
                AbstractArrow arrow = EntityTypes.ARROW.create(level, EntitySpawnReason.LOAD);
                if (arrow != null) {
                    arrow.setNoPhysics(true);
                }
                yield arrow;
            }
            case TNT_MINECART -> EntityTypes.TNT_MINECART.create(level, EntitySpawnReason.LOAD);
            case MACE_CHAIN -> com.betterpvp.registry.ModEntities.MACE_CHAIN.get().create(level, EntitySpawnReason.LOAD);
            case TRIDENT -> {
                ThrownTrident trident = EntityTypes.TRIDENT.create(level, EntitySpawnReason.LOAD);
                if (trident != null) {
                    trident.setNoPhysics(true);
                }
                yield trident;
            }
        };
        if (entity != null) {
            entity.setNoGravity(true);
        }
        return entity;
    }

    private static void removeProps(ClientLevel level, Active active) {
        for (Entity entity : active.props.values()) {
            level.removeEntity(entity.getId(), Entity.RemovalReason.DISCARDED);
        }
        active.props.clear();
    }

    private static Vec3 propPos(Active active, int slot) {
        Entity entity = active.props.get(slot);
        return entity != null && !entity.isRemoved() ? entity.position() : null;
    }

    private static void soundAt(ClientLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        if (at != null) {
            level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch, false);
        }
    }

    /**
     * The ground splitting: {@code rays} cracks of block fragments running out from {@code center},
     * a column of dust and debris thrown up.
     */
    private static void groundCrack(ClientLevel level, Vec3 center, int rays, double length) {
        BlockState below = level.getBlockState(BlockPos.containing(center.x, center.y - 0.5, center.z));
        ParticleOptions chunk = below.isAir() ? ParticleTypes.CLOUD : new BlockParticleOption(ParticleTypes.BLOCK, below);
        double offset = level.getRandom().nextDouble() * Math.PI;
        for (int r = 0; r < rays; r++) {
            double angle = offset + r * Math.PI * 2.0 / rays + (level.getRandom().nextDouble() - 0.5) * 0.4;
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);
            double reach = length * (0.6 + 0.4 * level.getRandom().nextDouble());
            for (double d = 0.3; d < reach; d += 0.18) {
                double jag = Math.sin(d * 5.0 + r) * 0.08;
                double x = center.x + dx * d - dz * jag;
                double z = center.z + dz * d + dx * jag;
                level.addParticle(chunk, x, center.y + 0.05, z, dx * 0.05, 0.12 + level.getRandom().nextDouble() * 0.15, dz * 0.05);
            }
        }
        for (int i = 0; i < 16; i++) {
            level.addParticle(chunk, center.x, center.y + 0.2, center.z,
                    (level.getRandom().nextDouble() - 0.5) * 0.5, 0.35 + level.getRandom().nextDouble() * 0.4,
                    (level.getRandom().nextDouble() - 0.5) * 0.5);
            level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, center.x + (level.getRandom().nextDouble() - 0.5),
                    center.y + 0.1, center.z + (level.getRandom().nextDouble() - 0.5), 0.0, 0.03, 0.0);
        }
    }

    /** A ring of wind blasting outward along the ground. */
    private static void shockwave(ClientLevel level, Vec3 center, double radius) {
        for (int i = 0; i < 36; i++) {
            double a = i * Math.PI * 2.0 / 36;
            double dx = Math.cos(a);
            double dz = Math.sin(a);
            level.addParticle(ParticleTypes.CLOUD, center.x + dx * 0.4, center.y + 0.15, center.z + dz * 0.4,
                    dx * radius * 0.16, 0.01, dz * radius * 0.16);
            if (i % 6 == 0) {
                level.addParticle(ParticleTypes.GUST, center.x + dx * radius * 0.5, center.y + 0.4, center.z + dz * radius * 0.5, 0.0, 0.0, 0.0);
            }
        }
    }

    /** A flat ring of particles flying outward from {@code center}. */
    private static void ring(ClientLevel level, Vec3 center, ParticleOptions particle, int points, double speed) {
        for (int i = 0; i < points; i++) {
            double angle = i * (Math.PI * 2.0 / points);
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);
            level.addParticle(particle, center.x + dx * 0.3, center.y + 0.1, center.z + dz * 0.3, dx * speed, 0.05, dz * speed);
        }
    }

    /** A spark of light that is gone in a blink (END_ROD lives for seconds and ends up in front of the camera). */
    private static void glint(ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
        net.minecraft.client.particle.Particle particle = Minecraft.getInstance().particleEngine
                .createParticle(ParticleTypes.END_ROD, x, y, z, dx, dy, dz);
        if (particle != null) {
            particle.setLifetime(7 + level.getRandom().nextInt(4));
        }
    }

    /** Sweep + crit particles on the target and a red hurt flash. */
    private static void hitEffects(ClientLevel level, Entity target, int sweeps) {
        if (!(target instanceof LivingEntity living)) {
            return;
        }
        Vec3 chest = living.position().add(0.0, living.getBbHeight() * 0.6, 0.0);
        for (int i = 0; i < sweeps; i++) {
            level.addParticle(ParticleTypes.SWEEP_ATTACK, chest.x + (level.getRandom().nextDouble() - 0.5) * 0.4,
                    chest.y + (level.getRandom().nextDouble() - 0.5) * 0.4, chest.z + (level.getRandom().nextDouble() - 0.5) * 0.4,
                    0.0, 0.0, 0.0);
        }
        for (int i = 0; i < 5; i++) {
            level.addParticle(ParticleTypes.CRIT, chest.x, chest.y, chest.z,
                    (level.getRandom().nextDouble() - 0.5) * 0.6, level.getRandom().nextDouble() * 0.3, (level.getRandom().nextDouble() - 0.5) * 0.6);
        }
        living.hurtDuration = 6;
        living.hurtTime = 6;
        blow(level, target);
    }

    /** The victim reacts, the attacker's animation catches, a golden ring opens ({@link Impact}). */
    private static void blow(ClientLevel level, Entity target) {
        if (scripted == null || target == null || target.getId() != scripted.targetId) {
            return;
        }
        FinisherTimeline timeline = scripted.timeline;
        boolean posed = timeline.targetSink(scriptedTick) != 0.0F || timeline.targetLean(scriptedTick) != 0.0F
                || timeline.target(scriptedTick).pos().y > timeline.target(0.0F).pos().y + 0.2;
        Impact.hit(level, level.getEntity(scripted.attackerId), target, posed);
    }

    /** Sword: face-off, leap, strike on empty ground, close-up, black slash. */
    private static void swordEvent(Minecraft minecraft, ClientLevel level, Active active, int tick, Entity attacker, Entity target) {
        switch (tick) {
            case 0 -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_STANCE, 2);
                }
            }
            case SwordFinisherTimeline.SCENE_2 -> {
                sound(level, target, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, 0.7F);
                if (target instanceof Avatar p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_LEAP, 2);
                }
            }
            case SwordFinisherTimeline.SCENE_3 -> {
                if (attacker instanceof Player p) {
                    ModAnimations.play(p, WeaponAnimations.FINISHER_READY, 1);
                }
                // Gone in a blink: an afterimage of light where the player stood.
                Vec3 was = active.timeline.attacker(0.0F).pos();
                soundAt(level, was, ModSounds.DUAL_DASH.get(), 0.7F, 1.4F);
                for (int i = 0; i < 18; i++) {
                    double y = i / 18.0 * 1.8;
                    glint(level, was.x, was.y + y, was.z,
                            (level.getRandom().nextDouble() - 0.5) * 0.05, 0.01, (level.getRandom().nextDouble() - 0.5) * 0.05);
                }
                ring(level, was, ParticleTypes.CLOUD, 12, 0.1);
            }
            case SwordFinisherTimeline.STRIKE -> {
                // The enemy's sword hits empty ground.
                Vec3 ground = active.timeline.attacker(0.0F).pos();
                level.playLocalSound(ground.x, ground.y, ground.z, SoundEvents.PLAYER_ATTACK_WEAK, SoundSource.PLAYERS, 1.0F, 0.6F, false);
                level.playLocalSound(ground.x, ground.y, ground.z, SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 0.5F, 1.4F, false);
                for (int i = 0; i < 8; i++) {
                    level.addParticle(ParticleTypes.CRIT, ground.x, ground.y + 0.1, ground.z,
                            (level.getRandom().nextDouble() - 0.5) * 0.4, 0.2, (level.getRandom().nextDouble() - 0.5) * 0.4);
                }
                if (target instanceof Avatar p) {
                    ModAnimations.play(p, WeaponAnimations.HEAVY_SWING, 1);
                } else if (target instanceof LivingEntity living) {
                    living.swing(InteractionHand.MAIN_HAND);
                }
            }
            case SwordFinisherTimeline.CONFUSED -> {
                // "?" over a mob's head (players keep their name tag).
                if (target instanceof LivingEntity living && !(target instanceof Player)) {
                    active.previousName = living.getCustomName();
                    active.previousNameVisible = living.isCustomNameVisible();
                    active.renamed = true;
                    living.setCustomName(Component.literal("?"));
                    living.setCustomNameVisible(true);
                }
            }
            case SwordFinisherTimeline.TURN -> {
                // A glint runs along the blade behind the enemy's back.
                Vec3 blade = active.timeline.attacker(SwordFinisherTimeline.TURN).pos().add(0.0, 0.8, 0.0);
                glint(level, blade.x, blade.y, blade.z, 0.0, 0.0, 0.0);
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, blade.x, blade.y, blade.z, 0.0, 0.02, 0.0);
                soundAt(level, blade, ModSounds.DUAL_SLASH.get(), 0.25F, 2.0F);
                sound(level, target, ModSounds.FINISHER_HEARTBEAT.get(), 1.0F, 0.75F);
            }
            case SwordFinisherTimeline.BLACK -> restoreName(minecraft, active);
            case SwordFinisherTimeline.SLASH_1 -> {
                sound(level, target, ModSounds.IAI.get(), 1.0F, 1.0F);
                sound(level, target, ModSounds.FINISHER_SLASH.get(), 0.6F, 1.2F);
            }
            case SwordFinisherTimeline.SLASH_2 -> {
                sound(level, target, ModSounds.IAI.get(), 1.0F, 0.85F);
                sound(level, target, SoundEvents.PLAYER_ATTACK_STRONG, 0.8F, 0.7F);
            }
            case SwordFinisherTimeline.SHEATHE -> sound(level, attacker, ModSounds.SHEATHE.get(), 1.0F, 1.0F);
            default -> {
            }
        }
    }

    private static void sound(ClientLevel level, Entity at, SoundEvent sound, float volume, float pitch) {
        if (at != null) {
            level.playLocalSound(at.getX(), at.getY(), at.getZ(), sound, SoundSource.PLAYERS, volume, pitch, false);
        }
    }

    private static void restoreName(Minecraft minecraft, Active active) {
        if (!active.renamed || minecraft.level == null) {
            return;
        }
        active.renamed = false;
        if (minecraft.level.getEntity(active.targetId) instanceof LivingEntity living) {
            living.setCustomName(active.previousName);
            living.setCustomNameVisible(active.previousNameVisible);
        }
    }

    /**
     * The shot at {@code t}. A cutscene opens in first person: it starts at the attacker's own eyes and
     * pulls out to the script's first shot, unless that one is first person already.
     */
    private static CameraShot shot(Active active, float t, double targetEye) {
        FinisherTimeline timeline = active.timeline;
        CameraShot shot = timeline.camera(t, targetEye);
        LocalPlayer me = Minecraft.getInstance().player;
        if (t >= OPENING_TICKS || me == null || me.getId() != active.attackerId || timeline.hideAttacker(t)
                || shot.scene() != timeline.camera(0.0F, targetEye).scene()) {
            return shot;
        }
        Pose pose = timeline.attacker(t);
        Vec3 eyes = pose.pos().add(0.0, me.getEyeHeight(), 0.0);
        float k = Cinema.ease(t / OPENING_TICKS);
        return new CameraShot(Cinema.lerp(eyes, shot.pos(), k), Mth.rotLerp(k, pose.headYaw(), shot.yaw()),
                Mth.lerp(k, pose.pitch(), shot.pitch()), Mth.lerp(k, EYES_FOV, shot.fov()), shot.scene(), shot.roll() * k,
                shot.focus() == null ? null : eyes);
    }

    /** Whether the camera is still inside the local attacker's head. */
    private static boolean inEyes(Active active, float t) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (t >= OPENING_TICKS || me == null || me.getId() != active.attackerId) {
            return false;
        }
        Vec3 eyes = active.timeline.attacker(t).pos().add(0.0, me.getEyeHeight(), 0.0);
        return shot(active, t, 1.62).pos().distanceToSqr(eyes) < 0.65 * 0.65;
    }

    /** Moves the camera marker to this tick's shot. Cuts between shots don't interpolate. */
    private static void moveCamera(Active active, float t, boolean force) {
        Minecraft minecraft = Minecraft.getInstance();
        Entity target = minecraft.level.getEntity(active.targetId);
        double eye = target != null ? target.getEyeHeight() : 1.62;
        // The marker isn't ticked by the level, so nothing updates its "previous" position: set
        // both ends of this tick's interpolation ourselves. Frames between this tick and the next
        // render lerp(shot(t), shot(t + 1)), which lines up with the angles (computed per frame
        // at t + partial). A cut inside this tick holds the current shot; the next tick jumps.
        int end = active.timeline.end();
        CameraShot now = shot(active, Math.min(t, end), eye);
        CameraShot next = shot(active, Math.min(t + 1.0F, end), eye);
        Marker camera = active.camera;
        active.lastScene = now.scene();
        Vec3 from = unblocked(minecraft.level, now, camera);
        Vec3 to = next.scene() == now.scene() ? unblocked(minecraft.level, next, camera) : from;
        camera.setPos(to);
        camera.setYRot(now.yaw());
        camera.setXRot(now.pitch());
        camera.xo = from.x;
        camera.yo = from.y;
        camera.zo = from.z;
        camera.yRotO = now.yaw();
        camera.xRotO = now.pitch();
    }

    /**
     * Keeps the camera out of walls: if a block is between what the shot looks at and the
     * camera, the camera moves in to just in front of that block.
     */
    private static Vec3 unblocked(ClientLevel level, CameraShot shot, Entity camera) {
        Vec3 focus = shot.focus();
        if (focus == null || focus.distanceToSqr(shot.pos()) < 1.0E-4) {
            return shot.pos();
        }
        BlockHitResult hit = level.clip(new ClipContext(focus, shot.pos(), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, camera));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return shot.pos();
        }
        Vec3 back = focus.subtract(hit.getLocation()).normalize().scale(0.2);
        return hit.getLocation().add(back);
    }

    // ------------------------------------------------------------------ actors follow the script

    @SubscribeEvent
    static void onEntityTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (ACTIVE.isEmpty() || !entity.level().isClientSide()) {
            return;
        }
        for (Active active : ACTIVE.values()) {
            boolean isAttacker = entity.getId() == active.attackerId;
            boolean isTarget = entity.getId() == active.targetId;
            if (!isAttacker && !isTarget) {
                continue;
            }
            float t = entity.level().getGameTime() - active.start;
            if (t > active.timeline.end() || isTarget && (t >= active.timeline.kill() || !entity.isAlive())) {
                return; // after the kill the death animation plays normally
            }
            if (isAttacker && entity instanceof Player player) {
                boolean crouch = active.timeline.attackerCrouching(t);
                if (crouch) {
                    player.setForcedPose(net.minecraft.world.entity.Pose.CROUCHING);
                    active.crouched = true;
                } else if (active.crouched) {
                    player.setForcedPose(null);
                    active.crouched = false;
                }
            }
            Pose pose = isAttacker ? active.timeline.attacker(t) : active.timeline.target(t);
            entity.setPos(pose.pos());
            entity.setDeltaMovement(Vec3.ZERO);
            entity.setYRot(pose.yaw());
            entity.setXRot(pose.pitch());
            if (entity instanceof LivingEntity living) {
                living.setYBodyRot(pose.yaw());
                living.setYHeadRot(pose.headYaw());
            }
            return;
        }
    }

    // ------------------------------------------------------------------ camera angles, FOV, HUD

    @SubscribeEvent
    static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Active active = cinematic;
        Minecraft minecraft = Minecraft.getInstance();
        if (active == null || minecraft.level == null) {
            return;
        }
        Entity target = minecraft.level.getEntity(active.targetId);
        double eye = target != null ? target.getEyeHeight() : 1.62;
        float t = Math.min(active.time(minecraft.level, (float) event.getPartialTick()), active.timeline.end());
        CameraShot shot = shot(active, t, eye);
        event.setYaw(shot.yaw());
        event.setPitch(shot.pitch());
        event.setRoll(shot.roll());
        setInverted(minecraft, active.timeline.flash(t) == FinisherTimeline.FLASH_INVERT);
    }

    /** Impact frames: the vanilla "invert" post effect (the one used when spectating an Enderman). */
    private static void setInverted(Minecraft minecraft, boolean invert) {
        if (invert == inverted) {
            return;
        }
        inverted = invert;
        if (invert) {
            minecraft.gameRenderer.setPostEffect(INVERT);
        } else {
            minecraft.gameRenderer.clearPostEffect();
        }
    }

    @SubscribeEvent
    static void onFov(ViewportEvent.ComputeFov event) {
        Active active = cinematic;
        Minecraft minecraft = Minecraft.getInstance();
        if (active != null && minecraft.level != null) {
            float t = Math.min(active.time(minecraft.level, (float) event.getPartialTick()), active.timeline.end());
            event.setFOV(shot(active, t, 1.62).fov() - Impact.zoom((float) event.getPartialTick()));
        }
    }

    /** Hide the whole HUD during the cutscene (only the cinema overlay stays). */
    @SubscribeEvent
    static void onRenderGuiLayer(RenderGuiLayerEvent.Pre event) {
        if (cinematic != null && !OVERLAY.equals(event.getName())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onRenderHand(RenderHandEvent event) {
        if (cinematic != null) {
            event.setCanceled(true);
        }
    }

    /** No name tags over the actors' heads, except the "?" of the sword finisher. */
    @SubscribeEvent
    static void onNameTag(RenderNameTagEvent.CanRender event) {
        Active active = cinematic;
        if (active != null && !(active.renamed && event.getEntity().getId() == active.targetId)) {
            event.setCanRender(TriState.FALSE);
        }
    }

    /** Scenes seen through the enemy's eyes don't draw the enemy itself. */
    @SubscribeEvent
    static void onRenderLiving(RenderLivingEvent.Pre<?, ?, ?> event) {
        Active active = cinematic;
        Minecraft minecraft = Minecraft.getInstance();
        if (active == null || minecraft.level == null) {
            return;
        }
        float t = active.time(minecraft.level, (float) event.getPartialTick());
        if ((active.timeline.hideAttacker(t) || inEyes(active, t))
                && minecraft.level.getEntity(active.attackerId) instanceof LivingEntity attacker
                && event.getRenderState().entityType == attacker.getType()
                && attacker.position().distanceToSqr(event.getRenderState().x, event.getRenderState().y, event.getRenderState().z) < 0.25) {
            event.setCanceled(true);
            return;
        }
        if (active.timeline.hideTarget(t)
                && minecraft.level.getEntity(active.targetId) instanceof LivingEntity target
                && event.getRenderState().entityType == target.getType()
                && target.position().distanceToSqr(event.getRenderState().x, event.getRenderState().y, event.getRenderState().z) < 0.25) {
            event.setCanceled(true);
        }
    }

    /** Axe finisher: the enemy is bent face-down with its head in the ground (any viewer). */
    @SubscribeEvent
    static void onRenderLivingBury(RenderLivingEvent.Pre<?, ?, ?> event) {
        float amount = buryAmount(event.getRenderState());
        if (amount <= 0.0F) {
            return;
        }
        PoseStack poseStack = event.getPoseStack();
        float facing = 180.0F - event.getRenderState().bodyRot;
        poseStack.pushPose();
        poseStack.translate(0.0F, -AxeFinisherTimeline.BURY_DEPTH * amount, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(facing));
        poseStack.mulPose(Axis.XP.rotationDegrees(-AxeFinisherTimeline.BURY_TILT * amount)); // top of the body goes forward
        poseStack.mulPose(Axis.YP.rotationDegrees(-facing));
    }

    @SubscribeEvent
    static void onRenderLivingBuryPost(RenderLivingEvent.Post<?, ?, ?> event) {
        if (buryAmount(event.getRenderState()) > 0.0F) {
            event.getPoseStack().popPose();
        }
    }

    /** 0..1 for an entity buried by an axe finisher (matched by position, the render state has no id). */
    private static float buryAmount(LivingEntityRenderState state) {
        if (BURIED.isEmpty() && ACTIVE.isEmpty()) {
            return 0.0F;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return 0.0F;
        }
        for (Map.Entry<Integer, Long> entry : BURIED.entrySet()) {
            Entity entity = minecraft.level.getEntity(entry.getKey());
            if (entity != null && entity.position().distanceToSqr(state.x, state.y, state.z) < 0.25) {
                return 1.0F;
            }
        }
        // Easing in during the last ticks before the impact.
        for (Active active : ACTIVE.values()) {
            if (active.type != FinisherType.AXE) {
                continue;
            }
            Entity target = minecraft.level.getEntity(active.targetId);
            if (target != null && target.position().distanceToSqr(state.x, state.y, state.z) < 0.25) {
                return AxeFinisherTimeline.buryAmount(active.time(minecraft.level, state.partialTick));
            }
        }
        return 0.0F;
    }

    /** Buried entities keep their face-down pose while dying instead of tipping over sideways. */
    @SubscribeEvent
    @SuppressWarnings("unchecked")
    static void registerRenderModifiers(RegisterRenderStateModifiersEvent event) {
        Class<? extends EntityRenderer<? extends LivingEntity, ? extends LivingEntityRenderState>> livingRenderers =
                (Class<? extends EntityRenderer<? extends LivingEntity, ? extends LivingEntityRenderState>>) (Class<?>) LivingEntityRenderer.class;
        event.<LivingEntity, LivingEntityRenderState>registerEntityModifier(livingRenderers, (entity, state) -> {
            if (BURIED.containsKey(entity.getId()) || holdsScriptedPose(entity)) {
                state.deathTime = 0.0F;
            }
        });
    }

    /** A finisher target whose body is still posed by the script (e.g. lying on its back). */
    private static boolean holdsScriptedPose(LivingEntity entity) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return false;
        }
        for (Active active : ACTIVE.values()) {
            if (active.targetId == entity.getId()) {
                float t = active.time(minecraft.level, 0.0F);
                return active.timeline.targetLean(t) != 0.0F || active.timeline.targetSink(t) != 0.0F;
            }
        }
        return false;
    }

    @SubscribeEvent
    static void registerOverlay(RegisterGuiLayersEvent event) {
        event.registerAboveAll(OVERLAY, FinisherClient::renderOverlay);
    }

    /** Cinema bars during the cutscene, black screen at the end, then a short fade back. */
    /** Draws one {@link FinisherTimeline.ScreenFx} over the whole screen. */
    private static void renderScreenFx(GuiGraphicsExtractor graphics, int width, int height, FinisherTimeline.ScreenFx fx, float t) {
        float diagonal = (float) Math.sqrt(width * (double) width + height * (double) height);
        float s = fx.progress();
        int rgb = fx.color() & 0xFFFFFF;
        switch (fx.kind()) {
            case SLASH -> {
                float grow = Cinema.easeOut(Cinema.progress(s, 0.0F, 0.14F));
                float fade = 1.0F - Cinema.progress(s, 0.45F, 1.0F);
                float flare = 1.0F + 2.5F * (1.0F - Cinema.progress(s, 0.1F, 0.5F));
                float len = diagonal * 1.15F;
                float x0 = -len / 2.0F;
                graphics.pose().pushMatrix();
                graphics.pose().translate(width / 2.0F, height / 2.0F);
                graphics.pose().rotate((float) Math.toRadians(-fx.angle()));
                fxBar(graphics, x0, x0 + len * grow, 9.0F * flare * fade, Math.round(70 * fade), rgb);
                fxBar(graphics, x0, x0 + len * grow, 4.5F * flare * fade, Math.round(150 * fade), mix(rgb, 0xFFFFFF, 0.55F));
                fxBar(graphics, x0, x0 + len * grow, 1.6F * flare * fade, Math.round(255 * fade), 0xFFFFFF);
                graphics.pose().popMatrix();
            }
            case SPEED_LINES -> {
                // Streaks from the edges toward the center, reshuffled every tick.
                java.util.Random random = new java.util.Random((long) Math.floor(t) * 7919L);
                float outer = diagonal * 0.55F;
                for (int i = 0; i < 46; i++) {
                    float angle = random.nextFloat() * (float) (Math.PI * 2.0);
                    float inner = outer * (0.42F + random.nextFloat() * 0.33F);
                    float half = 0.6F + random.nextFloat() * 1.6F;
                    int alpha = Math.round((60 + random.nextInt(110)) * Mth.clamp(s, 0.0F, 1.0F));
                    graphics.pose().pushMatrix();
                    graphics.pose().translate(width / 2.0F, height / 2.0F);
                    graphics.pose().rotate(angle);
                    fxBar(graphics, inner, outer, half, alpha, rgb);
                    graphics.pose().popMatrix();
                }
            }
            case BURST -> {
                // Lines shooting out from the center, thick and bright, then gone.
                java.util.Random random = new java.util.Random(12345L);
                float travel = Cinema.easeOut(s);
                float fade = 1.0F - Cinema.progress(s, 0.3F, 1.0F);
                for (int i = 0; i < 28; i++) {
                    float angle = (i + random.nextFloat() * 0.6F) * (float) (Math.PI * 2.0 / 28.0);
                    float speed = 0.6F + random.nextFloat() * 0.6F;
                    float head = diagonal * 0.6F * travel * speed;
                    float tail = head * (0.35F + 0.4F * s);
                    float half = (1.5F + random.nextFloat() * 3.5F) * fade;
                    graphics.pose().pushMatrix();
                    graphics.pose().translate(width / 2.0F, height / 2.0F);
                    graphics.pose().rotate(angle);
                    fxBar(graphics, tail, head, half * 2.2F, Math.round(80 * fade), rgb);
                    fxBar(graphics, tail, head, half, Math.round(230 * fade), mix(rgb, 0xFFFFFF, 0.6F));
                    graphics.pose().popMatrix();
                }
            }
        }
    }

    private static int mix(int a, int b, float k) {
        int r = Math.round(((a >> 16) & 255) * (1 - k) + ((b >> 16) & 255) * k);
        int g = Math.round(((a >> 8) & 255) * (1 - k) + ((b >> 8) & 255) * k);
        int bl = Math.round((a & 255) * (1 - k) + (b & 255) * k);
        return r << 16 | g << 8 | bl;
    }

    private static void fxBar(GuiGraphicsExtractor graphics, float x0, float x1, float halfThickness, int alpha, int rgb) {
        if (alpha <= 0 || halfThickness < 0.4F || x1 <= x0) {
            return;
        }
        int h = Math.max(1, Math.round(halfThickness));
        graphics.fill(Math.round(x0), -h, Math.round(x1), h, Mth.clamp(alpha, 0, 255) << 24 | rgb);
    }

    private static void renderOverlay(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        float partial = deltaTracker.getGameTimeDeltaPartialTick(false);
        Active active = cinematic;
        if (active != null) {
            float t = active.time(minecraft.level, partial);
            float in = Mth.clamp(t / 5.0F, 0.0F, 1.0F);
            int bar = Math.round(height * BAR_FRACTION * (1.0F - (1.0F - in) * (1.0F - in) * (1.0F - in)));
            graphics.fill(0, 0, width, bar, 0xFF000000);
            graphics.fill(0, height - bar, width, height, 0xFF000000);
            int tint = active.timeline.tint(t);
            if (tint != 0) {
                graphics.fill(0, 0, width, height, tint);
            }

            if (active.timeline.scope(t)) {
                renderScope(graphics, width, height);
            }
            if (active.timeline.flash(t) == FinisherTimeline.FLASH_WHITE) {
                graphics.fill(0, 0, width, height, 0xFFFFFFFF);
            }
            if (active.timeline.isBlack(t)) {
                graphics.fill(0, 0, width, height, 0xFF000000);
            }
            for (FinisherTimeline.ScreenFx fx : active.timeline.screenFx(t)) {
                renderScreenFx(graphics, width, height, fx, t);
            }
            return;
        }
        if (fadeStart >= 0) {
            float since = minecraft.level.getGameTime() - fadeStart + partial;
            if (since >= fadeTicks) {
                fadeStart = -1;
                return;
            }
            int alpha = Math.round(255 * (1.0F - since / fadeTicks));
            graphics.fill(0, 0, width, height, alpha << 24);
        }
    }

    /** Crossbow sights: a square window with dark sides and a thin crosshair. */
    private static void renderScope(GuiGraphicsExtractor graphics, int width, int height) {
        int size = Math.round(height * 0.8F);
        int left = (width - size) / 2;
        int top = (height - size) / 2;
        graphics.fill(0, 0, left, height, 0xF0000000);
        graphics.fill(left + size, 0, width, height, 0xF0000000);
        graphics.fill(left, 0, left + size, top, 0xF0000000);
        graphics.fill(left, top + size, left + size, height, 0xF0000000);
        int edge = size / 6;
        graphics.fillGradient(left, top, left + size, top + edge, 0xA0000000, 0x00000000);
        graphics.fillGradient(left, top + size - edge, left + size, top + size, 0x00000000, 0xA0000000);
        int cx = width / 2;
        int cy = height / 2;
        int gap = Math.max(3, size / 40);
        int arm = size / 5;
        int color = 0xC0FFFFFF;
        graphics.fill(cx - arm, cy, cx - gap, cy + 1, color);
        graphics.fill(cx + gap, cy, cx + arm, cy + 1, color);
        graphics.fill(cx, cy - arm, cx + 1, cy - gap, color);
        graphics.fill(cx, cy + gap, cx + 1, cy + arm, color);
        graphics.fill(cx, cy, cx + 1, cy + 1, 0xFFFF3030);
    }

    // ------------------------------------------------------------------ enemy body pose (kneel / lean)

    @SubscribeEvent
    static void onRenderLivingPose(RenderLivingEvent.Pre<?, ?, ?> event) {
        Active active = poseActive(event.getRenderState());
        if (active == null) {
            return;
        }
        float t = active.time(Minecraft.getInstance().level, event.getRenderState().partialTick);
        float sink = active.timeline.targetSink(t);
        float lean = active.timeline.targetLean(t);
        PoseStack poseStack = event.getPoseStack();
        float facing = 180.0F - event.getRenderState().bodyRot;
        poseStack.pushPose();
        poseStack.translate(0.0F, -sink, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(facing));
        poseStack.mulPose(Axis.XP.rotationDegrees(-lean)); // positive = top of the body forward
        poseStack.mulPose(Axis.YP.rotationDegrees(-facing));
        Entity target = Minecraft.getInstance().level.getEntity(active.targetId);
        if (target != null) {
            Impact.pose(poseStack, event.getRenderState(), target, facing);
        }
    }

    @SubscribeEvent
    static void onRenderLivingPosePost(RenderLivingEvent.Post<?, ?, ?> event) {
        if (poseActive(event.getRenderState()) != null) {
            event.getPoseStack().popPose();
        }
    }

    /** The finisher whose target this render state is, if its script bends the target's body. */
    private static Active poseActive(LivingEntityRenderState state) {
        Minecraft minecraft = Minecraft.getInstance();
        if (ACTIVE.isEmpty() || minecraft.level == null) {
            return null;
        }
        for (Active active : ACTIVE.values()) {
            float t = active.time(minecraft.level, state.partialTick);
            Entity target = minecraft.level.getEntity(active.targetId);
            if (active.timeline.targetSink(t) == 0.0F && active.timeline.targetLean(t) == 0.0F
                    && (target == null || !Impact.isRocking(target, state.partialTick))) {
                continue;
            }
            if (target != null && state.entityType == target.getType()
                    && target.position().distanceToSqr(state.x, state.y, state.z) < 0.25) {
                return active;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ lock input

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (cinematic != null) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    // ------------------------------------------------------------------ marker over finishable targets

    private static void markFinishableTargets(Minecraft minecraft, ClientLevel level) {
        LocalPlayer player = minecraft.player;
        if (player == null || cinematic != null || level.getGameTime() % 8 != 0) {
            return;
        }
        if (!FinisherManager.isEnabled()) {
            return;
        }
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(16.0),
                e -> e != player && FinisherManager.canFinish(player, e))) {
            level.addParticle(ParticleTypes.ANGRY_VILLAGER, entity.getX(), entity.getY() + entity.getBbHeight() + 0.5,
                    entity.getZ(), 0.0, 0.0, 0.0);
        }
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ACTIVE.clear();
        BURIED.clear();
        Impact.clear();
        cinematic = null;
        scripted = null;
        inverted = false;
        fadeStart = -1;
    }

    private FinisherClient() {}
}
