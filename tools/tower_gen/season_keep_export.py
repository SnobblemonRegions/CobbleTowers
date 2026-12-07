"""Exports the Records Hall's Season Keep (owner, 30 Nov 2026), the chest that holds the season track: concept B, a little castle, drawn
cartoonish ("It needs to look more cartoonish"): squat and chunky, fat turrets under big curved witch-hat roofs whose tips bend outward,
each roof in one tower's colour with that tower's crystal on its tip (lit once the player has cleared a full cycle there), a big arched wooden
door with the season gem over it, glowing windows, and a puffy blue roof for a lid that lifts off when a player walks up to show a hoard of
coin heaped above the walls.

The cartoon look comes from the shapes first (few, big, exaggerated parts) and then the paint: flat, saturated colours in three clean tones,
a light lip and a dark line where a cartoon would ink one, and no fine texture noise.

Frames, in 1/16 block: the keep's foot is the middle of its underside, +z its front (toward the hall's door), y up. Every model here is drawn
in that frame moved by SHIFT, so the mod puts each display at the foot plus 1.5 blocks up, and the lid lifts by moving its display. The crystals
are centred on themselves; CRYSTALS says where each sits (SeasonChestModels.CRYSTALS must match: the export prints them).

Textures are 32 x 32 a material, so a texel is 1/32 block. Every element is cut on the 16-unit grid, so a face's texels are its coordinates
(mod 16) times two, and shingle rows line up across neighbouring boxes.

Written:
  models/season_chest/keep_body.json, keep_body_glow.json   the still keep, drawn lit and full bright
  models/season_chest/keep_lid.json, keep_lid_glow.json     the roof, the lid
  models/season_chest/keep_hoard.json                       the treasure inside, shown while the lid is up (full bright)
  models/season_chest/crystal_<tower>_on.json / _off.json   each turret's crystal
  textures/item/season_keep.png                             their atlas
  models/season_chest/inlay.json, locked.json, claimed.json and their textures, as before (season_chest_export.py)

    py -3.12 tools/tower_gen/season_keep_export.py [--preview out.png]

Blockbench owns the models now (owner's Blockbench detailing pass, 30 Nov 2026). Every model and the atlas listed above is written from
tools/tower_gen/season_keep/season_keep.bbmodel by season_keep/export.js, so this script no longer writes them: run as it is, it only
prints its constants and draws the preview. Its geometry is still the seed (season_keep/seed_parts.py reads it) and its paint makes the
material tiles bake.js samples. Pass --overwrite-blockbench-models only to throw the Blockbench work away and go back to the generator's models.
"""
from __future__ import annotations

import colorsys
import math
import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import gate_altar as GA  # noqa: E402
from altar_export import split, local, write  # noqa: E402

ROOT = HERE.parents[1]
MODELS = ROOT / "src/main/resources/assets/cobbletowers/models/season_chest"
TEXTURE = ROOT / "src/main/resources/assets/cobbletowers/textures/item/season_keep.png"
TEX_ID = "cobbletowers:item/season_keep"
SHIFT = (8, -16, 8)                    # the foot at model (8, -16, 8): the mod lifts each display 1.5 blocks
TILE = 32
TOWERS = ("neutral", "rootvale", "tideforge", "duskvale")
TOWER_COLOUR = {"neutral": "#f2b52e", "rootvale": "#4fc248", "tideforge": "#27b9c9", "duskvale": "#8b58db"}
CRYSTAL_COLOUR = {"neutral": "#fff0a0", "rootvale": "#9dff7e", "tideforge": "#86f6ff", "duskvale": "#e1adff"}

# ---- the plan (1/16 block)
TX, TZ = 15.0, 11.0                    # turret centres at (+-TX, +-TZ)
TR = 5.6                               # turret radius: fat
PLINTH_TOP = 4.0
WALL_TOP = 14.5                        # squat curtain walls
FRONT_OUT, SIDE_OUT = 13.5, 17.5       # the walls' outer faces
WALL_T = 3.0
TURRET_TOP = 20.5                      # where the witch hats start
HAT_R, HAT_H, HAT_STEPS = 7.6, 14.0, 14
COURT_FLOOR = 11.5
# which turret is which tower: front left, front right, back left, back right (as a player at the door sees it)
TURRETS = {"neutral": (-1, 1), "rootvale": (1, 1), "tideforge": (-1, -1), "duskvale": (1, -1)}
LID_LIFT = 1.0                         # blocks the lid rises when a player walks up
# the crane (owner, 30 Nov 2026: "a cartoonish crane open the lid"): a wooden mast behind the keep, a jib over the roof, a pulley at the jib's
# tip, a rope down to a gold hook through a ring on the roof's crown, and a winch wheel on the mast that turns as the rope hauls the roof up
GEM_TOP = WALL_TOP + 2.4 + 9.3 + 3.4          # the top of the roof's crown gem
HOOK_TOP = GEM_TOP + 3.0                   # where the rope meets the hook, the roof down
MAST_Z = -15.8                             # the cabin and mast stand on the plinth between the back wall and the plinth's edge
PULLEY_Y = 54.0                            # the bottom of the pulley at the jib's tip, over the roof's middle
WHEEL_AT = (3.4, 7.6, MAST_Z)              # the winch wheel's middle, on the cabin's +x side
CRANE_CUT = 44.0                           # the crane is two models (an item model is at most 48 units tall), cut here
SHIFT_LO = (8, -18, 8)                     # crane below the cut: y 2.5..44 -> -15.5..26, its display at the foot + 26/16
SHIFT_HI = (8, -60, 8)                     # above the cut: y 44..64 -> -16..4, its display at the foot + 68/16
CRYSTAL_SCALE = 1.35


def mat(kind, rgb, glow=False):
    return {"kind": kind, "rgb": rgb, "glow": glow}


