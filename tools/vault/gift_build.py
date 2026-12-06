"""Builds the Gift Vault: Tinselpeak's Present Pile prop (P60), the Jack-o'-Lantern Vault's machine in a wrapped present. Run from the repo root:

    python tools/vault/gift_build.py [--preview out.png]

The gift shares the vault's runtime contract (vault_spec / vault_anim): the same seven pieces, the same vault space (model units, x east, y up,
z south, front north, floor y = 0), the same lid hinge (axis x through (8, 15.65, 17.8)) and the same animation, so VaultService drives it
unchanged; only the models, the atlas and the cosmetic events differ. A box is cuboids, so there are no staves here.

    body        the box: red paper, an open top with paper walls, ONE gold ribbon running front to back (a second band across would make a plus)
    lid         the lid, overhanging on the front and sides only (nothing below the hinge plane behind it, so the sweep never cuts the box),
                the ribbon over it and a bow on top: two loops lying out to the sides, a knot, two tails
    face_plate  a gift tag hung on the ribbon by a string
    candy_fill  tissue paper, three small presents (one band each), a candy cane and gold coins
    reveal_*    a small present, a candy cane (a J: no crossbar), a bauble

Writes:
  src/main/resources/assets/cobbletowers/models/christmas/gift_vault/*.json
  src/main/resources/assets/cobbletowers/textures/item/christmas/gift_vault/gift.png
  src/main/resources/data/cobbletowers/christmas/gift_vault/{animation,events}.json   (the vault's, with this id, models and winter cosmetics)
"""
from __future__ import annotations

import argparse
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import vault_export as X  # noqa: E402
import vault_paint as VP  # noqa: E402
import vault_spec as S  # noqa: E402

ROOT = HERE.parent.parent
ID = "christmas/gift_vault"
MODELS = ROOT / "src/main/resources/assets/cobbletowers/models" / ID
TEXTURE_FILE = ROOT / "src/main/resources/assets/cobbletowers/textures/item" / ID / "gift.png"
TEXTURE = f"cobbletowers:item/{ID}/gift"
DATA = ROOT / "src/main/resources/data/cobbletowers" / ID
HALLOWEEN_DATA = ROOT / "src/main/resources/data/cobbletowers/halloween/jack_o_lantern_vault"

HINGE_Y, HINGE_Z = 15.65, 17.8          # the vault's hinge (VaultTransforms.HINGE): the lid's seam and its back edge
X0, X1, Z0 = -2.0, 18.0, -2.0           # the box
OVER = 0.6                              # the lid's overhang
LID_TOP = 18.6
SKIRT = 13.6                            # how far the lid's lip comes down the box
RIB0, RIB1 = 5.8, 10.2                  # the ribbon, centred on x 8
RIB_T = 0.3


# ---------------------------------------------------------------------------------------------------------------------------------- geometry
def present(m, piece, group, x0, x1, y0, y1, z0, z1, paper, band="ribbon", along="z", skip_down=True):
    """A small wrapped present with one band (along z or x), proud of the paper by 0.15 on the faces it wraps."""
    m.box(piece, group, "box", (x0, y0, z0), (x1, y1, z1), paper, skip=("down",) if skip_down else ())
    t = 0.15
    if along == "z":
        c, w = (x0 + x1) / 2, max(0.6, (x1 - x0) * 0.12)
        m.box(piece, group, "band", (c - w, y0, z0 - t), (c + w, y1 + t, z1 + t), band, skip=("down",))
    else:
        c, w = (z0 + z1) / 2, max(0.6, (z1 - z0) * 0.12)
        m.box(piece, group, "band", (x0 - t, y0, c - w), (x1 + t, y1 + t, c + w), band, skip=("down",))


