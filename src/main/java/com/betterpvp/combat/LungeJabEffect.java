package com.betterpvp.combat;

import com.mojang.serialization.MapCodec;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect;
import net.minecraft.world.phys.Vec3;

/**
 * Enchantment effect {@code betterpvp:lunge_jab}: tells the mod a lunge just happened.
 *
 * <p>A spear jab has no event, so the mod adds this effect to the vanilla Lunge enchantment
 * (data/minecraft/enchantment/lunge.json, a copy of vanilla's plus this effect). It runs inside
 * the jab itself, only when vanilla's own Lunge conditions pass, and with the spear that jabbed,
 * even if the player swaps to another weapon in the same tick (Quick Swap).
 */
public record LungeJabEffect() implements EnchantmentEntityEffect {
    public static final MapCodec<LungeJabEffect> CODEC = MapCodec.unit(LungeJabEffect::new);

    @Override
    public void apply(ServerLevel level, int enchantmentLevel, EnchantedItemInUse item, Entity entity, Vec3 position) {
        if (entity instanceof ServerPlayer player) {
            SpearMechanics.onLunge(player, item.itemStack(), enchantmentLevel);
        }
    }

    @Override
    public MapCodec<LungeJabEffect> codec() {
        return CODEC;
    }
}
