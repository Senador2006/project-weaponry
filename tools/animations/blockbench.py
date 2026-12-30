"""Blockbench round trip for the player animations.

  python tools/animations/blockbench.py export [weapon ...]
      Writes tools/animations/blockbench/<weapon>.bbmodel: a player with elbows, knees and waist,
      the weapon in hand and every animation that uses it. Open it in Blockbench (with the GeckoLib
      plugin, for the easings) and go to the Animate tab.

  python tools/animations/blockbench.py import [weapon ...]
      Reads the saved .bbmodel files back and rewrites the JSON of the animations that changed.
      Those are listed in blockbench/edited.txt and the generator scripts leave them alone from then
      on; delete a line there to go back to the generated version.

How the bones map: "bend" doesn't exist in Blockbench, so the forearms, shins and chest are bones of
their own (right_forearm, left_shin, chest...). Rotate them on X only; the import turns that back into
the parent's bend. right_item / left_item also rotate on X only (the library gets Y/Z wrong).
Import only needs plain Python; export also needs numpy (rig.py).
"""
import base64
import json
import math
import os
import sys
import uuid

HERE = os.path.dirname(os.path.abspath(__file__))
FOLDER = os.path.join(HERE, "blockbench")
EDITED = os.path.join(FOLDER, "edited.txt")
ANIMATIONS = os.path.normpath(os.path.join(HERE, "..", "..", "src", "main", "resources", "assets", "betterpvp",
                                           "player_animations"))

# child bone -> the bone whose "bend" it stands for
BENDS = {"right_forearm": "right_arm", "left_forearm": "left_arm", "right_shin": "right_leg",
         "left_shin": "left_leg", "chest": "torso"}
CHILD_OF = {v: k for k, v in BENDS.items()}
CHANNELS = ("rotation", "position")
BONE_ORDER = ["right_arm", "right_item", "left_arm", "left_item", "torso", "head", "body", "right_leg", "left_leg"]

# Bones in Blockbench space (x = the player's right, y up from the ground, looking toward -z):
# name, parent, pivot, cubes [(from, size, uv)]
MODEL = [
    ("body", None, (0, 12, 0), []),
    ("head", "body", (0, 24, 0), [((-4, 24, -4), (8, 8, 8), (0, 0))]),
    ("torso", "body", (0, 24, 0), [((-4, 12, -2), (8, 6, 4), (16, 42))]),
    ("chest", "torso", (0, 18, 0), [((-4, 18, -2), (8, 6, 4), (16, 16))]),
    ("right_arm", "body", (5, 22, 0), [((4, 18, -2), (4, 6, 4), (40, 16))]),
    ("right_forearm", "right_arm", (5, 18, 0), [((4, 12, -2), (4, 6, 4), (40, 26))]),
    ("right_item", "right_forearm", (6, 12, -2), []),
    ("left_arm", "body", (-5, 22, 0), [((-8, 18, -2), (4, 6, 4), (32, 48))]),
    ("left_forearm", "left_arm", (-5, 18, 0), [((-8, 12, -2), (4, 6, 4), (48, 48))]),
    ("left_item", "left_forearm", (-6, 12, -2), []),
    ("right_leg", "body", (1.9, 12, 0), [((-0.1, 6, -2), (4, 6, 4), (0, 16))]),
    ("right_shin", "right_leg", (1.9, 6, 0), [((-0.1, 0, -2), (4, 6, 4), (0, 26))]),
    ("left_leg", "body", (-1.9, 12, 0), [((-3.9, 6, -2), (4, 6, 4), (0, 42))]),
    ("left_shin", "left_leg", (-1.9, 6, 0), [((-3.9, 0, -2), (4, 6, 4), (0, 52))]),
]


def uid(*parts):
    """Stable ids, so exporting again gives the same file."""
    return str(uuid.uuid5(uuid.NAMESPACE_URL, "betterpvp/" + "/".join(parts)))