MATS = {
    "plaster": mat("plaster", "#f4e2bd"), "plaster_dk": mat("plaster", "#dcc193"), "cobble": mat("cobble", "#9890b0"),
    "cobble_dk": mat("cobble", "#7a7394"), "gold": mat("gold", "#ffc832"), "wood": mat("wood", "#9a5a2c"), "wood_dk": mat("wood", "#6e3d1d"),
    "lid": mat("roof", "#4067e6"), "inside": mat("flat", "#2a1a10"), "iron": mat("flat", "#5a5372"),
    "gem_season": mat("crystal", "#cf8cff", True), "window": mat("window", "#ffd25e", True), "light": mat("glow", "#fff1c2", True),
    "coin": mat("coins", "#ffc22e", True), "coin_rim": mat("coinrim", "#ffc22e", True),
    "coin_face": mat("coinface", "#ffcf3e", True), "gem_hoard": mat("crystal", "#6fe6ff", True), "gem_hoard2": mat("crystal", "#ff7fb2", True),
    "gem_hoard3": mat("crystal", "#8dff8a", True), "rope": mat("rope", "#c99a5b"), "flag": mat("cloth", "#cf8cff"),
}
for _t in TOWERS:
    MATS[f"roof_{_t}"] = mat("roof", TOWER_COLOUR[_t])
    MATS[f"band_{_t}"] = mat("flat", TOWER_COLOUR[_t])
    MATS[f"cloth_{_t}"] = mat("cloth", TOWER_COLOUR[_t])
    MATS[f"crystal_{_t}"] = mat("crystal", CRYSTAL_COLOUR[_t], True)
    MATS[f"dull_{_t}"] = mat("crystal", "#" + "".join(f"{int(c * 255):02x}" for c in colorsys.hls_to_rgb(
        colorsys.rgb_to_hls(*GA.hexrgb(CRYSTAL_COLOUR[_t]))[0], 0.5, 0.18)))


# ---------------------------------------------------------------------------------------------------------------------------------------
# geometry. A part is (lo, hi, material, rot) where rot = (angle, axis, origin) is Minecraft's own element rotation, ("own", origin) for an
# unturned part whose texels count from `origin` (so a coin face drawn in the tile lands centred on it), or None.

def box(lo, hi, m, rot=None):
    lo, hi = tuple(map(float, lo)), tuple(map(float, hi))
    return (tuple(min(a, b) for a, b in zip(lo, hi)), tuple(max(a, b) for a, b in zip(lo, hi)), m, rot)


def blob(cx, cz, r, y0, y1, m, dx=0.0, dz=0.0):
    """A round-ish column: three boxes (a long one each way and a square between), so its corners read as a curve."""
    k = r * 0.5
    c = r * 0.82
    cx, cz = cx + dx, cz + dz
    return [box((cx - r, y0, cz - k), (cx + r, y1, cz + k), m), box((cx - k, y0, cz - r), (cx + k, y1, cz + r), m),
            box((cx - c, y0, cz - c), (cx + c, y1, cz + c), m)]


def rounded(x0, x1, z0, z1, y0, y1, m, cut):
    """A slab with its corners cut back, so it reads soft."""
    return [box((x0 + cut, y0, z0), (x1 - cut, y1, z1), m), box((x0, y0, z0 + cut), (x1, y1, z1 - cut), m),
            box((x0 + cut * 0.4, y0, z0 + cut * 0.4), (x1 - cut * 0.4, y1, z1 - cut * 0.4), m)]


def on_face(cx, cz, nx, nz, r, w, y0, y1, depth, m, along=0.0):
    """A flat thing on a face that looks along (nx, nz): centred at (cx, cz) pushed out r, slid `along` the face, w wide, depth proud."""
    if nx:
        x = cx + nx * r
        return box((x, y0, cz + along - w / 2), (x + nx * depth, y1, cz + along + w / 2), m)
    z = cz + nz * r
    return box((cx + along - w / 2, y0, z), (cx + along + w / 2, y1, z + nz * depth), m)


def arch_window(cx, cz, nx, nz, r, y0, w=1.8, h=2.6, along=0.0):
    """A glowing window with a rounded head and a chunky sill and surround."""
    return [on_face(cx, cz, nx, nz, r, w + 1.2, y0 - 0.7, y0 + h + 0.4, 0.35, "plaster_dk", along),
            on_face(cx, cz, nx, nz, r, w + 0.4, y0 + h + 0.4, y0 + h + 1.0, 0.35, "plaster_dk", along),
            on_face(cx, cz, nx, nz, r + 0.35, w, y0, y0 + h, 0.05, "window", along),
            on_face(cx, cz, nx, nz, r + 0.35, w - 0.7, y0 + h, y0 + h + 0.6, 0.05, "window", along),
            on_face(cx, cz, nx, nz, r + 0.35, 0.3, y0, y0 + h + 0.5, 0.15, "wood_dk", along),
            on_face(cx, cz, nx, nz, r, w + 1.8, y0 - 1.2, y0 - 0.6, 0.8, "plaster", along)]


def plinth() -> list:
    els = rounded(-23, 23, -18.5, 18.5, 0, 2.5, "cobble_dk", 3.0) + rounded(-21, 21, -16.5, 16.5, 2.5, PLINTH_TOP, "cobble", 2.6)
    # chunky steps up to the door
    els += [box((-6, 0, 18.5), (6, 1.4, 21.5), "cobble"), box((-5.5, 1.4, 16.5), (5.5, 2.8, 19.5), "cobble"),
            box((-5.0, 2.8, 16.5), (5.0, PLINTH_TOP, 18.0), "cobble")]
    return els


def wall_run(axis, fixed, a0, a1, out):
    """A squat curtain wall along `axis` with its outer face at `fixed` facing `out`: a darker skirt, a lip, and three or four big merlons."""
    def b(p0, p1, q0, q1, y0, y1, m):
        lo_q, hi_q = sorted((fixed + out * q0, fixed + out * q1))
        return box((p0, y0, lo_q), (p1, y1, hi_q), m) if axis == "x" else box((lo_q, y0, p0), (hi_q, y1, p1), m)
    els = [b(a0, a1, -WALL_T, 0, PLINTH_TOP, WALL_TOP, "plaster"), b(a0, a1, -WALL_T, 0.7, PLINTH_TOP, PLINTH_TOP + 2.2, "plaster_dk"),
           b(a0, a1, -WALL_T - 0.3, 0.9, WALL_TOP, WALL_TOP + 1.2, "plaster_dk")]
    n = max(2, int(round((a1 - a0) / 5.0)))
    span = (a1 - a0) / n
    for i in range(n):
        c = a0 + (i + 0.5) * span
        els += [b(c - 1.7, c + 1.7, -1.4, 0.9, WALL_TOP + 1.2, WALL_TOP + 3.6, "plaster"),
                b(c - 1.2, c + 1.2, -1.4, 0.9, WALL_TOP + 3.6, WALL_TOP + 4.2, "plaster")]          # a soft, stepped top
    return els


