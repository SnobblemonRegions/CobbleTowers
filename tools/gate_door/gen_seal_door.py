"""Generates the Split Seal route door (P59): per-tower textures and models, and the lane icon cut into halves.

The door is drawn by the concept board's own code (concept_board.Kit), so what the board shows is what the pack ships. Models use the Halloween
grand door's model space so DoorPose.grand drives them unchanged: 4 model units a block, x 0-20 across the 5-wide opening, y 0-24 floor to the
top of the lintel, front towards -Z. Model z 0 is the middle of the two-block wall; its hall face is z -4.

Seen from the hall, model x runs right to left (the pose turns the model half a turn), and a north face's texture runs from x max at the
viewer's left. So a north face over model x [a, b] samples image columns (20 - b) * 4 to (20 - a) * 4 of the door image, unmirrored.

Run: py -3.14 -I tools/gate_door/gen_seal_door.py
"""
from __future__ import annotations

import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image, ImageDraw  # noqa: E402

import concept_board as cb  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/cobbletowers"
MODELS = ASSETS / "models/gate_door"
TEXTURES = ASSETS / "textures/item/gate_door"

# Model ids by tower; the mod picks one with SealDoorModels.trimOf. Keep in step with SealDoorModels.TRIMS.
TRIM_IDS = {"neutral": "Neutral", "duskvale": "Duskvale", "rootvale": "Rootvale", "tideforge": "Tideforge", "poke": "Poke Tower",
            "hollows_eve": "Hollow's Eve", "tinselpeak": "Tinselpeak", "tinselpeak_gift": "Tinselpeak Gift"}
cb.TRIMS.setdefault("Hollow's Eve", dict(leaf="#2b2730", band="#e07a1f", frame="#3a3540", accent="#e07a1f", glow="#ffb347",
                                         note="blackstone, ember bands, lantern glow"))

# Tinselpeak (P60): every lane's door is gingerbread with an icing frame and candy-stripe bands; the Present Pile lane's door is a wrapped gift whose
# one gold ribbon runs down the seam, so the ribbon parts as the leaves swing in. Both are painted whole by their own painter (PAINTERS below).
cb.TRIMS.setdefault("Tinselpeak", dict(leaf="#8a5530", band="#e2b24a", frame="#ece7dc", accent="#b02e35", glow="#ffd27a",
                                       note="gingerbread leaves, icing frame, candy bands, gold seal"))
cb.TRIMS.setdefault("Tinselpeak Gift", dict(leaf="#b02e35", band="#e2b24a", frame="#2f6b3f", accent="#e2b24a", glow="#ffe08a",
                                            note="red wrapping, one gold ribbon down the seam, a bow on the seal"))

# The route stops, in RouteMap.Stop order (the icon sheet's order too).
STOPS = ["start", "battle", "elite", "rest", "shrine", "forge", "library", "vault", "pool", "merchant", "trick_or_treat", "boss", "present_pile",
         "proving_ground", "elder_tree", "sunken_wreck", "dark_mirror"]

ATLAS = 128                      # the trim texture: the door image at (0, 0), 80 x 96, then solid swatches
IMG_W, IMG_H = 80, 96
SW = {"frame_edge": (80, 0), "leaf_edge": (88, 0), "band": (96, 0), "seal_edge": (104, 0), "glow": (112, 0)}

SEAL_X, SEAL_Y, SEAL_R = 10.0, 11.5, 3.75      # the seal's centre and radius in model units
ICON_HALF = 2.25                               # the icon is 18 texels: 4.5 units square
GLOW_R = 4.15
SEAM_INSET = 0.06                              # the seal halves stand back from the seam by this much (model units)


# ---------------------------------------------------------------- the Tinselpeak painters

RED, WHITE, GOLD, GREEN = cb.hexc("#b02e35"), cb.hexc("#f4efe6"), cb.hexc("#e2b24a"), cb.hexc("#2f6b3f")