def weapon_of(name):
    """Which .bbmodel an animation goes in."""
    from review import items_for
    if name.startswith(("staff_", "attack_staff", "finisher_staff")):
        return "staff"
    if name.startswith(("katana_", "attack_katana", "finisher_katana")):
        return "katana"
    if name.startswith("finisher_bulwark"):
        return "axe"
    items = items_for(name)
    if "left" in items:
        return "dual_swords"
    return items.get("right", "unarmed")


def animation_names():
    return sorted(f[:-5] for f in os.listdir(ANIMATIONS) if f.endswith(".json"))


def read_animation(name):
    with open(os.path.join(ANIMATIONS, name + ".json"), encoding="utf-8") as f:
        data = json.load(f)
    return data["animations"][name]


def edited_names():
    if not os.path.exists(EDITED):
        return []
    with open(EDITED, encoding="utf-8") as f:
        return [line.strip() for line in f if line.strip() and not line.startswith("#")]


def vector(frame):
    return [float(v) for v in (frame["vector"] if isinstance(frame, dict) else frame)]


def frames_of(channel):
    return sorted(((float(t), vector(k), k.get("easing", "linear") if isinstance(k, dict) else "linear")
                   for t, k in channel.items()), key=lambda f: f[0])


def value_at(frames, t):
    if not frames:
        return 0.0
    if t <= frames[0][0]:
        return frames[0][1][0]
    for (t0, a, _), (t1, b, _) in zip(frames, frames[1:]):
        if t <= t1:
            return a[0] + (b[0] - a[0]) * ((t - t0) / (t1 - t0) if t1 > t0 else 1.0)
    return frames[-1][1][0]


def turn(position, degrees):
    """Rotates an item offset around X with the elbow (positions are y up, rotations y down)."""
    x, y, z = position
    a = math.radians(degrees)
    down, back = -y, z
    down, back = down * math.cos(a) - back * math.sin(a), down * math.sin(a) + back * math.cos(a)
    return [x, -down, back]


# ------------------------------------------------------------------ export

def _png(width, height, pixel):
    import struct
    import zlib
    raw = b"".join(b"\x00" + b"".join(bytes(pixel(x, y)) for x in range(width)) for y in range(height))

    def chunk(kind, data):
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def _skin():
    """A plain mannequin: one color per part (darker below the joints), a face, and the weapon colors."""
    areas = [  # x, y, w, h, color
        (0, 0, 32, 16, (226, 186, 150)), (16, 16, 24, 10, (70, 140, 190)), (16, 42, 16, 10, (58, 118, 164)),
        (40, 16, 16, 10, (226, 186, 150)), (40, 26, 16, 10, (204, 160, 124)),
        (32, 48, 16, 10, (200, 162, 128)), (48, 48, 16, 10, (180, 140, 106)),
        (0, 16, 16, 10, (70, 66, 140)), (0, 26, 16, 10, (56, 52, 118)),
        (0, 42, 16, 10, (56, 54, 118)), (0, 52, 16, 10, (44, 42, 98)),
        (34, 0, 6, 16, (206, 208, 218)), (40, 0, 6, 16, (112, 78, 48)), (46, 0, 6, 16, (92, 92, 104)),
    ]
    face = {(9, 12): (255, 255, 255), (10, 12): (60, 60, 120), (13, 12): (60, 60, 120), (14, 12): (255, 255, 255),
            (11, 14): (150, 90, 80), (12, 14): (150, 90, 80)}

    def pixel(x, y):
        if (x, y) in face:
            return (*face[(x, y)], 255)
        for ax, ay, w, h, color in areas:
            if ax <= x < ax + w and ay <= y < ay + h:
                shade = 1.0 if (x + y) % 2 else 0.96
                return (*(int(c * shade) for c in color), 255)
        return 0, 0, 0, 0

    return _png(64, 64, pixel)


