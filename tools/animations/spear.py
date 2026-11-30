"""Spear finisher: charge with the spear couched like a lance, run the enemy through and lift it,
then (after the cut) slide to a stop past it in a deep lunge with the spear still thrust forward.

The enemy stands 12.8 px (0.8 block) in front at the impact; its chest is ~6.7 px below our neck,
then it is lifted 5.6 px and arches back 20 degrees.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402
from rig import dummy  # noqa: E402

SPEAR = {"right": "spear"}


def stride(right_leg, left_leg, body_y, lean_z=2.5):
    return {
        "right_leg": {"rot": (right_leg, 0, 2), "pos": (0, 0, lean_z)},
        "left_leg": {"rot": (left_leg, 0, -2), "pos": (0, 0, lean_z)},
        "body": {"pos": (0, body_y, 0)},
    }


COUCHED = {  # spear levelled at the enemy's chest, right fist at the hip, left hand forward on the shaft
    "aim": {"hand": (3, -9, 3), "pitch": 3, "yaw": -4},
    "grab": (0.5, 0.8),
    "left_arm": {"pos": (-1.5, 0, -2.2)},
    "torso": {"rot": (14, 14, 0)},
    "head": {"rot": (2, 0, 0)},
}

CHARGE = [  # 0.3 s loop: one full sprint stride
    (0.0, None, {**COUCHED, **stride(-46, 40, -1.0)}),
    (0.075, "easeOutQuad", {"body": {"pos": (0, -0.1, 0)}}),
    (0.15, "easeInOutSine", {**COUCHED, "aim": {"hand": (3, -8.4, 3), "pitch": 4, "yaw": -4},
                             **stride(40, -46, -1.0)}),
    (0.225, "easeOutQuad", {"body": {"pos": (0, -0.1, 0)}}),
    (0.3, "easeInOutSine", {**COUCHED, **stride(-46, 40, -1.0)}),
]

DRIVE = {  # the moment it goes in: everything pushes through the spear
    "aim": {"hand": (8, -7.5, 2.5), "pitch": 2, "yaw": -3},
    "grab": (0.5, 0.8),
    "left_arm": {"pos": (-1.5, 0, -2.2)},
    "torso": {"rot": (18, -12, 0)},
    "head": {"rot": (6, 0, 0)},
    "left_leg": {"rot": (-44, 0, -3), "pos": (0, 0, 2.5)},
    "right_leg": {"rot": (40, 0, 3), "pos": (0, 0, 2.5)},
    "body": {"pos": (0, -1.5, -1.0)},
}

THRUST = [  # starts 2 ticks before the impact, then lifts the enemy on the spear and holds
    (0.0, None, {**COUCHED, **stride(-46, 40, -1.0)}),
    (0.1, "easeOutExpo", DRIVE),
    (0.18, "easeOutSine", {**DRIVE, "aim": {"hand": (9, -7.2, 2.5), "pitch": 3, "yaw": -3},
                           "body": {"pos": (0, -1.6, -1.2)}}),
    (0.5, "easeInOutCubic", {  # heaves it up: leans back under the weight, looks up at it
        "aim": {"hand": (7, -2.5, 2.5), "pitch": 26, "yaw": -3},
        "grab": (0.5, 0.8),
    "left_arm": {"pos": (-1.5, 0, -2.2)},
        "torso": {"rot": (-6, -6, 0)},
        "head": {"rot": (-16, 0, 0)},
        "left_leg": {"rot": (-30, 0, -4), "pos": (0, 0, 0)},
        "right_leg": {"rot": (26, 0, 4), "pos": (0, 0, 0)},
        "body": {"pos": (0, -0.4, -0.4)},
    }),
]

LUNGE_HELD = {  # zanshin: deep stance, spear still thrust straight forward at chest height
    "aim": {"hand": (7, -8.5, 2.5), "pitch": 2, "yaw": -2},
    "grab": (0.5, 0.8),
    "left_arm": {"pos": (-1.5, 0, -2.2)},
    "torso": {"rot": (12, -12, 0)},
    "head": {"rot": (-4, 0, 0)},
    "left_leg": {"rot": (-42, 0, -5), "pos": (0, 0, 1.6)},
    "right_leg": {"rot": (38, 0, 5), "pos": (0, 0, 1.6)},
    "body": {"pos": (0, -1.3, 0)},
}

POSE = [  # after the cut: slides to a stop past the enemy (plants the front foot at 0.4 s)
    (0.0, None, {  # still flying through: very low, spear dead level
        "aim": {"hand": (8, -9.5, 2.5), "pitch": 0, "yaw": -2},
        "grab": (0.5, 0.8),
    "left_arm": {"pos": (-1.5, 0, -2.2)},
        "torso": {"rot": (20, -14, 0)},
        "head": {"rot": (-10, 0, 0)},
        "left_leg": {"rot": (-50, 0, -5), "pos": (0, 0, 2.6)},
        "right_leg": {"rot": (46, 0, 5), "pos": (0, 0, 2.6)},
        "body": {"pos": (0, -2.2, -0.4)},
    }),
    (0.4, "easeOutQuad", {  # the stop: weight crashes onto the front foot, tip dips
        "aim": {"hand": (8.5, -10.5, 2.5), "pitch": -5, "yaw": -2},
        "grab": (0.5, 0.8),
    "left_arm": {"pos": (-1.5, 0, -2.2)},
        "torso": {"rot": (22, -14, 0)},
        "head": {"rot": (-8, 0, 0)},
        "left_leg": {"rot": (-48, 0, -5), "pos": (0, 0, 2.6)},
        "right_leg": {"rot": (46, 0, 5), "pos": (0, 0, 2.6)},
        "body": {"pos": (0, -2.4, -0.6)},
    }),
    (0.6, "easeOutBack", {**LUNGE_HELD, "aim": {"hand": (7, -8, 2.5), "pitch": 4, "yaw": -2}}),
    (1.2, "easeInOutSine", LUNGE_HELD),
]


def enemy_back(lean=0.0, lift=0.0):
    return lambda i: dummy(12.8, facing_away=True, lean=lean, lift=lift)


def thrust_props(i):
    return dummy(12.8, facing_away=True, lean=0 if i < 1 else 20 if i == 3 else 10, lift=0 if i < 2 else 5.6)


if __name__ == "__main__":
    main([
        ("finisher_spear_charge", CHARGE, 0.3, True, SPEAR, enemy_back()),
        ("finisher_spear_thrust", THRUST, 0.5, "hold_on_last_frame", SPEAR, thrust_props),
        ("finisher_spear_pose", POSE, 1.2, "hold_on_last_frame", SPEAR, None),
    ])
