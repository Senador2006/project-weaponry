"""Builds animation JSONs from key poses, on top of rig.py.

A key pose is a rig pose (bone -> {"rot", "pos"}) plus optional helpers:

  "blade": pitch            right-hand item pitch in degrees (+ = tip up); computes right_item
                            rotation and the position that keeps the grip in the fist
  "left_blade": pitch       same for the left hand
  "aim": {"hand": (fwd, up, right), "pitch": p, "yaw": y}
                            solves right_arm rotation + right_item so the right fist is at "hand"
                            (readable pixels, from the neck) and the item points along pitch/yaw
                            (yaw + = to the player's right)
  "grab": t                 solves left_arm so the left fist holds the right-hand item's shaft at
                            fraction t (0 = butt, 1 = tip)
  "left_aim": {...}         like "aim" for the left hand
  "hands": {"right": (fwd, up, right), "left": (...)}
                            puts an empty (or free) hand there, elbow included

Helpers are resolved in that order; explicit bones in the pose are kept for everything else.
Rotations of right_item/left_item only use X (PAL applies item Y/Z incorrectly).

Elbows, knees and waist: natural.py folds them for every pose (and has the "spine", "feet" and
"elbow" helpers to pose them by hand). Animations edited in Blockbench are never overwritten: see
blockbench.py and blockbench/edited.txt.
"""
import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import blockbench  # noqa: E402
import natural  # noqa: E402
from rig import (ITEM_POS_BEFORE_BEND, RX, bend_of, grip_fix, hand_point, item_dir, item_points, mirror_pose, readable,  # noqa: E402
                 render, report, sample_anim)

BONES = ["right_arm", "right_item", "left_arm", "left_item", "torso", "head", "body", "right_leg", "left_leg"]
CHANNELS = {"rot": "rotation", "pos": "position", "bend": "bend"}
DEFAULT_ITEMS = {"right": "sword"}

_BASE_PITCH = {}


def base_pitch(kind):
    """Item pitch when arm + item X rotation sum to zero."""
    if kind not in _BASE_PITCH:
        v = item_dir({"_items": {"right": kind}})
        pitch = math.degrees(math.asin(v[1]))
        # A reversed-grip item (the dagger) points backward at rest: measure the angle around the
        # whole circle so "blade" keeps meaning 0 = forward. Forward-pointing items are unchanged.
        _BASE_PITCH[kind] = pitch if v[0] >= 0 else 180.0 - pitch
    return _BASE_PITCH[kind]


def item_x_for(kind, arm_x, pitch):
    return base_pitch(kind) - pitch - arm_x


def _set_item(pose, side, kind, ix):
    fx = grip_fix((ix, 0, 0), kind)
    if side == "left":
        fx = (-fx[0], fx[1], fx[2])
    bend = bend_of(pose, side + "_arm")
    if ITEM_POS_BEFORE_BEND and bend:  # the grip offset is measured along the forearm
        x, y, z, _ = RX(math.radians(bend)) @ np.array([fx[0], -fx[1], fx[2], 1.0])
        fx = (round(float(x), 2), round(float(-y), 2), round(float(z), 2))
    pose[side + "_item"] = {"rot": (round(ix, 1), 0, 0), "pos": fx}


def least_squares(residuals, x0, iters=60):
    """Small Levenberg-Marquardt: minimises sum(residuals(x) ** 2) from x0 (degrees)."""
    x = np.array(x0, float)
    r = residuals(x)
    val, damping = float(r @ r), 1e-3
    for _ in range(iters):
        J = np.empty((len(r), len(x)))
        for i in range(len(x)):
            h = np.zeros(len(x))
            h[i] = 0.05
            J[:, i] = (residuals(x + h) - r) / 0.05
        A, g = J.T @ J, J.T @ r
        for _ in range(12):
            step = np.linalg.solve(A + damping * (np.diag(np.diag(A)) + 1e-9 * np.eye(len(x))), -g)
            step *= min(1.0, 40.0 / (np.abs(step).max() + 1e-9))
            r2 = residuals(x + step)
            v2 = float(r2 @ r2)
            if v2 < val:
                break
            damping *= 4
        else:
            return x, val
        done = val - v2 < 1e-9
        x, r, val, damping = x + step, r2, v2, max(damping / 5, 1e-9)
        if done:
            break
    return x, val