def body(m):
    m.box("body", "box", "base", (X0, 0, Z0), (X1, 9, HINGE_Z), "wrap_red", mats={"up": "paper_inside"}, skip=("down",))
    m.box("body", "box", "wall_front", (X0, 9, Z0), (X1, HINGE_Y, Z0 + 1), "wrap_red", mats={"south": "paper_inside", "up": "paper_edge"}, skip=("down",))
    m.box("body", "box", "wall_back", (X0, 9, HINGE_Z - 1), (X1, HINGE_Y, HINGE_Z), "wrap_red", mats={"north": "paper_inside", "up": "paper_edge"},
          skip=("down",))
    m.box("body", "box", "wall_west", (X0, 9, Z0 + 1), (X0 + 1, HINGE_Y, HINGE_Z - 1), "wrap_red", mats={"east": "paper_inside", "up": "paper_edge"},
          skip=("down", "north", "south"))
    m.box("body", "box", "wall_east", (X1 - 1, 9, Z0 + 1), (X1, HINGE_Y, HINGE_Z - 1), "wrap_red", mats={"west": "paper_inside", "up": "paper_edge"},
          skip=("down", "north", "south"))
    # the ribbon down the front and the back (the lid carries it over the top)
    m.box("body", "ribbon", "front", (RIB0, 0, Z0 - RIB_T), (RIB1, SKIRT, Z0), "ribbon", skip=("south", "down", "up"))
    m.box("body", "ribbon", "back", (RIB0, 0, HINGE_Z), (RIB1, HINGE_Y, HINGE_Z + RIB_T), "ribbon", skip=("north", "down"))


def lid(m):
    lx0, lx1, lz0 = X0 - OVER, X1 + OVER, Z0 - OVER
    m.box("lid", "lid", "top", (lx0, HINGE_Y, lz0), (lx1, LID_TOP, HINGE_Z), "wrap_red", mats={"down": "lid_under"})
    m.box("lid", "lid", "lip_front", (lx0, SKIRT, lz0), (lx1, HINGE_Y, Z0), "wrap_red", mats={"south": "lid_under", "down": "paper_edge"}, skip=("up",))
    for name, a, b in (("lip_west", lx0, X0), ("lip_east", X1, lx1)):
        m.box("lid", "lid", name, (a, SKIRT, Z0), (b, HINGE_Y, HINGE_Z), "wrap_red", mats={"down": "paper_edge"},
              skip=("up", "north", "east" if name == "lip_west" else "west"))
    # the ribbon over the lid: down the lip at the front, over the top, down the back to the hinge
    m.box("lid", "ribbon", "top", (RIB0, LID_TOP, lz0), (RIB1, LID_TOP + RIB_T, HINGE_Z), "ribbon", skip=("down",))
    m.box("lid", "ribbon", "front", (RIB0, SKIRT, lz0 - RIB_T), (RIB1, LID_TOP + RIB_T, lz0), "ribbon", skip=("south",))
    m.box("lid", "ribbon", "back", (RIB0, HINGE_Y, HINGE_Z), (RIB1, LID_TOP + RIB_T, HINGE_Z + RIB_T), "ribbon", skip=("north", "up"))
    # the bow: a knot, two loops lying out to the sides and lifting at their tips, two tails splayed toward the front
    top = LID_TOP + RIB_T
    kz0, kz1 = 6.6, 9.4
    m.box("lid", "bow", "knot", (6.6, top, kz0), (9.4, top + 2.6, kz1), "knot")
    for side, ang in ((-1, -22.5), (1, 22.5)):
        origin = (8.0 + side * 1.4, top + 1.3, 8.0)
        xa, xb = (1.2, 6.6) if side < 0 else (9.4, 14.8)
        tip = (xa, xa + 1.2) if side < 0 else (xb - 1.2, xb)
        rot = ("z", ang, origin)
        m.box("lid", "bow", f"loop{side}.low", (xa + (1.0 if side < 0 else 0), top, 7.0), (xb - (0 if side < 0 else 1.0), top + 1.0, 9.0), "ribbon",
              rot=rot)
        m.box("lid", "bow", f"loop{side}.high", (xa + (1.0 if side < 0 else 0), top + 3.0, 7.0), (xb - (0 if side < 0 else 1.0), top + 4.0, 9.0),
              "ribbon", rot=rot)
        m.box("lid", "bow", f"loop{side}.tip", (tip[0], top + 0.5, 7.0), (tip[1], top + 3.5, 9.0), "ribbon", rot=rot)
        m.box("lid", "bow", f"loop{side}.inner", (xa + 1.0 if side < 0 else xa, top + 1.0, 7.3), (xb if side < 0 else xb - 1.0, top + 3.0, 8.7),
              "ribbon_shade", rot=rot)
        tx = (6.0, 7.6) if side < 0 else (8.4, 10.0)
        m.box("lid", "bow", f"tail{side}", (tx[0], top, 0.4), (tx[1], top + 0.35, kz0), "ribbon", skip=("down",),
              rot=("y", 22.5 * -side, (8.0, top, kz0)))


