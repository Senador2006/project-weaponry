"""First-person twins of the weapon animations (v1.4.0), read by client/animation/FirstPersonMoves.

python -I tools/animations/first_person.py src/main/resources/assets/betterpvp/first_person [name ...]

Same names and timing as the player animations. A key is (time, easing, position, rotation), both
measured from vanilla's resting hand (all zeros):
  position  pixels: right, up, toward the player
  rotation  degrees around the fist: x (negative = tip away from the player; a sword at rest leans
            20 degrees back, so -110 points straight ahead), y (positive = turned to the left), z (tilts
            the plane of the cut: positive = its left end lower)
Written for the right arm; "off" moves are the same thing on the other hand, mirrored by the game.
"""
import json
import os
import sys

REST = ((0, 0, 0), (0, 0, 0))


def cut(coil, mid, end, back, length=0.45, hit=0.08):
    """coil, through the target at `hit`, follow-through with a short hang, and back up from below."""
    p, r = end
    hang = ((p[0] * 1.06, p[1] - 0.6, p[2] + 0.6), (r[0] - 3, r[1] * 1.08, r[2]))
    return [
        (0.0, None, *coil),
        (hit - 0.045, "easeOutSine", *coil),
        (hit, "easeInQuad", *mid),
        (hit + 0.06, "easeOutCubic", *end),
        (hit + 0.14, "easeOutSine", *hang),
        (hit + 0.14 + (length - hit - 0.14) * 0.5, "easeInOutSine", *back),
        (length, "easeOutSine", *REST),
    ]


LOW = ((-3, -7, 0), (-60, 24, 10))  # on the way back the weapon passes low in the view
LOW_RIGHT = ((2, -6, 0), (-60, -22, 0))

TO_LEFT = cut(((3, 5, 0), (-52, -46, 20)), ((-5, 3, -5), (-106, 10, 34)), ((-11, 0, -5), (-116, 62, 32)), LOW)
TO_RIGHT = cut(((-11, 1, -4), (-112, 66, -8)), ((-5, 2, -5), (-108, 6, -8)), ((2, 2, -5), (-108, -52, -8)), LOW_RIGHT)
DOWN = cut(((-4, 6, 0), (12, 0, 8)), ((-6, 4, -6), (-88, 4, 6)), ((-6, -1, -7), (-146, 8, 4)), ((-3, -7, -2), (-90, 8, 2)),
           length=0.5, hit=0.09)


def slower(keys, length, hit):
    """The same move stretched to another length and hit time."""
    old_hit, old_length = keys[2][0], keys[-1][0]
    def at(t):
        return t * hit / old_hit if t <= old_hit else hit + (t - old_hit) * (length - hit) / (old_length - old_hit)
    return [(at(t), *rest) for t, *rest in keys]


HEAVY_TO_LEFT = slower(cut(((1, 6, 0), (4, -24, 18)), ((-5, 4, -6), (-94, 8, 28)), ((-10, -1, -6), (-140, 42, 28)), LOW), 0.5, 0.095)
HEAVY_RISING = slower(cut(((-10, -2, -4), (-138, 46, 30)), ((-5, 2, -6), (-104, 4, 28)), ((1, 6, -4), (-58, -36, 24)), LOW_RIGHT), 0.5, 0.095)


def thrust(back, out, length, hit=0.08):
    hang = ((out[0][0], out[0][1] - 0.4, out[0][2] + 1.0), out[1])
    return [
        (0.0, None, *back),
        (hit - 0.045, "easeOutSine", *back),
        (hit, "easeOutQuad", *out),
        (hit + 0.09, "easeOutSine", *hang),
        (length, "easeInOutSine", *REST),
    ]


STAB = thrust(((0, 1, 3), (-104, 8, -40)), ((-6, 4.5, -9), (-96, 10, -62)), 0.35, 0.09)
JAB = thrust(((2, -1, 3), (0, 0, 0)), ((-6, 3, -6), (6, 14, 16)), 0.3, 0.07)
SPEAR = thrust(((1, 1, 6), (-10, 6, 0)), ((-5, 3, -11), (-12, 8, 0)), 0.4)

