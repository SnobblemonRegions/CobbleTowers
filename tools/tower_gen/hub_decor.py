"""Tinselpeak's plaza dressing (P60, owner 18 Dec 2026: "add more christmas decorations to the hub"): lit garlands between the plaza's lamp
posts, a wreath round each gate's emblem, candy canes along the paths, presents under the Community Tree, snowmen on the diagonals and a
sleigh with two reindeer. All item displays, drawn only while Tinselpeak is open; no hub block changes.

Writes:
- assets/cobbletowers/textures/item/hub_decor.png: a painted atlas, one 64 px tile a material (16 px a block);
- assets/cobbletowers/models/hub_decor/*.json: the pieces;
- data/cobbletowers/cobbletowers/hub/decor.json: where each display stands (hub blocks), how it is turned and scaled, and whether it glows.

A piece is built in its own frame: blocks from its anchor, y up, +z its front. "turn" is degrees about y; turn t points the front along
(sin t, cos t) in (x, z).
Usage: python tools/tower_gen/hub_decor.py
"""
import json
import math
import random
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import hub  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "src/main/resources"
MODELS = RES / "assets/cobbletowers/models/hub_decor"
TEXTURE = RES / "assets/cobbletowers/textures/item/hub_decor.png"
LAYOUT = RES / "data/cobbletowers/cobbletowers/hub/decor.json"
TEX = "cobbletowers:item/hub_decor"

TILE, PX, ACROSS = 64, 256, 4
NAMES = ["pine", "pine_d", "snow", "mint", "red", "green", "gold", "wood", "fur", "cream", "coal", "blue", "orange", "purple", "bulb_w",
         "bulb_c"]
