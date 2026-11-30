"""Contact sheet of every generated animation (side view, one row per animation, key poses)."""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import axe_mace  # noqa: E402
import dual  # noqa: E402
import ranged  # noqa: E402
import spear  # noqa: E402
import stab  # noqa: E402
import stab_finisher  # noqa: E402
import sword  # noqa: E402
from design import resolve  # noqa: E402
from rig import _png, render  # noqa: E402

ROWS = [
    ("stab", stab.STAB, {"right": "sword"}),
    ("parry", sword.PARRY, sword.SWORD),
    ("heavy_charge", sword.HEAVY_CHARGE, sword.SWORD),
    ("heavy_swing", sword.HEAVY_SWING, sword.SWORD),
    ("finisher_stance", sword.STANCE, sword.SWORD),
    ("finisher_ready", sword.READY, sword.SWORD),
    ("finisher_leap", sword.LEAP, sword.SWORD),
    ("finisher_stab_plunge", stab_finisher.PLUNGE, {"right": "sword"}),
    ("finisher_stab_pull", stab_finisher.PULL, {"right": "sword"}),
    ("finisher_spear_charge", spear.CHARGE, spear.SPEAR),
    ("finisher_spear_thrust", spear.THRUST, spear.SPEAR),
    ("finisher_spear_pose", spear.POSE, spear.SPEAR),
    ("finisher_dual_ready", dual.READY, dual.DUAL),
    ("finisher_dual_cross", dual.CROSS, dual.DUAL),
    ("finisher_dual_end", dual.END, dual.DUAL),
    ("finisher_axe_crouch", axe_mace.AXE_CROUCH, axe_mace.AXE),
    ("finisher_axe_raise", axe_mace.AXE_RAISE, axe_mace.AXE),
    ("finisher_axe_slam", axe_mace.AXE_SLAM, axe_mace.AXE),
    ("finisher_mace_raise", axe_mace.MACE_RAISE, axe_mace.MACE),
    ("finisher_mace_fall", axe_mace.MACE_FALL, axe_mace.MACE),
    ("finisher_bow_draw", ranged.BOW_DRAW, {}),
    ("finisher_trident_pull", ranged.TRIDENT_PULL, {}),
    ("finisher_trident_letgo", ranged.TRIDENT_LETGO, {}),
    ("finisher_trident_catch", ranged.TRIDENT_CATCH, {}),
]

if __name__ == "__main__":
    names = sys.argv[1:]
    rows = []
    for name, keys, items in ROWS:
        if names and name not in names:
            continue
        poses = [resolve(p, items) for _, _, p in keys
                 if any(k in p for k in ("aim", "right_arm", "left_arm"))]
        img = render(poses, None, scale=2, views=("side", "front"))
        rows.append(img)
    w = max(r.shape[1] for r in rows)
    sheet = np.full((sum(r.shape[0] for r in rows), w, 3), 245, np.uint8)
    y = 0
    for r in rows:
        sheet[y:y + r.shape[0], :r.shape[1]] = r
        sheet[y + r.shape[0] - 1, :] = (120, 120, 120)
        y += r.shape[0]
    out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "previews", "overview.png")
    _png(sheet, out)
    print(out, sheet.shape)
