"""Looks for trouble between the keys: samples every animation JSON finely and reports weapons or
hands that whip around, knees or elbows folding the wrong way and feet inside the ground.

python -I tools/animations/check.py src/main/resources/assets/betterpvp/player_animations [name ...]
"""
import math
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from review import items_for  # noqa: E402
from rig import bend_of, foot_height, hand_point, item_dir, load_keyposes, sample_anim  # noqa: E402


def check(path, name):
    items = items_for(name)
    _, anim = load_keyposes(path, items)
    length = anim.get("animation_length", 0.5)
    n = max(2, round(length * 60))
    poses = sample_anim(anim, items, [length * i / n for i in range(n + 1)])
    keys = {round(t, 4) for t, _ in sample_anim(anim, items)}
    notes = []
    for leg in ("right_leg", "left_leg"):
        low = min(((foot_height(p, leg), t) for t, p in poses), key=lambda x: x[0])
        if low[0] < -1.2 and leg in anim["bones"]:
            notes.append(f"{leg} {low[0]:.1f} px in the ground at {low[1]:.2f}")
    for t, p in poses:
        if min(bend_of(p, "right_leg"), bend_of(p, "left_leg")) < -1 or max(bend_of(p, "right_arm"), bend_of(p, "left_arm")) > 1:
            notes.append(f"joint folding the wrong way at {t:.2f}")
            break
    # Between two keys the weapon should travel about the straight arc: a detour is a flip.
    ks = sorted(keys)
    for a, b in zip(ks, ks[1:]):
        seg = [p for _, p in sample_anim(anim, items, list(np.linspace(a, b, 9)))]
        for side in items:
            dirs = [item_dir(p, side) for p in seg]
            if dirs[0] is None:
                continue
            path = sum(math.degrees(math.acos(np.clip(np.dot(u, v), -1, 1))) for u, v in zip(dirs, dirs[1:]))
            direct = math.degrees(math.acos(np.clip(np.dot(dirs[0], dirs[-1]), -1, 1)))
            if path > direct + 60:
                notes.append(f"{side} weapon takes a detour of {path - direct:.0f} deg at {a:g}-{b:g}")
        for side in ("right", "left"):
            pts = [hand_point(p, side) for p in seg]
            path = sum(np.linalg.norm(v - u) for u, v in zip(pts, pts[1:]))
            direct = np.linalg.norm(pts[-1] - pts[0])
            if path > direct * 1.4 + 6:
                notes.append(f"{side} hand wanders {path - direct:.0f} px at {a:g}-{b:g}")
    return notes


if __name__ == "__main__":
    folder = sys.argv[1]
    for f in sys.argv[2:] or sorted(f[:-5] for f in os.listdir(folder) if f.endswith(".json")):
        for note in check(os.path.join(folder, f + ".json"), f):
            print(f"{f}: {note}")
