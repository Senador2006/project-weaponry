package com.betterpvp.client;

import com.betterpvp.BetterPvP;
import com.betterpvp.gadget.BladeCoating;
import com.betterpvp.registry.ModDataComponents;

import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** A coated or sharpened weapon says so in its tooltip: "Revestimento Incendiário (3 golpes)", "Afiada: +1,5 de dano (8 golpes)". */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class CoatingTooltip {

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        // sharpened (Pedra de Amolar), right under the name
        Integer sharpened = event.getItemStack().get(ModDataComponents.SHARPENED.get());
        if (sharpened != null) {
            event.getToolTip().add(Math.min(1, event.getToolTip().size()), Component.translatable("betterpvp.whetstone.on_weapon",
                    String.format("%.1f", com.betterpvp.gadget.Sharpening.bonus()), sharpened).withStyle(net.minecraft.ChatFormatting.WHITE));
        }
        BladeCoating coating = event.getItemStack().get(ModDataComponents.BLADE_COATING.get());
        if (coating != null) {
            // right under the name
            event.getToolTip().add(Math.min(1, event.getToolTip().size()),
                    Component.translatable("betterpvp.coating.on_weapon", coating.kind().displayName(), coating.hits())
                            .withStyle(coating.kind().color));
        }
    }

    private CoatingTooltip() {}
}
