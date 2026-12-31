"""Trims for the Win (v1.3.0): the gesture a trim ability is cast with; one per kind since v1.4.0.

  trim_cast    0.5 s   both hands drawn in to the chest, then pushed out in front, palms out (Costa)
  trim_call    0.6 s   an arm raised to the sky, that brings something down (Canhão Orbital, Horse Gambler)
  trim_storm   0.75 s  both arms raised to the sky, wide open (Maré, Tempestade, Torre)
  trim_slam    0.6 s   both fists over the head and down on the ground (Moldador, Elevador)
  trim_roar    0.7 s   curled up, then the chest and arms thrown open (Silêncio, Costela, Inferno...)
  trim_point   0.5 s   an arm, or the weapon in it, thrust at the target (Parafuso, Olho, Custos Legis...)
  trim_summon  0.7 s   arms crossed low, then swept up and out: something rises (Vex)
  trim_veil    0.55 s  the forearms closed over the face, like a cloak (Silêncio Absoluto, Piada Mortal, Copycat)
  trim_feast   0.7 s   the left hand brought to the mouth, three bites (Anfitrião)
  trim_charge  0.5 s   head down, arms thrown back (Focinho)
  trim_whirl   0.7 s   both arms swung around the body, one way and the other (Duna, Fluxo, Nevasca)
  trim_guard   0.5 s   the forearms knocked together in front of the chest (Protetor, Guarda Perfeita, Braço Direito)
  trim_time    0.75 s  a hand turning the hands of a clock in the air (Olho do Tempo)
  trim_gaze    0.7 s   the left hand over the brow, looking around (Sentinela)
  orbital_cast 0.5 s   the Vara Orbital thrown overhead
  orbital_reel 0.55 s  and yanked back

Played over whatever the player holds (any weapon, a shield, nothing), so only the arms, the held
items and the torso move: the legs and the body stay vanilla, and an ability that moves the player
(the Focinho's charge, the Ascendente's launch) keeps running or falling under it. The previews use
the sword; "blade" keeps a held weapon pointing up and forward instead of back over the shoulder.
The head isn't animated (it would lock the look).
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from design import main  # noqa: E402

SWORD = {"right": "sword"}

HOLD = {  # vanilla "holding an item": the cast starts and ends here
    "right_arm": {"rot": (-18, 0, 0), "pos": (0, 0, 0)},
    "right_item": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "left_arm": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "left_item": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "torso": {"rot": (0, 0, 0)},
}
GATHER = {  # hands drawn in to the chest, elbows out, leaning back a little: gathering the spell
    "right_arm": {"rot": (-62, -28, 0), "pos": (0, 0, 0.6)},
    "blade": 95,
    "left_arm": {"rot": (-62, 28, 0), "pos": (0, 0, 0.6)},
    "left_item": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "torso": {"rot": (-5, 0, 0)},
}
RELEASE = {  # both arms thrust out in front, a little up and apart: the spell goes off
    "right_arm": {"rot": (-104, 8, 0), "pos": (0, 0, -0.8)},
    "blade": 70,
    "left_arm": {"rot": (-104, -8, 0), "pos": (0, 0, -0.8)},
    "left_item": {"rot": (0, 0, 0), "pos": (0, 0, 0)},
    "torso": {"rot": (6, 0, 0)},
}
TRIM_CAST = [
    (0.0, None, HOLD),
    (0.08, "easeOutQuad", GATHER),
    (0.16, "easeOutExpo", RELEASE),
    (0.3, "easeOutSine", {**RELEASE,  # held, sinking a hair
                          "right_arm": {"rot": (-98, 10, 0), "pos": (0, 0, -0.6)},
                          "left_arm": {"rot": (-98, -10, 0), "pos": (0, 0, -0.6)},
                          "blade": 66}),
    (0.5, "easeInOutSine", HOLD),
]



def torso(lean=0, twist=0):
    return {"torso": {"rot": (lean, twist, 0)}}


def both(x, inward=0, out=0, bend=0, blade=80, lean=0, twist=0):
    """The same with both arms: x (-90 = ahead, -180 = up), turned `inward`, lifted `out` to the sides."""
    return {"right_arm": {"rot": (x, -inward, out), "bend": -bend}, "blade": blade,
            "left_arm": {"rot": (x, inward, -out), "bend": -bend}, **torso(lean, twist)}


def arms(right, left, blade=80, lean=0, twist=0):
    """Each arm on its own: (x, y, z, bend)."""
    return {"right_arm": {"rot": right[:3], "bend": -right[3]}, "blade": blade,
            "left_arm": {"rot": left[:3], "bend": -left[3]}, **torso(lean, twist)}


UP = arms((-172, 6, 8, 6), (20, 0, -30, 24), 88, -10, 4)
CALL = [
    (0.0, None, HOLD),
    (0.1, "easeOutQuad", arms((-34, -22, 0, 74), (8, 0, -10, 20), 70, 12, -6)),
    (0.24, "easeOutBack", UP),
    (0.42, "easeOutSine", {**UP, **torso(-13, 4)}),
    (0.6, "easeInOutSine", HOLD),
]
STORM = [
    (0.0, None, HOLD),
    (0.12, "easeOutQuad", both(-24, 14, 0, 56, 60, 14)),
    (0.32, "easeOutBack", both(-162, -8, 24, 14, 86, -13)),
    (0.42, "easeInOutSine", both(-156, -8, 30, 18, 82, -15)),
    (0.54, "easeInOutSine", both(-164, -8, 26, 12, 88, -15)),
    (0.75, "easeInOutSine", HOLD),
]
SLAM = [
    (0.0, None, HOLD),
    (0.14, "easeOutCubic", both(-168, 12, 0, 34, 108, -12)),
    (0.22, "easeInQuad", both(-48, 14, 0, 6, -30, 30)),
    (0.38, "easeOutSine", both(-46, 14, 0, 12, -34, 33)),
    (0.6, "easeInOutSine", HOLD),
]
ROAR = [
    (0.0, None, HOLD),
    (0.14, "easeOutQuad", both(-54, 34, 0, 98, 96, 24)),
    (0.26, "easeOutExpo", both(-26, -46, 40, 26, 36, -17)),
    (0.36, "easeInOutSine", both(-22, -50, 46, 30, 32, -20)),
    (0.46, "easeInOutSine", both(-26, -48, 42, 24, 36, -19)),
    (0.7, "easeInOutSine", HOLD),
]
THRUST = arms((-93, 2, 0, 0), (26, 0, -20, 34), 2, 7, -12)
POINT = [
    (0.0, None, HOLD),
    (0.08, "easeOutQuad", arms((-34, 18, 6, 84), (-44, 12, 0, 30), 46, -3, 16)),
    (0.16, "easeOutExpo", THRUST),
    (0.34, "easeOutSine", {**THRUST, "blade": 4, **torso(6, -10)}),
    (0.5, "easeInOutSine", HOLD),
]
SUMMON = [
    (0.0, None, HOLD),
    (0.14, "easeOutQuad", both(-40, 40, 0, 16, -20, 18)),
    (0.4, "easeOutCubic", both(-126, -24, 22, 30, 72, -9)),
    (0.52, "easeOutSine", both(-130, -26, 26, 26, 76, -11)),
    (0.7, "easeInOutSine", HOLD),
]
CLOAK = both(-96, 42, 0, 92, 96, 14)
VEIL = [
    (0.0, None, HOLD),
    (0.1, "easeOutQuad", both(-64, -36, 24, 24, 50, -6)),
    (0.23, "easeOutCubic", CLOAK),
    (0.38, "easeOutSine", {**CLOAK, **torso(19)}),
    (0.55, "easeInOutSine", HOLD),
]


def bite(x, lean):
    return arms((-20, 0, 4, 8), (x, 30, 0, 100), 60, lean, 4)


FEAST = [
    (0.0, None, HOLD),
    (0.12, "easeOutQuad", arms((-18, 0, 0, 4), (-58, 6, -6, 44), 62, 4)),
    (0.22, "easeOutSine", bite(-94, -4)),
    (0.3, "easeInOutSine", bite(-84, 2)),
    (0.37, "easeInOutSine", bite(-95, -4)),
    (0.44, "easeInOutSine", bite(-85, 2)),
    (0.51, "easeInOutSine", bite(-95, -6)),
    (0.7, "easeInOutSine", HOLD),
]
BACK = both(40, 0, 18, 30, 18, 27)
CHARGE = [
    (0.0, None, HOLD),
    (0.08, "easeOutQuad", both(-56, 10, 0, 60, 70, -4)),
    (0.18, "easeOutCubic", BACK),
    (0.38, "easeOutSine", {**BACK, **torso(30)}),
    (0.5, "easeInOutSine", HOLD),
]
WHIRL = [
    (0.0, None, HOLD),
    (0.12, "easeOutQuad", arms((-84, -58, 0, 22), (-82, -48, 0, 8), 10, 4, 26)),
    (0.3, "easeInOutQuad", arms((-88, 52, 8, 8), (-86, 56, 0, 22), 10, 0, -28)),
    (0.48, "easeInOutQuad", arms((-122, -46, 0, 30), (-120, -40, -10, 14), 40, -6, 20)),
    (0.7, "easeInOutSine", HOLD),
]
LOCK = both(-78, 30, 0, 92, 94, 6)
GUARD = [
    (0.0, None, HOLD),
    (0.09, "easeOutQuad", both(-62, -18, 10, 84, 88, -4)),
    (0.16, "easeInQuad", LOCK),
    (0.21, "easeOutQuad", both(-76, 18, 0, 88, 90, 2)),
    (0.26, "easeInQuad", LOCK),
    (0.38, "easeOutSine", LOCK),
    (0.5, "easeInOutSine", HOLD),
]


def dial(x, y, twist):
    return arms((x, y, 0, 18), (-46, 26, 0, 74), 90, -2, twist)


TIME = [
    (0.0, None, HOLD),
    (0.12, "easeOutQuad", dial(-112, -34, 6)),
    (0.24, "easeInOutSine", dial(-146, -4, 2)),
    (0.36, "easeInOutSine", dial(-112, 30, -6)),
    (0.46, "easeInOutSine", dial(-80, 0, 0)),
    (0.56, "easeInOutSine", dial(-108, -28, 4)),
    (0.75, "easeInOutSine", HOLD),
]


def look(twist):
    return arms((-16, 0, 4, 10), (-124, 36, 0, 96), 60, 5, twist)


GAZE = [
    (0.0, None, HOLD),
    (0.14, "easeOutCubic", look(-12)),
    (0.34, "easeInOutSine", look(4)),
    (0.52, "easeInOutSine", look(14)),
    (0.7, "easeInOutSine", HOLD),
]
OUT = arms((-74, -4, 0, 4), (-30, 10, 0, 40), 22, 11, -4)
ORBITAL_CAST = [
    (0.0, None, HOLD),
    (0.1, "easeOutQuad", arms((-150, 4, 8, 56), (-60, 14, 0, 44), 142, -9, 8)),
    (0.2, "easeInQuad", OUT),
    (0.32, "easeOutSine", {**OUT, "blade": 14}),
    (0.5, "easeInOutSine", HOLD),
]
YANK = arms((-112, 14, 12, 70), (-64, 26, 0, 70), 118, -15, 10)
ORBITAL_REEL = [
    (0.0, None, OUT),
    (0.12, "easeOutBack", YANK),
    (0.3, "easeOutSine", {**YANK, "blade": 122, **torso(-17, 10)}),
    (0.55, "easeInOutSine", HOLD),
]

if __name__ == "__main__":
    main([
        ("trim_cast", TRIM_CAST, 0.5, False, SWORD, None),
        ("trim_call", CALL, 0.6, False, SWORD, None),
        ("trim_storm", STORM, 0.75, False, SWORD, None),
        ("trim_slam", SLAM, 0.6, False, SWORD, None),
        ("trim_roar", ROAR, 0.7, False, SWORD, None),
        ("trim_point", POINT, 0.5, False, SWORD, None),
        ("trim_summon", SUMMON, 0.7, False, SWORD, None),
        ("trim_veil", VEIL, 0.55, False, SWORD, None),
        ("trim_feast", FEAST, 0.7, False, SWORD, None),
        ("trim_charge", CHARGE, 0.5, False, SWORD, None),
        ("trim_whirl", WHIRL, 0.7, False, SWORD, None),
        ("trim_guard", GUARD, 0.5, False, SWORD, None),
        ("trim_time", TIME, 0.75, False, SWORD, None),
        ("trim_gaze", GAZE, 0.7, False, SWORD, None),
        ("orbital_cast", ORBITAL_CAST, 0.5, False, SWORD, None),
        ("orbital_reel", ORBITAL_REEL, 0.55, False, SWORD, None),
    ])
