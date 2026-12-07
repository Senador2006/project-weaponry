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

    /** Pedra de Amolar on a weapon (v1.1.0): the sharpened hits left. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SHARPENED =
            COMPONENTS.registerComponentType("sharpened", builder -> builder
                    .persistent(com.mojang.serialization.Codec.intRange(1, 1000))
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));

    /** Bolsa de Combate (v1.1.0): the gadgets inside and which one the key throws. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.betterpvp.gadget.CombatBag>> COMBAT_BAG =
            COMPONENTS.registerComponentType("combat_bag", builder -> builder
                    .persistent(com.betterpvp.gadget.CombatBag.CODEC)
                    .networkSynchronized(com.betterpvp.gadget.CombatBag.STREAM_CODEC));

    /** Kunai and shuriken (v1.2.0): the throws left, out of the maximum. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.betterpvp.throwing.Charges>> CHARGES =
            COMPONENTS.registerComponentType("charges", builder -> builder
                    .persistent(com.betterpvp.throwing.Charges.CODEC)
                    .networkSynchronized(com.betterpvp.throwing.Charges.STREAM_CODEC));

    /** A paper on a kunai or shuriken (v1.2.0): its kind and the throws left. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.betterpvp.throwing.ThrowPaper>> THROW_PAPER =
            COMPONENTS.registerComponentType("throw_paper", builder -> builder
                    .persistent(com.betterpvp.throwing.ThrowPaper.CODEC)
                    .networkSynchronized(com.betterpvp.throwing.ThrowPaper.STREAM_CODEC));

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }

    private ModDataComponents() {}
}