def _dir_vec(pitch, yaw):
    p, y = math.radians(pitch), math.radians(yaw)
    return np.array([math.cos(p) * math.cos(y), math.sin(p), math.cos(p) * math.sin(y)])


def _before(pose, arm, item=None):
    """The same unknowns in the previous key pose, or None."""
    prev = pose.get("_prev") or {}
    if arm not in prev or "rot" not in prev[arm]:
        return None
    x = [*prev[arm]["rot"]]
    if item:
        x.append(prev.get(item, {}).get("rot", (0, 0, 0))[0])
    return np.array([*x, prev[arm].get("bend", 0.0)], float)


_REST = np.array([-40.0, 0.0, 0.0])


def _best(errors, x0, jitters, before):
    """The best solution from several starts; among equally good ones the closest to the previous
    key pose, so the limb doesn't whirl around between two keys."""
    starts = [np.array(x0, float) + j for j in jitters]
    if before is not None:
        starts.insert(0, before)
    best, score = None, 1e18
    for start in starts:
        x, v = least_squares(errors, start)
        if before is not None:
            for i in range(len(x) - 1):  # same angle, fewest turns
                x[i] -= 360.0 * round((x[i] - before[i]) / 360.0)
            v += 2e-4 * float(np.sum((x - before) ** 2))
        else:  # first key: of the equivalent angles, the ones nearest to a hanging arm
            x[:3] -= 360.0 * np.round((x[:3] - _REST) / 360.0)
            if len(x) == 5:
                x[3] -= 360.0 * round(x[3] / 360.0)
            v += 4e-5 * float(np.sum((x[:3] - _REST) ** 2))
        if v < score:
            best, score = x, v
    return best


def _solve_aim(pose, side, spec):
    kind = pose["_items"][side]
    want_hand = np.array(spec["hand"], float) if "hand" in spec else None
    want_dir = _dir_vec(spec.get("pitch", 0.0), spec.get("yaw", 0.0))
    arm = side + "_arm"
    start = pose.get(arm, {}).get("rot", (-60, 0, 0))
    fixed = pose.get("_elbow", {}).get(side)

    def build(x):
        p = {k: dict(v) if isinstance(v, dict) else v for k, v in pose.items()}
        p[arm] = dict(p.get(arm, {}))
        p[arm]["rot"] = (x[0], x[1], x[2])
        p[arm]["bend"] = -fixed if fixed is not None else _elbow_range(x[4])
        _set_item(p, side, kind, x[3])
        return p

    def errors(x):
        p = build(x)
        hand = readable(hand_point(p, side)) - want_hand if want_hand is not None else np.zeros(3)
        return np.concatenate([hand, 20.0 * (item_dir(p, side) - want_dir),
                               [0.02 * x[2], 0.014 * (x[4] + 20)]])  # little arm roll, a relaxed elbow

    x0 = [start[0], start[1], start[2], item_x_for(kind, start[0], spec.get("pitch", 0.0)), -25]
    before = _before(pose, arm, side + "_item")
    best = _best(errors, x0, ([0, 0, 0, 0, 0], [30, 20, 10, 30, -20], [-30, -20, -10, -30, -40]), before)
    p = build(best)
    pose[arm] = p[arm]
    pose[side + "_item"] = p[side + "_item"]
    pose[arm]["rot"] = tuple(round(float(v), 1) for v in pose[arm]["rot"])
    pose[arm]["bend"] = round(float(pose[arm]["bend"]), 1)
    return float(np.linalg.norm(errors(best)[:6]))


