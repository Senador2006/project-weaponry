package com.betterpvp.trim;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Guarda Perfeita (v1.3.2; Ala, Sentinela, Ala, Sentinela, all iron), for the shield players of UHC:
 * while it lasts, a raised shield blocks everything aimed at the player from <b>any side</b>, from
 * the very first tick (no raise delay), and an axe can't disable it. Each blocked hit pushes a
 * melee attacker back and gives absorption, up to a cap (UHC has no natural healing). No price.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class PerfectGuardAbility implements TrimAbility {
    public static final String NAME = "perfect_guard";
    public static final String ID = BetterPvP.MODID + ":" + NAME;
    private static final int STEEL = 0xFFD98A;
    private static final Identifier MAX_ABSORPTION = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "trim.perfect_guard");

    @Override
    public int tier() {
        return 5;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_GUARD;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.SHIELD;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.PERFECT_GUARD;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.PERFECT_GUARD_DURATION.getAsInt() : 200;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        AttributeInstance max = player.getAttribute(Attributes.MAX_ABSORPTION);
        if (max != null) {
            max.addOrUpdateTransientModifier(new AttributeModifier(MAX_ABSORPTION, maxAbsorption(), AttributeModifier.Operation.ADD_VALUE));
        }
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 1.2F, 0.7F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.5F, 1.5F);
        ParticleBurst plates = TrimVisuals.plates(0.55, STEEL, 22);
        for (int i = 0; i < 6; i++) { // a wall of plates closing around the player
            double a = Math.PI / 3.0 * i;
            plates.at(player.getX() + Math.cos(a) * 1.15, player.getY() + 0.75, player.getZ() + Math.sin(a) * 1.15, Math.cos(a), 0.0, Math.sin(a));
        }
        plates.send(level);
        LegendaryEffects.shockRing(level, player.position(), 2.4, STEEL, 0);
        undisable(player);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        undisable(player);
        if (age % 10 == 0 && player.isUsingItem() && shield(player) != null) {
            plate(player, Vec3.directionFromRotation(0.0F, player.getYRot()), 0.42, 12);
        }
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        AttributeInstance max = player.getAttribute(Attributes.MAX_ABSORPTION);
        if (max != null) {
            max.removeModifier(MAX_ABSORPTION);
        }
        player.setAbsorptionAmount(Math.min(player.getAbsorptionAmount(), player.getMaxAbsorption()));
    }

    public static boolean active(Entity entity) {
        return entity instanceof ServerPlayer player && ServerTrims.isActive(player, ID);
    }

    /** The shield the player is raising (any item that blocks attacks), or null. */
    public static @Nullable ItemStack shield(LivingEntity entity) {
        if (!entity.isUsingItem()) {
            return null;
        }
        ItemStack using = entity.getUseItem();
        return using.has(DataComponents.BLOCKS_ATTACKS) ? using : null;
    }

    /** An axe can't disable it: a shield cooldown (from before, or whatever slipped through) is lifted. */
    private static void undisable(ServerPlayer player) {
        for (ItemStack stack : new ItemStack[] {player.getMainHandItem(), player.getOffhandItem()}) {
            if (stack.has(DataComponents.BLOCKS_ATTACKS) && player.getCooldowns().isOnCooldown(stack)) {
                player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(stack));
            }
        }
    }

    /**
     * With the shield up, the hit is blocked here, before vanilla looks at the angle or the raise
     * delay, and before an axe gets to disable it. What the shield doesn't stop (its bypass tag:
     * falling, fire...) still goes through.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !active(player)) {
            return;
        }
        ItemStack shield = shield(player);
        DamageSource source = event.getSource();
        if (shield == null || event.getAmount() <= 0.0F) {
            return;
        }
        BlocksAttacks blocks = shield.get(DataComponents.BLOCKS_ATTACKS);
        if (blocks == null || blocks.bypassedBy().map(set -> set.contains(source.typeHolder())).orElse(false)) {
            return;
        }
        event.setCanceled(true);
        block(player, shield, blocks, source, event.getAmount());
    }

    private static void block(ServerPlayer player, ItemStack shield, BlocksAttacks blocks, DamageSource source, float damage) {
        ServerLevel level = player.level();
        blocks.onBlocked(level, player);
        blocks.hurtBlockingItem(level, shield, player, player.getUsedItemHand(), damage);
        float absorption = ServerConfig.SPEC.isLoaded() ? ServerConfig.PERFECT_GUARD_ABSORPTION.get().floatValue() : 1.0F;
        player.setAbsorptionAmount(Math.min(player.getMaxAbsorption(), player.getAbsorptionAmount() + absorption));
        if (source.getEntity() instanceof LivingEntity attacker && attacker != player && source.getDirectEntity() == attacker) {
            double knockback = ServerConfig.SPEC.isLoaded() ? ServerConfig.PERFECT_GUARD_KNOCKBACK.get() : 0.8;
            attacker.knockback(knockback, player.getX() - attacker.getX(), player.getZ() - attacker.getZ(), source, damage);
            attacker.hurtMarked = true;
        }
        Vec3 from = source.getSourcePosition();
        Vec3 toward = from == null ? Vec3.directionFromRotation(0.0F, player.getYRot()) : new Vec3(from.x - player.getX(), 0.0, from.z - player.getZ());
        plate(player, toward.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : toward.normalize(), 0.62, 9);
        TrimVisuals.burst(level, player, 12, STEEL, 0.1, 0.2);
    }

    /** A plate in front of the player's chest (below its own eyes), facing {@code out}. */
    private static void plate(ServerPlayer player, Vec3 out, double size, int ticks) {
        TrimVisuals.plates(size, STEEL, ticks).at(player.getX() + out.x * 1.05, player.getY() + 0.8, player.getZ() + out.z * 1.05, out.x, 0.0, out.z)
                .send(player.level());
    }

    private static double maxAbsorption() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.PERFECT_GUARD_MAX_ABSORPTION.get() : 8.0;
    }
}