# A simple stand-in for each weapon, along its axis: (from, to as fractions, half width, half depth, color x)
SHAPES = {
    "sword": [(0, 0.2, 0.6, 0.6, 40), (0.2, 0.26, 2.2, 0.8, 46), (0.26, 1, 1.1, 0.4, 34)],
    "katana": [(0, 0.24, 0.6, 0.6, 40), (0.24, 0.28, 1.2, 1.0, 46), (0.28, 1, 0.8, 0.3, 34)],
    "axe": [(0, 1, 0.6, 0.6, 40), (0.66, 0.96, 3.0, 0.7, 34)],
    "mace": [(0, 0.66, 0.6, 0.6, 40), (0.62, 1, 2.2, 2.2, 46)],
    "spear": [(0, 0.86, 0.6, 0.6, 40), (0.84, 1, 1.4, 0.5, 34)],
    "staff": [(0, 1, 0.7, 0.7, 40), (0, 0.06, 1.0, 1.0, 46), (0.94, 1, 1.0, 1.0, 46)],
    "scythe": [(0, 1, 0.6, 0.6, 40), (0.88, 1, 4.6, 0.4, 34)],
    "dagger": [(0, 0.3, 0.6, 0.6, 40), (0.3, 0.38, 1.8, 0.7, 46), (0.38, 1, 0.9, 0.4, 34)],
    "abyss_blade": [(0, 0.24, 0.8, 0.8, 40), (0.24, 0.3, 4, 1.2, 46), (0.3, 1, 2.4, 0.6, 34)],
    "earthbreaker": [(0, 1, 0.8, 0.8, 40), (0.55, 0.92, 4, 1.4, 46)],
    "atomic_katana": [(0, 0.3, 0.6, 0.6, 40), (0.3, 0.33, 1.4, 1.2, 46), (0.33, 1, 0.9, 0.3, 34)],
}


def _weapon(side, kind, shape):
    """(rest rotation, pivot, cubes) of the weapon in Blockbench space, matching the game's display."""
    import numpy as np
    import rig
    pose = {"_items": {side: kind}}
    _, a, b = rig.item_points(pose, side)
    a, b = (np.array([-p[0], 24 - p[1], p[2]]) for p in (a, b))  # model space -> Blockbench space
    axis = b - a
    length = float(np.linalg.norm(axis))
    u = axis / length
    # A group standing along +Y, turned by RZ(z) RX(x) onto the weapon's axis
    x = math.degrees(math.atan2(u[2], math.hypot(u[0], u[1]) * (1 if u[1] >= 0 else -1)))
    z = math.degrees(math.atan2(-u[0], u[1])) if abs(u[1]) > 1e-6 and u[1] >= 0 else math.degrees(math.atan2(u[0], -u[1]))
    cubes = []
    for lo, hi, half_w, half_d, tex in SHAPES[shape]:
        # The flat of the blade faces sideways: its width runs forward and back.
        cubes.append(((a[0] - half_d, a[1] + lo * length, a[2] - half_w),
                      (2 * half_d, (hi - lo) * length, 2 * half_w), (tex, 0)))
    return (x, 0.0, z), tuple(float(v) for v in a), cubes


def _faces(uv, size):
    """Every face of a weapon cube takes a patch of its plain color."""
    u, v = uv
    return {f: {"uv": [u + 1, v + 1, u + 5, v + 15], "texture": 0} for f in ("north", "east", "south", "west", "up", "down")}


def _cube(name, start, size, uv, key, box):
    cube = {"name": name, "box_uv": box, "rescale": False, "locked": False, "render_order": "default",
            "allow_mirror_modeling": True,
            "from": [round(v, 3) for v in start], "to": [round(a + b, 3) for a, b in zip(start, size)],
            "autouv": 0, "color": 0, "origin": [0, 0, 0], "type": "cube", "uuid": uid(key)}
    if box:
        cube["uv_offset"] = list(uv)
        w, h, d = size
        u, v = uv
        rects = {"east": [u, v + d, u + d, v + d + h], "north": [u + d, v + d, u + d + w, v + d + h],
                 "west": [u + d + w, v + d, u + 2 * d + w, v + d + h],
                 "south": [u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h],
                 "up": [u + d + w, v + d, u + d, v], "down": [u + d + 2 * w, v, u + d + w, v + d]}
        cube["faces"] = {k: {"uv": r, "texture": 0} for k, r in rects.items()}
    else:
        cube["faces"] = _faces(uv, size)
    return cube


