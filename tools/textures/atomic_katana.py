"""Atomic Katana (v1.2.0): 3D item models and textures, drawn and sheathed.

The katana stands on the Y axis and is laid out so that,
once the display turns it 45 degrees (Z -45), it sits exactly where a vanilla sword sprite does: the
grip's middle at y 1.64 is the sprite's (3.5, 3.5). So its display transforms are vanilla's handheld
ones with Z - 45, and the animation rig (tools/animations/rig.py ITEMS["atomic_katana"]) is the
sword's, only longer (25.7 units against the sprite's 21.2 diagonal).

It's built with the edge toward +X (the spine toward -X), then mirrored (`mirror`): turned to the
sprite, +X is the sprite's bottom-right side, which faces up in the hand, so the cuts would lead with
the spine. Mirrored, the edge is the top-left side, the one a held sword turns down and forward.

  kashira   gunmetal cap, a glowing nucleus on its end;
  tsuka     violet silk wound in diamonds over pearl ray skin, glowing cyan menuki on both sides;
  tsuba     an octagonal gunmetal guard with a glowing ring sandwiched in it, an atom on each face;
  habaki    pale silver collar;
  blade     curved (torii-zori) "void steel": a dark star-speckled ridge side (shinogi-ji) with a
            glowing violet groove, a thinner hamon side whose wavy temper line glows, and a plasma
            edge (light_emission) that runs into the kissaki;
  sheathed  the same hilt in a white lacquer saya with glowing cyan bands and end cap (shown at the
            waist: the back slot draws items without a display context, see items/atomic_katana.json).

Run from the project root:  python tools/textures/atomic_katana.py [preview.png]
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from forge import ASSETS, CLEAR, El, bar, build, grain, mix, noise, preview, rgb, write, write_json  # noqa: E402

NAME = "atomic_katana"
PPU = 4

VOID = [rgb(0x05060C), rgb(0x0B0D1A), rgb(0x13162A), rgb(0x1D2240), rgb(0x2A3158), rgb(0x3A4374)]
NIE = [rgb(0x46557E), rgb(0x6478A6), rgb(0x8CA2CC), rgb(0xB8CCEA)]          # the tempered side
PLASMA = [rgb(0x1E8FCB), rgb(0x45C8F5), rgb(0x8EE9FF), rgb(0xDDFBFF)]
VIOLET = [rgb(0x4B2390), rgb(0x7B45D8), rgb(0xB58CFF), rgb(0xE3D2FF)]
PEARL = [rgb(0xA9AEC2), rgb(0xCDD1DF), rgb(0xE6E9F2), rgb(0xF7F8FC)]
ITO = [rgb(0x1E1035), rgb(0x34205C), rgb(0x4E3388), rgb(0x6B4EAE)]
GUN = [rgb(0x101219), rgb(0x1C2030), rgb(0x2B3147), rgb(0x434C68), rgb(0x67718F)]
SILVER = [rgb(0x6E7894), rgb(0x9AA4BE), rgb(0xC8D0E2), rgb(0xEEF2FA)]
SAYA = [rgb(0x8E97B0), rgb(0xB9C0D3), rgb(0xDADFEA), rgb(0xF2F4F9)]

# ---- layout (model units along Y)
Y_POMMEL, Y_TSUKA, Y_FUCHI, Y_TSUBA, Y_HABAKI, Y_BLADE = -2.4, -1.8, 4.3, 4.65, 5.4, 6.2
Y_KISSAKI, Y_TIP = 21.4, 23.3
SORI = 1.45            # how far the blade's centre line has bent toward the spine at the kissaki
SEGMENTS = 7


def centre(y):
    """The blade's centre line: straight up to the habaki, then bending toward the spine (-X)."""
    t = max(0.0, y - Y_BLADE) / (Y_KISSAKI - Y_BLADE)
    return 8.0 - SORI * t * t


def widths(y):
    """(spine side, edge side) half widths of the blade at y."""
    t = max(0.0, min(1.0, (y - Y_BLADE) / (Y_KISSAKI - Y_BLADE)))
    return 0.55 - 0.1 * t, 0.75 - 0.13 * t


EDGE_W = 0.26          # the glowing edge strip
JI_W = 0.45            # spine to the ridge line (shinogi)
Z_JI, Z_HA, Z_EDGE = 0.18, 0.12, 0.05


