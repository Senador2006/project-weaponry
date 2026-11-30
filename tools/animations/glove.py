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

LOADED = {  # right fist pulled back by the shoulder, left guard up, hips turned away
    "right_arm": {"rot": (-40, 22, 18), "pos": (0, 0, 2.0)},
    "left_arm": {"rot": (-70, -20, 0), "pos": (0, 0, -0.6)},
    "torso": {"rot": (4, 26, 0)},
    "body": {"pos": (0, 0.2, 0.6)},
    "right_leg": {"rot": (-8, 0, 3), "pos": (0, 0, 0.4)},
    "left_leg": {"rot": (14, 0, -3), "pos": (0, 0, 0.4)},
}

EXTENDED = {  # the straight right fully extended, shoulder through, a step in
    "right_arm": {"rot": (-92, -14, 0), "pos": (0, 0, -3.0)},
    "left_arm": {"rot": (-40, 10, -8), "pos": (0, 0, 1.2)},
    "torso": {"rot": (8, -24, 0)},
    "body": {"pos": (0, -0.1, -1.0)},
    "right_leg": {"rot": (24, 0, 3), "pos": (0, 0, 1.0)},
    "left_leg": {"rot": (-26, 0, -3), "pos": (0, 0, 1.0)},
}

HEAVY = [
    (0.0, None, IDLE),
    (0.1, "easeOutQuad", LOADED),
    (0.17, "easeOutExpo", EXTENDED),
    (0.24, "linear", EXTENDED),
    (0.4, "easeInOutSine", IDLE),
]

# ------------------------------------------------------------------ finisher
RIGHT_OUT = {  # right straight extended, left fist back at the chin
    "right_arm": {"rot": (-90, -10, 0), "pos": (0, 0, -2.0)},
    "left_arm": {"rot": (-62, -24, 0), "pos": (0, 0, 0.8)},
    "torso": {"rot": (6, -16, 0)},
    "body": {"pos": (0, 0.2, -0.4)},
    "right_leg": {"rot": (14, 0, 3), "pos": (0, 0, 0.4)},
    "left_leg": {"rot": (-14, 0, -3), "pos": (0, 0, 0.4)},
}
LEFT_OUT = {  # the mirror: left straight extended, right back at the chin
    "right_arm": {"rot": (-62, 24, 0), "pos": (0, 0, 0.8)},
    "left_arm": {"rot": (-90, 10, 0), "pos": (0, 0, -2.0)},
    "torso": {"rot": (6, 16, 0)},
    "body": {"pos": (0, 0.2, -0.4)},
    "right_leg": {"rot": (14, 0, 3), "pos": (0, 0, 0.4)},
    "left_leg": {"rot": (-14, 0, -3), "pos": (0, 0, 0.4)},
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
