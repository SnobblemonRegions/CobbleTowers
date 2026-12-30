#!/usr/bin/env python3
"""Builds the Gilded Merchant's wagon: item models drawn by item displays in the tower halls, and the same parts list for the 3D shop page.

    python tools/merchant_wagon/build.py

Space (1/16 block): x to the customer's right, y up, z toward the customer; the wagon stands on y = 0, centred on x = 0. One parts list, so
the wagon in the hall and the wagon on the page cannot drift apart. Colours are the merchant's own ramps (tools/gilded_merchant/build.py).
Writes models/merchant_wagon/*.json, textures/item/merchant_wagon/merchant_wagon.png and cobbletowers/merchant_wagon/wagon.json.
"""
import json
import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2] / "src/main/resources"
SCALE = 2.25            # a model may span 48 units, the wagon is wider: displays draw it this much larger
MID = (0, 28, 0)        # the wagon's point that sits in the middle of the model (8, 8, 8)
D = 2                   # texels per unit, as on the merchant
PAL = {
    "wood": [(46, 30, 21), (66, 44, 29), (88, 60, 39), (112, 78, 51), (134, 96, 63)],
    "dark": [(28, 18, 15), (40, 26, 20), (54, 35, 26), (70, 47, 34), (88, 61, 44)],
    "back": [(24, 13, 14), (33, 18, 18), (43, 24, 22), (54, 31, 27), (66, 39, 32)],
    "gold": [(82, 56, 22), (128, 92, 34), (176, 134, 52), (214, 174, 82), (244, 214, 132)],
    "crimson": [(62, 12, 18), (92, 20, 26), (126, 28, 33), (156, 38, 40), (184, 56, 52)],
    "cream": [(150, 118, 70), (184, 150, 94), (212, 182, 124), (232, 208, 154), (246, 230, 188)],
    "iron": [(38, 38, 44), (60, 60, 68), (86, 86, 96), (116, 116, 126), (150, 150, 160)],
    "glow": [(238, 156, 52), (255, 190, 86), (255, 214, 120), (255, 234, 166), (255, 252, 230)],
    "red": [(92, 14, 22), (128, 24, 32), (168, 38, 42), (200, 60, 56), (224, 96, 84)],
    "teal": [(18, 66, 70), (28, 104, 106), (52, 150, 140), (116, 206, 186), (170, 230, 214)],
    "violet": [(46, 22, 70), (78, 38, 116), (116, 64, 166), (168, 118, 212), (204, 168, 236)],
    "moss": [(30, 46, 28), (44, 68, 38), (62, 92, 50), (84, 120, 66), (112, 150, 88)],
}
WOOD = {"wood", "dark", "back"}
CLOTH = {"crimson", "cream"}
SOLID_FACES = ("north", "south", "east", "west", "up", "down")
parts = {}


def add(part, a, b, mat, rot=None, skip=()):
    """rot = (axis, degrees, origin): Minecraft models allow one axis and steps of 22.5 degrees."""
    assert all(q > p for p, q in zip(a, b)), (part, a, b)
    parts.setdefault(part, []).append(dict(a=a, b=b, mat=mat, rot=rot, skip=skip))


# ---- the wagon -----------------------------------------------------------------------------------------------------------------------
CELL, POST, FLOOR, ROW = 14.5, 1.5, 11.0, 14.5
HALF = (4 * CELL + POST) / 2
BACK, FRONT = -11.0, 3.0
COLS = [-HALF + POST / 2 + CELL * (i + .5) for i in range(4)]


