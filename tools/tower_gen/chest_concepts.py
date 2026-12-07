"""Concept sheet for a higher-detail Season Chest in the Records Hall (owner, 30 Nov 2026): the current chest beside three new ones, each
closed and open, drawn from the same kind of boxes an item model is made of.

Units are 1/16 block, the chest's foot at the origin, +z its front. Textures are drawn at 1/32 block a texel (twice the current chest's),
which is what a 32 x 32 tile per material in the atlas gives in game.

    py -3.12 tools/tower_gen/chest_concepts.py [out.png]
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
ROOT = HERE.parents[1]

# ---- materials: (rgb, kind). kind decides the texture and whether it is lit by the sun or glows.
MATS = {
    "walnut": ("#4a2c1a", "wood"), "walnut_hi": ("#6a4126", "wood"), "walnut_dk": ("#2e1a0f", "wood"),
    "gold": ("#e0b23a", "metal"), "gold_dk": ("#a87a22", "metal"), "brass": ("#c99a3a", "metal"),
    "inside": ("#170f0a", "flat"), "light": ("#fff1c0", "glow"), "coin": ("#ffd75a", "coinpile"),
    "gem_season": ("#c78bff", "gem"), "gem_gold": ("#ffd75a", "gem"),
    "ivory": ("#e4dccb", "stone"), "ivory_dk": ("#b9ae98", "stone"), "basalt": ("#2b2a33", "stone"), "basalt_hi": ("#3c3b46", "stone"),
    "roof_neutral": ("#d8b04a", "shingle"), "roof_rootvale": ("#4f8f3a", "shingle"), "roof_tideforge": ("#2f8f8a", "shingle"),
    "roof_duskvale": ("#6b4aa8", "shingle"),
    "gem_neutral": ("#fff0a8", "gem"), "gem_rootvale": ("#9cff7a", "gem"), "gem_tideforge": ("#7af0ff", "gem"), "gem_duskvale": ("#d49cff", "gem"),
    "obsidian": ("#1d1826", "stone"), "obsidian_hi": ("#2c2538", "stone"), "rune": ("#b98cff", "glow"), "chain": ("#c9a54a", "metal"),
    "star": ("#ffe27a", "gem"),
    # the current chest, as it is drawn today: flat colour, 1/16 texels
    "old_wood": ("#4a2f1c", "old"), "old_lid": ("#5a3a22", "old"), "old_band": ("#e0b23a", "old"), "old_foot": ("#b8902c", "old"),
    "old_inside": ("#140e0a", "old"), "old_crest": ("#ffd75a", "gem"),
}


def rgb(h):
    return np.array([int(h[i:i + 2], 16) for i in (1, 3, 5)], dtype=float)


def hash2(a, b, c):
    """A stable per-texel noise in 0..1."""
    v = np.sin(a * 12.9898 + b * 78.233 + c * 37.719) * 43758.5453
    return v - np.floor(v)


# ---- geometry helpers

def box(lo, hi, mat, xf=None):
    return (tuple(lo), tuple(hi), mat, xf)


def ring(x0, x1, y0, y1, z0, z1, t, mat, xf=None):
    return [box((x0, y0, z0), (x1, y1, z0 + t), mat, xf), box((x0, y0, z1 - t), (x1, y1, z1), mat, xf),
            box((x0, y0, z0 + t), (x0 + t, y1, z1 - t), mat, xf), box((x1 - t, y0, z0 + t), (x1, y1, z1 - t), mat, xf)]


def hinge(y, z, deg, lift=0.0):
    """Turns a part about the x axis through (y, z) by deg (the lid opening backwards), then lifts it."""
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)

    def f(p):
        py, pz = p[..., 1] - y, p[..., 2] - z
        out = p.copy()
        out[..., 1] = y + py * c + pz * s + lift
        out[..., 2] = z - py * s + pz * c
        return out
    return f


def shift(dx, dy, dz):
    def f(p):
        return p + np.array([dx, dy, dz])
    return f


def coins(x0, x1, z0, z1, y, n, seed, mat="coin"):
    rng = np.random.default_rng(seed)
    out = []
    for _ in range(n):
        cx, cz = rng.uniform(x0, x1), rng.uniform(z0, z1)
        h = rng.uniform(0.6, 2.4) * (1 - 0.6 * (abs(cx) / max(abs(x0), abs(x1))))
        out.append(box((cx - 1, y, cz - 1), (cx + 1, y + h, cz + 1), mat))
    return out


# ---- the current chest (season_chest_export.py, kept here so the sheet does not depend on the atlas code)

def current(open_deg):
    W, D, H = 15, 8, 13
    els = [box((-W, 2, -D), (W, 10, D), "old_wood")] + ring(-W, W, 10, H, -D, D, 1.5, "old_wood")
    els.append(box((-W + 1.5, 9.9, -D + 1.5), (W - 1.5, 10, D - 1.5), "old_inside"))
    els += ring(-W - 0.4, W + 0.4, 2, 3.5, -D - 0.4, D + 0.4, 0.4, "old_band")
    for sx in (-1, 1):
        x = sx * 10
        els += [box((x - 1, 3.5, D), (x + 1, H - 1.2, D + 0.4), "old_band")]
        for sz in (-1, 1):
            cx, cz = sx * (W - 0.5), sz * (D - 0.5)
            els.append(box((cx - 1, 3.5, cz - 1), (cx + 1, H - 1.2, cz + 1), "old_band"))
            els.append(box((cx - 1.8, 0, cz - 1.8), (cx + 1.8, 2, cz + 1.8), "old_foot"))
    els.append(box((-3, 6.5, D), (3, H - 1.2, D + 0.8), "old_band"))
    els.append(box((-1.6, 7.5, D + 0.8), (1.6, 10.7, D + 1.1), "old_crest"))
    if open_deg:
        els.append(box((-W + 1.6, 10.05, -D + 1.6), (W - 1.6, 10.3, D - 1.6), "light"))
    xf = hinge(H, -D, open_deg)
    lid = [box((-W, H, -D), (W, H + 3, D), "old_lid"), box((-W, H + 3, -D + 1), (W, H + 5, D - 1), "old_lid"),
           box((-W, H + 5, -D + 3), (W, H + 6.5, D - 3), "old_lid")]
    lid += ring(-W - 0.4, W + 0.4, H, H + 1.2, -D - 0.4, D + 0.4, 0.4, "old_band")
    for sx in (-1, 1):
        x = sx * 10
        lid += [box((x - 1, H, -D - 0.4), (x + 1, H + 3.3, D + 0.4), "old_band"), box((x - 1, H + 3, -D + 0.6), (x + 1, H + 5.3, D - 0.6), "old_band"),
                box((x - 1, H + 5, -D + 2.6), (x + 1, H + 6.8, D - 2.6), "old_band")]
    lid.append(box((-2.2, H - 2.5, D), (2.2, H + 1.5, D + 0.9), "old_band"))
    return els + [(lo, hi, m, xf) for lo, hi, m, _ in lid]


# ---- A: the Gilded Reliquary. The same idea grown up: carved walnut panels, a barrel lid in five steps, claw feet, studded rails, a
# season medallion for a lock, and a heap of coin inside.

def reliquary(open_deg):
    W, D = 21, 12
    B0, B1 = 5, 17                                   # the body's bottom and top
    els = []
    for sx in (-1, 1):                               # claw feet: a pad, a knuckle and three toes
        for sz in (-1, 1):
            cx, cz = sx * (W - 2), sz * (D - 2)
            els += [box((cx - 2.5, 0, cz - 2.5), (cx + 2.5, 1.2, cz + 2.5), "gold_dk"), box((cx - 2, 1.2, cz - 2), (cx + 2, 3.5, cz + 2), "gold"),
                    box((cx - 1.4, 3.5, cz - 1.4), (cx + 1.4, 5, cz + 1.4), "gold_dk")]
            for t in (-1.6, 0, 1.6):
                els.append(box((cx + t - 0.5, 0, cz + sz * 2.3), (cx + t + 0.5, 0.9, cz + sz * 3.2) if sz > 0 else (cx + t + 0.5, 0.9, cz + sz * 2.3 + 0.9), "gold"))
    els.append(box((-W - 1.2, 3.6, -D - 1.2), (W + 1.2, B0 + 0.6, D + 1.2), "walnut_dk"))          # the plinth moulding
    els += ring(-W - 1.4, W + 1.4, 4.6, 5.4, -D - 1.4, D + 1.4, 0.5, "gold")
    els.append(box((-W, B0, -D), (W, B1 - 3, D), "walnut"))
    els += ring(-W, W, B1 - 3, B1, -D, D, 1.5, "walnut")
    els.append(box((-W + 1.5, B1 - 3.1, -D + 1.5), (W - 1.5, B1 - 3, D - 1.5), "inside"))
    # the carved front and back: three framed panels each, stiles and rails standing proud of the walnut
    for zf, sgn in ((D, 1), (-D, -1)):
        def proud(x0, x1, y0, y1, mat, t=0.7):
            z0, z1 = (zf, zf + t) if sgn > 0 else (zf - t, zf)
            return box((x0, y0, z0), (x1, y1, z1), mat)
        for x in (-W, -8, 6, W - 2):
            els.append(proud(x, x + 2, B0, B1, "walnut_hi"))
        els += [proud(-W, W, B0, B0 + 1.6, "walnut_hi"), proud(-W, W, B1 - 1.6, B1, "walnut_hi")]
        for x in range(-W + 2, W - 1, 3):             # studs along both rails
            els += [proud(x - 0.45, x + 0.45, B0 + 0.4, B0 + 1.3, "gold", 1.1), proud(x - 0.45, x + 0.45, B1 - 1.3, B1 - 0.4, "gold", 1.1)]
        for cx in (-13.5, 13.5):                     # a gold rosette in each side panel
            els += [proud(cx - 1.8, cx + 1.8, 10.2, 11.8, "gold", 1.0), proud(cx - 0.8, cx + 0.8, 9.2, 12.8, "gold", 1.0),
                    proud(cx - 0.6, cx + 0.6, 10.4, 11.6, "gem_gold", 1.4)]
    for sx in (-1, 1):                               # the ends: one big panel and a carry handle
        x = sx * W
        x0, x1 = (x, x + 0.7) if sx > 0 else (x - 0.7, x)
        els += [box((x0, B0, -D), (x1, B1, -D + 2), "walnut_hi"), box((x0, B0, D - 2), (x1, B1, D), "walnut_hi"),
                box((x0, B0, -D), (x1, B0 + 1.6, D), "walnut_hi"), box((x0, B1 - 1.6, -D), (x1, B1, D), "walnut_hi")]
        hx0, hx1 = (x + 0.7, x + 1.6) if sx > 0 else (x - 1.6, x - 0.7)
        els += [box((hx0, 10, -4), (hx1, 11, 4), "gold"), box((x0, 9.5, -4.5), (x1 + (0.3 if sx > 0 else -0.3), 11.5, -3), "gold_dk"),
                box((x0, 9.5, 3), (x1 + (0.3 if sx > 0 else -0.3), 11.5, 4.5), "gold_dk")]
        for sz in (-1, 1):                           # corner caps, gold, wrapping the edge
            cz = sz * D
            els += [box((x - (1.8 if sx > 0 else -0.6) * 1, B0 - 0.4, cz - (1.8 if sz > 0 else -0.6)),
                        (x + (0.6 if sx > 0 else 1.8) * 1, B1 + 0.4, cz + (0.6 if sz > 0 else 1.8)), "gold")]
            els.append(box((x - 1.2, B0 + 5, cz - 1.2), (x + 1.2, B0 + 7, cz + 1.2), "gold_dk"))
    # the season medallion, the lock
    els += [box((-5, 6.6, D), (5, 16.4, D + 1.1), "gold"), box((-4, 7.4, D + 1.1), (4, 15.6, D + 1.5), "gold_dk"),
            box((-3, 8.4, D + 1.5), (3, 14.6, D + 1.9), "gold"), box((-2, 9.4, D + 1.9), (2, 13.6, D + 2.6), "gem_season"),
            box((-0.5, 7.8, D + 1.5), (0.5, 8.8, D + 1.7), "inside")]
    if open_deg:
        els.append(box((-W + 1.6, B1 - 2.9, -D + 1.6), (W - 1.6, B1 - 2.7, D - 1.6), "light"))
        els += coins(-W + 3, W - 3, -D + 3, D - 3, B1 - 2.7, 70, 7)
    # the barrel lid, hinged at the back top edge
    xf = hinge(B1, -D, open_deg)
    lid = []
    for y0, y1, ins in ((0, 3, 0), (3, 5.5, 1.5), (5.5, 7.5, 3.5), (7.5, 9, 6), (9, 10, 8.5)):
        lid.append(box((-W, B1 + y0, -D + ins), (W, B1 + y1, D - ins), "walnut"))
        for sx in (-1, 1):                           # gilt end caps on every step
            x = sx * W
            lid.append(box((x - 0.6 if sx > 0 else x, B1 + y0, -D + ins - 0.3), (x if sx > 0 else x + 0.6, B1 + y1, D - ins + 0.3), "gold_dk"))
        for x in (-13, 0, 13):                       # three bands over the top, stepping with it
            lid.append(box((x - 1.2, B1 + y0, -D + ins - 0.5), (x + 1.2, B1 + y1 + 0.3, D - ins + 0.5), "gold"))
    lid += ring(-W - 0.5, W + 0.5, B1, B1 + 1.4, -D - 0.5, D + 0.5, 0.6, "gold")
    lid += [box((-W + 2, B1 + 10, -1.2), (W - 2, B1 + 11.2, 1.2), "gold_dk")]                    # the crest ridge and its finials
    for x in (-14, 0, 14):
        lid += [box((x - 1.2, B1 + 11.2, -1.2), (x + 1.2, B1 + 12.6, 1.2), "gold"), box((x - 0.6, B1 + 12.6, -0.6), (x + 0.6, B1 + 14, 0.6), "gem_gold")]
    lid += [box((-3, B1 - 3.6, D + 0.6), (3, B1 + 2.4, D + 1.6), "gold"), box((-1.6, B1 - 2.8, D + 1.6), (1.6, B1 + 1.4, D + 2.0), "gold_dk")]
    return els + [(lo, hi, m, xf) for lo, hi, m, _ in lid]


# ---- B: the Four-Tower Coffer. A little keep: ivory walls, a turret at each corner roofed in one tower's colour with that tower's crystal on
# top (lit once the player has climbed it this season), a gate with a gilt portcullis as the lock, and a stepped roof for a lid that lifts.

def keep(open_deg):
    W, D = 18, 13
    els = [box((-W - 3, 0, -D - 3), (W + 3, 2.5, D + 3), "basalt"), box((-W - 2, 2.5, -D - 2), (W + 2, 4, D + 2), "basalt_hi")]
    els += ring(-W - 3.3, W + 3.3, 1.6, 2.4, -D - 3.3, D + 3.3, 0.4, "gold")
    els.append(box((-W + 3, 4, -D + 3), (W - 3, 14, D - 3), "ivory"))
    for zf in (D - 3, -D + 3):                       # wall courses: a darker band every few units
        for y in (7, 10.5):
            z0, z1 = (zf, zf + 0.4) if zf > 0 else (zf - 0.4, zf)
            els.append(box((-W + 3, y, z0), (W - 3, y + 0.6, z1), "ivory_dk"))
    els += ring(-W + 3, W - 3, 14, 17, -D + 3, D - 3, 1.5, "ivory")
    els.append(box((-W + 4.5, 13.9, -D + 4.5), (W - 4.5, 14, D - 4.5), "inside"))
    for x in range(-W + 6, W - 5, 4):                # merlons along the front and back walls
        for zf in (D - 3, -D + 3):
            z0, z1 = (zf - 1.5, zf) if zf > 0 else (zf, zf + 1.5)
            els.append(box((x - 1.2, 17, z0), (x + 1.2, 19, z1), "ivory"))
    towers = (("neutral", -1, 1), ("rootvale", 1, 1), ("tideforge", -1, -1), ("duskvale", 1, -1))
    for name, sx, sz in towers:                       # the four turrets
        cx, cz = sx * (W - 3), sz * (D - 3)
        r = 4.2
        els += [box((cx - r, 4, cz - r + 1.4), (cx + r, 20, cz + r - 1.4), "ivory"), box((cx - r + 1.4, 4, cz - r), (cx + r - 1.4, 20, cz + r), "ivory"),
                box((cx - r - 0.4, 4, cz - r - 0.4 + 1.4), (cx + r + 0.4, 5.5, cz + r + 0.4 - 1.4), "ivory_dk"),
                box((cx - r - 0.4 + 1.4, 4, cz - r - 0.4), (cx + r + 0.4 - 1.4, 5.5, cz + r + 0.4), "ivory_dk")]
        els += [box((cx - r - 0.5, 19.5, cz - r - 0.5), (cx + r + 0.5, 21, cz + r + 0.5), "gold")]
        for i, (h0, h1, k) in enumerate(((21, 23.5, 4.2), (23.5, 25.5, 3.1), (25.5, 27.2, 2.0), (27.2, 28.6, 1.1))):
            els.append(box((cx - k, h0, cz - k), (cx + k, h1, cz + k), f"roof_{name}"))
        els += [box((cx - 0.9, 28.6, cz - 0.9), (cx + 0.9, 31.8, cz + 0.9), f"gem_{name}"), box((cx - 0.5, 31.8, cz - 0.5), (cx + 0.5, 32.8, cz + 0.5), f"gem_{name}")]
        wz = cz + sz * (r - 0.0)                     # an arrow-slit window, gilt
        z0, z1 = (wz, wz + 0.3) if sz > 0 else (wz - 0.3, wz)
        els += [box((cx - 0.7, 10, z0), (cx + 0.7, 14.5, z1), "inside"), box((cx - 1.2, 14.5, z0), (cx + 1.2, 15.3, z1 + (0.2 if sz > 0 else -0.2)), "gold")]
    # the gate: a dark arch, a gilt portcullis, a keystone crystal
    z = D - 3
    els += [box((-4.5, 4, z), (4.5, 12, z + 0.3), "inside"), box((-5.5, 12, z), (5.5, 13.4, z + 1), "ivory_dk"),
            box((-5.5, 4, z), (-4.5, 12, z + 1), "ivory_dk"), box((4.5, 4, z), (5.5, 12, z + 1), "ivory_dk"),
            box((-1.4, 12.2, z + 1), (1.4, 14.6, z + 1.6), "gem_season")]
    for x in (-3.2, -1.1, 1.1, 3.2):
        els.append(box((x - 0.35, 5, z + 0.3), (x + 0.35, 12, z + 0.9), "gold"))
    for y in (6.5, 9.5):
        els.append(box((-4.4, y - 0.3, z + 0.3), (4.4, y + 0.3, z + 0.9), "gold"))
    els.append(box((-5, 3.2, D + 1.8), (5, 4, D + 4.5), "gold_dk"))   # a little gilt step before the gate
    if open_deg:
        els.append(box((-W + 4.6, 14.05, -D + 4.6), (W - 4.6, 14.3, D - 4.6), "light"))
        els += coins(-W + 6, W - 6, -D + 6, D - 6, 14.3, 50, 11)
    lift = 0 if not open_deg else 11
    xf = shift(0, lift, 0)
    lid = []
    for h0, h1, k in ((17, 18.6, 0), (18.6, 20.2, 2), (20.2, 21.6, 4), (21.6, 22.8, 6)):
        lid.append(box((-W + 4.6 + k, h0, -D + 4.6 + k * 0.6), (W - 4.6 - k, h1, D - 4.6 - k * 0.6), "roof_neutral"))
    lid += [box((-W + 9, 22.8, -1), (W - 9, 23.8, 1), "gold"), box((-1.2, 23.8, -1.2), (1.2, 26.5, 1.2), "gem_gold")]
    return els + [(lo, hi, m, xf) for lo, hi, m, _ in lid]


# ---- C: the Ascension Coffer. A smaller obsidian chest on a stepped plinth ringed with runes; when it opens the lid floats up and turns,
# the coin light pours out, and the next reward hangs between them.

def coffer(open_deg):
    W, D = 16, 10
    els = []
    for h0, h1, k, m in ((0, 2.2, 27, "basalt"), (2.2, 4.4, 23, "basalt_hi"), (4.4, 6.4, 19, "basalt")):
        e = k * 0.72
        els += [box((-k, h0, -e), (k, h1, e), m), box((-e, h0, -k), (e, h1, k), m)]
        cut = (k + e) / 2
        els += [box((-cut, h0, -cut), (cut, h1, cut), m)]
    for i in range(16):                              # runes round the top step
        a = i / 16 * math.tau
        rx, rz = math.cos(a) * 17.2, math.sin(a) * 17.2
        if abs(rz) < D + 2 and abs(rx) < W + 2:
            continue
        els.append(box((rx - 0.9, 6.4, rz - 0.9), (rx + 0.9, 6.55, rz + 0.9), "rune"))
    els += ring(-19.5, 19.5, 6.4, 6.6, -13.7, 13.7, 0.5, "gold")
    B0, B1 = 6.4, 17.4
    els += [box((-W, B0, -D), (W, B1 - 3, D), "obsidian")] + ring(-W, W, B1 - 3, B1, -D, D, 1.4, "obsidian")
    els.append(box((-W + 1.4, B1 - 3.1, -D + 1.4), (W - 1.4, B1 - 3, D - 1.4), "inside"))
    for sx in (-1, 1):
        for sz in (-1, 1):                           # gilt corner pieces with a hooked tip
            cx, cz = sx * W, sz * D
            els += [box((cx - 1.6, B0 - 0.4, cz - 1.6), (cx + 1.6, B1 + 0.3, cz + 1.6), "gold"),
                    box((cx - 2.2, B0 - 0.4, cz - 2.2), (cx + 2.2, B0 + 1.6, cz + 2.2), "gold_dk")]
    for zf in (D, -D):                               # obsidian panes, one gilt line
        z0, z1 = (zf, zf + 0.5) if zf > 0 else (zf - 0.5, zf)
        els += [box((-W + 2, B0 + 2, z0), (-3.5, B1 - 2, z1), "obsidian_hi"), box((3.5, B0 + 2, z0), (W - 2, B1 - 2, z1), "obsidian_hi"),
                box((-W + 2, B0 + 1, z0), (W - 2, B0 + 1.6, z1 + (0.2 if zf > 0 else -0.2)), "gold")]
    els += [box((-3, B0 + 1.5, D), (3, B1 - 0.5, D + 1), "gold"), box((-1.7, B0 + 3.5, D + 1), (1.7, B1 - 3, D + 1.8), "gem_season")]
    if open_deg:
        els.append(box((-W + 1.6, B1 - 2.9, -D + 1.6), (W - 1.6, B1 - 2.7, D - 1.6), "light"))
        els += coins(-W + 3, W - 3, -D + 3, D - 3, B1 - 2.7, 45, 5)
        for y in (B1 + 5.5,):                        # the next reward, floating
            els += [box((-2.6, y, -1.2), (2.6, y + 5.2, 1.2), "star"), box((-1.2, y - 1.4, -1.2), (1.2, y + 6.6, 1.2), "star")]
    xf = (lambda p, _h=hinge(B1, 0, -12 if open_deg else 0, 15 if open_deg else 0): _h(p))
    lid = [box((-W, B1, -D), (W, B1 + 3.2, D), "obsidian"), box((-W + 1.5, B1 + 3.2, -D + 1.5), (W - 1.5, B1 + 5, D - 1.5), "obsidian_hi"),
           box((-W + 4, B1 + 5, -D + 3.5), (W - 4, B1 + 6.2, D - 3.5), "obsidian")]
    lid += ring(-W - 0.5, W + 0.5, B1, B1 + 1.2, -D - 0.5, D + 0.5, 0.5, "gold")
    lid += ring(-W + 1, W - 1, B1 + 4.4, B1 + 5.2, -D + 1, D - 1, 0.4, "gold")
    lid += [box((-1.5, B1 + 6.2, -1.5), (1.5, B1 + 8.4, 1.5), "gold"), box((-0.8, B1 + 8.4, -0.8), (0.8, B1 + 10, 0.8), "gem_season")]
    out = els + [(lo, hi, m, xf) for lo, hi, m, _ in lid]
    if open_deg:                                     # two gilt chains still hanging from the lid's corners
        for x in (-W + 1, W - 1):
            for k in range(6):
                y = B1 + 0.5 + k * 2.4
                out.append(box((x - 0.4, y, -0.4), (x + 0.4, y + 1.6, 0.4), "chain"))
    return out


# ---- the renderer: every visible face sampled densely, splatted through a z-buffer, textured per 1/32-block texel

CAM_YAW, CAM_PITCH = math.radians(38), math.radians(26)
C = np.array([math.sin(CAM_YAW) * math.cos(CAM_PITCH), math.sin(CAM_PITCH), math.cos(CAM_YAW) * math.cos(CAM_PITCH)])
D_ = -C
RIGHT = np.array([-D_[2], 0, D_[0]]); RIGHT /= np.linalg.norm(RIGHT)
UP = np.cross(RIGHT, D_)
SUN = np.array([0.45, 1.0, 0.7]); SUN /= np.linalg.norm(SUN)
FACES = [((0, 1), 0, 1), ((0, 1), 0, -1), ((1, 1), 1, 1), ((1, 1), 1, -1), ((2, 1), 2, 1), ((2, 1), 2, -1)]


def texture(kind, base, u, v, w, axis, sgn, edge, emissive_ok=True):
    """Colour per sample from its texel (u, v on the face, w the face's own coordinate)."""
    tu, tv = np.floor(u * 2), np.floor(v * 2)        # 1/32 block texels
    n = hash2(tu, tv, w * 3 + axis * 11 + sgn)
    col = np.repeat(base[None, :], len(u), axis=0)
    if kind == "wood":
        grain = 0.5 + 0.5 * np.sin(tv * 0.9 + 2.2 * hash2(np.floor(tu / 6), 0, w))
        f = 0.82 + 0.16 * grain + 0.1 * (n - 0.5)
        f = np.where(edge, f * 0.72, f)
    elif kind == "metal":
        f = 0.92 + 0.12 * (n - 0.5)
        f = np.where(edge, 1.25, f)
    elif kind == "stone":
        f = 0.9 + 0.16 * (n - 0.5)
        f = np.where(edge, f * 0.8, f)
    elif kind == "shingle":
        row = np.floor(tv / 2)
        off = np.where(row % 2 == 0, 0, 1.5)
        seam = (np.mod(tu + off, 3) < 1) | (np.mod(tv, 2) < 1)
        f = np.where(seam, 0.7, 1.0) * (0.92 + 0.12 * (n - 0.5))
        f = np.where(edge, f * 0.8, f)
    elif kind == "coinpile":
        f = np.where(n > 0.7, 1.25, 0.95 + 0.1 * n)
    elif kind == "old":                               # today's 1/16 texels, a flat tile
        n = hash2(np.floor(u), np.floor(v), w + axis)
        f = 0.95 + 0.08 * (n - 0.5)
    else:
        f = np.ones(len(u))
    return col * f[:, None]


def render(elements, scale, size, centre_y):
    Wd, Ht = size
    zbuf = np.full((Ht, Wd), np.inf)
    img = np.zeros((Ht, Wd, 3))
    STEP = 0.11
    for lo, hi, mat, xf in elements:
        lo, hi = np.array(lo, float), np.array(hi, float)
        lo, hi = np.minimum(lo, hi), np.maximum(lo, hi)
        base, kind = rgb(MATS[mat][0]), MATS[mat][1]
        for axis in range(3):
            for sgn in (1, -1):
                normal = np.zeros(3); normal[axis] = sgn
                a, b = [i for i in range(3) if i != axis]
                na, nb = max(2, int((hi[a] - lo[a]) / STEP) + 2), max(2, int((hi[b] - lo[b]) / STEP) + 2)
                ua, ub = np.meshgrid(np.linspace(lo[a], hi[a], na), np.linspace(lo[b], hi[b], nb))
                ua, ub = ua.ravel(), ub.ravel()
                p = np.zeros((len(ua), 3))
                p[:, a], p[:, b] = ua, ub
                p[:, axis] = hi[axis] if sgn > 0 else lo[axis]
                if xf is not None:
                    q = xf(np.vstack([p, [p[0], p[0] + normal]]))
                    n_w = q[-1] - q[-2]
                    p = q[:-2]
                else:
                    n_w = normal
                if n_w @ C <= 1e-6:
                    continue
                eps = 0.5 if kind != "old" else 0.0
                edge = ((ua - lo[a] < eps) | (hi[a] - ua < eps) | (ub - lo[b] < eps) | (hi[b] - ub < eps)) if eps else np.zeros(len(ua), bool)
                u, v = (ua, ub) if axis != 1 else (ua, ub)
                if axis in (0, 2):                    # vertical faces: v is height
                    u, v = (ub, ua) if a == 1 else (ua, ub)
                col = texture(kind, base, u, v, p[0, axis] if True else 0, axis, sgn, edge)
                if kind in ("glow", "gem"):
                    light = 1.0 if kind == "glow" else (0.85 + 0.35 * max(0, n_w @ SUN))
                else:
                    light = 0.5 + 0.55 * max(0.0, n_w @ SUN)
                col = np.clip(col * light, 0, 255)
                sx = (p @ RIGHT) * scale + Wd / 2
                sy = -(p @ UP) * scale + centre_y
                dep = p @ D_
                ix, iy = np.round(sx).astype(int), np.round(sy).astype(int)
                ok = (ix >= 0) & (ix < Wd) & (iy >= 0) & (iy < Ht)
                ix, iy, dep, col = ix[ok], iy[ok], dep[ok], col[ok]
                order = np.argsort(dep)[::-1]        # far first, so near ones win when written last
                ix, iy, dep, col = ix[order], iy[order], dep[order], col[order]
                closer = dep < zbuf[iy, ix] + 1e-4
                ix, iy, dep, col = ix[closer], iy[closer], dep[closer], col[closer]
                zbuf[iy, ix] = dep
                img[iy, ix] = col
    mask = np.isfinite(zbuf)
    # a dark outline where the chest meets the floor, and where depth jumps (box silhouettes inside the chest)
    z = np.where(mask, zbuf, 1e6)
    jump = np.zeros_like(mask)
    for dy, dx in ((0, 1), (1, 0), (0, -1), (-1, 0)):
        zz = np.roll(np.roll(z, dy, 0), dx, 1)
        jump |= (zz - z > 1.6 / 1) & mask
    img[jump] *= 0.55
    return img, mask


def panel(elements, scale, size=(560, 440), centre_y=300, bg="#1c1b22"):
    img, mask = render(elements, scale, size, centre_y)
    out = np.tile(rgb(bg)[None, None, :], (size[1], size[0], 1))
    # a soft floor: two tones of the hall's dark tile
    yy, xx = np.mgrid[0:size[1], 0:size[0]]
    floor = ((xx - size[0] / 2) / (size[0] * 0.42)) ** 2 + ((yy - centre_y - 6) / (size[1] * 0.12)) ** 2 < 1
    out[floor] = rgb("#2a2933")
    out[mask] = img[mask]
    return Image.fromarray(out.clip(0, 255).astype(np.uint8))


def main():
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "validation/concepts/season_chest_concepts.png"
    concepts = [
        ("Today", "Flat colour, one 16px tile a material", current, 6.4),
        ("A · Gilded Reliquary", "Carved walnut, barrel lid, claw feet", reliquary, 5.4),
        ("B · Four-Tower Keep", "A turret and crystal for each tower", keep, 5.0),
        ("C · Ascension Coffer", "Rune plinth, the lid floats open", coffer, 4.7),
    ]
    PW, PH = 560, 440
    sheet = Image.new("RGB", (PW * 2 + 60, 40 + len(concepts) * (PH + 120)), "#121117")
    try:
        big = ImageFont.truetype("C:/Windows/Fonts/segoeuib.ttf", 30)
        small = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 20)
    except OSError:
        big = small = ImageFont.load_default()
    d = ImageDraw.Draw(sheet)
    y = 20
    for title, sub, fn, sc in concepts:
        d.text((24, y), title, font=big, fill="#f2c744" if title != "Today" else "#a0a6b4")
        d.text((24, y + 40), sub, font=small, fill="#dce0ec")
        y += 80
        cy = 270 if fn is coffer else 300
        closed = panel(fn(0), sc, centre_y=cy)
        opened = panel(fn(70), sc, centre_y=cy)
        sheet.paste(closed, (20, y))
        sheet.paste(opened, (PW + 40, y))
        d.text((32, y + 10), "closed", font=small, fill="#8a8f9c")
        d.text((PW + 52, y + 10), "a player walks up", font=small, fill="#8a8f9c")
        y += PH + 30
    sheet = sheet.crop((0, 0, sheet.width, y))
    out.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out)
    print("wrote", out)


if __name__ == "__main__":
    main()
