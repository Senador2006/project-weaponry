"""Renders every keyframe of existing animation JSONs to review/<name>.png and prints a report.

python -I tools/animations/review.py src/main/resources/assets/betterpvp/player_animations [name ...]
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from rig import load_keyposes, render, report  # noqa: E402


def items_for(name):
    if name.startswith("finisher_dual"):
        return {"right": "sword", "left": "sword"}
    for prefix, kind in (("finisher_axe", "axe"), ("finisher_mace", "mace"), ("finisher_spear", "spear"),
                         ("finisher_trident", None), ("finisher_bow", None), ("finisher_crossbow", None),
                         ("slide", None)):
        if name.startswith(prefix):
            return {"right": kind} if kind else {}
    return {"right": "sword"}


def main():
    folder = sys.argv[1]
    names = sys.argv[2:] or sorted(f[:-5] for f in os.listdir(folder) if f.endswith(".json"))
    out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "review")
    os.makedirs(out, exist_ok=True)
    for name in names:
        poses, anim = load_keyposes(os.path.join(folder, name + ".json"), items_for(name))
        print(f"== {name}  ({anim.get('animation_length')} s, loop={anim.get('loop')})")
        for t, p in poses:
            report(f"t={t:g}", p)
        render([p for _, p in poses], os.path.join(out, name + ".png"), scale=3)


if __name__ == "__main__":
    main()
