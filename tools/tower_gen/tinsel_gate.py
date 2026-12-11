"""Tinselpeak's hub gate (P60, owner's pick 6 Dec 2026: the Gingerbread Arch): an iced gingerbread arch on the fountain's south rim, drawn by one
item display while Tinselpeak is open. The concept is tools/tower_gen/tinsel_gate_concepts.py (panel A); this is the same arch, one block lower
so its snow cap passes under the Community Tree's lowest tier.

Writes, beside the mod's other hub art:
- assets/cobbletowers/textures/item/tinsel_gate.png: a painted atlas, one 64 px tile a material (16 px a block);
- assets/cobbletowers/models/tinsel_gate/arch.json: the arch.
Where it stands (the event gate's walk-in box, its back and host spots, the display's position and scale, the sign) is in hub.py's layout().

The arch's own frame: x across (0 is the gate's middle), y up from the hub's walking level, z through the gate (+z is its front, toward the
warp pad). No face lies on a whole-block line, so none can fight with a hub block it stands in or beside.
Usage: python tools/tower_gen/tinsel_gate.py
"""
import json
import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "src/main/resources"
MODEL = RES / "assets/cobbletowers/models/tinsel_gate/arch.json"
TEXTURE = RES / "assets/cobbletowers/textures/item/tinsel_gate.png"
TEX = "cobbletowers:item/tinsel_gate"

SCALE = 5.0                 # the display's scale: a model unit is 5/16 of a block
CENTRE_Y = 6.75             # the display stands this far above the walking level; the arch's middle height
V = 0.5                     # the arch's ring is laid in half-block voxels
PILLAR_TOP = 6.0            # where the arch springs (the concept's 7, less one: the snow cap clears the tree's skirt)
RUN = 8                     # at most this many voxels merge into one box (4 blocks: one tile)
TILE = 64                   # px a tile; the atlas is 4 x 4 tiles
PX = 256

# a tile per material: its painted look and its place in the atlas (column, row)
TILES = {"ginger": (0, 0), "icing": (1, 0), "snow": (2, 0), "mint": (3, 0),
         "red": (0, 1), "green": (1, 1), "gold": (2, 1), "gold_d": (3, 1),
         "wood": (0, 2), "plaque": (1, 2), "ginger_d": (2, 2)}


def clamp(c):
    return tuple(max(0, min(255, int(v))) for v in c)


