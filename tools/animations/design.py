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

Helpers are resolved in that order; explicit bones in the pose are kept for everything else.
Rotations of right_item/left_item only use X (PAC applies item Y/Z incorrectly).
"""
import json
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from rig import (grip_fix, hand_point, item_dir, item_points, mirror_pose, readable,  # noqa: E402
                 render, report, sample_anim)

BONES = ["right_arm", "right_item", "left_arm", "left_item", "torso", "head", "body", "right_leg", "left_leg"]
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
    pose[side + "_item"] = {"rot": (round(ix, 1), 0, 0), "pos": fx}


def nelder_mead(f, x0, step=10.0, iters=600, tol=1e-6):
    n = len(x0)
    pts = [np.array(x0, float)]
    for i in range(n):
        p = np.array(x0, float)
        p[i] += step
        pts.append(p)
    vals = [f(p) for p in pts]
    for _ in range(iters):
        order = np.argsort(vals)
        pts = [pts[i] for i in order]
        vals = [vals[i] for i in order]
        if abs(vals[-1] - vals[0]) < tol:
            break
        c = np.mean(pts[:-1], axis=0)
        r = c + (c - pts[-1])
        fr = f(r)
        if fr < vals[0]:
            e = c + 2 * (c - pts[-1])
            fe = f(e)
            pts[-1], vals[-1] = (e, fe) if fe < fr else (r, fr)
        elif fr < vals[-2]:
            pts[-1], vals[-1] = r, fr
        else:
            k = c + 0.5 * (pts[-1] - c)
            fk = f(k)
            if fk < vals[-1]:
                pts[-1], vals[-1] = k, fk
            else:
                for i in range(1, len(pts)):
                    pts[i] = pts[0] + 0.5 * (pts[i] - pts[0])
                    vals[i] = f(pts[i])
    i = int(np.argmin(vals))
    return pts[i], vals[i]


def _dir_vec(pitch, yaw):
    p, y = math.radians(pitch), math.radians(yaw)
    return np.array([math.cos(p) * math.cos(y), math.sin(p), math.cos(p) * math.sin(y)])


def _solve_aim(pose, side, spec):
    kind = pose["_items"][side]
    want_hand = np.array(spec["hand"], float) if "hand" in spec else None
    want_dir = _dir_vec(spec.get("pitch", 0.0), spec.get("yaw", 0.0))
    arm = side + "_arm"
    start = pose.get(arm, {}).get("rot", (-60, 0, 0))

    def build(x):
        p = {k: dict(v) if isinstance(v, dict) else v for k, v in pose.items()}
        p[arm] = dict(p.get(arm, {}))
        p[arm]["rot"] = (x[0], x[1], x[2])
        _set_item(p, side, kind, x[3])
        return p

    def cost(x):
        p = build(x)
        err = 0.0
        if want_hand is not None:
            err += np.sum((readable(hand_point(p, side)) - want_hand) ** 2)
        v = item_dir(p, side)
        err += 400.0 * np.sum((v - want_dir) ** 2)
        err += 0.0004 * (x[2] ** 2)  # prefer little arm roll
        return err

    x0 = [start[0], start[1], start[2], item_x_for(kind, start[0], spec.get("pitch", 0.0))]
    best, val = None, 1e18
    for jitter in ([0, 0, 0, 0], [30, 20, 10, 30], [-30, -20, -10, -30]):
        x, v = nelder_mead(cost, np.array(x0) + jitter, step=15.0, iters=2000, tol=1e-9)
        if v < val:
            best, val = x, v
    p = build(best)
    pose[arm] = p[arm]
    pose[side + "_item"] = p[side + "_item"]
    pose[arm]["rot"] = tuple(round(float(v), 1) for v in pose[arm]["rot"])
    return math.sqrt(max(val, 0))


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
        return p

    def cost(x):
        h = hand_point(build(x), "left")
        ab = b - a
        s = float(np.clip(np.dot(h - a, ab) / np.dot(ab, ab), lo, hi))
        return np.sum((h - (a + ab * s)) ** 2) + 0.0004 * x[2] ** 2

    best, val = None, 1e18
    for jitter in ([0, 0, 0], [40, -30, 0], [-40, 30, 0]):
        x, v = nelder_mead(cost, np.array(start, float) + jitter, step=20.0, iters=2000, tol=1e-9)
        if v < val:
            best, val = x, v
    pose["left_arm"] = dict(pose.get("left_arm", {}))
    pose["left_arm"]["rot"] = tuple(round(float(v), 1) for v in best)
    return math.sqrt(max(val, 0))


def resolve(pose, items=None, verbose=False):
    """Key pose -> rig pose (all helpers solved)."""
    out = {k: dict(v) for k, v in pose.items() if k not in ("blade", "left_blade", "aim", "grab", "left_aim", "_items")}
    out["_items"] = dict(pose.get("_items", items if items is not None else DEFAULT_ITEMS))
    if "blade" in pose:
        kind = out["_items"]["right"]
        _set_item(out, "right", kind, item_x_for(kind, out["right_arm"]["rot"][0], pose["blade"]))
    if "left_blade" in pose:
        kind = out["_items"]["left"]
        _set_item(out, "left", kind, item_x_for(kind, out["left_arm"]["rot"][0], pose["left_blade"]))
    if "aim" in pose:
        err = _solve_aim(out, "right", pose["aim"])
        if verbose and err > 1.0:
            print(f"   ! aim error {err:.1f}")
    if "left_aim" in pose:
        err = _solve_aim(out, "left", pose["left_aim"])
        if verbose and err > 1.0:
            print(f"   ! left aim error {err:.1f}")
    if "grab" in pose:
        err = _solve_grab(out, pose["grab"])
        if verbose and err > 1.0:
            print(f"   ! grab error {err:.1f} px")
    return out


def build(name, keys, length, loop, items=None):
    """keys: list of (time, easing, key pose)."""
    bones = {}
    resolved = [(t, e, resolve(p, items)) for t, e, p in sorted(keys, key=lambda k: k[0])]
    for bone in BONES:
        for channel in ("rot", "pos"):
            frames = {}
            for t, e, p in resolved:
                if bone in p and channel in p[bone]:
                    v = [round(float(x), 2) + 0.0 for x in p[bone][channel]]
                    kf = {"vector": v}
                    if frames:
                        kf["easing"] = e
                    frames["0.0" if t == 0 else f"{t:g}"] = kf
            if frames:
                bones.setdefault(bone, {})["rotation" if channel == "rot" else "position"] = frames
    return {"format_version": "1.8.0",
            "animations": {name: {"loop": loop, "animation_length": length, "bones": bones}}}


def write(folder, name, data):
    with open(os.path.join(folder, name + ".json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def preview(name, keys, items=None, props=None):
    """Prints the report and renders preview_<name>.png for the key poses that have an arm pose."""
    print("==", name)
    poses = []
    for t, _, p in keys:
        if not any(k in p for k in ("aim", "right_arm", "left_arm", "left_aim")):
            continue  # partial key (e.g. only a body bob)
        r = resolve(p, items, verbose=True)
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