def _keyframes(name, bone, channel, frames):
    out = []
    for t, v, easing in frames:
        x, y, z = v
        out.append({"channel": channel, "data_points": [{k: _num(c) for k, c in zip("xyz", (x, y, z))}],
                    "uuid": uid(name, bone, channel, f"{t:g}"), "time": round(t, 4), "color": -1,
                    "interpolation": "linear", "easing": easing, "easingArgs": []})
    return out


def _num(v):
    v = round(float(v), 4) + 0.0
    return str(int(v)) if v == int(v) else str(v)


def animation_to_blockbench(name, anim, prefix):
    bones = {}
    for bone, channels in anim["bones"].items():
        for channel in CHANNELS:
            if channel not in channels:
                continue
            frames = frames_of(channels[channel])
            if channel == "position" and bone in ("right_item", "left_item"):
                bend = frames_of(anim["bones"].get(bone.split("_")[0] + "_arm", {}).get("bend", {}))
                frames = [(t, turn(v, -value_at(bend, t)), e) for t, v, e in frames]
            bones.setdefault(bone, []).extend(_keyframes(name, bone, channel, frames))
        if "bend" in channels and bone in CHILD_OF:
            child = CHILD_OF[bone]
            bones.setdefault(child, []).extend(_keyframes(name, child, "rotation", frames_of(channels["bend"])))
    loop = {True: "loop", "hold_on_last_frame": "hold"}.get(anim.get("loop"), "once")
    return {"uuid": uid(prefix, name), "name": name, "loop": loop, "override": False,
            "length": anim.get("animation_length", 0.5), "snapping": 100, "selected": False, "anim_time_update": "",
            "blend_weight": "", "start_delay": "", "loop_delay": "",
            "animators": {uid(prefix, bone): {"name": bone, "type": "bone", "keyframes": k} for bone, k in bones.items()}}


def export_weapon(weapon, names):
    kind = {"staff": "spear", "katana": "sword", "dual_swords": "sword"}.get(weapon, weapon)
    shape = {"dual_swords": "sword"}.get(weapon, weapon)
    elements, tree = [], {}
    roots = []
    for bone, parent, pivot, cubes in MODEL:
        group = {"name": bone, "origin": list(pivot), "rotation": [0, 0, 0], "color": 0, "uuid": uid(weapon, bone),
                 "export": True, "isOpen": True, "locked": False, "visibility": True, "autouv": 0, "children": []}
        tree[bone] = group
        (tree[parent]["children"] if parent else roots).append(group)
        for i, (start, size, uv) in enumerate(cubes):
            cube = _cube(bone, start, size, uv, f"{weapon}/{bone}/{i}", True)
            elements.append(cube)
            group["children"].append(cube["uuid"])
    if weapon != "unarmed":
        for side in ("right", "left") if weapon == "dual_swords" else ("right",):
            rotation, pivot, cubes = _weapon(side, kind, shape)
            holder = f"{side}_weapon"
            group = {"name": holder, "origin": [round(v, 3) for v in pivot], "rotation": [round(v, 2) for v in rotation],
                     "color": 3, "uuid": uid(weapon, holder), "export": True, "isOpen": False, "locked": True,
                     "visibility": True, "autouv": 0, "children": []}
            tree[side + "_item"]["children"].append(group)
            for i, (start, size, uv) in enumerate(cubes):
                cube = _cube(holder, start, size, uv, f"{weapon}/{holder}/{i}", False)
                elements.append(cube)
                group["children"].append(cube["uuid"])
    data = {
        "meta": {"format_version": "4.10", "model_format": "geckolib_model", "box_uv": True},
        "name": f"betterpvp_{weapon}", "model_identifier": weapon, "visible_box": [4, 4, 1],
        "variable_placeholders": "", "resolution": {"width": 64, "height": 64},
        "elements": elements, "outliner": roots,
        "textures": [{"name": "mannequin.png", "folder": "", "namespace": "", "id": "0", "particle": False,
                      "render_mode": "default", "visible": True, "mode": "bitmap", "saved": False,
                      "uuid": uid(weapon, "texture"),
                      "source": "data:image/png;base64," + base64.b64encode(_skin()).decode()}],
        "animations": [animation_to_blockbench(n, read_animation(n), weapon) for n in names],
    }
    path = os.path.join(FOLDER, weapon + ".bbmodel")
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, separators=(",", ":"))
        f.write("\n")
    print(f"{weapon}.bbmodel: {', '.join(names)}")