def paint() -> Image.Image:
    """Cartoon textures: flat bright bases, a few darker and lighter flecks, no noise that reads as grime at a distance."""
    rnd = random.Random(2512)
    img = Image.new("RGBA", (PX, PX), (0, 0, 0, 0))
    p = img.load()

    def tile(name, f):
        cx, cy = TILES[name]
        for x in range(TILE):
            for y in range(TILE):
                p[cx * TILE + x, cy * TILE + y] = clamp(f(x, y)) + (255,)

    def speckled(base, dark, light, dark_p, light_p):
        def f(x, y):
            r = rnd.random()
            c = dark if r < dark_p else (light if r < dark_p + light_p else base)
            j = rnd.randint(-4, 4)
            return (c[0] + j, c[1] + j, c[2] + j)
        return f

    tile("ginger", speckled((178, 106, 54), (138, 76, 36), (204, 134, 74), 0.10, 0.06))
    tile("ginger_d", speckled((150, 86, 42), (118, 64, 30), (172, 104, 54), 0.10, 0.05))
    tile("icing", speckled((252, 250, 244), (222, 226, 236), (255, 255, 255), 0.08, 0.0))
    tile("snow", speckled((242, 246, 252), (206, 220, 238), (255, 255, 255), 0.12, 0.08))
    tile("red", speckled((214, 50, 48), (170, 30, 36), (246, 120, 110), 0.06, 0.05))
    tile("green", speckled((64, 156, 84), (40, 116, 60), (130, 206, 140), 0.06, 0.05))
    tile("gold", speckled((244, 196, 66), (210, 150, 40), (255, 236, 150), 0.07, 0.06))
    tile("gold_d", speckled((222, 164, 42), (184, 126, 30), (246, 204, 90), 0.08, 0.04))

    def mint(x, y):                                                          # peppermint: red and white bands on the diagonal
        band = ((x + y) // 8) % 2
        c = (214, 44, 46) if band else (250, 248, 244)
        return c if rnd.random() > 0.05 else (c[0] - 18, c[1] - 18, c[2] - 18)
    tile("mint", mint)

    def wood(x, y):                                                          # planks, four to a block
        if y % 4 == 3:
            return (96, 54, 28)
        grain = (x * 3 + (y // 4) * 17) % 13 == 0
        base = (128, 76, 40) if (y // 4) % 2 else (138, 84, 44)
        return (base[0] - 16, base[1] - 12, base[2] - 8) if grain else base
    tile("wood", wood)

    def plaque(x, y):                                                        # cream with a thin gold edge, a block high
        if y % 16 in (0, 15):
            return (214, 168, 64)
        return (246, 234, 204) if rnd.random() > 0.06 else (232, 216, 180)
    tile("plaque", plaque)
    return img


def unit(b, along_y=False):
    """Blocks in the arch's frame to model units: the model's middle (8) is the display's position."""
    return 8 + (b - (CENTRE_Y if along_y else 0.0)) * 16 / SCALE


def faces(name, dx, dy, dz):
    """Each face shows its own size of the material's tile (16 px a block), so the texture keeps one density everywhere."""
    cx, cy = TILES[name]
    u0, v0 = cx * 4, cy * 4                                                  # UV units: 16 to the atlas, 4 to a tile, 1 to a block

    def uv(w, h):
        assert w <= 4.001 and h <= 4.001, (name, w, h)
        return [round(u0, 4), round(v0, 4), round(u0 + w, 4), round(v0 + h, 4)]
    return {"north": {"uv": uv(dx, dy), "texture": "#t"}, "south": {"uv": uv(dx, dy), "texture": "#t"},
            "east": {"uv": uv(dz, dy), "texture": "#t"}, "west": {"uv": uv(dz, dy), "texture": "#t"},
            "up": {"uv": uv(dx, dz), "texture": "#t"}, "down": {"uv": uv(dx, dz), "texture": "#t"}}


class Arch:
    def __init__(self):
        self.elements = []

    def box(self, x0, y0, z0, x1, y1, z1, name):
        x0, x1 = sorted((x0, x1))
        z0, z1 = sorted((z0, z1))
        self.elements.append({"from": [round(unit(x0), 4), round(unit(y0, True), 4), round(unit(z0), 4)],
                              "to": [round(unit(x1), 4), round(unit(y1, True), 4), round(unit(z1), 4)],
                              "faces": faces(name, x1 - x0, y1 - y0, z1 - z0)})

    def pair(self, x0, y0, z0, x1, y1, z1, name):
        """A box and its mirror across the gate's middle: the arch is the same on both sides."""
        self.box(x0, y0, z0, x1, y1, z1, name)
        self.box(-x1, y0, z0, -x0, y1, z1, name)


def ring_cell(i, j):
    """What the half-block cell (i, j) of the arch's ring is, or None: the ring between radius 3 and 5.5 (iced past 5), snow on its crown."""
    x, y = i * V + 0.25, j * V + 0.25
    r = math.hypot(x, y * 1.05)
    if 3.0 <= r <= 5.5:
        return "icing" if r > 5.0 else ("ginger_d" if r < 3.4 else "ginger")
    if 5.5 < r <= 6.0 and j > 2:
        return "snow"
    return None


def build() -> Arch:
    a = Arch()
    h = PILLAR_TOP
    # the plinths: peppermint blocks, iced on top; their faces sit between whole-block lines (the rim is blocks under them)
    a.pair(2.55, 0.0, -1.45, 5.45, 1.3, 1.45, "mint")
    a.pair(2.7, 1.3, -1.3, 5.3, 1.75, 1.3, "icing")
    a.pair(3.0, 1.75, -1.0, 5.0, 4.0, 1.0, "ginger")                         # the shaft in two (a tile is four blocks)
    a.pair(3.0, 4.0, -1.0, 5.0, h, 1.0, "ginger")
    for y in (3.25, 4.75):                                                   # icing bands, and drips down the front and back
        a.pair(2.8, y, -1.2, 5.2, y + 0.4, 1.2, "icing")
        for x0 in (3.05, 4.15):
            a.pair(x0, y - 0.45, 1.0, x0 + 0.4, y, 1.15, "icing")
            a.pair(x0 + 0.3, y - 0.45, -1.15, x0 + 0.7, y, -1.0, "icing")
    # the ring: half-block cells merged into runs along x, each run one material, each half mirrored from the right one
    for j in range(0, 13):
        i = 0
        while i < 13:
            m = ring_cell(i, j)
            if m is None:
                i += 1
                continue
            k = i
            while k + 1 < 13 and ring_cell(k + 1, j) == m and k + 1 - i < RUN:
                k += 1
            x0, x1 = i * V, (k + 1) * V
            y0 = h + j * V
            if i == 0:                                                       # a run on the middle joins its mirror: one box across
                a.box(-x1, y0, -1.0, x1, y0 + V, 1.0, m) if 2 * x1 <= 4 else a.pair(x0, y0, -1.0, x1, y0 + V, 1.0, m)
            else:
                a.pair(x0, y0, -1.0, x1, y0 + V, 1.0, m)
            i = k + 1
    # gumdrops on both faces of the ring, mirrored by their angles: red at the feet, green, a gold one at the top
    for ang, m in ((25, "red"), (55, "green"), (90, "gold")):
        t = math.radians(ang)
        x, y = 4.25 * math.cos(t), 4.25 * math.sin(t) / 1.05
        for z0, z1 in ((1.0, 1.45), (-1.45, -1.0)):
            if ang == 90:
                a.box(-0.4, h + y - 0.35, z0, 0.4, h + y + 0.45, z1, m)
            else:
                a.pair(x - 0.4, h + y - 0.35, z0, x + 0.4, h + y + 0.45, z1, m)
    # the bell under the crown: a cap, a body, a rim, a clapper
    a.box(-0.2, h + 2.55, -0.2, 0.2, h + 3.1, 0.2, "gold_d")
    a.box(-0.6, h + 1.55, -0.6, 0.6, h + 2.55, 0.6, "gold")
    a.box(-0.85, h + 1.15, -0.85, 0.85, h + 1.55, 0.85, "gold_d")
    a.box(-0.2, h + 0.85, -0.2, 0.2, h + 1.15, 0.2, "gold_d")
    # the sign board, planted in the snow on the crown; its plaque carries the TINSELPEAK text display
    a.pair(0.0, h + 5.05, 0.45, 2.6, h + 6.5, 1.1, "wood")       # wider than the snow run under it: no shared face
    a.pair(0.0, h + 5.25, 1.1, 2.0, h + 6.25, 1.3, "plaque")
    return a


SIGN = {"x": 0.0, "y": PILLAR_TOP + 5.5, "z": 1.32, "scale": 2.0}              # the text's foot, on the plaque's face


def main():
    TEXTURE.parent.mkdir(parents=True, exist_ok=True)
    paint().save(TEXTURE)
    a = build()
    for e in a.elements:
        for v in e["from"] + e["to"]:
            assert -16 <= v <= 32, e
    MODEL.parent.mkdir(parents=True, exist_ok=True)
    model = {"textures": {"t": TEX, "particle": TEX}, "elements": a.elements,
             "display": {"fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}}}
    MODEL.write_text(json.dumps(model, separators=(",", ":")) + "\n", encoding="utf-8")
    print(f"tinsel gate: {len(a.elements)} boxes")


if __name__ == "__main__":
    main()
