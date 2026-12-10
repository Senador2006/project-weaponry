package com.betterpvp.combat;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * A player's dagger stealth (Furtividade, v0.3.0 Etapa B). Owned by the server and synced to
 * everyone: other clients hide the player while it is {@link Phase#ACTIVE} and play the stealth
 * pose while it charges; the owner draws the charge bar.
 */
public final class StealthData {
    public enum Phase {
        /** Nothing going on. */
        IDLE,
        /** Crouching with a dagger: the bar fills; at the end the player vanishes. */
        CHARGING,
        /** Invisible. */
        ACTIVE,
        /** Reload Time after the stealth ended. */
        RELOAD
    }

    public Phase phase = Phase.IDLE;
    /** Game time the current phase started. */
    public long since;
    /** Length of the current phase in ticks (charge time, maximum stealth time or Reload Time). */
    public int length = 1;

    // ---- server only
    /** Ticks counted in the current phase (the server's clock for the phase; {@link #since} is for the HUD). */
    public int ticks;
    /** Hotbar slot the dagger was in when the charge started: switching items breaks the stealth. */
    public int slot = -1;
    /** Blocks walked since the last footstep sound / since the last trail particles. */
    public double stepDistance;
    public double trailDistance;
    /** Game time of the attack that came out of stealth (Emboscada: that attack is a crit). */
    public long ambushTick = -1L;
    /** The invisibility came from Passo das Sombras (Main-gauche perk): it doesn't need crouching. */
    public boolean shadow;

    // ---- synced
    /**
     * The invisibility came from the Silêncio Absoluto trim combination (v1.3.1): it lasts its time
     * whatever the player does (attacking, being hit, switching items), leaves no trail, and has no
     * stalking pose nor Reload Time. Glowing still reveals the player.
     */
    public boolean unbreakable;

    public boolean is(Phase phase) {
        return this.phase == phase;
    }

    /** 0..1 through the current phase. */
    public float progress(long now, float partialTick) {
        return Math.clamp((now - since + partialTick) / Math.max(1, length), 0.0F, 1.0F);
    }

    public static final StreamCodec<ByteBuf, StealthData> STREAM_CODEC = StreamCodec.of(
            (buf, data) -> {
                FriendlyByteBuf out = new FriendlyByteBuf(buf);
                out.writeEnum(data.phase);
                out.writeVarLong(data.since);
                out.writeVarInt(data.length);
                out.writeBoolean(data.unbreakable);
            },
            buf -> {
                FriendlyByteBuf in = new FriendlyByteBuf(buf);
                StealthData data = new StealthData();
                data.phase = in.readEnum(Phase.class);
                data.since = in.readVarLong();
                data.length = in.readVarInt();
                data.unbreakable = in.readBoolean();
                return data;
            });
}