def across(p):
    """Distance from the centre line toward the spine (negative toward the edge)."""
    return centre(p[1]) - p[0]


def hamon(y):
    """Where the temper line runs (as `across`), a soft irregular wave."""
    s, b = widths(y)
    return -(b - EDGE_W) + 0.12 + 0.08 * math.sin(y * 2.3) + 0.05 * math.sin(y * 5.1 + 1.0)


# ------------------------------------------------------------------ geometry
def hilt(els):
    els += [
        El("kashira", "gun", (7.3, Y_POMMEL, 7.4), (8.7, Y_TSUKA, 8.6)),
        El("kashira_core", "nucleus", (7.7, Y_POMMEL - 0.15, 7.7), (8.3, Y_POMMEL, 8.3), glow=15,
           faces=("north", "east", "south", "west", "down")),
        El("tsuka", "ito", (7.42, Y_TSUKA, 7.5), (8.58, Y_FUCHI, 8.5)),
        El("menuki_s", "menuki", (7.72, 1.1, 8.5), (8.28, 2.1, 8.62), glow=12,
           faces=("south", "east", "west", "up", "down")),
        El("menuki_n", "menuki", (7.72, 0.3, 7.38), (8.28, 1.3, 7.5), glow=12,
           faces=("north", "east", "west", "up", "down")),
        El("fuchi", "gun", (7.3, Y_FUCHI, 7.4), (8.7, Y_TSUBA, 8.6)),
    ]
    # the octagonal tsuba: two squares (one turned 45 degrees) under and over a glowing ring
    mid = (Y_TSUBA + Y_HABAKI) / 2
    for name, mat, y0, y1, r, glow in (("tsuba_lo", "tsuba", Y_TSUBA, mid - 0.07, 1.7, 0),
                                        ("tsuba_ring", "ring", mid - 0.07, mid + 0.07, 1.84, 13),
                                        ("tsuba_hi", "tsuba", mid + 0.07, Y_HABAKI, 1.7, 0)):
        r2 = r * 0.92
        els.append(El(name, mat, (8 - r2, y0, 8 - r2), (8 + r2, y1, 8 + r2), glow=glow))
        els.append(El(name + "_45", mat, (8 - r2, y0, 8 - r2), (8 + r2, y1, 8 + r2),
                      rot=("y", 45, (8, mid, 8)), glow=glow))
    return els


def taper(els, name, mat, e0, tip, n, z, inner, outer, glow=0):
    """A wedge along the edge line e0 -> tip, filling `inner`..`outer` toward the spine side but never
    past the spine line (which meets the edge line at the tip): n sub-boxes, each as wide as the
    wedge is at its far end."""
    spine0 = (centre(Y_KISSAKI) - widths(Y_KISSAKI)[0], Y_KISSAKI)
    ex, ey = tip[0] - e0[0], tip[1] - e0[1]
    sx, sy = tip[0] - spine0[0], tip[1] - spine0[1]
    sin_t = abs(ex * sy - ey * sx) / (math.hypot(ex, ey) * math.hypot(sx, sy))
    L = math.hypot(ex, ey)
    for k in range(n):
        a = (e0[0] + ex * k / n, e0[1] + ey * k / n)
        b = (e0[0] + ex * (k + 1) / n, e0[1] + ey * (k + 1) / n)
        room = L * (1 - (k + 1) / n) * sin_t
        top = min(outer, room)
        if top <= inner + 0.02:
            continue
        # walking e0 -> tip (up and toward -X) the spine is on the left: bar's "above"
        els.append(bar(f"{name}{k}", mat, a, b, -inner, top, 8 - z, 8 + z, glow=glow))