def candy_strip(k, x0, y0, x1, y1, period=6):
    """Diagonal red and white stripes over a rectangle (a candy cane laid flat), shaded at its edges."""
    for y in range(y0, y1):
        for x in range(x0, x1):
            red = ((x + y) // (period // 2)) % 2 == 0
            c = RED if red else WHITE
            if y == y0 or x == x0:
                c = cb.shade(c, 1.1)
            elif y == y1 - 1 or x == x1 - 1:
                c = cb.shade(c, 0.72)
            k.d.point((x, y), fill=cb.shade(c, 1 + k.rng.uniform(-0.03, 0.03)))


def icing_line(k, pts, colour=None):
    """A piped icing bead: a 1-texel white line with a lighter top and a shadow one texel below."""
    c = colour or WHITE
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        k.d.line((x0, y0 + 1, x1, y1 + 1), fill=cb.shade(k.leaf, 0.55))
        k.d.line((x0, y0, x1, y1), fill=c)


def gingerbread_door(k):
    """Tinselpeak: an icing frame with a candy stripe down each jamb and a garland under the slit, gingerbread leaves with piped panels and
    candy-stripe bands, a gold seal."""
    d, rng = k.d, k.rng
    for x0, x1 in ((cb.DX0, cb.DX0 + cb.B), (cb.DX1 - cb.B, cb.DX1)):
        cb.noise_fill(d, rng, x0, cb.DY0, x1, cb.DY1, k.frame, 0.025)
        d.line((x0, cb.DY0, x0, cb.DY1 - 1), fill=cb.shade(k.frame, 1.05))
        d.line((x1 - 1, cb.DY0, x1 - 1, cb.DY1 - 1), fill=cb.shade(k.frame, 0.7))
        candy_strip(k, x0 + 5, cb.GY0 + 2, x1 - 5, cb.DY1 - 2)
    cb.noise_fill(d, rng, cb.DX0, cb.DY0, cb.DX1, cb.GY0, k.frame, 0.025)
    d.line((cb.DX0, cb.DY0, cb.DX1 - 1, cb.DY0), fill=cb.shade(k.frame, 1.1))
    k.lintel_slit(False)
    # the garland under the slit: pine with gold and red berries, never a plus (single berries on a line)
    gy = cb.DY0 + 11
    for x in range(cb.DX0 + 2, cb.DX1 - 2):
        wave = int(round(1.2 * math.sin(x / 3.0)))
        for dy in (-1, 0, 1):
            d.point((x, gy + wave + dy), fill=cb.shade(GREEN, 0.85 + 0.25 * ((x * 7 + dy * 3) % 5) / 4))
    for i, x in enumerate(range(cb.DX0 + 5, cb.DX1 - 3, 7)):
        d.point((x, gy + int(round(1.2 * math.sin(x / 3.0)))), fill=GOLD if i % 2 else RED)
    d.line((cb.DX0, cb.GY0 - 1, cb.DX1 - 1, cb.GY0 - 1), fill=cb.shade(k.frame, 0.6))
    # the leaves: gingerbread, a piped icing panel on each, candy bands across both
    cb.noise_fill(d, rng, cb.GX0, cb.GY0, cb.GX1, cb.DY1, k.leaf, 0.06)
    for x in range(cb.GX0, cb.GX1, 3):                     # baked speckle
        for y in range(cb.GY0, cb.DY1, 3):
            if rng.random() < 0.22:
                d.point((x + rng.randrange(2), y + rng.randrange(2)), fill=cb.shade(k.leaf, 0.7))
    mid = (cb.GX0 + cb.GX1) // 2
    for a, b in ((cb.GX0 + 3, mid - 3), (mid + 3, cb.GX1 - 3)):
        top, bot = cb.GY0 + 4, cb.DY1 - 5
        icing_line(k, [(a, top), (b - 1, top)])
        icing_line(k, [(a, bot), (b - 1, bot)])
        for x in (a, b - 1):
            for y in range(top, bot + 1):
                d.point((x, y), fill=WHITE)
        for x in (a, b - 1):                                # rounded corners: the bead turns, it does not meet square
            for y in (top, bot):
                d.point((x, y), fill=k.leaf)
    for y in (cb.GY0 + 12, cb.DY1 - 16):
        candy_strip(k, cb.GX0, y, cb.GX1, y + 4)
    d.line((mid, cb.GY0, mid, cb.DY1 - 1), fill=cb.shade(k.leaf, 0.4))
    cy = cb.GY0 + 34
    k.disc(mid, cy, 15, GOLD, cb.shade(RED, 0.62), False)
    d.ellipse((mid - 12, cy - 12, mid + 12, cy + 12), outline=cb.shade(GOLD, 0.8))


def gift_door(k):
    """Tinselpeak's Present Pile: a pine frame with gold piping and a row of bulbs, red wrapping paper with a dotted print, one gold ribbon down the
    seam and a bow on the seal. One ribbon only: a ribbon across as well would make a plus."""
    d, rng = k.d, k.rng
    for x0, x1 in ((cb.DX0, cb.DX0 + cb.B), (cb.DX1 - cb.B, cb.DX1)):
        cb.noise_fill(d, rng, x0, cb.DY0, x1, cb.DY1, k.frame, 0.05)
        for x in (x0 + 2, x1 - 3):
            d.line((x, cb.GY0, x, cb.DY1 - 1), fill=GOLD)
        d.line((x0, cb.DY0, x0, cb.DY1 - 1), fill=cb.shade(k.frame, 1.15))
        d.line((x1 - 1, cb.DY0, x1 - 1, cb.DY1 - 1), fill=cb.shade(k.frame, 0.65))
        for y in range(cb.GY0 + 6, cb.DY1 - 4, 10):        # needles: short dark ticks
            for x in range(x0 + 4, x1 - 4, 3):
                d.point((x, y + (x % 2)), fill=cb.shade(k.frame, 0.7))
    cb.noise_fill(d, rng, cb.DX0, cb.DY0, cb.DX1, cb.GY0, k.frame, 0.05)
    d.line((cb.DX0, cb.DY0, cb.DX1 - 1, cb.DY0), fill=cb.shade(k.frame, 1.2))
    d.line((cb.DX0 + 2, cb.DY0 + 2, cb.DX1 - 3, cb.DY0 + 2), fill=GOLD)
    k.lintel_slit(False)
    bulbs = (RED, GOLD, cb.hexc("#7fd39a"), WHITE)
    for i, x in enumerate(range(cb.DX0 + 4, cb.DX1 - 3, 6)):
        y = cb.DY0 + 12
        d.line((x - 3, y - 1, x + 3, y - 1), fill=cb.shade(k.frame, 0.5))
        c = bulbs[i % len(bulbs)]
        d.rectangle((x, y, x + 1, y + 1), fill=c)
        d.point((x, y), fill=cb.shade(c, 1.25))
    d.line((cb.DX0, cb.GY0 - 1, cb.DX1 - 1, cb.GY0 - 1), fill=cb.shade(k.frame, 0.55))
    # the paper: red with a staggered print of white dots and small gold diamonds, a soft diagonal sheen
    cb.noise_fill(d, rng, cb.GX0, cb.GY0, cb.GX1, cb.DY1, k.leaf, 0.035)
    for y in range(cb.GY0, cb.DY1):
        for x in range(cb.GX0, cb.GX1):
            if (x - y) % 23 in (0, 1):
                d.point((x, y), fill=cb.shade(k.leaf, 1.08))
    for row, y in enumerate(range(cb.GY0 + 4, cb.DY1 - 2, 8)):
        for x in range(cb.GX0 + 3 + (4 if row % 2 else 0), cb.GX1 - 2, 8):
            if row % 2:
                d.point((x, y - 1), fill=GOLD)
                d.point((x - 1, y), fill=GOLD)
                d.point((x + 1, y), fill=cb.shade(GOLD, 0.8))
                d.point((x, y + 1), fill=cb.shade(GOLD, 0.8))
                d.point((x, y), fill=k.leaf)                 # a hollow diamond, never a filled plus
            else:
                d.rectangle((x, y, x + 1, y + 1), fill=WHITE)
                d.point((x + 1, y + 1), fill=cb.shade(WHITE, 0.82))
    mid = (cb.GX0 + cb.GX1) // 2
    # the ribbon, 10 texels wide, split by the seam
    for x in range(mid - 5, mid + 5):
        edge = x in (mid - 5, mid + 4)
        for y in range(cb.GY0, cb.DY1):
            c = cb.shade(GOLD, 0.7) if edge else cb.shade(GOLD, 1.12 if x in (mid - 3, mid + 2) else 1.0)
            d.point((x, y), fill=cb.shade(c, 1 + rng.uniform(-0.025, 0.025)))
    d.line((mid, cb.GY0, mid, cb.DY1 - 1), fill=cb.shade(GOLD, 0.5))
    cy = cb.GY0 + 34
    # the bow: two loops either side of the knot, two tails below, all clipped to their own leaf so they part with it
    layer = Image.new("RGBA", k.img.size)
    ld = ImageDraw.Draw(layer)
    def loop(cx, cy0, ax, ay, tilt):
        pts = []
        for i in range(32):
            t = 2 * math.pi * i / 32
            x, y = ax * math.cos(t), ay * math.sin(t)
            pts.append((cx + x * math.cos(tilt) - y * math.sin(tilt), cy0 + x * math.sin(tilt) + y * math.cos(tilt)))
        return pts
    for side in (-1, 1):
        tilt = math.radians(-22 * side)                    # each loop lies outwards and lifts at its tip
        lx = mid + side * 14
        ld.polygon(loop(lx, cy - 9, 12, 6.5, tilt), fill=cb.shade(GOLD, 0.7))
        ld.polygon(loop(lx, cy - 9, 10.5, 5, tilt), fill=GOLD)
        ld.polygon(loop(lx + side * 2, cy - 9.5 - 0.8 * side * side, 5, 2, tilt), fill=cb.shade(GOLD, 0.6))
        ld.polygon([(mid + side * 4, cy + 12), (mid + side * 13, cy + 30), (mid + side * 8, cy + 30), (mid + side * 2, cy + 16)],
                   fill=cb.shade(GOLD, 0.92))
        ld.line([(mid + side * 4, cy + 12), (mid + side * 13, cy + 30)], fill=cb.shade(GOLD, 0.7))
    k.img.alpha_composite(layer)
    k.disc(mid, cy, 15, cb.shade(GOLD, 0.78), GOLD, False)
    d.ellipse((mid - 12, cy - 12, mid + 12, cy + 12), outline=cb.shade(GOLD, 1.15))


PAINTERS = {"Tinselpeak": gingerbread_door, "Tinselpeak Gift": gift_door}


def door_image(trim: dict) -> Image.Image:
    """The shut door as the hall sees it, 80 x 96 texels: the board's frame, leaves, bands, seam and seal, without the icon."""
    img = Image.new("RGBA", (cb.TW, cb.TH))
    glow = Image.new("RGB", (cb.TW, cb.TH))
    import random
    k = cb.Kit(img, glow, trim, Image.new("RGBA", (1, 1)), random.Random(7))
    painter = next((fn for name, fn in PAINTERS.items() if cb.TRIMS.get(name) is trim), None)
    if painter:
        painter(k)
        return img.crop((cb.DX0, cb.DY0, cb.DX1, cb.DY1))
    k.frame_parts()
    k.lintel_slit(False)
    k.leaf_fill(cb.GX0, cb.GX1)
    k.bands(cb.GX0, cb.GX1)
    mid = (cb.GX0 + cb.GX1) // 2
    k.d.line((mid, cb.GY0, mid, cb.DY1 - 1), fill=cb.shade(k.leaf, 0.45))
    cy = cb.GY0 + 34
    k.disc(mid, cy, 15, k.band if not k.poke else cb.hexc("#1b1b1f"), cb.shade(k.accent, 0.5) if not k.poke else cb.hexc("#f2f2f0"), False)
    return img.crop((cb.DX0, cb.DY0, cb.DX1, cb.DY1))


def atlas(trim: dict) -> Image.Image:
    out = Image.new("RGBA", (ATLAS, ATLAS))
    out.alpha_composite(door_image(trim), (0, 0))
    d = ImageDraw.Draw(out)
    colours = {"frame_edge": cb.shade(cb.hexc(trim["frame"]), 0.8), "leaf_edge": cb.shade(cb.hexc(trim["leaf"]), 0.7),
               "band": cb.hexc(trim["band"]) if not trim.get("pokeball") else cb.hexc("#1b1b1f"), "seal_edge": cb.shade(cb.hexc(trim["band"]), 0.7),
               "glow": cb.hexc(trim["glow"])}
    for name, (x, y) in SW.items():
        d.rectangle((x, y, x + 7, y + 7), fill=colours[name] + (255,))
    return out


# ---------------------------------------------------------------- model building

def uv(px0, py0, px1, py1, size=(ATLAS, ATLAS)):
    return [round(px0 * 16 / size[0], 5), round(py0 * 16 / size[1], 5), round(px1 * 16 / size[0], 5), round(py1 * 16 / size[1], 5)]


def swatch(name):
    x, y = SW[name]
    return uv(x + 2, y + 2, x + 5, y + 5)


def front_uv(a, b, y0, y1):
    """The door-image region a north face over model x [a, b], y [y0, y1] shows."""
    return uv((20 - b) * 4, (24 - y1) * 4, (20 - a) * 4, (24 - y0) * 4)


def box(name, frm, to, front, edge, tex="#t"):
    faces = {"north": {"uv": front, "texture": tex}}
    for f in ("south", "east", "west", "up", "down"):
        faces[f] = {"uv": edge, "texture": tex}
    return {"name": name, "from": [round(v, 4) for v in frm], "to": [round(v, 4) for v in to], "faces": faces}


def disc_rows(cx, cy, r, steps=9):
    """A disc as horizontal slabs: (y0, y1, half width) from the bottom up."""
    rows, h = [], 2 * r / steps
    for i in range(steps):
        y0 = cy - r + i * h
        mid = y0 + h / 2 - cy
        rows.append((y0, y0 + h, math.sqrt(max(0.0, r * r - mid * mid))))
    return rows


def frame_model():
    els = [
        box("jamb.left", (0, 0, -4.25), (4, 20, 4), front_uv(0, 4, 0, 20), swatch("frame_edge")),
        box("jamb.right", (16, 0, -4.25), (20, 20, 4), front_uv(16, 20, 0, 20), swatch("frame_edge")),
        box("lintel", (0, 20, -4.25), (20, 24, 4), front_uv(0, 20, 20, 24), swatch("frame_edge")),
    ]
    return els


def frame_glow_model():
    # the slit in the lintel: the board draws it 2 texels high at 7 texels below the lintel top, between the jambs' inner edges plus 4 texels
    y1 = 24 - 7 / 4
    return [box("lintel.slit", (5, y1 - 0.5, -4.4), (15, y1, -4.25), swatch("glow"), swatch("glow"))]


def leaf_model(side: int):
    """side -1 is model x 4-10, +1 is 10-16. The seal half sits proud of the leaf, the seam glow of the other model lights its edge."""
    a, b = (4, 10) if side < 0 else (10, 16)
    els = [box("leaf", (a, 0, -0.5), (b, 20, 0.5), front_uv(a, b, 0, 20), swatch("leaf_edge"))]
    for i, (y0, y1, w) in enumerate(disc_rows(SEAL_X, SEAL_Y, SEAL_R)):
        # stops SEAM_INSET short of the seam: the glow ring's edge face sits on the seam plane, and the two flickered once the leaf swung open
        xa, xb = (SEAL_X - w, SEAL_X - SEAM_INSET) if side < 0 else (SEAL_X + SEAM_INSET, SEAL_X + w)
        if xb - xa < 0.05:
            continue
        els.append(box(f"seal.{i}", (xa, y0, -0.9), (xb, y1, -0.5), front_uv(xa, xb, y0, y1), swatch("seal_edge")))
    return els


def leaf_glow_model(side: int):
    seam = (9.75, 10) if side < 0 else (10, 10.25)
    g = swatch("glow")
    els = [box("seam.low", (seam[0], 0, -0.58), (seam[1], SEAL_Y - GLOW_R, -0.5), g, g),
           box("seam.high", (seam[0], SEAL_Y + GLOW_R, -0.58), (seam[1], 20, -0.5), g, g)]
    for i, (y0, y1, w) in enumerate(disc_rows(SEAL_X, SEAL_Y, GLOW_R, 11)):
        xa, xb = (SEAL_X - w, SEAL_X) if side < 0 else (SEAL_X, SEAL_X + w)
        if xb - xa < 0.05:
            continue
        els.append(box(f"ring.{i}", (xa, y0, -0.8), (xb, y1, -0.5), g, g))
    return els


def icon_model(index: int, side: int):
    """Half of the lane icon on the seal: a thin plate over model x [SEAL_X - 2.25, SEAL_X] (side -1) or [SEAL_X, SEAL_X + 2.25]."""
    a, b = (SEAL_X - ICON_HALF, SEAL_X) if side < 0 else (SEAL_X, SEAL_X + ICON_HALF)
    left_edge = SEAL_X + ICON_HALF                      # model x at the icon's viewer-left column
    c0, c1 = (left_edge - b) * 4, (left_edge - a) * 4   # icon columns, 0-18
    sheet = ((len(STOPS) + 1) * 18, 18)   # every stop's icon, then the fog glyph
    front = uv(index * 18 + c0, 0, index * 18 + c1, 18, sheet)
    clear = uv(index * 18, 0, index * 18 + 0.01, 0.01, sheet)
    el = {"name": "icon", "from": [a, SEAL_Y - ICON_HALF, -0.97], "to": [b, SEAL_Y + ICON_HALF, -0.92],
          "faces": {"north": {"uv": front, "texture": "#i"}, "south": {"uv": clear, "texture": "#i"}}}
    return {"textures": {"i": "cobbletowers:item/gate_door/icons", "particle": "cobbletowers:item/gate_door/icons"}, "elements": [el]}


def model(texture: str, elements):
    return {"textures": {"t": texture, "particle": texture}, "elements": elements}


def write(path: Path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, separators=(",", ":")) + "\n", encoding="utf-8")


def main() -> int:
    TEXTURES.mkdir(parents=True, exist_ok=True)
    parts = {"frame": frame_model(), "frame_glow": frame_glow_model(), "left": leaf_model(-1), "left_glow": leaf_glow_model(-1),
             "right": leaf_model(1), "right_glow": leaf_glow_model(1)}
    for trim_id, name in TRIM_IDS.items():
        atlas(cb.TRIMS[name]).save(TEXTURES / f"{trim_id}.png")
        for part, els in parts.items():
            write(MODELS / trim_id / f"{part}.json", model(f"cobbletowers:item/gate_door/{trim_id}", els))
    Image.open(cb.ICONS).convert("RGBA").save(TEXTURES / "icons.png")
    for i, stop in enumerate(STOPS):
        for side, tag in ((-1, "left"), (1, "right")):
            write(MODELS / "icon" / f"{stop}_{tag}.json", icon_model(i, side))
    print(f"{len(TRIM_IDS)} trims x {len(parts)} parts, {len(STOPS) * 2} icon halves -> {MODELS}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
