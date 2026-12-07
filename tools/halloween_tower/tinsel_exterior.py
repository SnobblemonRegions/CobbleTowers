"""Tinselpeak's outside (P60): a cartoon gingerbread lodge on a snowy floating island.

The building is the re-skinned Hollow's Eve tower with Tinselpeak's rooms (tinsel_build.py); this draws everything round and above it, in the same
canvas the Hollow's Eve outside used (exterior.Canvas, assemble, crop, shift), so the layout's offsets work the same way:

    the island   a rounded snow-capped rock, stone and calcite below, packed-ice icicles under it, fir trees, a snowman pair, presents, lamp posts
    the walls    gingerbread brick with icing: a white band and drips at every floor, white strips between the windows, a gumdrop where they meet,
                 lit windows with icing sills and heads and red shutters (warm on the Pine floors, cold blue on the Frost floors 6 to 9)
    the corners  four candy-cane towers, red and white in a spiral, each under a snow cone with a lantern on its tip
    the roof     snow-covered gables round the open court of the Summit: a tall hall roof on the north with two chimneys, lower wings, fairy
                 lights along every ridge, icing drips under the eaves
    the tree     the great tree on the Summit's planter climbs out of the court and carries a gold five-pointed star
    the front    a porch on candy-cane columns up five steps, a tall door, a big wreath in the gable, a boardwalk out to the island's edge

Owner rules: no crosses or plus shapes (balls are five wide, never three; stars have five points; the wreath is a ring), no post with a
crossbeam, nothing floating, no Halloween block. Everything is symmetric about the door axis x = M + 48 except the great tree, which stands where
the Summit's planter is.
"""
from __future__ import annotations

import math

import hollow_tower as H
import tinsel_build as TB
from exterior import BX, BZ, D, M, Canvas, assemble, building_view, crop, in_building, noise, shift  # noqa: F401  (re-exported)

AIR = "minecraft:air"
CX = CZ = M + 48
ROOF = D + H.feet(H.FLOORS) + H.CLEAR + 1           # the top of the building's roof slab
SOUTH = M + BZ                                      # the first row outside the south (front) wall

MUD = "minecraft:mud_bricks"
SNOW = "minecraft:snow_block"
PLANKS = "minecraft:spruce_planks"
STONE_BRICKS = "minecraft:stone_bricks"
RED_C = "minecraft:red_concrete"
WHITE_C = "minecraft:white_concrete"
GOLD = "minecraft:gold_block"
LANTERN = TB.LANTERN
HANGING = TB.HANGING
WARM_GLASS = "minecraft:yellow_stained_glass"
COLD_GLASS = "minecraft:light_blue_stained_glass"
WARM_LAMP = "minecraft:ochre_froglight"
COLD_LAMP = "minecraft:sea_lantern"
GUMDROPS = ("minecraft:red_concrete", "minecraft:lime_concrete")
SKIRTS = (2, 5, 9)          # a snowy pent roof over these floors' bands: the base, the Pine floors, the Frost floors and the Summit read as tiers


def snow_layer(n: int) -> str:
    return f"minecraft:snow[layers={n}]"


def set_if_air(c: Canvas, x: int, y: int, z: int, block: str) -> None:
    if c.inside(x, y, z) and c.grid[x, y, z] == 0:
        c.set(x, y, z, block)


class FloorView:
    """Floor-local building coordinates written onto the canvas (mirrored like the floor), so tinsel_build's pieces can draw past the top of the
    building's own box, where the great tree goes."""

    def __init__(self, c: Canvas, floor: int) -> None:
        self.c = c
        self.mirror = H.mirrored(floor)

    def _x(self, x: int) -> int:
        return M + (H.SIZE_X - 1 - x if self.mirror else x)

    def _b(self, block: str) -> str:
        if not self.mirror:
            return block
        return block.replace("facing=east", "facing=@").replace("facing=west", "facing=east").replace("facing=@", "facing=west")

    def set(self, x: int, y: int, z: int, block: str) -> None:
        self.c.set(self._x(x), D + y, M + z, self._b(block))

    def fill(self, x0: int, x1: int, y0: int, y1: int, z0: int, z1: int, block: str) -> None:
        a, b = sorted((self._x(x0), self._x(x1)))
        self.c.fill(a, b, D + y0, D + y1, M + z0, M + z1, self._b(block))


