package com.betterpvp.registry;

import java.util.function.Supplier;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.LungeJabEffect;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The mod's own enchantment effect types (usable in enchantment JSON files). */
public final class ModEnchantmentEffects {
    private static final DeferredRegister<MapCodec<? extends EnchantmentEntityEffect>> ENTITY_EFFECTS =
            DeferredRegister.create(Registries.ENCHANTMENT_ENTITY_EFFECT_TYPE, BetterPvP.MODID);

    /** {@code betterpvp:lunge_jab}, added to the vanilla Lunge enchantment. */
    public static final Supplier<MapCodec<LungeJabEffect>> LUNGE_JAB = ENTITY_EFFECTS.register("lunge_jab", () -> LungeJabEffect.CODEC);

    public static void register(IEventBus modBus) {
        ENTITY_EFFECTS.register(modBus);
    }

    private ModEnchantmentEffects() {}
}
