package com.betterpvp.trim;

import com.betterpvp.combat.ServerCombat;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.item.OrbitalRodItem;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The hook of the Canhão Orbital's rod (v1.4.0): vanilla's (that is all the clients see), thrown much
 * faster, on a line as long as the ability's range, and that never pulls nor fishes anything up.
 */
public final class OrbitalHook extends FishingHook {
    /** The hook loses 8% of its speed a tick, so it travels 12.5 times the speed it leaves with. */
    private static final double DRAG = 0.08;

    private OrbitalHook(ServerPlayer owner) {
        super(EntityTypes.FISHING_BOBBER, owner.level());
        this.setOwner(owner);
        Vec3 look = owner.getLookAngle();
        Vec3 from = owner.getEyePosition().add(look.scale(0.3));
        this.snapTo(from.x, from.y, from.z, owner.getYRot(), owner.getXRot());
        this.setDeltaMovement(look.scale(OrbitalCannonAbility.range() * DRAG).add(0.0, 0.12, 0.0));
    }

    /** Throws {@code owner}'s hook where it looks. */
    public static void cast(ServerPlayer owner) {
        owner.level().addFreshEntity(new OrbitalHook(owner));
        ServerCombat.broadcastAnimation(owner, WeaponAnimations.ORBITAL_CAST, true);
    }

    @Override
    protected boolean shouldStopFishing(Player owner) {
        double reach = OrbitalCannonAbility.range() + 8.0;
        if (owner.canInteractWithLevel() && (isRod(owner.getMainHandItem()) || isRod(owner.getOffhandItem())) && this.distanceToSqr(owner) <= reach * reach) {
            return false;
        }
        this.discard();
        return true;
    }

    private static boolean isRod(ItemStack stack) {
        return stack.getItem() instanceof OrbitalRodItem;
    }

    /** Only {@link OrbitalCannonAbility#reel} uses it; anything else just loses it. */
    @Override
    public int retrieve(ItemStack rod) {
        this.discard();
        return 0;
    }
}
