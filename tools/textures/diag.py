"""Helpers for 3D weapon models that stand in for a vanilla 2D sprite (v0.4.0, Etapas G-I).

The weapon is designed standing upright on the Y axis ("design space": shaft on x = z = 8, head on
top), then the whole model is turned about Z around the block centre onto the diagonal the vanilla
sprite is drawn on. With the geometry where the sprite was, the vanilla display transforms (hand,
first person) fit as they are, so the item is held exactly like the mace / crossbow / spear it comes
from. The GUI, ground and item frame entries are fitted to the turned model.

Elements may keep their own rotation about Z (a curved limb, a horn): two rotations about Z are one
rotation, so `place` folds the global turn into each element (moving the box so its centre lands
where it should and rotating it by the summed angle about that centre).
"""
import glob
import json
import os
import sys
import zipfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from forge import El, apply, rot_mat  # noqa: E402

CENTRE = (8.0, 8.0, 8.0)


def place(elements, turn):
    """`elements` (design space) turned by `turn` degrees about Z around the block centre."""
    out = []
    for el in elements:
        f, t = el.f, el.t
        b = tuple((f[k] + t[k]) / 2 for k in range(3))
        if el.rot:
            axis, a, o = el.rot
            assert axis == "z", "only rotations about Z can be folded"
            q = apply(rot_mat("z", a), tuple(b[k] - o[k] for k in range(3)))
            b_design = tuple(q[k] + o[k] for k in range(3))
        else:
            a, b_design = 0.0, b
        q = apply(rot_mat("z", turn), tuple(b_design[k] - CENTRE[k] for k in range(3)))
        b_new = tuple(q[k] + CENTRE[k] for k in range(3))
        angle = a + turn
        while angle > 180:
            angle -= 360
        while angle <= -180:
            angle += 360
        d = tuple(b_new[k] - b[k] for k in range(3))
        nf = tuple(f[k] + d[k] for k in range(3))
        nt = tuple(t[k] + d[k] for k in range(3))
        out.append(El(el.name, el.mat, nf, nt, rot=("z", angle, b_new) if abs(angle) > 1e-6 else None,
                      glow=el.glow, faces=el.faces, shade=el.shade, **el.data))
    return out


def design_point(p, turn):
    """A model-space point back in design space (undoes the turn): what shaders paint patterns with."""
    q = apply(rot_mat("z", -turn), tuple(p[k] - CENTRE[k] for k in range(3)))
    return tuple(q[k] + CENTRE[k] for k in range(3))


def vertices(elements):
    out = []
    for el in elements:
        for x in (el.f[0], el.t[0]):
            for y in (el.f[1], el.t[1]):
                for z in (el.f[2], el.t[2]):
                    out.append(el.world((x, y, z)))
    return out


def framed(elements, rotation, size, lift=0.0):
    """A display entry whose rotated model fits a size x size square, centred (GUI, ground, frame)."""
    view = [("z", rotation[2]), ("y", rotation[1]), ("x", rotation[0])]
    pts = []
    for p in vertices(elements):
        p = tuple(p[k] - 8 for k in range(3))
        for axis, ang in view:
            p = apply(rot_mat(axis, ang), p)
        pts.append(p)
    xs, ys = [p[0] for p in pts], [p[1] for p in pts]
    scale = round(size / max(max(xs) - min(xs), max(ys) - min(ys)), 3)
    return {"rotation": list(rotation),
            "translation": [round(-(max(xs) + min(xs)) / 2 * scale, 2), round(-(max(ys) + min(ys)) / 2 * scale + lift, 2), 0],
            "scale": [scale] * 3}


def _jar():
    jars = sorted(glob.glob(os.path.expanduser("~/.gradle/caches/neoformruntime/artifacts/minecraft_*_client.jar")))
    if not jars:
        sys.exit("Minecraft client jar not found: run ./gradlew build once first")
    return zipfile.ZipFile(jars[-1])


def vanilla_display(model):
    """The display block of a vanilla item model, parents merged (child entries win)."""
    jar = _jar()
    out = {}
    chain = []
    name = model
    while name and not name.startswith("builtin/"):
        m = json.loads(jar.read("assets/minecraft/models/%s.json" % name.replace("minecraft:", "")))
        chain.append(m.get("display", {}))
        parent = m.get("parent")
        name = parent.replace("minecraft:", "") if parent else None
        if name and not name.startswith(("item/", "block/", "builtin/")):
            name = "item/" + name
    for d in reversed(chain):
        out.update(d)
    return out


def hands(display_source):
    """Just the hand entries of a vanilla display (third and first person, both hands)."""
    d = vanilla_display(display_source)
    return {k: v for k, v in d.items() if k.startswith(("thirdperson", "firstperson"))}
