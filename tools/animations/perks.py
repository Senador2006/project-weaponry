"""Combo perks (v1.4.0): a short flourish when a combo's perk starts, one per kind of weapon.

They play on the attack layer once the swing that finished the combo is over, and any new attack
cuts them short (client/AttackAnimations), so they never cost a hit. Only the arms, the items and
the torso move: the legs stay vanilla and the player keeps walking or running under them. The head
isn't animated (it would lock the look).

  perk_blade   0.6 s   the sword spun once in the hand, then a salute (sword, katana, one-handed duplas)
  perk_dual    0.55 s  both blades crossed with a clash, then thrown open (dual wield, Gêmeas)
  perk_heavy   0.65 s  the weapon thrown up over the head with a roar, down onto the shoulder
                       (axe, mace, Muralha, Rompe-Terra, Martelo do Trovão)
  perk_pole    0.7 s   the shaft twirled twice in front, then snapped under the arm
                       (spear, trident, staff, scythe, Alabarda)
  perk_dagger  0.5 s   the dagger flipped to the other grip and back
  perk_fists   0.55 s  the fists knocked together twice, then the guard opened (gloves)
  perk_ranged  0.5 s   the weapon pulled in to the chest and a clenched fist (bow, crossbows, TNT)
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402

HOLD = {
    "right_arm": {"rot": (-18, 0, 0), "pos": (0, 0, 0)},
    "right_item": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "left_arm": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "left_item": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "torso": {"rot": (0, 0, 0)},
}
EMPTY = {k: v for k, v in HOLD.items() if not k.endswith("_item")}


def torso(lean=0, twist=0, tilt=0):
    return {"torso": {"rot": (lean, twist, tilt)}}


def twirl(hand, start, turns, t0, t1, body, steps=4):
    """The weapon spun in a fist that stays at `hand`: a key every quarter turn."""
    out = []
    n = max(1, round(abs(turns) * steps))
    for i in range(1, n + 1):
        out.append((t0 + (t1 - t0) * i / n, "linear", {**body, "right_arm": hand, "blade": start + 360.0 * turns * i / n}))
    return out


FRONT = {"rot": (-62, -10, 0), "bend": -50}
SALUTE = {"right_arm": {"rot": (-70, -26, 0), "bend": -72}, "blade": 92, "left_arm": {"rot": (16, 0, -16), "bend": -14}, **torso(-5, 6)}
BLADE = [
    (0.0, None, HOLD),
    (0.08, "easeOutQuad", {"right_arm": FRONT, "blade": 20, "left_arm": {"rot": (-10, 0, -14), "bend": -20}, **torso(3, 10)}),
    *twirl(FRONT, 20, 1, 0.08, 0.26, {"left_arm": {"rot": (-10, 0, -14), "bend": -20}, **torso(3, 10)}),
    (0.34, "easeOutBack", {**SALUTE, "blade": 452}),
    (0.44, "easeOutSine", {**SALUTE, "blade": 450}),
    (0.6, "easeInOutSine", {**HOLD, "right_item": {"rot": (-360, 0, 0), "pos": (0, 0, 0)}}),
]

DUALS = {"right": "sword", "left": "sword"}
CROSS = {"right_arm": {"rot": (-84, -34, 0), "bend": -28}, "blade": 62, "left_arm": {"rot": (-84, 34, 0), "bend": -28}, "left_blade": 62, **torso(8)}
OPEN = {"right_arm": {"rot": (-40, 58, 22), "bend": -10}, "blade": 12, "left_arm": {"rot": (-40, -58, -22), "bend": -10}, "left_blade": 12, **torso(-9)}
DUAL = [
    (0.0, None, HOLD),
    (0.1, "easeOutQuad", {**OPEN, "right_arm": {"rot": (-60, 40, 10), "bend": -40}, "left_arm": {"rot": (-60, -40, -10), "bend": -40}, **torso(-4)}),
    (0.18, "easeInQuad", CROSS),
    (0.25, "easeOutSine", {**CROSS, "blade": 68, "left_blade": 68}),
    (0.33, "easeOutExpo", OPEN),
    (0.42, "easeOutSine", {**OPEN, **torso(-10)}),
    (0.55, "easeInOutSine", HOLD),
]

ROAR = {"right_arm": {"rot": (-168, 14, 8), "bend": -12}, "blade": 84, "left_arm": {"rot": (24, -10, -44), "bend": -46}, **torso(-13, 6)}
HEAVY = [
    (0.0, None, HOLD),
    (0.1, "easeOutQuad", {"right_arm": {"rot": (10, 0, 8), "bend": -30}, "blade": -20, "left_arm": {"rot": (-40, 10, 0), "bend": -40}, **torso(14, 4)}),
    (0.22, "easeOutBack", ROAR),
    (0.4, "easeOutSine", {**ROAR, "blade": 88, **torso(-15, 6)}),
    (0.65, "easeInOutSine", HOLD),
]

SPEAR = {"right": "spear"}
POLE_ARM = {"rot": (-78, -8, 0), "bend": -20}
POLE_BODY = {"left_arm": {"rot": (-20, 0, -24), "bend": -30}, **torso(2, 8)}
TUCKED = {"right_arm": {"rot": (14, 6, 10), "bend": -46}, "blade": 726, "left_arm": {"rot": (-58, 8, 0), "bend": -34}, **torso(6, 24)}
POLE = [
    (0.0, None, HOLD),
    (0.08, "easeOutQuad", {"right_arm": POLE_ARM, "blade": 30, **POLE_BODY}),
    *twirl(POLE_ARM, 30, 1.75, 0.08, 0.38, POLE_BODY),
    (0.46, "easeOutBack", TUCKED),
    (0.55, "easeOutSine", TUCKED),
    (0.7, "easeInOutSine", {**HOLD, "right_item": {"rot": (-720, 0, 0), "pos": (0, 0, 0)}}),
]

KNIFE = {"right": "dagger"}
FLIP = {"rot": (-66, -18, 0), "bend": -44}
KNIFE_BODY = {"left_arm": {"rot": (-12, 0, -10), "bend": -26}, **torso(8, 12)}
DAGGER = [
    (0.0, None, HOLD),
    (0.07, "easeOutQuad", {"right_arm": FLIP, "blade": 215, **KNIFE_BODY}),
    *twirl(FLIP, 215, 1, 0.07, 0.27, KNIFE_BODY),
    (0.37, "easeOutBack", {"right_arm": {"rot": (-52, -30, 0), "bend": -70}, "blade": 560, **KNIFE_BODY, **torso(12, 18)}),
    (0.5, "easeInOutSine", {**HOLD, "right_item": {"rot": (-360, 0, 0), "pos": (0, 0, 0)}}),
]


def fists(x, y, bend, lean):
    return {"right_arm": {"rot": (x, -y, 0), "bend": -bend}, "left_arm": {"rot": (x, y, 0), "bend": -bend}, **torso(lean)}


APART, KNOCK = fists(-58, -6, 78, 0), fists(-62, 34, 62, 6)
FISTS = [
    (0.0, None, EMPTY),
    (0.08, "easeOutQuad", APART),
    (0.14, "easeInQuad", KNOCK),
    (0.2, "easeOutQuad", fists(-60, 6, 72, 3)),
    (0.26, "easeInQuad", KNOCK),
    (0.36, "easeOutBack", {"right_arm": {"rot": (-34, 36, 26), "bend": -88}, "left_arm": {"rot": (-34, -36, -26), "bend": -88}, **torso(-9)}),
    (0.55, "easeInOutSine", EMPTY),
]
RANGED = [
    (0.0, None, EMPTY),
    (0.1, "easeOutQuad", {"right_arm": {"rot": (-50, -24, 0), "bend": -78}, "left_arm": {"rot": (-112, 10, 0), "bend": -50}, **torso(-6, 6)}),
    (0.2, "easeInQuad", {"right_arm": {"rot": (-46, -28, 0), "bend": -84}, "left_arm": {"rot": (-44, 8, -10), "bend": -100}, **torso(9, 10)}),
    (0.32, "easeOutSine", {"right_arm": {"rot": (-46, -28, 0), "bend": -84}, "left_arm": {"rot": (-42, 8, -10), "bend": -104}, **torso(7, 10)}),
    (0.5, "easeInOutSine", EMPTY),
]

if __name__ == "__main__":
    main([
        ("perk_blade", BLADE, 0.6, False, {"right": "sword"}, None),
        ("perk_dual", DUAL, 0.55, False, DUALS, None),
        ("perk_heavy", HEAVY, 0.65, False, {"right": "axe"}, None),
        ("perk_pole", POLE, 0.7, False, SPEAR, None),
        ("perk_dagger", DAGGER, 0.5, False, KNIFE, None),
        ("perk_fists", FISTS, 0.55, False, {}, None),
        ("perk_ranged", RANGED, 0.5, False, {}, None),
    ])
