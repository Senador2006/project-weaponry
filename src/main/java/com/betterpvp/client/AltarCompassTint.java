package com.betterpvp.client;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.altar.AltarBlock;
import com.betterpvp.item.AltarCompassItem;
import com.mojang.serialization.MapCodec;

import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * Item tint {@code betterpvp:altar_compass}: the rim of the Bússola do Altar in its altar's colour
 * ({@link AltarBlock.Kind#rgb}); used by {@code items/altar_compass.json} on the rim layer.
 */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class AltarCompassTint implements ItemTintSource {
    public static final AltarCompassTint INSTANCE = new AltarCompassTint();
    public static final MapCodec<AltarCompassTint> MAP_CODEC = MapCodec.unit(INSTANCE);

    @Override
    public int calculate(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
        AltarBlock.Kind kind = AltarCompassItem.kind(stack);
        return ARGB.opaque(kind == null ? 0xFFFFFF : kind.rgb);
    }

    @Override
    public MapCodec<AltarCompassTint> type() {
        return MAP_CODEC;
    }

    @SubscribeEvent
    static void register(RegisterColorHandlersEvent.ItemTintSources event) {
        event.register(Identifier.fromNamespaceAndPath(BetterPvP.MODID, "altar_compass"), MAP_CODEC);
    }

    private AltarCompassTint() {}
}
