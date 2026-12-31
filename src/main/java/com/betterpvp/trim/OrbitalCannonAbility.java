package com.betterpvp.trim;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.ServerCombat;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.item.OrbitalRodItem;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModItems;
import com.betterpvp.registry.ModParticles;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Canhão Orbital (v1.3.2; Torre, Moldador, Elevador e Sentinela, all amethyst). It gives the player a
 * rod (v1.4.0, {@link OrbitalRodItem}): the hook is cast up to {@code range} blocks away, and reeling it
 * in calls the strike down on the ground under it. A red mark and a beam from the sky warn whoever is
 * there; after a moment TNT falls in rings (64 by default, out to 12 blocks), credited to the player.
 * The rod is the ability's: it goes away once used, when its time is up or with the armor, and a rod
 * that wasn't reeled in costs no recharge. Whether the explosions break blocks is up to the config.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class OrbitalCannonAbility implements TrimAbility {
    public static final String NAME = "orbital_cannon";
    public static final String ID = BetterPvP.MODID + ":" + NAME;
    /** The tag on its TNT, so the explosion knows whether to keep the blocks. */
    public static final String TNT_TAG = "betterpvp.orbital_tnt";
    private static final int COLOR = 0xFF2E3C;
    private static final double DROP_HEIGHT = 24.0;
    /** How long the rod stays in the hand once reeled in: the gesture. */
    private static final int REEL_TICKS = 9;
    /** Player → where its strike falls: there once the rod was reeled in, until the ability ends. */
    private static final Map<UUID, Vec3> TARGETS = new HashMap<>();
    /** Player → what the rod took the place of. */
    private static final Map<UUID, Moved> MOVED = new HashMap<>();

    /** What was in the player's hand: {@code stack}, moved from the slot {@code hand} to the slot {@code to}. */
    private record Moved(int hand, int to, ItemStack stack) {}

    @Override
    public int tier() {
        return 5;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.TARGET;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.ORBITAL_CANNON;
    }

    /** How long the rod can wait; reeling it in starts the strike's own time ({@link #strikeTicks}). */
    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.ORBITAL_CANNON_ROD_TICKS.getAsInt() : 400;
    }

    /** The warning, then the TNT falling and going off. */
    private static int strikeTicks() {
        int ringDelay = ServerConfig.SPEC.isLoaded() ? ServerConfig.ORBITAL_CANNON_RING_DELAY.getAsInt() : 3;
        return delay() + 50 + rings().size() * ringDelay;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_CALL;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        TARGETS.remove(player.getUUID());
        if (!giveRod(player)) {
            player.sendOverlayMessage(Component.translatable("betterpvp.trim.orbital_cannon.no_room").withStyle(ChatFormatting.GRAY));
            return false;
        }
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 0.6F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 0.7F);
        TrimVisuals.beam(level, player.position().add(0.0, 2.2, 0.0), DROP_HEIGHT, COLOR, 0.16, 12);
        player.sendOverlayMessage(Component.translatable("betterpvp.trim.orbital_cannon.rod").withStyle(ChatFormatting.LIGHT_PURPLE));
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        ServerLevel level = player.level();
        Vec3 target = TARGETS.get(player.getUUID());
        if (target == null) {
            if (!hasRod(player)) {
                state.finished = true; // thrown away or put away somewhere: it gave up
            } else if (player.fishing instanceof OrbitalHook hook && age % 4 == 0) {
                Vec3 under = under(hook);
                TrimVisuals.mark(level, ModParticles.TRIM_TARGET.get(), under, 1.3, COLOR);
                TrimVisuals.ray(level, hook.position().add(0.0, 0.2, 0.0), under, COLOR, 0.05, 5);
            }
            return;
        }
        if (age >= REEL_TICKS && hasRod(player)) {
            takeRod(player);
        }
        int delay = delay();
        if (age < delay) {
            if (age % 8 == 0) {
                warn(level, target);
            }
            if (age % 5 == 0) { // quicker and quicker rings closing in
                TrimVisuals.gather(level, target.add(0.0, 0.3, 0.0), radius() * (1.0 - 0.8 * age / delay), 10, COLOR, 0.11);
            }
            if (age % 10 == 0) {
                level.playSound(null, target.x, target.y, target.z, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 2.0F,
                        0.5F + 1.4F * age / delay);
            }
        } else if (age == delay && delay > 0) {
            fire(player, target);
        }
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        if (TARGETS.remove(player.getUUID()) == null) {
            state.refund = true; // the rod was never reeled in: nothing spent
        }
        takeRod(player);
    }

    // ------------------------------------------------------------------ the rod

    /** Whether {@code player} runs the ability and hasn't called the strike yet: the rod is good for something. */
    public static boolean isWaiting(ServerPlayer player) {
        return ServerTrims.isActive(player, ID) && !TARGETS.containsKey(player.getUUID());
    }

    /** Whether the rod still belongs in {@code player}'s inventory: waiting, or being yanked back right now. */
    public static boolean keepsRod(ServerPlayer player) {
        return isWaiting(player) || ServerTrims.isActive(player, ID)
                && player.level().getGameTime() - ServerTrims.state(player).activeStart <= REEL_TICKS + 1;
    }

    /** The rod reeled in with the hook out: the strike falls under the hook. */
    public static void reel(ServerPlayer player) {
        FishingHook hook = player.fishing;
        if (hook == null || !isWaiting(player)) {
            return;
        }
        Vec3 target = under(hook);
        hook.discard();
        ServerLevel level = player.level();
        TrimState state = ServerTrims.state(player);
        TARGETS.put(player.getUUID(), target); // the rod stays in the hand while it is yanked back (REEL_TICKS)
        state.activeStart = level.getGameTime();
        state.activeEnd = state.activeStart + strikeTicks();
        player.syncData(ModAttachments.TRIMS);
        ServerCombat.broadcastAnimation(player, WeaponAnimations.ORBITAL_REEL, true);
        level.playSound(null, target.x, target.y, target.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.0F, 0.5F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1.0F, 0.6F);
        warn(level, target);
        LegendaryEffects.shockRing(level, target, radius(), COLOR, 0);
        if (delay() == 0) {
            fire(player, target);
        }
    }

    /** The ground (or the water) under {@code hook}: where the strike would fall now. */
    public static Vec3 under(Entity hook) {
        Vec3 from = hook.position().add(0.0, 0.3, 0.0);
        BlockHitResult hit = hook.level().clip(new ClipContext(from, from.add(0.0, -96.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, hook));
        return hit.getType() == HitResult.Type.MISS ? hook.position() : hit.getLocation();
    }

    /** Puts the rod in the player's hand; what was there goes to a free slot. False without one. */
    private static boolean giveRod(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        int hand = inventory.getSelectedSlot();
        ItemStack held = inventory.getItem(hand);
        MOVED.remove(player.getUUID());
        if (!held.isEmpty()) {
            int free = inventory.getFreeSlot();
            if (free < 0) {
                return false;
            }
            inventory.setItem(free, held);
            MOVED.put(player.getUUID(), new Moved(hand, free, held.copy()));
        }
        inventory.setItem(hand, new ItemStack(ModItems.ORBITAL_ROD.get()));
        player.inventoryMenu.broadcastChanges();
        return true;
    }

    public static boolean isRod(ItemStack stack) {
        return stack.is(ModItems.ORBITAL_ROD.get());
    }

    private static boolean hasRod(ServerPlayer player) {
        return player.getInventory().contains(OrbitalCannonAbility::isRod) || isRod(player.containerMenu.getCarried());
    }

    /** Takes the rod back, and puts what the player was holding in its hand again. */
    private static void takeRod(ServerPlayer player) {
        if (player.fishing instanceof OrbitalHook hook) {
            hook.discard();
        }
        Inventory inventory = player.getInventory();
        Moved moved = MOVED.remove(player.getUUID());
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (!isRod(inventory.getItem(slot))) {
                continue;
            }
            inventory.setItem(slot, ItemStack.EMPTY);
            if (moved != null && slot == moved.hand() && ItemStack.isSameItemSameComponents(inventory.getItem(moved.to()), moved.stack())) {
                inventory.setItem(slot, inventory.getItem(moved.to()));
                inventory.setItem(moved.to(), ItemStack.EMPTY);
            }
        }
        if (isRod(player.containerMenu.getCarried())) {
            player.containerMenu.setCarried(ItemStack.EMPTY);
        }
        player.inventoryMenu.broadcastChanges();
    }

    /** Thrown away, it's gone (and the ability with it: the next tick finds no rod). */
    @SubscribeEvent
    static void onToss(ItemTossEvent event) {
        if (isRod(event.getEntity().getItem())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        event.getDrops().removeIf(item -> isRod(item.getItem()));
    }

    // ------------------------------------------------------------------ the strike

    /** How far the hook can be cast. */
    public static double range() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.ORBITAL_CANNON_RANGE.get() : 40.0;
    }

    private static double radius() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.ORBITAL_CANNON_RADIUS.get() : 12.0;
    }

    /**
     * Drops the TNT in rings around {@code target}, like the orbital strike cannons: one on the mark,
     * then rings every {@code ringSpacing} blocks out to {@code radius}, with a TNT every
     * {@code ringSpacing} blocks along each. They all fall together, and each ring goes off
     * {@code ringDelayTicks} after the one inside it, so the blast spreads out from the middle.
     */
    public static List<PrimedTnt> fire(ServerPlayer player, Vec3 target) {
        ServerLevel level = player.level();
        double top = Math.min(target.y + DROP_HEIGHT, level.getMaxY() - 1.0);
        List<PrimedTnt> dropped = new ArrayList<>();
        List<double[]> rings = rings();
        int ringDelay = ServerConfig.SPEC.isLoaded() ? ServerConfig.ORBITAL_CANNON_RING_DELAY.getAsInt() : 3;
        for (int ring = 0; ring < rings.size(); ring++) {
            double radius = rings.get(ring)[0];
            int count = (int) rings.get(ring)[1];
            double offset = ring % 2 == 0 ? 0.0 : Math.PI / count; // every other ring turned half a step
            for (int i = 0; i < count; i++) {
                double angle = offset + Math.PI * 2.0 * i / count;
                PrimedTnt tnt = new PrimedTnt(level, target.x + Math.cos(angle) * radius, top, target.z + Math.sin(angle) * radius, player);
                tnt.setDeltaMovement(0.0, -1.6, 0.0); // straight down, no random push
                tnt.setFuse(22 + ring * ringDelay); // it lands, then the rings go off from the middle out
                tnt.addTag(TNT_TAG);
                level.addFreshEntity(tnt);
                dropped.add(tnt);
            }
        }
        TrimVisuals.beam(level, target, DROP_HEIGHT, 0xFFD9C0, 0.8, 14);
        LegendaryEffects.shockRing(level, target, radius() * 0.6, COLOR, 0);
        level.playSound(null, target.x, target.y, target.z, SoundEvents.TNT_PRIMED, SoundSource.PLAYERS, 4.0F, 0.6F);
        level.playSound(null, target.x, top, target.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 6.0F, 0.5F);
        return dropped;
    }

    /** {radius, TNT} of each ring, from the middle (one TNT) out. */
    public static List<double[]> rings() {
        double radius = radius();
        double spacing = ServerConfig.SPEC.isLoaded() ? ServerConfig.ORBITAL_CANNON_RING_SPACING.get() : 3.0;
        int count = Math.max(1, (int) Math.round(radius / spacing));
        List<double[]> rings = new ArrayList<>();
        rings.add(new double[] {0.0, 1});
        for (int k = 1; k <= count; k++) {
            double r = radius * k / count;
            rings.add(new double[] {r, Math.max(6, Math.round(Math.PI * 2.0 * r / spacing))});
        }
        return rings;
    }

    /** The mark on the ground, the edge of the strike and the beam down from the sky (it lasts 8 ticks or a bit more). */
    private static void warn(ServerLevel level, Vec3 target) {
        double radius = radius();
        TrimVisuals.mark(level, ModParticles.TRIM_TARGET.get(), target, Math.min(4.5, radius * 0.5), COLOR);
        TrimVisuals.perimeter(level, target, radius, COLOR);
        TrimVisuals.beam(level, target, DROP_HEIGHT, COLOR, 0.35, 12);
    }

    public static boolean isOrbitalTnt(Entity entity) {
        return entity instanceof PrimedTnt && entity.entityTags().contains(TNT_TAG);
    }

    /** Its explosions keep the blocks if the config says so. */
    @SubscribeEvent
    static void onDetonate(ExplosionEvent.Detonate event) {
        if (isOrbitalTnt(event.getExplosion().getDirectSourceEntity()) && !breaksBlocks()) {
            event.getAffectedBlocks().clear();
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        TARGETS.clear();
        MOVED.clear();
    }

    public static boolean breaksBlocks() {
        return !ServerConfig.SPEC.isLoaded() || ServerConfig.ORBITAL_CANNON_BREAK_BLOCKS.getAsBoolean();
    }

    private static int delay() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.ORBITAL_CANNON_DELAY.getAsInt() : 40;
    }
}
