"""Sword (and generic melee) animations: parry, heavy attack, sword finisher.

"blade" pitch is an angle around the circle in the arm's plane: 0 = forward, 90 = up,
180 = back, 270 = down (so 200 = pointing back and 20 degrees down).
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402

SWORD = {"right": "sword"}

IDLE = {  # vanilla "holding an item" pose: animations end here so nothing pops when they stop
    "right_arm": {"rot": (-18, 0, 0), "pos": (0, 0, 0)},
    "blade": 8,
    "left_arm": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "torso": {"rot": (0, 0, 0)},
    "head": {"rot": (0, 0, 0)},
    "body": {"pos": (0, 0, 0)},
    "right_leg": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "left_leg": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
}


def legs(right, left, body_y=0.0, body_z=0.0, z=0.0, spread=2):
    return {
        "right_leg": {"rot": (right, 0, spread), "pos": (0, 0, z)},
        "left_leg": {"rot": (left, 0, -spread), "pos": (0, 0, z)},
        "body": {"pos": (0, body_y, body_z)},
    }


# ------------------------------------------------------------------ parry (0.45 s)
# Snaps the blade up across the body, takes the hit with a small recoil, then settles back.
PARRY_GUARD = {  # sword arm across, blade upright in front of the face, weight on the back foot
    "aim": {"hand": (8.5, -3.5, -1), "pitch": 66, "yaw": -62},
    "hands": {"left": (5.5, -4.5, -5.5)},
    "spine": {"lean": 2, "twist": 16, "curl": 6},
    "body": {"pos": (0, 0, 0.8)},
    "feet": {"right": (-5, 2.8, 30), "left": (4, -2.4, 8)},
}
PARRY = [
    (0.0, None, IDLE),
    (0.05, "easeOutExpo", PARRY_GUARD),
    (0.12, "easeOutQuad", {**PARRY_GUARD,  # the hit pushes us back and folds the arms
                           "aim": {"hand": (6, -2.8, -0.5), "pitch": 74, "yaw": -70},
                           "hands": {"left": (4, -4, -5.5)},
                           "spine": {"lean": -6, "twist": 22, "curl": 2},
                           "body": {"pos": (0, -0.6, 2.2)}}),
    (0.24, "easeOutSine", {**PARRY_GUARD, "body": {"pos": (0, -0.3, 1.4)}}),
    (0.45, "easeInOutSine", IDLE),
]

# ------------------------------------------------------------------ heavy attack
# Charge: raises the weapon over the shoulder, coils the torso and sinks into a wide stance.
HEAVY_COILED = {
    "aim": {"hand": (-3, 7.5, 6), "pitch": 160, "yaw": 14},  # back over the shoulder, tip level behind
    "hands": {"left": (8.5, -1.5, -2.5)},
    "spine": {"lean": -7, "twist": 34, "curl": -4},
    "body": {"pos": (0, -1.6, 1.2)},
    "feet": {"right": (-6.5, 3.2, 38), "left": (5, -2.6, 8)},
}
HEAVY_CHARGE = [
    (0.0, None, IDLE),
    (0.15, "easeOutCubic", {
        "aim": {"hand": (1.5, 3, 7.5), "pitch": 95, "yaw": 20},
        "hands": {"left": (6.5, -4.5, -4)},
        "spine": {"lean": -2, "twist": 18, "curl": 0},
        "body": {"pos": (0, -0.4, 0.4)},
        "feet": {"right": (-4, 2.8, 26), "left": (3, -2.4, 6)},
    }),
    (0.6, "easeOutBack", HEAVY_COILED),
]

# Swing: everything uncoils into one chop down in front, stepping in; heavy follow-through.
HEAVY_IMPACT = {
    "aim": {"hand": (9.5, -11.5, -1), "pitch": -46, "yaw": -14},
    "hands": {"left": (-6, -6, -9)},
    "spine": {"lean": 28, "twist": -30, "curl": 16},
    "body": {"pos": (0, -0.8, -1.8)},
    "feet": {"right": (8, 2.6, 4), "left": (-6.5, -2.6, 32)},
}
HEAVY_SWING = [
    (0.0, None, HEAVY_COILED),
    (0.055, "easeInQuad", {  # mid swing, the arm coming over, already stepping in
        "aim": {"hand": (11, 3, 3.5), "pitch": 46, "yaw": 2},
        "hands": {"left": (3, -6, -7)},
        "spine": {"lean": 8, "twist": -2, "curl": 6},
        "body": {"pos": (0, 0, -0.8)},
        "feet": {"right": (4, 2.8, 12, 1.5), "left": (-3, -2.6, 20)},
    }),
    (0.1, "easeOutExpo", HEAVY_IMPACT),
    (0.22, "easeOutSine", {**HEAVY_IMPACT, "aim": {"hand": (9, -12, -1.5), "pitch": -52, "yaw": -16},
                           "spine": {"lean": 30, "twist": -32, "curl": 18}}),
    (0.45, "easeInOutSine", IDLE),
]

# ------------------------------------------------------------------ sword finisher
# Face-off: low side guard, blade hidden behind the hip, left hand reaching toward the enemy;
# slow deep breathing.
STANCE_A = {
    "right_arm": {"rot": (-6, 2, 14), "pos": (0, 0, 1.0)},
    "blade": 205,
    "left_arm": {"rot": (-34, 14, -6), "pos": (0, 0, -1.0)},
    "torso": {"rot": (4, 18, 0)},
    "head": {"rot": (6, -10, 0)},
    **legs(12, -16, 0.0, 0.0, spread=4),
}
STANCE_B = {**STANCE_A,
            "right_arm": {"rot": (-8, 2, 15), "pos": (0, 0, 1.0)},
            "left_arm": {"rot": (-38, 14, -6), "pos": (0, 0, -1.0)},
            "torso": {"rot": (6, 17, 0)},
            "head": {"rot": (3, -10, 0)},
            **legs(13, -17, -0.2, 0.0, spread=4)}
STANCE = [
    (0.0, None, STANCE_A),
    (0.6, "easeInOutSine", STANCE_B),
    (1.2, "easeInOutSine", STANCE_A),
]

# Behind the enemy: sinks low, coils fully, the blade drawn back level for the final cut.
READY_HELD = {
    "right_arm": {"rot": (16, 12, 18), "pos": (0, 0, 1.6)},
    "blade": 182,
    "left_arm": {"rot": (-70, 22, -4), "pos": (0, 0, -1.6)},
    "torso": {"rot": (14, 30, 0)},
    "head": {"rot": (8, -16, 0)},
    **legs(26, -34, -0.6, 0.0, z=1.6, spread=5),
}
READY = [
    (0.0, None, STANCE_A),
    (0.1, "easeOutExpo", {**READY_HELD, "torso": {"rot": (16, 34, 0)},
                          **legs(28, -36, -0.8, 0.0, z=1.8, spread=5)}),
    (0.3, "easeInOutSine", READY_HELD),
]

# The enemy's leap (played on a player target): both hands on the hilt high over the head,
# knees tucked, arched back.
LEAP = [
    (0.0, None, {**IDLE}),
    (0.25, "easeOutBack", {
        "right_arm": {"rot": (-172, -10, 8), "pos": (0, 0, 0.4)},
        "blade": 150,
        "left_arm": {"rot": (-168, 18, -6), "pos": (0, 0, 0.4)},
        "torso": {"rot": (-12, 0, 0)},
        "head": {"rot": (-6, 0, 0)},
        "right_leg": {"rot": (-62, 0, 6), "pos": (0, 0, 0)},
        "left_leg": {"rot": (24, 0, -4), "pos": (0, 0, 0)},
        "body": {"pos": (0, 0, 0)},
    }),
]

def gameplay(keys):
    """In normal play the head keeps following where the player looks: drop the head bone."""
    return [(t, e, {k: v for k, v in p.items() if k != "head"}) for t, e, p in keys]


if __name__ == "__main__":
    main([
        ("parry", gameplay(PARRY), 0.45, False, SWORD, None),
        ("heavy_charge", gameplay(HEAVY_CHARGE), 0.6, "hold_on_last_frame", SWORD, None),
        ("heavy_swing", gameplay(HEAVY_SWING), 0.45, False, SWORD, None),
        ("finisher_stance", STANCE, 1.2, True, SWORD, None),
        ("finisher_ready", READY, 0.3, "hold_on_last_frame", SWORD, None),
        ("finisher_leap", LEAP, 0.25, "hold_on_last_frame", SWORD, None),
    ])
