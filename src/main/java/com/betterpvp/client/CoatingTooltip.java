package com.betterpvp.client;

import com.betterpvp.BetterPvP;
import com.betterpvp.gadget.BladeCoating;
import com.betterpvp.registry.ModDataComponents;

import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** A coated weapon says so in its tooltip: "Revestimento Incendiário (3 golpes)". */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class CoatingTooltip {

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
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
