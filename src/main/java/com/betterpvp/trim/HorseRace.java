package com.betterpvp.trim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.betterpvp.BetterPvP;
import com.betterpvp.backslot.BackSlot;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.network.HorseRacePayload;
import com.betterpvp.network.HorseRacePickPayload;
import com.betterpvp.particle.LegendaryEffects;
import com.betterpvp.particle.TrimVisuals;
import com.betterpvp.registry.ModAttachments;
import com.betterpvp.registry.ModParticles;
import com.betterpvp.util.ParticleBurst;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.equine.Variant;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The Horse Gambler's race (v1.3.3), from the pick to the last rider. It outlives the ability:
 * when the gambler falls, a challenger who won the duel keeps riding.
 * <ol>
 * <li><b>Pick</b>: the gambler chooses the winning and the last horse (random when time runs out).</li>
 * <li><b>Bet</b>: the players within the radius bet on a winner (random when time runs out).</li>
 * <li><b>Run</b>: the race plays on everyone's screen, in the order the gambler rigged.</li>
 * <li><b>Ride</b>: the gambler and the right bets get a horse with Speed and a spear with Sharpness;
 * the wrong bets are slowed and weakened, the bets on the last horse much more. Each right bet is
 * a duel with the gambler: who kills the other, or else dealt the more damage when the ride ends,
 * gets its trim recharge back, one more Speed level and the whole ride again.</li>
 * </ol>
 * The horses and spears are the race's: they can't be ridden by others, dropped or kept.
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class HorseRace {
    public static final int HORSES = 4;
    /** The horse colors, lane by lane; the riders get the winner's. */
    public static final Variant[] VARIANTS = {Variant.WHITE, Variant.CHESTNUT, Variant.BLACK, Variant.GRAY};
    public static final String HORSE_TAG = "betterpvp_race_horse";
    /** The custom-data key of a race spear: the race's id. */
    public static final String SPEAR_KEY = "betterpvp_race_spear";

    private static final Map<Integer, HorseRace> RACES = new LinkedHashMap<>();
    /** The race horses alive now (one not here, loaded from a save, is removed). */
    private static final Set<UUID> HORSES_ALIVE = new HashSet<>();
    private static int nextId = 1;

    enum Phase { PICK, BET, RUN, RIDE }

    /** A player on a race horse. */
    static final class Rider {
        @Nullable UUID horse;
        int speedLevel;
        long endsAt;
        boolean done;
    }

    /** A right bet against the gambler: the damage each dealt the other. */
    static final class Duel {
        float gamblerDealt;
        float challengerDealt;
        boolean resolved;
    }

    final int id;
    final UUID gambler;
    final String gamblerName;
    final ServerLevel level;
    Phase phase = Phase.PICK;
    long phaseEnd;
    int winner = -1;
    int last = -1;
    /** Who bets, and on which horse (-1 = not yet). */
    final Map<UUID, Integer> bets = new LinkedHashMap<>();
    int[] order = new int[0];
    final Map<UUID, Rider> riders = new LinkedHashMap<>();
    /** Challenger → its duel with the gambler. */
    final Map<UUID, Duel> duels = new LinkedHashMap<>();
    long rideEnd;
    boolean duelsResolved;

    private HorseRace(int id, ServerPlayer gambler) {
        this.id = id;
        this.gambler = gambler.getUUID();
        this.gamblerName = gambler.getGameProfile().name();
        this.level = gambler.level();
    }

    // ------------------------------------------------------------------ the phases

    /** Starts a race for {@code gambler}: the pick screen opens. */
    public static HorseRace start(ServerPlayer gambler) {
        HorseRace race = new HorseRace(nextId++, gambler);
        RACES.put(race.id, race);
        race.phaseEnd = gambler.level().getGameTime() + pickTicks();
        send(gambler, race.payload(HorseRacePayload.PICK, -1, HorseRacePayload.RIDER));
        return race;
    }

    /** The race {@code gambler} runs now (any phase), or null. */
    public static @Nullable HorseRace of(ServerPlayer gambler) {
        for (HorseRace race : RACES.values()) {
            if (race.gambler.equals(gambler.getUUID()) && (race.phase != Phase.RIDE || !race.riderDone(race.gambler))) {
                return race;
            }
        }
        return null;
    }

    /** The race whose id is {@code id}, if it still runs (for the GameTests). */
    public static @Nullable HorseRace byId(int id) {
        return RACES.get(id);
    }

    /** The gambler's pick, or a bet: from the screen (checked here). */
    public static void handlePick(HorseRacePickPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            HorseRace race = RACES.get(payload.raceId());
            if (race != null) {
                race.pick(player, payload.winner(), payload.last());
            }
        }
    }

    /** {@code player} picks: the gambler its winner and last, a bettor its winner. Returns whether it counted. */
    public boolean pick(ServerPlayer player, int pickedWinner, int pickedLast) {
        long now = level.getGameTime();
        if (phase == Phase.PICK && player.getUUID().equals(gambler)) {
            if (!valid(pickedWinner) || !valid(pickedLast) || pickedWinner == pickedLast) {
                return false;
            }
            winner = pickedWinner;
            last = pickedLast;
            startBetting(now);
            return true;
        }
        if (phase == Phase.BET && bets.getOrDefault(player.getUUID(), 0) == -1 && valid(pickedWinner)) {
            bets.put(player.getUUID(), pickedWinner);
            if (!bets.containsValue(-1)) {
                startRun(now);
            }
            return true;
        }
        return false;
    }

    private void startBetting(long now) {
        double radius = radius();
        ServerPlayer owner = player(gambler);
        if (owner != null) {
            for (ServerPlayer other : level.players()) {
                if (other != owner && other.isAlive() && !other.isSpectator() && other.distanceToSqr(owner) <= radius * radius) {
                    bets.put(other.getUUID(), -1);
                }
            }
        }
        if (bets.isEmpty()) {
            startRun(now);
            return;
        }
        phase = Phase.BET;
        phaseEnd = now + betTicks();
        if (owner != null) {
            send(owner, payload(HorseRacePayload.WAIT, -1, HorseRacePayload.RIDER));
            level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1.2F, 1.2F);
        }
        for (UUID bettor : bets.keySet()) {
            ServerPlayer player = player(bettor);
            if (player != null) {
                send(player, payload(HorseRacePayload.BET, -1, HorseRacePayload.RIDER));
                player.sendOverlayMessage(Component.translatable("betterpvp.trim.horse_gambler.started", gamblerName).withStyle(ChatFormatting.GOLD));
            }
        }
    }

    private void startRun(long now) {
        RandomSource random = level.getRandom();
        if (winner < 0 || last < 0) {
            winner = random.nextInt(HORSES);
            do {
                last = random.nextInt(HORSES);
            } while (last == winner);
        }
        bets.replaceAll((bettor, horse) -> horse >= 0 ? horse : random.nextInt(HORSES));
        List<Integer> middle = new ArrayList<>();
        for (int horse = 0; horse < HORSES; horse++) {
            if (horse != winner && horse != last) {
                middle.add(horse);
            }
        }
        if (random.nextBoolean()) {
            Collections.reverse(middle);
        }
        order = new int[] {winner, middle.get(0), middle.get(1), last};
        phase = Phase.RUN;
        phaseEnd = now + raceTicks();
        ServerPlayer owner = player(gambler);
        if (owner != null) {
            send(owner, payload(HorseRacePayload.RUN, -1, HorseRacePayload.RIDER));
            level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.HORSE_GALLOP, SoundSource.PLAYERS, 1.5F, 1.0F);
        }
        bets.forEach((bettor, horse) -> {
            ServerPlayer player = player(bettor);
            if (player != null) {
                send(player, payload(HorseRacePayload.RUN, horse, outcome(horse)));
            }
        });
    }

    /** The finish line: the riders mount, the losers pay. */
    private void startRide(long now) {
        phase = Phase.RIDE;
        int duration = duration();
        rideEnd = now + duration;
        ServerPlayer owner = player(gambler);
        if (owner != null && ServerTrims.isActive(owner, HorseGamblerAbility.ID)) {
            TrimState state = ServerTrims.state(owner);
            state.activeStart = now;
            state.activeEnd = now + duration + 1; // the duels are judged first (rideEnd)
            owner.syncData(ModAttachments.TRIMS);
            mount(owner, now);
            owner.sendOverlayMessage(Component.translatable("betterpvp.trim.horse_gambler.gambler_rides").withStyle(ChatFormatting.GOLD));
        }
        for (Map.Entry<UUID, Integer> bet : bets.entrySet()) {
            ServerPlayer player = player(bet.getKey());
            if (player == null || !player.isAlive()) {
                continue;
            }
            int horse = bet.getValue();
            switch (outcome(horse)) {
                case HorseRacePayload.RIDER -> {
                    mount(player, now);
                    duels.put(player.getUUID(), new Duel());
                    player.sendOverlayMessage(Component.translatable("betterpvp.trim.horse_gambler.won_bet", gamblerName).withStyle(ChatFormatting.GREEN));
                }
                case HorseRacePayload.LAST -> {
                    TrimEffects.give(player, MobEffects.SLOWNESS, cfg(ServerConfig.HORSE_GAMBLER_LAST_SLOWNESS, 3), duration);
                    TrimEffects.give(player, MobEffects.WEAKNESS, cfg(ServerConfig.HORSE_GAMBLER_LAST_WEAKNESS, 2), duration);
                    if (!ServerConfig.SPEC.isLoaded() || ServerConfig.HORSE_GAMBLER_LAST_DARKNESS.getAsBoolean()) {
                        TrimEffects.give(player, MobEffects.DARKNESS, 1, duration);
                    }
                    level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.HORSE_DEATH, SoundSource.PLAYERS, 1.0F, 0.8F);
                    player.sendOverlayMessage(Component.translatable("betterpvp.trim.horse_gambler.bet_last").withStyle(ChatFormatting.DARK_RED));
                }
                default -> {
                    TrimEffects.give(player, MobEffects.SLOWNESS, cfg(ServerConfig.HORSE_GAMBLER_LOSER_SLOWNESS, 1), duration);
                    TrimEffects.give(player, MobEffects.WEAKNESS, cfg(ServerConfig.HORSE_GAMBLER_LOSER_WEAKNESS, 1), duration);
                    player.sendOverlayMessage(Component.translatable("betterpvp.trim.horse_gambler.lost_bet").withStyle(ChatFormatting.RED));
                }
            }
        }
    }

    /** What a bet on {@code horse} gets. */
    int outcome(int horse) {
        return horse == winner ? HorseRacePayload.RIDER : horse == last ? HorseRacePayload.LAST : HorseRacePayload.LOSER;
    }

    // ------------------------------------------------------------------ the riders

    /** A horse of the winner's color with Speed under {@code player}, and the spear. */
    private void mount(ServerPlayer player, long now) {
        Rider rider = new Rider();
        rider.speedLevel = cfg(ServerConfig.HORSE_GAMBLER_SPEED_LEVEL, 3);
        rider.endsAt = now + duration();
        riders.put(player.getUUID(), rider);
        Horse horse = EntityTypes.HORSE.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (horse != null) {
            horse.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0F);
            horse.setComponent(DataComponents.HORSE_VARIANT, VARIANTS[Math.max(0, winner)]);
            horse.setTamed(true);
            horse.setOwner(player);
            horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
            horse.getAttribute(Attributes.MAX_HEALTH).setBaseValue(30.0);
            horse.setHealth(30.0F);
            horse.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.3);
            horse.getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(0.9);
            horse.addTag(HORSE_TAG);
            horse.setPersistenceRequired();
            HORSES_ALIVE.add(horse.getUUID());
            level.addFreshEntity(horse);
            rider.horse = horse.getUUID();
            speedUp(horse, rider, now);
            player.startRiding(horse, true, true);
            ParticleBurst.of(ParticleTypes.CLOUD, 10, 0.6, 0.2, 0.6, 0.05).at(horse.getX(), horse.getY() + 0.3, horse.getZ()).send(level);
            LegendaryEffects.shockRing(level, horse.position(), 2.6, LegendaryEffects.GOLD, 0);
            TrimVisuals.symbol(level, player, TrimSymbol.HORSESHOE, LegendaryEffects.GOLD, 0.34);
            level.playSound(null, horse.getX(), horse.getY(), horse.getZ(), SoundEvents.HORSE_SADDLE.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        giveSpear(player);
    }

    private static void speedUp(Horse horse, Rider rider, long now) {
        horse.removeEffect(MobEffects.SPEED);
        horse.addEffect(new MobEffectInstance(MobEffects.SPEED, (int) Math.max(1, rider.endsAt - now), rider.speedLevel - 1, false, false, true));
    }

    private void giveSpear(ServerPlayer player) {
        ItemStack spear = new ItemStack(Items.DIAMOND_SPEAR);
        int sharpness = cfg(ServerConfig.HORSE_GAMBLER_SHARPNESS, 5);
        if (sharpness > 0) {
            Holder<Enchantment> enchantment = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
            spear.enchant(enchantment, sharpness);
        }
        spear.set(DataComponents.ITEM_NAME, Component.translatable("item.betterpvp.race_spear"));
        int raceId = id;
        CustomData.update(DataComponents.CUSTOM_DATA, spear, tag -> tag.putInt(SPEAR_KEY, raceId));
        Inventory inventory = player.getInventory();
        if (inventory.getSelectedItem().isEmpty()) {
            inventory.setItem(inventory.getSelectedSlot(), spear);
        } else if (!inventory.add(spear)) {
            player.drop(spear, false); // a full inventory: at its feet (it still goes away with the ride)
        }
    }

    /** Whether {@code stack} is a race spear. */
    public static boolean isSpear(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().contains(SPEAR_KEY);
    }

    private static int spearRace(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? -1 : data.copyTag().getIntOr(SPEAR_KEY, -1);
    }

    /** Takes back the race's horse and spears from {@code uuid}'s rider. */
    private void dismount(UUID uuid) {
        Rider rider = riders.get(uuid);
        if (rider == null || rider.done) {
            return;
        }
        rider.done = true;
        if (rider.horse != null) {
            Entity horse = level.getEntity(rider.horse);
            if (horse != null) {
                ParticleBurst.of(ParticleTypes.POOF, 16, 0.5, 0.5, 0.5, 0.02).at(horse.getX(), horse.getY() + 0.6, horse.getZ()).send(level);
                horse.ejectPassengers();
                horse.discard();
            }
            HORSES_ALIVE.remove(rider.horse);
        }
        ServerPlayer player = player(uuid);
        if (player != null) {
            removeSpears(player, id);
        }
    }

    /** Takes {@code raceId}'s spears (-1: any race's) from {@code player}: inventory and back slot. */
    static void removeSpears(ServerPlayer player, int raceId) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (isSpear(stack) && (raceId < 0 || spearRace(stack) == raceId)) {
                inventory.setItem(slot, ItemStack.EMPTY);
            }
        }
        ItemStack back = BackSlot.item(player);
        if (isSpear(back) && (raceId < 0 || spearRace(back) == raceId)) {
            player.setData(ModAttachments.BACK_SLOT, ItemStack.EMPTY);
        }
        player.inventoryMenu.broadcastChanges();
    }

    boolean riderDone(UUID uuid) {
        Rider rider = riders.get(uuid);
        return rider == null || rider.done;
    }

    // ------------------------------------------------------------------ the duels

    /** {@code winnerId} won the duel: recharge back, one more Speed level, the whole ride again. */
    private void reward(UUID winnerId, long now) {
        ServerPlayer player = player(winnerId);
        Rider rider = riders.get(winnerId);
        if (player == null || !player.isAlive()) {
            return;
        }
        int duration = duration();
        if (winnerId.equals(gambler)) {
            if (ServerTrims.isActive(player, HorseGamblerAbility.ID)) {
                TrimState state = ServerTrims.state(player);
                state.refund = true;
                state.activeStart = now;
                state.activeEnd = now + duration + 1;
                player.syncData(ModAttachments.TRIMS);
            }
        } else {
            TrimLoadout loadout = TrimLoadout.of(player);
            if (loadout != null) {
                TrimState state = ServerTrims.state(player);
                int charges = Math.max(1, loadout.ability().charges());
                for (int i = 0; i < charges; i++) {
                    state.cooldowns.remove(TrimState.chargeKey(loadout.id(), i));
                }
                player.syncData(ModAttachments.TRIMS);
            }
        }
        if (rider != null && !rider.done) {
            rider.speedLevel++;
            rider.endsAt = now + duration;
            if (rider.horse != null && level.getEntity(rider.horse) instanceof Horse horse) {
                speedUp(horse, rider, now);
            }
        }
        player.sendOverlayMessage(Component.translatable("betterpvp.trim.horse_gambler.duel_won", duration / 20).withStyle(ChatFormatting.GOLD));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8F, 1.2F);
        LegendaryEffects.scatter(level, ModParticles.TRIM_CONFETTI.get(), player, 60, 0.34);
        TrimVisuals.beam(level, player.position().add(0.0, 2.4, 0.0), 12.0, LegendaryEffects.GOLD, 0.35, 16);
    }

    /** The ride's end: every duel nobody won by a kill goes to who dealt the more damage. */
    private void judgeDuels(long now) {
        duelsResolved = true;
        boolean gamblerWon = false;
        for (Map.Entry<UUID, Duel> entry : duels.entrySet()) {
            Duel duel = entry.getValue();
            if (duel.resolved) {
                continue;
            }
            duel.resolved = true;
            if (duel.challengerDealt > duel.gamblerDealt) {
                reward(entry.getKey(), now);
            } else if (duel.gamblerDealt > duel.challengerDealt) {
                gamblerWon = true;
            }
        }
        if (gamblerWon) {
            reward(gambler, now);
        }
    }

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer victim) || !(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || event.getHealthDamage() <= 0.0F) {
            return;
        }
        for (HorseRace race : RACES.values()) {
            if (race.phase != Phase.RIDE) {
                continue;
            }
            if (attacker.getUUID().equals(race.gambler) && race.duels.containsKey(victim.getUUID())) {
                race.duels.get(victim.getUUID()).gamblerDealt += event.getHealthDamage();
            } else if (victim.getUUID().equals(race.gambler) && race.duels.containsKey(attacker.getUUID())) {
                race.duels.get(attacker.getUUID()).challengerDealt += event.getHealthDamage();
            }
        }
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer victim)) {
            return;
        }
        ServerPlayer killer = event.getSource().getEntity() instanceof ServerPlayer player ? player : null;
        for (HorseRace race : List.copyOf(RACES.values())) {
            long now = race.level.getGameTime();
            if (race.phase == Phase.RIDE && killer != null) {
                if (killer.getUUID().equals(race.gambler) && race.duels.containsKey(victim.getUUID())) {
                    Duel duel = race.duels.get(victim.getUUID());
                    if (!duel.resolved) {
                        duel.resolved = true;
                        race.reward(race.gambler, now);
                    }
                } else if (victim.getUUID().equals(race.gambler) && race.duels.containsKey(killer.getUUID())) {
                    Duel duel = race.duels.get(killer.getUUID());
                    if (!duel.resolved) {
                        duel.resolved = true;
                        race.reward(killer.getUUID(), now);
                    }
                }
            }
            race.dismount(victim.getUUID());
        }
    }

    // ------------------------------------------------------------------ ticking

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Pre event) {
        if (RACES.isEmpty()) {
            return;
        }
        Iterator<HorseRace> it = RACES.values().iterator();
        while (it.hasNext()) {
            HorseRace race = it.next();
            if (race.tick()) {
                it.remove();
            }
        }
    }

    /** One tick; true when the race is over. Public through {@link #tickAll} for the GameTests. */
    boolean tick() {
        long now = level.getGameTime();
        ServerPlayer owner = player(gambler);
        boolean gamblerOn = owner != null && owner.isAlive() && ServerTrims.isActive(owner, HorseGamblerAbility.ID);
        if (phase != Phase.RIDE && !gamblerOn) {
            cancel();
            return true;
        }
        switch (phase) {
            case PICK -> {
                if (now >= phaseEnd) {
                    startBetting(now);
                }
            }
            case BET -> {
                if (now >= phaseEnd) {
                    startRun(now);
                }
            }
            case RUN -> {
                if (now >= phaseEnd) {
                    startRide(now);
                }
            }
            case RIDE -> {
                if (!duelsResolved && now >= rideEnd) {
                    judgeDuels(now);
                }
                for (Map.Entry<UUID, Rider> entry : riders.entrySet()) {
                    Rider rider = entry.getValue();
                    if (rider.done) {
                        continue;
                    }
                    ServerPlayer player = player(entry.getKey());
                    boolean over = entry.getKey().equals(gambler) ? !gamblerOn : now >= rider.endsAt;
                    if (player == null || !player.isAlive() || over) {
                        dismount(entry.getKey());
                    }
                }
                return duelsResolved && riders.values().stream().allMatch(rider -> rider.done);
            }
        }
        return false;
    }

    /** Runs every race's tick now (the GameTests' mock players don't get server ticks in step). */
    public static void tickAll() {
        RACES.values().removeIf(HorseRace::tick);
    }

    /** The gambler's ability ended (time up, death, a piece off): its own horse and spear go. */
    static void onGamblerEnd(ServerPlayer player) {
        for (HorseRace race : List.copyOf(RACES.values())) {
            if (race.gambler.equals(player.getUUID())) {
                if (race.phase != Phase.RIDE) {
                    race.cancel();
                    RACES.remove(race.id);
                } else {
                    race.dismount(player.getUUID());
                }
            }
        }
    }

    /** Called off before the finish: screens close, nothing given or taken. */
    private void cancel() {
        ServerPlayer owner = player(gambler);
        if (owner != null) {
            send(owner, HorseRacePayload.close(id));
        }
        for (UUID bettor : bets.keySet()) {
            ServerPlayer player = player(bettor);
            if (player != null) {
                send(player, HorseRacePayload.close(id));
            }
        }
        for (UUID uuid : List.copyOf(riders.keySet())) {
            dismount(uuid);
        }
    }

    // ------------------------------------------------------------------ the race's things stay the race's

    @SubscribeEvent
    static void onMount(EntityMountEvent event) {
        if (event.isMounting() && event.getEntityBeingMounted() instanceof Horse horse && horse.entityTags().contains(HORSE_TAG)
                && !(horse.getOwner() != null && horse.getOwner().getUUID().equals(event.getEntityMounting().getUUID()))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof Horse horse && horse.entityTags().contains(HORSE_TAG) && !HORSES_ALIVE.contains(horse.getUUID())) {
            event.setCanceled(true); // left over from a race that is gone (a save, an unloaded chunk)
        }
    }

    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        if (event.getEntity().entityTags().contains(HORSE_TAG)) {
            event.setCanceled(true);
            HORSES_ALIVE.remove(event.getEntity().getUUID());
        } else if (event.getEntity() instanceof ServerPlayer) {
            event.getDrops().removeIf(item -> isSpear(item.getItem()));
        }
    }

    @SubscribeEvent
    static void onExperience(LivingExperienceDropEvent event) {
        if (event.getEntity().entityTags().contains(HORSE_TAG)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onToss(ItemTossEvent event) {
        if (isSpear(event.getEntity().getItem())) {
            event.setCanceled(true); // the race's spear can't be handed over
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            removeSpears(player, -1);
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            for (HorseRace race : RACES.values()) {
                race.dismount(player.getUUID());
            }
            removeSpears(player, -1);
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        RACES.clear();
        HORSES_ALIVE.clear();
    }

    // ------------------------------------------------------------------ helpers

    private HorseRacePayload payload(int kind, int pick, int outcome) {
        return new HorseRacePayload(kind, id, phaseEnd, kind == HorseRacePayload.RUN ? order : new int[0], pick, outcome, gamblerName);
    }

    /** To {@code player}, if its client has the mod (not a mock player, nor a vanilla client: its pick is random). */
    private static void send(ServerPlayer player, HorseRacePayload payload) {
        if (player.connection.hasChannel(payload)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    private @Nullable ServerPlayer player(UUID uuid) {
        MinecraftServer server = level.getServer();
        return server.getPlayerList().getPlayer(uuid);
    }

    private static boolean valid(int horse) {
        return horse >= 0 && horse < HORSES;
    }

    private static int cfg(net.neoforged.neoforge.common.ModConfigSpec.IntValue value, int fallback) {
        return ServerConfig.SPEC.isLoaded() ? value.getAsInt() : fallback;
    }

    public static int duration() {
        return cfg(ServerConfig.HORSE_GAMBLER_DURATION, 300);
    }

    public static double radius() {
        return ServerConfig.SPEC.isLoaded() ? ServerConfig.HORSE_GAMBLER_RADIUS.get() : 10.0;
    }

    public static int pickTicks() {
        return cfg(ServerConfig.HORSE_GAMBLER_PICK_TICKS, 160);
    }

    public static int betTicks() {
        return cfg(ServerConfig.HORSE_GAMBLER_BET_TICKS, 160);
    }

    public static int raceTicks() {
        return cfg(ServerConfig.HORSE_GAMBLER_RACE_TICKS, 100);
    }

    // ------------------------------------------------------------------ read by the GameTests

    public int id() {
        return id;
    }

    public String phaseName() {
        return phase.name();
    }

    public int winner() {
        return winner;
    }

    public int last() {
        return last;
    }

    public int[] order() {
        return order.clone();
    }

    public @Nullable Integer bet(UUID player) {
        return bets.get(player);
    }

    public boolean isRiding(UUID player) {
        return !riderDone(player);
    }

    public int speedLevel(UUID player) {
        Rider rider = riders.get(player);
        return rider == null ? 0 : rider.speedLevel;
    }

    /** Skips the current phase's wait (for the GameTests). */
    public void hurry() {
        phaseEnd = level.getGameTime();
        if (phase == Phase.RIDE) {
            rideEnd = level.getGameTime();
        }
    }
}