def walls() -> list:
    x_in, z_in = SIDE_OUT - WALL_T, FRONT_OUT - WALL_T
    els = [box((-x_in, PLINTH_TOP, -z_in), (x_in, COURT_FLOOR, z_in), "plaster_dk"),
           box((-x_in, COURT_FLOOR, -z_in), (x_in, COURT_FLOOR + 0.05, z_in), "inside")]
    t0 = TX - TR + 0.8
    els += wall_run("x", FRONT_OUT, -t0, -6.8, 1) + wall_run("x", FRONT_OUT, 6.8, t0, 1)
    els += wall_run("x", -FRONT_OUT, -t0, t0, -1)
    z0 = TZ - TR + 0.8
    els += wall_run("z", -SIDE_OUT, -z0, z0, -1) + wall_run("z", SIDE_OUT, -z0, z0, 1)
    for sx in (-1, 1):                                                           # a round window on each side, a pair on the back
        els += arch_window(sx * SIDE_OUT, 0, sx, 0, 0, 7.4, 2.2, 3.0)
    for x in (-4.5, 4.5):
        els += arch_window(0, -FRONT_OUT, 0, -1, 0, 7.4, 2.0, 2.8, along=x)
    return els


def hat(tower, cx, cz, bend):
    """A witch hat: a wide flared brim, a curved cone (steep at the top, flaring at the foot), its last steps bending outward, a gold ball.
    Returns the parts and where the tip's ball sits."""
    els = blob(cx, cz, HAT_R + 0.4, TURRET_TOP, TURRET_TOP + 0.9, f"roof_{tower}")
    h = HAT_H / HAT_STEPS
    y = TURRET_TOP + 0.9
    dx = dz = 0.0
    for i in range(HAT_STEPS):
        t = (i + 1) / HAT_STEPS
        r = 0.55 + (HAT_R - 0.55) * (1 - t) ** 1.7
        if i >= HAT_STEPS - 5:                                                    # the tip flops outward, more each step
            k = (i - (HAT_STEPS - 6)) ** 1.5 * 0.22
            dx, dz = bend[0] * k, bend[1] * k
        els += blob(cx, cz, r, y, y + h, f"roof_{tower}", dx, dz)
        y += h
    tip = (cx + dx, y, cz + dz)
    els += [box((tip[0] - 0.8, y, tip[2] - 0.8), (tip[0] + 0.8, y + 1.6, tip[2] + 0.8), "gold"),
            box((tip[0] - 0.55, y - 0.25, tip[2] - 1.05), (tip[0] + 0.55, y + 1.85, tip[2] + 1.05), "gold"),
            box((tip[0] - 1.05, y - 0.25, tip[2] - 0.55), (tip[0] + 1.05, y + 1.85, tip[2] + 0.55), "gold")]
    return els, (tip[0], y + 1.85, tip[2])


CRYSTALS: dict[str, tuple[float, float, float]] = {}


def turret(tower, sx, sz) -> list:
    cx, cz = sx * TX, sz * TZ
    els = blob(cx, cz, TR, PLINTH_TOP, TURRET_TOP, "plaster")
    els += blob(cx, cz, TR + 0.8, PLINTH_TOP, PLINTH_TOP + 2.2, "plaster_dk")                     # a fat foot
    els += blob(cx, cz, TR + 0.55, 15.6, 17.0, f"band_{tower}")                                 # a band in the tower's colour
    els += blob(cx, cz, TR + 0.9, TURRET_TOP - 1.4, TURRET_TOP, "plaster_dk")                   # the lip under the hat
    n = (sx / math.hypot(sx, sz), sz / math.hypot(sx, sz))
    parts, top = hat(tower, cx, cz, (n[0], n[1]))
    els += parts
    CRYSTALS[tower] = (top[0], top[1] + 3.6 * CRYSTAL_SCALE * 0.62 + 0.3, top[2])
    # windows on both outer faces, and the tower's banner on the face a player sees first
    els += arch_window(cx, cz, sx, 0, TR, 10.2) + arch_window(cx, cz, 0, sz, TR, 10.2)
    face = (0, sz) if sz > 0 else (sx, 0)
    els += banner(tower, cx, cz, face, TR + 0.1)
    return els


def banner(tower, cx, cz, face, r) -> list:
    """A big pennant banner: a gold rod with knobs, the cloth tapering to a point in three steps, a gold trim line and the season gem."""
    nx, nz = face
    cloth = f"cloth_{tower}"
    els = [on_face(cx, cz, nx, nz, r, 4.8, 9.4, 10.0, 0.9, "gold"),
           on_face(cx, cz, nx, nz, r, 0.9, 9.2, 10.2, 1.2, "gold", -2.6), on_face(cx, cz, nx, nz, r, 0.9, 9.2, 10.2, 1.2, "gold", 2.6)]
    els += [on_face(cx, cz, nx, nz, r + 0.5, 4.0, 5.2, 9.4, 0.3, cloth), on_face(cx, cz, nx, nz, r + 0.5, 2.8, 4.0, 5.2, 0.3, cloth),
            on_face(cx, cz, nx, nz, r + 0.5, 1.4, 3.0, 4.0, 0.3, cloth),
            on_face(cx, cz, nx, nz, r + 0.8, 4.0, 8.3, 8.7, 0.12, "gold"),
            on_face(cx, cz, nx, nz, r + 0.8, 1.5, 5.6, 7.4, 0.2, "gem_season")]
    return els


