package com.betterpvp.trim;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * A player's trim abilities (v1.3.0): one recharge <b>per pattern</b> (swapping sets and back
 * doesn't reset the first one's), the ability running now, and the warm-up after completing a set.
 * Owned by the server, synced to the owning player (HUD). The recharges are saved and kept on
 * death; the rest is not.
 */
public final class TrimState {
    /** A pattern's recharge: the game time it ends and its length (for the HUD). */
    public record Cooldown(long readyAt, int total) {
        static final Codec<Cooldown> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("ready_at").forGetter(Cooldown::readyAt),
                Codec.INT.fieldOf("total").forGetter(Cooldown::total)).apply(i, Cooldown::new));
    }

    /** Recharges by pattern id ("minecraft:coast"). */
    public final Map<String, Cooldown> cooldowns = new HashMap<>();
    /** Pattern id of the ability running now ("" = none). */
    public String active = "";
    /**
     * The ability a {@link CopycatAbility Copycat} runs as (v1.3.3): its id ("minecraft:vex",
     * "betterpvp:inferno"), so the checks for that ability ({@link #isActive(String)}) see it; "" = none.
     */
    public String running = "";
    /** When the running ability started and ends (game time). */
    public long activeStart;
    public long activeEnd;
    /** Game time the current set's warm-up ends. */
    public long warmupEnd;

    /** Server only: the set the player had last tick ("" = none), and whether it was read since login. */
    public String lastSet = "";
    public boolean seen;
    /** Server only: what the running ability already handled (projectiles slowed, entities hit...). */
    public final Set<Integer> touched = new HashSet<>();
    /** Server only: an entity the running ability keeps (the Moldador's tower), -1 = none. */
    public int linked = -1;
    /** Server only: the running ability asks to end (its tower fell...); the next tick ends it. */
    public boolean finished;
    /** Server only: the running ability gives its recharge back when it ends (the Horse Gambler's duel, v1.3.3). */
    public boolean refund;

    /** The key of a pattern's {@code charge}-th recharge: the pattern id for the first, "id#1" for the second... */
    public static String chargeKey(String pattern, int charge) {
        return charge == 0 ? pattern : pattern + "#" + charge;
    }

    /** How many of a pattern's {@code charges} are ready at {@code now}. */
    public int readyCharges(String pattern, int charges, long now) {
        int ready = 0;
        for (int i = 0; i < charges; i++) {
            if (now >= readyAt(chargeKey(pattern, i))) {
                ready++;
            }
        }
        return ready;
    }

    /** The recharge that ends first among a pattern's {@code charges} (for the HUD with none ready). */
    public Cooldown soonest(String pattern, int charges) {
        Cooldown soonest = cooldown(pattern);
        for (int i = 1; i < charges; i++) {
            Cooldown other = cooldown(chargeKey(pattern, i));
            if (other.readyAt() < soonest.readyAt()) {
                soonest = other;
            }
        }
        return soonest;
    }

    public boolean isActive() {
        return !active.isEmpty();
    }

    /** Whether {@code pattern}'s ability runs now: its own, or a Copycat's copy of it. */
    public boolean isActive(String pattern) {
        return active.equals(pattern) || !active.isEmpty() && running.equals(pattern);
    }

    public long readyAt(String pattern) {
        Cooldown cooldown = cooldowns.get(pattern);
        return cooldown == null ? 0L : cooldown.readyAt();
    }

    public Cooldown cooldown(String pattern) {
        return cooldowns.getOrDefault(pattern, new Cooldown(0L, 0));
    }

    /** Saved with the player (and copied on death): only the recharges. */
    public static final MapCodec<TrimState> SAVE_CODEC = Codec.unboundedMap(Codec.STRING, Cooldown.CODEC)
            .xmap(map -> {
                TrimState state = new TrimState();
                state.cooldowns.putAll(map);
                return state;
            }, state -> Map.copyOf(state.cooldowns))
            .fieldOf("cooldowns");

    public static final StreamCodec<ByteBuf, TrimState> STREAM_CODEC = StreamCodec.of(
            (buf, state) -> {
                FriendlyByteBuf out = new FriendlyByteBuf(buf);
                out.writeVarInt(state.cooldowns.size());
                state.cooldowns.forEach((pattern, cooldown) -> {
                    out.writeUtf(pattern);
                    out.writeVarLong(cooldown.readyAt());
                    out.writeVarInt(cooldown.total());
                });
                out.writeUtf(state.active);
                out.writeUtf(state.running);
                out.writeVarLong(state.activeStart);
                out.writeVarLong(state.activeEnd);
                out.writeVarLong(state.warmupEnd);
            },
            buf -> {
                FriendlyByteBuf in = new FriendlyByteBuf(buf);
                TrimState state = new TrimState();
                int size = in.readVarInt();
                for (int i = 0; i < size; i++) {
                    state.cooldowns.put(in.readUtf(), new Cooldown(in.readVarLong(), in.readVarInt()));
                }
                state.active = in.readUtf();
                state.running = in.readUtf();
                state.activeStart = in.readVarLong();
                state.activeEnd = in.readVarLong();
                state.warmupEnd = in.readVarLong();
                return state;
            });
}
