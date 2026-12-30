"""Axe finisher (crouch, slow-motion leap, slam; the slam is also the mace finisher's) and the
mace finishers (falling from the sky, whipping the chained mace up and down).

"blade" is the head direction around the arm's plane: 0 = forward, 90 = up, 180 = back, 270 = down.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402

AXE = {"right": "axe"}
MACE = {"right": "mace"}


def legs(right, left, body_y=0.0, body_z=0.0, z=0.0, spread=3):
    return {
        "right_leg": {"rot": (right, 0, spread), "pos": (0, 0, z)},
        "left_leg": {"rot": (left, 0, -spread), "pos": (0, 0, z)},
        "body": {"pos": (0, body_y, body_z)},
    }


START = {
    "right_arm": {"rot": (-18, 0, 0), "pos": (0, 0, 0)},
    "blade": 8,
    "left_arm": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "torso": {"rot": (0, 0, 0)},
    "head": {"rot": (0, 0, 0)},
    **legs(0, 0, spread=0),
}

# ------------------------------------------------------------------ axe
# Crouch: sinks like a spring, axe dragged low behind, eyes locked on the enemy.
CROUCHED = {
    "right_arm": {"rot": (28, 6, 16), "pos": (0, 0, 1.4)},
    "blade": 215,
    "left_arm": {"rot": (-46, 14, -10), "pos": (0, 0, -0.6)},
    "torso": {"rot": (26, 14, 0)},
    "head": {"rot": (-22, -6, 0)},
    **legs(-34, 30, -1.4, 0.6, z=3.4, spread=5),
}
AXE_CROUCH = [
    (0.0, None, START),
    (0.12, "easeOutQuad", {**CROUCHED, **legs(-30, 26, -1.0, 0.4, z=3.0, spread=5)}),
    (0.4, "easeInOutSine", CROUCHED),
]

# Leap: explodes upward, both hands on the haft high over the head, back arched, knees tucked.
AIRBORNE = {
    "right_arm": {"rot": (-168, 6, 10), "pos": (0, 0, 0.6)},
    "blade": 205,
    "grab": (0.0, 0.25),
    "left_arm": {"rot": (-160, 10, 0), "pos": (0, 0, 0.6)},
    "torso": {"rot": (-14, 4, 0)},
    "head": {"rot": (-8, 0, 0)},
    "right_leg": {"rot": (-64, 0, 6), "pos": (0, 0, 0)},
    "left_leg": {"rot": (18, 0, -4), "pos": (0, 0, 0)},
    "body": {"pos": (0, 0, 0)},
}
AXE_RAISE = [
    (0.0, None, CROUCHED),
    (0.12, "easeOutExpo", {**AIRBORNE, "torso": {"rot": (-20, 4, 0)}, "head": {"rot": (-14, 0, 0)},
                           "right_leg": {"rot": (-30, 0, 6), "pos": (0, 0, 0)},
                           "left_leg": {"rot": (34, 0, -4), "pos": (0, 0, 0)}}),
    (0.35, "easeInOutSine", AIRBORNE),
]

# Slam: whips the whole body down, the head of the weapon buried in the ground in front;
# lands in a deep, wide stance and stays there.
SLAMMED = {
    "right_arm": {"rot": (-44, -8, 0), "pos": (0, 0, -1.6)},
    "blade": 284,
    "grab": (0.0, 0.3),
    "left_arm": {"rot": (-50, 20, 0), "pos": (0, 0, -1.6)},
    "torso": {"rot": (30, -6, 0)},
    "head": {"rot": (14, 0, 0)},
    **legs(-36, 36, -1.6, -0.4, z=3.6, spread=6),
}
AXE_SLAM = [
    # A full forward flip on the way down (body bone rotates the whole model around the hips),
    # the weapon whipping around with it into the impact.
    (0.0, None, {**AIRBORNE, "body": {"pos": (0, 0, 0), "rot": (0, 0, 0)}}),
    (0.06, "easeInQuad", {"body": {"pos": (0, 0, 0), "rot": (120, 0, 0)}}),
    (0.09, "easeInQuad", {  # coming over the top
        "right_arm": {"rot": (-140, -2, 6), "pos": (0, 0, 0)},
        "blade": 110,
        "grab": (0.0, 0.25),
        "left_arm": {"rot": (-140, 12, 0), "pos": (0, 0, 0)},
        "torso": {"rot": (6, 0, 0)},
        "head": {"rot": (0, 0, 0)},
        "right_leg": {"rot": (-30, 0, 5), "pos": (0, 0, 1.5)},
        "left_leg": {"rot": (14, 0, -5), "pos": (0, 0, 1.5)},
        "body": {"pos": (0, 0, 0), "rot": (250, 0, 0)},
    }),
    (0.17, "easeOutExpo", {**SLAMMED, "body": {"pos": (0, -2.4, -0.6), "rot": (360, 0, 0)},
                           **{k: v for k, v in legs(-40, 40, z=3.8, spread=7).items() if k != "body"}}),  # impact
    (0.4, "easeOutSine", {**SLAMMED, "body": {"pos": (0, -1.6, -0.4), "rot": (360, 0, 0)}}),
]

# ------------------------------------------------------------------ mace
# Falling from the sky (loop): mace cocked over the head with both hands, legs trailing,
# a slow tumble in the wind.
FALL_A = {
    "right_arm": {"rot": (-172, 4, 14), "pos": (0, 0, 0.6)},
    "blade": 200,
    "grab": (0.0, 0.3),
    "left_arm": {"rot": (-160, 10, 0), "pos": (0, 0, 0.6)},
    "spine": {"lean": -12, "twist": 6, "tilt": 0, "curl": -18},  # arched like a bow under the mace
    "head": {"rot": (30, 0, 0)},  # looking down at the target
    "right_leg": {"rot": (-62, 0, 10), "pos": (0, 0, 0), "bend": 84},
    "left_leg": {"rot": (14, 0, -8), "pos": (0, 0, 0), "bend": 52},
}
FALL_B = {**FALL_A,
          "right_arm": {"rot": (-176, 4, 18), "pos": (0, 0, 0.6)},
          "blade": 206,
          "spine": {"lean": -16, "twist": 9, "tilt": 0, "curl": -24},
          "right_leg": {"rot": (-52, 0, 12), "pos": (0, 0, 0), "bend": 70},
          "left_leg": {"rot": (24, 0, -10), "pos": (0, 0, 0), "bend": 66}}
MACE_FALL = [
    (0.0, None, FALL_A),
    (0.5, "easeInOutSine", FALL_B),
    (1.0, "easeInOutSine", FALL_A),
]

# Chain whip (0.75 s): drops low and swings the chain back (0.1), heaves it up in a big arc high
# over the head, leaning way back (0.42), holds the top a beat, then hurls it down with the whole
# body, stepping in (0.6) and stays bent over the throw.
WHIP_TOP = {
    "right_arm": {"rot": (-196, 8, 18), "pos": (0, 0, 1.4)},
    "blade": 200,
    "left_arm": {"rot": (-40, 10, -26), "pos": (0, 0, -1)},
    "torso": {"rot": (-16, 22, 0)},
    "head": {"rot": (-24, -6, 0)},
    **legs(18, -26, -0.2, 0.8, spread=4),
}
WHIP_DOWN = {
    "right_arm": {"rot": (-40, -14, 0), "pos": (0, 0, -2.2)},
    "blade": -20,
    "left_arm": {"rot": (30, -6, -24), "pos": (0, 0, 1.2)},
    "torso": {"rot": (26, -20, 0)},
    "head": {"rot": (12, 0, 0)},
    **legs(32, -40, -0.8, -1.2, z=2.6, spread=5),
}
MACE_RAISE = [
    (0.0, None, START),
    (0.1, "easeOutQuad", {
        "right_arm": {"rot": (34, 10, 20), "pos": (0, 0, 1.4)},
        "blade": 230,
        "left_arm": {"rot": (-44, 16, -8), "pos": (0, 0, -1)},
        "torso": {"rot": (18, 18, 0)},
        "head": {"rot": (-10, -4, 0)},
        **legs(14, -20, -0.4, 0.2, z=1.6, spread=4),
    }),
    (0.42, "easeInOutCubic", WHIP_TOP),
    (0.5, "easeOutSine", {**WHIP_TOP, "torso": {"rot": (-18, 24, 0)}, **legs(18, -26, -0.4, 1.0, spread=4)}),
    (0.6, "easeInExpo", WHIP_DOWN),
    (0.75, "easeOutSine", {**WHIP_DOWN, "torso": {"rot": (24, -18, 0)}, **legs(32, -40, -0.7, -1.0, z=2.6, spread=5)}),
]

if __name__ == "__main__":
    main([
        ("finisher_axe_crouch", AXE_CROUCH, 0.4, "hold_on_last_frame", AXE, None),
        ("finisher_axe_raise", AXE_RAISE, 0.35, "hold_on_last_frame", AXE, None),
        ("finisher_axe_slam", AXE_SLAM, 0.4, "hold_on_last_frame", AXE, None),
        ("finisher_mace_fall", MACE_FALL, 1.0, True, MACE, None),
        ("finisher_mace_raise", MACE_RAISE, 0.75, "hold_on_last_frame", MACE, None),
    ])
