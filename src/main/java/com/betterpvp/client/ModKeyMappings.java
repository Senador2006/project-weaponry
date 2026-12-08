package com.betterpvp.client;

import org.lwjgl.glfw.GLFW;

import com.betterpvp.BetterPvP;
import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/**
 * Keys owned by the mod (Options → Controls → Project Weaponry).
 * Double jump and slide reuse the vanilla jump and sneak keys, as in the design.
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class ModKeyMappings {
    public static final KeyMapping.Category CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "main"));

    public static final KeyMapping DASH = new KeyMapping(
            "key.betterpvp.dash", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);

    public static final KeyMapping HEAVY_ATTACK = new KeyMapping(
            "key.betterpvp.heavy_attack", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY);

    public static final KeyMapping PARRY = new KeyMapping(
            "key.betterpvp.parry", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);

    /** BackSlot: swap the back slot with the main hand (B for "back"; X is vanilla's load-toolbar key). */
    public static final KeyMapping BACK_SLOT = new KeyMapping(
            "key.betterpvp.back_slot", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY);

    /** Bolsa de Combate (v1.1.0): throw the selected gadget without taking it in hand. */
    public static final KeyMapping GADGET_THROW = new KeyMapping(
            "key.betterpvp.gadget_throw", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY);

    /** Bolsa de Combate (v1.1.0): select the bag's next gadget. */
    public static final KeyMapping GADGET_CYCLE = new KeyMapping(
            "key.betterpvp.gadget_cycle", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);

    /** Trims for the Win (v1.3.0): the ability of the full trim set. */
    public static final KeyMapping TRIM_ABILITY = new KeyMapping(
            "key.betterpvp.trim_ability", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, CATEGORY);

    @SubscribeEvent
    static void register(RegisterKeyMappingsEvent event) {
        event.register(TRIM_ABILITY);
        event.registerCategory(CATEGORY);
        event.register(DASH);
        event.register(HEAVY_ATTACK);
        event.register(PARRY);
        event.register(BACK_SLOT);
        event.register(GADGET_THROW);
        event.register(GADGET_CYCLE);
    }

    private ModKeyMappings() {}
}