def door() -> list:
    """The gatehouse: a chunky block pushed forward of the wall, three big merlons, and a big arched wooden door with gold straps, a ring
    knocker and the season gem set in the keystone."""
    g, front = 6.8, 16.2
    top = WALL_TOP + 2.5
    els = [box((-g, PLINTH_TOP, FRONT_OUT - WALL_T), (g, top, front), "plaster"),
           box((-g - 0.8, PLINTH_TOP, front - 2.5), (g + 0.8, PLINTH_TOP + 2.2, front + 0.7), "plaster_dk"),
           box((-g - 0.3, top, FRONT_OUT - WALL_T), (g + 0.3, top + 1.2, front + 0.9), "plaster_dk")]
    for x in (-4.6, 0.0, 4.6):
        els += [box((x - 1.7, top + 1.2, front - 1.6), (x + 1.7, top + 3.6, front + 0.9), "plaster"),
                box((x - 1.2, top + 3.6, front - 1.6), (x + 1.2, top + 4.2, front + 0.9), "plaster")]
    z = front
    # the arch surround: thick stones stepping round the head
    rings = ((-4.6, 4.6, PLINTH_TOP, 11.0), (-4.1, 4.1, 11.0, 12.4), (-3.4, 3.4, 12.4, 13.5), (-2.4, 2.4, 13.5, 14.3), (-1.3, 1.3, 14.3, 14.9))
    for x0, x1, y0, y1 in rings:
        els.append(box((x0, y0, z), (x1, y1, z + 0.6), "plaster_dk"))
    door_rows = ((-3.5, 3.5, PLINTH_TOP, 11.0), (-3.0, 3.0, 11.0, 12.4), (-2.3, 2.3, 12.4, 13.5), (-1.3, 1.3, 13.5, 14.2))
    for x0, x1, y0, y1 in door_rows:
        els.append(box((x0, y0, z + 0.6), (x1, y1, z + 0.75), "wood"))
    els += [box((-0.12, PLINTH_TOP, z + 0.6), (0.12, 14.2, z + 0.85), "wood_dk")]                    # the two leaves meet
    for y in (6.0, 9.6):                                                                            # gold straps with chunky studs
        els.append(box((-3.5, y - 0.4, z + 0.75), (3.5, y + 0.4, z + 0.95), "gold"))
        for x in (-2.6, -1.0, 1.0, 2.6):
            els.append(box((x - 0.35, y - 0.35, z + 0.95), (x + 0.35, y + 0.35, z + 1.25), "gold"))
    els += [box((-1.0, 7.0, z + 0.75), (-0.5, 8.6, z + 1.25), "gold"), box((0.5, 7.0, z + 0.75), (1.0, 8.6, z + 1.25), "gold"),
            box((-1.0, 6.6, z + 0.75), (1.0, 7.0, z + 1.25), "gold"), box((-0.3, 8.6, z + 0.75), (0.3, 9.2, z + 1.1), "gold")]
    els += [box((-2.0, 14.6, z + 0.2), (2.0, 17.8, z + 0.9), "gold"), box((-1.4, 15.2, z + 0.9), (1.4, 17.2, z + 1.6), "gem_season")]
    # two plump lanterns on brackets
    for sx in (-1, 1):
        x = sx * 5.6
        els += [box((x - 0.2, 12.6, z), (x + 0.2, 13.0, z + 1.6), "iron"), box((x - 0.9, 9.2, z + 0.7), (x + 0.9, 9.6, z + 2.3), "iron"),
                box((x - 0.75, 9.6, z + 0.85), (x + 0.75, 11.8, z + 2.15), "window"), box((x - 1.0, 11.8, z + 0.6), (x + 1.0, 12.5, z + 2.4), "iron"),
                box((x - 0.4, 12.5, z + 1.1), (x + 0.4, 13.0, z + 1.9), "iron")]
    return els


def body() -> list:
    CRYSTALS.clear()
    els = plinth() + walls() + door()
    for tower, (sx, sz) in TURRETS.items():
        els += turret(tower, sx, sz)
    return els


def lid() -> list:
    """A puffy royal-blue roof: a fat overhanging brim, five shrinking cushions of shingle, a cute round dormer, a gold crown on top."""
    els = rounded(-14.8, 14.8, -10.8, 10.8, WALL_TOP + 1.2, WALL_TOP + 2.4, "lid", 2.0)
    steps = ((13.6, 9.6, 2.0), (11.8, 8.0, 2.0), (9.6, 6.2, 1.9), (7.2, 4.4, 1.8), (4.6, 2.6, 1.6))
    y = WALL_TOP + 2.4
    for hx, hz, h in steps:
        els += rounded(-hx, hx, -hz, hz, y, y + h, "lid", min(hx, hz) * 0.3)
        y += h
    els += [box((-1.6, y, -1.6), (1.6, y + 1.0, 1.6), "gold")]                                     # a little crown
    for dx, dz in ((-1.3, -1.3), (1.3, -1.3), (-1.3, 1.3), (1.3, 1.3)):
        els.append(box((dx - 0.4, y + 1.0, dz - 0.4), (dx + 0.4, y + 2.0, dz + 0.4), "gold"))
    els += [box((-0.9, y + 1.0, -0.9), (0.9, y + 3.4, 0.9), "gem_season")]
    g = y + 3.4                                                                                     # the crane's ring and hook on the gem
    assert abs(g - GEM_TOP) < 1e-6, g
    els += [box((-1.1, g, -0.25), (-0.6, g + 1.5, 0.25), "gold"), box((0.6, g, -0.25), (1.1, g + 1.5, 0.25), "gold"),
            box((-1.1, g + 1.5, -0.25), (1.1, g + 1.9, 0.25), "gold"),
            box((-0.25, g + 1.2, -0.25), (0.25, HOOK_TOP, 0.25), "gold"), box((-0.25, g + 1.0, -0.25), (0.9, g + 1.3, 0.25), "gold"),
            box((0.6, g + 1.0, -0.25), (0.9, g + 1.6, 0.25), "gold")]
    for sz in (1, -1):                                                                              # a round dormer, front and back
        z0, z1 = sz * 5.5, sz * 9.0
        y0 = WALL_TOP + 3.2
        lo, hi = min(z0, z1), max(z0, z1)
        els += [box((-2.6, y0, lo), (2.6, y0 + 3.4, hi), "plaster"),
                box((-1.5, y0 + 0.7, z1), (1.5, y0 + 2.7, z1 + sz * 0.06), "window"),
                box((-0.9, y0 + 2.7, z1), (0.9, y0 + 3.1, z1 + sz * 0.06), "window"),
                box((-0.15, y0 + 0.7, z1), (0.15, y0 + 3.0, z1 + sz * 0.2), "wood_dk")]
        els += rounded(-3.3, 3.3, lo - 0.3, hi + 0.3, y0 + 3.4, y0 + 4.4, "lid", 0.9)
        els += rounded(-2.2, 2.2, lo, hi, y0 + 4.4, y0 + 5.2, "lid", 0.6)
    return els


