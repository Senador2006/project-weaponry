"""Renders every keyframe of existing animation JSONs to review/<name>.png and prints a report.

python -I tools/animations/review.py src/main/resources/assets/betterpvp/player_animations [name ...]
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from rig import load_keyposes, render, report  # noqa: E402


def items_for(name):
    if name.startswith("perk_"):
        return {"blade": {"right": "sword"}, "dual": {"right": "sword", "left": "sword"}, "heavy": {"right": "axe"},
                "pole": {"right": "spear"}, "dagger": {"right": "dagger"}}.get(name[5:], {})
    if name.startswith("attack_"):
        kind = name.split("_")[1]
        if name == "attack_dagger_left":
            return {"left": "dagger"}
        return {"dual": {"right": "sword", "left": "sword"}, "punch": {}, "katana": {"right": "sword"},
                "staff": {"right": "spear"}, "trident": {"right": "spear"}}.get(kind, {"right": kind})
    if name.startswith("finisher_dual") or name.startswith("dual_attack"):
        return {"right": "sword", "left": "sword"}
    for prefix, kind in (("finisher_axe", "axe"), ("axe_attack", "axe"), ("finisher_mace", "mace"),
                         ("mace_attack", "mace"), ("finisher_spear", "spear"), ("spear_attack", "spear"),
                         ("staff_", "spear"), ("finisher_staff", "spear"), ("atomic_", "atomic_katana"),
                         ("abyss_blade", "abyss_blade"), ("earthbreaker", "earthbreaker"),
                         ("scythe", "scythe"), ("finisher_scythe", "scythe"),
                         ("dagger", "dagger"), ("finisher_dagger", "dagger"), ("glove", None),
                         ("finisher_glove", None), ("trim", None), ("hit_", None), ("combo_", None),
                         ("finisher_trident", None), ("finisher_bow", None), ("finisher_crossbow", None),
                         ("slide", None), ("throw_", None), ("grapple", None)):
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
