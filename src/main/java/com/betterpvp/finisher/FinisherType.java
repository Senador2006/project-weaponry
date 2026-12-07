package com.betterpvp.finisher;

import com.betterpvp.combo.ComboType;

/** Which finisher cutscene plays; each one belongs to a combo whose perk enables it. */
public enum FinisherType {
    SWORD(ComboType.SWORD),
    DUAL(ComboType.DUAL),
    AXE(ComboType.AXE),
    MACE(ComboType.MACE),
    /** Bow: started by an arrow hit, not a melee hit. */
    BOW(ComboType.BOW, true),
    /** CartPvP variant of the bow finisher. */
    CART(ComboType.CART, true),
    /** Trident: started by a thrown trident hitting the target. */
    TRIDENT(ComboType.TRIDENT, true),
    /** Crossbow: started by one of the perk's homing bolts hitting the target. */
    CROSSBOW(ComboType.CROSSBOW, true),
    /** Spear: started by a spear hit (jab or charge) with either spear perk active. */
    SPEAR(ComboType.SPEAR_PIERCE),
    /** Sword finisher started by a stab (the plain SWORD one is for every other hit). */
    SWORD_STAB(ComboType.SWORD),
    /** Mace finisher started by the mace chain (the plain MACE one is for melee hits). */
    MACE_CHAIN(ComboType.MACE, true),
    /** Dupla Guardião (sword + shield): a normal hit or a stab with the Guardião perk. */
    GUARDIAN(ComboType.GUARDIAN),
    /** Dupla Muralha (axe + shield): a hit with the Muralha perk. */
    BULWARK(ComboType.BULWARK),
    /** Dagger (v0.3.0): a dagger hit with the Golpe Mortal perk. */
    DAGGER(ComboType.DAGGER),
    /** Scythe (v0.3.0): a scythe hit or uppercut with the Colheita perk. */
    SCYTHE(ComboType.SCYTHE),
    /** Glove (v0.3.0): a punch or Soco Pesado with the Barragem perk. */
    GLOVE(ComboType.GLOVE),
    /** Katana (v1.2.0): a hit or Corte with the Iaido perk; the damage waits for the sheath. */
    KATANA(ComboType.KATANA),
    /** Bastão (v1.2.0): a hit or Varredura with the Dispersão perk. */
    STAFF(ComboType.STAFF);

    public final ComboType combo;
    /** Started by an arrow hitting the target instead of a melee hit. */
    public final boolean ranged;

    FinisherType(ComboType combo) {
        this(combo, false);
    }

    FinisherType(ComboType combo, boolean ranged) {
        this.combo = combo;
        this.ranged = ranged;
    }

    private static final FinisherType[] VALUES = values();

    public static FinisherType byId(int id) {
        return VALUES[Math.floorMod(id, VALUES.length)];
    }
}
