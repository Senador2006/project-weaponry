package com.betterpvp.client.animation;

import com.betterpvp.BetterPvP;
import com.skd.playeranimationcore.animation.layered.modifier.AbstractFadeModifier;
import com.skd.playeranimationcore.animation.PlayerAnimResources;
import com.skd.playeranimationcore.animation.PlayerAnimationController;
import com.skd.playeranimationcore.api.PlayerAnimationAccess;
import com.skd.playeranimationcore.api.PlayerAnimationFactory;
import com.skd.playeranimationcore.api.firstPerson.FirstPersonConfiguration;
import com.skd.playeranimationcore.api.firstPerson.FirstPersonMode;
import com.skd.playeranimationcore.easing.EasingType;
import com.skd.playeranimationcore.enums.PlayState;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * Player Animation Core integration (client only).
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
     * PAC keeps rendering the model arms in first person as long as the mode is set, even after
     * the animation ended, so the mode has to be reset explicitly.
     */
    private static long firstPersonUntil = -1;

    /** Plays an animation with a short blend-in, visible in third person only. */
    public static void play(Player player, Identifier animation, int fadeTicks) {
        play(player, animation, fadeTicks, 0);
    }

    /**
     * Plays an animation with a short blend-in. Does nothing if the animation file is missing.
     *
     * @param firstPersonTicks if above 0, the animated arms replace the vanilla first-person hands
     *                         for that many ticks (the animation's length); otherwise first person
     *                         keeps the vanilla hands
     */
    public static void play(Player player, Identifier animation, int fadeTicks, int firstPersonTicks) {
        PlayerAnimationController controller = controller(player);
        if (controller == null) {
            return;
        }
        if (firstPersonTicks > 0) {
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
        controller.removeModifierIf(modifier -> modifier instanceof AbstractFadeModifier);
        controller.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(fadeTicks, EasingType.EASE_OUT_QUAD), animation);
    }

    /**
     * Stops our animation and hands the limbs back to vanilla.
     * Note: PAC's triggerAnimation(null) is a no-op, so "fade to nothing" does not stop anything;
     * the triggered animation must be cleared explicitly.
     */
    public static void stop(Player player) {
        PlayerAnimationController controller = controller(player);
        if (controller == null) {
            return;
        }
        controller.removeModifierIf(modifier -> modifier instanceof AbstractFadeModifier);
        controller.stopTriggeredAnimation();
        controller.stop();
        controller.setFirstPersonMode(FirstPersonMode.VANILLA);
    }

    /** Call every client tick for the local player: hands first person back to vanilla when due. */
    public static void tickLocalPlayer(Player player) {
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

    /**
     * Plays an animation on another layer (third person only), with a short blend-in. Its
     * animations never touch the first-person hands.
     */
    public static void playOn(Player player, Identifier layer, Identifier animation, int fadeTicks) {
        PlayerAnimationController controller = controller(player, layer);
        if (controller == null || !PlayerAnimResources.hasAnimation(animation)) {
            return;
        }
        controller.setFirstPersonMode(FirstPersonMode.VANILLA);
        controller.removeModifierIf(modifier -> modifier instanceof AbstractFadeModifier);
        controller.replaceAnimationWithFade(AbstractFadeModifier.standardFadeIn(fadeTicks, EasingType.EASE_OUT_QUAD), animation);
    }

    /** Stops whatever plays on another layer. */
    public static void stopOn(Player player, Identifier layer) {
        PlayerAnimationController controller = controller(player, layer);
        if (controller != null) {
            controller.removeModifierIf(modifier -> modifier instanceof AbstractFadeModifier);
            controller.stopTriggeredAnimation();
            controller.stop();
        }
    }

    private static PlayerAnimationController controller(Player player) {
        return controller(player, LAYER);
    }

    private static PlayerAnimationController controller(Player player, Identifier layer) {
        try {
            return PlayerAnimationAccess.getPlayerAnimationLayer(player, layer) instanceof PlayerAnimationController c ? c : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private ModAnimations() {}
}
