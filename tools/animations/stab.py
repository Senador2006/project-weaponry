"""The stab (right click with a sword), 0.35 s: the first animation built on the articulated rig.

A fencer's lunge: the blade is chambered at the hip with the chest turned away, then the hips, the
chest and the arm uncoil in one line into a deep lunge, and it settles back into the vanilla
"holding an item" pose so the end doesn't pop. The hit lands on the click, so the thrust is out
within two ticks. Gameplay animation: the head isn't turned (it would lock the look).
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402

IDLE = {  # vanilla "holding an item"
    "right_arm": {"rot": (-18, 0, 0), "pos": (0, 0, 0)},
    "right_item": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "left_arm": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "torso": {"rot": (0, 0, 0)},
    "head": {"pos": (0, 0, 0)},
    "body": {"pos": (0, 0, 0)},
    "right_leg": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "left_leg": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
}

LUNGE = {  # everything in one line behind the point
    "spine": {"lean": 17, "twist": -26, "curl": 8},
    "aim": {"hand": (14.5, -4.5, 3), "pitch": 1, "yaw": -3},
    "left_arm": {"rot": (44, -4, -20)},
    "elbow": {"left": 34},
    "body": {"pos": (0, 0, -1.2)},
    "feet": {"right": (9.5, 2.4, 4), "left": (-7.5, 2.0 * -1, 30)},
}
STAB = [
    (0.0, None, {  # chambered at the hip, the off hand pointing at the target
        "spine": {"lean": 4, "twist": 22, "curl": 4},
        "aim": {"hand": (-1.5, -8.5, 6.5), "pitch": 3, "yaw": 2},
        "hands": {"left": (7.5, -4.5, -3)},
        "body": {"pos": (0, -0.8, 0.4)},
        "feet": {"right": (-3.5, 2.6, 28), "left": (4, -2, 6)},
    }),
    (0.04, "easeOutQuad", {
        "spine": {"lean": 6, "twist": 28, "curl": 5},
        "aim": {"hand": (-3, -8, 6.8), "pitch": 4, "yaw": 2},
        "hands": {"left": (8, -4, -2.5)},
        "body": {"pos": (0, -1.4, 0.6)},
        "feet": {"right": (-3.5, 2.6, 28), "left": (4, -2, 6)},
    }),
    (0.1, "easeOutExpo", LUNGE),
    (0.18, "easeOutSine", {**LUNGE, "spine": {"lean": 18, "twist": -24, "curl": 10},
                           "aim": {"hand": (14, -4.8, 3), "pitch": -1, "yaw": -3}}),
    (0.35, "easeInOutSine", IDLE),
]

if __name__ == "__main__":
    main([("stab", STAB, 0.35, False, {"right": "sword"}, None)])
