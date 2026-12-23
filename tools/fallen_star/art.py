"""Season 1's hub models and textures: Tamsin, the cores of the six lamps, the plaques (soft shapes only), the lamp board, the comet and the weekly looks.

    python tools/fallen_star/art.py --design DIR --cards DIR

DIR is a copy of season1/mock-world/src (Tamsin's skin and the star); --cards holds the six pictures, of which ONLY the outline is read. The plaques in
the pack are a blurred black shape on a coloured ground: no picture of a Keeper leaves this script. Files are numbered 1 to 6 and never named.
A model is built round its own middle (8, 8, 8), in sixteenths, +z its front; the mod turns item displays half round, so that front is the front.
"""
import argparse
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ap = argparse.ArgumentParser()
ap.add_argument("--design", required=True)
ap.add_argument("--cards", required=True)
args = ap.parse_args()
sys.path.insert(0, args.design)
RES = Path(__file__).resolve().parents[2] / "src/main/resources/assets/cobbletowers"
MODELS, TEX = RES / "models/fallen_star", RES / "textures/item/fallen_star"
MODELS.mkdir(parents=True, exist_ok=True)
TEX.mkdir(parents=True, exist_ok=True)
H = lambda c: np.array([int(c[i:i + 2], 16) for i in (1, 3, 5)], float)
rng = np.random.default_rng(1224)

