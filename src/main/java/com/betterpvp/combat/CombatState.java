package com.betterpvp.combat;

/**
 * Per-player weapon state, kept on both sides as a non-serialized attachment.
 */
public final class CombatState {
    // ---- stab ----
    public long stabReadyAt;
    /** Server: true while the stab's damage is being dealt (Main-gauche tells stabs from swings). */
    public boolean stabbing;

    // ---- glove: Soco Pesado ----
    public long heavyPunchReadyAt;
    /** Server: a Soco Pesado hit is being dealt right now. */
    public boolean heavyPunching;
    /** Server: a punch of the Barragem perk is being dealt right now. */
    public boolean barraging;

    // ---- scythe uppercut ----
    public long uppercutReadyAt;
    /** Katana (v1.2.0): when the Corte is ready again; true while it deals its damage. */
    public long katanaSlashReadyAt;
    public boolean katanaSlashing;
    /** Bastão (v1.2.0): when the Varredura is ready again; true while it deals its damage. */
    public long staffSweepReadyAt;
    public boolean staffSweeping;
    /** Katana Atômica (v1.2.0): when the Corte duplo is ready again (set when the return ends). */
    public long atomicReadyAt;
    /** Katana Atômica: true while a double slash is under way (between the cut out and the return). */
    public boolean atomicSlashing;
    /** Server: an uppercut hit is being dealt right now. */
    public boolean uppercutting;
    /** Server: the last entity an uppercut launched, and when (Ceifa opens from it). */
    public int uppercutTarget = -1;
    public long uppercutTick = Long.MIN_VALUE / 2;
    /** Server: the Ceifa swap hit (target and tick): it counts as in the target's back. */
    public int reapTarget = -1;
    public long reapTick = Long.MIN_VALUE / 2;

    // ---- heavy attack ----
    /** Server: game time the charge started, or -1. */
    public long heavyChargeStart = -1;
    /** Client: whether the local player is charging, and for how many ticks. */
    public boolean heavyCharging;
    public int heavyChargeTicks;
    /** Server: ticks of the current charge spent with the shield up (Muralha). */
    public int heavyBlockTicks;

    // ---- shield (server): game time of the last melee hit blocked with a shield (Guardião's counter) ----
    public long lastBlockTick = Long.MIN_VALUE / 2;
    /** Server: a normal attack that is a Guardião counter-attack (its target and tick), until it lands. */
    public int counterTarget = -1;
    public long counterTick = -1L;

    // ---- dual wielding (client) ----
    /** The next left click hits with the off hand. */
    public boolean nextHitOffhand;

    // ---- spear (server): game time of the last lunge (Quick Swap openings) ----
    public long lastLunge = Long.MIN_VALUE / 2;

    // ---- mace chain (server): id of the thrown mace entity, or -1 ----
    public int maceChainId = -1;

    // ---- shield (server): the Disable enchantment already shortened the current cooldown ----
    public boolean shieldCooldownAdjusted;

    // ---- dagger (server): Golpe Mortal already used in the perk that ends at this game time ----
    public long deadlyStrikeSpentFor = -1L;

    // ---- Main-gauche (server) ----
    /** A full-strength sword swing (its target and tick), until it lands and exposes the target. */
    public int feintSwingTarget = -1;
    public long feintSwingTick = -1L;
    /** The target exposed to a Finta (-1 = none) and the last tick a stab on it is a Finta. */
    public int exposedTarget = -1;
    public long exposedUntil;

    // ---- Gladiador (server) ----
    /** The trident this player threw from the off hand (it comes back to the off hand), or -1. */
    public int gladiatorTrident = -1;
    /** Arpão: the target the Pull dragged in (-1 = none) and the last tick a sword hit on it is an Arpão. */
    public int harpoonTarget = -1;
    public long harpoonUntil;
    /** Arpão: game time its reload ends. */
    public long harpoonReadyAt;
    /** Arpão: the sword hit in progress (set on the attack, used by the crit and damage events of that hit). */
    public int harpoonHitTarget = -1;
    public long harpoonHitTick = -1L;

    // ---- server: damage multiplier applied to the attack currently being performed ----
    public float pendingDamageMultiplier = 1.0F;
    /** Lâmina do Abismo: attack strength (0-1) of the swing being performed, read before vanilla resets it. */
    public float swingStrength = 1.0F;
    /** Lâmina do Abismo: true while the extra targets of a sweep (or of the Giro) are being hit. */
    public boolean bladeSweeping;
    /** Rompe-Terra: true while the Terremoto is hitting everyone around (they count for the Tremor once, as 2). */
    public boolean quaking;
    /** Martelo do Trovão: true while the Ira do Trovão charges (no second Raio meanwhile). */
    public boolean thunderCharging;
    /** Besta Sônica: game time the next wave is ready; the tick of the last volley that became a wave. */
    public long sonicReadyAt;
    public long sonicShotTick = Long.MIN_VALUE / 2;
    /** Besta Sônica: the "wave ready" message was already shown for this recharge. */
    public boolean sonicReadyNoticed = true;
    /** Alabarda do Dragão: game time the Carga do Dragão started (-1 = not in one) and when it's ready again. */
    public long dragonChargeStart = -1;
    public long dragonChargeReadyAt;
    public boolean dragonReadyNoticed = true;
    /** Alabarda do Dragão: the burning trail, {x, y, z, game time it goes out}. */
    public final java.util.ArrayDeque<double[]> dragonTrail = new java.util.ArrayDeque<>();

    public boolean isServerCharging() {
        return heavyChargeStart >= 0;
    }
}
