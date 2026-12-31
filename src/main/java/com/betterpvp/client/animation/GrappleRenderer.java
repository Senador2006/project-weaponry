package com.betterpvp.client.animation;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.registry.ModAttachments;
import com.mojang.blaze3d.vertex.PoseStack;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * A player pulled by the Grappling Hook (v1.4.0): hangs from the crossbow arm ({@code grapple_fly}),
 * with the whole body leaning until its head points along the rope.
 *
 * <p>The local player's flight is its own movement ({@code MovementState.grappleTicks}); the others'
 * start and end with the server's word, and lean along the way they move. The pose has its own layer
 * under the attacks', so a blow in mid flight still shows.
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class GrappleRenderer {
    private static final Identifier LAYER = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "grapple");
    /** Under the attack layer (800). */
    private static final int LAYER_PRIORITY = 700;
    private static final ContextKey<Quaternionf> LEAN = new ContextKey<>(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "grapple_lean"));

    /** How much of the angle between "up" and the rope the body leans, and its limit in degrees. */
    private static final float LEAN_SHARE = 0.85F;
    private static final float MAX_LEAN = 95.0F;
    private static final float LEAN_STEP = 0.2F;
    /** Height of the middle of the body, which it turns around. */
    private static final float PIVOT = 1.0F;
    /** The raised fist, from that middle: to the player's right and up. */
    private static final float HAND_RIGHT = 0.3F;
    private static final float HAND_UP = 0.95F;
    /** The server's window for a flight (80 ticks): after it a remote one is over even without its word. */
    private static final int REMOTE_TICKS = 80;

    private static final class Flight {
        float amount;
        float amountOld;
        Vec3 direction = new Vec3(0.0, 1.0, 0.0);
        /** Remote players: ticks until it ends by itself. */
        int remoteTicks;
        boolean posed;
    }

    private static final Map<Integer, Flight> FLIGHTS = new HashMap<>();

    public static void registerLayer() {
        ModAnimations.registerLayer(LAYER, LAYER_PRIORITY);
    }

    /** The server says {@code player} (not the local one) is being pulled. */
    public static void startRemote(Player player) {
        FLIGHTS.computeIfAbsent(player.getId(), id -> new Flight()).remoteTicks = REMOTE_TICKS;
    }

    public static void stopRemote(Player player) {
        Flight flight = FLIGHTS.get(player.getId());
        if (flight != null) {
            flight.remoteTicks = 0;
        }
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            FLIGHTS.clear();
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        if (minecraft.player.getData(ModAttachments.MOVEMENT).grappleTicks > 0) {
            FLIGHTS.computeIfAbsent(minecraft.player.getId(), id -> new Flight());
        }
        for (Iterator<Map.Entry<Integer, Flight>> it = FLIGHTS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Flight> entry = it.next();
            if (!(minecraft.level.getEntity(entry.getKey()) instanceof Player player) || !tick(minecraft, player, entry.getValue())) {
                it.remove();
            }
        }
    }

    /** False when it's over and the body is upright again. */
    private static boolean tick(Minecraft minecraft, Player player, Flight flight) {
        boolean self = player == minecraft.player;
        var movement = player.getData(ModAttachments.MOVEMENT);
        boolean flying = !player.isSpectator() && (self ? movement.grappleTicks > 0 : flight.remoteTicks > 0);
        if (flight.remoteTicks > 0) {
            flight.remoteTicks--;
        }
        if (flying) {
            Vec3 along = self ? movement.grappleTarget.subtract(player.position().add(0.0, 0.5, 0.0))
                    : player.position().subtract(player.xo, player.yo, player.zo);
            if (along.lengthSqr() > 0.01) {
                Vec3 next = flight.direction.lerp(along.normalize(), flight.amount <= 0.0F ? 1.0 : 0.5);
                flight.direction = next.lengthSqr() > 1.0E-4 ? next.normalize() : along.normalize();
            }
        }
        flight.amountOld = flight.amount;
        flight.amount = Mth.approach(flight.amount, flying ? 1.0F : 0.0F, LEAN_STEP);
        if (flying != flight.posed) {
            flight.posed = flying;
            if (flying) {
                ModAnimations.playOn(player, LAYER, WeaponAnimations.GRAPPLE_FLY, 3, self);
            } else {
                ModAnimations.stopOn(player, LAYER);
                if (self) {
                    FirstPersonMoves.stop(player);
                }
            }
        }
        return flying || flight.amount > 0.0F;
    }

    /** The turn from standing to hanging along the rope. */
    private static Quaternionf lean(Flight flight, float partial) {
        float amount = Mth.lerp(partial, flight.amountOld, flight.amount);
        amount = amount * amount * (3.0F - 2.0F * amount);
        Vec3 along = flight.direction;
        Vector3f axis = new Vector3f((float) along.z, 0.0F, (float) -along.x); // up x along
        if (axis.lengthSquared() < 1.0E-6F) {
            return new Quaternionf();
        }
        return new Quaternionf().rotationAxis(degrees(along) * amount * Mth.DEG_TO_RAD, axis.normalize());
    }

    private static float degrees(Vec3 along) {
        return Math.min(MAX_LEAN, (float) Math.toDegrees(Math.acos(Mth.clamp(along.y, -1.0, 1.0))) * LEAN_SHARE);
    }

    /** Where the raised fist of a player hanging from the rope is, or null when it isn't flying. */
    public static Vec3 raisedHand(Player player, float partial) {
        Minecraft minecraft = Minecraft.getInstance();
        Flight flight = FLIGHTS.get(player.getId());
        if (flight == null || flight.amount < 0.5F) {
            return null;
        }
        if (player == minecraft.player && minecraft.options.getCameraType().isFirstPerson()) { // the crossbow held out in front
            Vec3 look = player.getViewVector(partial);
            Vec3 up = Vec3.directionFromRotation(player.getViewXRot(partial) - 90.0F, player.getViewYRot(partial));
            return player.getEyePosition(partial).add(look.scale(0.9)).add(look.cross(up).scale(0.3)).add(up.scale(-0.12));
        }
        float yaw = bodyYaw(flight.direction, Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot), 1.0F) * Mth.DEG_TO_RAD;
        Vector3f hand = new Vector3f(-Mth.cos(yaw) * HAND_RIGHT, HAND_UP, -Mth.sin(yaw) * HAND_RIGHT);
        lean(flight, partial).transform(hand);
        return player.getPosition(partial).add(hand.x, PIVOT + hand.y, hand.z);
    }

    /** The body faces the way it's pulled (unless that's straight up or down). */
    private static float bodyYaw(Vec3 along, float yaw, float amount) {
        if (along.horizontalDistanceSqr() < 0.1) {
            return yaw;
        }
        return Mth.rotLerp(amount, yaw, (float) Math.toDegrees(Math.atan2(-along.x, along.z)));
    }

    @SubscribeEvent
    static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                Flight flight = FLIGHTS.get(avatar.getId());
                if (flight == null || !(avatar instanceof Player)) {
                    return;
                }
                float amount = Mth.lerp(state.partialTick, flight.amountOld, flight.amount);
                state.setRenderData(LEAN, lean(flight, state.partialTick));
                float body = bodyYaw(flight.direction, state.bodyRot, amount);
                // the head keeps looking where the player looks, as far as a neck goes
                state.yRot = Mth.clamp(Mth.wrapDegrees(state.yRot + state.bodyRot - body), -80.0F, 80.0F);
                state.xRot = Mth.clamp(state.xRot - degrees(flight.direction) * amount, -75.0F, 90.0F);
                state.bodyRot = body;
                state.isCrouching = false;
            }
        });
    }

    @SubscribeEvent
    static void onRenderPre(RenderPlayerEvent.Pre<?> event) {
        Quaternionf lean = event.getRenderState().getRenderData(LEAN);
        if (lean == null) {
            return;
        }
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(0.0F, PIVOT, 0.0F);
        poseStack.mulPose(lean);
        poseStack.translate(0.0F, -PIVOT, 0.0F);
    }

    @SubscribeEvent
    static void onRenderPost(RenderPlayerEvent.Post<?> event) {
        if (event.getRenderState().getRenderData(LEAN) != null) {
            event.getPoseStack().popPose();
        }
    }

    private GrappleRenderer() {}
}
