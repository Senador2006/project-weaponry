"""Bow and trident finisher animations (the items in hand are not simulated here: the arm angles
follow vanilla's aiming poses; these add the body: stance, weight, tension).

The crossbow animations are left as they are: the player is in vanilla's crouch pose there and
the arm-only animations sit on top of it.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402

NONE = {}


def legs(right, left, body_y=0.0, body_z=0.0, z=0.0, spread=3, body_x=0.0):
    return {
        "right_leg": {"rot": (right, 0, spread), "pos": (0, 0, z)},
        "left_leg": {"rot": (left, 0, -spread), "pos": (0, 0, z)},
        "body": {"pos": (body_x, body_y, body_z)},
    }


# ------------------------------------------------------------------ bow (0.7 s, held)
# Plants a wide archer's stance side-on, raises the bow, then draws to the cheek with the back
# arm pulling well past the face; a hair of overshoot, then dead still on the hold.
BOW_FULL = {
    "left_arm": {"rot": (-90, 22, 0), "pos": (0, 0, -0.6)},
    "right_arm": {"rot": (-94, -40, 0), "pos": (0, 0, 1.4)},
    "torso": {"rot": (0, 16, 0)},
    "head": {"rot": (0, -14, 4)},
    **legs(10, -14, 0.0, 0.0, spread=6),
}
BOW_DRAW = [
    (0.0, None, {
        "left_arm": {"rot": (-20, 0, -5), "pos": (0, 0, 0)},
        "right_arm": {"rot": (-20, 0, 5), "pos": (0, 0, 0)},
        "torso": {"rot": (0, 0, 0)},
        "head": {"rot": (0, 0, 0)},
        **legs(0, 0, spread=0),
    }),
    (0.2, "easeOutCubic", {
        "left_arm": {"rot": (-92, 26, 0), "pos": (0, 0, -0.4)},
        "right_arm": {"rot": (-90, -8, 0), "pos": (0, 0, 0)},
        "torso": {"rot": (2, 8, 0)},
        "head": {"rot": (0, -6, 0)},
        **legs(8, -12, 0.0, 0.0, spread=5),
    }),
    (0.55, "easeInOutSine", {**BOW_FULL, "right_arm": {"rot": (-95, -44, 0), "pos": (0, 0, 1.7)},
                             "torso": {"rot": (-1, 18, 0)}}),
    (0.7, "easeOutSine", BOW_FULL),
]

# ------------------------------------------------------------------ trident
# Pull: arm thrown out toward the enemy, then leans back hard against the pull, legs braced.
TRIDENT_PULL = [
    (0.0, None, {
        "right_arm": {"rot": (-10, 0, 5), "pos": (0, 0, 0)},
        "left_arm": {"rot": (0, 0, -5), "pos": (0, 0, 0)},
        "torso": {"rot": (0, 0, 0)},
        "head": {"rot": (0, 0, 0)},
        **legs(0, 0, spread=0),
    }),
    (0.12, "easeOutExpo", {
        "right_arm": {"rot": (-104, -4, 0), "pos": (0, 0, -1.4)},
        "left_arm": {"rot": (20, 0, -14), "pos": (0, 0, 0.6)},
        "torso": {"rot": (6, -14, 0)},
        "head": {"rot": (2, 0, 0)},
        **legs(-18, 14, -0.2, -0.4, spread=4),
    }),
    (0.4, "easeInOutSine", {
        "right_arm": {"rot": (-92, -2, 0), "pos": (0, 0, -0.6)},
        "left_arm": {"rot": (28, 0, -18), "pos": (0, 0, 0.6)},
        "torso": {"rot": (-14, -12, 0)},
        "head": {"rot": (-4, 0, 0)},
        **legs(-26, 22, -0.2, 0.8, spread=5),
    }),
]

# Let go: a matador's sidestep: twists away and leans out of the line, arm sweeping open,
# head following the enemy as it flies past.
TRIDENT_LETGO = [
    (0.0, None, TRIDENT_PULL[-1][2]),
    (0.12, "easeOutExpo", {
        "right_arm": {"rot": (-36, 0, 30), "pos": (0, 0, 0)},
        "left_arm": {"rot": (-20, 0, -26), "pos": (0, 0, 0)},
        "torso": {"rot": (4, -34, 0)},
        "head": {"rot": (0, 30, 0)},
        **legs(6, -10, 0.0, 0.0, spread=8, body_x=1.6),
    }),
    (0.3, "easeOutSine", {
        "right_arm": {"rot": (-20, 0, 18), "pos": (0, 0, 0)},
        "left_arm": {"rot": (-6, 0, -12), "pos": (0, 0, 0)},
        "torso": {"rot": (2, -26, 0)},
        "head": {"rot": (0, 22, 0)},
        **legs(4, -8, 0.0, 0.0, spread=6, body_x=1.0),
    }),
]

# Catch: without turning round, the hand goes back for it; the catch jolts the arm and shoulders,
# then the trident is brought up to the side, standing tall.
TRIDENT_CATCH = [
    (0.0, None, TRIDENT_LETGO[-1][2]),
    (0.35, "easeInOutSine", {
        "right_arm": {"rot": (34, 0, 22), "pos": (0, 0, 0.6)},
        "left_arm": {"rot": (0, 0, -6), "pos": (0, 0, 0)},
        "torso": {"rot": (-2, -8, 0)},
        "head": {"rot": (-2, 2, 0)},
        **legs(2, -4, 0.0, 0.0, spread=4, body_x=0.4),
    }),
    (0.42, "easeOutExpo", {  # the catch
        "right_arm": {"rot": (24, 0, 16), "pos": (0, 0, 1.2)},
        "left_arm": {"rot": (6, 0, -8), "pos": (0, 0, 0)},
        "torso": {"rot": (4, 4, 0)},
        "head": {"rot": (2, 0, 0)},
        **legs(2, -4, -0.2, 0.4, spread=4, body_x=0.2),
    }),
    (0.55, "easeOutBack", {
        "right_arm": {"rot": (-14, 0, 8), "pos": (0, 0, 0)},
        "left_arm": {"rot": (0, 0, -4), "pos": (0, 0, 0)},
        "torso": {"rot": (-2, 0, 0)},
        "head": {"rot": (-6, 0, 0)},
        **legs(0, 0, 0.0, 0.0, spread=2),
    }),
]

if __name__ == "__main__":
    main([
        ("finisher_bow_draw", BOW_DRAW, 0.7, "hold_on_last_frame", NONE, None),
        ("finisher_trident_pull", TRIDENT_PULL, 0.4, "hold_on_last_frame", NONE, None),
        ("finisher_trident_letgo", TRIDENT_LETGO, 0.3, "hold_on_last_frame", NONE, None),
        ("finisher_trident_catch", TRIDENT_CATCH, 0.55, "hold_on_last_frame", NONE, None),
    ])