# ---- the painted atlas: 32 px a tile, 16 px a block ------------------------------------------------------------------------------------------
T = 32
TILES = {}
RAMP = {  # four tones, dark to light, and how the tone moves: p patches, h bands, v upright strokes, d diagonal facets
    "stem": ("#8d86a8 #b9b2cf #ddd6ea #f6f1fb", "v"), "cap": ("#3d4fb0 #5673dc #7fa6f5 #b4d4ff", "p"), "gill": ("#6a7fc8 #93b1ee #c6dcff #eef6ff", "v"),
    "spot": ("#a9d8ff #cdeaff #eaf7ff #ffffff", "p"), "ice": ("#4f93cf #79bdf0 #aee0ff #e6f8ff", "d"), "snow": ("#b7cce4 #d5e4f3 #ecf4fb #ffffff", "p"),
    "frost": ("#86b6dc #aed3ef #d2ebfb #f7fdff", "d"), "rock": ("#231b20 #35282c #4b383a #69504c", "p"), "ember": ("#8c2413 #cf4519 #f57a24 #ffb445", "p"),
    "flame": ("#e0591a #fb8d28 #ffc04a #ffe99a", "v"), "hot": ("#ffb83e #ffd86a #fff0a8 #fffbe6", "p"), "brass": ("#7a4a16 #b57722 #e6ab3b #ffe08a", "h"),
    "lens": ("#4fae9f #86dcc8 #c3f7e6 #f4fffb", "h"), "beacon": ("#f4d884 #ffeaa8 #fff7d6 #ffffff", "p"), "sand": ("#b97e2c #dfa945 #f5cd6d #ffe9a6", "p"),
    "glass": ("#94815a #b8a67c #d9cba4 #f3ead0", "d"), "night": ("#151a44 #20285f #2f3a80 #4a58a6", "p"), "starw": ("#ffd75e #ffe88f #fff6c8 #ffffff", "p"),
    "wood": ("#3a2417 #54361f #6e4a2b #8b6239", "h"), "parch": ("#b79a68 #d6bb86 #ead6a6 #f8ebc9", "p"), "moss": ("#2f5a34 #447a40 #609a4e #86ba66", "p"),
    "ink": ("#120e1c #1c1729 #272038 #362d4b", "p"), "copper": ("#2f6d60 #45937f #63b59c #92d6bf", "d"), "red": ("#6a1c24 #a02e30 #cf4a40 #ef8064", "p"),
}
COLS = 6
for i, n in enumerate(RAMP):
    TILES[n] = (i % COLS, i // COLS)
AW, AH = 256, 128                                              # 8 x 4 tiles, 24 used


def grain(kind):
    yy, xx = np.mgrid[0:T, 0:T]
    small = rng.random((T // 4, T // 4)).repeat(4, 0).repeat(4, 1)
    fine = rng.random((T // 2, T // 2)).repeat(2, 0).repeat(2, 1)
    if kind == "h":
        base = np.repeat(rng.random((T // 4, 1)), 4, 0) * .7 + np.where(yy % 8 == 7, -.35, 0) + .25
    elif kind == "v":
        base = np.repeat(rng.random((1, T // 2)), 2, 1) * .7 + .2
    elif kind == "d":
        base = ((xx + yy) // 5 % 3) / 3 + .1
    else:
        base = small * .55 + .25
    return base + (fine - .5) * .34 + (.5 - yy / T) * .22


def atlas(cold=False):
    im = np.zeros((AH, AW, 4), np.uint8)
    im[..., 3] = 255
    im[..., :3] = 90
    global rng
    rng = np.random.default_rng(1224)
    for n, (cs, kind) in RAMP.items():
        c = np.array([H(q) for q in cs.split()])
        g = np.clip(grain(kind) * 4, 0, 3.999).astype(int)
        a = c[g]
        if cold:                                                # an unlit lamp: ash gray with a breath of its own colour
            y = a @ [.3, .59, .11]
            a = (y[..., None] * .82 + a * .18) * .46 + 14
        x, y = TILES[n]
        im[y * T:(y + 1) * T, x * T:(x + 1) * T, :3] = np.clip(a, 0, 255)
    return Image.fromarray(im)


atlas().save(TEX / "season.png")
atlas(True).save(TEX / "season_cold.png")


class Model:
    def __init__(self):
        self.el = []
        self.r = np.random.default_rng(5)

    def box(self, x0, y0, z0, x1, y1, z1, tile, rot=None, faces=None):
        """A box in sixteenths from the middle. rot = (axis, angle, (x, y, z)) with angle one of 22.5 and 45, either way."""
        x0, x1 = sorted((x0, x1)); y0, y1 = sorted((y0, y1)); z0, z1 = sorted((z0, z1))
        tx, ty = TILES[tile]
        f = {}
        for name, (w, h) in dict(north=(x1 - x0, y1 - y0), south=(x1 - x0, y1 - y0), east=(z1 - z0, y1 - y0), west=(z1 - z0, y1 - y0),
                                 up=(x1 - x0, z1 - z0), down=(x1 - x0, z1 - z0)).items():
            if faces and name not in faces:
                continue
            w, h = min(max(w, 1), T), min(max(h, 1), T)
            u, v = int(self.r.integers(0, T - int(math.ceil(w)) + 1)), int(self.r.integers(0, T - int(math.ceil(h)) + 1))
            u += tx * T; v += ty * T
            f[name] = {"uv": [round(u * 16 / AW, 4), round(v * 16 / AH, 4), round((u + w) * 16 / AW, 4), round((v + h) * 16 / AH, 4)], "texture": "#t"}
        self.put([x0, y0, z0], [x1, y1, z1], f, rot)
        return self

    def put(self, lo, hi, faces, rot=None):
        fr, to = [round(v + 8, 4) for v in lo], [round(v + 8, 4) for v in hi]
        assert all(-16 <= v <= 32 for v in fr + to), (fr, to)
        e = {"from": fr, "to": to, "faces": faces}
        if rot:
            assert abs(rot[1]) in (22.5, 45), rot
            e["rotation"] = {"axis": rot[0], "angle": rot[1], "origin": [round(v + 8, 4) for v in rot[2]]}
        self.el.append(e)

    def round(self, y0, r, y1, tile, x=0, z=0):
        """A round slab: a square and its twin turned, a hair shorter, so the tops never share a plane."""
        s = r * .92
        self.box(x - r * .72, y0, z - r, x + r * .72, y1, z + r, tile)
        self.box(x - r, y0 + .02, z - r * .72, x + r, y1 - .02, z + r * .72, tile)
        self.box(x - s * .7, y0 + .04, z - s, x + s * .7, y1 - .04, z + s, tile, ("y", 45, (x, 0, z)))
        return self

    def save(self, name, texture="season", also=()):
        for n, t in ((name, texture), *also):
            (MODELS / f"{n}.json").write_text(json.dumps({"textures": {"t": f"cobbletowers:item/fallen_star/{t}", "particle": f"cobbletowers:item/fallen_star/{t}"},
                                                          "elements": self.el}, separators=(",", ":")) + "\n", encoding="utf8", newline="\n")


def core(n, m):
    m.save(f"lamp_{n}_lit", "season", ((f"lamp_{n}_dark", "season_cold"),))


# ---- the lamp cores: they stand in a glass case two cells high, 13 sixteenths wide at the most (6.4 from the middle), y from -15 to 15 --------------
def mushroom(m, x, y, z, k, cap="cap"):
    m.box(x - 1.3 * k, y, z - 1.3 * k, x + 1.3 * k, y + 6 * k, z + 1.3 * k, "stem")
    m.round(y + 5 * k, 4.4 * k, y + 7.4 * k, cap, x, z)
    m.round(y + 7.4 * k, 3.1 * k, y + 9.2 * k, cap, x, z)
    m.box(x - 1.5 * k, y + 9.2 * k, z - 1.5 * k, x + 1.5 * k, y + 10 * k, z + 1.5 * k, cap)
    m.box(x - 3.1 * k, y + 4.6 * k, z - 3.1 * k, x + 3.1 * k, y + 5.06 * k, z + 3.1 * k, "gill")
    for a, b, h, s in ((1.4, 4.43, 6, .9), (-2.0, 4.43, 6.3, .7), (-1.1, -4.43, 6, .9)):
        m.box(x + (a - s) * k, y + (h - s) * k, z + (b - .12) * k, x + (a + s) * k, y + (h + s) * k, z + (b + .12) * k, "spot")
        m.box(x + (b - .12) * k, y + (h - s) * k, z + (a - s) * k, x + (b + .12) * k, y + (h + s) * k, z + (a + s) * k, "spot")


m = Model().round(-15, 5.6, -13, "moss")
mushroom(m, -.6, -13, .4, 1.36)
mushroom(m, 3.2, -13.05, -3.2, .5)
mushroom(m, -3.6, -13.1, -3.4, .4)
m.box(-2, 6, -1, 2, 7.6, 1, "spot").box(-3.4, 7.5, -.9, -1.4, 12.4, .9, "spot").box(-2.1, 12.2, -.98, 1.9, 13.8, .98, "spot")          # a small moon over it
core(1, m)

m = Model().round(-15, 5.8, -12.6, "snow").round(-12.6, 3.8, -11, "snow")
m.box(-2, -11.5, -2, 2, 10, 2, "ice", ("y", 45, (0, 0, 0))).box(-1.2, 10, -1.2, 1.2, 13.4, 1.2, "frost", ("y", 45, (0, 0, 0)))
for x, z, h, s, r in ((3.0, 1.0, 3, 1.4, ("z", -22.5, (3, -12, 1))), (-3.0, .4, 0, 1.3, ("z", 22.5, (-3, -12, .4))), (.4, 3.2, -1, 1.3, ("x", 22.5, (.4, -12, 3.2))),
                      (-.6, -3.1, 1.6, 1.35, ("x", -22.5, (-.6, -12, -3.1)))):
    m.box(x - s, -13, z - s, x + s, h - 4, z + s, "ice", r).box(x - s * .55, h - 4, z - s * .55, x + s * .55, h - 1.6, z + s * .55, "frost", r)
core(2, m)

m = Model().round(-15, 5.8, -12, "rock").round(-12, 4.4, -9.6, "ember")
for x, z, s in ((4.2, 2.6, 1.7), (-4.0, 3.0, 1.5), (-3.2, -3.8, 1.8), (3.4, -3.6, 1.4)):
    m.box(x - s, -12.4, z - s, x + s, -8.8 + s * .3, z + s, "rock", ("y", 22.5, (x, 0, z)))
m.box(-3.2, -9.8, -3.2, 3.2, -2, 3.2, "flame", ("y", 22.5, (0, 0, 0))).box(-2.4, -2.2, -2.4, 2.4, 4, 2.4, "flame", ("y", 45, (0, 0, 0)))
m.box(-1.5, 3.8, -1.5, 1.5, 9, 1.5, "hot", ("y", 22.5, (0, 0, 0))).box(-.8, 8.8, -.8, .8, 12.6, .8, "hot")
for x, z, h in ((3.6, .8, 1), (-3.5, -.6, 3), (.7, -3.7, -1), (-.8, 3.6, 0)):
    m.box(x - .9, -9.4, z - .9, x + .9, h, z + .9, "ember", ("y", 45, (x, 0, z)))
core(3, m)

m = Model().round(-15, 5.6, -13.4, "brass")
m.round(-13.4, 3.6, -8, "brass").round(-8, 5.2, -7, "brass")
for k, (r, h) in enumerate(((3.0, 2.0), (4.2, 2.2), (4.9, 2.6), (4.2, 2.2), (3.0, 2.0))):                                               # a stepped lens
    y = -7 + sum((2.0, 2.2, 2.6, 2.2, 2.0)[:k])
    m.round(y + .06, r, y + h - .06, "lens")
m.box(-1.4, -6.5, -1.4, 1.4, 4, 1.4, "beacon")
m.round(4, 5.2, 5.2, "brass").round(5.2, 3.6, 7.6, "brass").box(-1.6, 7.6, -1.6, 1.6, 9.6, 1.6, "brass").box(-.6, 9.6, -.6, .6, 13, .6, "beacon")
for x, z in ((4.6, 0), (-4.6, 0), (0, 4.6), (0, -4.6)):
    m.box(x - .55, -7.2, z - .55, x + .55, 4.2, z + .55, "brass", ("y", 45, (x, 0, z)))
core(4, m)

m = Model().round(-15, 5.8, -12.8, "brass").round(12.2, 5.8, 14.4, "brass")
for x, z in ((4, 4), (-4, 4), (4, -4), (-4, -4)):
    m.box(x - .75, -12.9, z - .75, x + .75, 12.3, z + .75, "brass").box(x - 1.15, -1.1, z - 1.15, x + 1.15, 1.1, z + 1.15, "brass")
for y0, y1, r in ((-12.8, -9.4, 3.9), (-9.4, -6.4, 3.1), (-6.4, -4, 2.1), (-4, 3.4, .55), (3.4, 5.6, 1.7), (5.6, 8, 2.6), (8, 9.8, 3.3)):  # the sand itself, no glass
    m.round(y0, r, y1, "sand")
m.round(11.2, 4.1, 12.2, "glass")
core(5, m)

m = Model().round(-15, 5.4, -13, "night").round(-13, 2.2, -8, "brass").round(-8, 3.4, -7, "brass")
for k in range(8):                                                                                                                       # a ring of brass, upright
    a = math.radians(k * 45); r = 6.0; x, y = math.cos(a) * r, math.sin(a) * r + 1
    if k % 2 == 0:
        q = (.7, 2.5) if k % 4 == 0 else (2.5, .7)
        m.box(x - q[0], y - q[1], -.8, x + q[0], y + q[1], .8, "brass")
    else:
        m.box(x - .66, y - 2.5, -.76, x + .66, y + 2.5, .76, "brass", ("z", 45 if k in (1, 5) else -45, (x, y, 0)))
m.box(-1.7, -.7, -1.7, 1.7, 2.7, 1.7, "starw", ("y", 45, (0, 1, 0)))
for ax, s in (("z", 45), ("z", -45)):
    m.box(-.8, -3.4, -.8, .8, 5.4, .8, "starw", (ax, s, (0, 1, 0)))
m.box(-.78, -3.9, -.78, .78, 5.9, .78, "starw").box(-3.4, .2, -.82, 3.4, 1.8, .82, "starw")
m.box(-.7, 7.6, -.7, .7, 9, .7, "starw", ("z", 45, (0, 8.3, 0))).box(-3.4, 10, 1.2, -2.4, 11, 2.2, "starw").box(2.8, 11.6, -2, 3.6, 12.4, -1.2, "starw")
core(6, m)

# ---- the weekly looks -------------------------------------------------------------------------------------------------------------------------
for i, spec in enumerate((((0, 0, 1.15), (5, 3, .7), (-4.6, 2, .55), (1.6, -5.4, .62)), ((0, 0, .85), (-5.6, -2, 1.0), (4, -4.2, .5)), ((0, 1, 1.5), (6, -3, .6), (-6, -2.6, .75), (-2, 7, .5)))):
    m = Model()
    for x, z, k in spec:
        mushroom(m, x, -8.3 - k * .1, z, k)
    m.save(f"mushrooms_{i + 1}")
for i, spec in enumerate((((0, 0, 9, 2.2), (-6, 5, 5, 1.6), (6, -4, 5.6, 1.4), (1, -1, 5, 3.6)), ((0, 0, 7, 1.8), (7, 3, 5, 1.2), (-5, -5, 5.6, 1.5)))):
    m = Model()
    for k, (x, z, r, h) in enumerate(spec):
        m.round(-8.3 - k * .1, r, -8 + h, "snow", x, z)
    m.save(f"drift_{i + 1}")
m = Model()
for x, h, s in ((-13, 7, 1.2), (-9.4, 12, 1.5), (-5, 5, 1), (-1.4, 10, 1.4), (3, 14, 1.6), (7, 6, 1.1), (10.6, 9, 1.3), (14, 4, .9)):
    m.box(x - s, 8 - h * .45, -s, x + s, 8, s, "frost", ("y", 45, (x, 0, 0))).box(x - s * .6, 8 - h * .8, -s * .6, x + s * .6, 8 - h * .45, s * .6, "ice", ("y", 45, (x, 0, 0)))
    m.box(x - s * .25, 8 - h, -s * .25, x + s * .25, 8 - h * .8, s * .25, "ice")
m.save("icicles")
# the clock on the turret: a dial in a brass rim; its hands are models of their own that turn round their middle
m = Model()
for w, h in ((23.9, 9.9), (9.8, 23.8), (21, 15), (15.2, 20.9), (18.4, 18.3)):
    m.box(-w, -h, -2, w, h, -.4 + (w + h) / 400, "brass")
for w, h in ((20.6, 9), (9.1, 20.5), (18, 13.6), (13.7, 17.9), (16, 15.9)):
    m.box(-w, -h, -.3, w, h, .4 + (w + h) / 400, "parch")
for k in range(12):
    a = math.radians(k * 30); x, y = math.sin(a) * 16.6, math.cos(a) * 16.6; s = 1.5 if k % 3 == 0 else .8
    m.box(x - s, y - s, .3, x + s, y + s, .9 + k * .002, "ink")
m.save("clock_dial")
Model().box(-1, -3, 1.1, 1, 13, 1.7, "ink").box(-2, 10, 1.0, 2, 11.6, 1.6, "ink").save("clock_minute")
Model().box(-1.4, -3, 1.9, 1.4, 8.6, 2.5, "red").box(-2.2, -2.2, 1.85, 2.2, 2.2, 2.9, "brass", ("z", 45, (0, 0, 0))).save("clock_hour")
# the lamp board: dark night in a brass and wood frame, 3 blocks wide in the model, drawn larger
m = Model().box(-21, -11, -1.4, 21, 11, -.4, "night").box(-22, -12, -1.6, 22, -10, .4, "wood").box(-22, 10, -1.62, 22, 12, .42, "wood")
m.box(-22, -10, -1.58, -20, 10, .38, "wood").box(20, -10, -1.58, 22, 10, .38, "wood")
for x in (-21, 21):
    for y in (-11, 11):
        m.box(x - 1.6, y - 1.6, -1.7, x + 1.6, y + 1.6, .8, "brass", ("z", 45, (x, y, 0)))
m.box(-3, 11, -.9, 3, 13, .9, "brass").box(-1.2, 12.6, -.7, 1.2, 15, .7, "starw", ("z", 45, (0, 13.8, 0)))
m.save("board")
# the picture frame every plaque hangs in: 2 x 2.4 blocks, drawn at scale 2; the picture is a model of its own
m = Model()
W2, H2 = 16, 19
m.box(-W2, -H2, -1, W2, -H2 + 1.2, .5, "brass").box(-W2, H2 - 1.2, -1.02, W2, H2, .52, "brass").box(-W2, -H2 + 1.2, -.98, -W2 + 1.2, H2 - 1.2, .48, "brass")
m.box(W2 - 1.2, -H2 + 1.2, -.98, W2, H2 - 1.2, .48, "brass").box(-W2 + .4, -H2 + .4, -1.2, W2 - .4, H2 - .4, -.6, "wood")
m.save("plaque_frame")

# ---- the plaques ------------------------------------------------------------------------------------------------------------------------------
KEEP = ("mycelune", "rimewyrm", "anvilox", "pharolume", "chronubis", "orrowl")
HUE = [H(c) for c in ("#d88cf0", "#9fe0ff", "#ff9a3a", "#fff0a0", "#f0c060", "#8a9cff")]
BLACK = np.array([7, 7, 16.])


def label(m):
    seen = np.zeros(m.shape, int); n = 0
    for y0, x0 in zip(*np.nonzero(m)):
        if seen[y0, x0]:
            continue
        n += 1; st = [(y0, x0)]; seen[y0, x0] = n
        while st:
            y, x = st.pop()
            for a, b in ((y + 1, x), (y - 1, x), (y, x + 1), (y, x - 1)):
                if 0 <= a < m.shape[0] and 0 <= b < m.shape[1] and m[a, b] and not seen[a, b]:
                    seen[a, b] = n; st.append((a, b))
    return seen, n


def soft(m, s):
    return np.asarray(Image.fromarray((m * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(s)), np.float32) / 255


def shape(name, n):
    """keeper() of mock-screens/src/pages.py: alpha only is read, crumbs dropped, holes closed, small points rounded away."""
    al = Image.open(Path(args.cards) / f"species_{name}.png").getchannel("A"); al = al.crop(al.getbbox()); k = n / max(al.size)
    m = np.pad(np.asarray(al.resize((max(1, round(al.width * k)), max(1, round(al.height * k))), Image.BOX)) > 105, 3)
    s, _ = label(m); z = np.bincount(s.ravel()); z[0] = 0; m = s == z.argmax()
    m = np.pad(m, 9); m = soft(m, 1.35 * n / 80) > .43
    s, _ = label(m); z = np.bincount(s.ravel()); z[0] = 0; m = s == z.argmax(); s, _ = label(~m); m = s != s[0, 0]
    return m


for i, name in enumerate(KEEP):
    PW, PH = 80, 96
    m = shape(name, 62)
    ys, xs = np.nonzero(m); m = m[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
    full = np.zeros((PH, PW), bool); oy, ox = 9 + (62 - m.shape[0]) // 2, (PW - m.shape[1]) // 2
    full[oy:oy + m.shape[0], ox:ox + m.shape[1]] = m
    body = np.clip(soft(full, 2.1) * 1.2 - .08, 0, 1)[..., None]; halo = np.clip(soft(full, 5) * 1.4, 0, 1)[..., None]
    yy, xx = np.mgrid[0:PH, 0:PW]; r = np.hypot((xx - PW / 2) / 42, (yy - 42) / 50)
    noise = np.random.default_rng(i).normal(0, 4, (PH // 2, PW // 2, 1)).repeat(2, 0).repeat(2, 1)
    for state, k, g in (("dark", .22, .20), ("lit", .74, .5), ("met", .92, .95)):
        base = HUE[i] * k + np.array([20, 16, 34.]) * (1 - k)
        a = base[None, None] * (1.16 - .72 * np.clip(r, 0, 1))[..., None] + noise
        a = a + (HUE[i] * .5 + 110 - a) * halo * g * .5
        if state == "met":                                       # met: the shape stays a shape, but it holds stars now and a gold rim
            rim = np.exp(-(((soft(full, 2.4) - .46) / .15) ** 2))[..., None]    # drawn from the same blur as the black one: no finer edge
            q = np.random.default_rng(40 + i); st = np.zeros((PH, PW, 1))
            for _ in range(44):
                y, x = q.integers(4, 72), q.integers(4, PW - 4); st[y, x] = q.uniform(.4, 1)
            a = a * (1 - body) + (BLACK * .6 + HUE[i] * .22 + 235 * st) * body
            a = a * (1 - rim) + np.array([255, 226, 130.]) * rim
        else:
            a = a * (1 - body) + BLACK * body
        a[76:, :] = a[76:, :] * .16 + np.array([14, 11, 22.]) * .84
        im = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)).convert("RGBA")
        if state != "met":
            for n in range(3):
                for j, row in enumerate((".###.", "#...#", "...#.", "..#..", ".....", "..#..")):
                    for c, ch in enumerate(row):
                        if ch == "#":
                            im.putpixel((PW // 2 - 11 + n * 8 + c + 1, 83 + j), (244, 234, 214, 255))
        im.save(TEX / f"plaque_{i + 1}_{state}.png")
        t = Model(); t.put([-W2 + 1.1, -H2 + 1.1, -.55], [W2 - 1.1, H2 - 1.1, -.35], {"south": {"uv": [0, 0, 16, 16], "texture": "#t"}})
        t.save(f"plaque_{i + 1}_{state}", f"plaque_{i + 1}_{state}")

# ---- Tamsin ------------------------------------------------------------------------------------------------------------------------------------
import tamsin  # noqa: E402

tamsin.skin().save(TEX / "tamsin.png")


def limb(m, f, t, uv, inf=0, pivot=(0, 0, 0)):
    w, h, d = [t[i] - f[i] for i in range(3)]; U, V = uv
    R = dict(up=(d, 0, w, d), down=(d + w, 0, w, d), west=(0, d, d, h), south=(d, d, w, h), east=(d + w, d, d, h), north=(2 * d + w, d, w, h))
    skin = Image.open(TEX / "tamsin.png")
    F = {}
    for k, (x, y, a, b) in R.items():
        if skin.crop((U + x, V + y, U + x + a, V + y + b)).getchannel("A").getextrema()[1] == 0:
            continue
        F[k] = {"uv": [(U + x) / 4, (V + y) / 4, (U + x + a) / 4, (V + y + b) / 4], "texture": "#t"}
    m.put([f[i] - inf - pivot[i] for i in range(3)], [t[i] + inf - pivot[i] for i in range(3)], F)


def skin_box(m, f, t, px, pivot, rot=None):
    """A box painted with one small patch of the skin."""
    x, y, a, b = px
    m.put([f[i] - pivot[i] for i in range(3)], [t[i] - pivot[i] for i in range(3)],
          {d: {"uv": [x / 4, y / 4, (x + a) / 4, (y + b) / 4], "texture": "#t"} for d in ("up", "down", "north", "south", "east", "west")},
          (rot[0], rot[1], tuple(rot[2][i] - pivot[i] for i in range(3))) if rot else None)


NECK, SHR, SHL = (0, 24, 0), (-6, 22, 0), (6, 22, 0)
m = Model(); limb(m, (-4, 24, -4), (4, 32, 4), (0, 0), pivot=NECK)
skin_box(m, (-2.5, 29, -7.4), (2.5, 34, -3.6), (24, 8, 5, 5), NECK)                                  # the bun, and a pen through it
skin_box(m, (-5.5, 32, -6), (5.5, 32.9, -5.1), (24, 30, 1, 1), NECK, ("z", 22.5, (0, 32, -5)))
m.save("tamsin_head", "tamsin")
m = Model(); P0 = (0, 12, 0)
limb(m, (-4, 12, -2), (4, 24, 2), (16, 16), pivot=P0); limb(m, (-4, 0, -2), (0, 12, 2), (0, 16), pivot=P0); limb(m, (0, 0, -2), (4, 12, 2), (16, 48), pivot=P0)
limb(m, (-4, 0, -2), (0, 12, 2), (0, 32), .35, P0); limb(m, (0, 0, -2), (4, 12, 2), (0, 48), .4, P0)
m.save("tamsin_body", "tamsin")
m = Model(); limb(m, (-8, 12, -2), (-4, 24, 2), (40, 16), pivot=SHR)
m.save("tamsin_arm_right", "tamsin")
m = Model(); limb(m, (4, 12, -2), (8, 24, 2), (32, 48), pivot=SHL)
m.save("tamsin_arm_left", "tamsin")
Model().box(-6, -1, -1, 6, 1, 1, "parch").box(-1, -1.2, -1.2, 1, 1.2, 1.2, "red").save("tamsin_map")

# ---- the comet: star, glow and tail in ONE picture, so nothing sorts or fights ----------------------------------------------------------------------
import comet  # noqa: E402

N, CXY = 128, (40, 88)


def comet_png(name, star_px, glow, tail, day=False, seed=3):
    yy, xx = np.mgrid[0:N, 0:N]; r = np.hypot(xx - CXY[0], yy - CXY[1])
    al = (np.exp(-(r / (star_px * .62)) ** 2) * .62 + np.exp(-r / (star_px * .55)) * .22) * glow
    al *= np.clip((min(CXY[0], N - CXY[1]) - r) / 8, 0, 1)                                              # it ends inside the picture
    col = np.repeat(np.array([[[255, 214, 128.]]]), N, 0).repeat(N, 1)
    if tail:
        t = np.asarray(comet.tail(N, N, *CXY, star_px * 1.1, tail, 1, 1.15, -45, seed)).astype(float)[:N, :N] / 255
        ta = t.max(-1); tc = np.where(ta[..., None] > .02, t / np.maximum(ta, .02)[..., None], 0) * 255
        edge = np.clip(np.minimum(N - xx, yy + 1) / 14, 0, 1); ta = ta * edge
        both = 1 - (1 - al) * (1 - ta); col = (col * al[..., None] + tc * ta[..., None]) / np.maximum(al + ta, 1e-4)[..., None]; al = both
    al = np.floor(np.clip(al, 0, 1) * 12 + np.random.default_rng(seed).random(al.shape) * .8) / 12
    al = np.where(al < .12, 0, al) * (.62 if day else .92)
    out = np.dstack([col, al * 255])
    if star_px < 14:
        d = np.abs(xx - CXY[0]) * np.abs(yy - CXY[1]) * 3 + np.abs(xx - CXY[0]) + np.abs(yy - CXY[1])
        out[d <= star_px] = (255, 226, 130, 255); out[np.abs(xx - CXY[0]) + np.abs(yy - CXY[1]) <= max(1, star_px // 4)] = (255, 252, 232, 255)
    else:
        s = np.asarray(comet.star(star_px)).astype(float); q = s[..., 3] > 0; y0, x0 = CXY[1] - star_px // 2, CXY[0] - star_px // 2
        reg = out[y0:y0 + star_px, x0:x0 + star_px]; reg[q, :3] = s[q][:, :3]; reg[q, 3] = 205 if day else 255
    Image.fromarray(np.clip(out, 0, 255).astype(np.uint8)).save(TEX / f"{name}.png")
    m = Model(); m.put([-8, -8, 0], [8, 8, 0], {"south": {"uv": [0, 0, 16, 16], "texture": "#t"}}); m.save(name, name)


comet_png("comet_spark", 9, 1.0, 0)
comet_png("comet_tail", 34, 1.0, 104)
comet_png("comet_big", 56, .85, 112)
comet_png("comet_day", 56, .35, 112, day=True)
# the far beam of week 7: light that thins out toward its ends, on two crossed sheets
yy, xx = np.mgrid[0:16, 0:128]
a = np.clip(1 - np.abs(yy - 7.5) / 8, 0, 1) ** 1.3 * (1 - xx / 128) ** 1.2; a = np.floor(a * 9) / 9 * .62
im = np.zeros((16, 128, 4)); im[..., :3] = (255, 240, 190); im[..., 3] = np.where(a < .1, 0, a) * 255
Image.fromarray(im.astype(np.uint8)).save(TEX / "beam.png")
m = Model()
both = {"uv": [0, 0, 16, 16], "texture": "#t"}
m.put([0, -1.2, 0], [24, 1.2, 0], {"south": both, "north": {"uv": [16, 0, 0, 16], "texture": "#t"}})
m.put([0, 0, -1.2], [24, 0, 1.2], {"up": both, "down": both})
m.save("beam", "beam")
print("models", len(list(MODELS.glob("*.json"))), "textures", len(list(TEX.glob("*.png"))), sum(p.stat().st_size for p in TEX.glob("*.png")) // 1024, "KB")