def face_plate(m):
    z0, z1 = Z0 - RIB_T - 0.7, Z0 - RIB_T - 0.15
    m.box("face_plate", "tag", "card", (5.6, 6.4, z0), (10.4, 10.4, z1), "card", mats={"south": "card_back"})
    m.box("face_plate", "tag", "shoulder", (6.6, 10.4, z0), (9.4, 11.4, z1), "card_plain", mats={"south": "card_back"})
    m.box("face_plate", "tag", "eyelet", (7.4, 10.6, z0 - 0.15), (8.6, 11.2, z0), "gold", skip=("south",))
    m.box("face_plate", "tag", "string", (7.8, 11.2, z1 - 0.2), (8.2, SKIRT, z1), "string", skip=("south",))


def candy_fill(m):
    m.box("candy_fill", "tissue", "bed", (X0 + 1, 9, Z0 + 1), (X1 - 1, 10.4, HINGE_Z - 1), "tissue", skip=("down", "north", "south", "east", "west"))
    present(m, "candy_fill", "green", -0.4, 4.6, 10.4, 14.6, 0.2, 5.2, "wrap_green", along="z")
    present(m, "candy_fill", "white", 11.0, 16.4, 10.4, 13.6, 0.0, 5.0, "wrap_white", band="ribbon_red", along="x")
    present(m, "candy_fill", "blue", 0.0, 4.8, 10.4, 13.2, 11.0, 15.6, "wrap_blue", band="ribbon_silver", along="x")
    present(m, "candy_fill", "gold", 11.2, 15.8, 10.4, 15.0, 10.4, 15.6, "wrap_gold", band="ribbon_red", along="z")
    # a candy cane laid in the tissue, turned a little: a J seen from above
    rot = ("y", 22.5, (8.0, 10.9, 8.0))
    m.box("candy_fill", "cane", "shaft", (4.4, 10.4, 7.3), (11.4, 11.6, 8.5), "candy", rot=rot, skip=("down",))
    m.box("candy_fill", "cane", "hook", (10.2, 10.4, 8.5), (11.4, 11.6, 10.8), "candy", rot=rot, skip=("down",))
    m.box("candy_fill", "cane", "hook_end", (9.0, 10.4, 9.6), (10.2, 11.6, 10.8), "candy", rot=rot, skip=("down",))
    for i, (x, z) in enumerate(((6.0, 3.0), (7.6, 12.2), (9.4, 4.6), (5.2, 13.6))):
        m.box("candy_fill", "coins", f"coin{i}", (x, 10.4, z), (x + 1.8, 10.9 + 0.3 * (i % 2), z + 1.8), "gold", skip=("down",))


def reveals(m):
    # a: a small present, one band, a little bow
    present(m, "reveal_a", "gift", 5.0, 11.0, 5.0, 10.6, 5.0, 11.0, "wrap_red", along="z", skip_down=False)
    m.box("reveal_a", "gift", "knot", (7.2, 10.75, 7.2), (8.8, 11.9, 8.8), "knot")
    for side, ang in ((-1, -22.5), (1, 22.5)):
        xa, xb = (4.6, 7.2) if side < 0 else (8.8, 11.4)
        m.box("reveal_a", "gift", f"loop{side}", (xa, 10.75, 7.4), (xb, 11.75, 8.6), "ribbon", rot=("z", ang, (8.0, 11.25, 8.0)))
    # b: a candy cane standing, hook to the east
    m.box("reveal_b", "cane", "shaft", (6.6, 2.4, 7.3), (8.0, 11.6, 8.7), "candy")
    m.box("reveal_b", "cane", "crook", (6.6, 11.6, 7.3), (10.6, 13.0, 8.7), "candy")
    m.box("reveal_b", "cane", "hook", (9.2, 9.8, 7.3), (10.6, 11.6, 8.7), "candy")
    # c: a bauble, rounded from three crossed boxes (an octagon from every side), with a gold cap and loop
    m.box("reveal_c", "bauble", "x", (5.0, 5.6, 5.6), (11.0, 10.4, 10.4), "bauble")
    m.box("reveal_c", "bauble", "y", (5.6, 5.0, 5.6), (10.4, 11.0, 10.4), "bauble")
    m.box("reveal_c", "bauble", "z", (5.6, 5.6, 5.0), (10.4, 10.4, 11.0), "bauble")
    m.box("reveal_c", "bauble", "cap", (7.1, 11.0, 7.1), (8.9, 12.0, 8.9), "gold")
    m.box("reveal_c", "bauble", "loop", (7.6, 12.0, 7.8), (8.4, 12.9, 8.2), "gold")