# ---- the island -----------------------------------------------------------------------------------------------------------------

def island(c: Canvas) -> None:
    """A rounded-square rock with a soft wavy edge: snow on top, stone, andesite and calcite below, a few packed-ice icicles hanging under it."""
    reach = 74.0                                        # the wave tops out near 79: a tower cell holds 80 blocks round its centre
    for x in range(c.size[0]):
        for z in range(c.size[2]):
            dx, dz = x - CX, z - CZ
            ang = math.atan2(dz, dx)
            edge = 1.0 + 0.04 * math.sin(ang * 5 + 1.3) + 0.02 * math.sin(ang * 11) + (noise(x // 4, z // 4, 3) % 100) / 3000.0
            r = ((abs(dx) / reach) ** 4 + (abs(dz) / reach) ** 4) ** 0.25
            if r >= edge:
                continue
            t = r / edge
            depth = int(2 + 12.0 * (1.0 - t) ** 0.7 + (noise(x, z, 5) % 3))
            for y in range(D - depth, D + 1):
                if y >= D and in_building(x, z):
                    continue
                n = noise(x, z, y)
                if y == D:
                    block = SNOW
                elif y == D - 1 and t > 0.93:
                    block = SNOW                                       # the snow wraps over the edge
                else:
                    block = "minecraft:stone" if n < 380 else "minecraft:andesite" if n < 640 else "minecraft:calcite" if n < 820 else \
                        "minecraft:cobblestone"
                c.set(x, y, z, block)
            # icicles under the rim
            if 0.55 < t < 0.97 and noise(x, z, 17) < 22:
                length = 2 + noise(x, z, 18) % 5
                for k in range(1, length + 1):
                    c.set(x, D - depth - k, z, "minecraft:packed_ice")


def plinth(c: Canvas) -> None:
    """A stone-brick footing round the walls, two steps, snow on its treads; open in front where the porch stands."""
    for x in range(M - 7, M + BX + 7):
        for z in range(M - 7, M + BZ + 7):
            if in_building(x, z) or c.at(x, D, z) == AIR:
                continue
            ring = max(M - x, x - (M + BX - 1), M - z, z - (M + BZ - 1))
            if z >= SOUTH and abs(x - CX) <= 13:
                continue
            if ring <= 3:
                c.fill(x, x, D + 1, D + 2, z, z, STONE_BRICKS)
                c.set(x, D + 3, z, snow_layer(2))
            elif ring <= 6:
                c.set(x, D + 1, z, STONE_BRICKS)
                c.set(x, D + 2, z, snow_layer(2))


# ---- the walls --------------------------------------------------------------------------------------------------------------------

def faces():
    """Each outer face of the building: (name, the plane's fixed coordinate, the outward step, the axis it runs along). For the north and south
    faces the plane is z and the face runs along x; for west and east, the plane is x and it runs along z."""
    return (("n", M, -1, "x"), ("s", M + BZ - 1, 1, "x"), ("w", M, -1, "z"), ("e", M + BX - 1, 1, "z"))


def at_face(name: str, plane: int, out: int, along: int, depth: int = 0) -> tuple[int, int]:
    """The canvas (x, z) of a point `along` the face, `depth` blocks out from its plane (negative: into the wall)."""
    if name in ("n", "s"):
        return M + along, plane + out * depth
    return plane + out * depth, M + along


def window_spots(name: str) -> range:
    return range(8, 90, 12) if name in ("n", "s") else range(8, 70, 8)


def strip_spots(name: str) -> list[int]:
    return [a + 6 for a in range(8, 78, 12)] if name in ("n", "s") else [a + 5 for a in range(8, 62, 8)]


def walls(c: Canvas) -> None:
    """Icing on the gingerbread: bands and drips at every floor, strips between the windows, gumdrops where they cross; lit windows with sills,
    heads and shutters. Only the outer layer of the wall is touched, and only where it is plain brick (plus the window panes themselves)."""
    for name, plane, out, axis in faces():
        length = BX if axis == "x" else BZ
        for floor in range(1, H.FLOORS + 1):
            f = D + H.feet(floor)
            cold = 6 <= floor <= 9
            glass, lamp = (COLD_GLASS, COLD_LAMP) if cold else (WARM_GLASS, WARM_LAMP)
            if name == "s" and floor <= 2:
                spots = [a for a in window_spots(name) if abs(a + 1 - 48) > 12]     # the porch and its door stand in the middle
            else:
                spots = list(window_spots(name))
            for a in spots:
                for da in range(3):
                    x, z = at_face(name, plane, out, a + da)
                    xi, zi = at_face(name, plane, out, a + da, -1)
                    c.fill(x, x, f + 2, f + 5, z, z, glass)
                    c.fill(xi, xi, f + 2, f + 5, zi, zi, lamp)
                # a round head, an icing lintel round it, a sill one out, red shutters either side
                x, z = at_face(name, plane, out, a + 1)
                xi, zi = at_face(name, plane, out, a + 1, -1)
                c.set(x, f + 6, z, glass)
                c.set(xi, f + 6, zi, lamp)
                for da, y in ((0, f + 6), (2, f + 6), (1, f + 7)):
                    x, z = at_face(name, plane, out, a + da)
                    c.set(x, y, z, SNOW)
                for da in (-1, 3):
                    x, z = at_face(name, plane, out, a + da)
                    c.fill(x, x, f + 2, f + 5, z, z, RED_C)
                for da in range(-1, 4):
                    x, z = at_face(name, plane, out, a + da, 1)
                    c.set(x, f + 1, z, SNOW)
            # the band at the slab, drips under it
            band = f + H.CLEAR
            for a in range(length):
                x, z = at_face(name, plane, out, a)
                c.set(x, band, z, SNOW)
                c.set(x, band + 1, z, SNOW if floor == H.FLOORS else c.at(x, band + 1, z))
                if a % 3 == 1 and c.at(x, band - 1, z) == MUD:
                    c.set(x, band - 1, z, SNOW)
                    if a % 6 == 1 and c.at(x, band - 2, z) == MUD:
                        c.set(x, band - 2, z, SNOW)
        # strips between the windows, full height, and gumdrops on them at every band
        for a in strip_spots(name):
            x, z = at_face(name, plane, out, a)
            for y in range(D + 1, ROOF + 1):
                if c.at(x, y, z) == MUD:
                    c.set(x, y, z, SNOW)
            for floor in range(1, H.FLOORS + 1):
                gx, gz = at_face(name, plane, out, a, 1)
                c.set(gx, D + H.feet(floor) + H.CLEAR, gz, GUMDROPS[(floor + a) % len(GUMDROPS)])
        # the base course: icing along the foot of the wall
        for a in range(length):
            x, z = at_face(name, plane, out, a)
            if c.at(x, D + 1, z) == MUD:
                c.set(x, D + 1, z, "minecraft:calcite")


def skirt(c: Canvas, floor: int) -> None:
    """A pent roof round the building at a floor's band: three deep, white quartz stairs on a slope down from the wall, a red fascia under its lip
    with a light in every third block. Solid underneath, so every block of it touches the wall through its neighbours."""
    band = D + H.feet(floor) + H.CLEAR
    toward = {"n": "south", "s": "north", "w": "east", "e": "west"}
    for name, plane, out, axis in faces():
        length = BX if axis == "x" else BZ
        for a in range(-3, length + 3):
            if name == "s" and floor <= 2 and abs(a - 48) <= 15:
                continue                                           # the porch's gable stands here
            for depth in (1, 2, 3):
                x, z = at_face(name, plane, out, a, depth)
                if name in ("w", "e") and not (0 <= a < length):
                    continue
                top = band + 3 - depth
                for y in range(band - 1, top):
                    c.set(x, y, z, PLANKS)
                c.set(x, top, z, f"minecraft:smooth_quartz_stairs[facing={toward[name]},half=bottom,shape=straight,waterlogged=false]")
                if depth == 3:
                    c.set(x, band - 1, z, TB.BULBS[(a // 3) % len(TB.BULBS)] if a % 3 == 1 else RED_C)


# ---- the candy-cane towers ----------------------------------------------------------------------------------------------------------

def candy_tower(c: Canvas, cx: int, cz: int, radius: int, top: int) -> None:
    """A round tower outside the building's corner: red and white in a spiral, a ring of lit windows every ten blocks, a snow cone with a red brim
    and a lantern on its tip."""
    for x in range(cx - radius, cx + radius + 1):
        for z in range(cz - radius, cz + radius + 1):
            d = math.hypot(x - cx, z - cz)
            if d > radius + 0.4 or in_building(x, z):
                continue
            ang = math.atan2(z - cz, x - cx)
            for y in range(D + 1, top + 1):
                stripe = int(math.floor(ang / (2 * math.pi) * 10 + y / 4.0)) % 2
                block = RED_C if stripe else WHITE_C
                rim = d > radius - 0.6
                if rim and (y - D) % 10 in (4, 5, 6) and int(math.degrees(ang) + 360) % 45 < 12:
                    block = WARM_GLASS
                    ix = cx + round((x - cx) * (radius - 1) / max(d, 1))
                    iz = cz + round((z - cz) * (radius - 1) / max(d, 1))
                    if not in_building(ix, iz):
                        c.set(ix, y, iz, WARM_LAMP)
                    c.set(x, y, z, block)
                    continue
                if not rim and c.at(x, y, z) == WARM_LAMP:
                    continue
                c.set(x, y, z, block if rim else MUD)
    # the cone: a red brim, then snow narrowing to a point, a lantern on it
    height = int(radius * 1.9)
    for x in range(cx - radius - 2, cx + radius + 3):
        for z in range(cz - radius - 2, cz + radius + 3):
            d = math.hypot(x - cx, z - cz)
            for k in range(height + 1):
                r = (radius + 1.6) * (1 - k / height)
                if d <= r:
                    c.set(x, top + 1 + k, z, RED_C if k == 0 and d > r - 1.2 else SNOW)
    c.set(cx, top + height + 2, cz, GOLD)
    c.set(cx, top + height + 3, cz, LANTERN)


# ---- the roof ---------------------------------------------------------------------------------------------------------------------

# Building-local rectangles, each a gable: (x0, x1, z0, z1, the axis its ridge runs along, the most it rises)
GABLES = (
    (-1, 97, -1, 34, "x", 19),       # the north hall: tall
    (-1, 17, 35, 97, "z", 10),       # the west wing
    (79, 97, 35, 97, "z", 10),       # the east wing
    (18, 78, 75, 97, "x", 10),       # the south range over the gallery
)
COURT = (18, 78, 35, 74)             # the Summit's open court with its parapet (floor 10, symmetric in x so mirroring does not matter)


def roof_height(bx: int, bz: int) -> int:
    if COURT[0] <= bx <= COURT[1] and COURT[2] <= bz <= COURT[3]:
        return 0
    best = 0
    for x0, x1, z0, z1, axis, rise in GABLES:
        if x0 <= bx <= x1 and z0 <= bz <= z1:
            across = min(bz - z0, z1 - bz) if axis == "x" else min(bx - x0, x1 - bx)
            best = max(best, min(across + 1, rise))
    return best


def roof(c: Canvas) -> None:
    """Snow-covered gables from a height field: white quartz stairs on the slopes, snow on the flats and ridges, spruce inside, gingerbread brick
    with icing where a roof ends in a gable wall; fairy lights along the ridges, icing drips and lights under the eaves. Writes only into air, so
    the great tree (drawn first) keeps its place."""
    hf = {}
    for bx in range(-1, BX + 1):
        for bz in range(-1, BZ + 1):
            h = roof_height(bx, bz)
            if h:
                hf[(bx, bz)] = h

    def h_at(bx: int, bz: int) -> int:
        return hf.get((bx, bz), 0)

    for (bx, bz), h in hf.items():
        x, z = M + bx, M + bz
        edge = any(h_at(bx + dx, bz + dz) == 0 for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        for y in range(ROOF + 1, ROOF + h):
            set_if_air(c, x, y, z, MUD if edge else PLANKS)
        top = ROOF + h
        lower = [(dx, dz) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)) if h_at(bx + dx, bz + dz) == h - 1]
        higher = [(dx, dz) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)) if h_at(bx + dx, bz + dz) > h]
        if higher and not edge:
            dx, dz = higher[0]
            facing = {(1, 0): "east", (-1, 0): "west", (0, 1): "south", (0, -1): "north"}[(dx, dz)]
            set_if_air(c, x, top, z, f"minecraft:smooth_quartz_stairs[facing={facing},half=bottom,shape=straight,waterlogged=false]")
        elif not higher and lower and len(lower) >= 2 and h > 2 and (bx + bz) % 3 == 0:
            set_if_air(c, x, top, z, TB.BULBS[(bx // 3 + bz // 3) % len(TB.BULBS)])      # a fairy light on the ridge
        else:
            set_if_air(c, x, top, z, SNOW)
        if edge and h > 1:
            set_if_air(c, x, top, z, SNOW)
    # under the eaves (the ring one out from the walls): icing drips down the wall and a light every fourth block
    for name, plane, out, axis in faces():
        length = BX if axis == "x" else BZ
        for a in range(length):
            x, z = at_face(name, plane, out, a)
            if c.at(x, ROOF, z) in (MUD, SNOW) and a % 2 == 0:
                c.set(x, ROOF - 1, z, SNOW)
            ex, ez = at_face(name, plane, out, a, 1)
            if a % 4 == 2 and c.at(ex, ROOF + 1, ez) != AIR:
                set_if_air(c, ex, ROOF, ez, TB.BULBS[(a // 4) % len(TB.BULBS)])


def chimney(c: Canvas, x: int, z: int, top: int) -> None:
    """A brick chimney three across with a stone lip and snow on it."""
    for y in range(ROOF + 1, top + 1):
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                c.set(x + dx, y, z + dz, "minecraft:bricks")
    c.fill(x - 2, x + 2, top + 1, top + 1, z - 2, z + 2, STONE_BRICKS)
    c.fill(x - 2, x + 2, top + 2, top + 2, z - 2, z + 2, snow_layer(3))
    c.set(x, top + 1, z, "minecraft:air")
    c.set(x, top + 2, z, "minecraft:air")


# ---- the front -------------------------------------------------------------------------------------------------------------------

def candy_column(c: Canvas, x0: int, z0: int, y0: int, y1: int) -> None:
    """A column two across in a red-and-white spiral, a gold ring at its top."""
    ring = ((0, 0), (1, 0), (1, 1), (0, 1))
    for y in range(y0, y1 + 1):
        for k, (dx, dz) in enumerate(ring):
            c.set(x0 + dx, y, z0 + dz, RED_C if (y + k) % 4 < 2 else WHITE_C)
    c.fill(x0, x0 + 1, y1 + 1, y1 + 1, z0, z0 + 1, GOLD)


def porch(c: Canvas) -> None:
    """The front: five broad steps to a deck under a snowy gable on two candy-cane columns, a tall spruce door with a gold knob in an icing arch,
    lanterns hung from the porch's beam, a big wreath in the gable."""
    deck = D + 5
    depth = 10
    # the deck
    c.fill(CX - 12, CX + 12, D + 1, deck - 1, SOUTH, SOUTH + depth - 1, STONE_BRICKS)
    c.fill(CX - 12, CX + 12, deck, deck, SOUTH, SOUTH + depth - 1, PLANKS)
    # five steps down to the boardwalk
    for i in range(1, 6):
        z = SOUTH + depth + (5 - i)
        if i > 1:
            c.fill(CX - 8, CX + 8, D + 1, D + i - 1, z, z, STONE_BRICKS)
        c.fill(CX - 8, CX + 8, D + i, D + i, z, z, "minecraft:spruce_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]")
    for x in (CX - 9, CX + 9):                                      # cheeks with a lamp on each
        c.fill(x, x, D + 1, deck, SOUTH + depth, SOUTH + depth + 4, STONE_BRICKS)
        c.set(x, deck + 1, SOUTH + depth + 4, "minecraft:snow[layers=2]")
        c.set(x, deck + 1, SOUTH + depth, LANTERN)
    # the columns and the beam they carry (a beam on two columns, a porch: the gable sits on it)
    beam_y = deck + 13
    for x0 in (CX - 11, CX + 10):
        candy_column(c, x0, SOUTH + depth - 2, deck + 1, beam_y - 2)
    c.fill(CX - 12, CX + 12, beam_y, beam_y, SOUTH, SOUTH + depth - 1, "minecraft:stripped_dark_oak_wood")
    for x in (CX - 6, CX, CX + 6):
        c.set(x, beam_y - 1, SOUTH + depth - 4, HANGING)
    # the gable: brick, snow on its slopes, the wreath in it
    half = 13
    for k in range(half + 1):
        y = beam_y + 1 + k
        w = half - k
        for x in range(CX - w, CX + w + 1):
            for z in range(SOUTH - 1, SOUTH + depth + 1):
                edge = abs(x - CX) == w
                front = z == SOUTH + depth
                if edge:
                    c.set(x, y, z, SNOW)
                elif front or z == SOUTH + depth - 1 or z < SOUTH + depth:
                    c.set(x, y, z, MUD if front else PLANKS)
        if w == 0:
            c.set(CX, y + 1, SOUTH + depth, GOLD)
    for x in range(CX - half - 1, CX + half + 2):                   # the eave: snow drips along the front of the gable's foot
        if (x - CX) % 2 == 0:
            c.set(x, beam_y, SOUTH + depth, SNOW)
    wreath_ring(c, CX, beam_y + 6, SOUTH + depth + 1, 4)
    # the door: an arch of icing round a tall spruce door with a gold knob, in the wall's outer layer
    plane = M + BZ - 1
    dy0 = deck + 1
    for x in range(CX - 4, CX + 5):
        for y in range(dy0, dy0 + 12):
            dx, dyv = x - CX, y - dy0
            inside = abs(dx) <= 3 and (dyv <= 8 or math.hypot(dx, dyv - 8) <= 3.3)
            ring = not inside and abs(dx) <= 4 and (dyv <= 8 or math.hypot(dx, dyv - 8) <= 4.4)
            if inside:
                c.set(x, y, plane, "minecraft:stripped_dark_oak_wood" if abs(dx) == 3 or dx == 0 else PLANKS)
            elif ring:
                c.set(x, y, plane, SNOW)
    c.set(CX + 2, dy0 + 4, plane + 1, GOLD)
    c.set(CX - 2, dy0 + 4, plane + 1, GOLD)


def wreath_ring(c: Canvas, cx: int, cy: int, z: int, r: int) -> None:
    """A round wreath standing in the plane z: two blocks thick in the ring, lit berries and gold in it, a red bow at its foot."""
    for dx in range(-r - 2, r + 3):
        for dy in range(-r - 2, r + 3):
            d = math.hypot(dx, dy)
            if r - 1.1 <= d <= r + 0.9:
                n = noise(cx + dx, cy + dy, 7) % 9
                block = TB.LEAVES if n > 2 else ("minecraft:red_concrete", WARM_LAMP, GOLD)[n]
                c.set(cx + dx, cy + dy, z, block)
    # the bow: two loops and two tails under the ring
    y = cy - r - 1
    for dx in (-3, -2, -1, 0, 1, 2, 3):
        c.set(cx + dx, y, z, "minecraft:red_wool")
    for dx in (-3, -2, 2, 3):
        c.set(cx + dx, y + 1, z, "minecraft:red_wool")
    for dx in (-2, 2):
        c.set(cx + dx, y - 1, z, "minecraft:red_wool")
        c.set(cx + dx + (1 if dx > 0 else -1), y - 2, z, "minecraft:red_wool")


# ---- round the island ------------------------------------------------------------------------------------------------------------

def boardwalk(c: Canvas) -> None:
    """A spruce boardwalk from the porch steps to the island's edge, lamp posts along it."""
    z0 = SOUTH + 15
    for z in range(z0, c.size[2]):
        if c.at(CX, D, z) == AIR:
            break
        for x in range(CX - 3, CX + 4):
            if c.at(x, D, z) != AIR:
                c.set(x, D, z, PLANKS if abs(x - CX) < 3 else "minecraft:stripped_spruce_wood")
        if (z - z0) % 7 == 3:
            for x in (CX - 5, CX + 5):
                if c.at(x, D, z) != AIR:
                    TB.lamp_post(c_view(c), x, D + 1, z)


class c_view:  # noqa: N801  (a thin adapter so tinsel_build's pieces draw straight onto the canvas)
    def __init__(self, c: Canvas) -> None:
        self.c = c

    def set(self, x: int, y: int, z: int, block: str) -> None:
        self.c.set(x, y, z, block)

    def fill(self, x0: int, x1: int, y0: int, y1: int, z0: int, z1: int, block: str) -> None:
        self.c.fill(x0, x1, y0, y1, z0, z1, block)


def snowman(c: Canvas, x: int, z: int, face: int) -> None:
    """A snowman: a ball five across, one four across, a head, a red scarf, coal eyes, a terracotta nose, a top hat. `face` is +1 or -1 in x."""
    y0 = D + 1
    for dx in range(-2, 3):
        for dy in range(0, 5):
            for dz in range(-2, 3):
                if TB.sphere_r(dx, dy - 2, dz) <= 2.45:
                    c.set(x + dx, y0 + dy, z + dz, SNOW)
    for dx in (-2, -1, 0, 1):
        for dy in range(0, 4):
            for dz in (-2, -1, 0, 1):
                if TB.sphere_r(dx + 0.5, dy - 1.5, dz + 0.5) <= 2.0:
                    c.set(x + dx, y0 + 5 + dy, z + dz, SNOW)
    c.fill(x - 1, x + 1, y0 + 8, y0 + 8, z - 1, z + 1, "minecraft:red_wool")
    c.fill(x - 1, x + 1, y0 + 9, y0 + 11, z - 1, z + 1, SNOW)
    c.set(x + face * 2, y0 + 10, z, "minecraft:orange_terracotta")
    for dz in (-1, 1):
        c.set(x + face * 2, y0 + 11, z + dz, "minecraft:coal_block")
    c.fill(x - 1, x + 1, y0 + 12, y0 + 12, z - 1, z + 1, "minecraft:black_concrete")
    c.fill(x, x, y0 + 13, y0 + 14, z, z, "minecraft:black_concrete")


def grounds(c: Canvas) -> None:
    """Firs round the lodge (a few dressed near the front), a snowman either side of the boardwalk, presents by the porch, soft snow."""
    v = c_view(c)
    spots = ((-62, -30), (-64, 8), (-60, 40), (62, -30), (64, 8), (60, 40), (-30, -64), (8, -66), (36, -62),
             (-40, 62), (40, 62), (-56, 58), (56, 58))
    for k, (dx, dz) in enumerate(spots):
        x, z = CX + dx, CZ + dz
        if c.at(x, D, z) == AIR or in_building(x, z):
            continue
        dressed = dz > 50
        TB.cone_tree(v, x, D + 1, z, 12 + noise(x, z, 4) % 6, 3.6 + (noise(x, z, 6) % 10) / 10, dressed, True)
    for side in (-1, 1):
        snowman(c, CX + side * 12, SOUTH + 24, -side)
    for side in (-1, 1):
        x0 = CX + side * 17
        TB.big_present(v, x0 - 2, x0 + 2, D + 1, 4, SOUTH + 8, SOUTH + 12, "minecraft:red_wool" if side < 0 else "minecraft:green_wool", GOLD)
        TB.big_present(v, x0 - 1 + side * 4, x0 + 1 + side * 4, D + 1, 3, SOUTH + 14, SOUTH + 16, "minecraft:white_wool",
                       "minecraft:red_wool")
    for x in range(c.size[0]):
        for z in range(c.size[2]):
            if c.grid[x, D, z] and c.at(x, D, z) == SNOW and c.grid[x, D + 1, z] == 0 and noise(x, z, 31) < 260:
                c.set(x, D + 1, z, snow_layer(1 + noise(x, z, 32) % 2))


def giant_tree(c: Canvas) -> None:
    """The giant tree: on the north hall's roof, on the front axis, its trunk on the ridge and its skirts over the slopes (the roof is drawn after
    it, into air only), ornaments, a gold garland and the big gold star on top."""
    base = ROOF + 15
    TB.cone_tree(c_view(c), CX, base, M + 17, 60, 15.0, True, True, star=True)
    c.fill(CX - 1, CX + 1, ROOF + 1, base + 1, M + 16, M + 18, "minecraft:spruce_log[axis=y]")


# ---- all of it ------------------------------------------------------------------------------------------------------------------

def dress(c: Canvas) -> None:
    island(c)
    plinth(c)
    walls(c)
    for floor in SKIRTS:
        skirt(c, floor)
    porch(c)
    for sx in (M, M + BX - 1):
        for sz in (M, M + BZ - 1):
            candy_tower(c, sx, sz, 8, ROOF + 10)
    TB.great_tree(FloorView(c, H.FLOORS))
    giant_tree(c)
    roof(c)
    chimney(c, M + 26, M + 9, ROOF + 24)
    chimney(c, M + 70, M + 9, ROOF + 24)
    boardwalk(c)
    grounds(c)
