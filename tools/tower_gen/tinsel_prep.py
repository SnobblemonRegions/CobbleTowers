#!/usr/bin/env python3
"""Tinselpeak's preparation room (P60): the Hearth Lodge, written as christmas_prep.nbt.

    py -3.14 -I tools/tower_gen/tinsel_prep.py            # build, validate, write validation/schematics/christmas/christmas_prep.nbt
    py -3.14 -I tools/tower_gen/tinsel_prep.py --install  # and copy it into the mod's structures
    py -3.14 -I tools/tower_gen/tinsel_prep.py --sheet out.png   # and render four views of it

Same box, same entry, dais, great door, threshold and map panel as every other tower's prep room (tower_gen.build_prep / prep_layout), so the
prep code and its checks work unchanged; only the vendor stands one block off, on the room's middle (the stall is seven wide and the room forty,
so it cannot be exactly on it).

A gingerbread lodge hall under a steep timber roof: a wainscot of dark oak with an icing band, white icing drips under the eaves, rafters and a
ridge beam with chandeliers hung from it; two stone fireplaces on the south wall either side of the vendor's stall, with two stockings each (one
for every party slot) and a wreath over each mantel; the route map on the north wall framed as a chimney breast with a mantel and garland; a
decorated tree in the middle on a peppermint rug with presents round it; lit windows in the side walls; candy-cane posts at the great door.
Owner rules: no crosses (the tree's star has five points, the windows have no glazing bars), no post with a crossbeam, symmetric about the
room's middle in x (24.5, the map's middle) and its middle in z.
"""
from __future__ import annotations

import argparse
import math
import shutil
import sys
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import tower_gen as T  # noqa: E402
from themes import THEMES  # noqa: E402

THEME = THEMES["christmas"]
X0, X1, Z0, Z1 = T.PREP_ROOM
F = T.PREP_FEET
CX = (X0 + X1) / 2            # 24.5
ICZ = (Z0 + Z1) // 2          # 20
WALL_TOP = F + 9              # the walls' last block before the roof starts to slope
RIDGE = F + 18                # the inside of the ridge
VENDOR_X = 22                 # the stall's first column: 22..28, the vendor at 25
MAP_X0, MAP_X1 = 13, 36       # the route map's panel on the north wall

LEAVES = "minecraft:spruce_leaves[distance=7,persistent=true,waterlogged=false]"
BULBS = ("minecraft:ochre_froglight", "minecraft:verdant_froglight", "minecraft:pearlescent_froglight", "minecraft:sea_lantern")
RED = "minecraft:red_wool"
WHITE = "minecraft:white_wool"
RED_C = "minecraft:red_concrete"
WHITE_C = "minecraft:white_concrete"
GOLD = "minecraft:gold_block"
STONE = "minecraft:stone_bricks"
SNOW = "minecraft:snow_block"


