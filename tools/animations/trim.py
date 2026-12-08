"""Trims for the Win (v1.3.0): the cast when a trim ability goes off.

  trim_cast  0.5 s  both hands drawn in to the chest, then pushed out in front, palms out
                    (0.3 s), and back to holding

Played over whatever the player holds (any weapon, a shield, nothing), so only the arms, the held
items and the torso move: the legs and the body stay vanilla, and an ability that moves the player
(the Focinho's charge, the Ascendente's launch) keeps running or falling under it. The previews use
the sword; "blade" keeps a held weapon pointing up and forward instead of back over the shoulder.
The head isn't animated (it would lock the look).
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402

SWORD = {"right": "sword"}

HOLD = {  # vanilla "holding an item": the cast starts and ends here
    "right_arm": {"rot": (-18, 0, 0), "pos": (0, 0, 0)},
    "right_item": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "left_arm": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "left_item": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "torso": {"rot": (0, 0, 0)},
}
GATHER = {  # hands drawn in to the chest, elbows out, leaning back a little: gathering the spell
    "right_arm": {"rot": (-62, -28, 0), "pos": (0, 0, 0.6)},
    "blade": 95,
    "left_arm": {"rot": (-62, 28, 0), "pos": (0, 0, 0.6)},
    "left_item": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "torso": {"rot": (-5, 0, 0)},
}
RELEASE = {  # both arms thrust out in front, a little up and apart: the spell goes off
    "right_arm": {"rot": (-104, 8, 0), "pos": (0, 0, -0.8)},
    "blade": 70,
    "left_arm": {"rot": (-104, -8, 0), "pos": (0, 0, -0.8)},
    "left_item": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "torso": {"rot": (6, 0, 0)},
}
TRIM_CAST = [
    (0.0, None, HOLD),
    (0.08, "easeOutQuad", GATHER),
    (0.16, "easeOutExpo", RELEASE),
    (0.3, "easeOutSine", {**RELEASE,  # held, sinking a hair
                          "right_arm": {"rot": (-98, 10, 0), "pos": (0, 0, -0.6)},
                          "left_arm": {"rot": (-98, -10, 0), "pos": (0, 0, -0.6)},
                          "blade": 66}),
    (0.5, "easeInOutSine", HOLD),
]

if __name__ == "__main__":
    main([
        ("trim_cast", TRIM_CAST, 0.5, False, SWORD, None),
    ])
