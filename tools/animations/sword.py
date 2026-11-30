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
PARRY_GUARD = {
    "right_arm": {"rot": (-74, -34, 0), "pos": (0, 0, -0.6)},
    "blade": 72,
    "left_arm": {"rot": (-36, 18, -8), "pos": (0, 0, -0.6)},
    "torso": {"rot": (-3, 14, 0)},
    "head": {"rot": (4, 0, 0)},
    **legs(12, -14, -0.0, 0.6),
}
PARRY = [
    (0.0, None, IDLE),
    (0.05, "easeOutExpo", PARRY_GUARD),
    (0.12, "easeOutQuad", {**PARRY_GUARD,  # the hit pushes us back a hair
                           "right_arm": {"rot": (-80, -30, 2), "pos": (0, 0, 0.6)},
                           "blade": 78, "torso": {"rot": (-7, 16, 0)},
                           **legs(16, -16, -0.1, 1.4)}),
    (0.22, "easeOutSine", {**PARRY_GUARD, **legs(14, -14, 0.0, 1.0)}),
    (0.45, "easeInOutSine", IDLE),
]

# ------------------------------------------------------------------ heavy attack
# Charge: raises the weapon over the shoulder, coils the torso and sinks into a wide stance.
HEAVY_COILED = {
    "right_arm": {"rot": (-158, 8, 14), "pos": (0, 0, 1.0)},
    "blade": 205,  # back over the shoulder, tip a little down
    "left_arm": {"rot": (-58, 16, -8), "pos": (0, 0, -1.2)},
    "torso": {"rot": (-6, 24, 0)},
    "head": {"rot": (4, -8, 0)},
    **legs(16, -22, -0.1, 0.4, spread=4),
}
HEAVY_CHARGE = [
    (0.0, None, IDLE),
    (0.15, "easeOutCubic", {
        "right_arm": {"rot": (-118, 4, 10), "pos": (0, 0, 0.6)},
        "blade": 120,
        "left_arm": {"rot": (-40, 12, -6), "pos": (0, 0, -0.6)},
        "torso": {"rot": (-3, 14, 0)},
        "head": {"rot": (2, -4, 0)},
        **legs(8, -12, 0.0, 0.2, spread=3),
    }),
    (0.6, "easeOutBack", HEAVY_COILED),
]

# Swing: everything uncoils into one chop down in front, stepping in; heavy follow-through.
HEAVY_IMPACT = {
    "right_arm": {"rot": (-38, -10, 0), "pos": (0, 0, -2.0)},
    "blade": -48,
    "left_arm": {"rot": (24, -4, -22), "pos": (0, 0, 1.2)},
    "torso": {"rot": (20, -16, 0)},
    "head": {"rot": (10, 0, 0)},
    **legs(30, -38, -0.6, -1.0, z=2.2, spread=4),
}
HEAVY_SWING = [
    (0.0, None, HEAVY_COILED),
    (0.05, "easeInQuad", {  # mid swing, blade overhead, already stepping in
        "right_arm": {"rot": (-128, -4, 6), "pos": (0, 0, -0.8)},
        "blade": 70,
        "left_arm": {"rot": (-20, 4, -14), "pos": (0, 0, 0)},
        "torso": {"rot": (8, 0, 0)},
        "head": {"rot": (4, 0, 0)},
        **legs(20, -30, -0.3, -0.4, z=1.0, spread=4),
    }),
    (0.1, "easeOutExpo", HEAVY_IMPACT),
    (0.2, "easeOutSine", {**HEAVY_IMPACT, "right_arm": {"rot": (-32, -10, 0), "pos": (0, 0, -1.8)},
                          "blade": -56, **legs(30, -38, -0.7, -1.0, z=2.2, spread=4)}),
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