COIN_R = 1.4                           # every coin's radius (1/16 block); a coin is one unit thick


def disc(cx, cz, y0, y1, m, own=False):
    """A coin (or a run of them) seen from above as a round-ish disc: three boxes. With `own`, the texels count from the disc's corner, so
    the coin face painted in the tile sits centred on it."""
    r, k, c = COIN_R, COIN_R * 0.5, COIN_R * 0.82
    rot = ("own", (cx - r, y0, cz - r)) if own else None
    return [box((cx - r, y0, cz - k), (cx + r, y1, cz + k), m, rot), box((cx - k, y0, cz - r), (cx + k, y1, cz + r), m, rot),
            box((cx - c, y0, cz - c), (cx + c, y1, cz + c), m, rot)]


def hoard() -> list:
    """What the lid uncovers (owner: "The gold should look more like stacked coins"): warm light round a bed of loose coin, and on it a crowd
    of coin stacks, tallest in the middle, each stack a few wobbling runs of coins (a light rim and a dark seam a coin) with a coin face on top;
    single coins lying flat and gems between them."""
    x_in, z_in = SIDE_OUT - WALL_T - 0.2, FRONT_OUT - WALL_T - 0.2
    base = 12.0                                                                  # coin rows sit on whole units, so the rim texture lines up
    els = [box((-x_in, COURT_FLOOR + 0.05, -z_in), (x_in, COURT_FLOOR + 0.3, z_in), "light")]
    els += rounded(-x_in + 1.0, x_in - 1.0, -z_in + 1.0, z_in - 1.0, COURT_FLOOR + 0.3, base, "coin", 2.0)
    rnd = random.Random(30)
    cols, rows = 8, 6
    for i in range(cols):
        for j in range(rows):
            cx = -12.3 + i * (24.6 / (cols - 1)) + rnd.uniform(-0.6, 0.6)
            cz = -8.0 + j * (16.0 / (rows - 1)) + rnd.uniform(-0.5, 0.5)
            d = min(1.0, math.hypot(cx / 13.5, cz / 9.5))
            k = rnd.random()
            if k < 0.10:                                                          # a gem tucked in
                gem = ("gem_hoard", "gem_hoard2", "gem_hoard3")[rnd.randrange(3)]
                els.append(box((cx - 0.8, base, cz - 0.8), (cx + 0.8, base + 1.8, cz + 0.8), gem, (45.0, "y", (cx, base, cz))))
                continue
            if k < 0.20:                                                          # a single coin lying flat
                els += disc(cx, cz, base, base + 1.0, "coin_rim") + disc(cx, cz, base + 1.0, base + 1.04, "coin_face", own=True)
                continue
            n = max(2, min(11, round(2 + 8.5 * (1 - d) ** 1.1 + rnd.uniform(-1.0, 1.5))))
            y = base
            mx, mz = cx, cz
            while n > 0:
                run = min(n, rnd.choice((2, 3, 3, 4)))
                els += disc(mx, mz, y, y + run, "coin_rim")
                y += run
                n -= run
                if n > 0:                                                         # the next run sits a little off
                    mx, mz = cx + rnd.uniform(-0.25, 0.25), cz + rnd.uniform(-0.25, 0.25)
            els += disc(mx, mz, y, y + 0.04, "coin_face", own=True)
    return els