def _solve_hand(pose, side, at):
    """Puts a hand at `at` (readable pixels), whatever it holds."""
    arm = side + "_arm"
    want = np.array([-at[2], -at[1], -at[0]], float)
    out = -1 if side == "right" else 1

    def build(x):
        p = dict(pose)
        p[arm] = {**pose.get(arm, {}), "rot": (x[0], x[1], x[2]), "bend": _elbow_range(x[3])}
        return p

    def errors(x):
        # a little preference for elbows slightly out and folded like a relaxed arm
        return np.concatenate([hand_point(build(x), side) - want, [0.03 * (x[2] + 8 * out), 0.012 * (x[3] + 30)]])

    before = _before(pose, arm)
    best = _best(errors, [-60, 0, 0, -30], ([0, 0, 0, 0], [40, 20 * out, 0, -30], [-50, -20 * out, 0, -20]), before)
    pose[arm] = build(best)[arm]
    pose[arm]["rot"] = tuple(round(float(v), 1) for v in best[:3])
    pose[arm]["bend"] = round(_elbow_range(float(best[3])), 1)
    miss = want - hand_point(pose, side)
    return float(np.linalg.norm(miss)), miss


def _hand(pose, side, at):
    err, miss = _solve_hand(pose, side, at)
    if _reach(pose, side + "_arm", miss):
        err, _ = _solve_hand(pose, side, at)
    return err


def _reach(pose, arm, miss, limit=2.0):
    """Lets the shoulder give a little (pixels, model space) when the hand can't get there."""
    n = float(np.linalg.norm(miss))
    if n < 0.3:
        return False
    miss = miss * min(1.0, limit / n)
    p = pose[arm].get("pos", (0, 0, 0))
    pose[arm]["pos"] = (round(float(p[0] + miss[0]), 2), round(float(p[1] - miss[1]), 2), round(float(p[2] + miss[2]), 2))
    return True


def _aim(pose, side, spec):
    err = _solve_aim(pose, side, spec)
    if "hand" in spec:
        h = np.array(spec["hand"], float)
        want = np.array([-h[2], -h[1], -h[0]])  # readable -> model space
        if _reach(pose, side + "_arm", want - hand_point(pose, side)):
            err = _solve_aim(pose, side, spec)
    return err


def _grab(pose, t):
    err, miss = _solve_grab(pose, t)
    if _reach(pose, "left_arm", miss):
        err, _ = _solve_grab(pose, t)
    return err


def _elbow_range(x):
    return max(-125.0, min(0.0, x))  # an elbow only folds one way


def _solve_grab(pose, t):
    """t: shaft fraction, or (lo, hi) to let the hand slide to the nearest reachable spot."""
    pts = item_points(pose, "right")
    g, a, b = pts
    lo, hi = (t, t) if isinstance(t, (int, float)) else t
    start = pose.get("left_arm", {}).get("rot", (-70, 20, 0))

    def build(x):
        p = dict(pose)
        p["left_arm"] = dict(pose.get("left_arm", {}))
        p["left_arm"]["rot"] = (x[0], x[1], x[2])
        p["left_arm"]["bend"] = _elbow_range(x[3])
        return p

    def errors(x):
        h = hand_point(build(x), "left")
        ab = b - a
        s = float(np.clip(np.dot(h - a, ab) / np.dot(ab, ab), lo, hi))
        return np.concatenate([h - (a + ab * s), [0.02 * x[2], 0.014 * (x[3] + 20)]])

    best = _best(errors, [*start, -25], ([0, 0, 0, 0], [40, -30, 0, -30], [-40, 30, 0, -10]),
                 _before(pose, "left_arm"))
    pose["left_arm"] = dict(pose.get("left_arm", {}))
    pose["left_arm"]["rot"] = tuple(round(float(v), 1) for v in best[:3])
    pose["left_arm"]["bend"] = round(_elbow_range(float(best[3])), 1)
    miss = -errors(best)[:3]
    return float(np.linalg.norm(miss)), miss


HELPERS = ("blade", "left_blade", "aim", "grab", "left_aim", "hands", "_items") + natural.HELPERS