TILES = {n: (i % ACROSS, i // ACROSS) for i, n in enumerate(NAMES)}
BULBS = ["red", "gold", "blue", "bulb_w", "green"]


def clamp(c):
    return tuple(max(0, min(255, int(v))) for v in c)


def paint() -> Image.Image:
    """Cartoon textures: flat bright bases with a few darker and lighter flecks, as the arch and the tree are painted."""
    rnd = random.Random(1812)
    img = Image.new("RGBA", (PX, PX), (0, 0, 0, 0))
    p = img.load()

    def tile(name, f):
        cx, cy = TILES[name]
        for x in range(TILE):
            for y in range(TILE):
                p[cx * TILE + x, cy * TILE + y] = clamp(f(x, y)) + (255,)

    def speckled(base, dark, light, dark_p=0.08, light_p=0.05):
        def f(x, y):
            r = rnd.random()
            c = dark if r < dark_p else (light if r < dark_p + light_p else base)
            j = rnd.randint(-4, 4)
            return (c[0] + j, c[1] + j, c[2] + j)
        return f

    def needles(base, dark, light):
        def f(x, y):                                                         # short slanted strokes, so it reads as foliage
            k = (x + y * 3 + (y // 4) * 7) % 9
            c = dark if k < 2 else (light if k == 5 else base)
            j = rnd.randint(-6, 6)
            return (c[0] + j, c[1] + j, c[2] + j)
        return f

    tile("pine", needles((58, 134, 76), (36, 96, 56), (96, 170, 98)))
    tile("pine_d", needles((40, 104, 62), (24, 70, 44), (66, 140, 76)))
    tile("snow", speckled((242, 246, 252), (206, 220, 238), (255, 255, 255), 0.12, 0.08))

    def mint(x, y):                                                          # red and white on the diagonal
        c = (214, 44, 46) if ((x + y) // 6) % 2 else (250, 248, 244)
        return c if rnd.random() > 0.05 else (c[0] - 18, c[1] - 18, c[2] - 18)
    tile("mint", mint)
    tile("red", speckled((214, 50, 48), (170, 30, 36), (246, 120, 110)))
    tile("green", speckled((64, 156, 84), (40, 116, 60), (130, 206, 140)))
    tile("gold", speckled((244, 196, 66), (210, 150, 40), (255, 236, 150)))

    def wood(x, y):
        if y % 4 == 3:
            return (96, 54, 28)
        grain = (x * 3 + (y // 4) * 17) % 13 == 0
        base = (128, 76, 40) if (y // 4) % 2 else (138, 84, 44)
        return (base[0] - 16, base[1] - 12, base[2] - 8) if grain else base
    tile("wood", wood)
    tile("fur", speckled((166, 112, 68), (132, 86, 50), (188, 136, 90), 0.14, 0.08))
    tile("cream", speckled((240, 224, 196), (216, 196, 164), (250, 238, 216)))
    tile("coal", speckled((44, 44, 52), (26, 26, 32), (78, 78, 90)))
    tile("blue", speckled((72, 140, 224), (46, 100, 180), (140, 196, 255)))
    tile("orange", speckled((242, 140, 40), (206, 108, 26), (255, 176, 90)))
    tile("purple", speckled((150, 92, 200), (112, 64, 158), (190, 140, 232)))
    tile("bulb_w", speckled((255, 246, 200), (250, 226, 140), (255, 255, 240), 0.2, 0.2))
    tile("bulb_c", speckled((140, 230, 255), (90, 190, 240), (220, 250, 255), 0.2, 0.2))
    return img


class Piece:
    """One display's model, boxes given in blocks from its anchor."""

    def __init__(self, scale):
        self.scale = scale
        self.elements = []

    def box(self, x0, y0, z0, x1, y1, z1, name, turn=None, pivot=None, axis="y"):
        x0, x1 = sorted((x0, x1))
        y0, y1 = sorted((y0, y1))
        z0, z1 = sorted((z0, z1))
        dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
        if max(dx, dy, dz) > 4.001:                                          # a tile is four blocks: a longer box goes in two
            assert not turn, (name, dx, dy, dz)
            if dx >= max(dy, dz):
                m = (x0 + x1) / 2
                self.box(x0, y0, z0, m, y1, z1, name)
                self.box(m, y0, z0, x1, y1, z1, name)
            elif dy >= dz:
                m = (y0 + y1) / 2
                self.box(x0, y0, z0, x1, m, z1, name)
                self.box(x0, m, z0, x1, y1, z1, name)
            else:
                m = (z0 + z1) / 2
                self.box(x0, y0, z0, x1, y1, m, name)
                self.box(x0, y0, m, x1, y1, z1, name)
            return
        cx, cy = TILES[name]
        u0, v0 = cx * 4, cy * 4                                              # 16 UV units to the atlas, 4 to a tile, 1 to a block

        def uv(w, h):
            assert w <= 4.001 and h <= 4.001, (name, w, h)
            return [round(u0, 4), round(v0, 4), round(u0 + max(w, 0.25), 4), round(v0 + max(h, 0.25), 4)]

        def u(v):
            out = 8 + v * 16 / self.scale
            assert -16 <= out <= 32, (name, v, self.scale)
            return round(out, 4)
        e = {"from": [u(x0), u(y0), u(z0)], "to": [u(x1), u(y1), u(z1)],
             "faces": {f: {"uv": uv(*s), "texture": "#t"} for f, s in (
                 ("north", (dx, dy)), ("south", (dx, dy)), ("east", (dz, dy)), ("west", (dz, dy)), ("up", (dx, dz)), ("down", (dx, dz)))}}
        if turn:
            px, py, pz = pivot or ((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2)
            e["rotation"] = {"angle": turn, "axis": axis, "origin": [u(px), u(py), u(pz)]}
        self.elements.append(e)

    def round(self, x, y0, z, r, y1, name, inset=0.0):
        """A round slab: a square and its twin turned 45 degrees (the twin a hair shorter, so their tops never fight)."""
        self.box(x - r, y0, z - r, x + r, y1, z + r, name)
        t = r * 0.93
        self.box(x - t, y0 + 0.02 + inset, z - t, x + t, y1 - 0.02 - inset, z + t, name, turn=45)


# ---- the pieces -------------------------------------------------------------------------------------------------------------------------

GARLAND_SPAN = 16.0             # the chord a garland is built for; a shorter or longer one is scaled
GARLAND_SAG = 2.0
GARLAND_SCALE = 6.0


def sag(x):
    """The garland's drop at x from its middle: a parabola, nothing at the posts."""
    return -GARLAND_SAG * (1 - (2 * x / GARLAND_SPAN) ** 2)


def garland():
    green, lights = Piece(GARLAND_SCALE), Piece(GARLAND_SCALE)
    n = 32
    step = GARLAND_SPAN / n
    for i in range(n):
        x = -GARLAND_SPAN / 2 + (i + 0.5) * step
        y = sag(x)
        t = 0.24 + 0.04 * (i % 3)                                             # uneven, so it reads as a bough and not a pipe
        green.box(x - step / 2 - 0.02, y - t, -t, x + step / 2 + 0.02, y + t, t, "pine" if i % 2 else "pine_d")
        if i % 4 == 2:                                                       # a drop of needles under the bough
            green.box(x - 0.16, y - t - 0.34, -0.16, x + 0.16, y - t, 0.16, "pine")
        z = 0.36 if i % 2 == 0 else -0.36                                     # a bulb on every length, front and back in turn
        lights.box(x - 0.2, y - 0.48, z - 0.2, x + 0.2, y - 0.08, z + 0.2, BULBS[i % len(BULBS)])
    for x in (-GARLAND_SPAN / 2 + 0.45, GARLAND_SPAN / 2 - 0.45):             # red ties at the posts
        y = sag(x)
        green.box(x - 0.28, y - 0.42, -0.42, x + 0.28, y + 0.42, 0.42, "red")
        for side in (-1, 1):
            green.box(x + side * 0.28 - 0.14, y - 1.15, -0.1, x + side * 0.28 + 0.14, y - 0.42, 0.1, "red")
    y = sag(0.0)                                                              # a bell at the middle: a bow, a crown, a body, a flared rim
    for side in (-1, 1):
        green.box(side * 0.06, y - 0.34, -0.33, side * 0.66, y + 0.12, 0.33, "red")
    green.box(-0.24, y - 0.62, -0.24, 0.24, y - 0.26, 0.24, "gold")
    green.box(-0.44, y - 1.22, -0.44, 0.44, y - 0.62, 0.44, "gold")
    green.box(-0.62, y - 1.46, -0.62, 0.62, y - 1.22, 0.62, "gold")
    green.box(-0.14, y - 1.68, -0.14, 0.14, y - 1.46, 0.14, "wood")
    return green, lights


WREATH_IN, WREATH_OUT = 4.9, 6.4
WREATH_SCALE = 6.0


def wreath():
    green, lights = Piece(WREATH_SCALE), Piece(WREATH_SCALE)
    v = 0.5
    n = int(math.ceil(WREATH_OUT / v))

    def cell(i, j):
        r = math.hypot((i + 0.5) * v, (j + 0.5) * v)
        if not WREATH_IN <= r <= WREATH_OUT:
            return None
        return "pine_d" if (i * 7 + j * 5) % 4 == 0 else "pine"
    for j in range(-n, n):
        i = -n
        while i < n:
            m = cell(i, j)
            if m is None:
                i += 1
                continue
            k = i
            while k + 1 < n and cell(k + 1, j) == m and k + 1 - i < 8:
                k += 1
            d = 0.36 if m == "pine" else 0.46                                 # two depths, so the ring is leafy from the side
            green.box(i * v, j * v, -d, (k + 1) * v, (j + 1) * v, d, m)
            i = k + 1
    mid = (WREATH_IN + WREATH_OUT) / 2
    for k in range(16):                                                      # baubles round the ring, bulbs between them
        a = math.radians(k * 22.5 + 11.25)
        x, y = mid * math.cos(a), mid * math.sin(a)
        if y < -mid + 1.4:
            continue                                                          # the bow's place
        green.box(x - 0.32, y - 0.32, 0.44, x + 0.32, y + 0.32, 0.86, ("red", "gold", "blue", "red")[k % 4])
        b = math.radians(k * 22.5)
        bx, by = (mid + 0.35) * math.cos(b), (mid + 0.35) * math.sin(b)
        if by > -mid + 1.4:
            lights.box(bx - 0.17, by - 0.17, 0.47, bx + 0.17, by + 0.17, 0.72, BULBS[k % len(BULBS)])
    y = -mid
    for side in (-1, 1):                                                     # the bow: two loops, a knot, two tails
        green.box(side * 0.45, y - 0.15, 0.5, side * 2.3, y + 1.05, 0.9, "red")
        green.box(side * 0.9, y + 0.2, 0.9, side * 1.85, y + 0.7, 1.0, "gold")
        green.box(side * 0.25, y - 2.5, 0.52, side * 1.05, y - 0.35, 0.78, "red")
        green.box(side * 0.75, y - 3.0, 0.53, side * 1.35, y - 2.5, 0.77, "red")
    green.box(-0.55, y - 0.45, 0.5, 0.55, y + 0.65, 1.1, "red")
    return green, lights


CANE_SCALE = 2.4


def cane():
    """A candy cane, 3.4 blocks tall, anchored 1.7 above its foot; the hook bends toward its front."""
    p = Piece(CANE_SCALE)
    b = -1.7
    p.round(0, b, 0, 0.5, b + 0.18, "snow")                                   # the mound it stands in
    p.box(-0.22, b + 0.18, -0.22, 0.22, b + 2.9, 0.22, "mint")
    p.box(-0.21, b + 2.9, -0.21, 0.21, b + 3.34, 0.45, "mint")
    p.box(-0.20, b + 3.0, 0.45, 0.20, b + 3.38, 1.0, "mint")
    p.box(-0.19, b + 2.45, 0.75, 0.19, b + 3.0, 1.13, "mint")
    p.box(-0.34, b + 2.3, -0.34, 0.34, b + 2.55, 0.34, "green")               # a ribbon under the hook
    for side in (-1, 1):
        p.box(side * 0.3, b + 2.15, 0.2, side * 0.72, b + 2.62, 0.3, "red")
    return p


GIFT_SCALE = 2.0


def gift(p, x, z, w, h, d, paper, ribbon, floor, turn=None):
    """One wrapped present on the floor: the box, two ribbons proud of it, a bow on top."""
    pivot = (x, floor, z)
    p.box(x - w / 2, floor, z - d / 2, x + w / 2, floor + h, z + d / 2, paper, turn=turn, pivot=pivot)
    p.box(x - 0.11, floor, z - d / 2 - 0.04, x + 0.11, floor + h + 0.04, z + d / 2 + 0.04, ribbon, turn=turn, pivot=pivot)
    p.box(x - w / 2 - 0.04, floor, z - 0.1, x + w / 2 + 0.04, floor + h + 0.03, z + 0.1, ribbon, turn=turn, pivot=pivot)
    for side in (-1, 1):
        p.box(x + side * 0.05, floor + h + 0.04, z - 0.13, x + side * 0.42, floor + h + 0.27, z + 0.13, ribbon, turn=turn, pivot=pivot)
    p.box(x - 0.11, floor + h + 0.04, z - 0.11, x + 0.11, floor + h + 0.2, z + 0.11, ribbon, turn=turn, pivot=pivot)


def gifts(variant):
    p = Piece(GIFT_SCALE)
    f = -0.8                                                                  # the floor, below the anchor
    if variant == 0:
        gift(p, -0.55, -0.1, 1.2, 1.0, 1.2, "red", "gold", f)
        gift(p, 0.75, 0.25, 0.9, 0.7, 0.9, "green", "mint", f, turn=22.5)
        gift(p, -0.55, -0.1, 0.7, 0.55, 0.7, "blue", "bulb_w", f + 1.04, turn=-22.5)
    else:
        gift(p, 0.45, -0.2, 1.25, 0.85, 1.0, "purple", "gold", f, turn=-22.5)
        gift(p, -0.8, 0.2, 0.85, 1.2, 0.85, "blue", "bulb_w", f, turn=22.5)
        gift(p, 0.25, 0.75, 0.6, 0.45, 0.6, "gold", "red", f)
    return p


SNOWMAN_SCALE = 3.0


def snowman(scarf):
    """A snowman 3.9 blocks to the top of the hat, anchored 1.9 above the ground."""
    p = Piece(SNOWMAN_SCALE)
    g = -1.9
    for y0, y1, r in ((0.0, 0.3, 0.72), (0.3, 1.15, 0.95), (1.15, 1.45, 0.72),           # the base ball
                      (1.45, 1.7, 0.56), (1.7, 2.25, 0.7), (2.25, 2.45, 0.5),            # the middle
                      (2.45, 2.6, 0.4), (2.6, 3.15, 0.52), (3.15, 3.28, 0.38)):          # the head
        p.round(0, g + y0, 0, r, g + y1, "snow")
    p.round(0, g + 2.36, 0, 0.58, g + 2.6, scarf)
    p.box(0.1, g + 1.55, 0.56, 0.46, g + 2.4, 0.78, scarf)                               # its tail, down the front
    for side in (-1, 1):
        p.box(side * 0.14, g + 2.94, 0.5, side * 0.32, g + 3.1, 0.6, "coal")             # eyes
        p.box(side * 0.62, g + 1.93, -0.07, side * 1.55, g + 2.07, 0.07, "wood", turn=side * 22.5, pivot=(side * 0.62, g + 2.0, 0), axis="z")
        p.box(side * 1.18, g + 2.2, -0.05, side * 1.28, g + 2.65, 0.05, "wood")          # a twig
    p.box(-0.09, g + 2.76, 0.5, 0.09, g + 2.92, 0.98, "orange")                          # nose
    for y in (1.82, 2.08):
        p.box(-0.08, g + y, 0.68, 0.08, g + y + 0.16, 0.74, "coal")                      # buttons
    p.round(0, g + 3.26, 0, 0.55, g + 3.38, "coal")                                      # hat: brim, band, crown
    p.round(0, g + 3.38, 0, 0.36, g + 3.52, scarf)
    p.round(0, g + 3.52, 0, 0.36, g + 3.9, "coal")
    return p


SLEIGH_SCALE = 4.0


def sleigh():
    """A sleigh full of presents, 5 blocks long, facing its front, anchored 1.5 above the ground."""
    p = Piece(SLEIGH_SCALE)
    g = -1.5
    for side in (-1, 1):                                                                  # runners with a curled nose, on two posts each
        x0, x1 = side * 0.95, side * 1.2
        p.box(x0, g + 0.0, -2.3, x1, g + 0.18, 2.1, "gold")
        p.box(x0, g + 0.18, 2.1, x1, g + 0.55, 2.35, "gold")
        p.box(x0, g + 0.55, 2.35, x1, g + 1.0, 2.55, "gold")
        p.box(x0, g + 0.82, 2.0, x1, g + 1.0, 2.35, "gold")
        for z in (-1.5, 1.1):
            p.box(side * 1.0, g + 0.18, z, side * 1.15, g + 0.7, z + 0.2, "gold")
        p.box(side * 0.98, g + 0.9, -1.9, side * 1.22, g + 1.75, 1.3, "red")             # sides
        p.box(side * 0.94, g + 1.75, -1.95, side * 1.28, g + 1.95, 1.35, "gold")         # rail
    p.box(-0.98, g + 0.7, -1.9, 0.98, g + 0.92, 1.9, "red")                              # floor
    p.box(-1.2, g + 0.92, -2.2, 1.2, g + 2.55, -1.9, "red")                              # the high back
    p.box(-1.26, g + 2.55, -2.25, 1.26, g + 2.78, -1.86, "gold")
    p.box(-1.18, g + 0.92, 1.6, 1.18, g + 1.65, 1.9, "red")                              # the dash
    p.box(-1.22, g + 1.65, 1.58, 1.22, g + 1.82, 1.94, "gold")
    p.box(-0.96, g + 0.92, 0.5, 0.96, g + 1.35, 1.0, "green")                            # the seat
    gift(p, -0.35, -1.15, 1.1, 1.15, 1.0, "green", "gold", g + 0.92, turn=22.5)
    gift(p, 0.45, -0.35, 0.9, 0.95, 0.9, "blue", "bulb_w", g + 0.92, turn=-22.5)
    gift(p, -0.45, 0.0, 0.75, 0.7, 0.7, "purple", "gold", g + 0.92)
    gift(p, 0.2, -1.2, 0.8, 0.8, 0.8, "gold", "red", g + 1.95)
    return p


DEER_SCALE = 3.0


def reindeer():
    """A reindeer 3.6 blocks to its antlers' tips, facing its front, anchored 1.8 above the ground."""
    p = Piece(DEER_SCALE)
    g = -1.8
    for side in (-1, 1):
        for z in (-0.75, 0.55):
            p.box(side * 0.22, g + 0.18, z, side * 0.46, g + 1.2, z + 0.24, "fur")
            p.box(side * 0.21, g + 0.0, z - 0.01, side * 0.47, g + 0.18, z + 0.25, "coal")
    p.box(-0.5, g + 1.2, -0.95, 0.5, g + 1.95, 0.9, "fur")                               # body
    p.box(-0.36, g + 1.16, -0.7, 0.36, g + 1.24, 0.65, "cream")
    p.box(-0.16, g + 1.75, -1.12, 0.16, g + 2.1, -0.95, "cream")                         # tail
    p.box(-0.26, g + 1.75, 0.6, 0.26, g + 2.55, 1.05, "fur")                             # neck
    p.box(-0.34, g + 2.4, 0.7, 0.34, g + 2.95, 1.4, "fur")                               # head
    p.box(-0.22, g + 2.4, 1.4, 0.22, g + 2.68, 1.7, "cream")                             # muzzle
    p.box(-0.1, g + 2.58, 1.7, 0.1, g + 2.74, 1.78, "coal")                              # nose
    for side in (-1, 1):
        p.box(side * 0.19, g + 2.72, 1.4, side * 0.3, g + 2.86, 1.43, "coal")            # eyes
        p.box(side * 0.34, g + 2.7, 0.8, side * 0.62, g + 2.92, 0.92, "fur")             # ears
        p.box(side * 0.14, g + 2.95, 0.9, side * 0.26, g + 3.6, 1.02, "cream")           # antlers: a stem and three tines
        p.box(side * 0.26, g + 3.22, 0.9, side * 0.62, g + 3.34, 1.02, "cream")
        p.box(side * 0.5, g + 3.34, 0.9, side * 0.62, g + 3.62, 1.02, "cream")
        p.box(side * 0.14, g + 3.4, 1.02, side * 0.26, g + 3.52, 1.34, "cream")
    p.box(-0.3, g + 1.95, 0.56, 0.3, g + 2.14, 1.09, "red")                              # collar and a bell
    p.box(-0.12, g + 1.76, 1.05, 0.12, g + 1.98, 1.17, "gold")
    return p


# ---- where they stand ---------------------------------------------------------------------------------------------------------------------

C, G = hub.C, hub.G
MID = C + 0.5                                        # the middle of the plaza, in block space


def turn_to(dx, dz):
    return round(math.degrees(math.atan2(dx, dz)) % 360, 3)


def place(out, model, x, y, z, turn=0.0, scale=1.0, lit=False):
    out.append({"model": f"hub_decor/{model}", "at": [round(x, 3), round(y, 3), round(z, 3)], "turn": turn, "scale": round(scale, 4),
                "lit": lit})


def lamp_posts():
    """The plaza's lamps, as hub.plaza() sets them, as the middles of their columns, in order round the plaza."""
    r = hub.PLAZA - 3
    return [(round(C + r * math.cos(math.radians(a))) + 0.5, round(C + r * math.sin(math.radians(a))) + 0.5) for a in range(15, 360, 30)]


def layout():
    out = []
    posts = lamp_posts()
    for i, (x0, z0) in enumerate(posts):                                                  # a garland to the next lamp round
        x1, z1 = posts[(i + 1) % len(posts)]
        dx, dz = x1 - x0, z1 - z0
        s = GARLAND_SCALE * math.hypot(dx, dz) / GARLAND_SPAN
        turn = round(math.degrees(math.atan2(-dz, dx)) % 360, 3)                          # the model's x along the chord
        for model, lit in (("garland", False), ("garland_lights", True)):
            place(out, model, (x0 + x1) / 2, G + 7.6, (z0 + z1) / 2, turn, s, lit)
    for tower, (ox, oz), _ in hub.BAYS:                                                   # a wreath round each gate's emblem
        ey = G + hub.PORTAL_UP + hub.PORTAL_HALF + 9
        bx, _, bz = hub.to_world((ox, oz), hub.BAY_X, ey, hub.WALL_Z[1] + 1)
        x, z = bx + 0.5 - ox * 1.0, bz + 0.5 - oz * 1.0                                   # its back clear of the emblem's face
        for model, lit in (("wreath", False), ("wreath_lights", True)):
            place(out, model, x, ey + 0.5, z, turn_to(-ox, -oz), WREATH_SCALE, lit)
    for tower, (ox, oz), _ in hub.BAYS:                                                   # candy canes down each path, hooks over it
        spots = (13.0, 23.0) if tower == "duskvale" else (13.0, 17.0, 21.0)               # the south path passes the warp pad
        for s in spots:
            for side in (-1, 1):
                ax, az = -oz * side, ox * side
                place(out, "cane", MID + ox * s + ax * 4.5, G + 1.7, MID + oz * s + az * 4.5, turn_to(-ax, -az), CANE_SCALE)
    for n, a in enumerate((0, 45, 135, 180, 225, 270, 315)):                              # presents round the tree; the arch has the south
        dx, dz = math.cos(math.radians(a)), math.sin(math.radians(a))
        place(out, f"gifts_{n % 2}", MID + dx * 8.6, G + 0.8, MID + dz * 8.6, turn_to(dx, dz), GIFT_SCALE)
    for a, scarf in ((135, "red"), (225, "green"), (315, "blue")):                        # snowmen in the hedge's diagonal gaps
        dx, dz = math.cos(math.radians(a)), math.sin(math.radians(a))
        place(out, f"snowman_{scarf}", MID + dx * 24.5, G + 1.9, MID + dz * 24.5, turn_to(-dx, -dz), SNOWMAN_SCALE)
    a = math.radians(47)                                                                  # the sleigh, south-east, heading for the warp pad
    sx, sz = MID + math.cos(a) * 19, MID + math.sin(a) * 19
    hx, hz = -math.sin(a), math.cos(a)
    place(out, "sleigh", sx, G + 1.5, sz, turn_to(hx, hz), SLEIGH_SCALE)
    for side in (-1, 1):
        place(out, "reindeer", sx + hx * 4.4 + hz * side * 0.85, G + 1.8, sz + hz * 4.4 - hx * side * 0.85, turn_to(hx, hz), DEER_SCALE)
    return out


def pieces():
    g, gl = garland()
    w, wl = wreath()
    return {"garland": g, "garland_lights": gl, "wreath": w, "wreath_lights": wl, "cane": cane(), "gifts_0": gifts(0), "gifts_1": gifts(1),
            "snowman_red": snowman("red"), "snowman_green": snowman("green"), "snowman_blue": snowman("blue"), "sleigh": sleigh(),
            "reindeer": reindeer()}


def main():
    TEXTURE.parent.mkdir(parents=True, exist_ok=True)
    paint().save(TEXTURE)
    MODELS.mkdir(parents=True, exist_ok=True)
    counts = {}
    for name, p in pieces().items():
        model = {"textures": {"t": TEX, "particle": TEX}, "elements": p.elements,
                 "display": {"fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}}}
        (MODELS / f"{name}.json").write_text(json.dumps(model, separators=(",", ":")) + "\n", encoding="utf-8")
        counts[name] = len(p.elements)
    placed = layout()
    LAYOUT.write_text(json.dumps({"note": "Written by tools/tower_gen/hub_decor.py.", "tower": "cobbletowers:christmas", "pieces": placed},
                                 indent=1) + "\n", encoding="utf-8")
    print("hub decor boxes:", counts)
    print("displays:", len(placed))


if __name__ == "__main__":
    main()