def crane() -> list:
    """The crane, in the keep's frame: a cartoon derrick, not a post and beam (that reads as a gallows). A little winch cabin on the plinth
    behind the keep, with a window, a blue roof and a stone counterweight; a short mast on its roof; an angled lattice boom of two stepped
    rails with gold rungs reaching up and forward over the roof's middle; a gold head at its tip with the pulley under it and a pennant on top;
    and a backstay rope from the boom's head to the cabin. The winch wheel and the hanging rope are their own displays (wheel(), rope())."""
    mz = MAST_Z
    els = [box((-2.8, PLINTH_TOP, mz - 2.4), (2.8, 10.6, mz + 2.1), "wood"),                       # the cabin
           box((-3.0, PLINTH_TOP, mz - 2.6), (3.0, PLINTH_TOP + 1.0, mz + 2.3), "wood_dk"),
           box((-3.3, 10.6, mz - 2.9), (3.3, 11.4, mz + 2.6), "lid"), box((-2.6, 11.4, mz - 2.2), (2.6, 12.0, mz + 1.9), "lid"),
           box((-3.05, 6.6, mz - 1.0), (-2.8, 9.0, mz + 1.0), "window"), box((-3.15, 6.3, mz - 1.3), (-2.8, 6.6, mz + 1.3), "wood_dk"),
           box((-2.2, 2.5, -19.7), (2.2, 7.0, mz - 2.4), "cobble"), box((-2.4, 6.6, -19.9), (2.4, 7.2, mz - 2.4), "gold")]
    for y in (PLINTH_TOP + 1.0, 10.0):
        els.append(box((-2.95, y, mz - 2.55), (2.95, y + 0.5, mz + 2.25), "wood_dk"))
    els += [box((-1.0, 12.0, mz - 1.0), (1.0, 30.0, mz + 1.0), "wood")]                             # the mast
    for y in (17.0, 24.0):
        els.append(box((-1.3, y, mz - 1.3), (1.3, y + 0.8, mz + 1.3), "gold"))
    els.append(box((-1.4, 29.0, mz - 1.4), (1.4, 31.0, mz + 1.4), "gold"))                            # the boom's pivot
    n = 10                                                                                          # the boom: two stepped rails
    z0, y0, z1, y1 = mz + 0.8, 30.0, 0.4, 55.0
    for i in range(n):
        za, ya = z0 + (z1 - z0) * i / n, y0 + (y1 - y0) * i / n
        zb, yb = z0 + (z1 - z0) * (i + 1) / n, y0 + (y1 - y0) * (i + 1) / n
        for x0, x1 in ((-1.2, -0.45), (0.45, 1.2)):
            els.append(box((x0, ya, za - 0.4), (x1, yb + 0.6, zb + 0.4), "wood_dk"))
        if i % 2 == 1:
            els.append(box((-1.2, yb - 0.2, zb - 0.4), (1.2, yb + 0.4, zb + 0.3), "gold"))       # a rung
    els += [box((-1.4, 54.6, -0.6), (1.4, 57.0, 1.6), "gold"), box((-0.25, 57.0, 0.2), (0.25, 61.0, 0.7), "wood_dk"),
            box((-0.1, 59.0, 0.7), (0.1, 60.8, 3.4), "flag"), box((-0.1, 59.5, 3.4), (0.1, 60.3, 4.2), "flag"),
            box((-0.4, 61.0, 0.05), (0.4, 61.6, 0.85), "gold")]
    els += [box((-0.95, PULLEY_Y, -0.8), (-0.55, 54.8, 0.8), "gold"), box((0.55, PULLEY_Y, -0.8), (0.95, 54.8, 0.8), "gold"),
            box((-0.5, PULLEY_Y + 0.2, -0.7), (0.5, 54.7, 0.7), "iron")]                         # the pulley
    k = 14                                                                                          # the backstay, head to cabin
    for i in range(k):
        f = i / k
        z = -0.6 + (mz - 2.6 - -0.6) * f
        y = 56.0 + (11.0 - 56.0) * f
        els.append(box((-0.25, y - (45.0 / k) - 0.1, z - 0.3), (0.25, y + 0.1, z + 0.3), "rope"))
    els += [box((2.8, WHEEL_AT[1] - 0.5, mz - 0.5), (WHEEL_AT[0] - 0.3, WHEEL_AT[1] + 0.5, mz + 0.5), "iron")]   # the axle stub
    return els


def wheel() -> list:
    """The winch wheel, centred on itself, turning about x: a chunky rim, four spokes, a gold hub and a crank handle."""
    r, t = 2.2, 0.3
    els = [box((-t, r - 0.6, -1.0), (t, r, 1.0), "wood_dk"), box((-t, -r, -1.0), (t, -r + 0.6, 1.0), "wood_dk"),
           box((-t, -1.0, r - 0.6), (t, 1.0, r), "wood_dk"), box((-t, -1.0, -r), (t, 1.0, -r + 0.6), "wood_dk")]
    for sy in (-1, 1):
        for sz in (-1, 1):
            els.append(box((-t, min(sy * 0.9, sy * 1.7), min(sz * 0.9, sz * 1.7)), (t, max(sy * 0.9, sy * 1.7), max(sz * 0.9, sz * 1.7)), "wood_dk"))
    els += [box((-t + 0.05, -r + 0.5, -0.25), (t - 0.05, r - 0.5, 0.25), "wood"), box((-t + 0.05, -0.25, -r + 0.5), (t - 0.05, 0.25, r - 0.5), "wood"),
            box((-t - 0.15, -0.55, -0.55), (t + 0.15, 0.55, 0.55), "gold"),
            box((t, r - 0.5, -0.2), (t + 1.0, r - 0.1, 0.2), "iron"), box((t + 0.7, r - 0.5, -0.3), (t + 1.2, r + 0.6, 0.3), "gold")]
    return els


def rope() -> list:
    """The rope from the pulley to the hook: one block long, hanging from its display's origin; the mod stretches it to the hook."""
    return [box((-0.3, -16.0, -0.3), (0.3, 0.0, 0.3), "rope")]


def clip(parts, y0, y1) -> list:
    """The parts cut to y0 <= y < y1."""
    out = []
    for lo, hi, m, rot in parts:
        a, b = max(lo[1], y0), min(hi[1], y1)
        if b - a > 1e-6:
            out.append(((lo[0], a, lo[2]), (hi[0], b, hi[2]), m, rot))
    return out


def crystal(m) -> list:
    """A chunky cartoon crystal centred on itself: a fat body, a girdle turned 45 degrees, blunt points."""
    s = CRYSTAL_SCALE
    return [box((-1.0 * s, -2.2 * s, -1.0 * s), (1.0 * s, 1.8 * s, 1.0 * s), m),
            box((-1.35 * s, -1.0 * s, -1.35 * s), (1.35 * s, 0.9 * s, 1.35 * s), m, (45.0, "y", (0, 0, 0))),
            box((-0.55 * s, 1.8 * s, -0.55 * s), (0.55 * s, 2.7 * s, 0.55 * s), m),
            box((-0.55 * s, -2.8 * s, -0.55 * s), (0.55 * s, -2.2 * s, 0.55 * s), m)]


# ---------------------------------------------------------------------------------------------------------------------------------------
# paint: each material a 32 x 32 tile in a clean three-tone cartoon ramp (shade, body, light) plus an ink line; no dithered noise.