def export(only):
    sys.path.insert(0, HERE)
    os.makedirs(FOLDER, exist_ok=True)
    by_weapon = {}
    for name in animation_names():
        by_weapon.setdefault(weapon_of(name), []).append(name)
    for weapon, names in sorted(by_weapon.items()):
        if not only or weapon in only:
            export_weapon(weapon, names)


# ------------------------------------------------------------------ import

def _groups(data):
    """uuid -> bone name, for files saved by Blockbench 4 (bones in the outliner) and 5 (a list)."""
    names = {g["uuid"]: g["name"] for g in data.get("groups") or []}

    def walk(nodes):
        for node in nodes:
            if isinstance(node, dict):
                if "name" in node:
                    names[node["uuid"]] = node["name"]
                walk(node.get("children", []))

    walk(data.get("outliner") or [])
    return names


def _number(value, where):
    try:
        return float(value or 0)
    except ValueError:
        sys.exit(f"{where}: '{value}' is a formula; only plain numbers can be imported")


def flipped(data):
    """Blockbench 5 keeps rotations with X, Y and positions with X turned around; 4 (what we export,
    both versions open it) keeps them like the JSON."""
    return int(str(data["meta"]["format_version"]).split(".")[0]) >= 5


def animation_from_blockbench(anim, names, flip):
    """(PAL animation, warnings)"""
    warnings = []
    raw = {}  # bone -> channel -> [(t, vector, easing)]
    for key, animator in anim.get("animators", {}).items():
        bone = names.get(key, animator.get("name"))
        if bone.endswith("_weapon") or animator.get("type", "bone") != "bone":
            continue
        for k in animator.get("keyframes", []):
            channel = k["channel"]
            where = f"{anim['name']} / {bone} at {k['time']}"
            if channel not in CHANNELS:
                warnings.append(f"{where}: {channel} keyframes aren't supported, skipped")
                continue
            point = k["data_points"][0]
            x, y, z = (_number(point.get(c, 0), where) for c in "xyz")
            if flip:
                x, y = (-x, -y) if channel == "rotation" else (-x, y)
            easing = k.get("easing") or "linear"
            kind = k.get("interpolation", "linear")
            if kind == "catmullrom":
                easing = "catmullrom"
            elif kind == "step":
                easing = "step"
            elif kind == "bezier":
                warnings.append(f"{where}: bezier curves aren't supported, using {easing}")
            raw.setdefault(bone, {}).setdefault(channel, []).append((round(k["time"], 4), [x, y, z], easing))
    for channels in raw.values():
        for frames in channels.values():
            frames.sort(key=lambda f: f[0])

    bends = {}
    for child, parent in BENDS.items():
        channels = raw.pop(child, {})
        if "position" in channels:
            warnings.append(f"{anim['name']}: {child} can only rotate, its position was dropped")
        frames = channels.get("rotation", [])
        if any(abs(v[1]) > 0.05 or abs(v[2]) > 0.05 for _, v, _ in frames):
            warnings.append(f"{anim['name']}: {child} only bends on X, its Y/Z rotation was dropped")
        if frames:
            bends[parent] = [(t, [v[0], 0.0, 0.0], e) for t, v, e in frames]
    for side in ("right", "left"):
        item = raw.get(side + "_item", {})
        if any(abs(v[1]) > 0.05 or abs(v[2]) > 0.05 for _, v, _ in item.get("rotation", [])):
            warnings.append(f"{anim['name']}: {side}_item only rotates on X, its Y/Z rotation was dropped")
            item["rotation"] = [(t, [v[0], 0.0, 0.0], e) for t, v, e in item["rotation"]]
        if "position" in item:
            item["position"] = [(t, turn(v, value_at(bends.get(side + "_arm", []), t)), e)
                                for t, v, e in item["position"]]

    def channel_json(frames):
        out = {}
        for i, (t, v, easing) in enumerate(frames):
            frame = {"vector": [round(c, 2) + 0.0 for c in v]}
            if i:
                frame["easing"] = easing
            out["0.0" if t == 0 else f"{t:g}"] = frame
        return out

    bones = {}
    known = BONE_ORDER + [b for b in raw if b not in BONE_ORDER]
    for bone in known:
        channels = {c: channel_json(raw[bone][c]) for c in CHANNELS if raw.get(bone, {}).get(c)}
        if bone in bends:
            channels["bend"] = channel_json(bends[bone])
        if channels:
            bones[bone] = channels
    loop = {"loop": True, "hold": "hold_on_last_frame"}.get(anim.get("loop"), False)
    return {"loop": loop, "animation_length": round(anim.get("length", 0), 4), "bones": bones}, warnings