def resolve(pose, items=None, verbose=False, prev=None):
    """Key pose -> rig pose (all helpers solved, limbs folded). prev: the resolved key pose before
    this one, to keep the arms on the same path."""
    if pose.get("_resolved"):
        return {k: (dict(v) if isinstance(v, dict) else v) for k, v in pose.items() if k != "_resolved"}
    out = {k: dict(v) for k, v in pose.items() if k not in HELPERS}
    out["_items"] = dict(pose.get("_items", items if items is not None else DEFAULT_ITEMS))
    neutral = natural.is_neutral(pose)
    elbow = pose.get("elbow", {})
    straight = {k: dict(v) for k, v in out.items()}
    # Arms placed by a solver still need their shoulders attached first.
    for key, arm in (("aim", "right_arm"), ("left_aim", "left_arm"), ("grab", "left_arm")):
        if key in pose:
            out.setdefault(arm, {})
    hands = pose.get("hands", {})
    for side in hands:
        out.setdefault(side + "_arm", {})
    if "spine" in pose:
        natural.spine(out, pose["spine"])
        natural.attach_shoulders(out, exact=True)
    elif "torso" in out and not neutral:
        natural.curl_torso(out)
        natural.attach_shoulders(out, exact=False)

    # Arms given by rotation: fold the elbow, then the weapon's pitch counts from the forearm.
    solved = {"right": "aim" in pose or "right" in hands,
              "left": "left_aim" in pose or "grab" in pose or "left" in hands}
    for side, blade in (("right", "blade"), ("left", "left_blade")):
        arm = side + "_arm"
        if solved[side] or "rot" not in out.get(arm, {}):
            continue
        turned = 0.0
        if "bend" in out[arm]:
            turned = out[arm]["bend"]
        elif not neutral:
            turned = natural.flex_arm(out, side, elbow.get(side, natural.elbow_for(out[arm]["rot"])))
        if blade in pose:
            kind = out["_items"][side]
            forearm = pose[arm]["rot"][0] + turned if "bend" not in pose[arm] else pose[arm]["rot"][0] + pose[arm]["bend"]
            _set_item(out, side, kind, item_x_for(kind, forearm, pose[blade]))
    out["_elbow"] = elbow
    out["_prev"] = prev
    if "aim" in pose:
        err = _aim(out, "right", pose["aim"])
        if verbose and err > 1.0:
            print(f"   ! aim error {err:.1f}")
    if "left_aim" in pose:
        err = _aim(out, "left", pose["left_aim"])
        if verbose and err > 1.0:
            print(f"   ! left aim error {err:.1f}")
    if "grab" in pose:
        err = _grab(out, pose["grab"])
        if verbose and err > 1.0:
            print(f"   ! grab error {err:.1f} px")
    for side, at in hands.items():
        err = _hand(out, side, at)
        if verbose and err > 1.0:
            print(f"   ! {side} hand error {err:.1f} px")
    del out["_elbow"], out["_prev"]
    if "feet" in pose:
        natural.place_feet(out, pose["feet"])
    elif not neutral:
        natural.bend_legs(out, straight)
    return out


def mirrored(keys, items=None):
    """The left-handed version of a list of keys."""
    out, last = [], None
    for t, e, p in keys:
        last = resolve(p, items, prev=last)
        out.append((t, e, {**mirror_pose(last), "_resolved": True}))
    return out


def _halfway(easing):
    """(fraction of the segment where it is halfway, easing of each half)."""
    kind = {"Sine": 1.6, "Quad": 2, "Cubic": 3, "Quart": 4, "Quint": 5, "Expo": 7, "Back": 3}
    e = easing or "linear"
    power = next((v for k, v in kind.items() if e.endswith(k)), 1)
    if e.startswith("easeInOut"):
        tail = e[len("easeInOut"):]
        return 0.5, "easeIn" + tail, "easeOut" + tail
    if e.startswith("easeOut"):
        return 1 - 0.5 ** (1 / power), "linear", e
    if e.startswith("easeIn"):
        return 0.5 ** (1 / power), e, "linear"
    return 0.5, "linear", "linear"