def build():
    # chassis: two beams, a plank bed, a gold lip, iron straps, the axle
    add("body", (-HALF - 1, FLOOR - 2, BACK - 2), (HALF + 1, FLOOR, FRONT + 2), "wood")
    add("body", (-HALF - 1.3, FLOOR - 1.6, FRONT + 2), (HALF + 1.3, FLOOR - .4, FRONT + 2.5), "gold")
    for z in (BACK, FRONT - 2):
        add("body", (-HALF + 2, FLOOR - 4, z), (HALF - 2, FLOOR - 2, z + 2), "dark")
    # the cabinet
    top = FLOOR + 2 * ROW
    add("body", (-HALF, FLOOR, BACK - 1), (HALF, top + POST, BACK), "wood")
    for i in range(5):
        x = -HALF + i * CELL
        add("body", (x, FLOOR, BACK), (x + POST, top, FRONT), "dark")
    for j in range(3):
        y = FLOOR + j * ROW
        add("body", (-HALF - .2, y, BACK), (HALF + .2, y + POST, FRONT + .5), "wood")
        add("body", (-HALF - .4, y + .3, FRONT + .5), (HALF + .4, y + POST - .3, FRONT + .9), "gold")
    for j in range(2):
        for x in COLS:
            add("glow", (x - 3, FLOOR + (j + 1) * ROW - .5, FRONT - 1.5), (x + 3, FLOOR + (j + 1) * ROW - .1, FRONT - .7), "glow")
    # the roof: a board, a striped awning on two posts, scalloped valance, gold ridge with the merchant's coin
    y = top + POST
    add("body", (-HALF - 1, y, BACK - 2), (HALF + 1, y + 1.5, FRONT + 1), "dark")
    y += 4      # the awning stands clear of the relics' shelf, seen from a player's eye
    n, wide = 11, (2 * HALF + 7) / 11
    for k in range(n):
        x, m = -HALF - 3.5 + k * wide, "crimson" if k % 2 == 0 else "cream"
        add("awning", (x, y + 5.4, -8), (x + wide, y + 6.4, 12), m, ("x", 22.5, (0, y + 5.4, -8)))
        add("awning", (x, y - 2.5, BACK - 2), (x + wide, y + 6.2, -7), m)
        drop = 3.2 if k % 2 == 0 else 2.4
        add("awning", (x + .02, y - 2.2 - drop, 10.35), (x + wide - .02, y - 1.6, 10.95), m)
        add("awning", (x + wide / 2 - .5, y - 3.0 - drop, 10.3), (x + wide / 2 + .5, y - 2.2 - drop, 11), "gold")
    add("body", (-HALF - 3.7, y + 6.0, -9.2), (HALF + 3.7, y + 7.2, -6.8), "gold")
    add("body", (-3.5, y + 5.6, -6.8), (3.5, y + 11.4, -5.8), "gold")
    add("body", (-2.3, y + 6.9, -5.8), (2.3, y + 10.2, -5.4), "crimson")
    add("body", (-.9, y + 7.6, -5.4), (.9, y + 9.5, -5.1), "gold")
    for s in (-1, 1):
        x = s * (HALF + 2) - .9
        add("body", (x, 0, 8.6), (x + 1.8, y - 1.7, 10.3), "dark")
        add("body", (x - .5, 0, 8.1), (x + 2.3, 1.6, 10.8), "gold")
        add("body", (x - .3, 18, 8.3), (x + 2.1, 19, 10.6), "gold")
    # wheels: eight rim pieces, eight spokes, a gold hub
    for x in (-CELL, CELL):
        c = (x, 8.0, 0)
        for z in (5.6, BACK - 4.4):
            for turn in (None, ("z", 45, c)):
                t = .02 if turn else 0
                for a, b in (((-3.3, 6.2), (3.3, 8)), ((-3.3, -8), (3.3, -6.2)), ((6.2, -3.3), (8, 3.3)), ((-8, -3.3), (-6.2, 3.3))):
                    add("wheels", (x + a[0], 8 + a[1], z + t), (x + b[0], 8 + b[1], z + 1.8 - t), "wood", turn)
                add("wheels", (x - .6, 8 - 6.3, z + .5 + t), (x + .6, 8 + 6.3, z + 1.3 - t), "dark", turn)
                add("wheels", (x - 6.3, 8 - .6, z + .5 + t), (x + 6.3, 8 + .6, z + 1.3 - t), "dark", turn)
            add("wheels", (x - 1.6, 6.4, z - .3), (x + 1.6, 9.6, z + 2.3), "gold")
        add("wheels", (x - .8, 7.2, BACK - 3), (x + .8, 8.8, 5.6), "iron")
    # a lantern on the outer post
    x, ly = -HALF - 4.6, 24
    add("body", (x - .4, ly + 7, 9.0), (x + 3, ly + 7.8, 9.8), "gold")
    add("body", (x - .2, ly + 5.8, 9.2), (x + .2, ly + 7, 9.6), "gold")
    add("body", (x - 2, ly + 4.8, 7.4), (x + 2, ly + 5.8, 11.4), "gold")
    add("body", (x - 2, ly - .8, 7.4), (x + 2, ly, 11.4), "gold")
    add("glow", (x - 1.4, ly, 8.0), (x + 1.4, ly + 4.8, 10.8), "glow")
    # what fills the relics' shelf when he has none to sell: books, bottles, a coin chest
    f = FLOOR + ROW + POST
    rnd = random.Random(8)

    def books(x0, x1, y0):
        x = x0
        while x < x1 - 1.6:
            w, h = rnd.choice((1.6, 2, 2.4)), rnd.choice((7, 8, 9))
            add("curios", (x, y0, -7), (min(x + w, x1) - .08, y0 + h, -1), rnd.choice(("crimson", "teal", "violet", "moss", "wood")))
            add("curios", (x + .02, y0 + h * .66, -.98), (min(x + w, x1) - .1, y0 + h * .78, -.9), "gold")
            x += w

    def bottle(x, z, h, m, y0):
        add("curios", (x - 1.8, y0, z - 1.8), (x + 1.8, y0 + h, z + 1.8), m)
        add("curios", (x - .8, y0 + h, z - .8), (x + .8, y0 + h + 1.6, z + .8), m)
        add("curios", (x - 1, y0 + h + 1.6, z - 1), (x + 1, y0 + h + 2.4, z + 1), "wood")

    books(COLS[0] - 5.6, COLS[0] + 1.4, f)
    bottle(COLS[0] + 4, -3.5, 4.2, "teal", f)
    bottle(COLS[1] - 4, -3.5, 4.4, "red", f)
    bottle(COLS[1], -4.5, 6, "violet", f)
    bottle(COLS[1] + 4, -3.5, 3.6, "moss", f)
    books(COLS[2] - 1.4, COLS[2] + 5.6, f)
    bottle(COLS[2] - 4, -3.5, 5, "red", f)
    for q, h in ((-3.6, 5), (0, 3), (3.4, 7)):
        for c in range(h):
            o = rnd.uniform(-.3, .3)
            add("curios", (COLS[3] + q - 1.4 + o, f + c * .9, -5), (COLS[3] + q + 1.4 + o, f + c * .9 + .7, -2.2), "gold")
    # the last bay beside the supplies is always dressed
    f = FLOOR + POST
    add("body", (COLS[3] - 5, f, -8), (COLS[3] + 1, f + 5, -2), "wood")
    add("body", (COLS[3] - 5.2, f + 3, -8.2), (COLS[3] + 1.2, f + 3.8, -1.8), "gold")
    add("body", (COLS[3] - 2.8, f + 2.2, -1.8), (COLS[3] - 1.2, f + 4.4, -1.4), "gold")
    for c in range(4):
        add("body", (COLS[3] + 2.6 + (c % 2) * .3, f + c * .9, -4.4), (COLS[3] + 5.4 + (c % 2) * .3, f + c * .9 + .7, -1.6), "gold")


