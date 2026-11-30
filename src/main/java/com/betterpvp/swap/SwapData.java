package com.betterpvp.swap;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * A player's Quick Swap state. Owned by the server; the open windows and the Reload Times are
 * synced to the owning player for the HUD.
 */
public final class SwapData {
    private static final int N = SwapPair.VALUES.length;

    /** Game time each pair's window was opened; -1 = no window open. Synced. */
    public final long[] openTick = new long[N];
    /** Game time each pair's Reload Time ends. Synced. */
    public final long[] reloadEnd = new long[N];
    /** Length of each pair's current Reload Time, for the HUD. Synced. */
    public final int[] reloadTotal = new int[N];

    /** Server only: attack charge of weapon A when the window opened (carried to weapon B). */
    public final float[] openCharge = new float[N];
    /** Server only: entity id hit by the opening (its i-frames are the ones the swap hit ignores); -1 = none. */
    public final int[] openTarget = new int[N];
    /** Server only: extra number about the opening (Meteoro: the Lunge level). */
    public final float[] openPower = new float[N];
    /** Server only: attack charge and tick of the player's last melee attack (Quebra-Guarda's shield disable). */
    public float lastAttackCharge;
    public long lastAttackTick = -1L;
    /** Server only: game time of the last swap effect (one effect per minTicksBetweenEffects). */
    public long lastEffect = Long.MIN_VALUE / 2;
    /** Server only: the main-hand item at the end of the last tick (to spot a swap in the same tick as an attack). */
    public ItemStack lastTickMainHand = ItemStack.EMPTY;

    /** Server only: the swap hit in progress (set on the attack, used by the damage events of that same hit). */
    public SwapPair pendingPair;
    public int pendingTarget = -1;
    public long pendingTick = -1L;
    public boolean pendingEffect;
    /** Ticks between the opening and the swap hit. */
    public int pendingElapsed;
    /** The opening's extra number ({@link #openPower}). */
    public float pendingPower;

    public SwapData() {
        java.util.Arrays.fill(this.openTick, -1L);
        java.util.Arrays.fill(this.openTarget, -1);
    }

    public boolean isReloading(SwapPair pair, long now) {
        return now < this.reloadEnd[pair.ordinal()];
    }

    public boolean isOpen(SwapPair pair, long now, int window) {
        long opened = this.openTick[pair.ordinal()];
        return opened >= 0L && now - opened <= window;
    }

    public static final StreamCodec<ByteBuf, SwapData> STREAM_CODEC = StreamCodec.of(
            (buf, data) -> {
                FriendlyByteBuf out = new FriendlyByteBuf(buf);
                out.writeVarInt(N);
                for (int i = 0; i < N; i++) {
                    out.writeLong(data.openTick[i]);
                    out.writeVarLong(data.reloadEnd[i]);
                    out.writeVarInt(data.reloadTotal[i]);
                }
            },
            buf -> {
                FriendlyByteBuf in = new FriendlyByteBuf(buf);
                SwapData data = new SwapData();
                int count = in.readVarInt();
                for (int i = 0; i < count; i++) {
                    long open = in.readLong();
                    long end = in.readVarLong();
                    int total = in.readVarInt();
                    if (i < N) {
                        data.openTick[i] = open;
                        data.reloadEnd[i] = end;
                        data.reloadTotal[i] = total;
                    }
                }
                return data;
            });
}
