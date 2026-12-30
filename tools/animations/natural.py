"""Turns straight-limbed key poses into articulated ones (elbows, knees and waist).

Most key poses in these scripts say where the hands, the feet and the chest are; how the limbs fold
to get there is worked out here, the same way for every animation:

  * waist   a torso lean becomes part lean, part bend (the chest curls more than the hips), with the
            neck kept where the pose put it;
  * shoulders follow the chest when it turns or curls, so the arms stay attached;
  * legs    feet that touch the ground stay planted and the knees fold to reach them; the body sinks
            as much as the stance needs. Legs in the air fold like a jump or a sprint;
  * arms    a little elbow, more when the arm is drawn back or raised over the shoulder, without
            moving the weapon.

The neutral pose (vanilla "holding an item", nothing turned) is left alone: animations end on it.

A pose can take over any of it: a "bend" on a bone, or the helpers

  "spine": {"lean": x, "twist": y, "tilt": z, "curl": b}
            a torso hinged at the HIPS (the chest, shoulders and head travel with it);
            lean + = forward, twist + = to the player's right, curl = extra waist bend
  "feet":  {"right": (forward, right, yaw, lift), "left": (...)}
            where each foot stands, in pixels from under the body's origin (yaw + = outward and
            lift are optional)
  "elbow": {"right": degrees, "left": degrees}
            how folded each elbow is (0 = straight)
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from rig import (PARTS, RX, RY, RZ, T, apply, bend_matrix, d, foot_height, zyx)  # noqa: E402

LEGS = ("right_leg", "left_leg")
ARMS = ("right_arm", "left_arm")
HELPERS = ("spine", "feet", "elbow")

FOOT_ON_GROUND = 1.6  # px: a foot lower than this in the straight pose is a planted foot
WIDEST = 9.5  # px between hip and foot along the ground at most
REACH = 11.75  # longest hip-to-sole distance used: 12 is a locked knee


def _zero(v):
    return all(abs(x) < 0.01 for x in v)


def is_neutral(pose):
    """The vanilla holding pose: legs and torso at rest and the arms hanging."""
    if any(h in pose for h in HELPERS):
        return False
    for bone in ("torso", "body") + LEGS:
        b = pose.get(bone, {})
        if not _zero(b.get("rot", (0, 0, 0))) or not _zero(b.get("pos", (0, 0, 0))):
            return False
    for arm in ARMS:
        x, y, z = pose.get(arm, {}).get("rot", (0, 0, 0))
        if not (-19 <= x <= 0.01 and abs(y) < 0.01 and abs(z) < 0.01):
            return False
    return not any(h in pose for h in ("aim", "grab", "left_aim", "hands"))


def _local(pose, name):
    """Part matrix without the body bone."""
    piv = PARTS[name][0]
    b = pose.get(name, {})
    p, r = b.get("pos", (0, 0, 0)), b.get("rot", (0, 0, 0))
    return T(piv[0] + p[0], piv[1] - p[1], piv[2] + p[2]) @ zyx(r)


def _chest(pose):
    return _local(pose, "torso") @ bend_matrix("torso", pose.get("torso", {}).get("bend", 0.0))


def _as_pos(v):
    return (round(float(v[0]), 2) + 0.0, round(float(-v[1]), 2) + 0.0, round(float(v[2]), 2) + 0.0)


# ------------------------------------------------------------------ torso

def curl_torso(pose):
    torso = pose["torso"]
    x, y, z = torso.get("rot", (0, 0, 0))
    if "bend" in torso or "pos" in torso:
        return
    low = 0.35 * x if x > 0 else 0.5 * x
    bend = max(-30.0, min(42.0, 0.85 * x if x > 0 else 0.6 * x))
    rot = (round(low, 1), y, z)
    neck = zyx(rot) @ bend_matrix("torso", bend) @ np.array([0, 0, 0, 1.0])
    pose["torso"] = {**torso, "rot": rot, "bend": round(bend, 1), "pos": _as_pos(-neck[:3])}


def spine(pose, spec):
    """Torso hinged at the hips: everything above goes along."""
    rot = (spec.get("lean", 0.0), spec.get("twist", 0.0), spec.get("tilt", 0.0))
    bend = spec.get("curl", 0.0)
    R = zyx(rot)
    hip = np.array([0, 12, 0, 1.0])
    offset = hip - R @ hip
    pose["torso"] = {"rot": rot, "bend": bend, "pos": _as_pos(offset[:3])}
    neck = apply(_chest(pose), (0, 0, 0))
    head = dict(pose.get("head", {}))
    head["pos"] = _as_pos(neck)
    pose["head"] = head


def attach_shoulders(pose, exact):
    chest = _chest(pose)
    for arm in ARMS:
        if arm not in pose:
            continue
        piv = np.array(PARTS[arm][0], float)
        f = _as_pos(apply(chest, piv) - piv)
        m = pose[arm].get("pos", (0, 0, 0))
        if exact:
            pos = tuple(a + b for a, b in zip(f, m))
        else:
            # The straight poses already moved the shoulders a little by hand: don't count it twice.
            z = max(f[2], m[2], key=abs) if f[2] * m[2] > 0 else m[2] + 0.5 * f[2]
            pos = (0.7 * f[0] + m[0], 0.7 * f[1] + m[1], z)
        pose[arm] = {**pose[arm], "pos": tuple(round(v, 2) + 0.0 for v in pos)}


# ------------------------------------------------------------------ arms

_FLEX = [(-185, 48), (-150, 44), (-120, 30), (-98, 12), (-80, 8), (-55, 20), (-30, 26), (0, 18), (12, 34), (30, 52), (60, 40)]


def elbow_for(rot):
    """A natural elbow for an arm at this rotation: nearly straight when reaching out in front,
    folded when drawn back or raised over the shoulder."""
    x = rot[0]
    out = min(abs(rot[2]), 90) / 90.0  # arms spread to the side are looser
    for (x0, f0), (x1, f1) in zip(_FLEX, _FLEX[1:]):
        if x <= x1:
            k = max(0.0, (x - x0) / (x1 - x0))
            return f0 + (f1 - f0) * k + 14 * out
    return _FLEX[-1][1]


def flex_offset(bend):
    """How much to turn the upper arm so the fist stays on the same line from the shoulder."""
    b = d(bend)
    return -math.degrees(math.atan2(5 * math.sin(b), 4 + 5 * math.cos(b)))


def flex_arm(pose, side, degrees):
    """Folds a straight arm; returns how much the forearm turned (for the held item)."""
    arm = side + "_arm"
    bend = -float(degrees)
    x, y, z = pose[arm].get("rot", (0, 0, 0))
    off = flex_offset(bend)
    pose[arm] = {**pose[arm], "rot": (round(x + off, 1), y, z), "bend": round(bend, 1)}
    return off + bend


# ------------------------------------------------------------------ legs

def leg_ik(hip, sole, yaw):
    """(rot, bend) of a leg whose hip is at `hip` and whose sole centre reaches `sole`."""
    v = np.array(sole, float) - np.array(hip, float)
    dist = min(float(np.linalg.norm(v)), 11.99)
    bend = math.acos(max(-1.0, min(1.0, dist * dist / 72.0 - 1.0)))
    want = v / np.linalg.norm(v)
    local = np.array([0, math.cos(bend / 2), math.sin(bend / 2), 1.0])
    # RZ(c) RY(yaw) RX(a) * local = want: refine a and c numerically (exact when yaw = 0)
    a = math.asin(max(-1.0, min(1.0, want[2]))) - bend / 2
    c = math.atan2(-want[0], want[1])

    def at(a, c):
        return (RZ(c) @ RY(d(yaw)) @ RX(a) @ local)[:3]

    for _ in range(12):
        e = want - at(a, c)
        h = 1e-4
        J = np.stack([(at(a + h, c) - at(a, c)) / h, (at(a, c + h) - at(a, c)) / h], axis=1)
        step, *_ = np.linalg.lstsq(J, e, rcond=None)
        a, c = a + step[0], c + step[1]
    return (round(math.degrees(a), 1), round(yaw, 1), round(math.degrees(c), 1)), round(math.degrees(bend), 1)


def _hip(pose, leg):
    """Where the leg hangs from: the bottom of the torso."""
    return apply(_local(pose, "torso"), (PARTS[leg][0][0], 12, 0))


def _body_y(pose):
    return pose.get("body", {}).get("pos", (0, 0, 0))[1]


def plant(pose, soles, yaws, lifts=None, sink=True):
    """Puts the soles at `soles` (x, z in the body's space; y from the ground + lift), sinking the
    body when the legs wouldn't reach."""
    lifts = lifts or {}
    for leg, (sx, sz) in list(soles.items()):  # never a stance wider than a deep lunge
        hx, _, hz = _hip(pose, leg)
        far = math.hypot(sx - hx, sz - hz)
        if far > WIDEST:
            soles[leg] = (hx + (sx - hx) * WIDEST / far, hz + (sz - hz) * WIDEST / far)
    if sink and "body" in pose:
        px, py, pz = pose["body"].get("pos", (0, 0, 0))
        for leg, (sx, sz) in soles.items():
            hx, hy, hz = _hip(pose, leg)
            drop = math.sqrt(REACH ** 2 - (sx - hx) ** 2 - (sz - hz) ** 2)  # hip height the leg allows
            py = min(py, drop + hy + lifts.get(leg, 0.0) - 24)
        pose["body"] = {**pose["body"], "pos": (px, round(py, 2), pz)}
    for leg, (sx, sz) in soles.items():
        hip = _hip(pose, leg)
        floor = 24 + _body_y(pose) - lifts.get(leg, 0.0)
        up = 0.0
        piv = PARTS[leg][0]
        for _ in range(6):  # raise the sole until its lowest corner is on the ground
            rot, bend = leg_ik(hip, (sx, floor - up, sz), yaws.get(leg, 0.0))
            pose[leg] = {"rot": rot, "bend": bend, "pos": _as_pos(hip - np.array(piv, float))}
            low = foot_height(pose, leg) - lifts.get(leg, 0.0)
            if low > -0.25:
                break
            up += -low - 0.1


def lift_feet(pose):
    """A pose halfway between two keys: the legs that went into the ground, folded back onto it."""
    if _tilted(pose) or not all("rot" in pose.get(leg, {}) for leg in LEGS):
        return {}
    out = {}
    for leg in LEGS:
        if foot_height(pose, leg) > -1.0:
            continue
        M = _local(pose, leg) @ bend_matrix(leg, pose[leg].get("bend", 0.0))
        sole = apply(M, (0, 12, 0))
        hip = apply(_local(pose, leg), (0, 0, 0))
        up = 0.0
        yaw = pose[leg]["rot"][1]
        for _ in range(8):
            rot, bend = leg_ik(hip, (sole[0], 24 + _body_y(pose) - 0.3 - up, sole[2]), yaw)
            trial = {**pose, leg: {**pose[leg], "rot": rot, "bend": bend}}
            low = foot_height(trial, leg)
            if low > -0.2:
                break
            up += -low
        out[leg] = trial[leg]
    return out


def _tilted(pose):
    r = pose.get("body", {}).get("rot", (0, 0, 0))
    return any(abs((v + 180) % 360 - 180) > 3 for v in (r[0], r[2]))


def bend_legs(pose, straight):
    """Knees for a pose whose legs were given straight. `straight`: the pose before the torso moved."""
    if not all(leg in pose and "rot" in pose[leg] for leg in LEGS) or "torso" not in pose:
        return
    if any("bend" in pose[leg] for leg in LEGS):
        return
    heights = {leg: foot_height(straight, leg) for leg in LEGS}
    planted = [leg for leg in LEGS if heights[leg] < FOOT_ON_GROUND and not _tilted(pose)]
    soles, yaws = {}, {}
    for leg in LEGS:
        rot = pose[leg]["rot"]
        if leg in planted:
            sole = apply(_local(straight, leg), (0, 12, 0))
            piv = PARTS[leg][0]
            soles[leg] = (piv[0] + (sole[0] - piv[0]) * 1.1, sole[2] * 1.12)
            out = -1 if leg == "right_leg" else 1
            wide = min(1.0, abs(rot[0]) / 35.0)
            # the back foot turns out in a wide stance, the front one points ahead
            yaws[leg] = rot[1] + (-out) * (26 if rot[0] > 0 else 7) * wide
        else:
            x = rot[0]
            bend = min(100.0, 14 + 1.0 * abs(x)) if x < 0 else 26 + 0.75 * x
            hip = _hip(pose, leg) - np.array(PARTS[leg][0], float)
            pose[leg] = {"rot": (round(x - bend * (0.4 if x < 0 else 0.3), 1), rot[1], rot[2]),
                         "bend": round(bend, 1), "pos": _as_pos(hip)}
    if soles:
        plant(pose, soles, yaws)


def place_feet(pose, feet):
    soles, yaws, lifts = {}, {}, {}
    for side, spec in feet.items():
        fwd, right = spec[0], spec[1]
        yaw = spec[2] if len(spec) > 2 else 0.0
        leg = side + "_leg"
        bx, _, bz = pose.get("body", {}).get("pos", (0, 0, 0))
        soles[leg] = (-right - bx, -fwd - bz)  # the feet stay where they are when the body shifts
        yaws[leg] = yaw if side == "right" else -yaw
        lifts[leg] = spec[3] if len(spec) > 3 else 0.0
    pose.setdefault("body", {"pos": (0, 0, 0)})
    plant(pose, soles, yaws, lifts)


__all__ = ["is_neutral", "curl_torso", "spine", "attach_shoulders", "elbow_for", "flex_arm", "bend_legs",
           "place_feet", "HELPERS", "RZ"]
