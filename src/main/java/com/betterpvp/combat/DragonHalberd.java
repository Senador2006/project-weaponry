package com.betterpvp.combat;

import com.betterpvp.BetterPvP;
import com.betterpvp.combo.ComboType;
import com.betterpvp.combo.Combos;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.finisher.FinisherManager;
import com.betterpvp.item.DragonHalberdItem;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModParticles;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Alabarda do Dragão (v0.4.0), everything but the item ({@link DragonHalberdItem}):
 *
 * <ul>
 * <li><b>Carga do Dragão</b>: the spear's own charge (holding right click), when it's ready, turns
 * into a dash in dragon fire: {@code dragonHalberd.chargeSpeedBonus} more speed (and so a harder
 * charge hit), a longer and more frequent Dash and a faster, more frequent Slide
 * ({@link com.betterpvp.movement.MovementRules}); enemies that touch the holder or the burning trail
 * catch fire. It lasts while the right click is held, up to {@code dragonHalberd.chargeMaxTicks};
 * water puts it out. Then it recharges ({@code dragonHalberd.chargeCooldownTicks}).</li>
 * <li><b>Revoada</b> ({@link ComboType#DRAGON_HALBERD}, not interruptible): any hit with it that
 * lands (jabs and charge hits).</li>
 * <li><b>Asas do Dragão</b> (the perk, 40 s): elytra wings over the armor (the chestplate stays: the
 * wings come from NeoForge's gliding attribute, not from an item). The glide barely loses speed and
 * the Dash while gliding shoots the player forward (client side, {@code ClientMovement}). When the
 * wings vanish in mid-air, the player gets Slow Falling instead of a deadly fall.</li>
 * <li><b>The one with the egg</b>: the holder glows while it's in the main hand
 * ({@code dragonHalberd.glowing}); on the ground it never despawns and, if it falls into the void,
 * it comes back at the world spawn instead of being lost (the item doesn't burn nor blow up either).</li>
 * <li><b>No finisher</b>, like every special weapon.</li>
 * </ul>
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class DragonHalberd {
    public static final Identifier CHARGE_SPEED_ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "dragon_charge_speed");
    /** The Asas do Dragão: a modifier on NeoForge's gliding attribute (an elytra without the item). */
    public static final Identifier WINGS_ID = Identifier.fromNamespaceAndPath(BetterPvP.MODID, "dragon_wings");
    /** Ticks of holding right click before the Carga starts. */
    public static final int START_DELAY = 4;
    /** How long the burning trail stays behind the holder. */
    private static final int TRAIL_TICKS = 30;
    /** How close to the holder or to the trail an enemy catches fire. */
    private static final double TRAIL_RADIUS = 1.0;
    /** The item on the ground comes back once it falls this far below the world. */
    private static final int VOID_MARGIN = 32;

    public static boolean isDragonHalberd(ItemStack stack) {
        return stack.getItem() instanceof DragonHalberdItem;
    }

    public static boolean holds(Player player) {
        return isDragonHalberd(player.getMainHandItem());
    }

    /** Charging with the halberd (holding right click) right now. */
    public static boolean isChargingWith(Player player) {
        return player.isUsingItem() && isDragonHalberd(player.getUseItem());
    }

    /** In a Carga do Dragão (server state). */
    public static boolean inCarga(Player player) {
        return player.getData(ModAttachments.COMBAT).dragonChargeStart >= 0;
    }

    /**
     * In a Carga do Dragão, seen from either side: the Carga's speed modifier is on the player (the
     * server adds it, the attribute sync brings it to the client). Dash and Slide read this.
     */
    public static boolean boosted(Player player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.hasModifier(CHARGE_SPEED_ID);
    }

    /** The Asas do Dragão are on (both sides: the perk is synced to its player). */
    public static boolean hasWings(Player player) {
        return Combos.isPerkActive(player, ComboType.DRAGON_HALBERD);
    }

    /** The wings show on {@code player} (any client: the attribute modifier is synced to everyone tracking it). */
    public static boolean showsWings(Player player) {
        AttributeInstance gliding = player.getAttribute(NeoForgeMod.GLIDING_FLIGHT);
        return gliding != null && gliding.hasModifier(WINGS_ID);
    }

    // ------------------------------------------------------------------ Revoada

    /** Any hit with the halberd that lands counts 1 (a jab, or a charge hit). */
    @SubscribeEvent
    static void onDamageDealt(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (victim.level().isClientSide() || !(source.getEntity() instanceof ServerPlayer attacker) || attacker == victim
                || source.getDirectEntity() != attacker || !(holds(attacker) || isChargingWith(attacker))
                || FinisherManager.isInFinisher(attacker) || event.getHealthDamage() <= 0.0F
                || Combos.isPerkActive(attacker, ComboType.DRAGON_HALBERD)) {
            return;
        }
        Combos.hit(attacker, ComboType.DRAGON_HALBERD, victim);
        LegendaryEffects.scatter(attacker.level(), ModParticles.DRAGON_FLAME.get(), victim, 5, 0.09);
        if (Combos.isPerkActive(attacker, ComboType.DRAGON_HALBERD)) {
            attacker.sendOverlayMessage(Component.translatable("betterpvp.dragon_halberd.wings").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
            ServerLevel level = attacker.level();
            level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.8F, 1.1F);
            unfoldWings(level, attacker);
        }
    }

    // ------------------------------------------------------------------ ticks

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        updateWings(player);
        if (player instanceof ServerPlayer serverPlayer) {
            tick(serverPlayer);
        }
    }

    /**
     * Asas do Dragão: the gliding modifier follows the perk, on both sides (the client predicts it
     * so it can start gliding right away; the server's is what other players see).
     */
    private static void updateWings(Player player) {
        AttributeInstance gliding = player.getAttribute(NeoForgeMod.GLIDING_FLIGHT);
        if (gliding == null) {
            return;
        }
        boolean wings = hasWings(player);
        if (wings && !gliding.hasModifier(WINGS_ID)) {
            gliding.addTransientModifier(new AttributeModifier(WINGS_ID, 1.0, AttributeModifier.Operation.ADD_VALUE));
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDER_DRAGON_FLAP,
                        SoundSource.PLAYERS, 1.0F, 0.9F);
            }
        } else if (!wings && gliding.hasModifier(WINGS_ID)) {
            gliding.removeModifier(WINGS_ID);
            if (player instanceof ServerPlayer serverPlayer && !player.onGround() && (player.isFallFlying() || player.fallDistance > 3.0)) {
                int slowFall = ServerConfig.DRAGON_WINGS_FALL_TICKS.getAsInt();
                if (slowFall > 0) {
                    serverPlayer.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, slowFall, 0, false, true, true));
                }
            }
        }
        if (wings && player.isFallFlying() && player instanceof ServerPlayer serverPlayer && player.tickCount % 2 == 0) {
            // A streak of fire off each wing tip.
            Vec3 side = side(player).scale(1.25);
            ParticleBurst.of(ModParticles.DRAGON_FLAME.get(), 1, 0.06, 0.06, 0.06, 0.004)
                    .at(player.getX() + side.x, player.getY(0.5), player.getZ() + side.z)
                    .at(player.getX() - side.x, player.getY(0.5), player.getZ() - side.z)
                    .send(serverPlayer.level());
        }
    }

    /** To the right of where {@code player}'s body faces. */
    private static Vec3 side(Player player) {
        return Vec3.directionFromRotation(0.0F, player.getYRot() + 90.0F);
    }

    /** Asas do Dragão: two wings of fire open behind the back, bones first and then the membrane. */
    private static void unfoldWings(ServerLevel level, ServerPlayer player) {
        Vec3 side = side(player);
        Vec3 behind = Vec3.directionFromRotation(0.0F, player.getYRot()).scale(-0.35);
        ParticleBurst wings = ParticleBurst.of(ModParticles.DRAGON_FLAME.get(), 0, 0.0, 0.0, 0.0, 1.0);
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i <= 16; i++) {
                double k = i / 16.0;
                double out = 0.25 + 1.95 * k;
                double top = 1.35 + 1.0 * Math.sin(Math.PI * Math.min(1.0, k * 0.75 + 0.1));
                // The membrane hangs from the bone in scallops, down to nothing at the tip.
                double hang = 1.25 * (1.0 - k * k) * (0.72 + 0.28 * Math.abs(Math.cos(k * Math.PI * 3.0)));
                for (double y = 0.0; y <= hang; y += 0.2) {
                    wings.at(player.getX() + side.x * out * s + behind.x * (1.0 + k), player.getY() + top - y,
                            player.getZ() + side.z * out * s + behind.z * (1.0 + k), side.x * s * 0.05 * k, 0.012, side.z * s * 0.05 * k);
                }
            }
        }
        wings.send(level);
        LegendaryEffects.shockRing(level, player.position(), 2.4, LegendaryEffects.DRAGON, 0);
    }

    /** One server tick of the holder (public for the GameTests). */
    public static void tick(ServerPlayer player) {
        CombatState state = player.getData(ModAttachments.COMBAT);
        long now = player.level().getGameTime();
        boolean charging = isChargingWith(player);
        if (state.dragonChargeStart >= 0) {
            boolean water = player.isInWater();
            if (!charging || water || now - state.dragonChargeStart >= ServerConfig.DRAGON_CHARGE_MAX_TICKS.getAsInt()) {
                endCarga(player, state, now, water);
            } else {
                cargaTick(player, state, now);
            }
        } else if (charging && player.getTicksUsingItem() >= START_DELAY && now >= state.dragonChargeReadyAt && !player.isInWater()) {
            startCarga(player, state, now);
        }
        tickTrail(player, state, now);
        if (!state.dragonReadyNoticed && now >= state.dragonChargeReadyAt) {
            state.dragonReadyNoticed = true;
            if (holds(player)) {
                player.sendOverlayMessage(Component.translatable("betterpvp.dragon_halberd.ready").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        }
        if (holds(player) && ServerConfig.DRAGON_GLOWING.getAsBoolean()) {
            MobEffectInstance glowing = player.getEffect(MobEffects.GLOWING);
            if (glowing == null || !glowing.isInfiniteDuration() && glowing.getDuration() <= 10) {
                player.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, true, false, false));
            }
        }
    }

    // ------------------------------------------------------------------ Carga do Dragão

    private static void startCarga(ServerPlayer player, CombatState state, long now) {
        state.dragonChargeStart = now;
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(CHARGE_SPEED_ID);
            speed.addTransientModifier(new AttributeModifier(CHARGE_SPEED_ID, ServerConfig.DRAGON_CHARGE_SPEED.get(),
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.7F, 1.3F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0F, 0.6F);
        LegendaryEffects.shockRing(level, player.position(), 2.6, LegendaryEffects.DRAGON, 0);
        LegendaryEffects.circle(level, ModParticles.DRAGON_FLAME.get(), player.position().add(0.0, 0.15, 0.0), 0.5, 18, 0.12, 0.04);
    }

    private static void cargaTick(ServerPlayer player, CombatState state, long now) {
        ServerLevel level = player.level();
        // Fire at the heels and off the shoulders: behind the run, so it doesn't cover the holder's own view.
        Vec3 behind = Vec3.directionFromRotation(0.0F, player.getYRot()).scale(-0.45);
        ParticleBurst.of(ModParticles.DRAGON_FLAME.get(), 2, 0.16, 0.12, 0.16, 0.012)
                .at(player.getX() + behind.x, player.getY() + 0.2, player.getZ() + behind.z)
                .at(player.getX() + behind.x, player.getY(0.6), player.getZ() + behind.z)
                .send(level);
        if ((now & 1) == 0) {
            state.dragonTrail.addLast(new double[] {player.getX(), player.getY(), player.getZ(), now + TRAIL_TICKS});
        }
    }

    /** Ends the Carga (let go, too long, or water) and starts its recharge. */
    private static void endCarga(ServerPlayer player, CombatState state, long now, boolean water) {
        state.dragonChargeStart = -1;
        state.dragonChargeReadyAt = now + ServerConfig.DRAGON_CHARGE_COOLDOWN.getAsInt();
        state.dragonReadyNoticed = false;
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(CHARGE_SPEED_ID);
        }
        if (water) {
            ServerLevel level = player.level();
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.0F, 0.8F);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY(0.5), player.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
        }
    }

    /** The holder (during the Carga) and the burning trail set enemies on fire. */
    private static void tickTrail(ServerPlayer player, CombatState state, long now) {
        while (!state.dragonTrail.isEmpty() && state.dragonTrail.peekFirst()[3] < now) {
            state.dragonTrail.removeFirst();
        }
        if (state.dragonTrail.isEmpty() && state.dragonChargeStart < 0) {
            return;
        }
        ServerLevel level = player.level();
        int fire = ServerConfig.DRAGON_FIRE_TICKS.getAsInt();
        AABB area = player.getBoundingBox().inflate(TRAIL_RADIUS);
        ParticleBurst flames = ParticleBurst.of(ModParticles.DRAGON_FLAME.get(), 1, 0.2, 0.05, 0.2, 0.005);
        for (double[] p : state.dragonTrail) {
            area = area.minmax(new AABB(p[0], p[1], p[2], p[0], p[1] + 1.8, p[2]).inflate(TRAIL_RADIUS));
            if (((long) p[3] + now) % 4 == 0) {
                flames.at(p[0], p[1] + 0.1, p[2]);
            }
        }
        flames.send(level); // the whole trail in one packet
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, e -> isEnemy(player, e))) {
            boolean touching = state.dragonChargeStart >= 0 && target.getBoundingBox().intersects(player.getBoundingBox().inflate(TRAIL_RADIUS));
            for (double[] p : state.dragonTrail) {
                if (touching) {
                    break;
                }
                touching = target.getBoundingBox().inflate(TRAIL_RADIUS).contains(p[0], p[1] + 0.5, p[2]);
            }
            if (touching && fire > 0 && target.getRemainingFireTicks() < fire / 2) {
                target.igniteForTicks(fire);
            }
        }
    }

    private static boolean isEnemy(ServerPlayer player, LivingEntity e) {
        return e != player && e.isAlive() && !e.isSpectator() && !player.isAlliedTo(e)
                && !(e instanceof ArmorStand stand && stand.isMarker());
    }

    // ------------------------------------------------------------------ the item on the ground

    /** On the ground it never despawns. */
    @SubscribeEvent
    static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof ItemEntity item && isDragonHalberd(item.getItem())) {
            item.setUnlimitedLifetime();
        }
    }

    /** Fallen into the void: it comes back at the world spawn instead of being lost. */
    @SubscribeEvent
    static void onEntityTick(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();
        if (!(entity instanceof ItemEntity item) || !(item.level() instanceof ServerLevel level)
                || item.getY() >= level.getMinY() - VOID_MARGIN || !isDragonHalberd(item.getItem())) {
            return;
        }
        rescue(level.getServer(), item);
    }

    /** Puts {@code item} back at the world spawn, on the ground. */
    public static void rescue(MinecraftServer server, ItemEntity item) {
        var respawn = server.getRespawnData();
        ServerLevel target = server.getLevel(respawn.dimension());
        if (target == null) {
            target = server.overworld();
        }
        BlockPos spawn = respawn.pos();
        net.minecraft.world.level.ChunkPos chunk = net.minecraft.world.level.ChunkPos.containing(spawn);
        target.getChunkSource().addTicketWithRadius(net.minecraft.server.level.TicketType.PORTAL, chunk, 1);
        target.getChunk(chunk.x(), chunk.z()); // loads it now, so the heightmap is real and the item joins a loaded chunk
        BlockPos top = target.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn);
        ItemEntity copy = new ItemEntity(target, top.getX() + 0.5, top.getY() + 0.5, top.getZ() + 0.5, item.getItem().copy());
        copy.setDeltaMovement(Vec3.ZERO);
        item.discard();
        target.addFreshEntity(copy);
        LegendaryEffects.circle(target, ModParticles.DRAGON_FLAME.get(), copy.position(), 0.4, 20, 0.05, 0.12);
        target.playSound(null, copy.getX(), copy.getY(), copy.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 0.6F);
    }

    private DragonHalberd() {}
}
