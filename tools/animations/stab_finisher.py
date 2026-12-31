import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402
from rig import dummy  # noqa: E402

# Shared walk-cycle poses (frame 0 / frame 0.4 of the 0.8 s loop).
CARRY_A = {"rot": (-12, 0, 8)}
CARRY_B = {"rot": (-2, 0, 8)}
CARRY_BLADE = -35

WALK = [
    (0.0, None, {
        "right_arm": CARRY_A, "blade": CARRY_BLADE,
        "left_arm": {"rot": (16, 0, -4)},
        "torso": {"rot": (3, 4, 0)},
        "head": {"rot": (-4, 0, 0)},
        "right_leg": {"rot": (-22, 0, 0)}, "left_leg": {"rot": (22, 0, 0)},
        "body": {"pos": (0, 0, 0)},
    }),
    (0.2, "easeInOutSine", {"body": {"pos": (0, -0.5, 0)}}),
    (0.4, "easeInOutSine", {
        "right_arm": CARRY_B, "blade": CARRY_BLADE,
        "left_arm": {"rot": (-14, 0, -4)},
        "torso": {"rot": (3, -4, 0)},
        "right_leg": {"rot": (22, 0, 0)}, "left_leg": {"rot": (-22, 0, 0)},
        "body": {"pos": (0, 0, 0)},
    }),
    (0.6, "easeInOutSine", {"body": {"pos": (0, -0.5, 0)}}),
    (0.8, "easeInOutSine", {
        "right_arm": CARRY_A, "blade": CARRY_BLADE,
        "left_arm": {"rot": (16, 0, -4)},
        "torso": {"rot": (3, 4, 0)},
        "head": {"rot": (-4, 0, 0)},
        "right_leg": {"rot": (-22, 0, 0)}, "left_leg": {"rot": (22, 0, 0)},
        "body": {"pos": (0, 0, 0)},
    }),
]

# Plays at THRUST (tick 12); the blade goes in at 0.2 s (tick 16 = PLUNGE) and the pose is held.
# The left hand grabs the enemy's shoulder; the blade goes in low and angled up into the chest
# (arm not fully extended so the fist ends right at the chest once the enemy doubles over).
PLUNGE_HELD = {
    "right_arm": {"rot": (-58, -8, 0), "pos": (0, 0, -0.8)},
    "blade": 12,
    "left_arm": {"rot": (-82, 16, 0), "pos": (0, 0, 1.2)},
    "spine": {"lean": 12, "twist": -14, "tilt": 0, "curl": 14},
    "head": {"rot": (6, 0, 0)},
    "body": {"pos": (0, -2.6, -0.6)},
    "feet": {"right": (7, 2.4, 4), "left": (-7, -2.4, 24)},  # lunged in
}
PLUNGE = [
    (0.0, None, {
        "right_arm": CARRY_A, "blade": CARRY_BLADE,
        "left_arm": {"rot": (16, 0, -4), "pos": (0, 0, 0)},
        "torso": {"rot": (3, 4, 0)},
        "head": {"rot": (-4, 0, 0)},
        "body": {"pos": (0, 0, 0)},
        "right_leg": {"rot": (-22, 0, 0), "pos": (0, 0, 0)},
        "left_leg": {"rot": (22, 0, 0), "pos": (0, 0, 0)},
    }),
    (0.1, "easeOutQuad", {  # draws back while the left hand reaches for the shoulder
        "right_arm": {"rot": (16, 10, 8), "pos": (0, 0, 1.5)},
        "blade": 6,
        "left_arm": {"rot": (-70, 14, -2), "pos": (0, 0, -1.2)},
        "spine": {"lean": 0, "twist": 26, "tilt": 0, "curl": -4},
        "head": {"rot": (-2, 0, 0)},
        "body": {"pos": (0, -0.9, 1.0)},
        "feet": {"right": (3, 2.4, 8), "left": (-4, -2.4, 20)},
    }),
    (0.2, "easeOutExpo", {  # drives it in
        "right_arm": {"rot": (-60, -8, 0), "pos": (0, 0, -0.6)},
        "blade": 12,
        "left_arm": {"rot": (-84, 16, 0), "pos": (0, 0, 1.2)},
        "spine": {"lean": 9, "twist": -20, "tilt": 0, "curl": 10},
        "head": {"rot": (6, 0, 0)},
        "body": {"pos": (0, -2.0, -0.6)},
        "feet": {"right": (7, 2.4, 4), "left": (-7, -2.4, 24)},
    }),
    (0.4, "easeInOutSine", PLUNGE_HELD),  # pushes it a little deeper
]

# Plays at PULL (tick 46), 0.8 s = one full step cycle: rips the blade out, flicks it down to the
# side and ends exactly on frame 0 of the walk loop, which takes over at PULL + 16.
PULL = [
    (0.0, None, PLUNGE_HELD),
    (0.1, "easeOutExpo", {  # rips it out, shoving off the enemy
        "right_arm": {"rot": (-40, -2, 6), "pos": (0, 0, 1.5)},
        "blade": 0,
        "left_arm": {"rot": (-50, 10, -6), "pos": (0, 0, -1)},
        "spine": {"lean": -3, "twist": 20, "tilt": 0, "curl": -8},
        "head": {"rot": (0, 0, 0)},
        "body": {"pos": (0, -1.6, 1.2)},
        "feet": {"right": (5, 2.4, 8), "left": (-5, -2.4, 22)},
    }),
    (0.28, "easeInOutQuad", {  # flicks the blood off, blade down at the side
        "right_arm": {"rot": (6, 0, 24), "pos": (0, 0, 0)},
        "blade": -70,
        "left_arm": {"rot": (-14, 0, -4), "pos": (0, 0, 0)},
        "torso": {"rot": (3, -6, 0)},
        "head": {"rot": (-4, 0, 0)},
        "body": {"pos": (0, -0.4, 0)},
        "right_leg": {"rot": (-4, 0, 0), "pos": (0, 0, 0)},
        "left_leg": {"rot": (6, 0, 0), "pos": (0, 0, 0)},
    }),
    (0.4, "easeInOutSine", {
        "right_leg": {"rot": (22, 0, 0), "pos": (0, 0, 0)},
        "left_leg": {"rot": (-22, 0, 0), "pos": (0, 0, 0)},
        "body": {"pos": (0, 0, 0)},
    }),
    (0.6, "easeInOutSine", {"body": {"pos": (0, -0.5, 0)}}),
    (0.8, "easeInOutSine", WALK[0][2]),
]

if __name__ == "__main__":
    SWORD = {"right": "sword"}
    main([
        ("finisher_stab_walk", WALK, 0.8, True, SWORD, None),
        ("finisher_stab_plunge", PLUNGE, 0.4, "hold_on_last_frame", SWORD,
         lambda i: dummy(15.2, lean=0 if i < 2 else 14, lift=0 if i < 2 else -1.9)),
        ("finisher_stab_pull", PULL, 0.8, "hold_on_last_frame", SWORD, None),
    ])
