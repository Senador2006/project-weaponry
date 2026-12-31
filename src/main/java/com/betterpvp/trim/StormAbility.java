package com.betterpvp.trim;

import java.util.HashMap;
import java.util.Map;

import com.betterpvp.BetterPvP;
import com.betterpvp.combat.WeaponAnimations;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModParticles;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Tempestade (combination, v1.3.1 — Fluxo, Maré, Duna e Explorador, tudo de lápis): for
 * {@code storm.durationTicks} it <b>rains around the player</b>, {@code storm.radius} (10) blocks,
 * moving with it. Only there: the world's weather is left alone (unlike the Maré).
 * <ul>
 * <li>The rain hurts every enemy inside, {@code storm.rainDamage} every {@code storm.rainIntervalTicks}.</li>
 * <li>The player can use <b>Riptide</b> out of the water, as if in the rain (both sides: the
 * client starts the spin, the server agrees).</li>
 * <li>Each enemy the player hits inside (melee, arrows, tridents, the Riptide spin) also takes a
 * <b>lightning bolt</b>: {@code storm.lightningDamage} more on that hit and the bolt falling on it
 * (only to look at: no fire, nobody else hurt, not even the player next to it).</li>
 * </ul>
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class StormAbility implements TrimAbility {
    public static final String NAME = "storm";
    public static final String ID = BetterPvP.MODID + ":" + NAME;
    private static final int RAIN = 0x5FA8E8;
    private static final int CLOUD = 0x59636F;
    /** How often the same enemy can take a bolt: about its hurt time, so one hit is one bolt. */
    private static final int BOLT_EVERY = 10;
    /** How high above the player the clouds are. */
    private static final double CLOUD_HEIGHT = 7.0;

    /** Enemy (entity id) → game time it can take a bolt again. Server only. */
    private static final Map<Integer, Long> NEXT_BOLT = new HashMap<>();
    /** The rain's own damage is going on: it isn't a hit of the player (no bolt). */
    private static boolean raining;

    @Override
    public int tier() {
        return 5;
    }

    @Override
    public Identifier castAnimation() {
        return WeaponAnimations.TRIM_STORM;
    }

    @Override
    public TrimSymbol symbol() {
        return TrimSymbol.BOLT;
    }

    @Override
    public ServerConfig.TrimToggle config() {
        return ServerConfig.STORM;
    }

    @Override
    public int durationTicks() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.STORM_DURATION.getAsInt() : 300;
    }

    @Override
    public boolean activate(ServerPlayer player, TrimState state) {
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.7F, 1.3F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 1.0F, 0.8F);
        clouds(level, player, 40);
        LegendaryEffects.shockRing(level, player.position(), radius(), RAIN, 0);
        TrimVisuals.beam(level, player.position().add(0.0, 2.2, 0.0), CLOUD_HEIGHT - 2.0, 0xA8E4FF, 0.3, 10);
        return true;
    }

    @Override
    public void tick(ServerPlayer player, TrimState state, int age) {
        ServerLevel level = player.level();
        double radius = radius();
        if (age % 2 == 0) {
            rain(level, player, radius);
        }
        if (age % 6 == 0) {
            clouds(level, player, 5);
            Vec3 above = player.position().add(0.0, CLOUD_HEIGHT, 0.0);
            TrimVisuals.wind(level, above, radius, CLOUD, 0.1, 0);
            TrimVisuals.wind(level, above.add(0.0, 0.5, 0.0), radius * 0.8, 0x8D99A6, 0.14, 3);
        }
        if (age % 8 == 0) {
            TrimVisuals.perimeter(level, player.position(), radius, RAIN);
        }
        if (age % 30 == 0) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WEATHER_RAIN, SoundSource.WEATHER, 0.5F, 1.0F);
        }
        int interval = ServerConfig.SPEC.isLoaded() ? ServerConfig.STORM_RAIN_INTERVAL.getAsInt() : 20;
        if (age % interval == interval - 1) {
            hurtInside(level, player, radius);
        }
    }

    @Override
    public void end(ServerPlayer player, TrimState state) {
        ParticleBurst.of(ParticleTypes.CLOUD, 20, 1.5, 0.3, 1.5, 0.02).at(player.getX(), player.getY() + CLOUD_HEIGHT, player.getZ())
                .send(player.level());
        if (NEXT_BOLT.size() > 256) {
            NEXT_BOLT.values().removeIf(time -> time < player.level().getGameTime());
        }
    }

    /** Whether {@code player} runs the Tempestade now: works on its own client too (the state is synced to it). */
    public static boolean active(Player player) {
        return player.getData(ModAttachments.TRIMS).isActive(ID);
    }

    /** Whether {@code entity} is inside {@code player}'s rain (horizontally, and not far above or below). */
    public static boolean inside(Player player, Entity entity) {
        double radius = radius();
        double dx = entity.getX() - player.getX();
        double dz = entity.getZ() - player.getZ();
        return dx * dx + dz * dz <= radius * radius && Math.abs(entity.getY() - player.getY()) <= radius;
    }

    private static double radius() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.STORM_RADIUS.get() : 10.0;
    }

    // ------------------------------------------------------------------ the rain

    /** Drops falling from the clouds to the ground, and splashes where they land. */
    private static void rain(ServerLevel level, ServerPlayer player, double radius) {
        RandomSource random = level.getRandom();
        ParticleBurst drops = ParticleBurst.of(ModParticles.TRIM_WATER.get(), 0, 0.0, 0.0, 0.0, 1.0);
        ParticleBurst splashes = ParticleBurst.of(ParticleTypes.RAIN, 2, 0.1, 0.0, 0.1, 0.0);
        int points = (int) Math.ceil(radius * radius * 0.35);
        for (int i = 0; i < points; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = Math.sqrt(random.nextDouble()) * radius;
            double x = player.getX() + Math.cos(angle) * distance;
            double z = player.getZ() + Math.sin(angle) * distance;
            double ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            double top = player.getY() + CLOUD_HEIGHT;
            if (ground > top) {
                continue; // under a roof higher than the clouds
            }
            drops.at(x, Mth.lerp(random.nextDouble(), Math.max(ground, player.getY() - 2.0), top), z, 0.0, -0.55, 0.0);
            if (i % 3 == 0 && ground >= player.getY() - radius) {
                splashes.at(x, ground + 0.05, z);
            }
        }
        drops.send(level);
        splashes.send(level);
    }

    /** A ring of dark clouds over the player. */
    private static void clouds(ServerLevel level, ServerPlayer player, int points) {
        RandomSource random = level.getRandom();
        double radius = radius();
        ParticleBurst cloud = ParticleBurst.of(ParticleTypes.LARGE_SMOKE, 1, 0.4, 0.15, 0.4, 0.0);
        for (int i = 0; i < points; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = Math.sqrt(random.nextDouble()) * radius;
            cloud.at(player.getX() + Math.cos(angle) * distance, player.getY() + CLOUD_HEIGHT + random.nextDouble() * 0.6,
                    player.getZ() + Math.sin(angle) * distance);
        }
        cloud.send(level);
    }

    /** The rain's damage on each enemy inside. */
    private static void hurtInside(ServerLevel level, ServerPlayer player, double radius) {
        float damage = (float) (ServerConfig.SPEC.isLoaded() ? ServerConfig.STORM_RAIN_DAMAGE.get() : 1.0);
        if (damage <= 0.0F) {
            return;
        }
        raining = true;
        try {
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(player.position(), player.position())
                    .inflate(radius), e -> TrimTargets.isEnemy(player, e) && inside(player, e))) {
                if (target.hurtServer(level, player.damageSources().indirectMagic(player, player), damage)) {
                    LegendaryEffects.scatter(level, ModParticles.TRIM_WATER.get(), target, 10, 0.16);
                    TrainingDummy.annotate(target, Component.translatable("betterpvp.trim.storm.rain").withStyle(ChatFormatting.BLUE));
                }
            }
        } finally {
            raining = false;
        }
    }

    // ------------------------------------------------------------------ the bolt on each hit

    /** A hit of the player on an enemy inside its rain: a bolt falls on it and the hit does more. */
    @SubscribeEvent
    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (raining || !(event.getSource().getEntity() instanceof ServerPlayer player) || !(target.level() instanceof ServerLevel level)
                || !active(player) || !TrimTargets.isEnemy(player, target) || !inside(player, target)) {
            return;
        }
        long now = level.getGameTime();
        if (now < NEXT_BOLT.getOrDefault(target.getId(), 0L)) {
            return;
        }
        NEXT_BOLT.put(target.getId(), now + BOLT_EVERY);
        float extra = (float) (ServerConfig.SPEC.isLoaded() ? ServerConfig.STORM_LIGHTNING_DAMAGE.get() : 5.0);
        event.setAmount(event.getAmount() + extra);
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
        if (bolt != null) {
            bolt.snapTo(target.getX(), target.getY(), target.getZ());
            bolt.setVisualOnly(true); // only the look and the thunder: the damage is the one above
            level.addFreshEntity(bolt);
        }
        TrimVisuals.bolt(level, target.position().add(0.0, CLOUD_HEIGHT, 0.0), TrimVisuals.middle(target), 0x9BE6FF);
        LegendaryEffects.scatter(level, ModParticles.THUNDER_ARC.get(), target, 10, 0.12);
        LegendaryEffects.shockRing(level, target.position(), 2.4, 0x9BE6FF, 0);
        TrainingDummy.annotate(target, Component.translatable("betterpvp.trim.storm.bolt", String.format(java.util.Locale.ROOT, "%.1f", extra))
                .withStyle(ChatFormatting.AQUA));
    }

    // ------------------------------------------------------------------ Riptide out of the water

    /** Whether {@code player} could Riptide with {@code stack} only thanks to the Tempestade. */
    private static boolean stormRiptide(Player player, ItemStack stack) {
        return stack.getItem() instanceof TridentItem && !stack.nextDamageWillBreak() && active(player) && !player.isInWaterOrRain()
                && EnchantmentHelper.getTridentSpinAttackStrength(stack, player) > 0.0F;
    }

    /** Vanilla won't start charging a Riptide trident out of the water or the rain: inside the Tempestade it does. */
    @SubscribeEvent
    static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (stormRiptide(player, event.getItemStack())) {
            player.startUsingItem(event.getHand());
            event.setCancellationResult(InteractionResult.CONSUME);
            event.setCanceled(true);
        }
    }

    /** ...and on release does nothing there: inside the Tempestade the player spins away as in the rain. */
    @SubscribeEvent
    static void onStopUsing(LivingEntityUseItemEvent.Stop event) {
        if (!(event.getEntity() instanceof Player player) || player.isPassenger()) {
            return;
        }
        ItemStack stack = event.getItem();
        if (!stormRiptide(player, stack) || stack.getUseDuration(player) - event.getDuration() < 10) {
            return;
        }
        event.setCanceled(true);
        riptide(player, stack);
    }

    /** Vanilla's Riptide launch ({@code TridentItem.releaseUsing}), on both sides. */
    private static void riptide(Player player, ItemStack stack) {
        float strength = EnchantmentHelper.getTridentSpinAttackStrength(stack, player);
        Holder<SoundEvent> sound = EnchantmentHelper.pickHighestLevel(stack, EnchantmentEffectComponents.TRIDENT_SOUND)
                .orElse(SoundEvents.TRIDENT_THROW);
        player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
        if (player.level() instanceof ServerLevel) {
            stack.hurtWithoutBreaking(1, player);
        }
        Vec3 look = Vec3.directionFromRotation(player.getXRot(), player.getYRot()).normalize().scale(strength);
        player.push(look.x, look.y, look.z);
        player.startAutoSpinAttack(20, 8.0F, stack);
        if (player.onGround()) {
            player.move(MoverType.SELF, new Vec3(0.0, 1.1999999F, 0.0));
        }
        player.level().playSound(null, player, sound.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        NEXT_BOLT.clear();
    }
}
