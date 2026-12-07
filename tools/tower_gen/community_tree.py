"""The Community Tree (Tinselpeak, P60): a fir in the middle of the Tower Hub for the event window, drawn by item displays. While Tinselpeak is
open the fountain gives way to it (owner, 6 Dec 2026): the mod swaps the fountain for a plain floor with the tree's skirt (hub.py tree_plaza),
and barrier blocks inside the needles (solid_cells) stop players walking into it.

Writes, beside the mod's other hub art:
- assets/cobbletowers/textures/item/community_tree.png: one painted atlas (needle strips, snowy tops, shaded undersides, ornament and bulb tiles);
- assets/cobbletowers/models/community_tree/*.json: the tree in two halves, its lights in two halves, the star dull and lit, one ornament per colour;
- data/cobbletowers/cobbletowers/hub/community_tree.json: where each display goes (blocks from the fountain's centre at the walking level), its
  scale, and the ornament slots in the order they fill, so the Java side never guesses a position.

The tree stands on the floor: a short trunk under a one-block gap, then four tiers to +31; the star stands on top. Every tier is a stack of
one-block steps, each a square and the same square turned 45 degrees, so the tree is round-ish and the same from every gate. The bottom tier
reaches 7.5 blocks out, short of the Gingerbread Arch's plinths (8.55 out on the south side).
Usage: python tools/tower_gen/community_tree.py
"""
import json
import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "src/main/resources"
MODELS = RES / "assets/cobbletowers/models/community_tree"
TEXTURE = RES / "assets/cobbletowers/textures/item/community_tree.png"
LAYOUT = RES / "data/cobbletowers/cobbletowers/hub/community_tree.json"

PX = 512                    # the atlas is 512 px; a UV unit is 32 px; the tree is painted at 16 px a block, so a block is half a UV unit
UV_BLOCK = 0.5
TREE_SCALE = 6.0            # the tree's displays are this big: a model unit is 6/16 of a block
TEX = "cobbletowers:item/community_tree"

# tiers: (bottom, height, half-width at the bottom, at the top), blocks above the walking level. A step's square reaches its half-width out
# along the axes, its turned twin 1.33 times it, so the bottom step reaches 7.45 blocks toward each gate
TIERS = [(1, 10, 5.6, 2.6), (9, 9, 4.8, 2.0), (16, 8, 3.9, 1.4), (23, 8, 3.0, 0.5)]   # each tier's brim stands out from the one above
TRUNK = (0.0, 2.0, 0.9)                         # the trunk: bottom, top, half-width; it shows in the gap under the bottom tier
HALVES = {"low": 8.0, "high": 23.5}             # each half's display height; a step belongs to the half its middle is in
SPLIT = 16.0
STAR_UP, STAR_SCALE, STAR_PIXEL = 33.2, 2.0, 0.6
STAR = ["...X...", "...X...", "..XXX..", "XXXXXXX", ".XXXXX.", "..XXX..", ".XX.XX.", "XX...XX"]

# atlas tiles (UV units): needle strips (rows of one block), the snowy top and dark underside regions, then 0.5-unit colour tiles
STRIP_ROWS = 4
TOP_UV, BOTTOM_UV = (0.0, 2.0), (7.0, 2.0)
TILES = {name: (0.5 * i, 9.5) for i, name in enumerate(
    ["red", "gold", "blue", "silver", "cap", "star_dull", "star_lit", "bulb_red", "bulb_gold", "bulb_blue", "bulb_green", "bark"])}
ORNAMENT_COLOURS = ["red", "gold", "blue", "silver"]
BULBS = ["bulb_red", "bulb_gold", "bulb_blue", "bulb_green"]

SHADES = {
    "red": [(236, 74, 66), (210, 48, 46), (170, 32, 38), (128, 22, 30)],
    "gold": [(255, 228, 120), (242, 194, 64), (208, 152, 38), (158, 108, 28)],
    "blue": [(140, 206, 255), (88, 162, 238), (56, 118, 206), (38, 82, 160)],
    "silver": [(250, 252, 255), (222, 228, 238), (186, 194, 210), (146, 154, 172)],
    "cap": [(250, 222, 120), (226, 184, 70), (186, 140, 44), (140, 100, 34)],
    "star_dull": [(214, 186, 112), (186, 156, 84), (154, 124, 64), (118, 94, 50)],
    "star_lit": [(255, 250, 190), (255, 232, 110), (250, 204, 60), (226, 170, 40)],
    "bulb_red": [(255, 150, 140), (255, 92, 84), (236, 56, 56), (200, 40, 44)],
    "bulb_gold": [(255, 246, 170), (255, 222, 100), (250, 194, 60), (222, 160, 40)],
    "bulb_blue": [(190, 232, 255), (120, 196, 255), (80, 156, 246), (56, 120, 220)],
    "bulb_green": [(190, 255, 170), (120, 232, 110), (76, 196, 80), (52, 156, 64)],
    "bark": [(150, 104, 70), (122, 82, 54), (96, 62, 42), (70, 44, 32)],
}
NEEDLES = [(96, 170, 98), (66, 140, 76), (46, 112, 62), (32, 86, 50), (22, 62, 40)]


