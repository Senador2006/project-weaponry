package com.betterpvp.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server-side config (one file per world, synced to clients on join).
 * Feature toggles and balance values from docs/DESIGN.md. Clients read the synced
 * values to predict movement, so every value here must be safe to read on both sides.
 */
public final class ServerConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    // ---------------------------------------------------------------- features
    static {
        BUILDER.push("features");
    }

    public static final ModConfigSpec.BooleanValue WEAPONS_ENABLED = BUILDER
            .comment("Enable new weapon actions (sword stab, dual wielding, mace chain, axe heavy attack)")
            .define("weapons", true);

    public static final ModConfigSpec.BooleanValue MOVEMENT_ENABLED = BUILDER
            .comment("Enable movement abilities (dash, double jump, slide)")
            .define("movement", true);

    public static final ModConfigSpec.BooleanValue COMBOS_ENABLED = BUILDER
            .comment("Enable the combo system")
            .define("combos", true);

    public static final ModConfigSpec.BooleanValue FINISHERS_ENABLED = BUILDER
            .comment("Enable finishers")
            .define("finishers", true);

    // ---------------------------------------------------------------- movement
    static {
        BUILDER.pop();
        BUILDER.comment("Movement abilities. Times are in ticks (20 ticks = 1 second).").push("movement");
        BUILDER.push("dash");
    }

    public static final ModConfigSpec.DoubleValue DASH_DISTANCE = BUILDER
            .comment("Distance covered by a dash, in blocks")
            .defineInRange("distance", 4.0, 1.0, 16.0);

    public static final ModConfigSpec.IntValue DASH_DURATION = BUILDER
            .comment("How many ticks the dash lasts (shorter = snappier)")
            .defineInRange("durationTicks", 4, 1, 20);

    public static final ModConfigSpec.IntValue DASH_COOLDOWN = BUILDER
            .comment("Cooldown between dashes")
            .defineInRange("cooldownTicks", 60, 0, 1200);

    public static final ModConfigSpec.DoubleValue DASH_EXHAUSTION = BUILDER
            .comment("Food exhaustion per dash (sprint jump = 0.2)")
            .defineInRange("exhaustion", 0.5, 0.0, 10.0);

    static {
        BUILDER.pop();
        BUILDER.push("doubleJump");
    }

    public static final ModConfigSpec.DoubleValue DOUBLE_JUMP_STRENGTH = BUILDER
            .comment("Double jump strength, as a multiplier of the player's normal jump")
            .defineInRange("strength", 1.0, 0.1, 5.0);

    static {
        BUILDER.pop();
        BUILDER.push("slide");
    }

    public static final ModConfigSpec.IntValue SLIDE_DURATION = BUILDER
            .comment("How many ticks a slide lasts")
            .defineInRange("durationTicks", 15, 1, 100);

    public static final ModConfigSpec.IntValue SLIDE_COOLDOWN = BUILDER
            .comment("Cooldown after a slide ends")
            .defineInRange("cooldownTicks", 30, 0, 1200);

    public static final ModConfigSpec.DoubleValue SLIDE_START_SPEED = BUILDER
            .comment("Horizontal speed at the start of the slide, in blocks per tick (sprinting is ~0.28)")
            .defineInRange("startSpeed", 0.55, 0.05, 2.0);

    public static final ModConfigSpec.DoubleValue SLIDE_END_SPEED = BUILDER
            .comment("Horizontal speed at the end of the slide, in blocks per tick")
            .defineInRange("endSpeed", 0.25, 0.0, 2.0);

    static {
        BUILDER.pop();
    }

    public static final ModConfigSpec.BooleanValue STUN_BLOCKS_MOVEMENT = BUILDER
            .comment("Stunned (Quebra-Guarda, Arpão, Abalo) also blocks Dash, Double Jump and Slide, like Entangled and Sticky")
            .define("stunBlocksMovement", true);

    // ---------------------------------------------------------------- weapons
    static {
        BUILDER.pop();
        BUILDER.comment("Weapon actions. Times are in ticks (20 ticks = 1 second).").push("weapons");
        BUILDER.push("stab");
    }

    public static final ModConfigSpec.DoubleValue STAB_DAMAGE = BUILDER
            .comment("Stab damage as a fraction of the sword's attack damage (1.0 = a full-strength hit; ignores the attack cooldown)")
            .defineInRange("damageMultiplier", 1.0, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue STAB_REACH_BONUS = BUILDER
            .comment("Extra reach of the stab over a normal attack, in blocks")
            .defineInRange("reachBonus", 1.0, 0.0, 5.0);

    public static final ModConfigSpec.IntValue STAB_COOLDOWN = BUILDER
            .comment("Cooldown between stabs")
            .defineInRange("cooldownTicks", 20, 0, 1200);

    public static final ModConfigSpec.DoubleValue STAB_KNOCKBACK = BUILDER
            .comment("Extra knockback of the stab, on top of the normal hit knockback (a sprint hit adds 0.5)")
            .defineInRange("knockback", 0.5, 0.0, 3.0);

    static {
        BUILDER.pop();
        BUILDER.push("dualWield");
    }

    public static final ModConfigSpec.DoubleValue DUAL_WIELD_ATTACK_SPEED = BUILDER
            .comment("Attack speed bonus while holding a sword in each hand (0.25 = +25%)")
            .defineInRange("attackSpeedBonus", 0.25, 0.0, 5.0);

    static {
        BUILDER.pop();
        BUILDER.push("heavyAttack");
    }

    public static final ModConfigSpec.IntValue HEAVY_CHARGE_TICKS = BUILDER
            .comment("Ticks to fully charge the axe heavy attack")
            .defineInRange("chargeTicks", 30, 1, 200);

    public static final ModConfigSpec.DoubleValue HEAVY_MIN_CHARGE = BUILDER
            .comment("Minimum charge (0-1) for the attack to fire; releasing earlier cancels it")
            .defineInRange("minimumCharge", 0.5, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue HEAVY_MIN_MULTIPLIER = BUILDER
            .comment("Damage multiplier at the minimum charge (a vanilla critical hit is 1.5). Heavy attacks never crit on top of this.")
            .defineInRange("minDamageMultiplier", 1.6, 1.0, 10.0);

    public static final ModConfigSpec.DoubleValue HEAVY_MAX_MULTIPLIER = BUILDER
            .comment("Damage multiplier at full charge (scales linearly from minDamageMultiplier)")
            .defineInRange("maxDamageMultiplier", 2.0, 1.0, 10.0);

    public static final ModConfigSpec.DoubleValue HEAVY_KNOCKBACK = BUILDER
            .comment("Extra knockback at full charge")
            .defineInRange("extraKnockback", 0.6, 0.0, 3.0);

    public static final ModConfigSpec.DoubleValue HEAVY_MOVE_SLOWDOWN = BUILDER
            .comment("Movement speed reduction while charging (0.65 = 65% slower)")
            .defineInRange("moveSlowdown", 0.65, 0.0, 1.0);

    static {
        BUILDER.pop();
        BUILDER.push("maceChain");
    }

    public static final ModConfigSpec.DoubleValue MACE_CHAIN_LENGTH = BUILDER
            .comment("How far the mace flies on its chain, in blocks")
            .defineInRange("length", 8.0, 2.0, 64.0);

    public static final ModConfigSpec.DoubleValue MACE_CHAIN_SPEED = BUILDER
            .comment("Flight speed of the thrown mace, in blocks per tick (it returns 40% faster)")
            .defineInRange("speed", 1.6, 0.2, 5.0);

    public static final ModConfigSpec.DoubleValue MACE_IMPACT_RADIUS = BUILDER
            .comment("Radius of the impact shockwave, in blocks")
            .defineInRange("impactRadius", 3.0, 0.5, 16.0);

    public static final ModConfigSpec.DoubleValue MACE_IMPACT_STRENGTH = BUILDER
            .comment("Push strength of the shockwave at its center (fades to half at the edge)")
            .defineInRange("impactStrength", 1.2, 0.0, 10.0);

    public static final ModConfigSpec.DoubleValue MACE_WIND_BURST_BONUS = BUILDER
            .comment("Extra push per level of Wind Burst on the mace (0.5 = +50% per level)")
            .defineInRange("windBurstBonusPerLevel", 0.5, 0.0, 5.0);

    public static final ModConfigSpec.IntValue MACE_COOLDOWN = BUILDER
            .comment("Cooldown after the mace returns to the hand")
            .defineInRange("cooldownTicks", 40, 0, 1200);

    // ---------------------------------------------------------------- duplas (two weapons held together)
    static {
        BUILDER.pop();
        BUILDER.comment("Duplas: a weapon in each hand. Their combos are in combos.guardian / combos.bulwark.").push("guardian");
    }

    public static final ModConfigSpec.IntValue GUARDIAN_COUNTER_WINDOW = BUILDER
            .comment("Guardião (sword + shield): ticks after blocking a melee hit in which a stab is a counter-attack (crit, no cooldown)")
            .defineInRange("counterWindowTicks", 10, 1, 100);

    public static final ModConfigSpec.DoubleValue GUARDIAN_COUNTER_MULTIPLIER = BUILDER
            .comment("Damage multiplier of the counter-attack (a crit is 1.5)")
            .defineInRange("counterMultiplier", 1.5, 1.0, 5.0);

    public static final ModConfigSpec.DoubleValue GUARDIAN_REFLECT = BUILDER
            .comment("Guardião perk: fraction of a blocked melee hit's damage dealt back to the attacker")
            .defineInRange("reflect", 0.3, 0.0, 2.0);

    static {
        BUILDER.pop();
        BUILDER.push("bulwark");
    }

    public static final ModConfigSpec.DoubleValue BULWARK_CHARGE_SPEED = BUILDER
            .comment("Muralha perk: speed of the shield charge, in blocks per tick (about 3 blocks at 1.1)")
            .defineInRange("chargeSpeed", 1.1, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue BULWARK_CHARGE_REACH = BUILDER
            .comment("Muralha perk: how far ahead the shield charge pushes and disables shields, in blocks")
            .defineInRange("chargeReach", 3.5, 0.5, 10.0);

    static {
        BUILDER.pop();
        BUILDER.comment("Main-gauche (sword + dagger in the off hand). Its combo is in combos.mainGauche.").push("mainGauche");
    }

    public static final ModConfigSpec.IntValue MAIN_GAUCHE_FEINT_WINDOW = BUILDER
            .comment("Finta: ticks after a full-strength sword hit in which a stab on that target is a Finta (counts as in the back)")
            .defineInRange("feintWindowTicks", 30, 1, 200);

    public static final ModConfigSpec.IntValue MAIN_GAUCHE_VANISH_TICKS = BUILDER
            .comment("Perk (Passo das Sombras): how long a Finta keeps the player invisible, with no need to crouch")
            .defineInRange("vanishTicks", 40, 1, 400);

    static {
        BUILDER.pop();
        BUILDER.comment("Gêmeas (a dagger in each hand). Its combo is in combos.twins.").push("twins");
    }

    public static final ModConfigSpec.IntValue TWINS_STEALTH_CHARGE_TICKS = BUILDER
            .comment("Stealth charge with Gêmeas set up (dagger.stealthChargeTicks without it)")
            .defineInRange("stealthChargeTicks", 40, 1, 1200);

    static {
        BUILDER.pop();
        BUILDER.comment("Sangramento (bleeding effect): damage over time that ignores armor; re-applying only renews it.").push("bleeding");
    }

    public static final ModConfigSpec.IntValue BLEEDING_INTERVAL = BUILDER
            .comment("Ticks between two bleeding damage ticks")
            .defineInRange("intervalTicks", 30, 1, 200);

    public static final ModConfigSpec.DoubleValue BLEEDING_DAMAGE = BUILDER
            .comment("Damage per bleeding tick (ignores armor)")
            .defineInRange("damagePerTick", 1.0, 0.0, 20.0);

    public static final ModConfigSpec.IntValue BLEEDING_DURATION = BUILDER
            .comment("How long the bleeding lasts")
            .defineInRange("durationTicks", 200, 1, 6000);

    static {
        BUILDER.pop();
        BUILDER.comment("Bandagem (v0.3.0): stops the bleeding and heals.").push("bandage");
    }

    public static final ModConfigSpec.IntValue BANDAGE_USE_TICKS = BUILDER
            .comment("Ticks of standing still to wrap a bandage (moving cancels it)")
            .defineInRange("useTicks", 16, 1, 400);

    public static final ModConfigSpec.DoubleValue BANDAGE_HEAL = BUILDER
            .comment("Health a bandage restores (2 hearts = 4)")
            .defineInRange("heal", 4.0, 0.0, 40.0);

    static {
        BUILDER.pop();
        BUILDER.comment("Adaga (v0.3.0). Damage is at the iron tier; the other tiers add their material bonus like the sword.").push("dagger");
    }

    public static final ModConfigSpec.DoubleValue DAGGER_DAMAGE = BUILDER
            .comment("Attack damage of the iron dagger (sword: 6)")
            .defineInRange("damage", 4.0, 1.0, 50.0);

    public static final ModConfigSpec.DoubleValue DAGGER_ATTACK_SPEED = BUILDER
            .comment("Attacks per second (sword: 1.6)")
            .defineInRange("attackSpeed", 2.4, 0.5, 10.0);

    public static final ModConfigSpec.DoubleValue DAGGER_REACH = BUILDER
            .comment("Attack reach in blocks (sword: 3)")
            .defineInRange("attackReach", 2.5, 1.0, 6.0);

    public static final ModConfigSpec.IntValue DAGGER_IFRAME_TICKS = BUILDER
            .comment("Ticks a dagger hit leaves the target immune to more melee damage (vanilla: 10). Shorter so the fast swing keeps its damage")
            .defineInRange("iframeTicks", 6, 0, 10);

    public static final ModConfigSpec.IntValue STEALTH_CHARGE_TICKS = BUILDER
            .comment("Stealth: ticks crouching (not sprinting) with a dagger before the player turns invisible")
            .defineInRange("stealthChargeTicks", 60, 1, 1200);

    public static final ModConfigSpec.IntValue STEALTH_MAX_TICKS = BUILDER
            .comment("Stealth: longest time invisible")
            .defineInRange("stealthMaxTicks", 300, 1, 12000);

    public static final ModConfigSpec.IntValue STEALTH_RELOAD_TICKS = BUILDER
            .comment("Stealth: Reload Time after it ends, before charging again")
            .defineInRange("stealthReloadTicks", 200, 0, 12000);

    static {
        BUILDER.pop();
    }

    static {
        BUILDER.comment("Foice (v0.3.0). Damage is at the iron tier; the other tiers add their material bonus like the sword.").push("scythe");
    }

    public static final ModConfigSpec.DoubleValue SCYTHE_DAMAGE = BUILDER
            .comment("Attack damage of the iron scythe (sword: 6, axe: 9)")
            .defineInRange("damage", 7.5, 1.0, 50.0);

    public static final ModConfigSpec.DoubleValue SCYTHE_ATTACK_SPEED = BUILDER
            .comment("Attacks per second (sword: 1.6, axe: 0.9)")
            .defineInRange("attackSpeed", 1.2, 0.5, 10.0);

    public static final ModConfigSpec.DoubleValue SCYTHE_REACH = BUILDER
            .comment("Attack reach in blocks (sword: 3); the sweep also reaches this far")
            .defineInRange("attackReach", 3.5, 1.0, 6.0);

    public static final ModConfigSpec.DoubleValue SCYTHE_UPPERCUT_DAMAGE = BUILDER
            .comment("Uppercut damage as a fraction of a full-strength hit")
            .defineInRange("uppercutDamage", 1.10, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue SCYTHE_UPPERCUT_LAUNCH = BUILDER
            .comment("How high the uppercut throws the target, in blocks (+0.3 per level of the Uppercut enchantment)")
            .defineInRange("uppercutLaunch", 2.0, 0.0, 10.0);

    public static final ModConfigSpec.IntValue SCYTHE_UPPERCUT_COOLDOWN = BUILDER
            .comment("Cooldown between uppercuts")
            .defineInRange("uppercutCooldownTicks", 60, 0, 1200);

    public static final ModConfigSpec.IntValue SCYTHE_UPPERCUT_SHIELD_TICKS = BUILDER
            .comment("How long an uppercut into a raised shield keeps the shield down")
            .defineInRange("uppercutShieldTicks", 20, 0, 200);

    static {
        BUILDER.pop();
    }

    static {
        BUILDER.comment("Luva (v0.3.0). Damage is at the iron tier; the other tiers add their material bonus like the sword.").push("glove");
    }

    public static final ModConfigSpec.DoubleValue GLOVE_DAMAGE = BUILDER
            .comment("Attack damage of the iron glove (sword: 6)")
            .defineInRange("damage", 3.0, 1.0, 50.0);

    public static final ModConfigSpec.DoubleValue GLOVE_ATTACK_SPEED = BUILDER
            .comment("Punches per second (sword: 1.6)")
            .defineInRange("attackSpeed", 3.0, 0.5, 10.0);

    public static final ModConfigSpec.DoubleValue GLOVE_REACH = BUILDER
            .comment("Attack reach in blocks (sword: 3)")
            .defineInRange("attackReach", 2.5, 1.0, 6.0);

    public static final ModConfigSpec.IntValue GLOVE_IFRAME_TICKS = BUILDER
            .comment("Ticks a punch leaves the target immune to more melee damage (vanilla: 10)")
            .defineInRange("iframeTicks", 5, 0, 10);

    public static final ModConfigSpec.DoubleValue GLOVE_HEAVY_DAMAGE = BUILDER
            .comment("Soco Pesado (right click): damage as a fraction of a full-strength punch")
            .defineInRange("heavyDamage", 2.5, 0.0, 10.0);

    public static final ModConfigSpec.IntValue GLOVE_HEAVY_COOLDOWN = BUILDER
            .comment("Soco Pesado: cooldown")
            .defineInRange("heavyCooldownTicks", 40, 0, 1200);

    public static final ModConfigSpec.DoubleValue GLOVE_HEAVY_KNOCKBACK = BUILDER
            .comment("Soco Pesado: knockback strength (a sprint hit adds 0.5)")
            .defineInRange("heavyKnockback", 1.6, 0.0, 5.0);

    public static final ModConfigSpec.IntValue GLOVE_BARRAGE_HITS = BUILDER
            .comment("Barragem perk: punches in the barrage (over one second)")
            .defineInRange("barrageHits", 8, 1, 40);

    public static final ModConfigSpec.DoubleValue GLOVE_BARRAGE_DAMAGE = BUILDER
            .comment("Barragem perk: damage of each barrage punch as a fraction of a full punch (they ignore i-frames)")
            .defineInRange("barrageDamage", 0.30, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue GLOVE_BARRAGE_KNOCKBACK = BUILDER
            .comment("Barragem perk: knockback of each barrage punch, as a fraction of a normal hit's (low keeps the target in reach)")
            .defineInRange("barrageKnockback", 0.1, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue GLOVE_PERK_HEAVY_KNOCKBACK = BUILDER
            .comment("Barragem perk: the Soco Pesado's knockback while the perk is on, as a fraction of heavyKnockback",
                    "(so the barrage it starts doesn't send the target away)")
            .defineInRange("perkHeavyKnockback", 0.25, 0.0, 1.0);

    static {
        BUILDER.pop();
    }

    static {
        BUILDER.comment("Dupla Brigão (gloves + shield, v0.3.0). Its combo is in combos.brawler.").push("brawler");
    }

    public static final ModConfigSpec.IntValue BRAWLER_COUNTER_WINDOW = BUILDER
            .comment("Ticks after blocking a melee hit in which a Soco Pesado counts for the Brigão combo (blocking also clears its cooldown)")
            .defineInRange("counterWindowTicks", 40, 1, 200);

    public static final ModConfigSpec.IntValue BRAWLER_SHIELD_DISABLE = BUILDER
            .comment("Brigão perk: how long the Soco Pesado keeps the target's shield down")
            .defineInRange("shieldDisableTicks", 60, 0, 600);

    static {
        BUILDER.pop();
    }

    static {
        BUILDER.comment("Dupla Gladiador (sword + trident in the off hand, 0.3.0; was the Arpão swap). Its combo is in combos.gladiator.")
                .push("gladiator");
    }

    public static final ModConfigSpec.IntValue GLADIATOR_HARPOON_WINDOW = BUILDER
            .comment("Arpão: ticks after the off-hand trident's Pull in which a sword hit on the pulled target is an Arpão",
                    "(the pull itself takes about 10 ticks)")
            .defineInRange("harpoonWindowTicks", 30, 1, 200);

    public static final ModConfigSpec.IntValue GLADIATOR_HARPOON_STUN = BUILDER
            .comment("Arpão: how long the sword hit stuns the pulled target (it is also a crit)")
            .defineInRange("harpoonStunTicks", 15, 0, 200);

    public static final ModConfigSpec.IntValue GLADIATOR_HARPOON_RELOAD = BUILDER
            .comment("Arpão: ticks before the next one (the Maré perk skips it)")
            .defineInRange("harpoonReloadTicks", 100, 0, 1200);

    static {
        BUILDER.pop();
    }

    static {
        BUILDER.comment("Tridente de Sangue (v0.4.0). Its combo is in combos.bloodTrident; melee damage is 10 (trident 9).")
                .push("bloodTrident");
    }

    public static final ModConfigSpec.DoubleValue BLOOD_TRIDENT_THROWN_BONUS = BUILDER
            .comment("Extra damage of the thrown Tridente de Sangue over the vanilla trident's 8")
            .defineInRange("thrownDamageBonus", 2.0, 0.0, 100.0);

    public static final ModConfigSpec.IntValue BLOOD_TRIDENT_STOLEN_HEARTS = BUILDER
            .comment("Perk: max hearts the next hit steals from the target (the attacker gains them)")
            .defineInRange("stolenHearts", 3, 1, 10);

    public static final ModConfigSpec.IntValue BLOOD_TRIDENT_STEAL_TICKS = BUILDER
            .comment("Perk: how long the stolen hearts stay stolen")
            .defineInRange("stealTicks", 600, 20, 72000);

    static {
        BUILDER.pop();
        BUILDER.comment("Lâmina do Abismo (v0.4.0), two-handed greatsword: 13 damage, 0.7 attacks/s, 3.5 reach, -10% speed while held,",
                "guard blocks 60% from the front (projectiles 100%). Its combo (Massacre) is in combos.abyssBlade; the Fúria lasts its perkTicks.")
                .push("abyssBlade");
    }

    public static final ModConfigSpec.DoubleValue ABYSS_BLADE_SWEEP_ANGLE = BUILDER
            .comment("Width of the arc every swing hits, in degrees, centred on where the player looks (360 = all around)")
            .defineInRange("sweepAngle", 180.0, 0.0, 360.0);

    public static final ModConfigSpec.DoubleValue ABYSS_BLADE_LOW_HP_BONUS = BUILDER
            .comment("Sem Dor: extra damage at 10% health or less (0.5 = +50%), growing from 0 at full health")
            .defineInRange("maxLowHpBonus", 0.5, 0.0, 5.0);

    public static final ModConfigSpec.IntValue ABYSS_BLADE_SHIELD_DISABLE_TICKS = BUILDER
            .comment("A full-strength swing into a raised shield disables it this long (0 = never)")
            .defineInRange("fullSwingShieldTicks", 100, 0, 1200);

    public static final ModConfigSpec.DoubleValue ABYSS_BLADE_SPIN_RADIUS = BUILDER
            .comment("Giro (heavy attack on G): radius of the 360° cut, in blocks")
            .defineInRange("spinRadius", 4.0, 1.0, 10.0);

    public static final ModConfigSpec.DoubleValue ABYSS_BLADE_FURY_DAMAGE = BUILDER
            .comment("Fúria: extra damage (0.3 = +30%)")
            .defineInRange("furyDamage", 0.3, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue ABYSS_BLADE_FURY_LIFESTEAL = BUILDER
            .comment("Fúria: share of the damage dealt that heals the player (0.15 = 15%)")
            .defineInRange("furyLifesteal", 0.15, 0.0, 1.0);

    public static final ModConfigSpec.IntValue ABYSS_BLADE_EXHAUSTION_TICKS = BUILDER
            .comment("Exaustão after the Fúria: Weakness I and Slowness I for this long")
            .defineInRange("exhaustionTicks", 160, 0, 1200);

    public static final ModConfigSpec.IntValue ABYSS_BLADE_EXHAUSTION_FOOD = BUILDER
            .comment("Exaustão: hunger points lost when the Fúria ends (6 = 3 drumsticks)")
            .defineInRange("exhaustionFood", 6, 0, 20);

    static {
        BUILDER.pop();
        BUILDER.comment("Ceifadora (v0.4.0), an improved scythe: 10 damage, 1.2 attacks/s, 3.5 reach. Its combo (Juízo) is in combos.reaper;",
                "the perk throws the Corte Ceifador with the next uppercut. Which buff turns into which debuff is in",
                "data/<namespace>/reaper_inversion/*.json (datapacks can add effects from other mods).")
                .push("reaper");
    }

    public static final ModConfigSpec.IntValue REAPER_UPPERCUT_COOLDOWN = BUILDER
            .comment("Cooldown of the Ceifadora's uppercut (it makes the target bleed; the scythe's is scythe.uppercutCooldownTicks)")
            .defineInRange("uppercutCooldownTicks", 120, 0, 1200);

    public static final ModConfigSpec.DoubleValue REAPER_SLASH_RANGE = BUILDER
            .comment("Corte Ceifador: how far it flies, in blocks (it stops at a block)")
            .defineInRange("slashRange", 12.0, 1.0, 64.0);

    public static final ModConfigSpec.DoubleValue REAPER_SLASH_WIDTH = BUILDER
            .comment("Corte Ceifador: width, in blocks")
            .defineInRange("slashWidth", 3.0, 0.5, 10.0);

    public static final ModConfigSpec.DoubleValue REAPER_SLASH_DAMAGE = BUILDER
            .comment("Corte Ceifador: damage to everything it crosses")
            .defineInRange("slashDamage", 4.0, 0.0, 100.0);

    public static final ModConfigSpec.IntValue REAPER_STEAL_MAX_TICKS = BUILDER
            .comment("Longest a stolen buff lasts on the Ceifadora's holder (an 8 min potion stolen becomes this);",
                    "also the length of the inverted debuff when the buff never ended (beacons, /effect infinite)")
            .defineInRange("stealMaxTicks", 600, 20, 72000);

    public static final ModConfigSpec.IntValue REAPER_DEBUFF_EXTEND_TICKS = BUILDER
            .comment("Corte Ceifador: extra time for the debuffs the target already had (the inverted ones add up instead)")
            .defineInRange("debuffExtendTicks", 200, 0, 72000);

    static {
        BUILDER.pop();
        BUILDER.comment("Coroa (v0.4.0), a special head item: the bonuses come from the item, so milk doesn't take them",
                "and they end when it leaves the head.").push("crown");
    }

    public static final ModConfigSpec.IntValue CROWN_MAX_HEARTS = BUILDER
            .comment("Hearts in all while the crown is on the head (vanilla has 10)")
            .defineInRange("maxHearts", 20, 10, 100);

    public static final ModConfigSpec.IntValue CROWN_SPEED_LEVEL = BUILDER
            .comment("Permanent Speed level while worn (1 = Speed I, +20%; 0 = none)")
            .defineInRange("speedLevel", 1, 0, 5);

    public static final ModConfigSpec.IntValue CROWN_REFILL_COOLDOWN = BUILDER
            .comment("Putting the crown on fills the new hearts, but not again within this long after taking it off",
                    "(then it only gives back the health it took): swapping it can't be used to heal")
            .defineInRange("refillCooldownTicks", 600, 0, 72000);

    static {
        BUILDER.pop();
        BUILDER.comment("Rompe-Terra (v0.4.0), two-handed great axe: 12 damage, 0.8 attacks/s, disables shields like an axe.",
                "Its heavy attack (G) is the Terremoto; its combo (Tremor) is in combos.earthbreaker, the perk (Abalo) is the next Terremoto.")
                .push("earthbreaker");
    }

    public static final ModConfigSpec.DoubleValue EARTHBREAKER_ARMOR_IGNORE = BUILDER
            .comment("Share of the target's armor its hits ignore (0.25 = 25%)")
            .defineInRange("armorIgnore", 0.25, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue EARTHBREAKER_SPEED_PENALTY = BUILDER
            .comment("Movement speed lost while it's in the main hand (0.15 = -15%)")
            .defineInRange("speedPenalty", 0.15, 0.0, 0.9);

    public static final ModConfigSpec.DoubleValue EARTHBREAKER_DASH_COOLDOWN_MULTIPLIER = BUILDER
            .comment("The Dash's cooldown is multiplied by this while it's in the main hand")
            .defineInRange("dashCooldownMultiplier", 2.0, 1.0, 10.0);

    public static final ModConfigSpec.DoubleValue EARTHBREAKER_QUAKE_RADIUS = BUILDER
            .comment("Terremoto (heavy attack on G): radius around the player, in blocks")
            .defineInRange("quakeRadius", 3.0, 1.0, 16.0);

    public static final ModConfigSpec.DoubleValue EARTHBREAKER_QUAKE_LAUNCH = BUILDER
            .comment("Terremoto: upward speed given to everyone it hits (0.8 ~ 3 blocks high)")
            .defineInRange("quakeLaunch", 0.8, 0.0, 3.0);

    public static final ModConfigSpec.IntValue EARTHBREAKER_QUAKE_SHIELD_TICKS = BUILDER
            .comment("Terremoto at full charge: the shields of everyone in the area are disabled this long (0 = never)")
            .defineInRange("quakeShieldTicks", 100, 0, 1200);

    public static final ModConfigSpec.DoubleValue EARTHBREAKER_ABALO_RADIUS = BUILDER
            .comment("Abalo (the perk): the Terremoto's radius is multiplied by this")
            .defineInRange("abaloRadiusMultiplier", 2.0, 1.0, 5.0);

    public static final ModConfigSpec.IntValue EARTHBREAKER_ABALO_STUN_TICKS = BUILDER
            .comment("Abalo: everyone the Terremoto hits is stunned this long")
            .defineInRange("abaloStunTicks", 30, 0, 400);

    static {
        BUILDER.pop();
        BUILDER.comment("Martelo do Trovão (v0.4.0), a mace: 8 damage, 0.6 attacks/s, the mace's smash attack and enchantments.",
                "Its right click is the Raio (instead of the chain); its combo (Tempestade) is in combos.thunderHammer,",
                "the perk (Ira do Trovão) turns the next Raio into a barrage that follows the target.")
                .push("thunderHammer");
    }

    public static final ModConfigSpec.DoubleValue THUNDER_STRIKE_RANGE = BUILDER
            .comment("Raio: how far the target can be, in blocks (it needs a line of sight)")
            .defineInRange("strikeRange", 24.0, 2.0, 128.0);

    public static final ModConfigSpec.DoubleValue THUNDER_AIM_ANGLE = BUILDER
            .comment("Raio: aim help, in degrees: the target closest to the crosshair inside this cone is struck")
            .defineInRange("aimAngle", 5.0, 0.5, 45.0);

    public static final ModConfigSpec.DoubleValue THUNDER_STRIKE_DAMAGE = BUILDER
            .comment("Raio: damage (it goes through armor; Protection still reduces it; no fire, no mob conversion, no debuff)")
            .defineInRange("strikeDamage", 8.0, 0.0, 100.0);

    public static final ModConfigSpec.IntValue THUNDER_STRIKE_COOLDOWN = BUILDER
            .comment("Raio: cooldown after a strike (with no target in the crosshair it doesn't strike and doesn't start)")
            .defineInRange("strikeCooldownTicks", 80, 0, 12000);

    public static final ModConfigSpec.IntValue THUNDER_CHARGE_TICKS = BUILDER
            .comment("Ira do Trovão (the perk): how long the hammer charges before the barrage")
            .defineInRange("barrageChargeTicks", 20, 0, 200);

    public static final ModConfigSpec.IntValue THUNDER_BARRAGE_BOLTS = BUILDER
            .comment("Ira do Trovão: bolts in the barrage")
            .defineInRange("barrageBolts", 8, 1, 50);

    public static final ModConfigSpec.IntValue THUNDER_BARRAGE_INTERVAL = BUILDER
            .comment("Ira do Trovão: ticks between two bolts")
            .defineInRange("barrageIntervalTicks", 4, 1, 100);

    public static final ModConfigSpec.DoubleValue THUNDER_BARRAGE_DAMAGE = BUILDER
            .comment("Ira do Trovão: damage of each bolt (through armor and the target's hurt cooldown)")
            .defineInRange("barrageDamage", 5.0, 0.0, 100.0);

    public static final ModConfigSpec.DoubleValue THUNDER_BARRAGE_SPLASH = BUILDER
            .comment("Ira do Trovão: other enemies this close to where a bolt falls are struck too (0 = only the target)")
            .defineInRange("barrageSplashRadius", 2.0, 0.0, 8.0);

    public static final ModConfigSpec.DoubleValue THUNDER_BARRAGE_RANGE = BUILDER
            .comment("Ira do Trovão: the barrage ends if the target gets farther than this, in blocks")
            .defineInRange("barrageRange", 32.0, 2.0, 128.0);

    static {
        BUILDER.pop();
        BUILDER.comment("Besta Sônica (v0.4.0), a crossbow: every so often its shot is a sonic wave that goes through blocks",
                "and deals true damage. Its combo is in combos.sonicCrossbow; the perk fires three waves in a fan.")
                .push("sonicCrossbow");
    }

    public static final ModConfigSpec.DoubleValue SONIC_WAVE_RANGE = BUILDER
            .comment("Onda sônica: length, in blocks (it goes through blocks and enemies)")
            .defineInRange("waveRange", 20.0, 2.0, 64.0);

    public static final ModConfigSpec.DoubleValue SONIC_WAVE_DAMAGE = BUILDER
            .comment("Onda sônica: damage to everything it crosses (ignores armor, Protection and shields)")
            .defineInRange("waveDamage", 8.0, 0.0, 100.0);

    public static final ModConfigSpec.IntValue SONIC_WAVE_COOLDOWN = BUILDER
            .comment("Onda sônica: ticks until the next shot is a wave again (shots in between are normal arrows)")
            .defineInRange("waveCooldownTicks", 400, 0, 12000);

    public static final ModConfigSpec.DoubleValue SONIC_WAVE_KNOCKBACK = BUILDER
            .comment("Onda sônica: how hard it pushes (the Warden's is 2.5)")
            .defineInRange("waveKnockback", 2.5, 0.0, 10.0);

    public static final ModConfigSpec.DoubleValue SONIC_FAN_ANGLE = BUILDER
            .comment("Perk: angle between the three waves of the fan, in degrees")
            .defineInRange("fanAngle", 15.0, 1.0, 60.0);

    static {
        BUILDER.pop();
        BUILDER.comment("Alabarda do Dragão (v0.4.0), a spear made with the Dragon Egg: holding right click (the spear's charge)",
                "is the Carga do Dragão, much faster, in dragon fire, with a stronger Dash and Slide. Its combo is in combos.dragonHalberd;",
                "the perk (Asas do Dragão) gives elytra wings over the armor for its whole time.")
                .push("dragonHalberd");
    }

    public static final ModConfigSpec.IntValue DRAGON_CHARGE_MAX_TICKS = BUILDER
            .comment("Carga do Dragão: longest it lasts (it ends when the right click is let go, or in water)")
            .defineInRange("chargeMaxTicks", 200, 1, 1200);

    public static final ModConfigSpec.IntValue DRAGON_CHARGE_COOLDOWN = BUILDER
            .comment("Carga do Dragão: cooldown after it ends (the spear's normal charge still works meanwhile)")
            .defineInRange("chargeCooldownTicks", 100, 0, 12000);

    public static final ModConfigSpec.DoubleValue DRAGON_CHARGE_SPEED = BUILDER
            .comment("Carga do Dragão: extra movement speed (1.0 = +100%)")
            .defineInRange("chargeSpeedBonus", 1.0, 0.0, 3.0);

    public static final ModConfigSpec.DoubleValue DRAGON_CHARGE_MOVES = BUILDER
            .comment("Carga do Dragão: the Dash's distance and the Slide's speed are multiplied by this during it")
            .defineInRange("chargeMovesMultiplier", 1.6, 1.0, 5.0);

    public static final ModConfigSpec.DoubleValue DRAGON_CHARGE_MOVES_COOLDOWN = BUILDER
            .comment("Carga do Dragão: the Dash's and the Slide's cooldowns are multiplied by this during it")
            .defineInRange("chargeMovesCooldownMultiplier", 0.5, 0.0, 1.0);

    public static final ModConfigSpec.IntValue DRAGON_FIRE_TICKS = BUILDER
            .comment("Carga do Dragão: enemies that touch the holder or the trail burn this long")
            .defineInRange("fireTicks", 100, 0, 1200);

    public static final ModConfigSpec.DoubleValue DRAGON_WINGS_CRUISE = BUILDER
            .comment("Asas do Dragão (the perk): gliding is pushed forward up to this speed, in blocks per tick",
                    "(an elytra glide without fireworks is about 0.6-1.0)")
            .defineInRange("wingsCruiseSpeed", 1.2, 0.0, 4.0);

    public static final ModConfigSpec.DoubleValue DRAGON_WINGS_DASH = BUILDER
            .comment("Asas do Dragão: a Dash while gliding shoots the player forward at this speed, in blocks per tick (a firework is ~1.7)")
            .defineInRange("wingsDashSpeed", 3.2, 0.5, 8.0);

    public static final ModConfigSpec.IntValue DRAGON_WINGS_FALL_TICKS = BUILDER
            .comment("Asas do Dragão: Slow Falling given when the wings vanish in mid-air")
            .defineInRange("wingsSlowFallTicks", 120, 0, 1200);

    public static final ModConfigSpec.BooleanValue DRAGON_GLOWING = BUILDER
            .comment("The holder glows (seen through walls) while it's in the main hand: the strongest weapon is always visible")
            .define("glowing", true);

    static {
        BUILDER.pop();
        BUILDER.comment("Rules shared by every special item (v0.4.0): the seven weapons and the Coroa.").push("specialItems");
    }

    public static final ModConfigSpec.BooleanValue SPECIAL_ALWAYS_DROP = BUILDER
            .comment("Special items drop on death even with keepInventory (the rest of the inventory stays)")
            .define("alwaysDrop", true);

    public static final ModConfigSpec.BooleanValue SPECIAL_ANNOUNCE = BUILDER
            .comment("Tell the whole server when someone makes one at its altar and when someone kills a player carrying one")
            .define("announce", true);

    static {
        BUILDER.pop();
    }

    public static final ModConfigSpec.BooleanValue MOB_SPAWN_WEAPONS = BUILDER
            .comment("The dagger, the scythe and the glove join the mobs' spawn weapon lists (zombies, husks, zombie villagers,",
                    "piglins, zombified piglins, piglin brutes, wither skeletons, vindicators) as extra entries: vanilla weapons stay in the list")
            .define("mobSpawnWeapons", true);

    public static final ModConfigSpec.IntValue BACKSTAB_ANGLE = BUILDER
            .comment("Width of the cone behind a target that counts as \"in the back\", in degrees (uses the target's body, not its head)")
            .defineInRange("backstabAngle", 120, 10, 360);

    // ---------------------------------------------------------------- Samurais e Ninjas (v1.2.0)
    public static final ModConfigSpec.BooleanValue MOB_SPAWN_KATANA_STAFF = BUILDER
            .comment("The katana and the staff join the mobs' spawn weapon lists too (same weight as a sword; needs mobSpawnWeapons)")
            .define("mobSpawnKatanaStaff", true);

    public static final ModConfigSpec.IntValue THROW_DESPAWN_TICKS = BUILDER
            .comment("Kunai and shuriken: how long a thrown one waits on the ground to be picked up (an arrow: 1200)")
            .defineInRange("throwDespawnTicks", 1200, 20, 72000);

    public static final ModConfigSpec.DoubleValue THROW_DROP_BLOCKS = BUILDER
            .comment("Kunai and shuriken: with nothing to hit, they fall after flying this far (blocks)")
            .defineInRange("throwDropBlocks", 12.0, 2.0, 64.0);

    public static final ModConfigSpec.IntValue PAPER_THROWS = BUILDER
            .comment("Throwing papers: throws each paper lasts on a kunai or shuriken")
            .defineInRange("paperThrows", 3, 1, 64);

    public static final ModConfigSpec.DoubleValue PAPER_EXPLOSION_RADIUS = BUILDER
            .comment("Explosive Paper: radius of the burst (blocks). It never breaks blocks nor lights fire")
            .defineInRange("paperExplosionRadius", 1.5, 0.5, 6.0);

    public static final ModConfigSpec.DoubleValue PAPER_EXPLOSION_DAMAGE = BUILDER
            .comment("Explosive Paper: damage at the centre, falling off to 0 at the edge (the thrower takes it too)")
            .defineInRange("paperExplosionDamage", 3.0, 0.0, 40.0);

    public static final ModConfigSpec.DoubleValue PAPER_INK_RADIUS = BUILDER
            .comment("Ink Paper: radius of its ink cloud (the Ink Pouch's is inkRadius)")
            .defineInRange("paperInkRadius", 2.0, 0.5, 10.0);

    public static final ModConfigSpec.IntValue PAPER_INK_TICKS = BUILDER
            .comment("Ink Paper: how long its cloud lasts")
            .defineInRange("paperInkTicks", 60, 10, 1200);

    public static final ModConfigSpec.IntValue PAPER_WEB_TICKS = BUILDER
            .comment("Web Paper: how long the target hit stays Entangled")
            .defineInRange("paperWebTicks", 20, 1, 400);

    public static final ModConfigSpec.IntValue AUGMENT_MAX_HITS = BUILDER
            .comment("Augment (shuriken): how many shurikens of one throw can hit the same target")
            .defineInRange("augmentMaxHits", 3, 1, 6);

    static {
        BUILDER.comment("Katana (v1.2.0). Damage is at the iron tier; the other tiers add their material bonus like the sword.",
                "Its combo (Iaido) is in combos.katana.").push("katana");
    }

    public static final ModConfigSpec.DoubleValue KATANA_DAMAGE = BUILDER
            .comment("Attack damage of the iron katana (sword: 6)")
            .defineInRange("damage", 5.0, 1.0, 50.0);

    public static final ModConfigSpec.DoubleValue KATANA_ATTACK_SPEED = BUILDER
            .comment("Attacks per second (sword: 1.6)")
            .defineInRange("attackSpeed", 2.0, 0.5, 10.0);

    public static final ModConfigSpec.DoubleValue KATANA_REACH = BUILDER
            .comment("Attack reach in blocks (sword: 3)")
            .defineInRange("reach", 3.0, 1.0, 6.0);

    public static final ModConfigSpec.IntValue KATANA_SLASH_COOLDOWN = BUILDER
            .comment("Slash (right click): cooldown; the target stays immune to the katana this long too. Halved by the Iaido perk")
            .defineInRange("slashCooldownTicks", 12, 1, 200);

    public static final ModConfigSpec.DoubleValue KATANA_SLASH_DAMAGE = BUILDER
            .comment("Slash damage as a fraction of a full-strength hit (+15% per level of the Slash enchantment)")
            .defineInRange("slashDamage", 0.8, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue KATANA_SLASH_STEP = BUILDER
            .comment("Slash: how far the player steps forward, in blocks (+0.25 per level of the Slash enchantment)")
            .defineInRange("slashStep", 2.0, 0.0, 6.0);

    static {
        BUILDER.pop();
        BUILDER.comment("Staff (v1.2.0). Damage is at the iron tier. Its combo (Dispersão) is in combos.staff.").push("staff");
    }

    public static final ModConfigSpec.DoubleValue STAFF_DAMAGE = BUILDER
            .comment("Attack damage of the iron staff (sword: 6)")
            .defineInRange("damage", 4.0, 1.0, 50.0);

    public static final ModConfigSpec.DoubleValue STAFF_ATTACK_SPEED = BUILDER
            .comment("Attacks per second (sword: 1.6)")
            .defineInRange("attackSpeed", 1.6, 0.5, 10.0);

    public static final ModConfigSpec.DoubleValue STAFF_REACH = BUILDER
            .comment("Attack reach in blocks (sword: 3); the sweep reaches this far too")
            .defineInRange("reach", 4.0, 1.0, 6.0);

    public static final ModConfigSpec.IntValue STAFF_SWEEP_COOLDOWN = BUILDER
            .comment("Sweep (right click): cooldown")
            .defineInRange("sweepCooldownTicks", 16, 1, 400);

    public static final ModConfigSpec.DoubleValue STAFF_SWEEP_DAMAGE = BUILDER
            .comment("Sweep damage as a fraction of a full-strength hit (+15% per level of the Posture enchantment)")
            .defineInRange("sweepDamage", 0.7, 0.0, 5.0);

    public static final ModConfigSpec.IntValue STAFF_SWEEP_ARC = BUILDER
            .comment("Sweep: width of the arc in front of the player, in degrees")
            .defineInRange("sweepArc", 120, 10, 360);

    public static final ModConfigSpec.DoubleValue STAFF_SWEEP_KNOCKBACK = BUILDER
            .comment("Sweep: knockback strength (away, never up); doubled by the Dispersão perk")
            .defineInRange("sweepKnockback", 1.2, 0.0, 5.0);

    public static final ModConfigSpec.IntValue STAFF_SHIELD_TICKS = BUILDER
            .comment("Dispersão perk: how long the sweep keeps a raised shield down")
            .defineInRange("perkShieldTicks", 40, 0, 400);

    static {
        BUILDER.pop();
        BUILDER.comment("Kunai (v1.2.0): a throwing knife with charges; thrown ones are picked up again.").push("kunai");
    }

    public static final ModConfigSpec.DoubleValue KUNAI_DAMAGE = BUILDER
            .comment("Damage of a kunai hit")
            .defineInRange("damage", 3.0, 0.0, 40.0);

    public static final ModConfigSpec.IntValue KUNAI_CHARGES = BUILDER
            .comment("Charges of a kunai")
            .defineInRange("charges", 5, 1, 64);

    public static final ModConfigSpec.IntValue KUNAI_COOLDOWN = BUILDER
            .comment("Recharge between two throws (its own, not the gadgets')")
            .defineInRange("cooldownTicks", 10, 0, 200);

    static {
        BUILDER.pop();
        BUILDER.comment("Shuriken (v1.2.0): a throwing star with charges; thrown ones are picked up again.").push("shuriken");
    }

    public static final ModConfigSpec.DoubleValue SHURIKEN_DAMAGE = BUILDER
            .comment("Damage of a shuriken hit")
            .defineInRange("damage", 2.0, 0.0, 40.0);

    public static final ModConfigSpec.IntValue SHURIKEN_CHARGES = BUILDER
            .comment("Charges of a shuriken")
            .defineInRange("charges", 10, 1, 64);

    public static final ModConfigSpec.IntValue SHURIKEN_COOLDOWN = BUILDER
            .comment("Recharge between two throws (its own, not the gadgets')")
            .defineInRange("cooldownTicks", 6, 0, 200);

    static {
        BUILDER.pop();
        BUILDER.comment("Katana Atômica (v1.2.0): the altar katana of the Torre do Vento. Its combo (Átomo) is in combos.atomicKatana.")
                .push("atomic");
    }

    public static final ModConfigSpec.DoubleValue ATOMIC_DAMAGE = BUILDER
            .comment("Attack damage")
            .defineInRange("damage", 8.0, 1.0, 100.0);

    public static final ModConfigSpec.DoubleValue ATOMIC_ATTACK_SPEED = BUILDER
            .comment("Attacks per second")
            .defineInRange("attackSpeed", 1.6, 0.5, 10.0);

    public static final ModConfigSpec.DoubleValue ATOMIC_SLASH_STEP = BUILDER
            .comment("Double slash: how far the way out goes, in blocks")
            .defineInRange("slashStep", 3.0, 0.0, 8.0);

    public static final ModConfigSpec.IntValue ATOMIC_RETURN_DELAY = BUILDER
            .comment("Double slash: ticks between the cut out and the cut back")
            .defineInRange("returnDelayTicks", 4, 1, 40);

    public static final ModConfigSpec.IntValue ATOMIC_RETURN_COOLDOWN = BUILDER
            .comment("Double slash: cooldown, counted from the end of the cut back")
            .defineInRange("returnCooldownTicks", 24, 1, 400);

    public static final ModConfigSpec.DoubleValue ATOMIC_ZONE_RADIUS = BUILDER
            .comment("Átomo: radius of the circle (blocks); no creature inside can walk out of it")
            .defineInRange("zoneRadius", 5.0, 1.0, 10.0);

    public static final ModConfigSpec.IntValue ATOMIC_ZONE_TICKS = BUILDER
            .comment("Átomo: how long the circle lasts")
            .defineInRange("zoneTicks", 100, 20, 1200);

    public static final ModConfigSpec.IntValue ATOMIC_ZONE_WINDUP = BUILDER
            .comment("Átomo: ticks at the start with no damage")
            .defineInRange("zoneWindupTicks", 10, 0, 200);

    public static final ModConfigSpec.DoubleValue ATOMIC_ZONE_HIT_DAMAGE = BUILDER
            .comment("Átomo: damage of each cut of the barrage (armor counts)")
            .defineInRange("zoneHitDamage", 2.0, 0.0, 40.0);

    public static final ModConfigSpec.IntValue ATOMIC_ZONE_HIT_INTERVAL = BUILDER
            .comment("Átomo: ticks between two cuts")
            .defineInRange("zoneHitInterval", 5, 1, 100);

    public static final ModConfigSpec.IntValue ATOMIC_ZONE_MAX_HITS = BUILDER
            .comment("Átomo: most cuts one target can take from one circle")
            .defineInRange("zoneMaxHits", 12, 1, 200);

    static {
        BUILDER.pop();
    }

    // ---------------------------------------------------------------- enchantments
    static {
        BUILDER.pop();
        BUILDER.push("enchantments");
    }

    public static final ModConfigSpec.DoubleValue STRUCTURE_BOOK_CHANCE = BUILDER
            .comment("Chance (0-1) that a structure chest has a book with one of its exclusive enchantments",
                    "(crossbow: pillager outposts, trident: ocean ruins, mace: trial chambers)")
            .defineInRange("structureBookChance", 0.15, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue ALTAR_COMPASS_CHANCE = BUILDER
            .comment("Chance (0-1) that a chest of the structures tied to an altar has its Altar Compass",
                    "(not craftable: these chests are the only source)")
            .defineInRange("altarCompassChance", 0.2, 0.0, 1.0);

    public static final ModConfigSpec.IntValue ALTAR_COMPASS_RADIUS = BUILDER
            .comment("How far the Altar Compass searches, in rings of the altar's placement grid around the player",
                    "(each ring is one spacing farther: 32 to 48 chunks). The search runs a few checks per tick, so a",
                    "bigger radius takes longer but never freezes the server.")
            .defineInRange("altarCompassRadius", 12, 1, 64);

    public static final ModConfigSpec.IntValue ALTAR_CEREMONY_TICKS = BUILDER
            .comment("How long an altar ritual's ceremony takes, in ticks (v1.4.0): the offerings are drawn into the weapon,",
                    "the lightning strikes and the result goes to the player. 0 = the weapon changes in the hand at once.")
            .defineInRange("altarCeremonyTicks", 60, 0, 200);

    // ---------------------------------------------------------------- rare drops (v1.3.3)
    static {
        BUILDER.pop();
        BUILDER.comment("The rare vanilla weapons made easier to get (v1.3.3)").push("rareDrops");
    }

    public static final ModConfigSpec.DoubleValue TRIAL_HEAVY_CORE_CHANCE = BUILDER
            .comment("Chance (0-1) that a trial chamber vault's reward also has a Heavy Core, the mace's core (on top of vanilla's)")
            .defineInRange("trialHeavyCoreChance", 0.05, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue OMINOUS_HEAVY_CORE_CHANCE = BUILDER
            .comment("The same in an ominous vault's reward (vanilla has about 7.5% there)")
            .defineInRange("ominousHeavyCoreChance", 0.2, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue DROWNED_TRIDENT_CHANCE = BUILDER
            .comment("Chance (0-1) that a drowned without a trident, killed by a player, drops one anyway (worn, like mob equipment)")
            .defineInRange("drownedTridentChance", 0.05, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue DROWNED_HELD_TRIDENT_CHANCE = BUILDER
            .comment("Chance (0-1) that a drowned holding a trident, killed by a player, drops it (vanilla: 8.5%)")
            .defineInRange("drownedHeldTridentChance", 0.5, 0.0, 1.0);

    static {
        BUILDER.pop();
        ComboConfig.build(BUILDER);
        SwapConfig.build(BUILDER);
        BUILDER.push("finishers");
    }

    public static final ModConfigSpec.DoubleValue FINISHER_HEALTH_THRESHOLD = BUILDER
            .comment("A target can be finished below this fraction of its max health (0.2 = 20%)")
            .defineInRange("healthThreshold", 0.2, 0.01, 1.0);

    public static final ModConfigSpec.IntValue FINISHER_TOTEM_IMMUNITY = BUILDER
            .comment("A finisher on a target holding a Totem of Undying uses the totem up instead (no finisher, no hit).",
                    "Then the target can't be finished for this many ticks, even below the health threshold (damage still hurts it)")
            .defineInRange("totemImmunityTicks", 60, 0, 1200);

    // ---------------------------------------------------------------- parry
    static {
        BUILDER.pop();
        BUILDER.comment("Parry (any weapon). Times are in ticks (20 ticks = 1 second).").push("parry");
    }

    public static final ModConfigSpec.BooleanValue PARRY_ENABLED = BUILDER
            .comment("Enable the parry key")
            .define("enabled", true);

    public static final ModConfigSpec.IntValue PARRY_WINDOW = BUILDER
            .comment("How long the parry window stays open after the key is pressed")
            .defineInRange("windowTicks", 6, 1, 40);

    public static final ModConfigSpec.IntValue PARRY_FREEZE = BUILDER
            .comment("How long a parried attacker stays frozen in the air")
            .defineInRange("freezeTicks", 50, 0, 200);

    public static final ModConfigSpec.IntValue PARRY_RELOAD_SUCCESS = BUILDER
            .comment("Reload Time after a successful parry")
            .defineInRange("reloadSuccessTicks", 2400, 0, 12000);

    public static final ModConfigSpec.BooleanValue PARRY_RIPOSTE = BUILDER
            .comment("Riposte: after a successful parry, the first hit (normal attack or stab) on the frozen attacker is a guaranteed crit")
            .define("riposte", true);

    public static final ModConfigSpec.IntValue PARRY_RELOAD_MISS = BUILDER
            .comment("Reload Time after a parry that caught nothing")
            .defineInRange("reloadMissTicks", 1200, 0, 12000);

    static {
        BUILDER.pop();
        BUILDER.comment("Battle Gadgets (v1.1.0): throwable and support items. Times are in ticks.").push("gadgets");
    }

    public static final ModConfigSpec.BooleanValue GADGETS_ENABLED = BUILDER
            .comment("Enable the gadgets (off: the items stay, but can't be thrown or used)")
            .define("gadgetsEnabled", true);

    public static final ModConfigSpec.IntValue GADGET_THROW_COOLDOWN = BUILDER
            .comment("Recharge shared by the effect throwables (ink pouches, web ball, dripstone shards, honey flask)")
            .defineInRange("throwCooldownTicks", 30, 0, 1200);

    public static final ModConfigSpec.IntValue WEB_TICKS = BUILDER
            .comment("Web Ball: how long a hit target stays Entangled (no jump, Dash, Double Jump or Slide; a hit frees it)")
            .defineInRange("webTicks", 40, 1, 400);

    public static final ModConfigSpec.DoubleValue WEB_SPEED_PENALTY = BUILDER
            .comment("Web Ball: speed lost while Entangled (0.7 = 70% slower)")
            .defineInRange("webSpeedPenalty", 0.7, 0.0, 1.0);

    public static final ModConfigSpec.IntValue WEB_GROUND_TICKS = BUILDER
            .comment("Web Ball: how long the web left on the ground waits for someone to step on it")
            .defineInRange("webGroundTicks", 100, 1, 1200);

    public static final ModConfigSpec.DoubleValue INK_RADIUS = BUILDER
            .comment("Ink Pouch: radius of the ink cloud (blocks)")
            .defineInRange("inkRadius", 3.5, 1.0, 10.0);

    public static final ModConfigSpec.IntValue INK_TICKS = BUILDER
            .comment("Ink Pouch: how long the cloud lasts")
            .defineInRange("inkTicks", 120, 20, 1200);

    public static final ModConfigSpec.DoubleValue INK_WATER_MULTIPLIER = BUILDER
            .comment("Ink Pouch: the cloud is this much bigger underwater")
            .defineInRange("inkWaterMultiplier", 1.5, 1.0, 3.0);

    public static final ModConfigSpec.BooleanValue INK_DAGGER_STEALTH = BUILDER
            .comment("Ink Pouch: walking into the cloud with a dagger in hand vanishes at once (Stealth, no charging)")
            .define("inkDaggerStealth", true);

    public static final ModConfigSpec.DoubleValue GLOW_RADIUS = BUILDER
            .comment("Glow Ink Pouch: radius of the burst (blocks)")
            .defineInRange("glowRadius", 4.0, 1.0, 10.0);

    public static final ModConfigSpec.IntValue GLOW_TICKS = BUILDER
            .comment("Glow Ink Pouch: how long the Glowing lasts")
            .defineInRange("glowTicks", 160, 20, 1200);

    public static final ModConfigSpec.IntValue SHARD_TICKS = BUILDER
            .comment("Dripstone Shards: how long a field of shards stays on the ground")
            .defineInRange("shardTicks", 600, 20, 6000);

    public static final ModConfigSpec.DoubleValue SHARD_DAMAGE = BUILDER
            .comment("Dripstone Shards: damage per second to whoever walks on them (crouching walks safely)")
            .defineInRange("shardDamage", 1.0, 0.0, 20.0);

    public static final ModConfigSpec.IntValue SHARD_MAX_FIELDS = BUILDER
            .comment("Dripstone Shards: fields one player can have at once (a new one removes the oldest)")
            .defineInRange("shardMaxFields", 3, 1, 20);

    public static final ModConfigSpec.IntValue COATING_HITS = BUILDER
            .comment("Blade Coatings: hits that carry the coating's effect before it wears off")
            .defineInRange("coatingHits", 5, 1, 100);

    public static final ModConfigSpec.DoubleValue GADGET_LOOT_CHANCE = BUILDER
            .comment("Chance (0-1) that a chest of the structures tied to a gadget has some of it")
            .defineInRange("lootChance", 0.15, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue DART_DAMAGE = BUILDER
            .comment("Flint Dart damage")
            .defineInRange("dartDamage", 2.0, 0.0, 20.0);

    public static final ModConfigSpec.IntValue DART_COOLDOWN = BUILDER
            .comment("Recharge between two Flint Darts (their own, not the shared one)")
            .defineInRange("dartCooldownTicks", 8, 0, 200);

    public static final ModConfigSpec.IntValue HONEY_TICKS = BUILDER
            .comment("Honey Flask: how long a honey puddle stays on the ground")
            .defineInRange("honeyTicks", 160, 20, 1200);

    public static final ModConfigSpec.DoubleValue HONEY_SPEED_PENALTY = BUILDER
            .comment("Honey Flask: speed lost while Sticky (0.6 = 60% slower). Sticky also halves the jump and blocks Dash, Double Jump and Slide")
            .defineInRange("honeySpeedPenalty", 0.6, 0.0, 1.0);

    public static final ModConfigSpec.IntValue HONEY_MAX_PUDDLES = BUILDER
            .comment("Honey Flask: puddles one player can have at once (a new one removes the oldest)")
            .defineInRange("honeyMaxPuddles", 2, 1, 20);

    public static final ModConfigSpec.DoubleValue WHETSTONE_DAMAGE = BUILDER
            .comment("Whetstone: extra damage of each hit with a sharpened weapon")
            .defineInRange("whetstoneDamage", 1.5, 0.0, 20.0);

    public static final ModConfigSpec.IntValue WHETSTONE_HITS = BUILDER
            .comment("Whetstone: hits a sharpening lasts")
            .defineInRange("whetstoneHits", 10, 1, 100);

    // ---------------------------------------------------------------- trims (v1.3.0)
    static {
        BUILDER.pop();
        BUILDER.comment("Trims for the Win (v1.3.0): an active ability for a full set of armor with the same trim pattern.",
                "Times are in ticks (20 ticks = 1 second). The recharge starts when the ability ends.").push("trims");
    }

    public static final ModConfigSpec.BooleanValue TRIMS_ENABLED = BUILDER
            .comment("Enable the trim abilities (off: the key does nothing)")
            .define("trimAbilitiesEnabled", true);

    public static final ModConfigSpec.IntValue TRIM_WARMUP = BUILDER
            .comment("After completing a set (the 4th piece), ticks before its ability can be used. Stops swapping sets mid-fight")
            .defineInRange("warmupTicks", 200, 0, 2400);

    static {
        BUILDER.comment("Costa (Coast, tier I): a wave that slows whoever it hits").push("coast");
    }

    public static final TrimToggle COAST = new TrimToggle(BUILDER, 900);

    public static final ModConfigSpec.IntValue COAST_SLOWNESS_LEVEL = BUILDER
            .comment("Slowness level of a wave hit; it drops one level every third of the time (III -> II -> I)")
            .defineInRange("slownessLevel", 3, 1, 10);

    public static final ModConfigSpec.IntValue COAST_SLOWNESS_TICKS = BUILDER
            .comment("How long the Slowness lasts in all")
            .defineInRange("slownessTicks", 100, 3, 1200);

    public static final ModConfigSpec.DoubleValue COAST_RANGE = BUILDER
            .comment("How far the wave travels (blocks); it stops at a wall")
            .defineInRange("range", 12.0, 2.0, 64.0);

    public static final ModConfigSpec.DoubleValue COAST_SPEED = BUILDER
            .comment("Wave speed (blocks per tick)")
            .defineInRange("speed", 0.8, 0.1, 4.0);

    public static final ModConfigSpec.DoubleValue COAST_PUSH = BUILDER
            .comment("How hard the wave pushes whoever it hits")
            .defineInRange("push", 0.6, 0.0, 4.0);

    static {
        BUILDER.pop();
        BUILDER.comment("Sentinela (Sentry, tier I): enemies around glow through walls and lose Stealth and Invisibility").push("sentry");
    }

    public static final TrimToggle SENTRY = new TrimToggle(BUILDER, 900);

    public static final ModConfigSpec.DoubleValue SENTRY_RADIUS = BUILDER
            .comment("Radius of the reveal (blocks)")
            .defineInRange("radius", 24.0, 2.0, 64.0);

    public static final ModConfigSpec.IntValue SENTRY_GLOW_TICKS = BUILDER
            .comment("How long the enemies glow")
            .defineInRange("glowTicks", 200, 20, 2400);

    public static final ModConfigSpec.DoubleValue SENTRY_PROJECTILE_BONUS = BUILDER
            .comment("Extra damage of the player's arrows and bolts on whoever it made glow (0.2 = +20%)")
            .defineInRange("projectileBonus", 0.2, 0.0, 5.0);

    static {
        BUILDER.pop();
        BUILDER.comment("Selvagem (Wild, tier I): climb walls like a spider, Jump Boost and Regeneration").push("wild");
    }

    public static final TrimToggle WILD = new TrimToggle(BUILDER, 900);

    public static final ModConfigSpec.IntValue WILD_DURATION = BUILDER
            .comment("How long the ability lasts")
            .defineInRange("durationTicks", 300, 20, 2400);

    public static final ModConfigSpec.IntValue WILD_JUMP_LEVEL = BUILDER
            .comment("Jump Boost level (0 = none)")
            .defineInRange("jumpLevel", 2, 0, 10);

    public static final ModConfigSpec.IntValue WILD_REGEN_LEVEL = BUILDER
            .comment("Regeneration level (0 = none)")
            .defineInRange("regenLevel", 1, 0, 10);

    public static final ModConfigSpec.DoubleValue WILD_CLIMB_SPEED = BUILDER
            .comment("How fast the player climbs a wall (blocks per tick) while pushing against it")
            .defineInRange("climbSpeed", 0.15, 0.05, 1.0);

    static {
        BUILDER.pop();
        BUILDER.comment("Duna (Dune, tier I): a sandstorm around the player that slows enemies and stops projectiles").push("dune");
    }

    public static final TrimToggle DUNE = new TrimToggle(BUILDER, 900);

    public static final ModConfigSpec.IntValue DUNE_DURATION = BUILDER
            .comment("How long the sandstorm lasts")
            .defineInRange("durationTicks", 160, 20, 2400);

    public static final ModConfigSpec.DoubleValue DUNE_RADIUS = BUILDER
            .comment("Radius of the sandstorm (blocks); it moves with the player")
            .defineInRange("radius", 4.0, 1.0, 16.0);

    public static final ModConfigSpec.IntValue DUNE_SLOWNESS_LEVEL = BUILDER
            .comment("Slowness level of the enemies inside (0 = none)")
            .defineInRange("slownessLevel", 2, 0, 10);

    public static final ModConfigSpec.DoubleValue DUNE_DAMAGE = BUILDER
            .comment("Damage per second to the enemies inside")
            .defineInRange("damagePerSecond", 1.0, 0.0, 20.0);

    public static final ModConfigSpec.DoubleValue DUNE_PROJECTILE_SLOWDOWN = BUILDER
            .comment("Speed a projectile from outside loses when it enters the sandstorm (0.7 = 70%)")
            .defineInRange("projectileSlowdown", 0.7, 0.0, 1.0);

    static {
        BUILDER.pop();
        BUILDER.comment("Olho (Eye, tier II): a laser that wears the target's armor down; the player is almost still").push("eye");
    }

    public static final TrimToggle EYE = new TrimToggle(BUILDER, 1200);

    public static final ModConfigSpec.IntValue EYE_DURATION = BUILDER
            .comment("How long the laser lasts")
            .defineInRange("durationTicks", 200, 20, 1200);

    public static final ModConfigSpec.DoubleValue EYE_DAMAGE_PER_SECOND = BUILDER
            .comment("Laser damage per second (dealt in two hits a second; 4 since v1.3.3, was 2)")
            .defineInRange("damagePerSecond", 4.0, 0.0, 40.0);

    public static final ModConfigSpec.IntValue EYE_DURABILITY_PER_HIT = BUILDER
            .comment("Durability each laser hit takes from every armor piece of the target (or from its shield, if it blocks)")
            .defineInRange("durabilityPerHit", 6, 0, 1000);

    public static final ModConfigSpec.DoubleValue EYE_RANGE = BUILDER
            .comment("Laser range (blocks); it stops at the first solid block")
            .defineInRange("range", 16.0, 2.0, 64.0);

    public static final ModConfigSpec.IntValue EYE_SLOWNESS_LEVEL = BUILDER
            .comment("Slowness level of the player while the laser lasts (0 = none)")
            .defineInRange("slownessLevel", 6, 0, 10);

    static {
        BUILDER.pop();
        BUILDER.comment("Anfitrião (Host, tier II): Regeneration for the player only").push("host");
    }

    public static final TrimToggle HOST = new TrimToggle(BUILDER, 1200);

    public static final ModConfigSpec.IntValue HOST_REGEN_LEVEL = BUILDER
            .comment("Regeneration level")
            .defineInRange("regenLevel", 3, 1, 10);

    public static final ModConfigSpec.IntValue HOST_REGEN_TICKS = BUILDER
            .comment("How long the Regeneration lasts")
            .defineInRange("regenTicks", 120, 20, 2400);

    static {
        BUILDER.pop();
        BUILDER.comment("Explorador (Wayfinder, tier II): a short teleport where the player looks, with stored charges").push("wayfinder");
    }

    public static final TrimToggle WAYFINDER = new TrimToggle(BUILDER, 1200);

    public static final ModConfigSpec.DoubleValue WAYFINDER_DISTANCE = BUILDER
            .comment("Teleport distance (blocks); it stops before a solid block")
            .defineInRange("distance", 8.0, 2.0, 32.0);

    public static final ModConfigSpec.IntValue WAYFINDER_CHARGES = BUILDER
            .comment("Charges: each one recharges on its own")
            .defineInRange("charges", 2, 1, 5);

    static {
        BUILDER.pop();
        BUILDER.comment("Moldador (Shaper, tier II): a clay tower rises under the player and holds it up").push("shaper");
    }

    public static final TrimToggle SHAPER = new TrimToggle(BUILDER, 1200);

    public static final ModConfigSpec.IntValue SHAPER_DURATION = BUILDER
            .comment("How long the tower stands")
            .defineInRange("durationTicks", 240, 20, 2400);

    public static final ModConfigSpec.DoubleValue SHAPER_TOWER_HEALTH = BUILDER
            .comment("Damage the tower takes before it falls apart")
            .defineInRange("towerHealth", 40.0, 1.0, 1000.0);

    public static final ModConfigSpec.IntValue SHAPER_TOWER_HEIGHT = BUILDER
            .comment("Tower height (blocks); it needs this + 2 free blocks above the ground")
            .defineInRange("towerHeight", 4, 2, 8);

    public static final ModConfigSpec.IntValue SHAPER_SLOW_FALL_TICKS = BUILDER
            .comment("Slow Falling the player gets when the tower falls apart")
            .defineInRange("slowFallTicks", 60, 0, 600);

    static {
        BUILDER.pop();
        BUILDER.comment("Ascendente (Raiser, tier II): the ground throws the player up and the enemies around away").push("raiser");
    }

    public static final TrimToggle RAISER = new TrimToggle(BUILDER, 1200);

    public static final ModConfigSpec.DoubleValue RAISER_HEIGHT = BUILDER
            .comment("How high the player is thrown (blocks)")
            .defineInRange("height", 10.0, 2.0, 40.0);

    public static final ModConfigSpec.IntValue RAISER_SLOW_FALL_TICKS = BUILDER
            .comment("Slow Falling after the throw")
            .defineInRange("slowFallTicks", 120, 0, 1200);

    public static final ModConfigSpec.DoubleValue RAISER_PUSH_RADIUS = BUILDER
            .comment("Enemies this close to the launch spot are thrown away (blocks)")
            .defineInRange("pushRadius", 3.0, 0.0, 10.0);

    public static final ModConfigSpec.DoubleValue RAISER_PUSH_STRENGTH = BUILDER
            .comment("How hard they are thrown")
            .defineInRange("pushStrength", 1.0, 0.0, 5.0);

    static {
        BUILDER.pop();
        BUILDER.comment("Vex (tier II): allied vexes that attack the player's target").push("vex");
    }

    public static final TrimToggle VEX = new TrimToggle(BUILDER, 1200);

    public static final ModConfigSpec.IntValue VEX_COUNT = BUILDER
            .comment("How many vexes")
            .defineInRange("count", 6, 1, 8);

    public static final ModConfigSpec.IntValue VEX_DURATION = BUILDER
            .comment("How long they stay")
            .defineInRange("durationTicks", 300, 20, 2400);

    public static final ModConfigSpec.DoubleValue VEX_PLAYER_DAMAGE = BUILDER
            .comment("Multiplier of a vex hit on a player (0.5 = half)")
            .defineInRange("playerDamageMultiplier", 0.5, 0.0, 2.0);

    public static final ModConfigSpec.IntValue VEX_ATTACK_INTERVAL = BUILDER
            .comment("Ticks between two attacks of the same vex (vanilla vexes wait several seconds)")
            .defineInRange("attackIntervalTicks", 20, 5, 200);

    static {
        BUILDER.pop();
        BUILDER.comment("Maré (Tide, tier III): rain, Speed II on land and Dolphin's Grace in water").push("tide");
    }

    public static final TrimToggle TIDE = new TrimToggle(BUILDER, 1800);

    public static final ModConfigSpec.IntValue TIDE_DURATION = BUILDER
            .comment("How long the buffs (and the rain it starts) last")
            .defineInRange("durationTicks", 800, 20, 6000);

    public static final ModConfigSpec.IntValue TIDE_SPEED_LEVEL = BUILDER
            .comment("Speed level on land (0 = none)")
            .defineInRange("landSpeedLevel", 2, 0, 5);

    public static final ModConfigSpec.BooleanValue TIDE_CHANGE_WEATHER = BUILDER
            .comment("Start the rain if the sky is clear (the server's weather, for everyone); it stops on its own after durationTicks")
            .define("changeWeather", true);

    static {
        BUILDER.pop();
        BUILDER.comment("Focinho (Snout, tier III): a hoglin charge forward that throws whoever is in the way").push("snout");
    }

    public static final TrimToggle SNOUT = new TrimToggle(BUILDER, 1800);

    public static final ModConfigSpec.DoubleValue SNOUT_DISTANCE = BUILDER
            .comment("How far the charge goes (blocks); it stops at a wall")
            .defineInRange("distance", 8.0, 2.0, 24.0);

    public static final ModConfigSpec.IntValue SNOUT_TICKS = BUILDER
            .comment("How long the charge takes")
            .defineInRange("durationTicks", 10, 4, 40);

    public static final ModConfigSpec.DoubleValue SNOUT_DAMAGE = BUILDER
            .comment("Damage to each one hit")
            .defineInRange("hitDamage", 6.0, 0.0, 40.0);

    public static final ModConfigSpec.DoubleValue SNOUT_THROW = BUILDER
            .comment("How hard the ones hit are thrown (up and away)")
            .defineInRange("throwStrength", 1.0, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue SNOUT_DAMAGE_TAKEN = BUILDER
            .comment("Damage the player takes while charging (0.5 = half)")
            .defineInRange("damageTakenMultiplier", 0.5, 0.0, 1.0);

    static {
        BUILDER.pop();
        BUILDER.comment("Costela (Rib, tier III): melee hits wither; immune to fire and Wither").push("rib");
    }

    public static final TrimToggle RIB = new TrimToggle(BUILDER, 1800);

    public static final ModConfigSpec.IntValue RIB_DURATION = BUILDER
            .comment("How long it lasts")
            .defineInRange("durationTicks", 300, 20, 2400);

    public static final ModConfigSpec.IntValue RIB_WITHER_LEVEL = BUILDER
            .comment("Wither level each melee hit gives")
            .defineInRange("witherLevel", 2, 1, 5);

    public static final ModConfigSpec.IntValue RIB_WITHER_TICKS = BUILDER
            .comment("How long that Wither lasts (renewed by each hit, never added up)")
            .defineInRange("witherTicks", 80, 20, 600);

    static {
        BUILDER.pop();
        BUILDER.comment("Parafuso (Bolt, tier III): a bolt that jumps from enemy to enemy").push("bolt");
    }

    public static final TrimToggle BOLT = new TrimToggle(BUILDER, 1800);

    public static final ModConfigSpec.IntValue BOLT_TARGETS = BUILDER
            .comment("How many enemies the bolt can hit")
            .defineInRange("targets", 4, 1, 10);

    public static final ModConfigSpec.DoubleValue BOLT_RANGE = BUILDER
            .comment("How far the first target can be, in the aim (blocks)")
            .defineInRange("range", 16.0, 2.0, 48.0);

    public static final ModConfigSpec.DoubleValue BOLT_JUMP = BUILDER
            .comment("How far it jumps from one enemy to the next (blocks)")
            .defineInRange("jumpDistance", 8.0, 1.0, 24.0);

    public static final ModConfigSpec.DoubleValue BOLT_DAMAGE = BUILDER
            .comment("Damage to each enemy")
            .defineInRange("hitDamage", 4.0, 0.0, 40.0);

    public static final ModConfigSpec.DoubleValue BOLT_WET_MULTIPLIER = BUILDER
            .comment("Damage multiplier on wet enemies (in water or rain)")
            .defineInRange("wetMultiplier", 2.0, 1.0, 5.0);

    static {
        BUILDER.pop();
        BUILDER.comment("Fluxo (Flow, tier III): a tornado where the player aims, pulling enemies in and throwing projectiles out").push("flow");
    }

    public static final TrimToggle FLOW = new TrimToggle(BUILDER, 1800);

    public static final ModConfigSpec.IntValue FLOW_DURATION = BUILDER
            .comment("How long the tornado lasts")
            .defineInRange("durationTicks", 120, 20, 1200);

    public static final ModConfigSpec.DoubleValue FLOW_RANGE = BUILDER
            .comment("How far away it can be placed (blocks)")
            .defineInRange("range", 16.0, 2.0, 48.0);

    public static final ModConfigSpec.DoubleValue FLOW_RADIUS = BUILDER
            .comment("Tornado radius (blocks)")
            .defineInRange("radius", 3.0, 1.0, 8.0);

    public static final ModConfigSpec.DoubleValue FLOW_PULL = BUILDER
            .comment("How hard it pulls enemies to its center, each tick")
            .defineInRange("pull", 0.12, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue FLOW_DAMAGE = BUILDER
            .comment("Damage every half second to each enemy inside")
            .defineInRange("hitDamage", 1.0, 0.0, 20.0);

    static {
        BUILDER.pop();
        BUILDER.comment("Proteção (Ward, tier IV): a dome that keeps projectiles out and pushes enemies away").push("ward");
    }

    public static final TrimToggle WARD = new TrimToggle(BUILDER, 2400);

    public static final ModConfigSpec.IntValue WARD_DURATION = BUILDER
            .comment("How long the dome stands")
            .defineInRange("durationTicks", 160, 20, 1200);

    public static final ModConfigSpec.DoubleValue WARD_RADIUS = BUILDER
            .comment("Dome radius (blocks)")
            .defineInRange("radius", 4.0, 2.0, 10.0);

    public static final ModConfigSpec.DoubleValue WARD_HEALTH = BUILDER
            .comment("Damage the dome takes from the projectiles it stops before it breaks")
            .defineInRange("domeHealth", 40.0, 1.0, 1000.0);

    public static final ModConfigSpec.IntValue WARD_RESISTANCE_LEVEL = BUILDER
            .comment("Resistance level of the player while inside (0 = none)")
            .defineInRange("resistanceLevel", 3, 0, 4);

    public static final ModConfigSpec.IntValue WARD_SLOWNESS_LEVEL = BUILDER
            .comment("Slowness level of enemies while inside (0 = none)")
            .defineInRange("slownessLevel", 1, 0, 5);

    public static final ModConfigSpec.DoubleValue WARD_PUSH = BUILDER
            .comment("How hard an enemy is pushed out the first time it is inside")
            .defineInRange("push", 0.8, 0.0, 3.0);

    static {
        BUILDER.pop();
        BUILDER.comment("Pináculo (Spire, tier IV): shulker bullets that chase enemies and lift them").push("spire");
    }

    public static final TrimToggle SPIRE = new TrimToggle(BUILDER, 2400);

    public static final ModConfigSpec.IntValue SPIRE_BULLETS = BUILDER
            .comment("How many bullets (shared among the enemies in range; all at one if it is alone)")
            .defineInRange("bullets", 6, 1, 12);

    public static final ModConfigSpec.DoubleValue SPIRE_RANGE = BUILDER
            .comment("How far the enemies can be (blocks)")
            .defineInRange("range", 16.0, 2.0, 48.0);

    public static final ModConfigSpec.DoubleValue SPIRE_DAMAGE = BUILDER
            .comment("Damage of each bullet (6 = 3 hearts)")
            .defineInRange("hitDamage", 6.0, 0.0, 40.0);

    public static final ModConfigSpec.IntValue SPIRE_LEVITATION_TICKS = BUILDER
            .comment("Levitation of each bullet (vanilla's is 200)")
            .defineInRange("levitationTicks", 40, 0, 400);

    static {
        BUILDER.pop();
        BUILDER.comment("Silêncio (Silence, tier V): Strength, armor ignored in melee, Darkness on the enemies").push("silence");
    }

    public static final TrimToggle SILENCE = new TrimToggle(BUILDER, 3600);

    public static final ModConfigSpec.IntValue SILENCE_DURATION = BUILDER
            .comment("How long it lasts")
            .defineInRange("durationTicks", 400, 20, 2400);

    public static final ModConfigSpec.IntValue SILENCE_STRENGTH_LEVEL = BUILDER
            .comment("Strength level (0 = none); Strength III is +9 damage a hit")
            .defineInRange("strengthLevel", 3, 0, 5);

    public static final ModConfigSpec.DoubleValue SILENCE_ARMOR_PIERCE = BUILDER
            .comment("Share of the target's armor the player's melee hits ignore (0.1 = 10%)")
            .defineInRange("armorPierce", 0.1, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue SILENCE_DARKNESS_RADIUS = BUILDER
            .comment("Enemies this close when it starts get Darkness (blocks)")
            .defineInRange("darknessRadius", 16.0, 0.0, 48.0);

    public static final ModConfigSpec.IntValue SILENCE_DARKNESS_TICKS = BUILDER
            .comment("How long the Darkness lasts (renewed on each enemy the player hits)")
            .defineInRange("darknessTicks", 200, 20, 1200);

    static {
        BUILDER.pop();
    }

    // ---- v1.3.1: combinations (a given pattern AND material on each piece)

    static {
        BUILDER.comment("Combinations (v1.3.1): a given pattern AND material on each of the 4 pieces gives its own ability,",
                "used with the same key. A combination comes before the full set it may also be (4 Silence in netherite).")
                .push("combos");
        BUILDER.comment("Inferno (Rib/Redstone helmet and chestplate, Rib/Gold leggings, Silence/Gold boots):",
                "Resistance, Strength and every hit (melee, arrows, bolts, tridents) sets the target on fire").push("inferno");
    }

    public static final TrimToggle INFERNO = new TrimToggle(BUILDER, 2400);

    public static final ModConfigSpec.IntValue INFERNO_DURATION = BUILDER
            .comment("How long it lasts")
            .defineInRange("durationTicks", 400, 20, 2400);

    public static final ModConfigSpec.IntValue INFERNO_RESISTANCE_LEVEL = BUILDER
            .comment("Resistance level (0 = none)")
            .defineInRange("resistanceLevel", 2, 0, 4);

    public static final ModConfigSpec.IntValue INFERNO_STRENGTH_LEVEL = BUILDER
            .comment("Strength level (0 = none)")
            .defineInRange("strengthLevel", 2, 0, 5);

    public static final ModConfigSpec.IntValue INFERNO_FIRE_SECONDS = BUILDER
            .comment("Seconds on fire for each enemy the player hits, in melee or from afar")
            .defineInRange("fireSeconds", 5, 1, 30);

    static {
        BUILDER.pop();
        BUILDER.comment("Silêncio Absoluto (Silence/Netherite on all 4 pieces): true invisibility and Strength").push("absoluteSilence");
    }

    public static final TrimToggle ABSOLUTE_SILENCE = new TrimToggle(BUILDER, 3600);

    public static final ModConfigSpec.IntValue ABSOLUTE_SILENCE_DURATION = BUILDER
            .comment("How long the invisibility and the Strength last (attacking or being hit doesn't end it)")
            .defineInRange("durationTicks", 200, 20, 1200);

    public static final ModConfigSpec.IntValue ABSOLUTE_SILENCE_STRENGTH_LEVEL = BUILDER
            .comment("Strength level (0 = none)")
            .defineInRange("strengthLevel", 2, 0, 5);

    static {
        BUILDER.pop();
        BUILDER.comment("Tempestade (Flow, Tide, Dune, Wayfinder, all Lapis): a rain around the player that hurts enemies,",
                "lets the player use Riptide and adds a lightning bolt to each of its hits inside").push("storm");
    }

    public static final TrimToggle STORM = new TrimToggle(BUILDER, 2400);

    public static final ModConfigSpec.IntValue STORM_DURATION = BUILDER
            .comment("How long it rains")
            .defineInRange("durationTicks", 300, 20, 2400);

    public static final ModConfigSpec.DoubleValue STORM_RADIUS = BUILDER
            .comment("Radius of the rain around the player (blocks); it moves with the player")
            .defineInRange("radius", 10.0, 3.0, 24.0);

    public static final ModConfigSpec.DoubleValue STORM_RAIN_DAMAGE = BUILDER
            .comment("Damage of the rain to each enemy inside, every rainIntervalTicks")
            .defineInRange("rainDamage", 1.0, 0.0, 10.0);

    public static final ModConfigSpec.IntValue STORM_RAIN_INTERVAL = BUILDER
            .comment("Ticks between two hits of the rain")
            .defineInRange("rainIntervalTicks", 20, 5, 100);

    public static final ModConfigSpec.DoubleValue STORM_LIGHTNING_DAMAGE = BUILDER
            .comment("Extra damage of the lightning bolt that falls on each enemy the player hits inside (vanilla lightning: 5)")
            .defineInRange("lightningDamage", 5.0, 0.0, 20.0);

    static {
        BUILDER.pop();
        BUILDER.comment("Custos Legis (Silence, Eye, Rib, Rib, all Amethyst): only for players with the tag CustosLegis and",
                "operators. The players around get Weakness by their karma: harmless creatures and players they killed",
                "in the current period of karmaWindowDays Minecraft days (it starts over on day 0, 10, 20...)").push("custosLegis");
    }

    public static final TrimToggle CUSTOS_LEGIS = new TrimToggle(BUILDER, 2400);

    public static final ModConfigSpec.DoubleValue CUSTOS_LEGIS_RADIUS = BUILDER
            .comment("Players this close are judged (blocks)")
            .defineInRange("radius", 24.0, 4.0, 128.0);

    public static final ModConfigSpec.IntValue CUSTOS_LEGIS_KARMA_PER_LEVEL = BUILDER
            .comment("Karma for each level of Weakness (10: 10 = Weakness I, 20 = Weakness II...)")
            .defineInRange("karmaPerLevel", 10, 1, 1000);

    public static final ModConfigSpec.IntValue CUSTOS_LEGIS_WEAKNESS_TICKS = BUILDER
            .comment("How long the Weakness lasts")
            .defineInRange("weaknessTicks", 600, 20, 12000);

    public static final ModConfigSpec.IntValue KARMA_WINDOW_DAYS = BUILDER
            .comment("Length of a karma period in Minecraft days: the count starts over on the days that are multiples of it")
            .defineInRange("karmaWindowDays", 10, 1, 100);

    static {
        BUILDER.pop();
        BUILDER.comment("Olho do Tempo (v1.3.2: Wayfinder, Eye, Bolt, Tide, all Emerald): every attack aimed at the player is",
                "parried (melee, projectiles, explosions) and the enemies around (players and hostile mobs) move in slow motion;",
                "the player has Weakness while it lasts").push("timeEye");
    }

    public static final TrimToggle TIME_EYE = new TrimToggle(BUILDER, 3000);

    public static final ModConfigSpec.IntValue TIME_EYE_DURATION = BUILDER
            .comment("How long it lasts")
            .defineInRange("durationTicks", 120, 20, 1200);

    public static final ModConfigSpec.DoubleValue TIME_EYE_RADIUS = BUILDER
            .comment("Enemies this close to the player are in slow motion (blocks); it moves with the player")
            .defineInRange("radius", 10.0, 3.0, 32.0);

    public static final ModConfigSpec.DoubleValue TIME_EYE_TIME_SCALE = BUILDER
            .comment("How fast time runs for them: 0.4 = 40% of the speed (moving, attacking, jumping, falling, mining, using items)")
            .defineInRange("timeScale", 0.4, 0.1, 0.9);

    public static final ModConfigSpec.IntValue TIME_EYE_WEAKNESS_LEVEL = BUILDER
            .comment("Weakness level on the player while it lasts, the price of it (0 = none)")
            .defineInRange("weaknessLevel", 1, 0, 5);

    static {
        BUILDER.pop();
        BUILDER.comment("Nevasca (v1.3.2: Ward, Coast, Ward, Coast, all Diamond): enemies around the player freeze (like in",
                "powder snow: slower, then 1 damage every 2 s once fully frozen) and water under the player turns to ice").push("blizzard");
    }

    public static final TrimToggle BLIZZARD = new TrimToggle(BUILDER, 3000);

    public static final ModConfigSpec.IntValue BLIZZARD_DURATION = BUILDER
            .comment("How long the snowstorm lasts")
            .defineInRange("durationTicks", 200, 20, 1200);

    public static final ModConfigSpec.DoubleValue BLIZZARD_RADIUS = BUILDER
            .comment("Enemies this close to the player freeze (blocks); it moves with the player")
            .defineInRange("radius", 8.0, 3.0, 24.0);

    public static final ModConfigSpec.IntValue BLIZZARD_FREEZE_SECONDS = BUILDER
            .comment("Seconds inside it takes to freeze completely")
            .defineInRange("freezeSeconds", 2, 1, 10);

    public static final ModConfigSpec.IntValue BLIZZARD_ICE_RADIUS = BUILDER
            .comment("Radius of the water that turns to (melting) ice under the player, like Frost Walker (0 = none)")
            .defineInRange("iceRadius", 3, 0, 8);

    static {
        BUILDER.pop();
        BUILDER.comment("Canhão Orbital (v1.3.2: Spire, Shaper, Raiser, Sentry, all Amethyst): a rod whose hook, once reeled in, marks the ground",
                "under it; after a moment TNT falls on it in rings around the mark, and the blast spreads out from the middle").push("orbitalCannon");
    }

    public static final TrimToggle ORBITAL_CANNON = new TrimToggle(BUILDER, 6000);

    public static final ModConfigSpec.DoubleValue ORBITAL_CANNON_RANGE = BUILDER
            .comment("How far the rod's hook can go (blocks)")
            .defineInRange("range", 40.0, 8.0, 64.0);

    public static final ModConfigSpec.IntValue ORBITAL_CANNON_ROD_TICKS = BUILDER
            .comment("Ticks the player has to cast the rod and reel it in (400 = 20 s); not using it costs no recharge")
            .defineInRange("rodTicks", 400, 100, 2400);

    public static final ModConfigSpec.IntValue ORBITAL_CANNON_DELAY = BUILDER
            .comment("Ticks between the mark and the TNT being dropped (the warning)")
            .defineInRange("delayTicks", 40, 0, 200);

    public static final ModConfigSpec.DoubleValue ORBITAL_CANNON_RADIUS = BUILDER
            .comment("Radius of the strike (blocks): the TNT fall in rings around the mark, out to here")
            .defineInRange("radius", 12.0, 2.0, 32.0);

    public static final ModConfigSpec.DoubleValue ORBITAL_CANNON_RING_SPACING = BUILDER
            .comment("Distance between two rings, and between two TNT of a ring (blocks). 12 and 3: 1 + 6 + 13 + 19 + 25 = 64 TNT")
            .defineInRange("ringSpacing", 3.0, 1.5, 8.0);

    public static final ModConfigSpec.IntValue ORBITAL_CANNON_RING_DELAY = BUILDER
            .comment("Ticks between the explosions of a ring and the next one out (the blast spreads from the middle)")
            .defineInRange("ringDelayTicks", 3, 0, 10);

    public static final ModConfigSpec.BooleanValue ORBITAL_CANNON_BREAK_BLOCKS = BUILDER
            .comment("Whether its explosions break blocks (false: they only hurt)")
            .define("breakBlocks", true);

    static {
        BUILDER.pop();
        BUILDER.comment("Deus do Sangue (v1.3.2: Snout/Gold helmet and boots, Rib/Redstone chestplate and leggings): Strength, and",
                "every arrow or firework loaded into a crossbow becomes a firework with many explosions").push("bloodGod");
    }

    public static final TrimToggle BLOOD_GOD = new TrimToggle(BUILDER, 2400);

    public static final ModConfigSpec.IntValue BLOOD_GOD_DURATION = BUILDER
            .comment("How long it lasts")
            .defineInRange("durationTicks", 400, 20, 2400);

    public static final ModConfigSpec.IntValue BLOOD_GOD_STRENGTH_LEVEL = BUILDER
            .comment("Strength level (0 = none)")
            .defineInRange("strengthLevel", 2, 0, 5);

    public static final ModConfigSpec.IntValue BLOOD_GOD_EXPLOSIONS = BUILDER
            .comment("Explosions in each firework it loads. A firework does 5 + 2 per explosion (7, the most a crafting table makes: 19),",
                    "in a radius of 5 blocks")
            .defineInRange("fireworkExplosions", 7, 1, 256);

    static {
        BUILDER.pop();
        BUILDER.comment("Guarda Perfeita (v1.3.2: Ward, Sentry, Ward, Sentry, all Iron): the player's shield blocks from every side,",
                "can't be disabled by an axe and blocks the moment it is raised; each blocked hit pushes the attacker back and",
                "gives absorption").push("perfectGuard");
    }

    public static final TrimToggle PERFECT_GUARD = new TrimToggle(BUILDER, 2400);

    public static final ModConfigSpec.IntValue PERFECT_GUARD_DURATION = BUILDER
            .comment("How long it lasts")
            .defineInRange("durationTicks", 200, 20, 1200);

    public static final ModConfigSpec.DoubleValue PERFECT_GUARD_KNOCKBACK = BUILDER
            .comment("Knockback on a melee attacker whose hit is blocked")
            .defineInRange("knockback", 0.8, 0.0, 3.0);

    public static final ModConfigSpec.DoubleValue PERFECT_GUARD_ABSORPTION = BUILDER
            .comment("Absorption gained for each blocked hit (2 = a heart)")
            .defineInRange("absorptionPerBlock", 1.0, 0.0, 8.0);

    public static final ModConfigSpec.DoubleValue PERFECT_GUARD_MAX_ABSORPTION = BUILDER
            .comment("The most absorption it gives")
            .defineInRange("maxAbsorption", 8.0, 0.0, 40.0);

    static {
        BUILDER.pop();
        BUILDER.comment("Um Contra Cem (v1.3.2: Flow on all 4 pieces, Amethyst): the more enemies (players and hostile mobs)",
                "around the player, the more Resistance and Strength").push("oneVsHundred");
    }

    public static final TrimToggle ONE_VS_HUNDRED = new TrimToggle(BUILDER, 2400);

    public static final ModConfigSpec.IntValue ONE_VS_HUNDRED_DURATION = BUILDER
            .comment("How long it lasts")
            .defineInRange("durationTicks", 240, 20, 1200);

    public static final ModConfigSpec.DoubleValue ONE_VS_HUNDRED_RADIUS = BUILDER
            .comment("Enemies this close count (blocks)")
            .defineInRange("radius", 8.0, 3.0, 32.0);

    public static final ModConfigSpec.IntValue ONE_VS_HUNDRED_ENEMIES_PER_LEVEL = BUILDER
            .comment("Enemies for each level of Resistance and Strength (1 since v1.3.3: 1 = level I, 2 = level II...; was 2)")
            .defineInRange("enemiesPerLevel", 1, 1, 10);

    public static final ModConfigSpec.IntValue ONE_VS_HUNDRED_MAX_LEVEL = BUILDER
            .comment("The highest level (Resistance IV would be 80% less damage)")
            .defineInRange("maxLevel", 3, 1, 5);

    static {
        BUILDER.pop();
        BUILDER.comment("Braço Direito (v1.3.2: Host, Dune, Host, Dune, all Gold): links the player to the nearest ally (same team);",
                "part of the damage the ally takes goes to the player, who gets Resistance and dashes to the ally when it is hit").push("rightHand");
    }

    public static final TrimToggle RIGHT_HAND = new TrimToggle(BUILDER, 2400);

    public static final ModConfigSpec.IntValue RIGHT_HAND_DURATION = BUILDER
            .comment("How long the link lasts")
            .defineInRange("durationTicks", 300, 20, 1200);

    public static final ModConfigSpec.DoubleValue RIGHT_HAND_RANGE = BUILDER
            .comment("How close the ally has to be to link (blocks); the link breaks at twice that")
            .defineInRange("range", 16.0, 4.0, 64.0);

    public static final ModConfigSpec.DoubleValue RIGHT_HAND_SHARE = BUILDER
            .comment("Part of the ally's damage the player takes instead (0.5 = half)")
            .defineInRange("sharedDamage", 0.5, 0.1, 1.0);

    public static final ModConfigSpec.IntValue RIGHT_HAND_RESISTANCE_LEVEL = BUILDER
            .comment("Resistance level on the player while linked (0 = none)")
            .defineInRange("resistanceLevel", 2, 0, 4);

    static {
        BUILDER.pop();
        BUILDER.comment("Piada Mortal (v1.3.2: Vex/Redstone, Wild/Gold, Vex/Lapis, Wild/Redstone): the player turns truly invisible",
                "and leaves running copies of itself; hitting a copy blinds and drains the one who hit it").push("deadlyJoke");
    }

    public static final TrimToggle DEADLY_JOKE = new TrimToggle(BUILDER, 2400);

    public static final ModConfigSpec.IntValue DEADLY_JOKE_DURATION = BUILDER
            .comment("How long the invisibility and the copies last")
            .defineInRange("durationTicks", 80, 20, 400);

    public static final ModConfigSpec.IntValue DEADLY_JOKE_DECOYS = BUILDER
            .comment("How many copies")
            .defineInRange("decoys", 3, 1, 8);

    public static final ModConfigSpec.IntValue DEADLY_JOKE_BLINDNESS = BUILDER
            .comment("Ticks of Blindness on who hits a copy")
            .defineInRange("blindnessTicks", 60, 0, 400);

    public static final ModConfigSpec.DoubleValue DEADLY_JOKE_DRAIN = BUILDER
            .comment("Health taken from who hits a copy and given to the player (2 = a heart)")
            .defineInRange("drain", 1.0, 0.0, 10.0);

    static {
        BUILDER.pop();
        BUILDER.comment("Horse Gambler (v1.3.3: Tide, Vex, Flow, Coast, all Gold): a horse race. The player picks the winning and the",
                "last horse, the players around bet on the winner; the right bets ride with the player (horse and spear), the wrong",
                "ones are slowed and weakened, the bets on the last horse much more. The rider who wins the duel against the other",
                "side gets its recharge back, one more Speed level and the ride again").push("horseGambler");
    }

    public static final TrimToggle HORSE_GAMBLER = new TrimToggle(BUILDER, 2400);

    public static final ModConfigSpec.IntValue HORSE_GAMBLER_DURATION = BUILDER
            .comment("How long the ride and the debuffs last, after the race")
            .defineInRange("durationTicks", 300, 20, 1200);

    public static final ModConfigSpec.DoubleValue HORSE_GAMBLER_RADIUS = BUILDER
            .comment("Players this close bet (blocks)")
            .defineInRange("radius", 10.0, 2.0, 32.0);

    public static final ModConfigSpec.IntValue HORSE_GAMBLER_PICK_TICKS = BUILDER
            .comment("Time the player has to pick the winning and the last horse (then they are random)")
            .defineInRange("pickTicks", 160, 20, 600);

    public static final ModConfigSpec.IntValue HORSE_GAMBLER_BET_TICKS = BUILDER
            .comment("Time the others have to bet (then their horse is random)")
            .defineInRange("betTicks", 160, 20, 600);

    public static final ModConfigSpec.IntValue HORSE_GAMBLER_RACE_TICKS = BUILDER
            .comment("How long the race itself runs on screen")
            .defineInRange("raceTicks", 100, 20, 400);

    public static final ModConfigSpec.IntValue HORSE_GAMBLER_SPEED_LEVEL = BUILDER
            .comment("Speed level of the riders' horses (the duel winner gets one more)")
            .defineInRange("speedLevel", 3, 1, 10);

    public static final ModConfigSpec.IntValue HORSE_GAMBLER_SHARPNESS = BUILDER
            .comment("Sharpness level of the riders' spear")
            .defineInRange("sharpnessLevel", 5, 0, 10);

    public static final ModConfigSpec.IntValue HORSE_GAMBLER_LOSER_SLOWNESS = BUILDER
            .comment("Slowness level of a wrong bet (0 = none)")
            .defineInRange("loserSlownessLevel", 1, 0, 10);

    public static final ModConfigSpec.IntValue HORSE_GAMBLER_LOSER_WEAKNESS = BUILDER
            .comment("Weakness level of a wrong bet (0 = none)")
            .defineInRange("loserWeaknessLevel", 1, 0, 10);

    public static final ModConfigSpec.IntValue HORSE_GAMBLER_LAST_SLOWNESS = BUILDER
            .comment("Slowness level of a bet on the last horse (0 = none)")
            .defineInRange("lastSlownessLevel", 3, 0, 10);

    public static final ModConfigSpec.IntValue HORSE_GAMBLER_LAST_WEAKNESS = BUILDER
            .comment("Weakness level of a bet on the last horse (0 = none)")
            .defineInRange("lastWeaknessLevel", 2, 0, 10);

    public static final ModConfigSpec.BooleanValue HORSE_GAMBLER_LAST_DARKNESS = BUILDER
            .comment("A bet on the last horse also gets Darkness")
            .define("lastDarkness", true);

    static {
        BUILDER.pop();
        BUILDER.comment("Copycat (v1.3.3: Raiser of Iron, Silence of Diamond, Sentry of Redstone, Coast of Gold): uses what the last",
                "player or mob the player killed had: a player's trim ability (set or combination) or, without one, its",
                "beneficial effects; a mob's power (a creeper's explosion, an enderman's teleport...). A mob without a power,",
                "or nothing killed yet: it doesn't go off and no recharge is spent").push("copycat");
    }

    public static final TrimToggle COPYCAT = new TrimToggle(BUILDER, 1800);

    public static final ModConfigSpec.IntValue COPYCAT_EFFECT_MAX_TICKS = BUILDER
            .comment("A copied effect lasts what it had left, up to this")
            .defineInRange("effectMaxTicks", 600, 20, 6000);

    public static final ModConfigSpec.IntValue COPYCAT_POWER_TICKS = BUILDER
            .comment("How long a copied mob power with a duration lasts (a slime's jumps, a wither skeleton's hits...)")
            .defineInRange("powerTicks", 300, 20, 1200);

    public static final ModConfigSpec.BooleanValue COPYCAT_BREAKS_BLOCKS = BUILDER
            .comment("Whether a copied creeper explosion breaks blocks")
            .define("breaksBlocks", false);

    static {
        BUILDER.pop();
        BUILDER.pop();
    }

    /** The two values every trim has: its own switch and its recharge (by its tier). */
    public static final class TrimToggle {
        public final ModConfigSpec.BooleanValue enabled;
        public final ModConfigSpec.IntValue cooldownTicks;

        TrimToggle(ModConfigSpec.Builder builder, int cooldown) {
            this.enabled = builder.comment("Enable this trim's ability").define("enabled", true);
            this.cooldownTicks = builder.comment("Recharge after the ability ends")
                    .defineInRange("cooldownTicks", cooldown, 0, 72000);
        }
    }

    static {
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ServerConfig() {}
}
