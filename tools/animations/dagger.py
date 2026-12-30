"""Dagger animations (v0.3.0): the stealth stalking pose and the dagger finisher.

The dagger is held in a reversed grip (rig.ITEMS["dagger"]): with no item rotation the blade
comes out of the pinky side. "blade" works as for the sword: 0 = forward, 270 = straight down.

dagger_stealth plays while the stealth charges and while invisible, always crouched. Only the
arms (and the item) are animated: vanilla keeps doing the crouch for torso, legs and head, so the
arm rotations here include the crouch's +23 degrees (vanilla adds 0.4 rad to the arms).

Finisher (times must match DaggerFinisherTimeline):
  finisher_dagger_sneak  ticks 30-49, crouched (forced pose): a creeping loop, arms only.
  finisher_dagger_stab   starts at tick 49: hand over the mouth (50), stabs at 54, 60, 66,
                         i.e. 0.25, 0.55 and 0.85 s into the animation.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402

DAGGER = {"right": "dagger"}

# Vanilla crouching while holding an item: holding pose (-18) + crouch (+23).
CROUCH_IDLE = {
    "right_arm": {"rot": (5, 0, 0)},
    "left_arm": {"rot": (23, 0, 0)},
}

# Stalking: dagger hand low in front of the belly, blade hanging down a little forward; the off
# hand reaches ahead, open, as if to grab a mouth.
STALK = {
    "right_arm": {"rot": (-28, -12, 6)},
    "blade": 282,
    "left_arm": {"rot": (-46, 22, -4)},
}

STEALTH = [
    (0.0, None, CROUCH_IDLE),
    (0.3, "easeOutCubic", STALK),
]

# ------------------------------------------------------------------ finisher: creeping (loop)
SNEAK_A = {
    "right_arm": {"rot": (-24, -12, 6)},
    "blade": 280,
    "left_arm": {"rot": (-50, 22, -4)},
}
SNEAK_B = {
    "right_arm": {"rot": (-32, -10, 6)},
    "blade": 284,
    "left_arm": {"rot": (-40, 20, -4)},
}
SNEAK = [
    (0.0, None, SNEAK_A),
    (0.5, "easeInOutSine", SNEAK_B),
    (1.0, "easeInOutSine", SNEAK_A),
]

# ------------------------------------------------------------------ finisher: grab and stab
# Standing right behind the enemy (0.75 blocks = 12 px; its back is ~10 px ahead): the left hand reaches over its shoulder to its
# mouth; the right hand rises with the blade pointing down and drives it into the back, three times.
GRAB_LEFT = {"rot": (-112, 26, 0), "pos": (0, 0, -0.8)}
RELEASE_LEFT = {"rot": (-30, 10, 0), "pos": (0, 0, 0)}


def stab_pose(left, arm_x, blade, lean, twist, curl=0.0, step=0.0, sink=0.0):
    """One foot planted by the enemy's heels, the other braced behind; the whole trunk drives the blade."""
    return {
        "right_arm": {"rot": (arm_x, -14, 4), "pos": (0, 0, -0.6)},
        "blade": blade,
        "left_arm": left,
        "spine": {"lean": lean, "twist": twist, "tilt": 0, "curl": curl},
        "body": {"pos": (0, -1.0 - sink, step)},
        "feet": {"right": (-5.5, 3.2, 24), "left": (3.5, -2.8, 6)},
    }


# Winding up: arched back, dagger shoulder pulled away, the mouth held. Striking: folds onto the back.
WINDUP = lambda left=GRAB_LEFT: stab_pose(left, -150, 272, -7, -22, -8, 0.6)          # noqa: E731
STRIKE = lambda deep=False: stab_pose(GRAB_LEFT, -66 if deep else -72,  # noqa: E731
                                      306 if deep else 300, 15 if deep else 10, 16 if deep else 11,
                                      16 if deep else 10, -1.2 if deep else -0.6, 1.0 if deep else 0.4)

STAB = [
    (0.0, None, {  # reaching in from the creep (stood up)
        "right_arm": {"rot": (-40, -12, 6), "pos": (0, 0, 0)},
        "blade": 282,
        "left_arm": {"rot": (-60, 20, 0), "pos": (0, 0, 0)},
        "spine": {"lean": 10, "twist": 0, "tilt": 0, "curl": 12},
        "body": {"pos": (0, -1.6, 0)},
        "feet": {"right": (-3.5, 2.6, 14), "left": (3, -2.4, 4)},
    }),
    (0.05, "easeOutCubic", stab_pose(GRAB_LEFT, -110, 300, -3, -8)),   # hand over the mouth
    (0.17, "easeOutQuad", WINDUP()),
    (0.25, "easeInQuad", STRIKE()),                                 # stab 1
    (0.45, "easeOutQuad", WINDUP()),
    (0.55, "easeInQuad", STRIKE()),                                 # stab 2
    (0.74, "easeOutQuad", WINDUP()),
    (0.85, "easeInExpo", STRIKE(True)),                             # stab 3, deep
    (0.95, "linear", STRIKE(True)),
    (1.1, "easeInOutSine", stab_pose(RELEASE_LEFT, -50, 300, 4, 6, 4)),   # lets go
]

if __name__ == "__main__":
    main([
        ("dagger_stealth", STEALTH, 0.3, "hold_on_last_frame", DAGGER, None),
        ("finisher_dagger_sneak", SNEAK, 1.0, True, DAGGER, None),
        ("finisher_dagger_stab", STAB, 1.1, "hold_on_last_frame", DAGGER, None),
    ])
