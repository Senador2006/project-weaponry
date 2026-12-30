package com.betterpvp.combat;

import java.util.List;

import com.betterpvp.BetterPvP;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.ComboConfig;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.finisher.FinisherManager;
import com.betterpvp.item.AbyssBladeItem;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.PlaneParticleOptions;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModEffects;
import com.betterpvp.registry.ModParticles;
import com.betterpvp.util.ParticleBurst;
import com.betterpvp.util.ServerScheduler;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Lâmina do Abismo (v0.4.0), everything but the item's own numbers ({@link AbyssBladeItem}):
 *
 * <ul>
 * <li><b>Two hands</b>: while it's in the main hand the off hand stays empty (whatever is there goes
 * to the inventory, {@code F} can't put the blade there).</li>
 * <li><b>Sweep</b>: every swing hits everyone in a {@code abyssBlade.sweepAngle} arc in front, within
 * reach, at the swing's full damage (not the reduced sweep damage). A full-strength swing disables
 * a raised shield.</li>
 * <li><b>Sem Dor</b>: more damage with less health, up to {@code abyssBlade.maxLowHpBonus} at 10%.</li>
 * <li><b>Giro</b> (heavy attack on {@code G}): a 360° cut around the player.</li>
 * <li><b>Massacre</b> ({@link ComboType#ABYSS_BLADE}, not interruptible): swings that land, one per
 * swing however many targets it hits; the Giro counts 2.</li>
 * <li><b>Fúria</b> (the perk): more damage, no knockback, life steal, immune to Slowness. When it
 * ends, the Exaustão: Weakness, Slowness and hunger.</li>
 * <li><b>No finisher</b>, like every special weapon.</li>
 * </ul>
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class AbyssBlade {
    /** Any value above the weapon's cooldown means a full-strength swing (as in ServerCombat). */
    private static final int FULL_ATTACK_STRENGTH = 1000;
    /** A swing at least this strong disables shields. */
    private static final float FULL_SWING = 0.9F;
    /** Sem Dor reaches its full bonus at this share of max health. */
    private static final float LOW_HEALTH = 0.1F;
    private static final double SWEEP_KNOCKBACK = 0.4;

    public static boolean isAbyssBlade(ItemStack stack) {
        return stack.getItem() instanceof AbyssBladeItem;
    }

    public static boolean holds(Player player) {
        return isAbyssBlade(player.getMainHandItem());
    }

    // ------------------------------------------------------------------ two hands

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isSpectator()) {
            ItemStack off = player.getOffhandItem();
            if (!off.isEmpty() && (WeaponRules.isTwoHanded(player.getMainHandItem()) || WeaponRules.isTwoHanded(off))) {
                freeOffhand(player);
            }
        }
    }

    /**
     * Moves whatever is in the off hand to the inventory (or drops it if there's no room). For every
     * two-handed weapon ({@link WeaponRules#isTwoHanded}: this one and the Rompe-Terra).
     */
    public static void freeOffhand(ServerPlayer player) {
        ItemStack off = player.getOffhandItem();
        ItemStack weapon = WeaponRules.isTwoHanded(player.getMainHandItem()) ? player.getMainHandItem() : off;
        player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        if (!player.getInventory().add(off) && !off.isEmpty()) {
            player.drop(off, false);
        }
        player.sendOverlayMessage(Component.translatable("betterpvp.two_hands", weapon.getHoverName()).withStyle(ChatFormatting.GRAY));
    }

    /** {@code F} can't put a two-handed weapon in the off hand (nor anything in it while one is held). */
    @SubscribeEvent
    static void onSwapHands(LivingSwapItemsEvent.Hands event) {
        if (WeaponRules.isTwoHanded(event.getItemSwappedToOffHand())) {
            event.setCanceled(true);
        }
    }

    // ------------------------------------------------------------------ damage

    /** Remembers how charged the swing is before vanilla resets the attack timer. */
    @SubscribeEvent
    static void onAttack(AttackEntityEvent event) {
        Player player = event.getEntity();
        if (holds(player)) {
            player.getData(ModAttachments.COMBAT).swingStrength = player.getAttackStrengthScale(0.5F);
        }
    }

    /** Sem Dor and the Fúria's extra damage, on every blade hit (sweeps and the Giro too). */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide() || !(event.getSource().getEntity() instanceof Player attacker)
                || event.getSource().getDirectEntity() != attacker || !holds(attacker)) {
            return;
        }
        float multiplier = 1.0F + lowHealthBonus(attacker);
        if (attacker.hasEffect(ModEffects.FURY)) {
            multiplier += ServerConfig.ABYSS_BLADE_FURY_DAMAGE.get().floatValue();
        }
        event.setAmount(event.getAmount() * multiplier);
    }

    /** 0 at full health, up to {@code abyssBlade.maxLowHpBonus} at 10% health or less. */
    public static float lowHealthBonus(LivingEntity player) {
        float ratio = player.getHealth() / Math.max(1.0F, player.getMaxHealth());
        float t = Mth.clamp((1.0F - ratio) / (1.0F - LOW_HEALTH), 0.0F, 1.0F);
        return t * ServerConfig.ABYSS_BLADE_LOW_HP_BONUS.get().floatValue();
    }

    /** A full-strength swing into a raised shield disables it. */
    @SubscribeEvent
    static void onShieldBlock(LivingShieldBlockEvent event) {
        int ticks = ServerConfig.ABYSS_BLADE_SHIELD_DISABLE_TICKS.getAsInt();
        if (!event.getBlocked() || ticks <= 0 || !(event.getEntity().level() instanceof ServerLevel level)
                || !(event.getDamageSource().getEntity() instanceof ServerPlayer attacker)
                || event.getDamageSource().getDirectEntity() != attacker || !holds(attacker)
                || attacker.getData(ModAttachments.COMBAT).swingStrength < FULL_SWING) {
            return;
        }
        LivingEntity blocker = event.getEntity();
        ItemStack using = blocker.getUseItem();
        BlocksAttacks blocks = using.get(DataComponents.BLOCKS_ATTACKS);
        if (blocks != null && !isAbyssBlade(using)) {
            blocks.disable(level, blocker, ticks / 20.0F, using);
        }
    }

    // ------------------------------------------------------------------ sweep, combo, life steal

    @SubscribeEvent
    static void onDamageDealt(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (victim.level().isClientSide() || !(source.getEntity() instanceof ServerPlayer attacker) || attacker == victim
                || source.getDirectEntity() != attacker || !holds(attacker) || FinisherManager.isInFinisher(attacker)) {
            return;
        }
        lifeSteal(attacker, event.getHealthDamage());
        CombatState state = attacker.getData(ModAttachments.COMBAT);
        if (state.bladeSweeping) {
            return; // an extra target of a sweep or of the Giro: counted by the swing itself
        }
        sweep(attacker, victim);
        if (event.getHealthDamage() > 0.0F) {
            countSwing(attacker, victim, 1);
        }
    }

    private static void lifeSteal(ServerPlayer attacker, float damage) {
        if (damage > 0.0F && attacker.hasEffect(ModEffects.FURY)) {
            attacker.heal(damage * ServerConfig.ABYSS_BLADE_FURY_LIFESTEAL.get().floatValue());
        }
    }

    /** Hits everyone else in the arc in front, within reach, with the swing's damage. */
    public static void sweep(ServerPlayer attacker, LivingEntity primary) {
        ServerLevel level = attacker.level();
        double reach = attacker.entityInteractionRange();
        double halfAngle = Math.toRadians(ServerConfig.ABYSS_BLADE_SWEEP_ANGLE.get() / 2.0);
        Vec3 look = horizontal(attacker.getViewVector(1.0F));
        List<LivingEntity> targets = around(attacker, reach, Math.cos(halfAngle), look, primary);

        CombatState state = attacker.getData(ModAttachments.COMBAT);
        float strength = state.swingStrength;
        float base = (float) attacker.getAttributeValue(Attributes.ATTACK_DAMAGE) * (0.2F + strength * strength * 0.8F);
        DamageSource source = attacker.damageSources().playerAttack(attacker);
        ItemStack weapon = attacker.getMainHandItem();
        float yaw = attacker.getYRot() * Mth.DEG_TO_RAD;
        state.bladeSweeping = true;
        try {
            for (LivingEntity target : targets) {
                float damage = EnchantmentHelper.modifyDamage(level, weapon, target, source, base);
                if (target.hurtServer(level, source, damage)) {
                    target.knockback(SWEEP_KNOCKBACK, Mth.sin(yaw), -Mth.cos(yaw), source, damage);
                    EnchantmentHelper.doPostAttackEffects(level, target, source);
                }
            }
        } finally {
            state.bladeSweeping = false;
        }
        sweepEffect(attacker, look, halfAngle, Math.min(reach, 3.2));
        level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS, 1.0F, 0.6F);
    }

    /**
     * Giro (heavy attack on {@code G}): a full-strength hit, times the heavy multiplier, on everyone
     * within {@code abyssBlade.spinRadius}. Called by ServerCombat when the charge is released.
     */
    public static void spin(ServerPlayer player, float multiplier) {
        ServerLevel level = player.level();
        double radius = ServerConfig.ABYSS_BLADE_SPIN_RADIUS.get();
        List<LivingEntity> targets = around(player, radius, -1.0, Vec3.ZERO, null);
        CombatState state = player.getData(ModAttachments.COMBAT);
        LivingEntity first = null;
        state.bladeSweeping = true;
        try {
            for (LivingEntity target : targets) {
                player.attackStrengthTicker = FULL_ATTACK_STRENGTH;
                state.pendingDamageMultiplier = multiplier;
                float before = target.getHealth();
                player.attack(target);
                if (target.getHealth() < before && first == null) {
                    first = target;
                }
                Vec3 out = horizontal(target.position().subtract(player.position()));
                target.knockback(ServerConfig.HEAVY_KNOCKBACK.get(), -out.x, -out.z, player.damageSources().playerAttack(player), 0.0F);
            }
        } finally {
            state.pendingDamageMultiplier = 1.0F;
            state.bladeSweeping = false;
        }
        if (first != null) {
            countSwing(player, first, 2);
        }
        spinEffect(player, radius);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS, 1.2F, 0.45F);
    }

    /** Living things around {@code player} within {@code range} whose direction has a dot product >= {@code minDot} with {@code look}. */
    private static List<LivingEntity> around(ServerPlayer player, double range, double minDot, Vec3 look, Entity except) {
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range + 1.0, 1.0, range + 1.0),
                e -> {
                    if (e == player || e == except || !e.isAlive() || e.isSpectator() || player.isAlliedTo(e)
                            || (e instanceof ArmorStand stand && stand.isMarker())) {
                        return false;
                    }
                    Vec3 to = horizontal(e.position().subtract(player.position()));
                    double distance = e.position().subtract(player.position()).horizontalDistance();
                    if (distance - e.getBbWidth() / 2.0 > range) {
                        return false;
                    }
                    return distance < 0.5 || minDot <= -1.0 || to.dot(look) >= minDot;
                });
    }

    private static Vec3 horizontal(Vec3 v) {
        Vec3 flat = new Vec3(v.x, 0.0, v.z);
        return flat.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
    }

    /** The blade's arc in front of {@code player}: a crescent lying on the plane of the swing, shedding black fire. */
    private static void sweepEffect(ServerPlayer player, Vec3 look, double halfAngle, double radius) {
        boolean toTheLeft = player.getRandom().nextBoolean();
        crescent(player, look, radius, (toTheLeft ? -1 : 1) * (8.0 + player.getRandom().nextInt(12)), toTheLeft, 0);
        wake(player, look, halfAngle * 0.85, radius);
    }

    /** The spin: three crescents, each picking up where the last one ends. */
    private static void spinEffect(ServerPlayer player, double radius) {
        Vec3 look = horizontal(player.getViewVector(1.0F));
        for (int i = 0; i < 3; i++) {
            crescent(player, look.yRot((float) (Math.PI * 2.0 / 3.0 * i)), radius, 5.0 - 5.0 * i, true, i * 2);
        }
        wake(player, look, Math.PI, radius);
        LegendaryEffects.shockRing(player.level(), player.position(), radius, LegendaryEffects.CRIMSON, 2);
    }

    private static void crescent(ServerPlayer player, Vec3 look, double radius, double roll, boolean toTheLeft, int delay) {
        LegendaryEffects.plane(player.level(),
                PlaneParticleOptions.along(ModParticles.ABYSS_SWEEP.get(), look, 0.0, roll, toTheLeft ? radius : -radius),
                new Vec3(player.getX(), player.getY(0.55), player.getZ()), delay, 0.0, 0.0);
    }

    private static void wake(ServerPlayer player, Vec3 look, double halfAngle, double radius) {
        ParticleBurst wake = ParticleBurst.of(ModParticles.ABYSS_MOTE.get(), 0, 0.0, 0.0, 0.0, 1.0);
        int flakes = 4 + (int) Math.round(halfAngle * 5.0);
        for (int i = 0; i < flakes; i++) {
            Vec3 way = look.yRot((float) (halfAngle * (player.getRandom().nextDouble() * 2.0 - 1.0)));
            double r = radius * (0.75 + 0.25 * player.getRandom().nextDouble());
            wake.at(player.getX() + way.x * r, player.getY(0.4 + 0.3 * player.getRandom().nextDouble()), player.getZ() + way.z * r,
                    way.x * 0.05, 0.02, way.z * 0.05);
        }
        wake.send(player.level());
    }

    /** {@code hits} Massacre hits; starts the Fúria if they complete the combo. */
    static void countSwing(ServerPlayer player, LivingEntity target, int hits) {
        if (Combos.isPerkActive(player, ComboType.ABYSS_BLADE)) {
            return;
        }
        for (int i = 0; i < hits; i++) {
            Combos.hit(player, ComboType.ABYSS_BLADE, target);
        }
        if (Combos.isPerkActive(player, ComboType.ABYSS_BLADE)) {
            startFury(player);
        }
    }

    // ------------------------------------------------------------------ Fúria + Exaustão

    public static void startFury(ServerPlayer player) {
        int ticks = ComboConfig.get(ComboType.ABYSS_BLADE).perkTicks().get();
        player.removeEffect(MobEffects.SLOWNESS);
        player.addEffect(new MobEffectInstance(ModEffects.FURY, ticks, 0, false, true, true));
        ServerLevel level = player.level();
        ServerCombat.broadcastAnimation(player, WeaponAnimations.ABYSS_BLADE_FURY, true); // the roar
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.8F, 0.7F);
        // The roar: a crimson ring runs out from the feet and black fire bursts up around them. While it lasts, the
        // effect itself sheds the same fire (FuryEffect).
        LegendaryEffects.shockRing(level, player.position(), 3.5, LegendaryEffects.CRIMSON, 0);
        LegendaryEffects.shockRing(level, player.position(), 2.2, LegendaryEffects.CRIMSON, 4);
        LegendaryEffects.circle(level, ModParticles.ABYSS_MOTE.get(), player.position().add(0.0, 0.1, 0.0), 0.7, 28, 0.06, 0.16);
        LegendaryEffects.scatter(level, ModParticles.ABYSS_MOTE.get(), player, 20, 0.12);
        player.sendOverlayMessage(Component.translatable("betterpvp.abyss_blade.fury").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
    }

    /** Fúria: Slowness doesn't take. */
    @SubscribeEvent
    static void onEffectApplicable(MobEffectEvent.Applicable event) {
        if (event.getEffectInstance().getEffect().is(MobEffects.SLOWNESS) && event.getEntity().hasEffect(ModEffects.FURY)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** Milk doesn't calm the Fúria: it ends with its time (and then the Exaustão comes). */
    @SubscribeEvent
    static void onEffectRemoved(MobEffectEvent.Remove event) {
        MobEffectInstance instance = event.getEffectInstance();
        if (event.getEffect().is(ModEffects.FURY) && instance != null && !instance.endsWithin(0) && event.getEntity().isAlive()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onEffectExpired(MobEffectEvent.Expired event) {
        if (event.getEffectInstance() != null && event.getEffectInstance().getEffect().is(ModEffects.FURY)
                && event.getEntity() instanceof ServerPlayer player) {
            ServerScheduler.schedule(1, () -> exhaust(player)); // once the Fúria is gone, so the Slowness takes
        }
    }

    /** Exaustão: Weakness I, Slowness I and hunger, after the Fúria. */
    public static void exhaust(ServerPlayer player) {
        if (!player.isAlive()) {
            return;
        }
        int ticks = ServerConfig.ABYSS_BLADE_EXHAUSTION_TICKS.getAsInt();
        if (ticks > 0) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 0));
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 0));
        }
        int food = ServerConfig.ABYSS_BLADE_EXHAUSTION_FOOD.getAsInt();
        player.getFoodData().setFoodLevel(Math.max(0, player.getFoodData().getFoodLevel() - food));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 1.0F, 0.6F);
        player.sendOverlayMessage(Component.translatable("betterpvp.abyss_blade.exhausted").withStyle(ChatFormatting.GRAY));
    }

    private AbyssBlade() {}
}
