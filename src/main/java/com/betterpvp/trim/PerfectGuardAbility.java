package com.betterpvp.trim;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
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
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.jspecify.annotations.Nullable;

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
    private static final Identifier MAX_ABSORPTION = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "trim.perfect_guard");

    @Override
    public int tier() {
        return 5;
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
        ParticleBurst.of(ParticleTypes.WAX_ON, 24, 0.6, 0.9, 0.6, 0.2).at(player.getX(), player.getY() + 1.0, player.getZ()).send(level);
        undisable(player);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        undisable(player);
        if (age % 10 == 0 && player.isUsingItem() && shield(player) != null) {
            ParticleBurst.of(ParticleTypes.WAX_ON, 3, 0.5, 0.7, 0.5, 0.0).at(player.getX(), player.getY() + 1.0, player.getZ()).send(player.level());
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
        ParticleBurst.of(ParticleTypes.CRIT, 8, 0.3, 0.3, 0.3, 0.2).at(player.getX(), player.getY(0.6), player.getZ()).send(level);
    }

    private static double maxAbsorption() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.PERFECT_GUARD_MAX_ABSORPTION.get() : 8.0;
    }
}
