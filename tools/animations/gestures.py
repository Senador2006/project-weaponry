"""Gestures that aren't blows (v1.4.0): throwing, reaching for the weapon on the back, the grapple.

  throw_over    0.35 s  over the shoulder, a straight wrist snap (kunai, dart)
  throw_side    0.35 s  the hand flicked open across the chest (shuriken)
  throw_under   0.4 s   swung from behind the hip, low and up (webs, honey, smoke and the other gadgets)
  ..._left              the same with the left hand: thrown from the off hand, or from the combat bag
  draw_back     0.4 s   the hand over the right shoulder, and the weapon pulled out in front
  draw_hip      0.4 s   across the belt to the left hip, and the blade drawn out
  draw_belt     0.35 s  behind the right hip (dagger, glove)
  stow_...              the same reach with the weapon, and the empty hand back
  grapple_fly   loop    hanging from the rope: the crossbow arm stretched overhead, the legs trailing

Throws and draws play on the attack layer (client/AttackAnimations.playGesture) at once, already in
the wind-up: what is thrown has left the hand on that same tick. Only the arms, the held items and the
torso move, so the player keeps running under them; the next attack cuts them short.
grapple_fly is held on the main layer while the rope pulls; GrappleRenderer leans the whole model.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402
from trim import HOLD, arms  # noqa: E402

SWORD = {"right": "sword"}
NO_BLADE = {"right_item": {"rot": (0, 0, 0), "pos": (0, 0, 0)}}


def throw(right, left, lean, twist):
    """An arm pose without a weapon to aim: the thing thrown is already flying."""
    pose = {**arms(right, left, 0, lean, twist), **NO_BLADE}
    del pose["blade"]
    return pose


def mirrored(keys):
    """The same keys done by the other hand."""
    out = []
    for t, easing, pose in keys:
        flipped = {}
        for bone, value in pose.items():
            other = bone.replace("right", "\0").replace("left", "right").replace("\0", "left")
            new = dict(value)
            if "rot" in value:
                new["rot"] = (value["rot"][0], -value["rot"][1], -value["rot"][2])
            if "pos" in value:
                new["pos"] = (-value["pos"][0], value["pos"][1], value["pos"][2])
            flipped[other] = new
        out.append((t, easing, flipped))
    return out


OVER = [
    (0.0, None, throw((-162, 14, 8, 84), (-66, 14, 0, 16), -7, 20)),
    (0.07, "easeInQuad", throw((-84, -10, 0, 6), (-20, 4, -8, 30), 12, -14)),
    (0.15, "easeOutCubic", throw((-38, -26, 0, 14), (14, 0, -12, 26), 15, -20)),
    (0.35, "easeInOutSine", HOLD),
]
SIDE = [
    (0.0, None, throw((-72, -56, 0, 92), (-8, 0, -14, 30), 6, -24)),
    (0.07, "easeInQuad", throw((-84, 4, 0, 8), (0, 0, -18, 24), 4, 4)),
    (0.15, "easeOutCubic", throw((-72, 48, 6, 4), (10, 0, -22, 20), 0, 16)),
    (0.35, "easeInOutSine", HOLD),
]
UNDER = [
    (0.0, None, throw((44, 4, 10, 8), (-34, 10, 0, 30), 10, 18)),
    (0.08, "easeInQuad", throw((-62, -6, 0, 6), (4, 0, -12, 24), 6, -10)),
    (0.18, "easeOutCubic", throw((-118, -8, 0, 18), (16, 0, -14, 20), -3, -14)),
    (0.4, "easeInOutSine", HOLD),
]

BEHIND = arms((-168, 8, 10, 100), (-14, 6, -6, 30), 205, -6, 12)
DRAW_BACK = [
    (0.0, None, HOLD),
    (0.08, "easeOutQuad", BEHIND),
    (0.2, "easeInOutQuad", arms((-104, -4, 6, 24), (6, 0, -14, 24), 62, 8, -10)),
    (0.27, "easeOutSine", arms((-62, -8, 4, 26), (6, 0, -12, 22), 30, 6, -8)),
    (0.4, "easeInOutSine", HOLD),
]
ACROSS = arms((-34, -56, 0, 62), (10, 0, -10, 26), 205, 8, -18)
DRAW_HIP = [
    (0.0, None, HOLD),
    (0.08, "easeOutQuad", ACROSS),
    (0.2, "easeInOutQuad", arms((-78, 26, 6, 8), (16, 0, -16, 22), 14, 2, 14)),
    (0.28, "easeOutSine", arms((-66, 34, 8, 12), (14, 0, -14, 22), 8, 2, 14)),
    (0.4, "easeInOutSine", HOLD),
]
BELT = arms((46, -16, 6, 62), (-10, 0, -8, 22), 150, 8, 16)
DRAW_BELT = [
    (0.0, None, HOLD),
    (0.08, "easeOutQuad", BELT),
    (0.19, "easeInOutQuad", arms((-58, -8, 4, 52), (4, 0, -12, 24), 30, 6, -8)),
    (0.35, "easeInOutSine", HOLD),
]


def stow(reach):
    """The hand goes there and comes back empty."""
    return [(0.0, None, HOLD), (0.1, "easeOutQuad", reach), (0.17, "easeOutSine", reach), (0.36, "easeInOutSine", HOLD)]


def hanging(sway):
    """On the rope: up is where it pulls."""
    return {
        **throw((-176 + sway, 0, 6, 4), (28 - sway * 2, 0, -22, 30), -4, 0),
        "right_leg": {"rot": (20 + sway * 2, 0, 3), "bend": 26 + sway * 2},
        "left_leg": {"rot": (4 - sway * 2, 0, -3), "bend": 52 - sway * 3},
    }


GRAPPLE = [
    (0.0, None, hanging(0)),
    (0.2, "easeInOutSine", hanging(3)),
    (0.6, "easeInOutSine", hanging(-3)),
    (0.8, "easeInOutSine", hanging(0)),
]

if __name__ == "__main__":
    main([
        ("throw_over", OVER, 0.35, False, {}, None),
        ("throw_side", SIDE, 0.35, False, {}, None),
        ("throw_under", UNDER, 0.4, False, {}, None),
        ("throw_over_left", mirrored(OVER[:-1]) + OVER[-1:], 0.35, False, {}, None),
        ("throw_side_left", mirrored(SIDE[:-1]) + SIDE[-1:], 0.35, False, {}, None),
        ("throw_under_left", mirrored(UNDER[:-1]) + UNDER[-1:], 0.4, False, {}, None),
        ("draw_back", DRAW_BACK, 0.4, False, SWORD, None),
        ("draw_hip", DRAW_HIP, 0.4, False, SWORD, None),
        ("draw_belt", DRAW_BELT, 0.35, False, SWORD, None),
        ("stow_back", stow(BEHIND), 0.36, False, SWORD, None),
        ("stow_hip", stow(ACROSS), 0.36, False, SWORD, None),
        ("stow_belt", stow(BELT), 0.36, False, SWORD, None),
        ("grapple_fly", GRAPPLE, 0.8, True, {}, None),
    ])
