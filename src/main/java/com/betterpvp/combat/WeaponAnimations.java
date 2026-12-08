package com.betterpvp.combat;

import com.betterpvp.BetterPvP;

import net.minecraft.resources.Identifier;

/**
 * Animation ids (files in assets/betterpvp/player_animations/). Kept in common code so the
 * server can tell clients which animation to play without loading client classes.
 */
public final class WeaponAnimations {
    public static final Identifier STAB = id("stab");
    public static final Identifier PARRY = id("parry");
    public static final Identifier HEAVY_CHARGE = id("heavy_charge");
    public static final Identifier HEAVY_SWING = id("heavy_swing");
    /** Dagger: crouched stalking pose while the stealth charges and while invisible (held). */
    public static final Identifier DAGGER_STEALTH = id("dagger_stealth");
    /** Scythe: right click uppercut, a rising hook from low behind to high in front. */
    public static final Identifier SCYTHE_UPPERCUT = id("scythe_uppercut");
    /** Glove: right click Soco Pesado, a wound-up straight right. */
    public static final Identifier GLOVE_HEAVY = id("glove_heavy");
    /** Lâmina do Abismo: Giro charge (G held), the 360° cut on release, and the roar when the Fúria starts. */
    public static final Identifier ABYSS_BLADE_CHARGE = id("abyss_blade_charge");
    public static final Identifier ABYSS_BLADE_SPIN = id("abyss_blade_spin");
    public static final Identifier ABYSS_BLADE_FURY = id("abyss_blade_fury");
    /** Rompe-Terra: the great axe raised overhead (G held) and the Terremoto's slam into the ground on release. */
    public static final Identifier EARTHBREAKER_CHARGE = id("earthbreaker_charge");
    public static final Identifier EARTHBREAKER_QUAKE = id("earthbreaker_quake");
    /** Martelo do Trovão: the hammer raised to the sky while the Ira do Trovão charges (for now the Rompe-Terra's raise). */
    public static final Identifier THUNDER_HAMMER_CHARGE = EARTHBREAKER_CHARGE;
    // Sword finisher cutscene
    public static final Identifier FINISHER_STANCE = id("finisher_stance");
    public static final Identifier FINISHER_READY = id("finisher_ready");
    public static final Identifier FINISHER_LEAP = id("finisher_leap");
    // Dual wield finisher cutscene
    public static final Identifier FINISHER_DUAL_READY = id("finisher_dual_ready");
    public static final Identifier FINISHER_DUAL_BARRAGE = id("finisher_dual_barrage");
    public static final Identifier FINISHER_DUAL_CROSS = id("finisher_dual_cross");
    public static final Identifier FINISHER_DUAL_END = id("finisher_dual_end");
    // Axe finisher cutscene
    public static final Identifier FINISHER_AXE_CROUCH = id("finisher_axe_crouch");
    public static final Identifier FINISHER_AXE_RAISE = id("finisher_axe_raise");
    public static final Identifier FINISHER_AXE_SLAM = id("finisher_axe_slam");
    // Mace finisher cutscene (the slam reuses the axe's)
    public static final Identifier FINISHER_MACE_FALL = id("finisher_mace_fall");
    // Bow / CartPvP finisher cutscenes
    public static final Identifier FINISHER_BOW_DRAW = id("finisher_bow_draw");
    // Trident finisher cutscene
    public static final Identifier FINISHER_TRIDENT_PULL = id("finisher_trident_pull");
    public static final Identifier FINISHER_TRIDENT_LETGO = id("finisher_trident_letgo");
    public static final Identifier FINISHER_TRIDENT_CATCH = id("finisher_trident_catch");
    // Crossbow finisher cutscene
    public static final Identifier FINISHER_CROSSBOW_AIM = id("finisher_crossbow_aim");
    public static final Identifier FINISHER_CROSSBOW_RELOAD = id("finisher_crossbow_reload");
    // Spear finisher cutscene
    public static final Identifier FINISHER_SPEAR_CHARGE = id("finisher_spear_charge");
    public static final Identifier FINISHER_SPEAR_THRUST = id("finisher_spear_thrust");
    public static final Identifier FINISHER_SPEAR_POSE = id("finisher_spear_pose");
    // Sword stab finisher cutscene
    public static final Identifier FINISHER_STAB_WALK = id("finisher_stab_walk");
    public static final Identifier FINISHER_STAB_PLUNGE = id("finisher_stab_plunge");
    public static final Identifier FINISHER_STAB_PULL = id("finisher_stab_pull");
    // Mace chain finisher cutscene (the slam reuses the axe's)
    public static final Identifier FINISHER_MACE_RAISE = id("finisher_mace_raise");
    // Dupla finishers: Guardiao (sword + shield) and Muralha (axe + shield)
    public static final Identifier FINISHER_GUARDIAN_GUARD = id("finisher_guardian_guard");
    public static final Identifier FINISHER_GUARDIAN_BASH = id("finisher_guardian_bash");
    public static final Identifier FINISHER_GUARDIAN_RIPOSTE = id("finisher_guardian_riposte");
    public static final Identifier FINISHER_BULWARK_CHARGE = id("finisher_bulwark_charge");
    public static final Identifier FINISHER_BULWARK_RAISE = id("finisher_bulwark_raise");
    public static final Identifier FINISHER_BULWARK_CHOP = id("finisher_bulwark_chop");
    // Dagger finisher cutscene
    public static final Identifier FINISHER_DAGGER_SNEAK = id("finisher_dagger_sneak");
    public static final Identifier FINISHER_DAGGER_STAB = id("finisher_dagger_stab");
    // Scythe finisher cutscene (the hook reuses scythe_uppercut)
    public static final Identifier FINISHER_SCYTHE_LIFT = id("finisher_scythe_lift");
    public static final Identifier FINISHER_SCYTHE_SLAM = id("finisher_scythe_slam");
    // Glove finisher cutscene
    public static final Identifier FINISHER_GLOVE_BARRAGE = id("finisher_glove_barrage");
    public static final Identifier FINISHER_GLOVE_FINAL = id("finisher_glove_final");
    // Katana, Bastão and Katana Atômica (v1.2.0, tools/animations/samurai.py)
    public static final Identifier KATANA_SLASH = id("katana_slash");
    public static final Identifier STAFF_SWEEP = id("staff_sweep");
    public static final Identifier ATOMIC_SLASH = id("atomic_slash");
    public static final Identifier ATOMIC_RETURN = id("atomic_return");
    /** Corte Duplo that missed: from the slash's held pose back to holding (no way back). */
    public static final Identifier ATOMIC_MISS = id("atomic_miss");
    // Katana finisher cutscene: the step through, the wait with the blade out, the blade back in its sheath
    public static final Identifier FINISHER_KATANA_THROUGH = id("finisher_katana_through");
    public static final Identifier FINISHER_KATANA_WAIT = id("finisher_katana_wait");
    public static final Identifier FINISHER_KATANA_SHEATHE = id("finisher_katana_sheathe");
    // Staff finisher cutscene: the strikes on the body, then the sweep that sends it away
    public static final Identifier FINISHER_STAFF_STRIKES = id("finisher_staff_strikes");
    public static final Identifier FINISHER_STAFF_SWEEP = id("finisher_staff_sweep");
    /** Trims for the Win (v1.3.0, tools/animations/trim.py): both hands pushed out when a trim ability goes off. */
    public static final Identifier TRIM_CAST = id("trim_cast");

    /**
     * The heavy attack charge for what {@code player} holds (the Lâmina do Abismo has its own Giro,
     * the Rompe-Terra its Terremoto).
     */
    public static Identifier heavyCharge(net.minecraft.world.entity.player.Player player) {
        return AbyssBlade.holds(player) ? ABYSS_BLADE_CHARGE : Earthbreaker.holds(player) ? EARTHBREAKER_CHARGE : HEAVY_CHARGE;
    }

    public static Identifier heavySwing(net.minecraft.world.entity.player.Player player) {
        return AbyssBlade.holds(player) ? ABYSS_BLADE_SPIN : Earthbreaker.holds(player) ? EARTHBREAKER_QUAKE : HEAVY_SWING;
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(BetterPvP.MODID, path);
    }

    private WeaponAnimations() {}
}
