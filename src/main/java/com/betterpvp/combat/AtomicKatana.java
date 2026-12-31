package com.betterpvp.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.betterpvp.BetterPvP;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.item.AtomicKatanaItem;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModParticles;
import com.betterpvp.registry.ModSounds;
import com.betterpvp.util.ServerScheduler;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Katana Atômica (v1.2.0, Etapa J), everything but the item's own numbers ({@link AtomicKatanaItem}).
 *
 * <ul>
 * <li><b>Corte duplo</b> (right click): out up to {@code atomic.slashStep} blocks at 100% damage,
 * stopping at the target or a wall. If it hit a creature and no shield held it,
 * {@code atomic.returnDelayTicks} later the player goes back the same way and cuts again: that
 * second cut ignores the immunity the first one left, and only that. A blocked way back still cuts;
 * the player walks as far as it goes. The cooldown ({@code atomic.returnCooldownTicks}) starts when
 * the return ends.</li>
 * <li><b>Átomo</b> ({@link ComboType#ATOMIC}): with the perk, the next double slash that lands opens
 * the circle where the owner is: {@code atomic.zoneRadius} blocks for {@code atomic.zoneTicks}. The
 * owner vanishes and can't leave by walking, Dash, Double Jump, Slide, pearl or elytra; neither can
 * any creature inside (or that walks in): it's pulled back to the edge, unless something pushed it out.
 * The first {@code atomic.zoneWindupTicks} deal nothing; then {@code atomic.zoneHitDamage}
 * every {@code atomic.zoneHitInterval} ticks to everyone inside, armor counting, at most
 * {@code atomic.zoneMaxHits} times each. A push that takes the owner out ends it. Taking damage
 * doesn't. No cutting, throwing or gadgets in it. A double slash that misses plays
 * {@link WeaponAnimations#ATOMIC_MISS} instead of the way back.</li>
 * <li>No finisher, like every altar weapon.</li>
 * </ul>
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class AtomicKatana {
    public static final ResourceKey<DamageType> ZONE_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(BetterPvP.MODID, "atomic_cut"));
    /** A push this recent (ticks) when the owner is found outside ends the circle; otherwise they're pulled back in. */
    private static final int PUSH_MEMORY = 15;
    /** Slack past the edge before the owner is pulled back (walking into it isn't jittery). */
    private static final double EDGE_SLACK = 0.35;
    /** Ticks after a missed double slash before the recovery (the slash's own length, 0.3 s). */
    private static final int MISS_RECOVER_DELAY = 6;

    /** Per owner: hits each target has taken from the current circle. */
    private static final Map<UUID, Map<UUID, Integer>> ZONE_HITS = new HashMap<>();
    /** Per entity, while any circle is open: game time of the last push (knockback, explosion, a hit from someone else). */
    private static final Map<UUID, Long> LAST_PUSH = new HashMap<>();
    /** Per owner: the creatures its circle holds (whoever has been inside it). */
    private static final Map<UUID, java.util.Set<UUID>> TRAPPED = new HashMap<>();

    public static boolean isAtomicKatana(ItemStack stack) {
        return stack.getItem() instanceof AtomicKatanaItem;
    }

    public static boolean holds(Player player) {
        return isAtomicKatana(player.getMainHandItem());
    }

    // ------------------------------------------------------------------ numbers

    private static double slashStep() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.ATOMIC_SLASH_STEP.get() : 3.0;
    }

    public static int returnDelay() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.ATOMIC_RETURN_DELAY.getAsInt() : 4;
    }

    public static int returnCooldown() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.ATOMIC_RETURN_COOLDOWN.getAsInt() : 24;
    }

    // ------------------------------------------------------------------ the double slash

    public static boolean canSlash(Player player, CombatState state, long grace) {
        return WeaponRules.isEnabled()
                && !player.isSpectator()
                && holds(player)
                && !state.atomicSlashing
                && !inOwnZone(player)
                && !Stun.isStunned(player)
                && player.level().getGameTime() + grace >= state.atomicReadyAt;
    }

    /** The ATOMIC_SLASH action from the client. */
    public static void perform(ServerPlayer player, long grace) {
        CombatState state = player.getData(ModAttachments.COMBAT);
        if (!canSlash(player, state, grace)) {
            return;
        }
        ServerLevel level = player.level();
        ItemStack katana = player.getMainHandItem();
        ServerCombat.broadcastAnimation(player, WeaponAnimations.ATOMIC_SLASH);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.KATANA_SLASH.get(), SoundSource.PLAYERS, 1.0F, 0.8F);

        Vec3 origin = player.position();
        LivingEntity target = ServerCombat.findTarget(player, player.entityInteractionRange() + slashStep());
        boolean shielded = target != null && KatanaSlash.facesShield(target, player);
        Vec3 look = player.getViewVector(1.0F);
        Vec3 out = new Vec3(look.x, 0.0, look.z);
        if (!shielded) {
            KatanaSlash.stepToward(player, target, slashStep());
        }
        Vec3 walked = player.position().subtract(origin);
        if (walked.horizontalDistanceSqr() > 1.0E-4) {
            out = walked;
        }
        boolean landed = target != null && player.isWithinEntityInteractionRange(target, 0.5) && cut(player, target, katana, false);
        if (!landed) {
            startCooldown(player, state, katana);
            // no way back: once the cut is through, recover instead of holding its last pose
            ServerScheduler.schedule(MISS_RECOVER_DELAY, () -> {
                if (!player.isRemoved() && !player.getData(ModAttachments.COMBAT).atomicSlashing) {
                    ServerCombat.broadcastAnimation(player, WeaponAnimations.ATOMIC_MISS, true);
                }
            });
            return;
        }
        // the way back, a moment later
        state.atomicSlashing = true;
        player.getCooldowns().addCooldown(katana, returnDelay() + returnCooldown());
        Vec3 back = new Vec3(-out.x, 0.0, -out.z);
        double backLength = Math.max(walked.horizontalDistance(), 0.0);
        ServerScheduler.schedule(returnDelay(), () -> returnCut(player, target, back, backLength));
    }

    private static void returnCut(ServerPlayer player, LivingEntity target, Vec3 back, double length) {
        CombatState state = player.getData(ModAttachments.COMBAT);
        state.atomicSlashing = false;
        if (player.isRemoved() || !player.isAlive()) {
            return;
        }
        ItemStack katana = player.getMainHandItem();
        if (!isAtomicKatana(katana)) {
            startCooldown(player, state, katana);
            return;
        }
        ServerCombat.broadcastAnimation(player, WeaponAnimations.ATOMIC_RETURN, true);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.KATANA_SLASH.get(), SoundSource.PLAYERS, 1.0F, 1.1F);
        if (back.horizontalDistanceSqr() > 1.0E-6 && length > 0.0) {
            KatanaSlash.slide(player, back.normalize(), length); // as far as the way back goes
        }
        boolean landed = false;
        if (target.isAlive() && !target.isRemoved() && target.level() == player.level()) {
            target.invulnerableTime = 0; // only the first cut's immunity
            landed = cut(player, target, katana, true);
        }
        startCooldown(player, state, katana);
        if (landed && Combos.isPerkActive(player, ComboType.ATOMIC) && Combos.useCharge(player, ComboType.ATOMIC)) {
            openZone(player);
        }
    }

    private static void startCooldown(ServerPlayer player, CombatState state, ItemStack katana) {
        int cooldown = returnCooldown();
        state.atomicReadyAt = player.level().getGameTime() + cooldown;
        if (!katana.isEmpty()) {
            player.getCooldowns().addCooldown(katana, cooldown);
        }
    }

    /** One cut of the double slash, 100% of a full-strength hit. True when it did damage (a shield stops it). */
    private static boolean cut(ServerPlayer player, LivingEntity target, ItemStack katana, boolean back) {
        ServerLevel level = player.level();
        DamageSource source = player.damageSources().playerAttack(player);
        float damage = EnchantmentHelper.modifyDamage(level, katana, target, source, (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        boolean wasBlocking = target.isBlocking();
        float healthBefore = target.getHealth();
        boolean hurt = target.hurtServer(level, source, damage);
        if (wasBlocking && target.getHealth() >= healthBefore - 1.0E-4F) {
            level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.9F, 1.2F);
            return false;
        }
        if (!hurt) {
            return false;
        }
        EnchantmentHelper.doPostAttackEffects(level, target, source);
        player.setLastHurtMob(target);
        katana.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        // One line per cut: the second crosses the first.
        cutLine(level, target, back ? -0.55 : 0.55, 0);
        LegendaryEffects.scatter(level, ModParticles.ATOMIC_SPARK.get(), target, 9, 0.16);
        TrainingDummy.annotate(target, Component.translatable(back ? "betterpvp.atomic.return" : "betterpvp.atomic.slash")
                .withStyle(ChatFormatting.AQUA));
        return true;
    }

    // ------------------------------------------------------------------ the Átomo

    public static AtomicZone zone(Player player) {
        return player.hasData(ModAttachments.ATOMIC_ZONE) ? player.getData(ModAttachments.ATOMIC_ZONE) : AtomicZone.NONE;
    }

    /** Whether {@code player} owns a circle right now (it can't leave, cut, throw or use gadgets). */
    public static boolean inOwnZone(Player player) {
        return zone(player).isActive(player.level().getGameTime());
    }

    /** Opens the circle around {@code owner} (also used by the GameTests). */
    public static void openZone(ServerPlayer owner) {
        ServerLevel level = owner.level();
        long now = level.getGameTime();
        double radius = ServerConfig.SPEC.isLoaded() ? ServerConfig.ATOMIC_ZONE_RADIUS.get() : 5.0;
        int ticks = ServerConfig.SPEC.isLoaded() ? ServerConfig.ATOMIC_ZONE_TICKS.getAsInt() : 100;
        owner.setData(ModAttachments.ATOMIC_ZONE, new AtomicZone(owner.getX(), owner.getY(), owner.getZ(), radius, now, now + ticks));
        ZONE_HITS.put(owner.getUUID(), new HashMap<>());
        TRAPPED.put(owner.getUUID(), new java.util.HashSet<>());
        LAST_PUSH.remove(owner.getUUID());
        if (owner.isFallFlying()) {
            owner.stopFallFlying();
        }
        level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.2F, 0.7F);
        level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), ModSounds.IAI.get(), SoundSource.PLAYERS, 1.0F, 0.7F);
        ring(level, owner.getData(ModAttachments.ATOMIC_ZONE));
        LegendaryEffects.shockRing(level, owner.position(), radius, LegendaryEffects.ATOMIC, 0);
        TrainingDummy.annotate(owner, Component.translatable("betterpvp.atomic.zone").withStyle(ChatFormatting.AQUA));
    }

    public static void endZone(ServerPlayer owner) {
        AtomicZone zone = zone(owner);
        if (zone.end() == 0L) {
            return;
        }
        LegendaryEffects.shockRing(owner.level(), zone.center(), zone.radius(), LegendaryEffects.ATOMIC, 0);
        owner.setData(ModAttachments.ATOMIC_ZONE, AtomicZone.NONE);
        ZONE_HITS.remove(owner.getUUID());
        TRAPPED.remove(owner.getUUID());
        LAST_PUSH.remove(owner.getUUID());
        if (ZONE_HITS.isEmpty()) {
            LAST_PUSH.clear();
        }
        owner.level().playSound(null, owner.getX(), owner.getY(), owner.getZ(), ModSounds.KATANA_SHEATHE.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer owner)) {
            return;
        }
        AtomicZone zone = zone(owner);
        if (zone.end() == 0L) {
            return;
        }
        ServerLevel level = owner.level();
        long now = level.getGameTime();
        if (!zone.isActive(now) || !owner.isAlive() || owner.isSpectator()) {
            endZone(owner);
            return;
        }
        if (owner.isFallFlying()) {
            owner.stopFallFlying();
        }
        double distance = zone.distance(owner);
        if (distance > zone.radius() + EDGE_SLACK || Math.abs(owner.getY() - zone.y()) > zone.radius() + 4.0) {
            Long pushed = LAST_PUSH.get(owner.getUUID());
            if (pushed != null && now - pushed <= PUSH_MEMORY) {
                endZone(owner); // knocked out of it: the barrage ends
                return;
            }
            pullBack(owner, zone);
        }
        holdInside(owner, zone, now);
        if (now > zone.start() && (now - zone.start()) % CIRCLE_TICKS == 0 && zone.end() - now >= CIRCLE_TICKS) {
            ring(level, zone);
        }
        int windup = ServerConfig.SPEC.isLoaded() ? ServerConfig.ATOMIC_ZONE_WINDUP.getAsInt() : 10;
        int interval = Math.max(1, ServerConfig.SPEC.isLoaded() ? ServerConfig.ATOMIC_ZONE_HIT_INTERVAL.getAsInt() : 5);
        long since = now - zone.start() - windup;
        if (since >= 0 && since % interval == 0) {
            barrage(owner, zone);
        }
    }

    /** One round of cuts on everyone inside (each up to {@code zoneMaxHits}). */
    private static void barrage(ServerPlayer owner, AtomicZone zone) {
        ServerLevel level = owner.level();
        float damage = ServerConfig.SPEC.isLoaded() ? ServerConfig.ATOMIC_ZONE_HIT_DAMAGE.get().floatValue() : 2.0F;
        int maxHits = ServerConfig.SPEC.isLoaded() ? ServerConfig.ATOMIC_ZONE_MAX_HITS.getAsInt() : 12;
        Map<UUID, Integer> hits = ZONE_HITS.computeIfAbsent(owner.getUUID(), id -> new HashMap<>());
        DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ZONE_DAMAGE),
                null, owner, null);
        AABB box = new AABB(zone.center(), zone.center()).inflate(zone.radius(), zone.radius() + 1.0, zone.radius());
        boolean any = false;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (target == owner || !target.isAlive() || target.isSpectator() || !zone.contains(target)) {
                continue;
            }
            int taken = hits.getOrDefault(target.getUUID(), 0);
            if (taken >= maxHits) {
                continue;
            }
            target.invulnerableTime = 0;
            if (target.hurtServer(level, source, damage)) {
                hits.put(target.getUUID(), taken + 1);
                any = true;
                // Cuts from everywhere: each round turns a bit more than a right angle, so no two lines overlap.
                cutLine(level, target, taken * 1.9, 0);
                cutLine(level, target, taken * 1.9 + 0.9, 2);
                LegendaryEffects.scatter(level, ModParticles.ATOMIC_SPARK.get(), target, 4, 0.14);
                TrainingDummy.annotate(target, Component.translatable("betterpvp.atomic.cut", taken + 1, maxHits)
                        .withStyle(ChatFormatting.AQUA));
            }
        }
        if (any) {
            level.playSound(null, zone.x(), zone.y(), zone.z(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.7F,
                    1.4F + level.getRandom().nextFloat() * 0.4F);
        }
    }

    /**
     * Everyone else: whoever is inside is held there. Walking, sprinting or jumping out puts it back
     * at the edge; a push (knockback, an explosion, a hit) that takes it out lets it go, and so does
     * dropping far below or rising far above the circle.
     */
    private static void holdInside(ServerPlayer owner, AtomicZone zone, long now) {
        java.util.Set<UUID> trapped = TRAPPED.computeIfAbsent(owner.getUUID(), id -> new java.util.HashSet<>());
        AABB box = new AABB(zone.center(), zone.center()).inflate(zone.radius() + 4.0, zone.radius() + 4.0, zone.radius() + 4.0);
        for (LivingEntity entity : owner.level().getEntitiesOfClass(LivingEntity.class, box)) {
            if (entity == owner || !entity.isAlive() || entity.isSpectator()) {
                continue;
            }
            if (zone.contains(entity)) {
                trapped.add(entity.getUUID());
                if (entity.isFallFlying() && entity instanceof Player player) {
                    player.stopFallFlying();
                }
                continue;
            }
            if (!trapped.contains(entity.getUUID()) || zone.distance(entity) <= zone.radius() + EDGE_SLACK) {
                continue;
            }
            Long pushed = LAST_PUSH.get(entity.getUUID());
            if ((pushed != null && now - pushed <= PUSH_MEMORY) || Math.abs(entity.getY() - zone.y()) > zone.radius() + 4.0) {
                trapped.remove(entity.getUUID()); // thrown out: free
                continue;
            }
            pullBack(entity, zone);
        }
    }

    /** Whether {@code entity} is held in somebody's circle right now (no pearl out of it). */
    public static boolean heldInZone(Entity entity) {
        for (java.util.Set<UUID> trapped : TRAPPED.values()) {
            if (trapped.contains(entity.getUUID())) {
                return true;
            }
        }
        return false;
    }

    /** Back inside, at the edge on its own side. */
    private static void pullBack(LivingEntity entity, AtomicZone zone) {
        Vec3 out = new Vec3(entity.getX() - zone.x(), 0.0, entity.getZ() - zone.z());
        Vec3 edge = out.lengthSqr() < 1.0E-6 ? zone.center()
                : zone.center().add(out.normalize().scale(Math.max(0.0, zone.radius() - 0.3)));
        double y = Math.abs(entity.getY() - zone.y()) > zone.radius() + 4.0 ? zone.y() : entity.getY();
        entity.teleportTo(edge.x, y, edge.z);
        entity.setDeltaMovement(Vec3.ZERO);
        entity.hurtMarked = true;
    }

    /** Ticks between two pictures of the circle: half the particle's life, so they fade into each other. */
    private static final int CIRCLE_TICKS = 8;

    /** The circle on the ground, for everyone, with sparks coming off its edge. */
    private static void ring(ServerLevel level, AtomicZone zone) {
        LegendaryEffects.onGround(level, ModParticles.ATOMIC_CIRCLE.get(), zone.center(), zone.radius());
        LegendaryEffects.circle(level, ModParticles.ATOMIC_SPARK.get(), zone.center().add(0.0, 0.1, 0.0), zone.radius(), 14, 0.0, 0.07);
    }

    /** The line of a cut across {@code target}, at {@code angle} radians on the screen of whoever looks. */
    private static void cutLine(ServerLevel level, LivingEntity target, double angle, int delay) {
        level.sendParticles(ModParticles.ATOMIC_CUT.get(), target.getX(), target.getY(0.6), target.getZ(), 0, angle, delay, 0.0, 1.0);
    }

    // ------------------------------------------------------------------ pushes (a push out ends it)

    private static void pushed(LivingEntity entity) {
        if (!entity.level().isClientSide() && !ZONE_HITS.isEmpty()) { // only while some circle is open
            LAST_PUSH.put(entity.getUUID(), entity.level().getGameTime());
        }
    }

    @SubscribeEvent
    static void onKnockback(LivingKnockBackEvent event) {
        pushed(event.getEntity());
    }

    @SubscribeEvent
    static void onExplosionKnockback(ExplosionKnockbackEvent event) {
        if (event.getAffectedEntity() instanceof LivingEntity living) {
            pushed(living);
        }
    }

    /** A hit from someone else pushes even when it set the velocity itself (the staff's sweep); the barrage's cuts don't. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() != null && event.getSource().getEntity() != event.getEntity()
                && !event.getSource().is(ZONE_DAMAGE)) {
            pushed(event.getEntity());
        }
    }

    // ------------------------------------------------------------------ locked in

    /** No pearl out of it. */
    @SubscribeEvent
    static void onPearl(EntityTeleportEvent.EnderPearl event) {
        if (inOwnZone(event.getPlayer()) || heldInZone(event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    /** No throwing, no gadgets, no items at all while it lasts. */
    @SubscribeEvent
    static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (inOwnZone(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer owner) {
            endZone(owner);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer owner) {
            endZone(owner);
        }
    }

    @SubscribeEvent
    static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer owner) {
            endZone(owner);
        }
    }

    private AtomicKatana() {}
}