def _keep_feet_up(resolved):
    """Adds a key for the legs halfway through a step that would drag them through the ground."""
    out = [resolved[0]]
    for (t0, _, a), (t1, e, b) in zip(resolved, resolved[1:]):
        legs = [leg for leg in natural.LEGS if "rot" in a.get(leg, {}) and "rot" in b.get(leg, {})]
        if len(legs) == 2 and t1 - t0 > 0.045:
            mid = {}
            for bone in BONES:
                if bone in a and bone in b:
                    mid[bone] = {ch: (tuple((x + y) / 2 for x, y in zip(a[bone][ch], b[bone][ch])) if ch != "bend"
                                      else (a[bone][ch] + b[bone][ch]) / 2) for ch in a[bone] if ch in b[bone]}
            fixed = natural.lift_feet(mid)
            if fixed:
                k, first, second = _halfway(e)
                out.append((round(t0 + (t1 - t0) * k, 3), first, fixed))
                b = {**b, "_easing": {leg: second for leg in fixed}}
        out.append((t1, e, b))
    return out


def build(name, keys, length, loop, items=None):
    """keys: list of (time, easing, key pose)."""
    bones = {}
    resolved, last = [], None
    for t, e, p in sorted(keys, key=lambda k: k[0]):
        r = resolve(p, items, prev=last)
        resolved.append((t, e, r))
        last = {**(last or {}), **r}
    # A bone that bends or moves in one key has to say so in all of its keys, or the keys that
    # leave it out (the resting pose) would be skipped by the interpolation.
    for bone in BONES:
        used = [p[bone] for _, _, p in resolved if bone in p]
        for channel, rest in (("bend", 0.0), ("pos", (0, 0, 0))):
            if any(channel in b for b in used):
                for b in used:
                    b.setdefault(channel, rest)
    resolved = _keep_feet_up(resolved)
    for bone in BONES:
        for channel in ("rot", "pos", "bend"):
            frames = {}
            for t, e, p in resolved:
                if bone in p and channel in p[bone]:
                    value = (p[bone]["bend"], 0, 0) if channel == "bend" else p[bone][channel]
                    v = [round(float(x), 2) + 0.0 for x in value]
                    kf = {"vector": v}
                    if frames:
                        kf["easing"] = p.get("_easing", {}).get(bone, e)
                    frames["0.0" if t == 0 else f"{t:g}"] = kf
            if frames:
                bones.setdefault(bone, {})[CHANNELS[channel]] = frames
    return {"format_version": "1.8.0",
            "animations": {name: {"loop": loop, "animation_length": length, "bones": bones}}}


def write(folder, name, data):
    if name in blockbench.edited_names():
        print(f"{name}: kept, it was edited in Blockbench (blockbench/edited.txt)")
        return
    with open(os.path.join(folder, name + ".json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def preview(name, keys, items=None, props=None):
    """Prints the report and renders preview_<name>.png for the key poses that have an arm pose."""
    print("==", name)
    poses, last = [], None
    for t, _, p in keys:
        if not any(k in p for k in ("aim", "right_arm", "left_arm", "left_aim", "hands")):
            continue  # partial key (e.g. only a body bob)
        r = last = resolve(p, items, verbose=True, prev=last)
        report(f"t={t:g}", r)
        poses.append(r)
    here = os.path.dirname(os.path.abspath(__file__))
    render(poses, os.path.join(here, "previews", f"{name}.png"), scale=3, props=props)
    return poses


def main(animations):
    """animations: list of (name, keys, length, loop, items, props). argv[1] = output folder."""
    out = sys.argv[1] if len(sys.argv) > 1 and sys.argv[1] != "-" else None
    only = set(sys.argv[2:])
    os.makedirs(os.path.join(os.path.dirname(os.path.abspath(__file__)), "previews"), exist_ok=True)
    for entry in animations:
        name, keys, length, loop, items, props = entry[:6]
        if only and name not in only:
            continue
        data = build(name, keys, length, loop, items)
        if len(entry) > 6:  # sample the built animation at these times instead of the keys
            print("==", name)
            anim = next(iter(data["animations"].values()))
            poses = []
            for t, p in sample_anim(anim, items, entry[6]):
                report(f"t={t:g}", p)
                poses.append(p)
            render(poses, os.path.join(os.path.dirname(os.path.abspath(__file__)), "previews", f"{name}.png"),
                   scale=2, props=props, views=entry[7] if len(entry) > 7 else ("side", "front"))
        else:
            preview(name, keys, items, props)
        if out:
            write(out, name, data)


__all__ = ["main", "resolve", "mirror_pose"]
