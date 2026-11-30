"""Lâmina do Abismo animations (v0.4.0): the greatsword is always held with both hands.

They play on their own layer (AbyssBladeClient, below the main one), so the heavy attack, the parry
and the finishers still play over them:

  abyss_blade_hold   loop while the blade is in the main hand: both hands on the grip at the belly,
                     the blade raised in front, tip up and forward, breathing a little.
  abyss_blade_swing  every swing (it hits a 180° arc): from the right shoulder across to the left
                     hip in a wide two-handed sweep, then back to the stance. 0.5 s; the hit
                     lands around 0.12 s like the vanilla swing.
  abyss_blade_guard  while the right click is held: the blade upright in front of the chest, both
                     hands on the grip, the flat toward the enemy.

These two play on the main layer (they replace the axe's heavy_charge / heavy_swing for the blade):

  abyss_blade_charge holding G (Giro): the blade goes low and back past the right hip, flat, the
                     torso coiled to the right. Holds the last frame until the release.
  abyss_blade_spin   releasing G: the coil unwinds into one flat 360° cut, back-right, front,
                     back-left, then back to the stance. 0.55 s.
  abyss_blade_fury   the Fúria starts: hunches over the blade, then throws the chest back in the
                     roar with the blade pointing at the ground, and settles back. 1 s.

The left hand always grabs the grip ("grab") just below the right one, near the pommel. Only arms,
items and torso move: the head stays free (it would lock the look) and the legs stay vanilla.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402

BLADE = {"right": "abyss_blade"}
# The grip spans 0.02-0.27 of the blade's axis; the right fist sits at ~0.12 (vanilla's grip),
# the left one just below it, toward the pommel.
LEFT_GRIP = (0.0, 0.06)


def stance(hand, pitch, yaw=0.0, torso_y=0.0, torso_x=0.0):
    return {
        "aim": {"hand": hand, "pitch": pitch, "yaw": yaw},
        "grab": LEFT_GRIP,
        "torso": {"rot": (torso_x, torso_y, 0)},
    }


# ------------------------------------------------------------------ hold (loop)
HOLD_A = stance((6.0, -10.5, 0.5), 52, -8)
HOLD_B = stance((6.0, -11.0, 0.5), 49, -8)   # breathing: a little lower, the tip dips
HOLD = [
    (0.0, None, HOLD_A),
    (1.25, "easeInOutSine", HOLD_B),
    (2.5, "easeInOutSine", HOLD_A),
]

# ------------------------------------------------------------------ swing (every attack)
SWING = [
    (0.0, None, HOLD_A),
    # Wind-up: hands by the right shoulder, the blade back over it.
    (0.07, "easeOutQuad", stance((3.0, -3.0, 4.0), 40, 115, torso_y=-18)),
    # The cut: flat and wide across the front.
    (0.13, "easeInQuad", stance((8.0, -8.0, 1.0), 0, 0, torso_y=0, torso_x=6)),
    # Follow-through: down to the left hip.
    (0.22, "easeOutCubic", stance((5.0, -12.0, -5.0), -20, -110, torso_y=22, torso_x=8)),
    (0.5, "easeInOutSine", HOLD_A),
]

# ------------------------------------------------------------------ guard (right click)
GUARD = [
    (0.0, None, HOLD_A),
    (0.12, "easeOutCubic", stance((5.0, -6.5, 0.0), 82, -4)),
]

# ------------------------------------------------------------------ Giro (heavy attack on G)
COILED = stance((2.5, -10.0, 5.5), 5, 135, torso_y=-35)
CHARGE = [
    (0.0, None, HOLD_A),
    (0.15, "easeOutCubic", stance((5.0, -10.0, 3.0), 25, 70, torso_y=-15)),
    (0.6, "easeOutBack", COILED),
]
SPIN = [
    (0.0, None, COILED),
    (0.06, "easeInQuad", stance((6.0, -9.0, 3.0), 2, 60, torso_y=-15, torso_x=4)),
    (0.12, "easeOutQuad", stance((8.0, -9.0, 0.0), 0, -10, torso_y=10, torso_x=6)),
    (0.2, "easeOutCubic", stance((4.0, -10.0, -5.5), 4, -140, torso_y=40, torso_x=4)),
    (0.55, "easeInOutSine", HOLD_A),
]

# ------------------------------------------------------------------ Fúria (the perk starts)
ROAR = stance((7.0, -12.0, 0.0), -24, -4, torso_x=-14)
FURY = [
    (0.0, None, HOLD_A),
    (0.12, "easeOutCubic", stance((6.0, -12.0, 0.5), 20, -6, torso_x=10)),   # gathers, hunched
    (0.3, "easeOutBack", ROAR),
    (0.65, "linear", stance((7.0, -12.2, 0.0), -26, -4, torso_x=-15)),
    (1.0, "easeInOutSine", HOLD_A),
]

if __name__ == "__main__":
    main([
        ("abyss_blade_hold", HOLD, 2.5, True, BLADE, None),
        ("abyss_blade_swing", SWING, 0.5, False, BLADE, None),
        ("abyss_blade_guard", GUARD, 0.12, "hold_on_last_frame", BLADE, None),
        ("abyss_blade_charge", CHARGE, 0.6, "hold_on_last_frame", BLADE, None),
        ("abyss_blade_spin", SPIN, 0.55, False, BLADE, None),
        ("abyss_blade_fury", FURY, 1.0, False, BLADE, None),
    ])
