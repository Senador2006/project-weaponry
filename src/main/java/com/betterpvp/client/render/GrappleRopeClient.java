package com.betterpvp.client.render;

import java.util.ArrayList;

import com.betterpvp.BetterPvP;
import com.betterpvp.client.animation.GrappleRenderer;
import com.betterpvp.combat.EnchantmentEffects;
import com.betterpvp.movement.MovementState;
import com.betterpvp.registry.ModAttachments;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * Grappling Hook rope: the bolt gets a leash (the vanilla lead rope) to its shooter's hand while
 * it flies and while the shooter is being pulled to it. Rendered by the bolt's own renderer, so
 * every player nearby sees it.
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class GrappleRopeClient {
    /** A remote shooter counts as "being pulled" while moving toward the bolt at least this fast (blocks/tick). */
    private static final double REEL_SPEED = 0.2;
    private static final double MIN_LENGTH = 1.2;

    @SubscribeEvent
    @SuppressWarnings("unchecked")
    static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        Class<? extends EntityRenderer<? extends AbstractArrow, ? extends ArrowRenderState>> arrows =
                (Class<? extends EntityRenderer<? extends AbstractArrow, ? extends ArrowRenderState>>) (Class<?>) ArrowRenderer.class;
        event.<AbstractArrow, ArrowRenderState>registerEntityModifier(arrows, GrappleRopeClient::addRope);
    }

    private static void addRope(AbstractArrow arrow, ArrowRenderState state) {
        if (!arrow.hasData(ModAttachments.ARROW_FLAGS)
                || (arrow.getData(ModAttachments.ARROW_FLAGS) & EnchantmentEffects.FLAG_GRAPPLE) == 0
                || !(arrow.getOwner() instanceof Player owner) || owner.level() != arrow.level()) {
            return;
        }
        float partial = state.partialTick;
        Vec3 bolt = arrow.getPosition(partial);
        Vec3 raised = GrappleRenderer.raisedHand(owner, partial);
        Vec3 hand = raised != null ? raised : owner.getRopeHoldPosition(partial);
        if (bolt.distanceToSqr(hand) < MIN_LENGTH * MIN_LENGTH || !showRope(arrow, owner)) {
            return;
        }
        EntityRenderState.LeashState rope = new EntityRenderState.LeashState();
        rope.offset = Vec3.ZERO;
        rope.start = bolt;
        rope.end = hand;
        Level level = arrow.level();
        BlockPos boltPos = BlockPos.containing(bolt);
        BlockPos handPos = BlockPos.containing(hand);
        rope.startBlockLight = level.getBrightness(LightLayer.BLOCK, boltPos);
        rope.endBlockLight = level.getBrightness(LightLayer.BLOCK, handPos);
        rope.startSkyLight = level.getBrightness(LightLayer.SKY, boltPos);
        rope.endSkyLight = level.getBrightness(LightLayer.SKY, handPos);
        rope.slack = false; // taut: it's pulling
        if (state.leashStates == null) {
            state.leashStates = new ArrayList<>(1);
        }
        state.leashStates.add(rope);
    }

    /** While the bolt flies, and while its shooter is being pulled to it. */
    private static boolean showRope(AbstractArrow arrow, Player owner) {
        boolean flying = arrow.position().distanceToSqr(arrow.xo, arrow.yo, arrow.zo) > 1.0E-4;
        if (flying) {
            return true;
        }
        if (owner == Minecraft.getInstance().player) {
            return owner.getData(ModAttachments.MOVEMENT).grappleTicks > 0;
        }
        Vec3 moved = owner.position().subtract(owner.xo, owner.yo, owner.zo);
        Vec3 toBolt = arrow.position().subtract(owner.position()).normalize();
        return moved.dot(toBolt) > REEL_SPEED;
    }

    private GrappleRopeClient() {}
}
