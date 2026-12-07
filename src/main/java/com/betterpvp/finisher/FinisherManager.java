package com.betterpvp.finisher;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponRules;
import com.betterpvp.combat.EnchantmentEffects;
import com.betterpvp.combo.ComboEvents;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModEnchantments;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.network.FinisherPayload;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server side of the finishers (docs/DESIGN.md §7). With the weapon's combo perk active, hitting
 * a target under the health threshold starts the cutscene instead of the hit: the server places
 * the target (mobs) along the script, keeps both actors invulnerable, kills the target on the
 * end and ends the combo perk.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class FinisherManager {
    private static final Map<UUID, Finisher> ACTIVE = new HashMap<>();
    private static final double BROADCAST_RANGE_SQR = 128.0 * 128.0;
    /** How close to a shot TNT minecart the enemy must be for the CartPvP finisher. */
    private static final double CART_RADIUS = 5.0;

    private static final class Finisher {
        final ServerPlayer attacker;
        final LivingEntity target;
        final FinisherType type;
        /** The combo whose perk the kill ends: the type's, or the dupla's that borrowed it. */
        final ComboType combo;
        final FinisherTimeline timeline;
        final long start;
        final boolean targetHadNoAi;
        final boolean targetHadNoGravity;
        boolean killing;
        boolean killed;
        /** A thrown trident's item, given back to the attacker during the cutscene. */
        ItemStack returnItem = ItemStack.EMPTY;

        Finisher(ServerPlayer attacker, LivingEntity target, FinisherType type, FinisherTimeline timeline, long start) {
            this.attacker = attacker;
            this.target = target;
            this.type = type;
            this.combo = perkCombo(attacker, type);
            this.timeline = timeline;
            this.start = start;
            this.targetHadNoAi = target instanceof Mob mob && mob.isNoAi();
            this.targetHadNoGravity = target.isNoGravity();
        }
    }

    public static boolean isEnabled() {
        return ServerConfig.SPEC.isLoaded() && ServerConfig.FINISHERS_ENABLED.getAsBoolean();
    }

    /**
     * Which finisher {@code attacker} can do on {@code target} right now, or null: the weapon's
     * combo perk must be active and the target under the health threshold.
     */
    public static FinisherType availableFinisher(Player attacker, LivingEntity target) {
        // Special weapons (v0.4.0) never have a finisher.
        if (!finishable(attacker, target) || WeaponRules.isSpecialWeapon(attacker.getMainHandItem())) {
            return null;
        }
        if (attacker.getMainHandItem().is(Items.BOW)) {
            return bowFinisher(attacker);
        }
        if (attacker.getMainHandItem().is(Items.TRIDENT)) {
            return Combos.isPerkActive(attacker, ComboType.TRIDENT) ? FinisherType.TRIDENT : null;
        }
        if (WeaponRules.isSpear(attacker.getMainHandItem())) {
            return Combos.isPerkActive(attacker, ComboType.SPEAR_PIERCE) || Combos.isPerkActive(attacker, ComboType.SPEAR_LUNGE)
                    ? FinisherType.SPEAR : null;
        }
        if (attacker.getMainHandItem().is(Items.CROSSBOW)) {
            return Combos.isPerkActive(attacker, ComboType.CROSSBOW) && !hasGrapple(attacker.level(), attacker.getMainHandItem())
                    ? FinisherType.CROSSBOW : null;
        }
        if (WeaponRules.isDualWielding(attacker)) {
            return Combos.isPerkActive(attacker, ComboType.DUAL) ? FinisherType.DUAL : null;
        }
        // Duplas: their own finishers.
        if (WeaponRules.isGuardian(attacker)) {
            return Combos.isPerkActive(attacker, ComboType.GUARDIAN) ? FinisherType.GUARDIAN : null;
        }
        if (WeaponRules.isBulwark(attacker)) {
            return Combos.isPerkActive(attacker, ComboType.BULWARK) ? FinisherType.BULWARK : null;
        }
        // Main-gauche and Gêmeas play the finisher of the main-hand weapon.
        if (WeaponRules.isMainGauche(attacker)) {
            return Combos.isPerkActive(attacker, ComboType.MAIN_GAUCHE) ? FinisherType.SWORD : null;
        }
        if (WeaponRules.isTwins(attacker)) {
            return Combos.isPerkActive(attacker, ComboType.TWINS) ? FinisherType.DAGGER : null;
        }
        if (WeaponRules.isBrawler(attacker)) {
            return Combos.isPerkActive(attacker, ComboType.BRAWLER) ? FinisherType.GLOVE : null;
        }
        if (com.betterpvp.combat.Gladiator.isGladiator(attacker)) {
            return Combos.isPerkActive(attacker, ComboType.GLADIATOR) ? FinisherType.SWORD : null; // the sword's finisher
        }
        if (WeaponRules.isKatana(attacker.getMainHandItem())) {
            return Combos.isPerkActive(attacker, ComboType.KATANA) ? FinisherType.KATANA : null;
        }
        if (WeaponRules.isStaff(attacker.getMainHandItem())) {
            return Combos.isPerkActive(attacker, ComboType.STAFF) ? FinisherType.STAFF : null;
        }
        if (WeaponRules.isSword(attacker.getMainHandItem())) {
            return Combos.isPerkActive(attacker, ComboType.SWORD) ? FinisherType.SWORD : null;
        }
        if (WeaponRules.isAxe(attacker.getMainHandItem())) {
            return Combos.isPerkActive(attacker, ComboType.AXE) ? FinisherType.AXE : null;
        }
        if (WeaponRules.isMace(attacker.getMainHandItem())) {
            return Combos.isPerkActive(attacker, ComboType.MACE) ? FinisherType.MACE : null;
        }
        if (WeaponRules.isDagger(attacker.getMainHandItem())) {
            return Combos.isPerkActive(attacker, ComboType.DAGGER) ? FinisherType.DAGGER : null;
        }
        if (WeaponRules.isScythe(attacker.getMainHandItem())) {
            return Combos.isPerkActive(attacker, ComboType.SCYTHE) ? FinisherType.SCYTHE : null;
        }
        if (WeaponRules.isGlove(attacker.getMainHandItem())) {
            return Combos.isPerkActive(attacker, ComboType.GLOVE) ? FinisherType.GLOVE : null;
        }
        return null;
    }

    /** Main-gauche and Gladiador borrow the sword's finishers and Gêmeas the dagger's; the rest use their own combo. */
    private static ComboType perkCombo(Player attacker, FinisherType type) {
        if ((type == FinisherType.SWORD || type == FinisherType.SWORD_STAB) && WeaponRules.isMainGauche(attacker)) {
            return ComboType.MAIN_GAUCHE;
        }
        if ((type == FinisherType.SWORD || type == FinisherType.SWORD_STAB) && com.betterpvp.combat.Gladiator.isGladiator(attacker)) {
            return ComboType.GLADIATOR;
        }
        if (type == FinisherType.DAGGER && WeaponRules.isTwins(attacker)) {
            return ComboType.TWINS;
        }
        if (type == FinisherType.GLOVE && WeaponRules.isBrawler(attacker)) {
            return ComboType.BRAWLER;
        }
        return type.combo;
    }

    /** Target low enough and not excluded (bosses, creative/spectator players, saved by a totem a moment ago). */
    private static boolean finishable(Player attacker, LivingEntity target) {
        return isEnabled() && target != attacker && target.isAlive() && !target.is(Tags.EntityTypes.BOSSES)
                && !(target instanceof Player p && (p.isCreative() || p.isSpectator()))
                && !isTotemImmune(target)
                && target.getHealth() <= target.getMaxHealth() * ServerConfig.FINISHER_HEALTH_THRESHOLD.get();
    }

    /** Bow finishers: the CartPvP perk takes precedence over the bow perk. */
    private static FinisherType bowFinisher(Player attacker) {
        if (Combos.isPerkActive(attacker, ComboType.CART)) {
            return FinisherType.CART;
        }
        return Combos.isPerkActive(attacker, ComboType.BOW) ? FinisherType.BOW : null;
    }

    public static boolean canFinish(Player attacker, LivingEntity target) {
        return availableFinisher(attacker, target) != null;
    }

    /** Whether {@code entity} is an actor of a finisher cutscene right now. */
    public static boolean isInFinisher(Entity entity) {
        return involved(entity);
    }

    private static boolean involved(Entity entity) {
        for (Finisher f : ACTIVE.values()) {
            if (f.attacker == entity || f.target == entity) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ trigger

    /** The next normal hit on a finishable target starts the finisher instead. */
    @SubscribeEvent
    static void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer attacker) || !(event.getTarget() instanceof LivingEntity target)) {
            return;
        }
        if (involved(attacker) || involved(target)) {
            event.setCanceled(true); // no hitting during a cutscene
            return;
        }
        FinisherType type = availableFinisher(attacker, target);
        if (type == null || type.ranged) {
            return;
        }
        event.setCanceled(true);
        start(attacker, target, type, null);
    }

    /** Bow finishers start when a bow arrow hits a finishable target (the arrow is used up). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onArrowImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof AbstractArrow arrow)
                || arrow.level().isClientSide() || !(arrow.getOwner() instanceof ServerPlayer attacker)
                || !(event.getRayTraceResult() instanceof EntityHitResult hit)) {
            return;
        }
        if (hit.getEntity() instanceof MinecartTNT cart) {
            onArrowHitsCart(event, arrow, attacker, cart);
            return;
        }
        if (arrow instanceof com.betterpvp.combat.BloodThrownTrident) {
            return; // the Tridente de Sangue has no finisher
        }
        if (arrow instanceof ThrownTrident trident) {
            onTridentHit(event, trident, attacker, hit);
            return;
        }
        if (ComboEvents.arrowCombo(arrow) == ComboType.CROSSBOW) {
            onBoltHit(event, arrow, attacker, hit);
            return;
        }
        if (!(hit.getEntity() instanceof LivingEntity target)) {
            return;
        }
        if (involved(attacker) || involved(target) || ComboEvents.arrowCombo(arrow) != ComboType.BOW
                || !finishable(attacker, target) || attacker.level() != target.level()) {
            return;
        }
        FinisherType type = bowFinisher(attacker);
        if (type == null) {
            return;
        }
        event.setCanceled(true);
        arrow.discard();
        start(attacker, target, type, null);
    }

    /**
     * CartPvP: with the perk active, shooting a TNT minecart that has a finishable enemy within
     * {@link #CART_RADIUS} blocks starts the cart finisher with that cart (the real cart is
     * replaced by the cutscene's, so it never explodes for real).
     */
    private static void onArrowHitsCart(ProjectileImpactEvent event, AbstractArrow arrow, ServerPlayer attacker, MinecartTNT cart) {
        if (involved(attacker) || ComboEvents.arrowCombo(arrow) != ComboType.BOW
                || !Combos.isPerkActive(attacker, ComboType.CART) || cart.level() != attacker.level()) {
            return;
        }
        LivingEntity target = null;
        double best = CART_RADIUS * CART_RADIUS;
        for (LivingEntity candidate : cart.level().getEntitiesOfClass(LivingEntity.class, cart.getBoundingBox().inflate(CART_RADIUS))) {
            double d = candidate.distanceToSqr(cart);
            if (d <= best && !involved(candidate) && finishable(attacker, candidate)) {
                best = d;
                target = candidate;
            }
        }
        if (target == null) {
            return;
        }
        event.setCanceled(true);
        arrow.discard();
        Vec3 origin = cart.position();
        cart.discard();
        start(attacker, target, FinisherType.CART, origin);
    }

    /**
     * Trident: with the trident perk active, a thrown trident hitting a finishable target starts
     * the finisher. The trident entity goes away (the cutscene shows its own) and its item comes
     * back to the player's hand when the cutscene's trident does.
     */
    private static void onTridentHit(ProjectileImpactEvent event, ThrownTrident trident, ServerPlayer attacker, EntityHitResult hit) {
        if (!(hit.getEntity() instanceof LivingEntity target) || involved(attacker) || involved(target)
                || !finishable(attacker, target) || attacker.level() != target.level()
                || !Combos.isPerkActive(attacker, ComboType.TRIDENT)) {
            return;
        }
        event.setCanceled(true);
        ItemStack item = trident.pickup == AbstractArrow.Pickup.ALLOWED ? trident.getPickupItemStackOrigin().copy() : ItemStack.EMPTY;
        trident.discard();
        Finisher finisher = start(attacker, target, FinisherType.TRIDENT, null);
        if (finisher == null) {
            attacker.getInventory().placeItemBackInInventory(item); // the totem saved the target: the trident comes back
            return;
        }
        finisher.returnItem = item;
    }

    /**
     * Crossbow: one of the perk's homing bolts (the perk may have just run out with it) hitting a
     * finishable target. Not for a crossbow with Grappling Hook, nor its grapple bolts.
     */
    private static void onBoltHit(ProjectileImpactEvent event, AbstractArrow bolt, ServerPlayer attacker, EntityHitResult hit) {
        int flags = bolt.hasData(ModAttachments.ARROW_FLAGS) ? bolt.getData(ModAttachments.ARROW_FLAGS) : 0;
        if (!(hit.getEntity() instanceof LivingEntity target) || involved(attacker) || involved(target)
                || (flags & ComboEvents.FLAG_HOMING) == 0 || (flags & EnchantmentEffects.FLAG_GRAPPLE) != 0
                || bolt.getWeaponItem() == null || hasGrapple(bolt.level(), bolt.getWeaponItem())
                || !finishable(attacker, target) || attacker.level() != target.level()) {
            return;
        }
        event.setCanceled(true);
        bolt.discard();
        start(attacker, target, FinisherType.CROSSBOW, null);
    }

    private static boolean hasGrapple(net.minecraft.world.level.Level level, ItemStack crossbow) {
        return ModEnchantments.level(level, ModEnchantments.GRAPPLING_HOOK, crossbow) > 0;
    }

    /**
     * The sword stab (a mod action, not a vanilla attack) on a finishable target starts the
     * stab variant of the sword finisher instead of hitting. Returns whether it did.
     */
    public static boolean tryStabFinisher(ServerPlayer attacker, LivingEntity target) {
        if (involved(attacker) || involved(target) || attacker.level() != target.level()) {
            return false;
        }
        FinisherType available = availableFinisher(attacker, target);
        if (available == FinisherType.GUARDIAN) {
            start(attacker, target, FinisherType.GUARDIAN, null); // with the shield, the stab plays Guardião's too
            return true;
        }
        if (available != FinisherType.SWORD) {
            return false;
        }
        start(attacker, target, FinisherType.SWORD_STAB, null);
        return true;
    }

    /** The mace chain hitting a finishable target starts the chain variant of the mace finisher. */
    /** The glove's Soco Pesado (a mod action) on a finishable target starts the glove finisher. */
    public static boolean tryGloveFinisher(ServerPlayer attacker, LivingEntity target) {
        if (involved(attacker) || involved(target) || attacker.level() != target.level()
                || availableFinisher(attacker, target) != FinisherType.GLOVE) {
            return false;
        }
        start(attacker, target, FinisherType.GLOVE, null);
        return true;
    }

    /** The scythe's uppercut (a mod action) on a finishable target starts the scythe finisher. */
    public static boolean tryScytheFinisher(ServerPlayer attacker, LivingEntity target) {
        if (involved(attacker) || involved(target) || attacker.level() != target.level()
                || availableFinisher(attacker, target) != FinisherType.SCYTHE) {
            return false;
        }
        start(attacker, target, FinisherType.SCYTHE, null);
        return true;
    }

    /** The katana's Corte (a mod action) on a finishable target starts the katana finisher. */
    public static boolean tryKatanaFinisher(ServerPlayer attacker, LivingEntity target) {
        return tryActionFinisher(attacker, target, FinisherType.KATANA);
    }

    /** The staff's Varredura (a mod action) on a finishable target starts the staff finisher. */
    public static boolean tryStaffFinisher(ServerPlayer attacker, LivingEntity target) {
        return tryActionFinisher(attacker, target, FinisherType.STAFF);
    }

    private static boolean tryActionFinisher(ServerPlayer attacker, LivingEntity target, FinisherType type) {
        if (involved(attacker) || involved(target) || attacker.level() != target.level()
                || availableFinisher(attacker, target) != type) {
            return false;
        }
        start(attacker, target, type, null);
        return true;
    }

    public static boolean tryMaceChainFinisher(ServerPlayer attacker, LivingEntity target) {
        if (involved(attacker) || involved(target) || attacker.level() != target.level()
                || availableFinisher(attacker, target) != FinisherType.MACE) {
            return false;
        }
        start(attacker, target, FinisherType.MACE_CHAIN, null);
        return true;
    }

    /** Starts a finisher right away, skipping the combo/health checks (debug preview command). */
    public static boolean preview(ServerPlayer attacker, LivingEntity target, FinisherType type, Vec3 propOrigin) {
        if (!isEnabled() || involved(attacker) || involved(target)) {
            return false;
        }
        begin(attacker, target, type, propOrigin); // the command shows the scene even if the target has a totem
        return true;
    }

    /** Back in the main hand if it's free, else anywhere in the inventory, else at their feet. */
    private static void giveBack(Finisher f) {
        ItemStack item = f.returnItem;
        f.returnItem = ItemStack.EMPTY;
        if (item.isEmpty() || f.attacker.hasDisconnected()) {
            return;
        }
        if (f.attacker.getMainHandItem().isEmpty()) {
            f.attacker.setItemInHand(InteractionHand.MAIN_HAND, item);
        } else if (!f.attacker.getInventory().add(item)) {
            f.attacker.drop(item, false);
        }
    }

    /**
     * Starts the finisher, unless the target holds a totem: then the totem is used up instead
     * (returns null; the hit that triggered it is still cancelled).
     */
    private static Finisher start(ServerPlayer attacker, LivingEntity target, FinisherType type, Vec3 propOrigin) {
        if (totemSaves(target)) {
            return null;
        }
        return begin(attacker, target, type, propOrigin);
    }

    /** Still protected from finishers by a totem it used. */
    public static boolean isTotemImmune(LivingEntity target) {
        return target.level().getGameTime() < target.getData(ModAttachments.FINISHER_IMMUNE_UNTIL);
    }

    /**
     * A totem in either hand cancels the finisher: it's used up like on a lethal hit (the totem's
     * effects and animation, health left as it is) and the target can't be finished for
     * {@code finisher.totemImmunityTicks}. Damage still hurts it normally.
     */
    private static boolean totemSaves(LivingEntity target) {
        for (net.minecraft.world.InteractionHand hand : net.minecraft.world.InteractionHand.values()) {
            ItemStack stack = target.getItemInHand(hand);
            net.minecraft.world.item.component.DeathProtection protection = stack.get(net.minecraft.core.component.DataComponents.DEATH_PROTECTION);
            if (protection == null) {
                continue;
            }
            ItemStack used = stack.copy();
            stack.shrink(1);
            if (target instanceof ServerPlayer player) {
                player.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(used.getItem()));
                net.minecraft.advancements.triggers.CriteriaTriggers.USED_TOTEM.trigger(player, used);
            }
            protection.applyEffects(used, target);
            target.level().broadcastEntityEvent(target, (byte) 35); // the totem animation and sound
            target.setData(ModAttachments.FINISHER_IMMUNE_UNTIL,
                    target.level().getGameTime() + ServerConfig.FINISHER_TOTEM_IMMUNITY.getAsInt());
            if (target instanceof com.betterpvp.dummy.TrainingDummy dummy) {
                dummy.showLine(net.minecraft.network.chat.Component.translatable("betterpvp.finisher.totem")
                        .withStyle(net.minecraft.ChatFormatting.YELLOW, net.minecraft.ChatFormatting.BOLD));
            }
            return true;
        }
        return false;
    }

    private static Finisher begin(ServerPlayer attacker, LivingEntity target, FinisherType type, Vec3 propOrigin) {
        ServerLevel level = attacker.level();
        Vec3 toTarget = target.position().subtract(attacker.position());
        Vec3 flat = new Vec3(toTarget.x, 0.0, toTarget.z);
        float yaw = flat.lengthSqr() < 1.0E-4 ? attacker.getYRot() : FinisherTimeline.yawOf(flat);
        Vec3 anchor = attacker.position();
        long now = level.getGameTime();

        Vec3 targetPos = target.position();
        Finisher finisher = new Finisher(attacker, target, type, FinisherTimeline.create(type, anchor, yaw, targetPos, propOrigin), now);
        ACTIVE.put(attacker.getUUID(), finisher);
        if (target instanceof Mob mob) {
            mob.setNoAi(true);
        }
        target.setNoGravity(true);
        place(finisher, 0.0F);
        broadcast(finisher, new FinisherPayload(true, type.ordinal(), attacker.getId(), target.getId(), anchor, yaw, now, targetPos, propOrigin));
        return finisher;
    }

    /**
     * To both actors and everyone near either of them (ranged finishers can be far apart, so
     * "tracking the attacker" isn't enough). Each player gets it once.
     */
    private static void broadcast(Finisher f, FinisherPayload payload) {
        if (!(f.attacker.level() instanceof ServerLevel level)) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (player.hasDisconnected() || !player.connection.hasChannel(payload)) {
                continue; // without the mod's channel (e.g. a client without the mod) it can't be shown
            }
            if (player == f.attacker || player == f.target || player.distanceToSqr(f.attacker) < BROADCAST_RANGE_SQR
                    || player.distanceToSqr(f.target) < BROADCAST_RANGE_SQR) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        }
    }

    // ------------------------------------------------------------------ tick

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (ACTIVE.isEmpty()) {
            return;
        }
        List<Finisher> done = new ArrayList<>();
        for (Finisher f : ACTIVE.values()) {
            long t = f.attacker.level().getGameTime() - f.start;
            boolean broken = !f.attacker.isAlive() || f.attacker.hasDisconnected() || f.attacker.level() != f.target.level()
                    || f.target.isRemoved() && !f.killed;
            if (broken || t >= f.timeline.end()) {
                done.add(f);
                continue;
            }
            if (!f.killed) {
                place(f, t);
            }
            if (t >= f.timeline.kill() && !f.killed) {
                kill(f);
            }
            if (!f.returnItem.isEmpty() && t >= f.timeline.itemReturnTick()) {
                giveBack(f);
            }
        }
        done.forEach(FinisherManager::finish);
    }

    /** Server-side placement of the target (mobs; player targets place themselves on their client). */
    private static void place(Finisher f, float t) {
        if (f.target instanceof ServerPlayer) {
            return;
        }
        FinisherTimeline.Pose pose = f.timeline.target(t);
        f.target.setPos(pose.pos());
        f.target.setDeltaMovement(Vec3.ZERO);
        f.target.setYRot(pose.yaw());
        f.target.setYBodyRot(pose.yaw());
        f.target.setYHeadRot(pose.headYaw());
        f.target.setXRot(pose.pitch());
    }

    private static void kill(Finisher f) {
        f.killed = true;
        LivingEntity target = f.target;
        if (!target.isAlive() || !(target.level() instanceof ServerLevel level)) {
            return;
        }
        if (target instanceof Mob mob) {
            mob.setNoAi(f.targetHadNoAi);
        }
        target.setNoGravity(f.targetHadNoGravity);
        target.invulnerableTime = 0;
        f.killing = true;
        try {
            // Huge damage so armor can't save it; a Totem of Undying still can.
            target.hurtServer(level, f.attacker.damageSources().playerAttack(f.attacker), 1000.0F);
        } finally {
            f.killing = false;
        }
        Vec3 launch = f.timeline.deathLaunch();
        if (launch != null) {
            target.setDeltaMovement(launch);
            target.hurtMarked = true;
        }
        Combos.endPerkNow(f.attacker, f.combo);
        if (f.type == FinisherType.SPEAR) {
            Combos.endPerkNow(f.attacker, ComboType.SPEAR_LUNGE); // either spear perk can start it
        }
    }

    private static void finish(Finisher f) {
        ACTIVE.remove(f.attacker.getUUID());
        giveBack(f); // if the cutscene was cut short
        f.attacker.resetFallDistance(); // the cutscene may have moved them through the air
        if (!f.killed && f.target.isAlive()) {
            if (f.target instanceof Mob mob) {
                mob.setNoAi(f.targetHadNoAi);
            }
            f.target.setNoGravity(f.targetHadNoGravity);
        }
        broadcast(f, FinisherPayload.end(f.attacker.getId(), f.target.getId()));
    }

    /**
     * Spear: jabs and charges don't go through AttackEntityEvent (they are "stab" attacks), so
     * the spear finisher starts from the incoming damage instead, which it cancels.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onSpearHit(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide() || !(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || event.getSource().getDirectEntity() != attacker || !WeaponRules.isSpear(attacker.getMainHandItem())
                || involved(attacker) || involved(target) || availableFinisher(attacker, target) != FinisherType.SPEAR) {
            return;
        }
        event.setCanceled(true);
        start(attacker, target, FinisherType.SPEAR, null);
    }

    // ------------------------------------------------------------------ invulnerability

    /** Nobody can hurt the two actors during the cutscene (except the finishing blow itself). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide() || ACTIVE.isEmpty()) {
            return;
        }
        for (Finisher f : ACTIVE.values()) {
            if ((f.attacker == entity || f.target == entity) && !(f.killing && f.target == entity)) {
                event.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
    }

    private FinisherManager() {}
}