def ceiling(z: int) -> int:
    """The underside of the roof over row z: the walls' top at the side walls, rising one per two rows to the ridge."""
    return min(RIDGE, WALL_TOP + (min(z - Z0, Z1 - z) + 1) // 2 + 1)


def mirror_x(x: int) -> int:
    return X0 + X1 - x


def build() -> T.Grid:
    g = T.Grid(THEME, T.PREP_SIZE)
    g.grid[:] = g.id("wall")
    T.room(g, X0, X1, Z0, Z1, F, 10)
    # the roof: open up to the ceiling line, spruce boards on it, rafters every five columns and a ridge beam
    for x in range(X0, X1 + 1):
        for z in range(Z0, Z1 + 1):
            top = ceiling(z)
            g.air(x, F, z, x, top, z)
            g.at("vault", x, top + 1, z)
    for x in range(X0, X1 + 1, 5):
        for z in range(Z0, Z1 + 1):
            g.at("rib", x, ceiling(z), z)
            g.at("rib", mirror_x(x), ceiling(z), z)
    g.box("rib", X0, RIDGE, ICZ - 1, X1, RIDGE, ICZ + 1)
    # walls: dark oak wainscot (room() laid it), an icing band, brick, icing drips under the eaves, timber posts under the rafters
    for x in range(X0, X1 + 1):
        for z in (Z0 - 1, Z1 + 1):
            g.at("trim", x, F + 2, z)
            g.at("trim", x, WALL_TOP + 1, z)
            if x % 3 == 0:
                g.at("trim", x, WALL_TOP, z)
    for z in range(Z0, Z1 + 1):
        for x in (X0 - 1, X1 + 1):
            g.at("trim", x, F + 2, z)
    for x in range(X0, X1 + 1, 5):
        for xx in (x, mirror_x(x)):
            for z in (Z0, Z1):
                if z == Z0 and MAP_X0 - 2 <= xx <= MAP_X1 + 2:
                    continue                                    # the chimney breast: the route map's panel stays in plain sight
                g.box("pier", xx, F, z, xx, WALL_TOP, z)
    # the floor: spruce boards with a dark border, and the rug in the middle
    g.box("floor", X0, F - 1, Z0, X1, F - 1, Z1)
    for x in range(X0, X1 + 1):
        for z in range(Z0, Z1 + 1):
            if x in (X0, X1) or z in (Z0, Z1):
                g.at("minecraft:dark_oak_planks", x, F - 1, z)
    rug(g)
    map_breast(g)
    for fx in (8, mirror_x(8 + 8)):
        fireplace(g, fx)
    T.vendor_stand(g, VENDOR_X, Z1 - 5, F, "north")
    tree(g)
    side_windows(g)
    landing_arch(g)
    dais_and_door(g)
    # chandeliers from the ridge beam and the rafters, lighting the floor
    for x in (12, mirror_x(12)):
        for z in (ICZ - 7, ICZ + 7):
            T.chandelier(g, x, z, F, 6)
    # a lantern hung under every rafter near each wall, so the walls are lit as well as the floor
    for x in range(X0 + 5, X1 - 4, 5):
        for xx in (x, mirror_x(x)):
            for z in (Z0 + 2, Z1 - 2):
                if g.grid[xx, ceiling(z) - 1, z] == 0:
                    g.at("minecraft:lantern[hanging=true,waterlogged=false]", xx, ceiling(z) - 1, z)
    T.connect(g.grid, g.palette, g.id)
    return g


def rug(g: T.Grid) -> None:
    """A round peppermint rug under the tree: three red arms swirling on white, a gold rim."""
    cz = ICZ
    for x in range(X0, X1 + 1):
        for z in range(Z0, Z1 + 1):
            d = math.hypot(x - CX, z - cz)
            if d > 9.5:
                continue
            if d > 8.6:
                block = GOLD
            else:
                a = math.atan2(z - cz, x - CX) + d / 3.0
                block = RED if math.sin(3 * a) > 0.1 else WHITE
            g.at(block, x, F - 1, z)


def map_breast(g: T.Grid) -> None:
    """The route-map panel on the north wall framed as a chimney breast: brick piers either side up to the roof, a spruce mantel over the panel
    with a garland and lights along it, a stone hearth in front."""
    panel_x0, panel_x1 = MAP_X0, MAP_X1
    for x in (panel_x0 - 2, panel_x0 - 1, panel_x1 + 1, panel_x1 + 2):
        g.box("minecraft:bricks", x, F, Z0, x, ceiling(Z0), Z0)
    g.box("minecraft:bricks", panel_x0 - 2, F + 10, Z0, panel_x1 + 2, ceiling(Z0), Z0)
    g.box("minecraft:spruce_slab[type=top]", panel_x0 - 2, F + 9, Z0, panel_x1 + 2, F + 9, Z0)
    for x in range(panel_x0 - 2, panel_x1 + 3):                # a garland with lights along the mantel
        g.at(BULBS[(x // 3) % 4] if x % 3 == 1 else LEAVES, x, F + 10, Z0)


def fireplace(g: T.Grid, x0: int) -> None:
    """A stone fireplace nine wide against the south wall: a breast up to the roof, a firebox with logs and a glow, a mantel with two stockings
    hanging from it, a wreath above."""
    z_back = Z1
    zf = Z1 - 2                                         # the breast's front face
    g.box(STONE, x0, F, zf, x0 + 8, ceiling(zf), z_back)
    # the firebox: three high, five wide, two deep
    g.air(x0 + 2, F, zf, x0 + 6, F + 2, zf + 1)
    g.box("minecraft:ochre_froglight", x0 + 2, F, z_back, x0 + 6, F + 1, z_back)
    g.box("minecraft:stripped_spruce_log[axis=x]", x0 + 2, F, zf + 1, x0 + 6, F, zf + 1)
    g.box("minecraft:yellow_stained_glass", x0 + 3, F + 1, zf + 1, x0 + 5, F + 1, zf + 1)
    g.at("minecraft:red_stained_glass", x0 + 4, F + 2, zf + 1)
    g.box("minecraft:iron_bars", x0 + 2, F, zf, x0 + 6, F, zf)      # a low guard in front of the fire
    # the hearth and the mantel
    g.box("minecraft:stone_brick_slab[type=bottom]", x0, F, zf - 1, x0 + 8, F, zf - 1)
    g.box("minecraft:spruce_slab[type=top]", x0, F + 3, zf - 1, x0 + 8, F + 3, zf - 1)
    g.box("minecraft:spruce_planks", x0, F + 3, zf, x0 + 8, F + 3, zf)
    # two stockings hanging under the mantel: a white cuff, a red leg, the toe turned toward the fire
    for sx, toe in ((x0 + 1, 1), (x0 + 7, -1)):
        g.at(WHITE, sx, F + 2, zf - 1)
        g.at(RED, sx, F + 1, zf - 1)
        g.at(RED, sx, F, zf - 1)
        g.at(RED, sx + toe, F, zf - 1)
    # candles and a little tree on the mantel, a wreath on the breast above
    for x in (x0 + 1, x0 + 7):
        g.at("minecraft:red_candle[candles=3,lit=true,waterlogged=false]", x, F + 4, zf - 1)
    g.at("minecraft:potted_spruce_sapling", x0 + 4, F + 4, zf - 1)
    cy, cx = F + 7, x0 + 4
    for dx in range(-3, 4):
        for dy in range(-3, 4):
            d = math.hypot(dx, dy)
            if 1.5 <= d <= 2.6:
                g.at(RED_C if (dx + dy * 7 + x0) % 5 == 0 else LEAVES, cx + dx, cy + dy, zf - 1)
    g.box(RED, cx - 1, cy - 3, zf - 1, cx + 1, cy - 3, zf - 1)


def tree(g: T.Grid) -> None:
    """The lodge's tree in the middle of the rug: tiers of fir, lit ornaments, a gold garland wound round, a five-pointed star, presents."""
    tx, tz = int(CX), ICZ
    base = F
    g.box("minecraft:spruce_log[axis=y]", tx, base, tz, tx + 1, base + 1, tz + 1)
    height = 11
    for k in range(height):
        y = base + 2 + k
        r = 4.6 * (1 - k / height) * (1.0 - 0.25 * ((k % 4) / 4)) + 0.7
        for x in range(tx - 6, tx + 8):
            for z in range(tz - 6, tz + 8):
                d = math.hypot(x - (tx + 0.5), z - (tz + 0.5))
                if d > r:
                    continue
                block = LEAVES
                if d > r - 1.0:
                    a = (math.degrees(math.atan2(z - tz - 0.5, x - tx - 0.5)) + 360) % 360
                    if (a - k * 40) % 360 < 26:
                        block = GOLD
                    elif ((x * 7 + z * 13 + y * 3) % 9) == 0:
                        block = (RED_C, BULBS[0], "minecraft:light_blue_concrete", BULBS[2])[(x + z + y) % 4]
                g.at(block, x, y, z)
    # the star: five points in the x-y plane facing the party as they land (it faces west, toward the entry)
    star_y = base + 2 + height
    pts = []
    for i in range(10):
        rr = 2.6 if i % 2 == 0 else 1.1
        a = math.radians(90 + 36 * i)
        pts.append((rr * math.cos(a), rr * math.sin(a)))

    def inside(px: float, py: float) -> bool:
        hit, j = False, len(pts) - 1
        for i in range(len(pts)):
            (xi, yi), (xj, yj) = pts[i], pts[j]
            if (yi > py) != (yj > py) and px < (xj - xi) * (py - yi) / (yj - yi) + xi:
                hit = not hit
            j = i
        return hit
    for dz in range(-3, 4):
        for dy in range(-3, 4):
            if inside(dz, dy):
                for x in (tx, tx + 1):
                    g.at(GOLD if (dz, dy) != (0, 0) else "minecraft:ochre_froglight", x, star_y + 2 + dy, tz + dz)
    # presents round the foot of the tree, on the rug
    for i, (dx, dz, paper) in enumerate(((-5, 0, RED), (6, 1, "minecraft:green_wool"), (0, -5, WHITE), (1, 6, RED), (-4, -4, "minecraft:light_blue_wool"),
                                         (5, 5, WHITE), (-4, 5, "minecraft:green_wool"), (5, -4, RED))):
        x, z = tx + dx, tz + dz
        g.at(paper, x, F, z)
        g.at("minecraft:yellow_carpet", x, F + 1, z)


def side_windows(g: T.Grid) -> None:
    """Tall lit windows in the north and south walls between the rafters' posts: white glass backlit, an icing sill and head, no glazing bars."""
    # pairs of columns, each pair mirrored: beside the map's chimney breast on the north, between the fireplaces and the stall on the south
    for x, z_glass, z_light in ((6, Z0 - 1, Z0 - 2), (mirror_x(7), Z0 - 1, Z0 - 2), (18, Z1 + 1, Z1 + 2), (mirror_x(19), Z1 + 1, Z1 + 2)):
            g.box("glass", x, F + 3, z_glass, x + 1, F + 7, z_glass)
            g.box("light", x, F + 3, z_light, x + 1, F + 7, z_light)
            g.box("trim", x - 1, F + 8, z_glass, x + 2, F + 8, z_glass)


def landing_arch(g: T.Grid) -> None:
    """West: the lit arch the party lands in front of (as in every prep room), with candy-cane jambs."""
    g.air(X0 - 2, F, ICZ - 2, X0 - 1, F + 5, ICZ + 2)
    g.box("glass", X0 - 2, F, ICZ - 2, X0 - 2, F + 5, ICZ + 2)
    g.box("light", X0 - 3, F, ICZ - 2, X0 - 3, F + 5, ICZ + 2)
    g.box("trim", X0 - 1, F + 6, ICZ - 3, X0 - 1, F + 6, ICZ + 3)
    for z in (ICZ - 3, ICZ + 3):
        for y in range(F, F + 6):
            g.at(RED_C if (y + (z > ICZ)) % 2 else WHITE_C, X0 - 1, y, z)


def dais_and_door(g: T.Grid) -> None:
    """East: the ready dais, two steps to a gold ring, the great door (bars until the party is ready) between candy-cane posts, and the threshold
    passage behind it, exactly where every prep room has them."""
    for s, r in enumerate((5, 4)):
        g.box("wall_low", X1 - 1 - 2 * r, F + s, ICZ - r, X1, F + s, ICZ + r)
    g.box("accent", X1 - 7, F + 1, ICZ - 3, X1 - 2, F + 1, ICZ + 3)
    g.box("floor", X1 - 6, F + 1, ICZ - 2, X1 - 3, F + 1, ICZ + 2)
    g.air(X1 + 1, F + 2, ICZ - 3, X1 + 8, F + 11, ICZ + 3)
    g.box("floor", X1 + 1, F + 1, ICZ - 3, X1 + 8, F + 1, ICZ + 3)
    g.box(T.BARS, X1 + 2, F + 2, ICZ - 3, X1 + 2, F + 11, ICZ + 3)
    g.box("light", X1 + 9, F + 2, ICZ - 2, X1 + 9, F + 8, ICZ + 2)
    g.box("trim", X1 + 1, F + 12, ICZ - 4, X1 + 1, F + 12, ICZ + 4)
    g.at("accent", X1 + 1, F + 12, ICZ)
    for z in (ICZ - 4, ICZ + 4):
        for y in range(F + 2, F + 12):
            g.at(RED_C if (y + (z > ICZ)) % 2 else WHITE_C, X1 + 1, y, z)


def layout() -> dict:
    lay = T.prep_layout()
    lay["vendor"] = {"x": VENDOR_X + 3, "y": F, "z": Z1 - 3, "yaw": 180}
    lay["map"] = T.box(13, F + 2, Z0 - 1, 36, F + 8, Z0 - 1)
    return lay


def validate(g: T.Grid) -> list[str]:
    lay = layout()
    w = T.Walker(g)
    problems = []
    for name in ("entry", "vendor"):
        if not w.standable(*T._cell(lay[name])):
            problems.append(f"the {name} anchor is not standable")
    shut = w.reach(T._cell(lay["entry"]), [])
    if T._mid(lay["dais"], lay["dais"]["min"][1]) not in shut:
        problems.append("the ready dais is not reachable from the entry")
    if T._mid(lay["threshold"], lay["threshold"]["min"][1]) in shut:
        problems.append("the threshold is reachable with the great door shut")
    if T._mid(lay["threshold"], lay["threshold"]["min"][1]) not in w.reach(T._cell(lay["entry"]), [lay["door"]]):
        problems.append("the threshold is not reachable with the great door open")
    vx, vy, vz = T._cell(lay["vendor"])
    if (vx, vy, vz - 2) not in shut:
        problems.append("nobody can walk up to the vendor's counter")
    panel = {g.name(x, F + 4, Z0 - 1) for x in range(13, 37)}
    if panel != {"minecraft:black_concrete"} and panel != {THEME.get("map_panel", "minecraft:black_concrete")}:
        problems.append(f"the map panel is not a whole black panel: {sorted(panel)}")
    # the map is drawn on the panel's face, in the row in front of it: nothing may stand there (5 Dec 2026: timber posts hid it)
    blocking = sorted({(x, g.name(x, y, Z0)) for x in range(MAP_X0, MAP_X1 + 1) for y in range(F + 2, F + 9) if g.grid[x, y, Z0] != 0})
    if blocking:
        problems.append(f"blocks stand in front of the map panel: {blocking[:6]}")
    return problems


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--install", action="store_true")
    ap.add_argument("--sheet", type=Path)
    args = ap.parse_args()
    g = build()
    # the map panel itself is the same as every prep room's (the route map's display entities stand in front of it)
    g.box("minecraft:black_concrete", 13, F + 2, Z0 - 1, 36, F + 8, Z0 - 1)
    g.box("trim", 12, F + 1, Z0 - 1, 37, F + 1, Z0 - 1)
    problems = validate(g)
    solid = int(np.count_nonzero(g.grid))
    dropped = T.trim(g)
    problems += [f"shell: {p}" for p in T.shell_closed(g, [T._cell(layout()["entry"])])]
    problems += T.held_window_problems(g.grid, "christmas_prep")
    print(f"christmas_prep: {solid:,} blocks, {solid - dropped:,} kept after the trim")
    for p in problems:
        print("FAIL", p)
    if problems:
        return 1
    print("validation: PASS (entry -> dais, the threshold only through the great door, the vendor reachable, the map panel whole, shell closed)")
    out = T.ROOT / "validation" / "schematics" / "christmas"
    n = T.write_nbt(g, out / "christmas_prep.nbt")
    print(f"wrote {out / 'christmas_prep.nbt'} ({n:,} blocks)")
    import json
    (out / "christmas_prep.layout.json").write_text(json.dumps(layout(), indent=2) + "\n")
    if args.install:
        dest = T.ROOT / "src/main/resources/data/cobbletowers/structure/christmas_prep.nbt"
        shutil.copyfile(out / "christmas_prep.nbt", dest)
        print("installed", dest)
    if args.sheet:
        sheet(g, args.sheet)
    return 0


def sheet(g: T.Grid, path: Path) -> None:
    sys.path.insert(0, str(HERE.parent / "halloween_tower"))
    import view as V
    from PIL import Image
    scene = V.Scene(g.grid, g.palette)
    shots = [((X0 + 1.5, F + 1.62, ICZ + 0.5), 270, 4), ((X1 - 4.5, F + 3.62, ICZ + 0.5), 90, 6),
             ((8.5, F + 1.62, 13.5), 180, -4), ((30.5, F + 1.62, 13.5), 0, 0)]
    out = Image.new("RGB", (1280, 720))
    for k, (eye, yaw, pitch) in enumerate(shots):
        out.paste(scene.render(eye, yaw, pitch, 640, 360, 90), ((k % 2) * 640, (k // 2) * 360))
    out.save(path)
    print("sheet", path)


if __name__ == "__main__":
    sys.exit(main())