def paint(m: dict, seed: int) -> np.ndarray:
    rnd = random.Random(seed)
    base = GA.hexrgb(m["rgb"])
    ink = GA.shift(base, -2.4)
    tones = {0: ink, 1: GA.shift(base, -0.75), 2: base, 3: GA.shift(base, 0.6), 4: GA.shift(base, 1.15)}
    N = TILE
    t = np.full((N, N), 2, dtype=int)
    kind = m["kind"]
    if kind == "plaster":                     # smooth plaster with a few cartoon bricks peeking through, inked and lit
        bricks = [(3, 4), (18, 2), (9, 15), (24, 19), (2, 26), (15, 27)]
        for bx, by in bricks:
            w, h = 7, 4
            for y in range(by, by + h):
                for x in range(bx, bx + w):
                    xx, yy = x % N, y % N
                    if y in (by, by + h - 1) or x in (bx, bx + w - 1):
                        t[yy, xx] = 1
                    elif y == by + 1:
                        t[yy, xx] = 3
        for _ in range(5):
            t[rnd.randrange(N), rnd.randrange(N)] = 3
    elif kind == "cobble":                    # big round cobbles with dark gaps and a light top-left rim
        pts = [(rnd.uniform(0, N), rnd.uniform(0, N)) for _ in range(5)]
        for y in range(N):
            for x in range(N):
                ds = sorted((min(abs(x + 0.5 - px), N - abs(x + 0.5 - px)) ** 2 + min(abs(y + 0.5 - py), N - abs(y + 0.5 - py)) ** 2, i)
                            for i, (px, py) in enumerate(pts))
                edge = math.sqrt(ds[1][0]) - math.sqrt(ds[0][0])
                px, py = pts[ds[0][1]]
                if edge < 1.4:
                    t[y, x] = 1
                elif edge < 2.6 and (x + 0.5 - px) + (y + 0.5 - py) < 0:
                    t[y, x] = 3
                else:
                    t[y, x] = 2
    elif kind == "roof":                      # clean flat roof colour with a few light flecks: the steps themselves draw the bands
        for (fx, fy) in ((4, 5), (19, 3), (11, 13), (27, 17), (6, 22), (21, 27)):
            t[fy, fx] = t[fy, fx + 1] = 3
    elif kind == "shingle":                   # big round scallops: an ink curve at the bottom, a lit lip above it, shade at the top
        for y in range(N):
            for x in range(N):
                row = y // 8
                off = 4 if row % 2 else 0
                lx, ly = (x + off) % 8, y % 8
                d = math.hypot(lx - 3.5, (ly - 1.0) * 1.1)
                if d > 4.6:
                    t[y, x] = 1
                elif d > 3.9:
                    t[y, x] = 0
                elif d > 3.0 and ly > 3:
                    t[y, x] = 3
                else:
                    t[y, x] = 2
    elif kind == "gold":                      # bright gold: a light band, a shade band, a sparkle
        for y in range(N):
            ly = y % 16
            t[y, :] = 4 if ly in (1, 2) else 3 if ly in (3, 4, 5) else 1 if ly in (13, 14) else 2
        for sx, sy in ((6, 7), (22, 9), (13, 24)):
            t[sy, sx] = 4
            t[sy - 1, sx] = t[sy + 1, sx] = t[sy, sx - 1] = t[sy, sx + 1] = 3
    elif kind == "wood":                      # chunky planks with inked gaps and a single grain line each
        for y in range(N):
            for x in range(N):
                lx = x % 8
                t[y, x] = 0 if lx == 7 else 3 if lx == 0 else 1 if (lx == 4 and (y // 6) % 2 == 0) else 2
    elif kind == "cloth":                     # flat cloth with a soft fold
        for x in range(N):
            t[:, x] = 3 if x % 16 in (2, 3) else 1 if x % 16 in (12, 13) else 2
    elif kind == "crystal":                   # three big facets and a white glint
        for y in range(N):
            for x in range(N):
                t[y, x] = 3 if x + y < 22 else 2 if x + y < 40 else 1
                if x - y > 12:
                    t[y, x] = max(1, t[y, x] - 1)
        for gx, gy in ((7, 6), (8, 6), (7, 7), (8, 7), (9, 8)):
            t[gy, gx] = 4
    elif kind == "window":                    # warm glass, a bright corner
        for y in range(N):
            for x in range(N):
                t[y, x] = 4 if x + y < 14 else 3
    elif kind == "glow":
        t[:] = 3
        for y in range(N):
            for x in range(N):
                if math.hypot(x - 15.5, y - 15.5) < 9:
                    t[y, x] = 4
    elif kind == "rope":                      # twisted rope: diagonal strands, an inked groove between them
        for y in range(N):
            for x in range(N):
                k = (x + y) % 4
                t[y, x] = 1 if k == 0 else 3 if k == 1 else 2
    elif kind == "coinrim":                   # a coin's edge, one unit (two texel rows) a coin: a lit rim over a dark seam, milled notches
        for y in range(N):
            for x in range(N):
                t[y, x] = (2 if x % 4 == 0 else 3) if y % 2 == 0 else 1
    elif kind == "coinface":                  # a coin face centred where disc() puts it: an inked rim, a lit crescent, a stamped dot
        c = (1 + COIN_R) * 2
        rr = COIN_R * 2
        for y in range(N):
            for x in range(N):
                dx, dy = x + 0.5 - c, y + 0.5 - c
                dd = math.hypot(dx, dy)
                t[y, x] = 3 if dd > rr else 1 if dd > rr - 0.75 else 4 if dx + dy < -1.2 and dd > rr - 1.8 else 2 if dd < 0.9 else 3
    elif kind == "coins":                     # coins: round faces with a lit rim at the top and an ink line under
        t[:] = 1
        for _ in range(26):
            cx, cy, r = rnd.uniform(0, N), rnd.uniform(0, N), rnd.uniform(2.6, 3.8)
            for y in range(N):
                for x in range(N):
                    dx = min(abs(x + 0.5 - cx), N - abs(x + 0.5 - cx))
                    dy = (y + 0.5 - cy + N / 2) % N - N / 2
                    d = math.hypot(dx, dy)
                    if d < r:
                        t[y, x] = 1 if d > r - 0.7 and dy > 0 else 4 if d > r - 1.2 and dy < 0 else 2 if d > 1.2 else 3
    # flat: a plain body colour
    out = np.zeros((N, N, 3))
    for y in range(N):
        for x in range(N):
            out[y, x] = tones[int(t[y, x])]
    return np.clip(out, 0, 1)


class Atlas:
    """Materials packed 8 to a row as 32 x 32 tiles; UVs in Minecraft's 0..16 space over the whole image."""

    def __init__(self, materials: dict[str, dict]):
        self.names = sorted(materials)
        self.materials = materials
        cols = 8
        rows = (len(self.names) + cols - 1) // cols
        self.w, self.h = cols * TILE, rows * TILE
        self.img = Image.new("RGBA", (self.w, self.h), (0, 0, 0, 0))
        self.at = {}
        for i, name in enumerate(self.names):
            c, r = i % cols, i // cols
            tile = paint(materials[name], seed=sum(map(ord, name)) * 131)
            self.img.paste(Image.fromarray((tile * 255).astype(np.uint8)), (c * TILE, r * TILE))
            self.at[name] = (c * TILE, r * TILE)

    def uv(self, m, u0, v0, u1, v1):
        ox, oy = self.at[m]
        k = TILE / 16
        sx, sy = 16 / self.w, 16 / self.h
        return [round((ox + u0 * k) * sx, 5), round((oy + v0 * k) * sy, 5), round((ox + u1 * k) * sx, 5), round((oy + v1 * k) * sy, 5)]


def elements(parts, atlas: Atlas, shift) -> list[dict]:
    """Model elements for parts: cut on the 16-unit grid (a rotated part is kept whole: it is small and sits inside one cell)."""
    out = []
    for lo, hi, m, rot in parts:
        own = rot is not None and rot[0] == "own"
        pieces = [(list(lo), list(hi))] if rot else split(lo, hi)
        for a, b in pieces:
            if min(b[i] - a[i] for i in range(3)) <= 1e-6:
                continue
            if rot:   # kept whole, so it may straddle a cell edge: its texels count from a corner instead (else they run into the next tile)
                o = rot[1] if own else a
                (x0, x1), (y0, y1), (z0, z1) = ((1.0 + a[i] - o[i], 1.0 + b[i] - o[i]) for i in range(3))
                assert max(x1, y1, z1) <= 16, (m, a, b)
            else:
                (x0, x1), (y0, y1), (z0, z1) = (local(a[i], b[i]) for i in range(3))
            faces = {
                "north": atlas.uv(m, 16 - x1, 16 - y1, 16 - x0, 16 - y0), "south": atlas.uv(m, x0, 16 - y1, x1, 16 - y0),
                "west": atlas.uv(m, z0, 16 - y1, z1, 16 - y0), "east": atlas.uv(m, 16 - z1, 16 - y1, 16 - z0, 16 - y0),
                "up": atlas.uv(m, x0, z0, x1, z1), "down": atlas.uv(m, x0, 16 - z1, x1, 16 - z0),
            }
            frm = [round(a[i] + shift[i], 4) for i in range(3)]
            to = [round(b[i] + shift[i], 4) for i in range(3)]
            assert all(-16 <= v <= 32 for v in frm + to), (m, frm, to)
            e = {"from": frm, "to": to, "faces": {k: {"uv": v, "texture": "#t"} for k, v in faces.items()}}
            if rot and not own:
                ang, axis, origin = rot
                e["rotation"] = {"angle": ang, "axis": axis, "origin": [round(origin[i] + shift[i], 4) for i in range(3)]}
            out.append(e)
    return out


def model(els) -> dict:
    return {"textures": {"t": TEX_ID, "particle": TEX_ID}, "elements": els,
            "display": {"fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}}}


def split_glow(parts):
    lit = [p for p in parts if not MATS[p[2]]["glow"]]
    glow = [p for p in parts if MATS[p[2]]["glow"]]
    return lit, glow


def main(argv) -> int:
    if "--overwrite-blockbench-models" not in argv:
        body()
        print("season_keep_export: the models and atlas come from Blockbench now (season_keep/season_keep.bbmodel); nothing written.")
        for t, (x, y, z) in CRYSTALS.items():
            print(f"  crystal {t}: new Vec3({x / 16:.4f}, {y / 16:.4f}, {z / 16:.4f})")
        if "--preview" in argv:
            import keep_preview
            keep_preview.sheet(Path(argv[argv.index("--preview") + 1]))
        return 0
    atlas = Atlas(MATS)
    TEXTURE.parent.mkdir(parents=True, exist_ok=True)
    atlas.img.save(TEXTURE)
    counts = {}
    for name, parts in (("keep_body", body()), ("keep_lid", lid())):
        lit, glow = split_glow(parts)
        write(MODELS / f"{name}.json", model(elements(lit, atlas, SHIFT)))
        write(MODELS / f"{name}_glow.json", model(elements(glow, atlas, SHIFT)))
        counts[name] = (len(lit), len(glow))
    write(MODELS / "keep_hoard.json", model(elements(hoard(), atlas, SHIFT)))
    cr = crane()
    write(MODELS / "keep_crane_lo.json", model(elements(clip(cr, -99, CRANE_CUT), atlas, SHIFT_LO)))
    write(MODELS / "keep_crane_hi.json", model(elements(clip(cr, CRANE_CUT, 99), atlas, SHIFT_HI)))
    write(MODELS / "keep_crane_wheel.json", model(elements(wheel(), atlas, (8, 8, 8))))
    write(MODELS / "keep_crane_rope.json", model(elements(rope(), atlas, (8, 8, 8))))
    print(f"  crane: lo display at y {(8 - SHIFT_LO[1]) / 16}, hi at {(8 - SHIFT_HI[1]) / 16}, wheel at "
          f"({WHEEL_AT[0] / 16:.4f}, {WHEEL_AT[1] / 16:.4f}, {WHEEL_AT[2] / 16:.4f}), pulley y {PULLEY_Y / 16:.4f}, hook top {HOOK_TOP / 16:.4f}")
    for t in TOWERS:
        write(MODELS / f"crystal_{t}_on.json", model(elements(crystal(f"crystal_{t}"), atlas, (8, 8, 8))))
        write(MODELS / f"crystal_{t}_off.json", model(elements(crystal(f"dull_{t}"), atlas, (8, 8, 8))))
    print("season keep written:", counts)
    for t, (x, y, z) in CRYSTALS.items():                 # SeasonChestModels.CRYSTALS must say the same
        print(f"  crystal {t}: new Vec3({x / 16:.4f}, {y / 16:.4f}, {z / 16:.4f})")
    if "--preview" in argv:
        import keep_preview
        keep_preview.sheet(Path(argv[argv.index("--preview") + 1]))
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