PARRY = [
    (0.0, None, (-6, 1, -2), (-20, 30, 40)),
    (0.06, "easeOutExpo", (-9, 4, -3), (-14, 24, 72)),
    (0.25, "easeOutSine", (-9, 3.6, -2.6), (-14, 24, 70)),
    (0.4, "easeInOutSine", *REST),
]
CHARGE = [
    (0.0, None, *REST),
    (0.3, "easeOutQuad", (0, 4, 0), (8, -14, 10)),
    (1.0, "easeInOutSine", (0, 6, 0.5), (18, -18, 14)),
]
CHARGED = ((0, 6, 0.5), (18, -18, 14))
HEAVY_SWING = [
    (0.0, None, *CHARGED),
    (0.08, "easeInQuad", (-6, 5, -6), (-84, 6, 14)),
    (0.14, "easeOutCubic", (-7, 0.5, -8), (-138, 20, 16)),
    (0.26, "easeOutSine", (-7, 0, -7.4), (-142, 20, 16)),
    (0.38, "easeInOutSine", (-3, -8, -1), (-90, 10, 4)),
    (0.5, "easeOutSine", *REST),
]
SPIN = [  # all the way around: out on the left, behind, and in again from the right
    (0.0, None, (4, 1, -3), (-110, -66, 0)),
    (0.12, "easeInQuad", (-5, 2, -6), (-110, 0, 0)),
    (0.2, "linear", (-16, 1, 0), (-110, 90, 0)),
    (0.21, "linear", (14, 1, 2), (-110, -110, 0)),
    (0.32, "linear", (-4, 2, -6), (-110, 0, 4)),
    (0.4, "easeOutCubic", (-11, 0, -5), (-112, 64, 8)),
    (0.48, "easeOutSine", (-11, -0.4, -5), (-113, 66, 8)),
    (0.58, "easeInOutSine", *LOW),
    (0.7, "easeOutSine", *REST),
]
UPPERCUT = [
    (0.0, None, (0, -2, -3), (-140, -10, 0)),
    (0.09, "easeOutQuad", (1, -4, -3), (-160, -14, 0)),
    (0.15, "easeInQuad", (-5, 2, -7), (-108, 0, 0)),
    (0.2, "easeOutCubic", (-6, 7, -5), (-30, 6, 0)),
    (0.3, "easeOutSine", (-6, 7.6, -4.6), (-22, 6, 0)),
    (0.45, "easeInOutSine", *REST),
]
HEAVY_PUNCH = [
    (0.0, None, (1, -0.5, 1.5), (0, 0, 0)),
    (0.1, "easeOutQuad", (3, -2, 3.5), (8, -8, -8)),
    (0.17, "easeInExpo", (-7, 4, -9), (4, 14, 24)),
    (0.25, "easeOutSine", (-7, 3.7, -8.4), (4, 14, 24)),
    (0.4, "easeInOutSine", *REST),
]
ATOMIC_OUT = ((2, -1, -5), (-124, -46, -32))
ATOMIC_BACK = ((-11, 4, -5), (-96, 62, -20))



def spun(length, turns, rest_at=0.55, hand=(-4, 3, -4)):
    """The weapon twirled in the fist (a combo perk)."""
    return [
        (0.0, None, *REST),
        (0.08, "easeOutQuad", hand, (-20, 14, 6)),
        (length * rest_at, "linear", hand, (-20 - 360 * turns, 14, 6)),
        (length * (rest_at + 0.12), "easeOutBack", (-5, 5, -5), (-6 - 360 * turns, 24, 4)),
        (length * (rest_at + 0.25), "easeOutSine", (-5, 5, -5), (-8 - 360 * turns, 24, 4)),
        (length, "easeInOutSine", (0, 0, 0), (-360 * turns, 0, 0)),
    ]


CLASH = [
    (0.0, None, *REST), (0.1, "easeOutQuad", (3, 2, 0), (-20, -20, -14)), (0.18, "easeInQuad", (-6, 4, -4), (-40, 14, 34)),
    (0.25, "easeOutSine", (-6, 4.4, -4), (-36, 14, 32)), (0.33, "easeOutExpo", (4, 3, -2), (-24, -26, -22)),
    (0.42, "easeOutSine", (4, 3, -2), (-24, -26, -22)), (0.55, "easeInOutSine", *REST)]
ROAR = [
    (0.0, None, *REST), (0.1, "easeOutQuad", (0, -5, 0), (-40, 0, 0)), (0.22, "easeOutBack", (-2, 8, -4), (14, 0, 6)),
    (0.4, "easeOutSine", (-2, 8.6, -4), (18, 0, 6)), (0.65, "easeInOutSine", *REST)]
KNOCKS = [
    (0.0, None, *REST), (0.08, "easeOutQuad", (1, 2, -2), (0, 10, 0)), (0.14, "easeInQuad", (-5, 4, -4), (0, 38, 0)),
    (0.2, "easeOutQuad", (-1, 3, -3), (0, 24, 0)), (0.26, "easeInQuad", (-5, 4, -4), (0, 38, 0)),
    (0.36, "easeOutBack", (3, 3, -1), (6, -12, -14)), (0.55, "easeInOutSine", *REST)]
