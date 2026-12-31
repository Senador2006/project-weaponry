"""Left-click attacks (v1.4.0): one short animation per swing, chained by client/AttackAnimations.

They replace vanilla's flat arm swing in third person. The hit lands on the click, so there is no
slow wind-up: the first key is already coiled (the 1-tick fade-in brings the player there), the
blade crosses the target at 0.08-0.1 s, and the rest is follow-through and recovery to the vanilla
"holding an item" pose. The head isn't animated (it would lock the look).

  attack_sword_1/2/3     0.45 s  diagonal cut to the left, backhand to the right, chop over the head
  attack_dual_1/2        0.4 s   right cut, left cut (mirror): dual wield alternates the hands
  attack_axe_1/2         0.5 s   heavy diagonal chop, rising backhand
  attack_mace_1/2        0.5 s   overhead smash, sideways blow
  attack_dagger_1/2      0.3 s   hooked slash down, reversed-grip stab
  attack_dagger_left     0.3 s   the off hand's dagger (Gêmeas and Main-gauche)
  attack_spear           0.4 s   two-handed thrust
  attack_trident         0.4 s   one-handed thrust
  attack_scythe_1/2      0.5 s   reaping sweep to the left, then back to the right
  attack_punch_1/2       0.3 s   jab with the right, jab with the left (gloves)
  attack_katana_1/2/3    0.4 s   two-handed: kesa cut, rising cut, straight cut
  attack_staff_1/2       0.4 s   two-handed strike with one end, then the other
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main, mirrored  # noqa: E402

SWORD, AXE, MACE, DAGGER = {"right": "sword"}, {"right": "axe"}, {"right": "mace"}, {"right": "dagger"}
SPEAR, SCYTHE = {"right": "spear"}, {"right": "scythe"}

IDLE = {
    "right_arm": {"rot": (-18, 0, 0), "pos": (0, 0, 0)},
    "right_item": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "left_arm": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "torso": {"rot": (0, 0, 0)},
    "body": {"pos": (0, 0, 0)},
    "right_leg": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "left_leg": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
}

# Stances: feet are (forward, right, yaw).
RIGHT_BACK = {"feet": {"right": (-4.5, 2.6, 26), "left": (4, -2.2, 6)}}
RIGHT_IN = {"feet": {"right": (6, 2.4, 4), "left": (-5, -2.4, 26)}}
LEFT_IN = {"feet": {"right": (-5.5, 2.6, 28), "left": (5.5, -2.2, 4)}}
WIDE = {"feet": {"right": (3, 3.6, 16), "left": (-3.5, -3.4, 22)}}


def pose(hand, pitch, yaw, lean, twist, stance, off=None, curl=6, body=(0, 0, 0), tilt=0, **more):
    """off: the free hand; None = it's on the weapon (give "grab") or left to `more`."""
    p = {"aim": {"hand": hand, "pitch": pitch, "yaw": yaw},
         "spine": {"lean": lean, "twist": twist, "tilt": tilt, "curl": curl},
         "body": {"pos": body}, **stance, **more}
    if off is not None:
        p["hands"] = {"left": off}
    return p


def swing(coil, mid, end, length=0.45, hit=0.08, settle=None):
    """coil -> through the target at `hit` -> follow-through, a short hang, and back to idle."""
    return [
        (0.0, None, coil),
        (hit - 0.045, "easeOutSine", coil),
        (hit, "easeInQuad", mid),
        (hit + 0.06, "easeOutCubic", end),
        (hit + 0.14, "easeOutSine", settle or end),
        (length, "easeInOutSine", IDLE),
    ]


# ================================================================== sword
SWORD_1 = swing(  # high right to low left, stepping in with the right foot
    pose((1, 3, 8), 62, 40, 0, 26, RIGHT_BACK, off=(8, -5, -3)),
    pose((11.5, -2.5, 3), 8, 6, 11, -4, RIGHT_IN, off=(3, -8, -6), body=(0, 0, -0.8)),
    pose((6.5, -9.5, -5), -26, -62, 16, -30, RIGHT_IN, off=(-4, -8, -8), curl=9, body=(0, 0, -1)))
SWORD_2 = swing(  # backhand, left to right at chest height
    pose((5, -5, -5.5), 6, -100, 8, -32, RIGHT_IN, off=(4, -7, -6)),
    pose((12, -4, 2), 2, -8, 10, -2, LEFT_IN, off=(1, -8, -8), body=(0, 0, -0.6)),
    pose((6, -4.5, 11), 4, 82, 8, 30, LEFT_IN, off=(4, -9, -7), body=(0, 0, -0.8)))
