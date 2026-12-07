"""Samurai e Ninjas (v1.2.0): katana, staff and Katana Atômica animations.

The katana is held like a sword (models/item/katana = vanilla handheld, rig "sword"); the staff
like the vanilla spear (models/item/staff_in_hand = vanilla spear_in_hand, rig "spear"). Poses use
"aim" (hand position in readable pixels from the neck: forward, up, right; weapon pitch/yaw,
yaw + = to the player's right) and "grab" (left hand on the staff).

Gameplay (the head isn't animated, it would lock the look):
  katana_slash   0.4 s   right click: the horizontal cut, left to right, stepping in
  staff_sweep    0.45 s  right click: the low wide sweep, both hands on the staff
  atomic_slash   0.3 s   Corte Duplo, the way out: a diagonal cut ending low on the far side (held)
  atomic_return  0.45 s  Corte Duplo, the way back: the reverse cut, then back to holding
  atomic_miss    0.35 s  Corte Duplo that hit nobody: from the held pose back to holding

Finishers (times must match KatanaFinisherTimeline / StaffFinisherTimeline):
  finisher_katana_through  from DRAW (tick 2): iai draw and the cut through at THROUGH (tick 8 =
                           0.3 s), arriving past the enemy at ARRIVED (tick 12 = 0.5 s); held
  finisher_katana_wait     from ARRIVED: back to the enemy, blade out to the side; slow breathing (loop)
  finisher_katana_sheathe  from SHEATHE_START (tick 38): the blade back along the left hip, the
                           sheathe click at SHEATHE (tick 48 = 0.5 s); held to the end
  finisher_staff_strikes   from STRIKES_ANIM (tick 9): four blows at ticks 12, 17, 22, 27
                           (0.15, 0.4, 0.65, 0.9 s); held
  finisher_staff_sweep     from SWEEP_ANIM (tick 33): wind back and the sweep at SWEEP (tick 40 =
                           0.35 s), finishing low; held
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402
from rig import apply, dummy, part_matrix  # noqa: E402

KATANA = {"right": "sword"}
ATOMIC = {"right": "atomic_katana"}  # the 3D model, a little longer
STAFF = {"right": "spear"}

STILL = {
    "torso": {"rot": (0, 0, 0)},
    "body": {"pos": (0, 0, 0)},
    "right_leg": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "left_leg": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
}
IDLE = {  # vanilla "holding an item": animations end here so nothing pops when they stop
    "right_arm": {"rot": (-18, 0, 0), "pos": (0, 0, 0)},
    "right_item": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "left_arm": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    **STILL,
}


def _lowest_foot(pose):
    feet = []
    for leg in ("right_leg", "left_leg"):
        M = part_matrix(pose, leg)
        feet.append(24 - max(apply(M, (x, 12, z))[1] for x in (-2, 2) for z in (-2, 2)))
    return min(feet)


def legs(right, left, body_y=0.0, body_z=0.0, z=0.0, spread=2):
    """A stance; body_y is how low to sink, kept just high enough that no foot goes into the ground."""
    pose = {
        "right_leg": {"rot": (right, 0, spread), "pos": (0, 0, z)},
        "left_leg": {"rot": (left, 0, -spread), "pos": (0, 0, z)},
        "body": {"pos": (0, 0, body_z)},
    }
    floor = -_lowest_foot(pose)  # the body height that puts the lowest foot on the ground
    pose["body"] = {"pos": (0, round(max(body_y, floor), 2), body_z)}
    return pose


def gameplay(keys):
    return [(t, e, {k: v for k, v in p.items() if k != "head"}) for t, e, p in keys]


# ================================================================== katana
DRAWN_LEFT = {  # blade at the left hip, edge out, about to cut across
    "aim": {"hand": (4, -9, -2), "pitch": -4, "yaw": -80},
    "left_arm": {"rot": (-30, 30, 0), "pos": (0, 0, 0)},
    "torso": {"rot": (4, -22, 0)},
    **legs(8, -12, -0.4, 0.0, spread=3),
}
CUT_MID = {  # straight out in front, mid cut
    "aim": {"hand": (10, -6, 2), "pitch": 0, "yaw": 0},
    "left_arm": {"rot": (-20, 10, -10), "pos": (0, 0, 0)},
    "torso": {"rot": (6, 0, 0)},
    **legs(14, -20, -0.6, -0.4, z=1.0, spread=3),
}
CUT_END = {  # follow-through: the blade out to the right, shoulders turned
    "aim": {"hand": (8, -6, 8), "pitch": -6, "yaw": 75},
    "left_arm": {"rot": (-10, -8, -18), "pos": (0, 0, 0)},
    "torso": {"rot": (6, 24, 0)},
    **legs(16, -22, -0.7, -0.6, z=1.4, spread=3),
}
KATANA_SLASH = [
    (0.0, None, IDLE),
    (0.06, "easeOutQuad", DRAWN_LEFT),
    (0.11, "easeInQuad", CUT_MID),
    (0.16, "easeOutExpo", CUT_END),
    (0.24, "easeOutSine", {**CUT_END, "aim": {"hand": (8, -7, 8), "pitch": -10, "yaw": 80}}),
    (0.4, "easeInOutSine", IDLE),
]

# ------------------------------------------------------------------ Katana Atômica
ATOMIC_OUT = {  # the way out: a rising-to-falling diagonal cut, low lunge, blade low on the far right
    "aim": {"hand": (9, -10, 7), "pitch": -30, "yaw": 55},
    "left_arm": {"rot": (20, -10, -24), "pos": (0, 0, 1.0)},
    "torso": {"rot": (18, 22, 0)},
    **legs(30, -36, -1.6, -0.6, z=2.0, spread=4),
}
ATOMIC_HELD = {**ATOMIC_OUT, "aim": {"hand": (9, -10.5, 7), "pitch": -34, "yaw": 58},
               **legs(30, -36, -1.8, -0.6, z=2.0, spread=4)}  # the slash's last frame, held until the way back
ATOMIC_SLASH = [
    (0.0, None, IDLE),
    (0.05, "easeOutQuad", {  # high on the left, coiled
        "aim": {"hand": (5, 0, -3), "pitch": 40, "yaw": -70},
        "left_arm": {"rot": (-40, 20, 0), "pos": (0, 0, 0)},
        "torso": {"rot": (-2, -24, 0)},
        **legs(10, -14, -0.3, 0.0, spread=3),
    }),
    (0.12, "easeOutExpo", ATOMIC_OUT),
    (0.3, "easeOutSine", ATOMIC_HELD),
]
ATOMIC_MISS = [  # the cut found nobody: no way back, just recover from the held pose
    (0.0, None, ATOMIC_HELD),
    (0.35, "easeInOutSine", IDLE),
]
ATOMIC_BACK = {  # the reverse cut: blade swept back across to the left, high
    "aim": {"hand": (8, -4, -4), "pitch": 18, "yaw": -75},
    "left_arm": {"rot": (-20, 20, -6), "pos": (0, 0, 0)},
    "torso": {"rot": (8, -24, 0)},
    **legs(22, -28, -1.0, -0.4, z=1.4, spread=4),
}
ATOMIC_RETURN = [
    (0.0, None, ATOMIC_OUT),
    (0.07, "easeOutExpo", ATOMIC_BACK),
    (0.2, "easeOutSine", {**ATOMIC_BACK, "aim": {"hand": (8, -5, -4), "pitch": 14, "yaw": -80}}),
    (0.45, "easeInOutSine", IDLE),
]

# ------------------------------------------------------------------ katana finisher
IAI_READY = {  # crouched, the hilt at the left hip, blade pointing back (still "in the sheath")
    "aim": {"hand": (3, -10, -2), "pitch": -8, "yaw": -165},
    "left_arm": {"rot": (-24, 34, 0), "pos": (0, 0, 0)},
    "torso": {"rot": (14, -16, 0)},
    "head": {"rot": (-6, 10, 0)},
    **legs(24, -30, -1.4, 0.0, z=1.4, spread=4),
}
IAI_CUT = {  # the cut through: low dash, blade level across in front
    "aim": {"hand": (10, -8, 3), "pitch": 0, "yaw": 20},
    "left_arm": {"rot": (30, -10, -20), "pos": (0, 0, 1.0)},
    "torso": {"rot": (20, 6, 0)},
    "head": {"rot": (-14, 0, 0)},
    **legs(40, -46, -2.2, -0.6, z=2.6, spread=4),
}
IAI_PAST = {  # arrived past the enemy: deep stance, blade held out to the right, level
    "aim": {"hand": (5, -7, 9), "pitch": -8, "yaw": 95},
    "left_arm": {"rot": (8, -6, -16), "pos": (0, 0, 0.6)},
    "torso": {"rot": (14, 26, 0)},
    "head": {"rot": (-6, -18, 0)},
    **legs(30, -34, -1.8, -0.4, z=2.0, spread=5),
}
KATANA_THROUGH = [
    (0.0, None, IAI_READY),
    (0.22, "easeInCubic", {**IAI_READY, "aim": {"hand": (4, -10, -1), "pitch": -6, "yaw": -150}}),
    (0.3, "easeOutExpo", IAI_CUT),
    (0.5, "easeOutQuad", IAI_PAST),
]
WAIT_A = {  # standing with the back to the enemy, blade low out to the side, still
    "aim": {"hand": (3, -9, 9), "pitch": -30, "yaw": 100},
    "left_arm": {"rot": (4, -4, -10), "pos": (0, 0, 0.4)},
    "torso": {"rot": (8, 18, 0)},
    "head": {"rot": (2, -10, 0)},
    **legs(18, -22, -1.0, -0.2, z=1.2, spread=5),
}
WAIT_B = {**WAIT_A, "aim": {"hand": (3, -9.4, 9), "pitch": -32, "yaw": 100},
          "torso": {"rot": (10, 18, 0)}, "head": {"rot": (4, -10, 0)},
          **legs(19, -23, -1.2, -0.2, z=1.2, spread=5)}
KATANA_WAIT = [  # the fade from finisher_katana_through's last frame does the settling
    (0.0, None, WAIT_A),
    (0.8, "easeInOutSine", WAIT_B),
    (1.6, "easeInOutSine", WAIT_A),
]
SHEATHE_ALIGN = {  # the blade brought across in front, back of the blade along the left forearm
    "aim": {"hand": (8, -6, 0), "pitch": 0, "yaw": -130},
    "left_arm": {"rot": (-50, 30, 0), "pos": (0, 0, 0)},
    "torso": {"rot": (4, -10, 0)},
    "head": {"rot": (4, 0, 0)},
    **legs(10, -12, -0.4, 0.0, z=0.6, spread=4),
}
SHEATHED = {  # in: hilt at the left hip, blade pointing straight back, standing tall
    "aim": {"hand": (3, -10, -2), "pitch": -10, "yaw": -170},
    "left_arm": {"rot": (-22, 32, 0), "pos": (0, 0, 0)},
    "torso": {"rot": (0, -6, 0)},
    "head": {"rot": (6, 0, 0)},
    **legs(2, -4, 0.0, 0.0, spread=3),
}
KATANA_SHEATHE = [
    (0.0, None, WAIT_A),
    (0.2, "easeInOutCubic", SHEATHE_ALIGN),
    (0.45, "easeInQuad", {**SHEATHED, "aim": {"hand": (4, -9.5, -2), "pitch": -8, "yaw": -165}}),
    (0.5, "easeOutExpo", SHEATHED),
    (1.0, "easeInOutSine", {**SHEATHED, "head": {"rot": (10, 0, 0)}}),
]

# ================================================================== staff
GUARD = {  # both hands on the staff, level in front at the waist
    "aim": {"hand": (3, -9, 3), "pitch": 6, "yaw": -6},
    "grab": (0.45, 0.7),
    "left_arm": {"pos": (-1.0, 0, -1.6)},
    "torso": {"rot": (6, 10, 0)},
    **legs(8, -10, -0.4, 0.0, spread=3),
}
SWEEP_WIND = {  # the staff drawn back on the left, low
    "aim": {"hand": (2, -9, -2), "pitch": -14, "yaw": -110},
    "grab": (0.45, 0.7),
    "left_arm": {"pos": (-1.0, 0, -1.6)},
    "torso": {"rot": (8, -26, 0)},
    **legs(14, -18, -0.8, 0.0, z=0.6, spread=4),
}
SWEEP_HIT = {  # through the front, at the knees
    "aim": {"hand": (5, -10, 2), "pitch": -24, "yaw": 0},
    "grab": (0.45, 0.7),
    "left_arm": {"pos": (-1.0, 0, -1.6)},
    "torso": {"rot": (14, 0, 0)},
    **legs(24, -28, -1.6, -0.4, z=1.6, spread=5),
}
SWEEP_END = {  # out to the right, the body turned with it; the left hand lets go and balances
    "aim": {"hand": (4, -10, 6), "pitch": -18, "yaw": 80},
    "left_arm": {"rot": (-20, -10, -40), "pos": (0, 0, 0)},
    "torso": {"rot": (12, 26, 0)},
    **legs(24, -28, -1.6, -0.4, z=1.6, spread=5),
}
STAFF_SWEEP = [
    (0.0, None, IDLE),
    (0.08, "easeOutQuad", SWEEP_WIND),
    (0.15, "easeInQuad", SWEEP_HIT),
    (0.21, "easeOutExpo", SWEEP_END),
    (0.28, "easeOutSine", {**SWEEP_END, "aim": {"hand": (4, -10, 6), "pitch": -20, "yaw": 88}}),
    (0.45, "easeInOutSine", IDLE),
]

# ------------------------------------------------------------------ staff finisher
JAB_HIGH = {  # 1: tip to the chest
    "aim": {"hand": (9, -6, 2), "pitch": 4, "yaw": -2},
    "grab": (0.45, 0.7),
    "left_arm": {"pos": (-1.0, 0, -1.6)},
    "torso": {"rot": (12, -8, 0)},
    "head": {"rot": (0, 0, 0)},
    **legs(20, -24, -0.8, -0.4, z=1.4, spread=4),
}
JAB_LOW = {  # 2: tip to the knees
    "aim": {"hand": (8, -11, 2), "pitch": -24, "yaw": -2},
    "grab": (0.45, 0.7),
    "left_arm": {"pos": (-1.0, 0, -1.6)},
    "torso": {"rot": (20, -6, 0)},
    "head": {"rot": (10, 0, 0)},
    **legs(26, -30, -1.6, -0.6, z=1.8, spread=4),
}
CHOP = {  # 3: overhead, brought down on the shoulder
    "aim": {"hand": (8, -5, 1), "pitch": -18, "yaw": -4},
    "grab": (0.45, 0.7),
    "left_arm": {"pos": (-1.0, 0, -1.6)},
    "torso": {"rot": (22, 0, 0)},
    "head": {"rot": (6, 0, 0)},
    **legs(24, -28, -1.4, -0.6, z=1.6, spread=4),
}
RAISED = {  # wind-up for the chop: staff high, tip up and back
    "aim": {"hand": (4, 2, 1), "pitch": 50, "yaw": -4},
    "grab": (0.45, 0.7),
    "left_arm": {"pos": (-1.0, 0, -1.6)},
    "torso": {"rot": (-6, 4, 0)},
    "head": {"rot": (-4, 0, 0)},
    **legs(14, -18, -0.4, 0.0, z=0.8, spread=4),
}
DRIVE = {  # 4: the last thrust, everything behind it
    "aim": {"hand": (11, -7, 2), "pitch": 2, "yaw": -2},
    "grab": (0.45, 0.7),
    "left_arm": {"pos": (-1.0, 0, -1.6)},
    "torso": {"rot": (18, -12, 0)},
    "head": {"rot": (4, 0, 0)},
    **legs(34, -40, -2.0, -0.8, z=2.4, spread=4),
}
GUARD_F = {**GUARD, "head": {"rot": (2, 0, 0)}}


def back_off(pose, by=4):
    hand = pose["aim"]["hand"]
    return {**pose, "aim": {**pose["aim"], "hand": (hand[0] - by, hand[1], hand[2])},
            **legs(12, -16, -0.6, 0.0, z=0.8, spread=4)}


STAFF_STRIKES = [
    (0.0, None, GUARD_F),
    (0.08, "easeOutQuad", back_off(JAB_HIGH)),
    (0.15, "easeOutExpo", JAB_HIGH),
    (0.3, "easeInOutSine", back_off(JAB_LOW, 3)),
    (0.4, "easeOutExpo", JAB_LOW),
    (0.55, "easeInOutCubic", RAISED),
    (0.65, "easeInExpo", CHOP),
    (0.8, "easeInOutSine", back_off(DRIVE, 6)),
    (0.9, "easeOutExpo", DRIVE),
    (1.2, "easeOutSine", {**DRIVE, "aim": {"hand": (10, -7.5, 2), "pitch": 0, "yaw": -2}}),
]
FINAL_WIND = {**SWEEP_WIND, "aim": {"hand": (1, -8, -3), "pitch": -6, "yaw": -140},
              "torso": {"rot": (6, -34, 0)}, "head": {"rot": (4, 14, 0)},
              **legs(18, -22, -1.2, 0.0, z=1.0, spread=5)}
FINAL_HIT = {**SWEEP_HIT, "aim": {"hand": (6, -11, 2), "pitch": -28, "yaw": 0},
             "torso": {"rot": (20, 0, 0)}, "head": {"rot": (10, 0, 0)},
             **legs(34, -38, -2.4, -0.6, z=2.4, spread=6)}
FINAL_END = {**SWEEP_END, "aim": {"hand": (4, -11, 7), "pitch": -22, "yaw": 95},
             "torso": {"rot": (16, 30, 0)}, "head": {"rot": (6, -20, 0)},
             **legs(34, -38, -2.4, -0.6, z=2.4, spread=6)}
STAFF_FINAL = [
    (0.0, None, DRIVE),
    (0.2, "easeInOutCubic", FINAL_WIND),
    (0.35, "easeInExpo", FINAL_HIT),
    (0.45, "easeOutExpo", FINAL_END),
    (0.9, "easeOutSine", {**FINAL_END, "aim": {"hand": (4, -11, 7), "pitch": -24, "yaw": 98}}),
]


def enemy(at):
    return lambda i: dummy(at)


if __name__ == "__main__":
    main([
        ("katana_slash", gameplay(KATANA_SLASH), 0.4, False, KATANA, None),
        ("atomic_slash", gameplay(ATOMIC_SLASH), 0.3, "hold_on_last_frame", ATOMIC, None),
        ("atomic_return", gameplay(ATOMIC_RETURN), 0.45, False, ATOMIC, None),
        ("atomic_miss", gameplay(ATOMIC_MISS), 0.35, False, ATOMIC, None),
        ("finisher_katana_through", KATANA_THROUGH, 0.5, "hold_on_last_frame", KATANA, None),
        ("finisher_katana_wait", KATANA_WAIT, 1.6, True, KATANA, None),
        ("finisher_katana_sheathe", KATANA_SHEATHE, 1.0, "hold_on_last_frame", KATANA, None),
        ("staff_sweep", gameplay(STAFF_SWEEP), 0.45, False, STAFF, None),
        ("finisher_staff_strikes", STAFF_STRIKES, 1.2, "hold_on_last_frame", STAFF, enemy(41.6)),
        ("finisher_staff_sweep", STAFF_FINAL, 0.9, "hold_on_last_frame", STAFF, enemy(41.6)),
    ])