PULL = [
    (0.0, None, *REST), (0.1, "easeOutQuad", (-3, 3, -2), (6, 14, 0)), (0.2, "easeInQuad", (-4, 1, 2), (-6, 26, 6)),
    (0.32, "easeOutSine", (-4, 1, 2), (-6, 26, 6)), (0.5, "easeInOutSine", *REST)]



def gesture(length, *keys):
    """A trim ability's cast: from the resting hand, through `keys`, held a moment and back."""
    last = keys[-1]
    hold = last[0] + (length - last[0]) * 0.35
    return [(0.0, None, *REST), *keys, (hold, "easeOutSine", *last[2:]), (length, "easeInOutSine", *REST)]


# The trims (trim.py). The hands stay out of the middle of the view: whoever casts is still aiming.
CAST = gesture(0.5, (0.08, "easeOutQuad", (-3, 0, 3), (6, 20, 10)), (0.16, "easeOutExpo", (-3, 3, -8), (-46, 10, 0)))
CALL = gesture(0.6, (0.1, "easeOutQuad", (0, -5, 1), (-24, 0, 0)), (0.24, "easeOutBack", (-1, 9, -4), (12, 0, 6)))
STORM = gesture(0.75, (0.12, "easeOutQuad", (-1, -5, 1), (-28, 8, 0)), (0.32, "easeOutBack", (3, 8, -4), (8, -16, -16)))
SLAM = gesture(0.6, (0.14, "easeOutCubic", (-1, 8, 0), (20, 4, 0)), (0.22, "easeInQuad", (-3, -4, -6), (-116, 6, 4)))
OPEN_UP = gesture(0.7, (0.14, "easeOutQuad", (-5, 0, 2), (-10, 34, 18)), (0.26, "easeOutExpo", (6, 1, -2), (-26, -42, -26)))
POINT = gesture(0.5, (0.08, "easeOutQuad", (2, 0, 4), (-34, 0, 0)), (0.16, "easeOutExpo", (-3, 2, -9), (-98, 8, 0)))
SUMMON = gesture(0.7, (0.14, "easeOutQuad", (-4, -5, -2), (-66, 26, 10)), (0.4, "easeOutCubic", (3, 5, -3), (-4, -24, -16)))
VEIL = gesture(0.55, (0.1, "easeOutQuad", (4, 0, -1), (-20, -24, -12)), (0.23, "easeOutCubic", (-6, 0, 0), (0, 42, 44)))
BITE = gesture(0.7, (0.22, "easeOutSine", (-7, 3, 3), (0, 30, 20)), (0.3, "easeInOutSine", (-7, 1.6, 3), (0, 30, 20)),
               (0.37, "easeInOutSine", (-7, 3, 3), (0, 30, 20)), (0.44, "easeInOutSine", (-7, 1.6, 3), (0, 30, 20)))
CHARGING = gesture(0.5, (0.08, "easeOutQuad", (-1, 2, -1), (0, 10, 0)), (0.18, "easeOutCubic", (4, -5, 3), (-64, -22, 0)))
WHIRL = gesture(0.7, (0.12, "easeOutQuad", (-9, 0, -4), (-100, 54, 0)), (0.3, "easeInOutQuad", (3, 0, -4), (-100, -52, 0)),
                (0.48, "easeInOutQuad", (-6, 4, -4), (-80, 40, 0)))
LOCK = gesture(0.5, (0.09, "easeOutQuad", (2, 0, -1), (0, -6, -6)), (0.16, "easeInQuad", (-5, 1, -4), (0, 34, 28)),
               (0.21, "easeOutQuad", (-3, 1, -3), (0, 24, 18)), (0.26, "easeInQuad", (-5, 1, -4), (0, 34, 28)))
DIAL = gesture(0.75, (0.12, "easeOutQuad", (-5, 4, -4), (-16, 20, 6)), (0.24, "easeInOutSine", (-1, 7, -4), (-10, 0, -6)),
               (0.36, "easeInOutSine", (3, 3, -4), (-16, -18, -18)), (0.46, "easeInOutSine", (-1, -1, -4), (-34, 0, 0)))
