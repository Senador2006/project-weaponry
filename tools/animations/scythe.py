"""Scythe animations (v0.3.0): the uppercut.

The scythe is held like the vanilla mace (rig.ITEMS["scythe"]), by the bottom of the snath with
the blade at the far end. "blade" is the snath's angle: 0 = forward, 90 = up, 180 = back,
270 = down.

scythe_uppercut (0.45 s, right click): drops the blade low behind, then hooks it up through the
target in front and finishes high, rising onto the toes, and settles back to the holding pose.
Gameplay animation: the head isn't animated.

Finisher (times must match ScytheFinisherTimeline; the hook itself reuses scythe_uppercut):
  finisher_scythe_lift  from tick 22: both hands on the snath, holding the enemy up high on the blade.
  finisher_scythe_slam  from tick 38: winds further back over the head and brings it down in a full
                        arc; the smash lands at tick 44 = 0.3 s in.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402

SCYTHE = {"right": "scythe"}

IDLE = {  # vanilla "holding an item" pose: the animation ends here so nothing pops
    "right_arm": {"rot": (-18, 0, 0), "pos": (0, 0, 0)},
    "blade": 8,
    "left_arm": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "torso": {"rot": (0, 0, 0)},
    "body": {"pos": (0, 0, 0)},
    "right_leg": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "left_leg": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
}

LOW = {  # wind-up: blade dropped low behind, shoulders turned, sunk on the back leg
    "aim": {"hand": (-1.5, -11.5, 8.5), "pitch": -28, "yaw": 150},
    "hands": {"left": (7, -7, -2)},
    "spine": {"lean": 14, "twist": 36, "curl": 10},
    "body": {"pos": (0, -2.2, 0.8)},
    "feet": {"right": (-5.5, 3, 34), "left": (4.5, -2.6, 8)},
}

HIGH = {  # the hook: arm swung up in front, blade pointing up, driving off the back foot
    "aim": {"hand": (7, 7.5, 2), "pitch": 100, "yaw": -10},
    "hands": {"left": (-4, -9, -8)},
    "spine": {"lean": -10, "twist": -26, "curl": -10},
    "body": {"pos": (0, 0, -1)},
    "feet": {"right": (4.5, 2.4, 6), "left": (-5, -2.4, 26)},
}

UPPERCUT = [
    (0.0, None, IDLE),
    (0.09, "easeOutQuad", LOW),
    (0.145, "easeInQuad", {  # through the target at chest height
        "aim": {"hand": (10.5, -6.5, 4), "pitch": 0, "yaw": 4},
        "hands": {"left": (1, -9, -6)},
        "spine": {"lean": 10, "twist": 0, "curl": 6},
        "body": {"pos": (0, -0.8, -0.4)},
        "feet": {"right": (1, 2.8, 16, 1.2), "left": (-1, -2.6, 16)},
    }),
    (0.2, "easeOutCubic", HIGH),
    (0.27, "easeOutSine", {**HIGH, "aim": {"hand": (6.5, 8, 2), "pitch": 108, "yaw": -10}}),
    (0.45, "easeInOutSine", IDLE),
]

# ------------------------------------------------------------------ finisher
HOIST = {  # both hands up the snath, the blade high in front with the enemy on it; leaning back
    "right_arm": {"rot": (-140, -30, 0), "pos": (0, 0, -0.6)},
    "blade": 98,
    "grab": (0.1, 0.7),
    "torso": {"rot": (-10, 0, 0)},
    "head": {"rot": (-30, 0, 0)},
    "body": {"pos": (0, 0, 0.4)},
    "right_leg": {"rot": (-14, 0, 3), "pos": (0, 0, 0)},
    "left_leg": {"rot": (14, 0, -3), "pos": (0, 0, 0)},
}
LIFT = [
    (0.0, None, HIGH),
    (0.3, "easeOutCubic", HOIST),
]

OVER = {  # wound further back over the head
    **HOIST,
    "right_arm": {"rot": (-176, -30, 0), "pos": (0, 0, 0.4)},
    "blade": 150,
    "torso": {"rot": (-16, 6, 0)},
    "head": {"rot": (-20, 0, 0)},
}
SMASH = {  # brought down in front, knees bent, the blade driven into the ground
    "right_arm": {"rot": (-58, -30, 0), "pos": (0, 0, -1.4)},
    "blade": 300,
    "grab": (0.1, 0.7),
    "torso": {"rot": (24, -4, 0)},
    "head": {"rot": (24, 0, 0)},
    "body": {"pos": (0, -0.5, -0.8)},
    "right_leg": {"rot": (-30, 0, 3), "pos": (0, 0, 1.0)},
    "left_leg": {"rot": (22, 0, -3), "pos": (0, 0, 1.0)},
}
SLAM = [
    (0.0, None, HOIST),
    (0.12, "easeOutQuad", OVER),
    (0.3, "easeInExpo", SMASH),
    (0.6, "easeOutSine", {**SMASH, "torso": {"rot": (20, -4, 0)}}),
]

if __name__ == "__main__":
    main([
        ("scythe_uppercut", UPPERCUT, 0.45, False, SCYTHE, None),
        ("finisher_scythe_lift", LIFT, 0.3, "hold_on_last_frame", SCYTHE, None),
        ("finisher_scythe_slam", SLAM, 0.6, "hold_on_last_frame", SCYTHE, None),
    ])