# ---- painting: every face is its own piece of the sheet ---------------------------------------------------------------------------------
def paint(w, h, mat, face, rnd, along):
    """one face, w by h texels; `along`: its grain runs across (True) or up"""
    ramp, im = PAL[mat], Image.new("RGB", (w, h))
    base = {"gold": 2.4, "glow": 3.2, "back": 1.7}.get(mat, 2.1) + {"up": .5, "down": -.8}.get(face, 0)
    board = 7
    tone = [rnd.uniform(-.45, .45) for _ in range(200)]
    grain = [[rnd.random() for _ in range(max(w, h) // 3 + 2)] for _ in range(max(w, h) + 1)]
    for y in range(h):
        for x in range(w):
            v, a, b = base, (x if along else y), (y if along else x)
            if mat in WOOD:
                v += tone[b // board] + (grain[b][a // 3] - .5) * .7
                if min(w, h) > board and b % board == board - 1:
                    v -= 1.1
            elif mat in CLOTH:
                v += ((x + y) % 2) * .22 - .1 + math.sin(x * .55) * .28 + rnd.uniform(-.12, .12)
            elif mat != "glow":
                v += rnd.uniform(-.22, .22)
            if min(w, h) > 3 and mat != "glow":
                if y == 0 or x == 0:
                    v += .75
                if y == h - 1 or x == w - 1:
                    v -= .75
            if mat == "gold" and min(w, h) > 2 and (x * 2 + y) % 23 == 0:
                v += 1
            im.putpixel((x, y), ramp[max(0, min(4, round(v)))])
    return im


def goods():
    """the relics as items for the hall's shelves: tools/relic_art's pictures, each moved to stand on the middle of its lower edge"""
    tex, mod = ROOT / "assets/cobbletowers/textures/item/relic", ROOT / "assets/cobbletowers/models/item/relic"
    tex.mkdir(parents=True, exist_ok=True)
    mod.mkdir(parents=True, exist_ok=True)
    names = []
    for f in sorted((Path(__file__).resolve().parents[1] / "relic_art/out").glob("*.png")):
        im = Image.open(f).convert("RGBA")
        x0, _, x1, y1 = im.getchannel("A").point(lambda v: 255 if v > 150 else 0).getbbox()
        out = Image.new("RGBA", im.size)
        out.paste(im, ((im.width - x0 - x1) // 2, im.height - y1))
        out.save(tex / f.name, optimize=True)
        (mod / f"{f.stem}.json").write_text('{"parent":"minecraft:item/generated","textures":{"layer0":"cobbletowers:item/relic/%s"}}' % f.stem, encoding="utf8", newline="\n")
        names.append(f.stem)
    return names


def main():
    build()
    rnd, faces = random.Random(3), []
    for part, els in parts.items():
        for e in els:
            s = [q - p for p, q in zip(e["a"], e["b"])]
            for f in SOLID_FACES:
                w, h = {"north": (s[0], s[1]), "south": (s[0], s[1]), "east": (s[2], s[1]), "west": (s[2], s[1])}.get(f, (s[0], s[2]))
                faces.append([max(1, round(w * D)), max(1, round(h * D)), e, f])
    # equal pieces share one spot: same size, material and direction
    spots, todo = {}, []
    for w, h, e, f in faces:
        k = (w, h, e["mat"], {"up": "up", "down": "down"}.get(f, "side"), e["mat"] in WOOD and rnd.randrange(2) if w * h > 60 else 0)
        e.setdefault("key", {})[f] = k
        if k not in spots:
            spots[k] = None
            todo.append(k)
    W, H, x, y, row = 512, 512, 0, 0, 0
    sheet = Image.new("RGBA", (W, H))
    for k in sorted(todo, key=lambda k: (-k[1], -k[0], k[2], k[3], k[4])):
        w, h = k[0], k[1]
        if x + w > W:
            x, y, row = 0, y + row, 0
        assert y + h <= H, "the sheet is full"
        sheet.paste(paint(w, h, k[2], k[3], random.Random(repr(k)), w >= h), (x, y))
        spots[k] = (x, y, x + w, y + h)
        x, row = x + w, max(row, h)
    print("sheet used to", y + row, "of", H, "- faces", len(faces), "pieces", len(spots))
    models = ROOT / "assets/cobbletowers/models/merchant_wagon"
    models.mkdir(parents=True, exist_ok=True)
    to = lambda p: [round(8 + (p[i] - MID[i]) / SCALE, 4) for i in range(3)]
    for part, els in parts.items():
        out = []
        for e in els:
            j = {"from": to(e["a"]), "to": to(e["b"])}
            assert all(-16 <= v <= 32 for v in j["from"] + j["to"]), (part, j)
            if e["rot"]:
                j["rotation"] = {"origin": to(e["rot"][2]), "axis": e["rot"][0], "angle": e["rot"][1]}
            j["faces"] = {f: {"uv": [round(v * 16 / W, 5) for v in spots[k]], "texture": "#0"} for f, k in e["key"].items()}
            out.append(j)
        (models / f"{part}.json").write_text(json.dumps({"textures": {"0": "cobbletowers:item/merchant_wagon/merchant_wagon",
            "particle": "cobbletowers:item/merchant_wagon/merchant_wagon"}, "elements": out}, separators=(",", ":")), encoding="utf8", newline="\n")
    tex = ROOT / "assets/cobbletowers/textures/item/merchant_wagon"
    tex.mkdir(parents=True, exist_ok=True)
    sheet.save(tex / "merchant_wagon.png", optimize=True)
    data = ROOT / "cobbletowers/merchant_wagon"
    data.mkdir(parents=True, exist_ok=True)
    floor = lambda j: FLOOR + j * ROW + POST
    (data / "wagon.json").write_text(json.dumps({"model_scale": SCALE, "middle": MID,
        "parts": [{"model": f"merchant_wagon/{p}", "glow": p == "glow", "curios": p == "curios"} for p in parts],
        "relics": [[x, floor(1), -3.5] for x in COLS], "supplies": [[x, floor(0), -3.5] for x in COLS[:3]], "relic_models": goods()}, indent=1) + "\n", encoding="utf8", newline="\n")
    print({p: len(v) for p, v in parts.items()})


main()
