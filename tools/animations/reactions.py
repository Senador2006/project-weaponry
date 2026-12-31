"""How a victim takes the blows of a finisher (v1.4.0), when it has a player's body.

Played by client/finisher/Impact on every hit. They end dazed (doubled over, arms hanging, knees
giving) and hold it: the next blow, the death or the end of the cutscene takes over. The light ones
only move the upper body, so they also work on someone lifted off the ground.

  hit_left   0.3 s   the blow comes from the victim's right: the chest and the head whip to the left
  hit_right  0.3 s   the mirror
  hit_gut    0.35 s  folded over a blow to the stomach
  hit_heavy  0.45 s  thrown back on the heels, arms flung open, then doubled over
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main, mirrored  # noqa: E402

DAZED = {
    "spine": {"lean": 17, "twist": 0, "tilt": 0, "curl": 16},
    "head": {"rot": (26, 0, 6), "pos": (0, 0, 0)},
    "right_arm": {"rot": (-24, 0, 6), "pos": (0, 0, 0), "bend": -14},
    "left_arm": {"rot": (-20, 0, -6), "pos": (0, 0, 0), "bend": -18},
}
WHIP = {
    "spine": {"lean": -4, "twist": -30, "tilt": -7, "curl": -6},
    "head": {"rot": (-8, -46, -14), "pos": (0, 0, 0)},
    "right_arm": {"rot": (-46, 10, 26), "pos": (0, 0, 0), "bend": -34},
    "left_arm": {"rot": (34, 0, -34), "pos": (0, 0, 0), "bend": -26},
}
LEFT = [
    (0.0, None, DAZED),
    (0.05, "easeOutExpo", WHIP),
    (0.12, "easeOutSine", {**WHIP, "spine": {"lean": 0, "twist": -26, "tilt": -6, "curl": 0}}),
    (0.3, "easeInOutSine", DAZED),
]
RIGHT = mirrored(LEFT, {})
FOLDED = {
    "spine": {"lean": 30, "twist": 4, "tilt": 0, "curl": 30},
    "head": {"rot": (34, 0, 0), "pos": (0, 0, 0)},
    "right_arm": {"rot": (-64, -10, 8), "pos": (0, 0, 0), "bend": -10},
    "left_arm": {"rot": (-70, 10, -8), "pos": (0, 0, 0), "bend": -10},
}
GUT = [
    (0.0, None, DAZED),
    (0.06, "easeOutExpo", FOLDED),
    (0.16, "easeOutSine", {**FOLDED, "spine": {"lean": 27, "twist": 4, "tilt": 0, "curl": 26}}),
    (0.35, "easeInOutSine", DAZED),
]
STANDING = {"body": {"pos": (0, -1.5, 0)}, "feet": {"right": (-2.5, 2.8, 14), "left": (3, -2.6, 10)}}
BACK = {
    "spine": {"lean": -20, "twist": 8, "tilt": 0, "curl": -18},
    "head": {"rot": (-34, 10, 0), "pos": (0, 0, 0)},
    "right_arm": {"rot": (-58, 34, 50), "pos": (0, 0, 0), "bend": -24},
    "left_arm": {"rot": (-50, -34, -56), "pos": (0, 0, 0), "bend": -20},
    "body": {"pos": (0, -1, 3)},
    "feet": {"right": (-7, 3, 24), "left": (5.5, -2.8, 4, 1.5)},
}
HEAVY = [
    (0.0, None, {**DAZED, **STANDING}),
    (0.06, "easeOutExpo", BACK),
    (0.2, "easeOutSine", {**BACK, "spine": {"lean": -14, "twist": 6, "tilt": 0, "curl": -10}, "head": {"rot": (-20, 8, 0), "pos": (0, 0, 0)}}),
    (0.45, "easeInOutSine", {**DAZED, **STANDING, "spine": {"lean": 20, "twist": 4, "tilt": 0, "curl": 22}}),
]

if __name__ == "__main__":
    main([
        ("hit_left", LEFT, 0.3, "hold_on_last_frame", {}, None),
        ("hit_right", RIGHT, 0.3, "hold_on_last_frame", {}, None),
        ("hit_gut", GUT, 0.35, "hold_on_last_frame", {}, None),
        ("hit_heavy", HEAVY, 0.45, "hold_on_last_frame", {}, None),
    ])