LOWERED = gesture(0.7, (0.14, "easeOutCubic", (1, -3, 1), (-12, 0, 0)), (0.5, "easeInOutSine", (1.4, -3.2, 1), (-14, -4, 0)))
TO_BROW = gesture(0.7, (0.14, "easeOutCubic", (-4, 8, 2), (0, 40, 60)), (0.5, "easeInOutSine", (-3, 8, 2), (0, 40, 60)))
THROWN = ((-3, 2, -7), (-64, 6, 0))
ROD_OUT = gesture(0.5, (0.1, "easeOutQuad", (1, 6, 4), (46, 0, 0)), (0.2, "easeInQuad", *THROWN))
ROD_BACK = [(0.0, None, *THROWN), (0.12, "easeOutBack", (0, 5, 3), (28, -4, -4)), (0.3, "easeOutSine", (0, 5, 3), (32, -4, -4)),
            (0.55, "easeInOutSine", *REST)]


# The gestures (gestures.py): the thrown thing has already left; a drawn weapon only changes in the hand
# about 0.15 s in, so the hand is out of the view by then.
def flick(coil, out, end, length):
    return [(0.0, None, *coil), (0.07, "easeInQuad", *out), (0.15, "easeOutCubic", *end), (length, "easeInOutSine", *REST)]


def reach(away, out, length):
    return [(0.0, None, *REST), (0.1, "easeInQuad", *away), (0.17, "linear", *away), (0.28, "easeOutCubic", *out), (length, "easeInOutSine", *REST)]


OVERHAND = flick(((0, 6, 4), (44, 0, 0)), ((-5, 3, -8), (-70, 6, 0)), ((-6, -4, -6), (-110, 12, 0)), 0.35)
SIDEARM = flick(((-10, 1, -1), (-60, 66, 10)), ((-4, 2, -7), (-84, 4, 0)), ((5, 2, -5), (-84, -48, -10)), 0.35)
UNDERHAND = flick(((2, -9, 5), (-80, 0, 0)), ((-4, 0, -8), (-60, 8, 0)), ((-4, 7, -6), (0, 8, 0)), 0.4)
FROM_BACK = reach(((5, 14, 8), (70, 0, -10)), ((-3, 2, -5), (-52, 8, 6)), 0.42)
FROM_HIP = reach(((-16, -13, 2), (-70, 60, 30)), ((3, 2, -4), (-70, -40, -8)), 0.42)
FROM_BELT = reach(((6, -14, 8), (-60, -20, 0)), ((-3, 2, -5), (-34, 12, 0)), 0.36)
HANGING = [
    (0.0, None, (-3, 4, -6), (6, 6, 4)), (0.2, "easeInOutSine", (-3.3, 4.4, -6), (8, 7, 5)),
    (0.6, "easeInOutSine", (-2.7, 3.6, -6), (4, 5, 3)), (0.8, "easeInOutSine", (-3, 4, -6), (6, 6, 4))]