def build():
    m = S.Model()
    body(m)
    lid(m)
    face_plate(m)
    candy_fill(m)
    reveals(m)
    return m


# ---------------------------------------------------------------------------------------------------------------------------------- paint
RED = ((70, 10, 16), (122, 22, 30), (168, 36, 44), (204, 64, 66), (236, 120, 110))
GREEN = ((14, 40, 24), (28, 74, 42), (44, 106, 60), (78, 142, 84), (132, 186, 128))
BLUE = ((14, 26, 66), (28, 56, 120), (48, 92, 170), (92, 140, 212), (170, 206, 242))
GOLD = ((96, 60, 14), (150, 102, 24), (204, 150, 48), (234, 190, 84), (252, 232, 160))
SILVER = ((80, 86, 96), (128, 136, 148), (176, 184, 194), (214, 220, 228), (244, 246, 250))
CREAM = ((150, 134, 112), (196, 180, 152), (226, 214, 190), (242, 234, 216), (252, 248, 238))
WHITE = (246, 242, 234)


def plane(P, face):
    x, y, z = P
    return {"north": (x, y), "south": (x, y), "east": (z, y), "west": (z, y), "up": (x, z), "down": (x, z)}[face]


def dith(i, j):
    return (VP.BAYER[i % 4][j % 4] / 16.0 - 0.5) * 0.04


def lightness(face, P, top=21.0):
    """A baked light: tops brightest, the west face lit, the east shaded, and a soft darkening toward the floor."""
    base = {"up": 0.70, "north": 0.58, "west": 0.62, "east": 0.48, "south": 0.52, "down": 0.30}[face]
    return base


def paper(ramp, face, P, ipos, print_colour, accent=None, period=3.0):
    """Wrapping paper: the ramp at the face's light, a staggered dot print in world units (one dot per period), accents on alternate rows."""
    u, v = plane(P, face)
    c = VP.ramp(ramp, lightness(face, P) + dith(*ipos))
    row = math.floor(v / period)
    off = period / 2 if row % 2 else 0.0
    du = (u + off) % period - period / 2
    dv = v % period - period / 2
    if abs(du) < 0.34 and abs(dv) < 0.34:                 # a square dot (2 x 2 texels): a round one at this size is a plus
        return print_colour if not (accent and row % 2) else accent
    if (u - v) % 7.5 < 0.4:                                # a faint diagonal sheen
        return tuple(min(255, int(ch * 1.07)) for ch in c)
    return c


def ribbon(ramp, face, P, ipos, isize):
    i, j = ipos
    w, h = isize
    along_u = w >= h
    k, n = (j, h) if along_u else (i, w)
    t = (k + 0.5) / n
    v = lightness(face, P) + 0.16 - 0.30 * (2 * t - 1) ** 2  # rounded across the band
    if n >= 4 and k == n // 2:
        v += 0.14                                           # the satin sheen down the middle
    return VP.ramp(ramp, v + dith(i, j))


def candy(face, P):
    u, v = plane(P, face)
    red = math.floor((u + v) / 1.2) % 2 == 0
    l = lightness(face, P)
    return VP.ramp(RED, l + 0.1) if red else tuple(int(ch * (0.82 + 0.25 * l)) for ch in WHITE)