SWORD_3 = swing(  # over the head and straight down, the whole body folding into it
    pose((-1, 7.5, 5), 118, 0, -8, 12, LEFT_IN, off=(6, 1, -4), curl=-6, body=(0, 0, 0.4)),
    pose((12, 0, 2.5), 24, 0, 10, -8, RIGHT_IN, off=(1, -7, -7), curl=9, body=(0, 0, -1)),
    pose((9.5, -10.5, 1.5), -38, -6, 24, -16, RIGHT_IN, off=(-6, -7, -8), curl=14, body=(0, 0, -1.4)),
    length=0.5, hit=0.09)

# ================================================================== dual swords
DUAL_1 = swing(
    pose((1, 3, 8.5), 52, 55, 2, 24, LEFT_IN, off=(6, -7, -4)),
    pose((11.5, -3.5, 3), 4, 4, 12, -6, WIDE, off=(1, -8, -8), body=(0, 0, -0.6)),
    pose((6.5, -8, -4.5), -16, -70, 14, -30, WIDE, off=(-4, -6, -9), body=(0, 0, -0.8)),
    length=0.4, hit=0.075)

# ================================================================== axe
AXE_1 = swing(  # from behind the shoulder, falls with the weight of the body
    pose((-2, 6, 7), 122, 24, -5, 30, RIGHT_BACK, off=(8, -2, -3), curl=-4, body=(0, 0, 0.4)),
    pose((11.5, -1, 3), 22, 4, 12, -2, RIGHT_IN, off=(2, -8, -6), curl=9, body=(0, 0, -1)),
    pose((7.5, -11, -3), -44, -34, 25, -28, RIGHT_IN, off=(-5, -8, -8), curl=13, body=(0, 0, -1.2)),
    length=0.5, hit=0.095)
AXE_2 = swing(  # comes back up from the low left
    pose((5.5, -11, -4), -40, -58, 20, -32, RIGHT_IN, off=(3, -10, -5), curl=10),
    pose((12, -4, 2.5), 6, -4, 8, -2, LEFT_IN, off=(1, -8, -8), body=(0, 0, -0.6)),
    pose((6, 4.5, 10), 52, 62, -3, 32, LEFT_IN, off=(3, -10, -7), curl=-2, body=(0, 0, -0.4)),
    length=0.5, hit=0.095)

# ================================================================== mace
MACE_1 = swing(
    pose((-2, 8, 4.5), 130, 4, -9, 16, LEFT_IN, off=(8, -3, -4), curl=-7, body=(0, 0, 0.5)),
    pose((12, 0.5, 3), 26, 0, 12, -6, RIGHT_IN, off=(0, -6, -8), curl=10, body=(0, 0, -1)),
    pose((9.5, -11, 1.5), -46, -4, 28, -14, RIGHT_IN, off=(-4, -6, -9), curl=16, body=(0, 0, -1.6)),
    length=0.5, hit=0.1)
MACE_2 = swing(
    pose((-1, -3, 11), 14, 85, 4, 34, RIGHT_BACK, off=(7, -5, -4)),
    pose((11.5, -4, 3), 2, 6, 12, -6, RIGHT_IN, off=(0, -8, -8), body=(0, 0, -1)),
    pose((4.5, -6, -6.5), -8, -88, 12, -40, RIGHT_IN, off=(-6, -6, -8), curl=8, body=(0, 0, -1)),
    length=0.5, hit=0.1)

# ================================================================== dagger (reversed grip: pitch 180+ = blade behind the fist)
DAGGER_1 = swing(  # a hook: the fist goes across, the blade trailing under it
    pose((3, 1.5, 9), -70, 60, 6, 26, RIGHT_BACK, off=(8, -3, -2)),
    pose((11.5, -2.5, 2.5), -40, 30, 14, -8, RIGHT_IN, off=(4, -4, -5), body=(0, 0, -0.8)),
    pose((6, -7, -6), -30, -20, 16, -34, RIGHT_IN, off=(1, -6, -7), curl=9, body=(0, 0, -1)),
    length=0.3, hit=0.07)
