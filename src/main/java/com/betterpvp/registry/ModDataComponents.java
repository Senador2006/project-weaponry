package com.betterpvp.registry;

import com.betterpvp.BetterPvP;
import com.betterpvp.altar.AltarBlock;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The mod's item data components. */
public final class ModDataComponents {
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, BetterPvP.MODID);

    /** Bússola do Altar: which altar it looks for (its target itself is the vanilla {@code lodestone_tracker}). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<AltarBlock.Kind>> ALTAR_COMPASS =
            COMPONENTS.registerComponentType("altar_compass", builder -> builder
                    .persistent(AltarBlock.Kind.CODEC)
                    .networkSynchronized(AltarBlock.Kind.STREAM_CODEC));

    /** Revestimento de Lâmina on a weapon (v1.1.0): its kind and the hits left. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.betterpvp.gadget.BladeCoating>> BLADE_COATING =
            COMPONENTS.registerComponentType("blade_coating", builder -> builder
                    .persistent(com.betterpvp.gadget.BladeCoating.CODEC)
                    .networkSynchronized(com.betterpvp.gadget.BladeCoating.STREAM_CODEC));

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }

    private ModDataComponents() {}
}
