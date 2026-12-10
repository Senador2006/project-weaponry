package com.betterpvp.trim;

import com.betterpvp.BetterPvP;
import com.betterpvp.config.ServerConfig;
import com.betterpvp.dummy.TrainingDummy;
import com.betterpvp.registry.ModAttachments;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Karma (v1.3.1, for the Custos Legis): how many <b>harmless creatures</b> (any mob that isn't a
 * monster: animals, villagers, golems, pets... not the training dummy) and <b>players</b> a player
 * killed in the current <b>period</b> of {@code karmaWindowDays} (10) Minecraft days. The periods
 * start on the days that are multiples of it (day 0, 10, 20...), the same for everyone, and the count
 * starts over in each. Nobody sees the number: it only shows as the Custos Legis's Weakness (and to
 * operators, with {@code /projectweaponry killfeed}, which also gives training dummies a count to test with).
 */
@EventBusSubscriber(modid = BetterPvP.MODID)
public final class Karma {
    /** Saved on the player (kept on death): the count and the period it belongs to. */
    public record Count(int kills, long period) {
        public static final Count NONE = new Count(0, -1L);
        public static final Codec<Count> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("kills").forGetter(Count::kills),
                Codec.LONG.fieldOf("period").forGetter(Count::period)).apply(i, Count::new));
    }

    /** The current period: the overworld's day divided by {@code karmaWindowDays}. */
    public static long period(ServerLevel level) {
        int days = ServerConfig.SPEC.isLoaded() ? ServerConfig.KARMA_WINDOW_DAYS.getAsInt() : 10;
        return level.getServer().overworld().getOverworldClockTime() / 24000L / Math.max(1, days);
    }

    /** {@code entity}'s karma now (0 if its count is from an earlier period). */
    public static int get(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return 0;
        }
        Count count = entity.getData(ModAttachments.KARMA);
        return count.period() == period(level) ? count.kills() : 0;
    }

    /** Sets {@code entity}'s karma in the current period (the kill feed command: a player, or a dummy to test on). */
    public static void set(LivingEntity entity, int kills) {
        if (entity.level() instanceof ServerLevel level) {
            entity.setData(ModAttachments.KARMA, kills <= 0 ? Count.NONE : new Count(kills, period(level)));
        }
    }

    /** The Weakness level {@code karma} gives (0 = none): one per {@code karmaPerLevel}. */
    public static int weaknessLevel(int karma) {
        int perLevel = ServerConfig.SPEC.isLoaded() ? ServerConfig.CUSTOS_LEGIS_KARMA_PER_LEVEL.getAsInt() : 10;
        return Math.min(256, karma / Math.max(1, perLevel));
    }

    /** The first day of the next period, when the count starts over. */
    public static long nextResetDay(ServerLevel level) {
        int days = ServerConfig.SPEC.isLoaded() ? ServerConfig.KARMA_WINDOW_DAYS.getAsInt() : 10;
        return (period(level) + 1) * Math.max(1, days);
    }

    /** One more kill for {@code player}, in the current period. */
    public static void add(ServerPlayer player) {
        long period = period(player.level());
        Count count = player.getData(ModAttachments.KARMA);
        int kills = count.period() == period ? count.kills() : 0;
        player.setData(ModAttachments.KARMA, new Count(kills + 1, period));
    }

    /** Whether killing {@code victim} weighs on the karma: a player, or a mob that isn't a monster. */
    public static boolean counts(LivingEntity victim) {
        return victim instanceof Player || victim instanceof Mob && !(victim instanceof Enemy) && !(victim instanceof TrainingDummy);
    }

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || !counts(victim)) {
            return;
        }
        ServerPlayer killer = event.getSource().getEntity() instanceof ServerPlayer player ? player
                : victim.getKillCredit() instanceof ServerPlayer credited ? credited : null;
        if (killer != null && killer != victim) {
            add(killer);
        }
    }

    private Karma() {}
}
