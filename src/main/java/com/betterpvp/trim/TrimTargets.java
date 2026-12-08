package com.betterpvp.trim;

import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.gadget.Gadgets;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

/**
 * Who a trim ability hits (v1.3.0). No ability buffs another player, so "ally" only means
 * <b>not hit</b>: the same scoreboard team ({@code isAlliedTo}) and the player's own tamed
 * animals. Without a team, every other player is an enemy. Bosses ({@code #betterpvp:gadget_immune})
 * take the damage but not the control.
 */
public final class TrimTargets {
    /** Whether {@code player}'s ability hits {@code entity}. */
    public static boolean isEnemy(Player player, Entity entity) {
        return entity != player
                && entity instanceof LivingEntity living
                && living.isAlive()
                && !living.isSpectator()
                && !(entity instanceof ArmorStand)
                && !player.isAlliedTo(entity)
                && !(entity instanceof OwnableEntity pet && pet.getOwner() == player)
                && !VexAbility.isSummonedBy(entity, player);
    }

    /** Bosses and big mobs: damage, but no slowness, glowing-control, pulling, blinding... */
    public static boolean resistsControl(Entity entity) {
        return Gadgets.isImmune(entity);
    }

    /** "Boss: immune to control", on a training dummy only (a dummy is never a boss, but a GameTest may tag one). */
    public static void annotateImmune(Entity entity) {
        TrainingDummy.annotate(entity, Component.translatable("betterpvp.trim.immune").withStyle(ChatFormatting.GRAY));
    }

    private TrimTargets() {}
}