DAGGER_2 = swing(  # hammer stab from above
    pose((4, 7, 4), -10, 10, 0, 18, LEFT_IN, off=(8, -3, -3), curl=0),
    pose((11.5, 0.5, 2.5), -48, 4, 14, -8, RIGHT_IN, off=(3, -5, -6), curl=9, body=(0, 0, -0.8)),
    pose((10, -7.5, 1), -78, 0, 23, -18, RIGHT_IN, off=(-2, -6, -8), curl=13, body=(0, 0, -1.2)),
    length=0.3, hit=0.07)

# ================================================================== spear and trident
SPEAR_THRUST = swing(
    pose((-3, -7, 6), 3, -2, 4, 34, {"feet": {"right": (-5, 2.8, 34), "left": (4, -2.2, 6)}}, grab=0.6),
    pose((10, -5.5, 3), 1, -2, 14, 8, {"feet": {"right": (-7, 2.6, 30), "left": (7, -2.2, 4)}}, grab=0.45, body=(0, 0, -1)),
    pose((11, -5.5, 3), 0, -2, 16, 6, {"feet": {"right": (-7, 2.6, 30), "left": (7, -2.2, 4)}}, grab=0.45, curl=8, body=(0, 0, -1.2)),
    length=0.4, hit=0.08)

TRIDENT = swing(
    pose((-2, 3, 7.5), 6, 0, -2, 32, {"feet": {"right": (-5, 2.8, 34), "left": (4, -2.2, 6)}}, off=(8, -1, -3), curl=0),
    pose((11, 0, 3), -4, 0, 14, -8, RIGHT_IN, off=(1, -6, -8), curl=8, body=(0, 0, -1)),
    pose((13, -2.5, 2.5), -9, -2, 18, -18, RIGHT_IN, off=(-3, -7, -8), curl=9, body=(0, 0, -1.4)),
    length=0.4, hit=0.08)

# ================================================================== scythe
SCYTHE_1 = swing(  # a wide reap at the waist, both hands on the snath
    pose((3, -7, 7), 2, 88, 8, 40, RIGHT_BACK, grab=(0.3, 0.75)),
    pose((9, -8, 3), -10, 8, 15, 4, WIDE, grab=(0.35, 0.7), curl=9, body=(0, 0, -0.6)),
    pose((6.5, -8, -3.5), -6, -84, 12, -38, WIDE, grab=(0.2, 0.7), curl=8, body=(0, 0, -0.8)),
    length=0.5, hit=0.1)
SCYTHE_2 = swing(  # the way back, higher
    pose((5.5, -7, -4), 2, -92, 8, -40, WIDE, grab=(0.2, 0.7)),
    pose((10, -4, 2.5), 8, -4, 9, 0, LEFT_IN, grab=(0.3, 0.7), body=(0, 0, -0.6)),
    pose((5, -3, 7.5), 20, 78, 3, 38, LEFT_IN, grab=(0.3, 0.8), curl=2, body=(0, 0, -0.6)),
    length=0.5, hit=0.1)


# ================================================================== gloves
def punch(right, left, lean, twist, stance, curl=6, body=(0, 0, 0)):
    return {"hands": {"right": right, "left": left}, "spine": {"lean": lean, "twist": twist, "curl": curl},
            "body": {"pos": body}, **stance}


BOXER = {"feet": {"right": (-4, 2.8, 30), "left": (4, -2.4, 8)}}
JAB = [
    (0.0, None, punch((4.5, -4.5, 6), (7.5, -2, -3), 5, 20, BOXER)),
    (0.03, "easeOutSine", punch((4, -4.5, 6.4), (7.5, -2, -3), 5, 24, BOXER)),
    (0.07, "easeOutExpo", punch((15, -1.5, 1.5), (5, -3, -4), 12, -28, BOXER, 8, (0, 0, -1.4))),
    (0.12, "easeOutSine", punch((14.6, -1.8, 1.5), (5, -3, -4), 12, -28, BOXER, 8, (0, 0, -1.4))),
    (0.2, "easeInOutSine", punch((6.5, -4, 4), (7, -3, -3.5), 6, 2, BOXER)),
    (0.3, "easeInOutSine", IDLE),
]

# ================================================================== katana (both hands on the hilt)
HILT = (0.0, 0.12)
KATANA_1 = swing(  # kesa: high right to low left
    pose((3, 5, 5), 104, 20, -4, 20, RIGHT_BACK, grab=HILT, curl=-3),
    pose((10.5, -2, 1.5), 14, 4, 10, -2, RIGHT_IN, grab=HILT, curl=8, body=(0, 0, -0.9)),
    pose((6.5, -10, -2.5), -30, -50, 18, -24, RIGHT_IN, grab=HILT, curl=11, body=(0, 0, -1.1)),
    length=0.4)
