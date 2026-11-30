package com.betterpvp.combat;

import java.util.Collection;
import java.util.List;

import com.betterpvp.BetterPvP;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.registry.ModAttachments;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.item.component.KineticWeapon;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The spear's two combos (docs/DESIGN.md §10.15):
 * <ul>
 * <li>Lunge: every lunge counts (a jab with the Lunge enchantment that actually lunges, see
 * {@link #onLunge}). Perk:
 * no jab cooldown, so lunges can be chained.</li>
 * <li>Perfuração: charge hits while gliding count (in ComboEvents). Perk: the charge hits a wider
 * area — an extra pass with a bigger hit box after the vanilla one.</li>
 * </ul>
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class SpearMechanics {
    /** Perfuração perk: extra reach and hit box margin of the charge. */
    private static final float WIDE_EXTRA_REACH = 1.0F;
    private static final float WIDE_MARGIN = 1.0F;
    private static final int FULL_ATTACK_STRENGTH = 1000;
    /** The vanilla Lunge enchantment's exhaustion per lunge, per level. */
    private static final float LUNGE_EXHAUSTION_PER_LEVEL = 4.0F;
    /** Lunge perk: the share of that exhaustion given back (half the hunger per lunge). */
    private static final float PERK_HUNGER_REFUND = 0.5F;

    /**
     * A lunge just happened: called by the {@code betterpvp:lunge_jab} enchantment effect that the
     * mod adds to the vanilla Lunge enchantment ({@link LungeJabEffect}). It runs inside the jab,
     * only when vanilla's Lunge conditions pass (no vehicle, no elytra, not in water, food > 6 or
     * creative), with the spear that jabbed, so a swap to another weapon in the same tick doesn't
     * hide it. Switching to a spear isn't a jab, so it never gets here.
     */
    public static void onLunge(ServerPlayer player, ItemStack spear, int level) {
        if (WeaponRules.isSpecialWeapon(spear)) {
            return; // the Alabarda do Dragão lunges, but it has its own combo and opens no swap
        }
        player.getData(ModAttachments.COMBAT).lastLunge = player.level().getGameTime();
        if (Combos.isPerkActive(player, ComboType.SPEAR_LUNGE)) {
            // Perk balance: chained lunges cost half the hunger. The effect runs after the
            // vanilla exhaustion of the same lunge, before it turns into hunger.
            player.getFoodData().addExhaustion(-LUNGE_EXHAUSTION_PER_LEVEL * level * PERK_HUNGER_REFUND);
        }
        Combos.hit(player, ComboType.SPEAR_LUNGE, null);
        // Quick Swap "Meteoro" (spear -> mace): the lunge opens the window; its level sets the fall bonus.
        com.betterpvp.swap.Swaps.open(player, com.betterpvp.swap.SwapPair.METEOR, 1.0F, null,
                (float) com.betterpvp.config.SwapConfig.meteorLungeFall(level));
    }

    /** Game time of the player's last lunge (for Quick Swap openings), or a very old time. */
    public static long lastLunge(Player player) {
        return player.getData(ModAttachments.COMBAT).lastLunge;
    }

    @SubscribeEvent
    static void onPlayerTickPost(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        ItemStack main = player.getMainHandItem();
        if (!WeaponRules.isSpear(main)) {
            return;
        }
        // Lunge perk: no jab cooldown (both sides, so the client sends the jabs and the server takes them).
        if (Combos.isPerkActive(player, ComboType.SPEAR_LUNGE)) {
            player.attackStrengthTicker = Math.max(player.attackStrengthTicker, FULL_ATTACK_STRENGTH);
        }
        if (Combos.isPerkActive(player, ComboType.SPEAR_PIERCE) && player.isUsingItem() && player.getUseItem() == main) {
            if (player instanceof ServerPlayer server) {
                wideCharge(server, main);
            } else if (player.tickCount % 2 == 0) {
                chargeAura(player);
            }
        }
    }

    /**
     * Perfuração perk: the same hit test as the vanilla charge (KineticWeapon#damageEntities), with
     * a longer reach and a fatter hit box. Entities the vanilla pass already hit are remembered as
     * stabbed and skipped.
     */
    private static void wideCharge(ServerPlayer player, ItemStack spear) {
        KineticWeapon kinetic = spear.get(DataComponents.KINETIC_WEAPON);
        if (kinetic == null) {
            return;
        }
        int ticksUsed = spear.getUseDuration(player) - player.getUseItemRemainingTicks() - kinetic.delayTicks();
        if (ticksUsed < 0) {
            return;
        }
        AttackRange base = player.getAttackRangeWith(spear);
        AttackRange wide = new AttackRange(base.minReach(), base.maxReach() + WIDE_EXTRA_REACH, base.minCreativeReach(),
                base.maxCreativeReach() + WIDE_EXTRA_REACH, Math.max(base.hitboxMargin(), WIDE_MARGIN), base.mobFactor());
        Vec3 look = player.getLookAngle();
        double attackerSpeed = look.dot(KineticWeapon.getMotion(player));
        double baseDamage = player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
        Collection<EntityHitResult> hits = ProjectileUtil.getHitEntitiesAlong(player, wide,
                        e -> PiercingWeapon.canHitEntity(player, e), ClipContext.Block.COLLIDER)
                .map(blocked -> List.<EntityHitResult>of(), entities -> entities);
        for (EntityHitResult hit : hits) {
            Entity target = hit.getEntity();
            if (target instanceof EnderDragonPart part) {
                target = part.parentMob;
            }
            if (player.wasRecentlyStabbed(target, kinetic.contactCooldownTicks())) {
                continue;
            }
            player.rememberStabbedEntity(target);
            double relativeSpeed = Math.max(0.0, attackerSpeed - look.dot(KineticWeapon.getMotion(target)));
            boolean dismount = kinetic.dismountConditions().map(c -> c.test(ticksUsed, attackerSpeed, relativeSpeed, 1.0)).orElse(false);
            boolean knockback = kinetic.knockbackConditions().map(c -> c.test(ticksUsed, attackerSpeed, relativeSpeed, 1.0)).orElse(false);
            boolean damage = kinetic.damageConditions().map(c -> c.test(ticksUsed, attackerSpeed, relativeSpeed, 1.0)).orElse(false);
            if (dismount || knockback || damage) {
                float amount = (float) baseDamage + Mth.floor(relativeSpeed * kinetic.damageMultiplier());
                player.stabAttack(EquipmentSlot.MAINHAND, target, amount, damage, knockback, dismount);
            }
        }
    }

    /** Client: a faint ring of sparks ahead of the spear tip showing the wider charge area. */
    private static void chargeAura(Player player) {
        Vec3 look = player.getLookAngle();
        Vec3 tip = player.getEyePosition().add(look.scale(3.0));
        Vec3 side = new Vec3(-look.z, 0.0, look.x).normalize();
        for (int i = 0; i < 6; i++) {
            double angle = player.tickCount * 0.4 + i * (Math.PI / 3.0);
            Vec3 p = tip.add(side.scale(Math.cos(angle) * WIDE_MARGIN)).add(0.0, Math.sin(angle) * WIDE_MARGIN, 0.0);
            player.level().addParticle(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 0.0, 0.0, 0.0);
        }
    }

    private SpearMechanics() {}
}