def blade(els):
    ys = [Y_BLADE + (Y_KISSAKI - Y_BLADE) * i / SEGMENTS for i in range(SEGMENTS + 1)]
    for i in range(SEGMENTS):
        y0, y1 = ys[i] - (0.04 if i else 0), ys[i + 1] + 0.04
        p0, p1 = (centre(y0), y0), (centre(y1), y1)
        s, e = widths((y0 + y1) / 2)
        # walking up, "above" (left) is the spine (-X), "below" the edge (+X)
        els.append(bar(f"ji{i}", "ji", p0, p1, -(s - JI_W), s, 8 - Z_JI, 8 + Z_JI))
        els.append(bar(f"ha{i}", "ha", p0, p1, e - EDGE_W, s - JI_W, 8 - Z_HA, 8 + Z_HA))
        els.append(bar(f"edge{i}", "edge", p0, p1, e, -(e - EDGE_W), 8 - Z_EDGE, 8 + Z_EDGE, glow=15))
        # glowing lines: the groove on the ridge side, the temper line on the hamon side (both faces)
        for face, z in (("south", 8 + Z_JI + 0.004), ("north", 8 - Z_JI - 0.004)):
            els.append(bar(f"hi{i}_{face[0]}", "groove", p0, p1, -(s - JI_W), s, z, z, glow=12, faces=(face,)))
        for face, z in (("south", 8 + Z_HA + 0.004), ("north", 8 - Z_HA - 0.004)):
            els.append(bar(f"hamon{i}_{face[0]}", "hamon", p0, p1, e - EDGE_W, s - JI_W, z, z, glow=10,
                           faces=(face,)))
    # kissaki: the edge sweeps up to meet the spine line at the point
    s, e = widths(Y_KISSAKI)
    spine_dx = (centre(Y_KISSAKI) - centre(Y_KISSAKI - 0.5)) / 0.5
    tip = (centre(Y_KISSAKI) - s + spine_dx * (Y_TIP - Y_KISSAKI), Y_TIP)
    e0 = (centre(Y_KISSAKI) + e, Y_KISSAKI - 0.04)
    taper(els, "kissaki", "ha", e0, tip, 7, Z_HA, EDGE_W, 2.0)
    taper(els, "kissaki_edge", "edge", e0, tip, 7, Z_EDGE, 0.0, EDGE_W, glow=15)
    els.append(El("habaki", "habaki", (centre(Y_HABAKI) - 0.72, Y_HABAKI, 7.68),
                  (centre(Y_HABAKI) + 0.9, Y_BLADE + 0.05, 8.32)))
    return els


def saya(els):
    """The scabbard over the blade, following its curve, with its mouth, bands and end cap."""
    y_end = Y_TIP + 0.35
    ys = [Y_HABAKI + (y_end - Y_HABAKI) * i / SEGMENTS for i in range(SEGMENTS + 1)]
    for i in range(SEGMENTS):
        y0, y1 = ys[i] - (0.04 if i else 0), ys[i + 1] + 0.04
        p0, p1 = (centre(y0), y0), (centre(y1), y1)
        s, e = widths((y0 + y1) / 2)
        els.append(bar(f"saya{i}", "saya", p0, p1, e + 0.2, s + 0.2, 7.58, 8.42))
    for name, y0, y1, mat, glow in (("koiguchi", Y_HABAKI, Y_HABAKI + 0.6, "gun", 0),
                                    ("sageo", 6.5, 7.4, "sageo", 0),
                                    ("band0", 9.6, 9.95, "band", 12), ("band1", 13.9, 14.25, "band", 12),
                                    ("band2", 18.6, 18.95, "band", 12),
                                    ("kojiri", y_end - 0.75, y_end, "gun", 0)):
        p0, p1 = (centre(y0), y0), (centre(y1), y1)
        s, e = widths((y0 + y1) / 2)
        els.append(bar(name, mat, p0, p1, e + 0.26, s + 0.26, 7.52, 8.48, glow=glow))
    p = (centre(y_end), y_end)
    els.append(bar("kojiri_core", "nucleus", (p[0] - 0.05, p[1]), (p[0] - 0.05, p[1] + 0.18), 0.3, 0.3,
                   7.75, 8.25, glow=15))
    return els


# ------------------------------------------------------------------ painting
def atom(x, z, r=1.25):
    """An atom (three orbits round a nucleus) on the tsuba faces, centred on (8, 8)."""
    dx, dz = x - 8.0, z - 8.0
    if math.hypot(dx, dz) < 0.22:
        return 2
    for ang in (0, 60, 120):
        a = math.radians(ang)
        u = dx * math.cos(a) + dz * math.sin(a)
        v = -dx * math.sin(a) + dz * math.cos(a)
        k = (u / r) ** 2 + (v / (r * 0.38)) ** 2
        if abs(k - 1.0) < 0.22:
            return 1
    return 0