KATANA_2 = swing(  # rising: low left to high right
    pose((5.5, -10, -3), -26, -76, 14, -28, RIGHT_IN, grab=HILT, curl=9),
    pose((10.5, -4, 1), 4, -8, 8, -2, LEFT_IN, grab=HILT, body=(0, 0, -0.7)),
    pose((6, 1.5, 5.5), 46, 56, -1, 24, LEFT_IN, grab=HILT, curl=0, body=(0, 0, -0.6)),
    length=0.4)
KATANA_3 = swing(  # men: straight down the middle
    pose((2, 7, 2), 128, 0, -8, 0, LEFT_IN, grab=HILT, curl=-7, body=(0, 0, 0.4)),
    pose((11, -1, 1), 18, 0, 10, 0, RIGHT_IN, grab=HILT, curl=9, body=(0, 0, -1)),
    pose((9, -9, 0.5), -24, 0, 22, 0, RIGHT_IN, grab=HILT, curl=13, body=(0, 0, -1.4)),
    length=0.45, hit=0.09)

# ================================================================== staff (hands a third from each end)
STAFF_1 = swing(  # the far end comes over from the right
    pose((2, -6.5, 6), 30, 26, 2, 30, RIGHT_BACK, grab=0.6),
    pose((7, -7, 3.5), 6, -4, 12, 0, RIGHT_IN, grab=0.6, curl=8, body=(0, 0, -0.8)),
    pose((4.5, -9, 0.5), -16, -46, 16, -26, RIGHT_IN, grab=0.6, curl=9, body=(0, 0, -1)),
    length=0.4)
STAFF_2 = swing(  # and back from the left
    pose((4, -9, 0), -4, -62, 10, -32, RIGHT_IN, grab=0.6),
    pose((7.5, -6.5, 3), 4, -6, 10, 0, LEFT_IN, grab=0.6, body=(0, 0, -0.7)),
    pose((3, -4.5, 7), 14, 46, 6, 30, LEFT_IN, grab=0.62, body=(0, 0, -0.7)),
    length=0.4)

if __name__ == "__main__":
    main([
        ("attack_sword_1", SWORD_1, 0.45, False, SWORD, None),
        ("attack_sword_2", SWORD_2, 0.45, False, SWORD, None),
        ("attack_sword_3", SWORD_3, 0.5, False, SWORD, None),
        ("attack_dual_1", DUAL_1, 0.4, False, {"right": "sword", "left": "sword"}, None),
        ("attack_dual_2", mirrored(DUAL_1, {"right": "sword", "left": "sword"}), 0.4, False, {"right": "sword", "left": "sword"}, None),
        ("attack_axe_1", AXE_1, 0.5, False, AXE, None),
        ("attack_axe_2", AXE_2, 0.5, False, AXE, None),
        ("attack_mace_1", MACE_1, 0.5, False, MACE, None),
        ("attack_mace_2", MACE_2, 0.5, False, MACE, None),
        ("attack_dagger_1", DAGGER_1, 0.3, False, DAGGER, None),
        ("attack_dagger_2", DAGGER_2, 0.3, False, DAGGER, None),
        ("attack_dagger_left", mirrored(DAGGER_1, DAGGER), 0.3, False, {"left": "dagger"}, None),
        ("attack_spear", SPEAR_THRUST, 0.4, False, SPEAR, None),
        ("attack_trident", TRIDENT, 0.4, False, SPEAR, None),
        ("attack_scythe_1", SCYTHE_1, 0.5, False, SCYTHE, None),
        ("attack_scythe_2", SCYTHE_2, 0.5, False, SCYTHE, None),
        ("attack_punch_1", JAB, 0.3, False, {}, None),
        ("attack_punch_2", mirrored(JAB, {}), 0.3, False, {}, None),
        ("attack_katana_1", KATANA_1, 0.4, False, SWORD, None),
        ("attack_katana_2", KATANA_2, 0.4, False, SWORD, None),
        ("attack_katana_3", KATANA_3, 0.45, False, SWORD, None),
        ("attack_staff_1", STAFF_1, 0.4, False, SPEAR, None),
        ("attack_staff_2", STAFF_2, 0.4, False, SPEAR, None),
    ])