MOVES = {  # name: (keys of the main hand, keys of the off hand, loop)
    "attack_sword_1": (TO_LEFT,), "attack_sword_2": (TO_RIGHT,), "attack_sword_3": (DOWN,),
    "attack_dual_1": (slower(TO_LEFT, 0.4, 0.075),), "attack_dual_2": (None, slower(TO_LEFT, 0.4, 0.075)),
    "attack_axe_1": (HEAVY_TO_LEFT,), "attack_axe_2": (HEAVY_RISING,),
    "attack_mace_1": (slower(DOWN, 0.5, 0.1),), "attack_mace_2": (slower(TO_LEFT, 0.5, 0.1),),
    "attack_dagger_1": (slower(TO_LEFT, 0.3, 0.07),), "attack_dagger_2": (slower(DOWN, 0.3, 0.07),),
    "attack_dagger_left": (None, slower(TO_LEFT, 0.3, 0.07)),
    "attack_spear": (SPEAR,), "attack_trident": (SPEAR,),
    "attack_scythe_1": (slower(TO_LEFT, 0.5, 0.1),), "attack_scythe_2": (slower(TO_RIGHT, 0.5, 0.1),),
    "attack_punch_1": (JAB,), "attack_punch_2": (None, JAB),
    "attack_katana_1": (slower(TO_LEFT, 0.4, 0.08),), "attack_katana_2": (slower(HEAVY_RISING, 0.4, 0.08),),
    "attack_katana_3": (slower(DOWN, 0.45, 0.09),),
    "attack_staff_1": (slower(TO_LEFT, 0.4, 0.08),), "attack_staff_2": (slower(TO_RIGHT, 0.4, 0.08),),
    "abyss_blade_swing": (slower(TO_LEFT, 0.5, 0.12),), "earthbreaker_swing": (slower(DOWN, 0.6, 0.16),),
    "perk_blade": (spun(0.6, 1),), "perk_pole": (spun(0.7, 2),), "perk_dagger": (spun(0.5, 1),),
    "perk_dual": (CLASH, CLASH), "perk_heavy": (ROAR,), "perk_fists": (KNOCKS, KNOCKS), "perk_ranged": (PULL,),
    "trim_cast": (CAST, CAST), "trim_call": (CALL,), "trim_storm": (STORM, STORM), "trim_slam": (SLAM, SLAM), "trim_roar": (OPEN_UP, OPEN_UP),
    "trim_point": (POINT,), "trim_summon": (SUMMON, SUMMON), "trim_veil": (VEIL, VEIL), "trim_feast": (LOWERED, BITE),
    "trim_charge": (CHARGING, CHARGING), "trim_whirl": (WHIRL,), "trim_guard": (LOCK, LOCK), "trim_time": (DIAL,), "trim_gaze": (LOWERED, TO_BROW),
    "orbital_cast": (ROD_OUT,), "orbital_reel": (ROD_BACK,),
    "throw_over": (OVERHAND,), "throw_side": (SIDEARM,), "throw_under": (UNDERHAND,),
    "throw_over_left": (None, OVERHAND), "throw_side_left": (None, SIDEARM), "throw_under_left": (None, UNDERHAND),
    "draw_back": (FROM_BACK,), "draw_hip": (FROM_HIP,), "draw_belt": (FROM_BELT,),
    "stow_back": (FROM_BACK,), "stow_hip": (FROM_HIP,), "stow_belt": (FROM_BELT,),
    "grapple_fly": (HANGING, None, True),
    "stab": (STAB,),
    "parry": (PARRY,),
    "heavy_charge": (CHARGE, None, "hold_on_last_frame"), "heavy_swing": (HEAVY_SWING,),
    "abyss_blade_charge": ([(0.0, None, *REST), (0.5, "easeOutQuad", (4, 1, -3), (-104, -56, 0)), (1.0, "easeInOutSine", (4, 1, -3), (-110, -66, 0))],
                           None, "hold_on_last_frame"),
    "abyss_blade_spin": (SPIN,),
    "earthbreaker_charge": (CHARGE, None, "hold_on_last_frame"), "earthbreaker_quake": (slower(HEAVY_SWING, 0.6, 0.12),),
    "scythe_uppercut": (UPPERCUT,),
    "glove_heavy": (HEAVY_PUNCH,),
    "katana_slash": (slower(TO_RIGHT, 0.4, 0.11),),
    "staff_sweep": (slower(TO_LEFT, 0.45, 0.14),),
    "atomic_slash": ([(0.0, None, (-11, 6, -3), (-84, 60, -32)), (0.05, "easeOutQuad", (-11, 6, -3), (-84, 64, -32)),
                      (0.12, "easeOutExpo", *ATOMIC_OUT), (0.3, "easeOutSine", *ATOMIC_OUT)], None, "hold_on_last_frame"),
    "atomic_return": ([(0.0, None, *ATOMIC_OUT), (0.07, "easeOutExpo", *ATOMIC_BACK), (0.18, "easeOutSine", *ATOMIC_BACK),
                       (0.32, "easeInOutSine", *LOW), (0.45, "easeOutSine", *REST)],),
    "atomic_miss": ([(0.0, None, *ATOMIC_OUT), (0.18, "easeInOutSine", *LOW_RIGHT), (0.35, "easeOutSine", *REST)],),
}


def bone(keys):
    out = {"rotation": {}, "position": {}}
    for t, easing, pos, rot in keys:
        for channel, v in (("rotation", rot), ("position", pos)):
            key = {"vector": [round(float(x), 2) for x in v]}
            if easing:
                key["easing"] = easing
            out[channel][f"{round(t, 4):g}"] = key
    return out


def main():
    folder, only = sys.argv[1], set(sys.argv[2:])
    os.makedirs(folder, exist_ok=True)
    for name, move in MOVES.items():
        if only and name not in only:
            continue
        main_hand, off, loop = (*move, None, False)[:3] if len(move) < 3 else move
        bones = {}
        if main_hand:
            bones["main_hand"] = bone(main_hand)
        if off:
            bones["off_hand"] = bone(off)
        data = {"format_version": "1.8.0", "animations": {name: {
            "loop": loop or False, "animation_length": round((main_hand or off)[-1][0], 4), "bones": bones}}}
        with open(os.path.join(folder, name + ".json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump(data, f, indent=2)
            f.write("\n")
    print(len(only or MOVES), "written")


if __name__ == "__main__":
    main()
