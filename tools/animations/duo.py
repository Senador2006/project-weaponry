"""Finishers of the duplas: Guardião (sword + shield) and Muralha (axe + shield).

The shield is the vanilla off-hand item: only the left arm is posed (raised in front of the chest
like the vanilla blocking pose, or punched forward for the bash). "blade" is the right-hand weapon
around the arm's plane: 0 = forward, 90 = up, 180 = back, 270 = down.

Timing must match GuardianFinisherTimeline / BulwarkFinisherTimeline:
  finisher_guardian_guard     plays at 0, held
  finisher_guardian_bash      plays at BASH - 4 (22): the shield lands at 0.2 s (26)
  finisher_guardian_riposte   plays at RIPOSTE - 4 (34): the blade goes in at 0.2 s (38)
  finisher_bulwark_charge     loop while charging (0-16)
  finisher_bulwark_raise      plays at RAISE (40), held
  finisher_bulwark_chop       plays at CHOP - 3 (45): the axe lands at 0.15 s (48)
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402
from rig import dummy  # noqa: E402

SWORD = {"right": "sword"}
AXE = {"right": "axe"}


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

# Vanilla blocking pose of the left arm: about -54° X and +30° Y (shield across the chest).
SHIELD_UP = {"rot": (-58, 30, 0), "pos": (0, 0, -0.4)}

# ------------------------------------------------------------------ Guardião
# Guard: shield up in front, sword low and forward at the hip, weight on the back leg.
GUARD = {
    "right_arm": {"rot": (-28, -6, 6), "pos": (0, 0, 0.4)},
    "blade": -12,
    "left_arm": SHIELD_UP,
    "torso": {"rot": (4, -12, 0)},
    "head": {"rot": (0, 8, 0)},
    **legs(14, -16, -0.6, 0.2, spread=4),
}
GUARDIAN_GUARD = [
    (0.0, None, START),
    (0.15, "easeOutQuad", GUARD),
    (0.4, "easeInOutSine", {**GUARD, "body": {"pos": (0, -0.8, 0.3)}}),  # braces for the blow
]

# Bash: winds the shield back, then punches it forward into the face, stepping in.
BASHED = {
    "right_arm": {"rot": (-10, -4, 10), "pos": (0, 0, 1.0)},
    "blade": -20,
    "left_arm": {"rot": (-86, 4, 0), "pos": (0, 0, -2.2)},
    "torso": {"rot": (10, -26, 0)},
    "head": {"rot": (4, 14, 0)},
    **legs(26, -34, -0.9, -0.4, z=1.4, spread=4),
}
GUARDIAN_BASH = [
    (0.0, None, {**GUARD, "body": {"pos": (0, -0.8, 0.3)}}),
    (0.1, "easeOutQuad", {  # winds back
        "left_arm": {"rot": (-44, 52, -10), "pos": (0, 0, 1.0)},
        "torso": {"rot": (2, 18, 0)},
        "head": {"rot": (0, -10, 0)},
        "right_arm": {"rot": (-20, -4, 8), "pos": (0, 0, 0.6)},
        "blade": -16,
    }),
    (0.2, "easeOutExpo", BASHED),  # the shield lands
    (0.4, "easeInOutSine", {**BASHED, "left_arm": {"rot": (-78, 8, 0), "pos": (0, 0, -1.6)}}),
]

# Riposte: the shield sweeps aside and the sword goes straight through, a deep lunge.
THRUST = {
    "right_arm": {"rot": (-88, -6, 0), "pos": (0, 0, -1.8)},
    "blade": 2,
    "left_arm": {"rot": (-24, 40, -34), "pos": (0, 0, 0.8)},
    "torso": {"rot": (14, -20, 0)},
    "head": {"rot": (6, 12, 0)},
    **legs(34, -44, -1.4, -0.6, z=1.8, spread=4),
}
GUARDIAN_RIPOSTE = [
    (0.0, None, {**BASHED, "left_arm": {"rot": (-78, 8, 0), "pos": (0, 0, -1.6)}}),
    (0.1, "easeOutQuad", {  # draws the sword back, the shield opening the way
        "right_arm": {"rot": (12, 12, 12), "pos": (0, 0, 1.6)},
        "blade": 4,
        "left_arm": {"rot": (-50, 46, -20), "pos": (0, 0, 0)},
        "torso": {"rot": (4, 18, 0)},
        "head": {"rot": (0, -8, 0)},
    }),
    (0.2, "easeOutExpo", THRUST),  # through
    (0.5, "easeInOutSine", {**THRUST, "right_arm": {"rot": (-84, -6, 0), "pos": (0, 0, -1.6)}, "blade": 0}),
]

# ------------------------------------------------------------------ Muralha
# Charge (loop): shield forward, axe held back low, leaning into the run.
RUN_A = {
    "right_arm": {"rot": (34, 4, 14), "pos": (0, 0, 1.0)},
    "blade": 205,
    "left_arm": {"rot": (-80, 16, 0), "pos": (0, 0, -1.0)},
    "torso": {"rot": (22, -8, 0)},
    "head": {"rot": (-18, 6, 0)},
    "right_leg": {"rot": (-44, 0, 2), "pos": (0, 0, 0)},
    "left_leg": {"rot": (38, 0, -2), "pos": (0, 0, 0)},
    "body": {"pos": (0, -0.4, 0)},
}
RUN_B = {**RUN_A,
         "right_arm": {"rot": (40, 4, 14), "pos": (0, 0, 1.0)},
         "right_leg": {"rot": (38, 0, 2), "pos": (0, 0, 0)},
         "left_leg": {"rot": (-44, 0, -2), "pos": (0, 0, 0)}}
BULWARK_CHARGE = [
    (0.0, None, RUN_A),
    (0.125, "easeInOutSine", {"body": {"pos": (0, -1.0, 0)}}),
    (0.25, "easeInOutSine", RUN_B),
    (0.375, "easeInOutSine", {"body": {"pos": (0, -1.0, 0)}}),
    (0.5, "easeInOutSine", RUN_A),
]

# Raise: one hand, axe high over the head, the shield lowered at the side, back arched.
RAISED = {
    "right_arm": {"rot": (-168, 4, 10), "pos": (0, 0, 0.6)},
    "blade": 200,
    "left_arm": {"rot": (14, 0, -14), "pos": (0, 0, 0)},
    "torso": {"rot": (-12, 6, 0)},
    "head": {"rot": (26, 0, 0)},  # looking down at the enemy on the ground
    **legs(10, -14, -0.4, spread=6),
}
BULWARK_RAISE = [
    (0.0, None, {**RUN_A, "body": {"pos": (0, 0, 0)}}),
    (0.2, "easeOutQuad", RAISED),
    (0.5, "easeInOutSine", {**RAISED, "right_arm": {"rot": (-174, 4, 10), "pos": (0, 0, 0.6)}, "blade": 206}),
]

# Chop: whips the axe down into the enemy's chest with the whole body; stays bent over it.
CHOPPED = {
    "right_arm": {"rot": (-42, -8, 0), "pos": (0, 0, -1.6)},
    "blade": 280,
    "left_arm": {"rot": (20, 0, -18), "pos": (0, 0, 0.6)},
    "torso": {"rot": (32, -6, 0)},
    "head": {"rot": (16, 0, 0)},
    **legs(-30, 30, -1.6, -0.4, z=3.0, spread=6),
}
BULWARK_CHOP = [
    (0.0, None, {**RAISED, "right_arm": {"rot": (-174, 4, 10), "pos": (0, 0, 0.6)}, "blade": 206}),
    (0.08, "easeInQuad", {  # over the top
        "right_arm": {"rot": (-128, -2, 6), "pos": (0, 0, 0)},
        "blade": 120,
        "torso": {"rot": (8, 0, 0)},
    }),
    (0.15, "easeOutExpo", CHOPPED),  # impact
    (0.4, "easeOutSine", {**CHOPPED, "body": {"pos": (0, -1.3, -0.3)}}),
]

if __name__ == "__main__":
    main([
        ("finisher_guardian_guard", GUARDIAN_GUARD, 0.4, "hold_on_last_frame", SWORD, lambda i: dummy(28)),
        ("finisher_guardian_bash", GUARDIAN_BASH, 0.4, "hold_on_last_frame", SWORD, lambda i: dummy(20, lean=0 if i < 2 else -30)),
        ("finisher_guardian_riposte", GUARDIAN_RIPOSTE, 0.5, "hold_on_last_frame", SWORD, lambda i: dummy(16, lean=0 if i < 2 else 18)),
        ("finisher_bulwark_charge", BULWARK_CHARGE, 0.5, True, AXE, None),
        ("finisher_bulwark_raise", BULWARK_RAISE, 0.5, "hold_on_last_frame", AXE, None),
        ("finisher_bulwark_chop", BULWARK_CHOP, 0.4, "hold_on_last_frame", AXE, None),
    ])
