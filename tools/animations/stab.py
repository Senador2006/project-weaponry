import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402

# Right-handed lunge thrust: chamber at the hip, snap forward with a step, short follow-through,
# then settle back into the vanilla "holding an item" pose so the end does not pop.
STAB = [
    (0.0, None, {  # chamber: sword drawn back at the hip, blade level, right shoulder back
        "right_arm": {"rot": (14, 8, 8), "pos": (0, 0, 1.5)},
        "blade": 2,
        "left_arm": {"rot": (-36, 14, -4), "pos": (0, 0, -1.2)},
        "torso": {"rot": (2, 16, 0)},
        "body": {"pos": (0, -0.3, 0)},
        "right_leg": {"rot": (-10, 0, 2)},
        "left_leg": {"rot": (10, 0, -2)},
    }),
    (0.05, "easeOutQuad", {  # wind-up peak
        "right_arm": {"rot": (20, 10, 10), "pos": (0, 0, 2)},
        "blade": 4,
        "left_arm": {"rot": (-44, 16, -4), "pos": (0, 0, -1.4)},
        "torso": {"rot": (0, 20, 0)},
        "body": {"pos": (0, -0.4, 0.4)},
        "right_leg": {"rot": (-12, 0, 2)},
        "left_leg": {"rot": (12, 0, -2)},
    }),
    (0.11, "easeOutExpo", {  # full extension: step in, shoulder drives forward, off hand back
        "right_arm": {"rot": (-86, -6, 0), "pos": (0, 0, -2.6)},
        "blade": 2,
        "left_arm": {"rot": (30, -6, -14), "pos": (0, 0, 1.5)},
        "torso": {"rot": (8, -18, 0)},
        "body": {"pos": (0, -0.7, -0.8)},
        "right_leg": {"rot": (-30, 0, 3), "pos": (0, 0, 1.2)},
        "left_leg": {"rot": (22, 0, -3), "pos": (0, 0, 1.2)},
    }),
    (0.18, "easeOutSine", {  # follow-through: hold the thrust a beat
        "right_arm": {"rot": (-88, -6, 0), "pos": (0, 0, -2.2)},
        "blade": 0,
        "left_arm": {"rot": (26, -6, -12), "pos": (0, 0, 1.3)},
        "torso": {"rot": (7, -15, 0)},
        "body": {"pos": (0, -0.6, -0.7)},
        "right_leg": {"rot": (-28, 0, 3), "pos": (0, 0, 1)},
        "left_leg": {"rot": (20, 0, -3), "pos": (0, 0, 1)},
    }),
    (0.35, "easeInOutSine", {  # recovered: vanilla "holding an item" arm pose
        "right_arm": {"rot": (-18, 0, 0), "pos": (0, 0, 0)},
        "blade": 8,
        "left_arm": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
        "torso": {"rot": (0, 0, 0)},
        "body": {"pos": (0, 0, 0)},
        "right_leg": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
        "left_leg": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    }),
]

if __name__ == "__main__":
    main([("stab", STAB, 0.35, False, {"right": "sword"}, None)])
