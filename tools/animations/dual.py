"""Dual-wield finisher.

finisher_dual_ready (0.7 s, played at tick 0): coils low (0-3), explodes into a low dash with both
  blades trailing (3-9), then a full spinning slash that lands the first hit (tick 14).
finisher_dual_barrage (1.6 s, played at tick 14): a flowing 16-hit chain that never repeats a
  move: horizontals, diagonals, rising cuts, thrusts, an overhead, a spinning backhand, and a
  frenzy of alternating jabs at the end. Hit times MUST match DualFinisherTimeline.HITS.
finisher_dual_cross (0.35 s, played at tick 46): blades crossed high, then the X cut (tick 50).
finisher_dual_end (0.7 s, played at tick 56): straightens up and flicks both blades clean.

"blade"/"left_blade": 0 = forward, 90 = up, 180 = back, 270 = down (in the arm's plane).
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402

DUAL = {"right": "sword", "left": "sword"}

# Ticks (relative to BARRAGE_START) of the 16 hits and which hand(s) land them.
HITS = [0, 3, 6, 9, 12, 14, 16, 18, 20, 22, 24, 26, 27, 28, 29, 30]


def legs(right, left, body_y=0.0, body_z=0.0, z=0.0, spread=3, body_x=0.0):
    return {
        "right_leg": {"rot": (right, 0, spread), "pos": (0, 0, z)},
        "left_leg": {"rot": (left, 0, -spread), "pos": (0, 0, z)},
        "body": {"pos": (body_x, body_y, body_z)},
    }


def R(rot, blade, pos=(0, 0, 0)):
    return {"right_arm": {"rot": rot, "pos": pos}, "blade": blade}


def L(rot, blade, pos=(0, 0, 0)):
    """Left arm given as the mirror of a right-arm rotation (so poses read the same)."""
    return {"left_arm": {"rot": (rot[0], -rot[1], -rot[2]), "pos": (-pos[0], pos[1], pos[2])}, "left_blade": blade}


def body(torso, head=(0, 0, 0), **leg):
    return {"torso": {"rot": torso}, "head": {"rot": head}, **legs(**leg)}


# ------------------------------------------------------------------ strike library
# Each strike: (wind-up of the striking hand, contact/follow-through, body at contact).
# Arm rotations are written for the RIGHT hand; L() mirrors them for the left.
STRIKES = {
    # wide horizontal, outside -> across the body
    "flat": ((-92, 70, 40), 0, (-88, -72, 0), 0),
    # backhand horizontal, across -> outside
    "back": ((-92, -70, 0), 0, (-90, 74, 46), 0),
    # diagonal down from high outside to low inside
    "diag_down": ((-168, 24, 22), 140, (-46, -44, 0), -42),
    # rising diagonal from low outside to high inside
    "diag_up": ((-14, 18, 30), -60, (-158, -30, 0), 120),
    # straight overhead chop
    "overhead": ((-176, 0, 8), 160, (-58, -4, 0), -52),
    # rising vertical
    "rise": ((-8, 0, 10), -70, (-170, -2, 6), 110),
    # thrust
    "thrust": ((14, 10, 10), 2, (-88, -6, 0), 0),
    # short jab (frenzy)
    "jab": ((-40, 10, 14), 10, (-84, -10, 0), 4),
}

# Sequence: (hit index, hand, strike, body-at-contact)
SEQ = [
    ("R", "flat", body((6, -30, 0), (4, 8, 0), right=14, left=-22, body_y=-0.3, z=1.2)),        # 0 spin slash lands
    ("L", "diag_up", body((-6, 24, 0), (-6, -6, 0), right=-18, left=12, body_y=-0.2, z=0.8)),
    ("R", "diag_down", body((14, -22, 0), (8, 6, 0), right=22, left=-28, body_y=-0.5, z=1.6)),
    ("RL", "flat", body((12, 0, 0), (6, 0, 0), right=20, left=-24, body_y=-0.4, z=1.4)),        # scissor
    ("R", "thrust", body((18, -18, 0), (8, 0, 0), right=30, left=-38, body_y=-0.6, body_z=-1.0, z=2.4)),
    ("L", "back", body((4, -28, 0), (2, 10, 0), right=-14, left=20, body_y=-0.2, z=1.0)),
    ("R", "rise", body((-14, -10, 0), (-12, 0, 0), right=-10, left=14, body_y=0.0, z=0.6)),
    ("L", "overhead", body((20, 12, 0), (10, 0, 0), right=24, left=-30, body_y=-0.5, z=1.8)),
    ("R", "back", body((6, 34, 0), (4, -8, 0), right=16, left=-20, body_y=-0.3, z=1.2)),        # spinning backhand
    ("L", "thrust", body((18, 18, 0), (8, 0, 0), right=-38, left=30, body_y=-0.6, body_z=-1.0, z=2.4)),
    ("R", "diag_down", body((16, -24, 0), (8, 6, 0), right=24, left=-30, body_y=-0.5, z=1.8)),
    ("L", "jab", body((14, 16, 0), (8, 0, 0), right=-26, left=20, body_y=-0.5, z=1.6)),           # frenzy
    ("R", "jab", body((14, -16, 0), (8, 0, 0), right=22, left=-26, body_y=-0.5, z=1.6)),
    ("L", "jab", body((14, 16, 0), (8, 0, 0), right=-26, left=20, body_y=-0.5, z=1.6)),
    ("R", "jab", body((14, -16, 0), (8, 0, 0), right=22, left=-26, body_y=-0.5, z=1.6)),
    ("RL", "thrust", body((20, 0, 0), (10, 0, 0), right=30, left=-38, body_y=-0.7, body_z=-1.2, z=2.6)),
]
assert len(SEQ) == len(HITS)

GUARD_R = ((-60, 10, 20), 70)   # resting guard of a hand that isn't striking: blade up-forward


def barrage_keys():
    keys = []
    times = [h / 20.0 for h in HITS]
    for i, (hand, strike, bod) in enumerate(SEQ):
        h = times[i]
        wind_rot, wind_blade, hit_rot, hit_blade = STRIKES[strike]
        gap = h - times[i - 1] if i else 0.15
        w = min(0.6 * gap, 0.08)
        for side in hand:
            arm = R if side == "R" else L
            pull = (0, 0, -2.4) if strike in ("thrust", "jab") else (0, 0, -0.8)
            if i > 0 and gap > 0.06:
                keys.append((round(h - w, 3), "easeInOutSine", arm(wind_rot, wind_blade, (0, 0, 1.0))))
            keys.append((h, "easeOutExpo", arm(hit_rot, hit_blade, pull)))
        if len(hand) == 1:
            other = L if hand == "R" else R
            if gap >= 0.1:
                # the idle hand settles into guard between its own strikes
                keys.append((round(h - w / 2, 3), "easeOutSine", other(GUARD_R[0], GUARD_R[1])))
            elif strike == "jab":
                # frenzy: the other hand snaps back while this one strikes
                j = STRIKES["jab"]
                keys.append((h, "easeOutExpo", other(j[0], j[1], (0, 0, 1.2))))
        keys.append((h, "easeOutExpo", bod))
    # the last beat: both blades draw back up for the cross (CROSS animation takes over at 1.6)
    keys.append((1.6, "easeInOutSine", {**R((-130, 10, 30), 120), **L((-130, 10, 30), 120),
                                        **body((0, 0, 0), (-4, 0, 0), right=12, left=-18, z=0.8)}))
    return keys


# ------------------------------------------------------------------ dash (0.7 s, held)
COIL = {**R((40, 6, 18), 200, (0, 0, 1.2)), **L((40, 6, 18), 200, (0, 0, 1.2)),
        **body((34, 0, 0), (-26, 0, 0), right=-36, left=34, body_y=-1.4, z=3.6, spread=6)}
DASH = {**R((62, 4, 22), 192, (0, 0, 1.6)), **L((62, 4, 22), 192, (0, 0, 1.6)),
        **body((40, 0, 0), (-30, 0, 0), right=-52, left=48, body_y=-2.0, z=4.4, spread=4)}
SPIN = {"right_arm": {"rot": (-90, 70, 60), "pos": (0, 0, 0)}, "left_arm": {"rot": (-90, -70, -60), "pos": (0, 0, 0)},
        "aim": {"hand": (2, -3, 11), "pitch": 4, "yaw": 95}, "left_aim": {"hand": (2, -3, -11), "pitch": 4, "yaw": -95},
        **body((8, 0, 0), (2, 0, 0), right=10, left=-16, body_y=-0.6, z=1.0, spread=8)}
READY = [
    (0.0, None, {**R((-18, 0, 0), 8), **L((-18, 0, 0), 8), **body((0, 0, 0), right=0, left=0, spread=0)}),
    (0.15, "easeOutQuad", COIL),                      # tick 3: coiled
    (0.2, "easeOutExpo", DASH),                       # bursts away
    (0.42, "linear", {**DASH, **body((42, 0, 0), (-30, 0, 0), right=46, left=-50, body_y=-2.0, z=4.4, spread=4)}),
    (0.5, "easeInOutSine", {**R((-60, 50, 50), 30), **L((-60, 50, 50), 30),
                            **body((20, 0, 0), (-10, 0, 0), right=-20, left=18, body_y=-1.0, z=2.4, spread=6)}),
    (0.62, "easeOutSine", SPIN),                      # spinning, blades out like a blade wheel
    (0.7, "easeOutExpo", {**R(STRIKES["flat"][2], 0, (0, 0, -0.8)), **L(GUARD_R[0], GUARD_R[1]),
                          **SEQ[0][2]}),              # tick 14: first hit
]

# ------------------------------------------------------------------ cross (0.35 s, held)
CROSSED = {**R((-166, -36, -4), 128, (0, 0, 0.8)), **L((-166, -36, -4), 128, (0, 0, 0.8)),
           **body((-12, 0, 0), (-8, 0, 0), right=14, left=-20, body_y=0.0, z=0.6)}
CUT = {
    "right_arm": {"rot": (-40, 20, 50), "pos": (0, 0, -1.4)},
    "left_arm": {"rot": (-40, -20, -50), "pos": (0, 0, -1.4)},
    "aim": {"hand": (6, -7, 11), "pitch": -24, "yaw": 64},
    "left_aim": {"hand": (6, -7, -11), "pitch": -24, "yaw": -64},
    **body((26, 0, 0), (12, 0, 0), right=32, left=-42, body_y=-0.8, body_z=-1.4, z=3.6, spread=6),
}
CROSS = [
    (0.0, None, {**R((-130, 10, 30), 120), **L((-130, 10, 30), 120),
                 **body((0, 0, 0), (-4, 0, 0), right=12, left=-18, z=0.8)}),
    (0.12, "easeOutQuad", CROSSED),
    (0.15, "linear", {**CROSSED, **body((-14, 0, 0), (-10, 0, 0), right=14, left=-20, body_y=0.2, z=0.6)}),
    (0.2, "easeOutExpo", {**CUT, "aim": {"hand": (6, -6.5, 12), "pitch": -16, "yaw": 72},
                          "left_aim": {"hand": (6, -6.5, -12), "pitch": -16, "yaw": -72}}),
    (0.35, "easeOutSine", CUT),
]

# ------------------------------------------------------------------ end (0.7 s, held)
LOWERED = {**R((-6, 0, 16), 250), **L((-6, 0, 16), 250),
           **body((2, 0, 0), (6, 0, 0), right=4, left=-6, body_y=0.0, z=0.0, spread=4)}
END = [
    (0.0, None, CUT),
    (0.25, "easeInOutSine", {**R((-40, 30, 40), 60), **L((-40, 30, 40), 60),
                             **body((6, 0, 0), (2, 0, 0), right=8, left=-12, body_y=-0.2, z=0.8, spread=5)}),
    (0.38, "easeOutExpo", {**R((8, 0, 26), 240), **L((8, 0, 26), 240),
                           **body((4, 0, 0), (6, 0, 0), right=4, left=-8, body_y=-0.3, z=0.2, spread=5)}),  # the flick
    (0.7, "easeInOutSine", LOWERED),
]

if __name__ == "__main__":
    hit_times = [h / 20.0 for h in HITS]
    main([
        ("finisher_dual_ready", READY, 0.7, "hold_on_last_frame", DUAL, None),
        ("finisher_dual_barrage", barrage_keys(), 1.6, "hold_on_last_frame", DUAL, None, hit_times, ("front",)),
        ("finisher_dual_cross", CROSS, 0.35, "hold_on_last_frame", DUAL, None),
        ("finisher_dual_end", END, 0.7, "hold_on_last_frame", DUAL, None),
    ])