def paint(mat, P, face, ipos, isize):
    i, j = ipos
    if mat == "wrap_red":
        return paper(RED, face, P, ipos, WHITE, VP.ramp(GOLD, 0.75))
    if mat == "wrap_green":
        return paper(GREEN, face, P, ipos, WHITE, VP.ramp(RED, 0.7), period=1.6)
    if mat == "wrap_white":
        return paper(CREAM, face, P, ipos, VP.ramp(RED, 0.62), VP.ramp(GREEN, 0.6), period=1.6)
    if mat == "wrap_blue":
        return paper(BLUE, face, P, ipos, WHITE, VP.ramp(SILVER, 0.8), period=1.6)
    if mat == "wrap_gold":
        return paper(GOLD, face, P, ipos, VP.ramp(RED, 0.6), None, period=1.6)
    if mat == "ribbon":
        return ribbon(GOLD, face, P, ipos, isize)
    if mat == "ribbon_shade":
        return VP.ramp(GOLD, 0.25 + dith(i, j))
    if mat == "ribbon_red":
        return ribbon(RED, face, P, ipos, isize)
    if mat == "ribbon_silver":
        return ribbon(SILVER, face, P, ipos, isize)
    if mat == "knot":
        return VP.ramp(GOLD, lightness(face, P) - 0.05 + dith(i, j))
    if mat == "paper_inside":
        return VP.ramp(RED, 0.30 + 0.06 * ((i // 2 + j) % 3) / 2 + dith(i, j))
    if mat == "paper_edge":
        return VP.ramp(CREAM, 0.72 + dith(i, j))
    if mat == "lid_under":
        return VP.ramp(RED, 0.22 + dith(i, j))
    if mat == "tissue":
        h = int(VP.hsh(int(P[0] * 3), int(P[2] * 3), 5) * 1_000_003)
        base = VP.ramp(CREAM, 0.62 + 0.18 * ((h >> 3) % 7) / 6)
        return VP.ramp(RED, 0.6) if h % 17 == 0 else VP.ramp(GREEN, 0.6) if h % 19 == 0 else base
    if mat in ("card", "card_plain"):
        w, h = isize
        if face in ("north", "south") and (i == 0 or j == 0 or i == w - 1 or (j == h - 1 and mat == "card")):
            return VP.ramp(RED, 0.58)
        if mat == "card" and face == "north" and 3 <= i <= w - 4 and j in (h // 2 - 2, h // 2 + 1) and (i + j) % 5 != 0:
            return VP.ramp(GREEN, 0.38)                     # two lines of handwriting
        return VP.ramp(CREAM, lightness(face, P) + 0.22 + dith(i, j))
    if mat == "card_back":
        return VP.ramp(CREAM, 0.6 + dith(i, j))
    if mat == "string":
        return VP.ramp(CREAM, 0.55 + (0.12 if j % 3 == 0 else 0.0))
    if mat == "gold":
        return VP.ramp(GOLD, lightness(face, P) + 0.05 + dith(i, j))
    if mat == "candy":
        return candy(face, P)
    if mat == "bauble":
        cx, cy, cz = 8.0, 8.0, 8.0
        if 7.4 <= P[1] <= 8.6 and face not in ("up", "down"):
            return VP.ramp(GOLD, 0.78 + dith(i, j))
        d = (P[0] - cx) * -0.5 + (P[1] - cy) * 0.6 + (P[2] - cz) * -0.3
        v = lightness(face, P, top=12.0) + 0.05 * d
        if d > 2.2 and face in ("north", "west", "up"):
            v += 0.25                                       # the window highlight
        return VP.ramp(BLUE, v + dith(i, j))
    raise KeyError(mat)


NO_OUTLINE = ("tissue", "paper_inside", "lid_under", "string", "card", "card_plain", "card_back", "candy", "bauble")


def build_atlas(model):
    """vault_paint.build_atlas with the gift's painter: the same packing, padding and edge bevel."""
    items = []
    for i, e in enumerate(model.els):
        for f in S.FACES:
            if f in e.skip:
                continue
            w, h = VP.island_size(e.frm, e.to, f)
            items.append(((i, f), w, h))
    size = 256
    pos, used = VP.pack(items, size)
    while used > size:
        size *= 2
        pos, used = VP.pack(items, size)
    arr = np.zeros((size, size, 4), np.uint8)
    rects = {}
    pad = VP.PAD
    for (i, f), (x, y) in pos.items():
        e = model.els[i]
        w, h = VP.island_size(e.frm, e.to, f)
        mat = e.material(f)
        for j in range(h):
            for k in range(w):
                P = VP.face_point(e.frm, e.to, f, (k + 0.5) / w, (j + 0.5) / h)
                c = paint(mat, P, f, (k, j), (w, h))
                if mat not in NO_OUTLINE:
                    c = VP.bevel_edge(c, mat, k, j, w, h)
                arr[y + j, x + k] = (*c, 255)
        for d in range(1, pad + 1):
            arr[y - d, x:x + w] = arr[y, x:x + w]
            arr[y + h - 1 + d, x:x + w] = arr[y + h - 1, x:x + w]
        for d in range(1, pad + 1):
            arr[y - pad:y + h + pad, x - d] = arr[y - pad:y + h + pad, x]
            arr[y - pad:y + h + pad, x + w - 1 + d] = arr[y - pad:y + h + pad, x + w - 1]
        rects[(i, f)] = (x, y, w, h)
    return Image.fromarray(arr, "RGBA"), rects, size


# ---------------------------------------------------------------------------------------------------------------------------------- data
# The vault's cosmetic events, wintered: the timing, anchors and every non-cosmetic event (reward, encounter, reveal, close) stay as they are.
SWAP = {
    "minecraft:soul_fire_flame": "minecraft:snowflake",
    "minecraft:flame": "minecraft:end_rod",
    "minecraft:smoke": "minecraft:snowflake",
    "minecraft:entity.evoker.prepare_summon": "minecraft:block.note_block.chime",
    "minecraft:block.barrel.open": "minecraft:item.book.page_turn",
    "minecraft:block.amethyst_block.chime": "minecraft:block.note_block.bell",
    "minecraft:entity.vex.charge": "minecraft:entity.snow_golem.shoot",
    "minecraft:block.sculk_shrieker.shriek": "minecraft:entity.player.hurt_freeze",
    "minecraft:block.barrel.close": "minecraft:item.book.put",
}


def data_files():
    anim = json.loads((HALLOWEEN_DATA / "animation.json").read_text())
    anim["id"] = f"cobbletowers:{ID}"
    for piece in anim["pieces"].values():
        piece["model"] = f"cobbletowers:{ID}/" + piece["model"].rsplit("/", 1)[1]
    events = json.loads((HALLOWEEN_DATA / "events.json").read_text())
    events["id"] = f"cobbletowers:{ID}"
    for e in events["events"]:
        if e.get("id") in SWAP:
            e["id"] = SWAP[e["id"]]
    return anim, events


def write_models(model, rects, size):
    MODELS.mkdir(parents=True, exist_ok=True)
    X.TEXTURE = TEXTURE
    files = {p: X.model_json(model, (p,), rects, size) for p in S.PIECES}
    files["vault_full"] = X.model_json(model, ("body", "lid", "face_plate", "candy_fill"), rects, size)
    for js in files.values():
        js["credit"] = "Gift Vault, generated by tools/vault/gift_build.py (original work for CobbleTowers)"
    for name, js in files.items():
        (MODELS / f"{name}.json").write_text(json.dumps(js, indent=1) + "\n")


def preview(model, atlas, rects, size, out: Path):
    import vault_render as R
    import vault_anim as A

    shots = []
    persistent = ("body", "lid", "face_plate", "candy_fill")
    for az, el, pose in ((-33, 22, None), (-150, 28, None), (-28, 34, R.Pose(lid_deg=A.LID_OPEN, hinge=(8, HINGE_Y, HINGE_Z))), (25, 14, R.Pose(lid_deg=60, hinge=(8, HINGE_Y, HINGE_Z)))):
        shots.append(R.render(model, atlas, rects, size, persistent, pose=pose, az=az, el=el, out=(420, 420), centre=(8, 11, 8), px=13.0))
    for name in ("reveal_a", "reveal_b", "reveal_c"):
        shots.append(R.render(model, atlas, rects, size, (name,), az=-33, el=20, out=(280, 280), centre=(8, 8, 8), px=14.0))
    sheet = Image.new("RGBA", (420 * 4, 420 + 280), (20, 20, 24, 255))
    for i, im in enumerate(shots[:4]):
        sheet.paste(im, (420 * i, 0))
    for i, im in enumerate(shots[4:]):
        sheet.paste(im, (280 * i + 140, 420))
    sheet.save(out)


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--preview", type=Path)
    args = ap.parse_args()
    model = build()
    atlas, rects, size = build_atlas(model)
    TEXTURE_FILE.parent.mkdir(parents=True, exist_ok=True)
    atlas.save(TEXTURE_FILE)
    write_models(model, rects, size)
    anim, events = data_files()
    DATA.mkdir(parents=True, exist_ok=True)
    (DATA / "animation.json").write_text(json.dumps(anim, indent=1) + "\n")
    (DATA / "events.json").write_text(json.dumps(events, indent=1) + "\n")
    print(f"gift vault: {len(model.els)} elements, atlas {size}px -> {MODELS.relative_to(ROOT)}")
    if args.preview:
        preview(model, atlas, rects, size, args.preview)
        print("preview", args.preview)
    return 0


if __name__ == "__main__":
    sys.exit(main())
