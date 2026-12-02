package com.betterpvp.gadget;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.registry.ModDataComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * A weapon sharpened with the Pedra de Amolar (v1.1.0): the {@code betterpvp:sharpened} component,
 * the hits left. Every melee hit with it does {@code whetstoneDamage} more and spends a hit; at 0 the
 * edge is gone. It's apart from the Revestimentos: a weapon can be sharpened and coated at once.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class Sharpening {

    public static int hits(ItemStack weapon) {
        Integer hits = weapon.get(ModDataComponents.SHARPENED.get());
        return hits == null ? 0 : hits;
    }

    public static float bonus() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.WHETSTONE_DAMAGE.get().floatValue() : 1.5F;
    }

    /** A melee hit by an attacker holding a sharpened weapon: more damage. */
    @SubscribeEvent
    static void onIncoming(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide() || !(event.getSource().getEntity() instanceof LivingEntity attacker)
                || event.getSource().getDirectEntity() != attacker || hits(attacker.getMainHandItem()) <= 0) {
            return;
        }
        event.setAmount(event.getAmount() + bonus());
    }

    /** One hit fewer for each one that landed. */
    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        if (!(target.level() instanceof ServerLevel) || event.getHealthDamage() <= 0.0F
                || !(event.getSource().getEntity() instanceof LivingEntity attacker) || event.getSource().getDirectEntity() != attacker) {
            return;
        }
        ItemStack weapon = attacker.getMainHandItem();
        int hits = hits(weapon);
        if (hits <= 0) {
            return;
        }
        if (hits <= 1) {
            weapon.remove(ModDataComponents.SHARPENED.get());
            TrainingDummy.annotate(target, Component.translatable("betterpvp.whetstone.worn_off").withStyle(ChatFormatting.GRAY));
        } else {
            weapon.set(ModDataComponents.SHARPENED.get(), hits - 1);
        }
    }

    private Sharpening() {}
}