def same(a, b, tolerance=0.021):
    """Whether two animations are the same within rounding."""
    if a.get("loop") != b.get("loop") or abs(a["animation_length"] - b["animation_length"]) > 1e-3:
        return False
    if set(a["bones"]) != set(b["bones"]):
        return False
    for bone in a["bones"]:
        if set(a["bones"][bone]) != set(b["bones"][bone]):
            return False
        for channel in a["bones"][bone]:
            fa, fb = frames_of(a["bones"][bone][channel]), frames_of(b["bones"][bone][channel])
            if len(fa) != len(fb):
                return False
            for i, ((t0, v0, e0), (t1, v1, e1)) in enumerate(zip(fa, fb)):
                if abs(t0 - t1) > 1e-3 or (i and e0 != e1) or any(abs(p - q) > tolerance for p, q in zip(v0, v1)):
                    return False
    return True


def import_file(path):
    with open(path, "rb") as f:
        raw = f.read()
    try:
        data = json.loads(raw.decode("utf-8"))
    except (UnicodeDecodeError, ValueError):
        sys.exit(f"{os.path.basename(path)} is not plain JSON. In Blockbench turn off File > Preferences > Settings > "
                 "Export > 'Minify project files' and save it again (backups are always compressed).")
    names = _groups(data)
    changed = []
    for anim in data.get("animations", []):
        name = anim["name"]
        pal, warnings = animation_from_blockbench(anim, names, flipped(data))
        target = os.path.join(ANIMATIONS, name + ".json")
        if os.path.exists(target) and same(read_animation(name), pal):
            continue
        for w in warnings:
            print("  !", w)
        with open(target, "w", encoding="utf-8", newline="\n") as f:
            json.dump({"format_version": "1.8.0", "animations": {name: pal}}, f, indent=2)
            f.write("\n")
        changed.append(name)
    return changed


def import_all(only):
    files = sorted(f for f in os.listdir(FOLDER) if f.endswith(".bbmodel") and (not only or f[:-8] in only))
    changed = []
    for f in files:
        got = import_file(os.path.join(FOLDER, f))
        print(f"{f}: {', '.join(got) if got else 'nothing changed'}")
        changed += got
    if changed:
        names = sorted(set(edited_names()) | set(changed))
        with open(EDITED, "w", encoding="utf-8", newline="\n") as f:
            f.write("# Animations edited by hand in Blockbench: the generator scripts skip them.\n"
                    "# Delete a line to go back to the generated version.\n")
            f.writelines(n + "\n" for n in names)


if __name__ == "__main__":
    if len(sys.argv) < 2 or sys.argv[1] not in ("export", "import"):
        sys.exit(__doc__)
    (export if sys.argv[1] == "export" else import_all)(set(sys.argv[2:]))