def shader(c):
    p, m = c.p, c.mat
    g = grain(p, 7, PPU)
    flat = c.face in ("north", "south")
    if m == "gun":
        k = 2 + (1 if noise(p, 0.7, 3) > 0.6 else 0)
        if c.side and c.h > 1 and c.j == 0:
            k = 4
        elif c.side and c.h > 1 and c.j == c.h - 1:
            k = 1
        return GUN[k]
    if m == "nucleus":
        return PLASMA[3] if c.u + c.v < 1.0 else PLASMA[2]
    if m == "menuki":
        return PLASMA[3] if (c.i + c.j) % 3 == 0 else PLASMA[1]
    if m == "ito":
        if not c.side:
            return ITO[1]
        u = c.u * (4 if c.face in ("north", "south") else 4)
        y = (p[1] - Y_TSUKA) * PPU
        a, b = (y + u) % 8, (y - u) % 8
        if a < 2.8 or b < 2.8:  # the two cords crossing leave little diamonds of ray skin
            return ITO[3] if (a < 0.9 or b < 0.9) else ITO[2] if (a < 1.9 or b < 1.9) else ITO[1]
        if a < 3.5 or b < 3.5:
            return ITO[0]
        return PEARL[2] if g > 0.3 else PEARL[1]
    if m in ("tsuba", "ring"):
        if m == "ring":
            return PLASMA[2] if c.face in ("up", "down") or g > 0.5 else PLASMA[1]
        if c.face in ("up", "down"):
            k = atom(p[0], p[2])
            if k == 2:
                return PLASMA[3]
            if k == 1:
                return PLASMA[1]
            return GUN[2] if noise(p, 0.5, 11) > 0.55 else GUN[1]
        return GUN[3] if c.j == 0 else GUN[1]
    if m == "habaki":
        if c.face in ("up", "down"):
            return SILVER[1]
        return SILVER[3] if c.j == 0 else SILVER[2] if (c.i + c.j) % 4 else SILVER[1]
    if m == "ji":
        if not flat:
            return VOID[4] if c.face in ("west", "east") else VOID[3]
        k = 1 + (1 if noise(p, 1.2, 5) > 0.55 else 0)
        if g > 0.975:
            return PEARL[3] if grain(p, 9, PPU) > 0.5 else PLASMA[2]
        if abs(across(p) - (widths(p[1])[0] - JI_W) - 0.04) < 0.08:
            return VOID[5]  # the ridge line catches the light
        return VOID[k]
    if m == "ha":
        if not flat:
            return NIE[1]
        a = across(p)
        if a < hamon(p[1]):  # the tempered steel, misty and crystalline
            return NIE[2] if g > 0.35 else NIE[1] if g > 0.1 else NIE[3]
        if g > 0.97:
            return PLASMA[2]
        return VOID[2] if noise(p, 1.0, 6) > 0.5 else VOID[3]
    if m == "edge":
        a = across(p)
        s, e = widths(p[1])
        if not flat:
            return PLASMA[3]
        return PLASMA[3] if a < -e + 0.12 else PLASMA[2] if g > 0.25 else PLASMA[1]
    if m == "groove":
        s, _ = widths(p[1])
        d = abs(across(p) - (s - 0.2))
        if d < 0.11 and p[1] < Y_KISSAKI - 1.2:
            return VIOLET[3] if d < 0.05 and g > 0.6 else VIOLET[2]
        return CLEAR
    if m == "hamon":
        d = abs(across(p) - hamon(p[1]))
        return PLASMA[2] if d < 0.1 else CLEAR
    if m == "saya":
        if not flat:
            return SAYA[1] if c.face in ("east", "down") else SAYA[2]
        a = across(p)
        s, e = widths(p[1])
        if a > s - 0.05:
            return SAYA[3]  # gloss along the back
        if a < -e + 0.1:
            return SAYA[1]
        return SAYA[2] if g > 0.04 else SAYA[3]
    if m == "sageo":
        k = (p[1] * PPU + c.u * 3) % 4
        return ITO[3] if k < 1 else ITO[2] if k < 2.5 else ITO[1]
    if m == "band":
        return PLASMA[2] if c.face in ("north", "south") and (c.i + c.j) % 2 == 0 else PLASMA[1]
    raise ValueError(m)


# ------------------------------------------------------------------ mirror (edge to -X)
SWAP = {"east": "west", "west": "east"}


