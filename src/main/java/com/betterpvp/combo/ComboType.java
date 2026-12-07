package com.betterpvp.combo;

/**
 * The combos from docs/DESIGN.md §6. Defaults here are the design values; every number is
 * also in the server config (combos.&lt;name&gt;).
 *
 * <ul>
 * <li>interruptible: taking damage (or a missed arrow) resets the counter; otherwise only the window does.</li>
 * <li>window: max ticks between two hits before the counter resets.</li>
 * <li>perkTicks: how long the perk lasts (for charge-based perks, the safety timeout).</li>
 * <li>perkCharges: 0 = timed perk; &gt;0 = the perk ends after that many uses.</li>
 * <li>reloadTicks: cooldown after the perk ends, before the counter can start again.</li>
 * </ul>
 */
public enum ComboType {
    SWORD("sword", true, 5, 60, 200, 0, 600, 0xFF6EC8FF),
    DUAL("dualWield", true, 7, 60, 100, 0, 1200, 0xFF9E7BFF),
    MACE("mace", false, 3, 120, 400, 0, 800, 0xFFB07A4A),
    AXE("axe", false, 3, 160, 200, 0, 600, 0xFFE0563C),
    BOW("bow", true, 7, 60, 300, 0, 800, 0xFF7FD957),
    CART("cartPvp", false, 3, 300, 600, 1, 800, 0xFFFF8A2A),
    CROSSBOW("crossbow", true, 10, 60, 1200, 3, 900, 0xFFE8D25A),
    TRIDENT("trident", false, 5, 200, 600, 1, 900, 0xFF45D6C8),
    /** Spear "Perfuração": charge (kinetic) hits while flying with an elytra. Perk: wider charge hit area. */
    SPEAR_PIERCE("spearPierce", false, 5, 400, 200, 0, 600, 0xFFC9A8FF),
    /** Spear "Lunge": lunges (jabs with the Lunge enchantment). Perk: no jab cooldown. */
    SPEAR_LUNGE("spearLunge", true, 5, 120, 200, 0, 800, 0xFF7FE0FF),
    /** Dupla "Guardião" (sword + shield): counter-attacks (a stab right after blocking). Perk: blocked hits reflect damage. */
    GUARDIAN("guardian", true, 4, 120, 200, 0, 800, 0xFF6FA8DC),
    /** Dupla "Muralha" (axe + shield): heavy attacks charged behind the shield. Perk: the release is a shield charge. */
    BULWARK("bulwark", false, 3, 160, 200, 0, 800, 0xFFB5651D),
    /**
     * Dagger "Golpe Mortal" (v0.3.0): hits in the target's back. Perk: the next dagger hit in the
     * back takes half the target's current health (a third from the front); the perk stays on for
     * its whole time after that so the finisher can come out.
     */
    DAGGER("dagger", false, 3, 200, 300, 0, 900, 0xFF8E5CD9),
    /**
     * Dupla "Main-gauche" (sword + dagger in the off hand): Fintas (a full-strength sword hit, then
     * a stab on the same target). Perk "Passo das Sombras": every Finta makes the player vanish.
     */
    MAIN_GAUCHE("mainGauche", false, 4, 200, 200, 0, 900, 0xFFB8C4D6),
    /** Dupla "Gêmeas" (a dagger in each hand): hits in the back. Perk: hits in the back apply Sangramento. */
    TWINS("twins", true, 5, 100, 200, 0, 900, 0xFFC8283C),
    /**
     * Scythe "Colheita" (v0.3.0): hits with the scythe, uppercuts too. Perk (one use, 10 s at
     * most): the next scythe hit makes the target bleed.
     */
    SCYTHE("scythe", true, 5, 60, 200, 1, 600, 0xFFB3262E),
    /**
     * Glove "Barragem" (v0.3.0): punches, the Soco Pesado too. Perk (one use, 10 s at most): the
     * next punch that lands unleashes a barrage.
     */
    GLOVE("glove", true, 7, 60, 200, 1, 800, 0xFFE8A33C),
    /**
     * Dupla "Brigão" (glove + shield, v0.3.0): Socos Pesados that land right after blocking. Perk:
     * the Soco Pesado goes through a raised shield and disables it.
     */
    BRAWLER("brawler", true, 5, 200, 200, 0, 800, 0xFFD9822B),
    /**
     * Dupla "Gladiador" (sword + trident in the off hand, 0.3.0): Arpões (a sword hit on the target
     * the trident's Pull dragged in). Perk "Maré": the trident is back in the hand when it pulls and
     * the Arpão doesn't reload.
     */
    GLADIATOR("gladiator", false, 3, 300, 200, 0, 800, 0xFF2FB8A0),
    /**
     * Tridente de Sangue "Sangria" (v0.4.0): melee hits and thrown hits (a throw that pulls counts
     * once) with the blood trident; taking damage or a throw that misses resets it. Perk (one use,
     * 15 s at most): the next hit steals max hearts from the target for 30 s and makes it bleed.
     * No finisher.
     */
    BLOOD_TRIDENT("bloodTrident", true, 3, 200, 300, 1, 900, 0xFFC0102C),
    /**
     * Lâmina do Abismo "Massacre" (v0.4.0): swings that land (one per swing however many it hits;
     * the Giro counts 2). Not interruptible. Perk "Fúria" (10 s): more damage, no knockback, life
     * steal, no Slowness; then the Exaustão.
     */
    ABYSS_BLADE("abyssBlade", false, 4, 160, 200, 0, 1200, 0xFF8A0A0A),
    /**
     * Ceifadora "Juízo" (v0.4.0): hits with the Ceifadora (swings, sweeps and uppercuts, 1 each);
     * taking damage resets it. Perk (one use, 15 s at most): the next uppercut throws the Corte
     * Ceifador, which steals the buffs of whoever it crosses and inverts them. No finisher.
     */
    REAPER("reaper", true, 3, 200, 300, 1, 900, 0xFF6A1FB0),
    /**
     * Rompe-Terra "Tremor" (v0.4.0): hits that land with the Rompe-Terra; a Terremoto that hits
     * anyone counts 2. Not interruptible. Perk "Abalo" (one use, 15 s at most): the next Terremoto
     * reaches twice as far and stuns everyone it hits. No finisher.
     */
    EARTHBREAKER("earthbreaker", false, 3, 200, 300, 1, 900, 0xFFE08A1E),
    /**
     * Martelo do Trovão "Tempestade" (v0.4.0): hits with the hammer (smash attacks too) and Raios
     * that strike, 1 each. Not interruptible. Perk "Ira do Trovão" (one use, 15 s at most): the next
     * Raio charges and calls a barrage of bolts that follows the target. No finisher.
     */
    THUNDER_HAMMER("thunderHammer", false, 5, 200, 300, 1, 900, 0xFF5AC8FF),
    /**
     * Besta Sônica "Eco" (v0.4.0): arrows and sonic waves from it that hit (a wave counts once
     * however many it crosses); taking damage or a missed arrow resets it. Perk (one use, 15 s at
     * most): the next shot fires three waves in a fan. No finisher.
     */
    SONIC_CROSSBOW("sonicCrossbow", true, 5, 200, 300, 1, 900, 0xFF1FB5B0),
    /**
     * Alabarda do Dragão "Revoada" (v0.4.0): any hit with it that lands (jabs, charge hits). Not
     * interruptible. Perk "Asas do Dragão" (40 s): elytra wings over the armor, a glide that keeps
     * its speed and a Dash that shoots forward while gliding. No finisher.
     */
    DRAGON_HALBERD("dragonHalberd", false, 5, 300, 800, 0, 1200, 0xFFB040E0),
    /**
     * Katana "Iaido" (v1.2.0): hits and slashes with the katana. Perk (10 s): the slash recharges in
     * half the time. Its finisher waits for the blade to go back into the sheath.
     */
    KATANA("katana", true, 5, 60, 200, 0, 900, 0xFFE8E4DA),
    /**
     * Staff "Dispersão" (v1.2.0): hits and sweeps with the staff. Perk (one use, 10 s at most): the
     * next sweep knocks raised shields down for 2 s and pushes twice as hard.
     */
    STAFF("staff", true, 5, 60, 200, 1, 800, 0xFF9CC76A),
    /**
     * Katana Atômica "Átomo" (v1.2.0): hits and double slashes with it. Perk (one use, 10 s at most):
     * the next double slash that lands opens the circle of cuts. No finisher.
     */
    ATOMIC("atomicKatana", true, 5, 60, 200, 1, 900, 0xFF7FE8FF);

    /** The dupla combos (shown with their name on the HUD). */
    public boolean isDupla() {
        return this == DUAL || this == GUARDIAN || this == BULWARK || this == MAIN_GAUCHE || this == TWINS || this == BRAWLER || this == GLADIATOR;
    }

    public final String configName;
    public final boolean interruptible;
    public final int defaultHits;
    public final int defaultWindow;
    public final int defaultPerkTicks;
    public final int defaultPerkCharges;
    public final int defaultReload;
    /** HUD color (ARGB). */
    public final int color;

    ComboType(String configName, boolean interruptible, int hits, int window, int perkTicks, int perkCharges, int reload, int color) {
        this.configName = configName;
        this.interruptible = interruptible;
        this.defaultHits = hits;
        this.defaultWindow = window;
        this.defaultPerkTicks = perkTicks;
        this.defaultPerkCharges = perkCharges;
        this.defaultReload = reload;
        this.color = color;
    }

    public static final ComboType[] VALUES = values();
}
