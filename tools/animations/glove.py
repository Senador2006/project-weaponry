"""Glove animations (v0.3.0): the Soco Pesado.

The glove is drawn on the fist itself (models/item/glove_worn.json), so there is no item to aim:
only the body moves. The jabs use vanilla's swing on each arm (ClientCombat alternates them).

glove_heavy (0.4 s, right click): loads the right fist back by the shoulder with the hips turned,
then drives a straight right through the target with a step, and recovers to the guard.
Gameplay animation: the head isn't animated.

Finisher (times must match GloveFinisherTimeline):
  finisher_glove_barrage  ticks 0-31, loops: straight punches alternating left and right, a punch
                          every 3 ticks (one full left-right cycle = 6 ticks = 0.3 s).
  finisher_glove_final    from tick 32: sinks into a deep wind-up, holds it, and the straight right
                          lands 0.7 s in (tick 46); stays extended.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402

NO_ITEM = {}

IDLE = {
    "right_arm": {"rot": (-18, 0, 0), "pos": (0, 0, 0)},
    "left_arm": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "torso": {"rot": (0, 0, 0)},
    "body": {"pos": (0, 0, 0)},
    "right_leg": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "left_leg": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
}

LOADED = {  # right fist pulled back by the ribs, left guard up, hips turned away and sunk
    "hands": {"right": (-3.5, -5, 8), "left": (8, -1.5, -2)},
    "spine": {"lean": 8, "twist": 40, "curl": 8},
    "body": {"pos": (0, -1.8, 1)},
    "feet": {"right": (-5.5, 3, 36), "left": (4.5, -2.6, 8)},
}

EXTENDED = {  # the straight right fully extended, shoulder through, a deep step in
    "hands": {"right": (17, -1.5, 0.5), "left": (3, -4, -6)},
    "spine": {"lean": 17, "twist": -36, "curl": 9},
    "body": {"pos": (0, -0.6, -2)},
    "feet": {"right": (-6.5, 2.6, 30), "left": (7.5, -2.4, 4)},
}

HEAVY = [
    (0.0, None, IDLE),
    (0.1, "easeOutQuad", LOADED),
    (0.17, "easeOutExpo", EXTENDED),
    (0.24, "linear", EXTENDED),
    (0.4, "easeInOutSine", IDLE),
]

# ------------------------------------------------------------------ finisher
BOXING = {"right": (-5, 3.2, 26), "left": (4, -2.6, 6)}  # planted; only the hips and the shoulders whip
RIGHT_OUT = {  # right straight extended behind the shoulder, left fist back at the chin
    "right_arm": {"rot": (-92, -8, 0), "pos": (0, 0, -1.6)},
    "left_arm": {"rot": (-58, -10, 0), "pos": (0, 0, 0.8), "bend": -72},
    "spine": {"lean": 8, "twist": -30, "tilt": 3, "curl": 6},
    "head": {"rot": (4, 0, 0)},
    "body": {"pos": (0, -1.5, -1.0)},
    "feet": BOXING,
}
LEFT_OUT = {  # the left straight, right fist back at the chin
    "right_arm": {"rot": (-58, 10, 0), "pos": (0, 0, 0.8), "bend": -72},
    "left_arm": {"rot": (-92, 8, 0), "pos": (0, 0, -1.6)},
    "spine": {"lean": 8, "twist": 26, "tilt": -3, "curl": 6},
    "head": {"rot": (4, 0, 0)},
    "body": {"pos": (0, -1.2, -0.6)},
    "feet": BOXING,
}
BARRAGE = [
    (0.0, None, RIGHT_OUT),
    (0.15, "easeOutQuad", LEFT_OUT),
    (0.3, "easeOutQuad", RIGHT_OUT),
]

COIL = {  # sunk low, right fist pulled way back, shoulders turned all the way
    "right_arm": {"rot": (-30, 32, 22), "pos": (0, 0, 2.6)},
    "left_arm": {"rot": (-80, -22, 0), "pos": (0, 0, -0.8)},
    "torso": {"rot": (10, 38, 0)},
    "head": {"rot": (10, -30, 0)},
    "body": {"pos": (0, -0.5, 0.8)},
    "right_leg": {"rot": (-30, 0, 4), "pos": (0, 0, 1.0)},
    "left_leg": {"rot": (30, 0, -4), "pos": (0, 0, 1.0)},
}
FINAL_OUT = {  # everything through the punch, rising out of the crouch
    "right_arm": {"rot": (-100, -18, 0), "pos": (0, 0, -3.4)},
    "left_arm": {"rot": (-30, 10, -10), "pos": (0, 0, 1.4)},
    "torso": {"rot": (6, -30, 0)},
    "head": {"rot": (0, 20, 0)},
    "body": {"pos": (0, -0.45, -1.4)},
    "right_leg": {"rot": (28, 0, 3), "pos": (0, 0, 1.2)},
    "left_leg": {"rot": (-30, 0, -3), "pos": (0, 0, 1.2)},
}
FINAL = [
    (0.0, None, {**RIGHT_OUT, "head": {"rot": (0, 0, 0)}}),
    (0.35, "easeOutCubic", COIL),
    (0.62, "linear", {**COIL, "torso": {"rot": (10, 42, 0)}}),
    (0.7, "easeInExpo", FINAL_OUT),
    (1.0, "easeOutSine", FINAL_OUT),
]

if __name__ == "__main__":
    main([
        ("glove_heavy", HEAVY, 0.4, False, NO_ITEM, None),
        ("finisher_glove_barrage", BARRAGE, 0.3, True, NO_ITEM, None),
        ("finisher_glove_final", FINAL, 1.0, "hold_on_last_frame", NO_ITEM, None),
    ])
