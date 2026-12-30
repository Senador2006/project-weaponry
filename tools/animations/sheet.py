"""Contact sheets of existing animation JSONs: one row per animation, sampled at its keyframes.

python -I tools/animations/sheet.py src/main/resources/assets/betterpvp/player_animations out.png name [name ...]
"""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from review import items_for  # noqa: E402
from rig import _png, load_keyposes, render  # noqa: E402


def main():
    folder, out, names = sys.argv[1], sys.argv[2], sys.argv[3:]
    rows = []
    for name in names:
        poses, _ = load_keyposes(os.path.join(folder, name + ".json"), items_for(name))
        poses = [p for _, p in poses]
        if len(poses) > 8:
            poses = [poses[round(i * (len(poses) - 1) / 7)] for i in range(8)]
        rows.append(render(poses, None, scale=2, width=110))
    w = max(r.shape[1] for r in rows)
    sheet = np.full((sum(r.shape[0] for r in rows), w, 3), 245, np.uint8)
    y = 0
    for r in rows:
        sheet[y:y + r.shape[0], :r.shape[1]] = r
        sheet[y + r.shape[0] - 1, :] = (120, 120, 120)
        y += r.shape[0]
    _png(sheet, out)


if __name__ == "__main__":
    main()
