package com.betterpvp.client;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.AtomicKatana;
import com.betterpvp.item.CrownItem;
import com.betterpvp.registry.ModParticles;

import net.minecraft.client.Minecraft;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The worn Coroa twinkles now and then (v1.4.0): on others and in third person, never in front of the wearer's eyes. */
@EventBusSubscriber(modid = BetterPvP.MODID, value = Dist.CLIENT)
public final class CrownClient {
    /** One twinkle every this many ticks, on average. */
    private static final int TWINKLE_TICKS = 14;

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide() || !CrownItem.isCrown(player.getItemBySlot(EquipmentSlot.HEAD))) {
            return;
        }
        RandomSource random = player.getRandom();
        Minecraft minecraft = Minecraft.getInstance();
        if (random.nextInt(TWINKLE_TICKS) != 0 || player.isInvisible() || player.isSpectator() || AtomicKatana.inOwnZone(player)
                || player == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson()) {
            return;
        }
        double a = random.nextDouble() * Math.PI * 2.0;
        player.level().addParticle(ModParticles.CROWN_GLINT.get(), player.getX() + Math.cos(a) * 0.36,
                player.getEyeY() + 0.2 + random.nextDouble() * 0.35, player.getZ() + Math.sin(a) * 0.36, 0.0, 0.008, 0.0);
    }

    private CrownClient() {}
}