def mirror(els):
    """The same elements reflected in x = 8 (a reflection turns Y and Z rotations the other way)."""
    out = []
    for e in els:
        rot = None
        if e.rot:
            axis, ang, o = e.rot
            rot = (axis, ang if axis == "x" else -ang, (16 - o[0], o[1], o[2]))
        out.append(El(e.name, e.mat, (16 - e.t[0], e.f[1], e.f[2]), (16 - e.f[0], e.t[1], e.t[2]), rot=rot,
                      glow=e.glow, faces=tuple(SWAP.get(f, f) for f in e.faces), shade=e.shade, **e.data))
    return out


def mirrored(c):
    """Paints the mirrored model as the shader painted the original (the shader's maths is in +X edge space)."""
    c.p = (16 - c.p[0], c.p[1], c.p[2])
    c.face = SWAP.get(c.face, c.face)
    return shader(c)


# ------------------------------------------------------------------ display
def display(els):
    """Vanilla's handheld transforms turned by Z -45 (see the docstring); GUI/ground/fixed centred."""
    r = math.radians(-45)
    pts = []
    for e in els:
        for x in (e.f[0], e.t[0]):
            for y in (e.f[1], e.t[1]):
                for z in (e.f[2], e.t[2]):
                    q = e.world((x, y, z))
                    dx, dy = q[0] - 8, q[1] - 8
                    pts.append((dx * math.cos(r) - dy * math.sin(r), dx * math.sin(r) + dy * math.cos(r)))
    ox = (min(q[0] for q in pts) + max(q[0] for q in pts)) / 2
    oy = (min(q[1] for q in pts) + max(q[1] for q in pts)) / 2

    def centred(rot_y, scale, base=(0.0, 0.0)):
        """Moves the turned model's middle to the slot's: Y 180 (fixed) mirrors X."""
        x = ox * scale if rot_y else -ox * scale
        return [round(base[0] + x, 2), round(base[1] - oy * scale, 2), 0]

    return {
        "thirdperson_righthand": {"rotation": [0, -90, 10], "translation": [0, 4, 0.5], "scale": [0.85, 0.85, 0.85]},
        "thirdperson_lefthand": {"rotation": [0, 90, -10], "translation": [0, 4, 0.5], "scale": [0.85, 0.85, 0.85]},
        "firstperson_righthand": {"rotation": [0, -90, -20], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
        "firstperson_lefthand": {"rotation": [0, 90, 20], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
        "ground": {"rotation": [0, 0, -45], "translation": centred(0, 0.5, (0, 2)), "scale": [0.5, 0.5, 0.5]},
        "gui": {"rotation": [0, 0, -45], "translation": centred(0, 0.7), "scale": [0.7, 0.7, 0.7]},
        "fixed": {"rotation": [0, 180, -45], "translation": centred(180, 0.78), "scale": [0.78, 0.78, 0.78]},
    }


def main():
    drawn = mirror(blade(hilt([])))
    atlas, uv, size = build(drawn, mirrored, PPU)
    disp = display(drawn)
    model = write(NAME, drawn, atlas, uv, size, disp, item_def=False)
    print(f"{NAME}: {len(drawn)} elements, atlas {size}x{size}")
    sheathed = mirror(saya(hilt([])))
    atlas2, uv2, size2 = build(sheathed, mirrored, PPU)
    model2 = write(NAME + "_sheathed", sheathed, atlas2, uv2, size2, disp, item_def=False)
    print(f"{NAME}_sheathed: {len(sheathed)} elements, atlas {size2}x{size2}")
    write_json(os.path.join(ASSETS, "items", NAME + ".json"), {"model": {
        "type": "minecraft:select",
        "property": "minecraft:display_context",
        "cases": [{"when": ["fixed", "none"], "model": {"type": "minecraft:model", "model": f"betterpvp:item/{NAME}_sheathed"}}],
        "fallback": {"type": "minecraft:model", "model": f"betterpvp:item/{NAME}"},
    }}, indent=2)
    if len(sys.argv) > 1:
        preview(model, atlas, sys.argv[1], NAME)
        root, ext = os.path.splitext(sys.argv[1])
        preview(model2, atlas2, root + "_sheathed" + ext, NAME + "_sheathed")


if __name__ == "__main__":
    main()