def paint() -> Image.Image:
    rnd = random.Random(1225)
    img = Image.new("RGBA", (PX, PX), (0, 0, 0, 0))
    p = img.load()
    # needle strips: a light brim at the top, streaks of needles, a dark fringe at the bottom, a dusting of snow on the brim
    for row in range(STRIP_ROWS):
        y0 = row * 16
        for x in range(PX):
            streak = (x * 7 + row * 5) % 11
            for dy in range(16):
                band = 0 if dy < 3 else (1 if dy < 7 else (2 if dy < 12 else 3))
                if dy >= 14 or (dy >= 12 and streak < 3):
                    band = 4
                if 3 <= dy < 12 and streak in (0, 6):
                    band = min(4, band + 1)
                c = NEEDLES[band]
                if dy < 2 and rnd.random() < 0.45:
                    c = (236, 242, 250) if rnd.random() < 0.7 else (204, 216, 232)
                j = rnd.randint(-6, 6)
                p[x, y0 + dy] = (max(0, c[0] + j), max(0, c[1] + j), max(0, c[2] + j), 255)
    # the steps' tops: light needles with snow on the rim, darker toward the trunk
    tx, ty = int(TOP_UV[0] * 32), int(TOP_UV[1] * 32)
    for x in range(224):
        for y in range(224):
            d = max(abs(x - 111.5), abs(y - 111.5)) / 112
            c = NEEDLES[0] if d > 0.7 else NEEDLES[1]
            if rnd.random() < 0.22 + 0.3 * d:
                c = (240, 245, 252) if rnd.random() < 0.75 else (206, 218, 234)
            j = rnd.randint(-5, 5)
            p[tx + x, ty + y] = (max(0, c[0] + j), max(0, c[1] + j), max(0, c[2] + j), 255)
    bx, by = int(BOTTOM_UV[0] * 32), int(BOTTOM_UV[1] * 32)
    for x in range(224):
        for y in range(224):
            c = NEEDLES[3] if (x * 3 + y) % 9 else NEEDLES[4]
            j = rnd.randint(-4, 4)
            p[bx + x, by + y] = (max(0, c[0] + j), max(0, c[1] + j), max(0, c[2] + j), 255)
    # colour tiles (16 px): a shaded ball look, light top-left to dark bottom-right, a highlight
    for name, (u, v) in TILES.items():
        sh = SHADES[name]
        x0, y0 = int(u * 32), int(v * 32)
        if name == "bark":                                  # bark: lit on the left, ridged in dark grooves
            for x in range(16):
                for y in range(16):
                    c = sh[3] if x % 5 == 2 or (x % 5 == 3 and y % 4 == 0) else sh[min(2, x // 6)]
                    p[x0 + x, y0 + y] = c + (255,)
            continue
        for x in range(16):
            for y in range(16):
                t = (x + y) / 30
                c = sh[min(3, int(t * 4))]
                if 3 <= x <= 5 and 3 <= y <= 5 and not name.startswith("star"):
                    c = (255, 255, 255)
                p[x0 + x, y0 + y] = c + (255,)
    return img


def box(frm, to, faces, rot=None):
    e = {"from": [round(v, 4) for v in frm], "to": [round(v, 4) for v in to], "faces": faces}
    if rot is not None:
        e["rotation"] = {"angle": rot, "axis": "y", "origin": [8, round((frm[1] + to[1]) / 2, 4), 8]}
    return e


def tile_faces(name):
    u, v = TILES[name]
    uv = [u, v, u + 0.5, v + 0.5]
    return {f: {"uv": uv, "texture": "#t"} for f in ("north", "south", "east", "west", "up", "down")}


def unit(b, scale):
    """Blocks from the display's position to model units (the model's middle, 8, is the display's position)."""
    return 8 + b * 16 / scale


def steps():
    out, k = [], 0
    for t, (y0, h, rb, rt) in enumerate(TIERS):
        for i in range(h):
            r = rb + (rt - rb) * i / (h - 1)
            out.append((t, y0 + i, r, k))
            k += 1
    return out


# boxes that share a height would draw their tops and bottoms in one plane and flicker (z-fighting): every box after the widest at a height is
# pulled in by this much more at top and bottom, so each plane has one owner
FLICKER = 0.025


def ranks():
    """For every step's two boxes, how many wider boxes share its height (0 = the widest): the square is wider than its turned twin."""
    boxes = []
    for tier, y, r, k in steps():
        boxes += [(y, r, 0, k), (y, r * 0.94, 1, k)]
    order = {}
    for y in {b[0] for b in boxes}:
        same = sorted((b for b in boxes if b[0] == y), key=lambda b: (-b[1], b[2]))
        for n, b in enumerate(same):
            order[(b[3], b[2])] = n
    return order


def step_brim(y, a):
    """How far out the needles reach at height y (blocks above the walking level) and angle a: the widest step there."""
    reach = 0.0
    for tier, sy, r, k in steps():
        if sy <= y < sy + 1:
            reach = max(reach, octagon_point(r, a))
    return reach


def tree_half(half):
    mid = HALVES[half]
    order = ranks()
    els = []
    for tier, y, r, k in steps():
        if (y + 0.5 < SPLIT) != (half == "low"):
            continue
        row = k % STRIP_ROWS
        for twin, (turn, rr) in enumerate(((None, r), (45, r * 0.94))):
            inset = FLICKER * order[(k, twin)]
            lo, hi = unit(-rr, TREE_SCALE), unit(rr, TREE_SCALE)
            yl, yh = unit(y + inset - mid, TREE_SCALE), unit(y + 1 - inset - mid, TREE_SCALE)
            w = 2 * rr * UV_BLOCK
            off = (k * 1.7) % max(0.01, 16 - w)
            side = {"uv": [off, row * UV_BLOCK, off + w, (row + 1) * UV_BLOCK], "texture": "#t"}
            top = {"uv": [TOP_UV[0] + 3.5 - w / 2, TOP_UV[1] + 3.5 - w / 2, TOP_UV[0] + 3.5 + w / 2, TOP_UV[1] + 3.5 + w / 2], "texture": "#t"}
            bot = {"uv": [BOTTOM_UV[0] + 3.5 - w / 2, BOTTOM_UV[1] + 3.5 - w / 2, BOTTOM_UV[0] + 3.5 + w / 2, BOTTOM_UV[1] + 3.5 + w / 2], "texture": "#t"}
            faces = {"north": side, "south": side, "east": side, "west": side, "up": top, "down": bot}
            els.append(box((lo, yl, lo), (hi, yh, hi), faces, turn))
    if half == "low":                                       # the trunk, up into the bottom tier
        b0, b1, w = TRUNK
        els.append(box((unit(-w, TREE_SCALE), unit(b0 - mid, TREE_SCALE), unit(-w, TREE_SCALE)),
                       (unit(w, TREE_SCALE), unit(b1 - mid, TREE_SCALE), unit(w, TREE_SCALE)), tile_faces("bark")))
    return els


def inside(x, z, r, margin=0.3):
    """Whether (x, z) blocks from the middle is inside a step of half-width r, pulled in by margin: its square or its turned twin."""
    if max(abs(x), abs(z)) <= r - margin:
        return True
    u, v = (x + z) / math.sqrt(2), (x - z) / math.sqrt(2)
    return max(abs(u), abs(v)) <= r * 0.94 - margin


def solid_cells():
    """The blocks the tree fills, as (dx, dy, dz) from the middle block at the walking level: every cell whose middle is inside the step at its
    height (the gap under the bottom tier takes the bottom step's outline, so no one ducks under the needles). Barriers go here."""
    widths = {y: r for _, y, r, _ in steps()}
    cells = []
    for dy in range(0, max(widths) + 1):
        r = widths.get(dy, widths[min(widths)])
        n = int(math.ceil(r * 1.5))
        cells += [(dx, dy, dz) for dx in range(-n, n + 1) for dz in range(-n, n + 1) if inside(dx, dz, r)]
    return cells


def octagon_point(r, a):
    """A point on the tier's outline at angle a (radians): the larger of the square and the turned square, so it sits on the brim."""
    c, s = math.cos(a), math.sin(a)
    sq = r / max(abs(c), abs(s))
    a2 = a - math.pi / 4
    tq = r * 0.94 / max(abs(math.cos(a2)), abs(math.sin(a2)))
    return max(sq, tq)


def lights(half):
    mid = HALVES[half]
    tiers = (0, 1) if half == "low" else (2, 3)
    els, n = [], 0
    size = 0.5
    for t in tiers:
        y0, h, rb, rt = TIERS[t]
        for ring_k, frac in enumerate((0.15, 0.6)):
            i = frac * (h - 1)
            r = rb + (rt - rb) * i / (h - 1) + 0.12
            yb = y0 + i + 0.35
            count = max(8, int(2 * math.pi * r / 1.15) // 8 * 8)
            for j in range(count):
                a = 2 * math.pi * (j + 0.5 * ring_k) / count
                sag = 0.35 * abs(math.sin(math.pi * (j % 4) / 4))
                y = yb - sag
                rr = step_brim(y, a) + 0.1
                x, z = rr * math.cos(a), rr * math.sin(a)
                lo = [unit(x - size / 2, TREE_SCALE), unit(y - size / 2 - mid, TREE_SCALE), unit(z - size / 2, TREE_SCALE)]
                hi = [unit(x + size / 2, TREE_SCALE), unit(y + size / 2 - mid, TREE_SCALE), unit(z + size / 2, TREE_SCALE)]
                els.append(box(lo, hi, tile_faces(BULBS[n % 4])))
                n += 1
    return els


def star(tile):
    els = []
    w = len(STAR[0])
    for r, row in enumerate(STAR):
        y = (len(STAR) - 1 - r) * STAR_PIXEL
        c = 0
        while c < w:
            if row[c] != "X":
                c += 1
                continue
            e = c
            while e < w and row[e] == "X":
                e += 1
            x0 = (c - w / 2) * STAR_PIXEL
            x1 = (e - w / 2) * STAR_PIXEL
            d = 0.2
            els.append(box([unit(x0, STAR_SCALE), unit(y - len(STAR) * STAR_PIXEL / 2, STAR_SCALE), unit(-d, STAR_SCALE)],
                           [unit(x1, STAR_SCALE), unit(y + STAR_PIXEL - len(STAR) * STAR_PIXEL / 2, STAR_SCALE), unit(d, STAR_SCALE)], tile_faces(tile)))
            c = e
    return els


def ornament(colour):
    # a bauble: a ball and a gold cap with its loop; one block is 16 units at scale 1
    return [box([2, 1, 2], [14, 13, 14], tile_faces(colour)),
            box([5, 13, 5], [11, 15, 11], tile_faces("cap")),
            box([7, 15, 7], [9, 17, 9], tile_faces("cap"))]


def slots():
    """48 ornament places, filled four at a time (a quarter turn apart) from the bottom tier up and round, so the tree stays even."""
    groups = []
    picks = [(0, 1, 0.0), (1, 2, 0.4), (2, 1, 0.2), (3, 2, 0.6), (0, 4, 0.55), (1, 4, 0.15),
             (2, 3, 0.65), (0, 2, 0.3), (1, 1, 0.75), (2, 4, 0.05), (3, 3, 0.25), (0, 5, 0.85)]
    for g, (t, i, turn) in enumerate(picks):
        y0, h, rb, rt = TIERS[t]
        r = rb + (rt - rb) * i / (h - 1)
        for q in range(4):
            a = 2 * math.pi * (turn / 4 + q / 4 + 0.125)
            rr = step_brim(y0 + i - 0.2, a) + 0.5
            groups.append({"x": round(rr * math.cos(a), 3), "y": round(y0 + i - 0.2, 3), "z": round(rr * math.sin(a), 3),
                           "colour": ORNAMENT_COLOURS[(g + q) % 4]})
    return groups


def write_model(name, elements):
    MODELS.mkdir(parents=True, exist_ok=True)
    model = {"textures": {"t": TEX, "particle": TEX}, "elements": elements,
             "display": {"fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}}}
    for e in elements:
        for v in e["from"] + e["to"]:
            assert -16 <= v <= 32, (name, e)
    (MODELS / f"{name}.json").write_text(json.dumps(model, separators=(",", ":")) + "\n", encoding="utf-8")
    return len(elements)


def main():
    TEXTURE.parent.mkdir(parents=True, exist_ok=True)
    paint().save(TEXTURE)
    counts = {}
    for half in HALVES:
        counts[f"tree_{half}"] = write_model(f"tree_{half}", tree_half(half))
        counts[f"lights_{half}"] = write_model(f"lights_{half}", lights(half))
    counts["star_dull"] = write_model("star_dull", star("star_dull"))
    counts["star_lit"] = write_model("star_lit", star("star_lit"))
    for colour in ORNAMENT_COLOURS:
        counts[f"ornament_{colour}"] = write_model(f"ornament_{colour}", ornament(colour))
    layout = {
        "note": "Written by tools/tower_gen/community_tree.py; blocks from the fountain's centre at the walking level.",
        "tree": [{"model": f"tree_{h}", "y": y, "scale": TREE_SCALE} for h, y in HALVES.items()],
        "lights": [{"model": f"lights_{h}", "y": y, "scale": TREE_SCALE} for h, y in HALVES.items()],
        "star": {"y": STAR_UP, "scale": STAR_SCALE},
        "ornaments": slots(),
    }
    LAYOUT.write_text(json.dumps(layout, indent=2) + "\n", encoding="utf-8")
    print("community tree:", counts, "slots", len(layout["ornaments"]))


if __name__ == "__main__":
    main()
