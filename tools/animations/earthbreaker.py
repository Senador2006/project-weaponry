"""Rompe-Terra animations (v0.4.0): the great axe is always held with both hands.

On the two-handed layer (AbyssBladeClient, below the main one), like the Lâmina do Abismo's:

  earthbreaker_hold   loop while it's in the main hand: both hands on the leather grip at the belly,
                      the axe slanted up across the body, head high to the left; breathing a little.
  earthbreaker_swing  every swing: the axe goes up over the right shoulder and comes down in a
                      two-handed overhead chop in front, then back to the stance. 0.6 s; the chop
                      lands around 0.16 s.

On the main layer (they replace the axe's heavy_charge / heavy_swing for it):

  earthbreaker_charge holding G (Terremoto): the axe raised high over the head, the head behind,
                      the chest thrown back. Holds the last frame until the release.
  earthbreaker_quake  releasing G: the axe comes down and slams the ground in front, the torso
                      bent over it; stays down a moment (the ground breaks), then back. 0.75 s.

The left hand always grabs the grip ("grab") below the right one, toward the pommel. Only arms,
items and torso move: the head stays free and the legs stay vanilla.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402

AXE = {"right": "earthbreaker"}
# Shaft fractions (0 = pommel spike, 1 = top of the horn): the leather grip spans ~0.11-0.32; the
# right fist sits at its top (~0.26, rig: model y 6.5), the left one below it, toward the pommel.
LEFT_GRIP = (0.1, 0.15)


def stance(hand, pitch, yaw=0.0, torso_y=0.0, torso_x=0.0):
    return {
        "aim": {"hand": hand, "pitch": pitch, "yaw": yaw},
        "grab": LEFT_GRIP,
        "torso": {"rot": (torso_x, torso_y, 0)},
    }


# ------------------------------------------------------------------ hold (loop)
HOLD_A = stance((6.0, -10.0, 0.5), 58, -18)
HOLD_B = stance((6.0, -10.5, 0.5), 55, -18)   # breathing: a little lower
HOLD = [
    (0.0, None, HOLD_A),
    (1.25, "easeInOutSine", HOLD_B),
    (2.5, "easeInOutSine", HOLD_A),
]

# ------------------------------------------------------------------ swing (every attack)
SWING = [
    (0.0, None, HOLD_A),
    # Wind-up: hands up by the right shoulder, the head of the axe back over it.
    (0.08, "easeOutQuad", stance((2.5, 2.0, 2.5), 125, 15, torso_y=-10, torso_x=-6)),
    # The chop: straight down in front.
    (0.16, "easeInQuad", stance((8.0, -6.0, 0.5), 0, 0, torso_x=12)),
    # Follow-through: the head low in front.
    (0.24, "easeOutCubic", stance((7.0, -10.5, 0.0), -40, -4, torso_x=18)),
    (0.6, "easeInOutSine", HOLD_A),
]

# ------------------------------------------------------------------ Terremoto (heavy attack on G)
RAISED = stance((1.5, 5.0, 1.0), 150, 0, torso_x=-12)
CHARGE = [
    (0.0, None, HOLD_A),
    (0.15, "easeOutCubic", stance((4.0, -2.0, 1.0), 110, -5, torso_x=-4)),
    (0.6, "easeOutBack", RAISED),
]
SLAMMED = stance((8.0, -11.0, 0.0), -40, 0, torso_x=28)
QUAKE = [
    (0.0, None, RAISED),
    (0.07, "easeInQuad", stance((7.0, 0.0, 0.5), 60, 0, torso_x=8)),
    (0.13, "easeInCubic", SLAMMED),                                     # impact
    (0.4, "linear", stance((8.0, -11.2, 0.0), -42, 0, torso_x=29)),     # holds it in the ground
    (0.75, "easeInOutSine", HOLD_A),
]

if __name__ == "__main__":
    main([
        ("earthbreaker_hold", HOLD, 2.5, True, AXE, None),
        ("earthbreaker_swing", SWING, 0.6, False, AXE, None),
        ("earthbreaker_charge", CHARGE, 0.6, "hold_on_last_frame", AXE, None),
        ("earthbreaker_quake", QUAKE, 0.75, False, AXE, None),
    ])
