package com.betterpvp.registry;

import java.util.function.Supplier;

import com.betterpvp.BetterPvP;
import com.betterpvp.loot.AddEnchantedBookModifier;
import com.mojang.serialization.MapCodec;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModLootModifiers {
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, BetterPvP.MODID);

    public static final Supplier<MapCodec<AddEnchantedBookModifier>> ADD_ENCHANTED_BOOK =
            SERIALIZERS.register("add_enchanted_book", () -> AddEnchantedBookModifier.CODEC);

    public static final Supplier<MapCodec<com.betterpvp.loot.AddAltarCompassModifier>> ADD_ALTAR_COMPASS =
            SERIALIZERS.register("add_altar_compass", () -> com.betterpvp.loot.AddAltarCompassModifier.CODEC);

    public static final Supplier<MapCodec<com.betterpvp.loot.AddGadgetModifier>> ADD_GADGET =
            SERIALIZERS.register("add_gadget", () -> com.betterpvp.loot.AddGadgetModifier.CODEC);

    public static final Supplier<MapCodec<com.betterpvp.loot.AddRareDropModifier>> ADD_RARE_DROP =
            SERIALIZERS.register("add_rare_drop", () -> com.betterpvp.loot.AddRareDropModifier.CODEC);

    public static void register(IEventBus modEventBus) {
        SERIALIZERS.register(modEventBus);
    }

    private ModLootModifiers() {}
}
