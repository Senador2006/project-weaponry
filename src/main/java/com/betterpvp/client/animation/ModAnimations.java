package com.betterpvp.client.animation;

import com.betterpvp.BetterPvP;
import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.animation.layered.modifier.SpeedModifier;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.PlayState;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;

/**
 * Player Animation Library (PAL) integration (client only).
 * Animations live in assets/betterpvp/player_animations/*.json (Blockbench / GeckoLib format).
 */
public final class ModAnimations {
    /** Our animation layer on every player. Higher priority wins over other mods' layers. */
    public static final Identifier LAYER = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "main");
    private static final int LAYER_PRIORITY = 1000;

    public static final Identifier SLIDE = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "slide");

    private static boolean warnedMissing;

    public static void registerLayer() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, LAYER_PRIORITY,
                avatar -> new PlayerAnimationController(avatar, (controller, data, setter) -> PlayState.STOP));
    }

    /** First person: show both arms and held items from the animated third-person model. */
    private static final FirstPersonConfiguration FIRST_PERSON_ARMS = new FirstPersonConfiguration()
            .setShowRightArm(true).setShowLeftArm(true)
            .setShowRightItem(true).setShowLeftItem(true);

    /**
     * Game time at which the local player's first-person arms go back to vanilla, or -1.
     * PAL keeps rendering the model arms in first person as long as the mode is set, even after
     * the animation ended, so the mode has to be reset explicitly.
     */
    private static long firstPersonUntil = -1;

    /** Plays an animation with a short blend-in, visible in third person only. */
    public static void play(Avatar player, Identifier animation, int fadeTicks) {
        play(player, animation, fadeTicks, 0);
    }

    /**
     * Plays an animation with a short blend-in. Does nothing if the animation file is missing.
     *
     * @param firstPersonTicks if above 0, the animated arms replace the vanilla first-person hands
     *                         for that many ticks (the animation's length); otherwise first person
     *                         keeps the vanilla hands
     */
    public static void play(Avatar player, Identifier animation, int fadeTicks, int firstPersonTicks) {
        PlayerAnimationController controller = controller(player);
        if (controller == null) {
            return;
        }
        if (FirstPersonMoves.play(player, animation, fadeTicks)) {
            controller.setFirstPersonMode(FirstPersonMode.VANILLA); // the hands have their own version of it
            firstPersonUntil = -1;
        } else if (firstPersonTicks > 0) {
            controller.setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL);
            controller.setFirstPersonConfiguration(FIRST_PERSON_ARMS);
            firstPersonUntil = player.level().getGameTime() + firstPersonTicks;
        } else {
            controller.setFirstPersonMode(FirstPersonMode.VANILLA);
        }
        if (!PlayerAnimResources.hasAnimation(animation)) {
            if (!warnedMissing) {
                warnedMissing = true;
                BetterPvP.LOGGER.warn("Animation {} not found. Loaded betterpvp animations: {}",
                        animation, PlayerAnimResources.getModAnimations(BetterPvP.MODID).keySet());
            }
            return;
        }
        // Drop leftover fades from a previous play so they can't blend in an old pose.
        controller.removeModifierIf(modifier -> modifier instanceof AbstractFadeModifier || modifier instanceof HitStop);
        controller.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(fadeTicks, EasingType.EASE_OUT_QUAD), animation);
    }

    /**
     * Stops our animation and hands the limbs back to vanilla.
     * Note: PAL's triggerAnimation(null) is a no-op, so "fade to nothing" does not stop anything;
     * the triggered animation must be cleared explicitly.
     */
    public static void stop(Avatar player) {
        PlayerAnimationController controller = controller(player);
        if (controller == null) {
            return;
        }
        controller.removeModifierIf(modifier -> modifier instanceof AbstractFadeModifier || modifier instanceof HitStop);
        controller.stopTriggeredAnimation();
        controller.stop();
        controller.setFirstPersonMode(FirstPersonMode.VANILLA);
        FirstPersonMoves.stop(player);
    }

    /** Call every client tick for the local player: hands first person back to vanilla when due. */
    public static void tickLocalPlayer(Avatar player) {
        if (firstPersonUntil >= 0 && player.level().getGameTime() >= firstPersonUntil) {
            firstPersonUntil = -1;
            PlayerAnimationController controller = controller(player);
            if (controller != null) {
                controller.setFirstPersonMode(FirstPersonMode.VANILLA);
            }
        }
    }

    /** Registers another layer (below or above {@link #LAYER}, by priority) whose animations stop by themselves. */
    public static void registerLayer(Identifier layer, int priority) {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(layer, priority,
                avatar -> new PlayerAnimationController(avatar, (controller, data, setter) -> PlayState.STOP));
    }

    /** Ticks the animation stays frozen on a strong blow, and then as many at double speed to catch up. */
    private static final int HIT_STOP_TICKS = 2;

    /** Freezes the main layer's animation for a moment (a blow landing); it ends when it would have anyway. */
    public static void hitStop(Avatar player) {
        PlayerAnimationController controller = controller(player);
        if (controller != null && controller.isActive()) {
            controller.removeModifierIf(modifier -> modifier instanceof HitStop);
            controller.addModifierLast(new HitStop());
        }
    }

    private static final class HitStop extends SpeedModifier {
        private int ticks;

        HitStop() {
            super(0.04F);
        }

        @Override
        public void tick(AnimationData state) {
            super.tick(state);
            this.ticks++;
            this.speed = this.ticks < HIT_STOP_TICKS ? 0.04F : this.ticks < 2 * HIT_STOP_TICKS ? 1.96F : 1.0F;
        }
    }

    /** Whether the main layer is showing something (a weapon action, a finisher...). */
    public static boolean isPlaying(Avatar player) {
        PlayerAnimationController controller = controller(player);
        return controller != null && controller.isActive();
    }

    /** Plays an animation on another layer (third person only), with a short blend-in. */
    public static void playOn(Avatar player, Identifier layer, Identifier animation, int fadeTicks) {
        playOn(player, layer, animation, fadeTicks, false);
    }

    /** @param firstPerson the local player's own hands play their version too ({@link FirstPersonMoves}) */
    public static void playOn(Avatar player, Identifier layer, Identifier animation, int fadeTicks, boolean firstPerson) {
        PlayerAnimationController controller = controller(player, layer);
        if (controller == null || !PlayerAnimResources.hasAnimation(animation)) {
            return;
        }
        if (firstPerson) {
            FirstPersonMoves.play(player, animation, fadeTicks);
        }
        controller.setFirstPersonMode(FirstPersonMode.VANILLA);
        controller.removeModifierIf(modifier -> modifier instanceof AbstractFadeModifier || modifier instanceof HitStop);
        controller.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(fadeTicks, EasingType.EASE_OUT_QUAD), animation);
    }

    /** Stops whatever plays on another layer. */
    public static void stopOn(Avatar player, Identifier layer) {
        PlayerAnimationController controller = controller(player, layer);
        if (controller != null) {
            controller.removeModifierIf(modifier -> modifier instanceof AbstractFadeModifier || modifier instanceof HitStop);
            controller.stopTriggeredAnimation();
            controller.stop();
        }
    }

    private static PlayerAnimationController controller(Avatar player) {
        return controller(player, LAYER);
    }

    private static PlayerAnimationController controller(Avatar player, Identifier layer) {
        try {
            return PlayerAnimationAccess.getPlayerAnimationLayer(player, layer) instanceof PlayerAnimationController c ? c : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private ModAnimations() {}
}
