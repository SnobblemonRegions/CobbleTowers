"""Tinselpeak's own rooms (P60), built into the re-skinned Hollow's Eve tower: the Toy Workshop (floor 5), the Starlit Summit (floor 10, open to the
sky, the great tree behind the champion), the Gingerbread Hall (floors 1 to 4) and the Frost Halls (floors 6 to 9, the same hall gone cold).

Everything here writes inside a floor's own arena box, or re-colours a floor's own blocks, so every anchor, gate, door and lane of the layout stays
where hollow_tower.py put it and its walk check still runs unchanged. Writes are in floor-local coordinates (Tower.mirror is set per floor), the
same as hollow_tower.py's.

Owner rules kept here: no cross or plus shapes (stars have five points, a present has one ribbon band, never two crossing), no post with a crossbeam
(lamps stand on posts or hang from beams and arches), no ice and no powder snow anywhere a player walks, nothing floating, symmetric about the
arena's door axis (z = 48), and on floor 10 nothing a player can climb above three blocks.
"""
from __future__ import annotations

import math

import hollow_tower as H

AIR = "minecraft:air"
SPRUCE = "minecraft:spruce_planks"
DARK_OAK = "minecraft:dark_oak_planks"
SPRUCE_LOG = "minecraft:stripped_spruce_wood"
BEAM = "minecraft:stripped_dark_oak_wood"
MUD = "minecraft:mud_bricks"
PACKED = "minecraft:packed_mud"
SNOW = "minecraft:snow_block"
CALCITE = "minecraft:calcite"
DIORITE = "minecraft:polished_diorite"
RED = "minecraft:red_wool"
RED_C = "minecraft:red_concrete"
WHITE = "minecraft:white_wool"
WHITE_C = "minecraft:white_concrete"
GREEN = "minecraft:green_wool"
GREEN_C = "minecraft:green_concrete"
LIME_C = "minecraft:lime_concrete"
BLUE_C = "minecraft:light_blue_concrete"
YELLOW = "minecraft:yellow_wool"
YELLOW_C = "minecraft:yellow_concrete"
BLACK_C = "minecraft:black_concrete"
FACE = "minecraft:white_terracotta"
GOLD = "minecraft:gold_block"
LEAVES = "minecraft:spruce_leaves[distance=7,persistent=true,waterlogged=false]"
TRUNK = "minecraft:spruce_log[axis=y]"
LAMP = "minecraft:ochre_froglight"
BULBS = ("minecraft:ochre_froglight", "minecraft:verdant_froglight", "minecraft:pearlescent_froglight", "minecraft:sea_lantern")
LANTERN = "minecraft:lantern[hanging=false,waterlogged=false]"
HANGING = "minecraft:lantern[hanging=true,waterlogged=false]"
CHAIN = "minecraft:chain[axis=y]"
POST = "minecraft:mud_brick_wall"
YELLOW_CARPET = "minecraft:yellow_carpet"
RED_CARPET = "minecraft:red_carpet"
WHITE_CARPET = "minecraft:white_carpet"

ORNAMENTS = ("minecraft:red_concrete", BULBS[0], "minecraft:light_blue_concrete", BULBS[2], GOLD, BULBS[1])
RUBBLE = {"minecraft:tuff", "minecraft:cobbled_deepslate", "minecraft:dark_oak_planks"}   # the corner outcrops, re-skinned
AXIS_Z = 48            # the door, the entry, the champion's spot and the dais all lie on it


def stairs(kind: str, facing: str, half: str = "bottom") -> str:
    return f"minecraft:{kind}_stairs[facing={facing},half={half},shape=straight,waterlogged=false]"


def slab(kind: str, where: str = "bottom") -> str:
    return f"minecraft:{kind}_slab[type={where},waterlogged=false]"


def candle(colour: str, n: int = 3) -> str:
    return f"minecraft:{colour}_candle[candles={n},lit=true,waterlogged=false]"


# Things a player walks through or over: a rail, a carpet, a candle. Added to the walk check so the rug, the train track and the carpets count as
# floor, the way they do in game.
def allow_walk_over() -> None:
    for name in (RED_CARPET, WHITE_CARPET, YELLOW_CARPET, "minecraft:light_blue_carpet", "minecraft:green_carpet"):
        H.PASSABLE.add(name)
    for shape in ("north_south", "east_west", "north_east", "north_west", "south_east", "south_west"):
        H.PASSABLE.add(f"minecraft:rail[shape={shape},waterlogged=false]")


def sphere_r(dx: float, dy: float, dz: float) -> float:
    return math.sqrt(dx * dx + dy * dy + dz * dz)


# ---- pieces --------------------------------------------------------------------------------------------------------------------

def toy_block(t, x0: int, y0: int, z0: int, colour: str, edge: str) -> None:
    """A child's building block, 3 x 3 x 3: its twelve edges in one colour, every face a 3 x 3 with a coloured middle."""
    for dx in range(3):
        for dy in range(3):
            for dz in range(3):
                on_edge = [dx in (0, 2), dy in (0, 2), dz in (0, 2)].count(True) >= 2
                t.set(x0 + dx, y0 + dy, z0 + dz, edge if on_edge else colour)


def small_present(t, x: int, y: int, z: int, paper: str, tall: bool = False) -> None:
    """A one-block present (two if tall) with a gold bow of carpet on top."""
    t.set(x, y, z, paper)
    if tall:
        t.set(x, y + 1, z, paper)
    t.set(x, y + (2 if tall else 1), z, YELLOW_CARPET)


def big_present(t, x0: int, x1: int, y0: int, height: int, z0: int, z1: int, paper: str, ribbon: str) -> None:
    """A wrapped present: one ribbon band running front to back over the lid (never two crossing), a bow of two loops on top."""
    zc = (z0 + z1) // 2
    t.fill(x0, x1, y0, y0 + height - 1, z0, z1, paper)
    t.fill(x0, x1, y0, y0 + height - 1, zc, zc, ribbon)
    top = y0 + height
    # the bow, seen from the front (x0 side): two loops either side of a knot
    t.set(x0 + 1, top, zc, ribbon)
    for side in (-1, 1):
        t.set(x0 + 1, top, zc + side, ribbon)
        t.set(x0 + 1, top + 1, zc + 2 * side, ribbon)
        t.set(x0 + 1, top, zc + 2 * side, ribbon)


def nutcracker(t, x: int, y0: int, z: int, facing_west: bool = True) -> None:
    """A toy soldier 3 wide and 7 high: black boots, white trousers, a red coat with a gold belt and white cuffs, a face, a tall black hat with
    a gold band. It looks down the arena (toward -x, the door)."""
    zs = (z - 1, z + 1)
    for zz in zs:                                     # two legs
        t.set(x, y0, zz, BLACK_C)
        t.set(x, y0 + 1, zz, WHITE_C)
    t.set(x, y0 + 1, z, WHITE_C)
    t.fill(x - 1, x + 1, y0 + 2, y0 + 3, z - 1, z + 1, RED_C)
    t.fill(x - 1, x - 1, y0 + 2, y0 + 2, z - 1, z + 1, YELLOW_C)     # the belt on the front
    t.set(x - 1, y0 + 3, z, GOLD)                                     # a button
    for zz in (z - 2, z + 2):                         # arms, white gloves at the bottom
        t.set(x, y0 + 3, zz, RED_C)
        t.set(x, y0 + 2, zz, WHITE_C)
    t.fill(x - 1, x + 1, y0 + 4, y0 + 4, z - 1, z + 1, FACE)
    t.set(x - 1, y0 + 4, z, "minecraft:pink_terracotta")              # a rosy nose
    t.fill(x - 1, x + 1, y0 + 5, y0 + 6, z - 1, z + 1, BLACK_C)
    t.fill(x - 1, x - 1, y0 + 5, y0 + 5, z - 1, z + 1, GOLD)          # the hat band


def cone_tree(t, x: int, y0: int, z: int, height: int, base_r: float, ornaments: bool, snow_tips: bool, clip=None,
              star: bool = False, palette: tuple[str, ...] | None = None, tinsel: str = GOLD) -> int:
    """A cartoon fir: a trunk, then tiers of leaves, each tier a fat skirt that steps in toward the top. Ornaments are a few lit and coloured
    blocks set into the tiers' rims, a garland spirals round it. Returns the y of the tip. `clip(x, y, z)` says where leaves may go."""
    t.fill(x, x, y0, y0 + 1, z, z, TRUNK)
    first = y0 + 2
    tiers = max(2, height // 4)
    tip = first + height - 2
    for y in range(first, tip + 1):
        u = (y - first) / max(1, tip - first)            # 0 at the bottom, 1 at the tip
        tier_u = ((y - first) % max(1, (tip - first + 1) // tiers)) / max(1, (tip - first + 1) // tiers)
        r = base_r * (1 - u) * (1.0 - 0.28 * tier_u) + 0.6
        ir = int(math.ceil(r))
        for dx in range(-ir, ir + 1):
            for dz in range(-ir, ir + 1):
                d = math.hypot(dx, dz)
                if d > r:
                    continue
                px, pz = x + dx, z + dz
                if clip and not clip(px, y, pz):
                    continue
                block = LEAVES
                rim = d > r - 1.0
                if ornaments and rim and (abs(dx) + abs(dz)) > 0:
                    a = (math.degrees(math.atan2(dz, dx)) + 360) % 360
                    spiral = (a - (y - first) * 34) % 360
                    if spiral < 20:
                        block = tinsel                                 # the garland, wound round from bottom to top
                    elif H.noise(px * 3 + y, pz * 5 - y, 11) < 70:
                        block = (palette or ORNAMENTS)[H.noise(px, pz, y) % 6]
                elif snow_tips and rim and tier_u > 0.75 and H.noise(px, pz, y) % 3 == 0:
                    block = SNOW
                t.set(px, y, pz, block)
        t.set(x, y, z, TRUNK if y < tip - 1 else LEAVES)
    if star:
        star_plane(t, x, tip + 1, z, 4 if height < 30 else 6 if height < 50 else 8)
    return tip


def star_points(r: float, inner: float = 0.42) -> list[tuple[float, float]]:
    pts = []
    for i in range(10):
        rr = r if i % 2 == 0 else r * inner
        a = math.radians(90 + 36 * i)
        pts.append((rr * math.cos(a), rr * math.sin(a)))
    return pts


def inside(poly: list[tuple[float, float]], px: float, py: float) -> bool:
    hit = False
    j = len(poly) - 1
    for i in range(len(poly)):
        xi, yi = poly[i]
        xj, yj = poly[j]
        if (yi > py) != (yj > py) and px < (xj - xi) * (py - yi) / (yj - yi) + xi:
            hit = not hit
        j = i
    return hit


def star_plane(t, x: int, y_base: int, z: int, r: int) -> None:
    """A five-pointed gold star standing upright in the x-y plane (it faces south, the tower's front), its lowest point touching y_base, with a lit
    heart. Two layers thick so it reads from the side too; a point is never paired with one opposite it, so no view of it makes a cross."""
    pts = star_points(r)
    cy = y_base + r * 0.81                       # the lowest points of a five-point star sit at 0.81 r below its middle
    for dx in range(-r - 1, r + 2):
        for dy in range(-r - 1, r + 2):
            if inside(pts, dx, dy):
                block = LAMP if math.hypot(dx, dy) < r * 0.3 else GOLD
                for dz in (0, 1):
                    t.set(x + dx, round(cy + dy), z + dz, block)


def swag(t, x0: int, x1: int, y: int, z: int, along_x: bool, spacing: int = 6, wall_x: int | None = None) -> None:
    """A garland along a wall: leaves hung from every `spacing` blocks, dipping a block between, with a lit bulb at every third leaf."""
    span = range(x0, x1 + 1)
    for i, a in enumerate(span):
        phase = (a - x0) % spacing
        dip = 1 if 1 < phase < spacing - 1 else 0
        block = BULBS[(a // 3) % len(BULBS)] if (a - x0) % 3 == 1 else LEAVES
        if along_x:
            t.set(a, y - dip, z, block)
        else:
            t.set(wall_x, y - dip, a, block)


def wreath(t, x: int, yc: int, zc: int, r: int = 2) -> None:
    """A round wreath on a wall that runs along z (in the plane x), lit berries in it, a red bow at its foot."""
    for dz in range(-r - 1, r + 2):
        for dy in range(-r - 1, r + 2):
            d = math.hypot(dz, dy)
            if r - 0.6 <= d <= r + 0.6:
                block = RED_C if H.noise(zc + dz, yc + dy, 5) % 5 == 0 else LEAVES
                t.set(x, yc + dy, zc + dz, block)
    t.set(x, yc - r - 1, zc, RED)
    t.set(x, yc - r - 1, zc - 1, RED)
    t.set(x, yc - r - 1, zc + 1, RED)


def rail_loop(t, x0: int, x1: int, y: int, z0: int, z1: int) -> None:
    """A toy train's track, a rounded loop of rails on the floor."""
    def rail(shape: str) -> str:
        return f"minecraft:rail[shape={shape},waterlogged=false]"
    for x in range(x0 + 1, x1):
        t.set(x, y, z0, rail("east_west"))
        t.set(x, y, z1, rail("east_west"))
    for z in range(z0 + 1, z1):
        t.set(x0, y, z, rail("north_south"))
        t.set(x1, y, z, rail("north_south"))
    t.set(x0, y, z0, rail("south_east"))
    t.set(x1, y, z0, rail("south_west"))
    t.set(x0, y, z1, rail("north_east"))
    t.set(x1, y, z1, rail("north_west"))


def peppermint_rug(t, cx: int, cz: int, y: int, r: float, arm: str = RED, base: str = WHITE, rim: str = GOLD) -> None:
    """A round rug in the floor: a peppermint swirl of three red arms on white, a gold rim."""
    ir = int(r) + 1
    for dx in range(-ir, ir + 1):
        for dz in range(-ir, ir + 1):
            d = math.hypot(dx, dz)
            if d > r + 0.5:
                continue
            if d > r - 0.6:
                block = rim
            elif d < 1.2:
                block = arm
            else:
                a = math.atan2(dz, dx) + d / 3.2
                block = arm if math.sin(3 * a) > 0.15 else base
            t.set(cx + dx, y, cz + dz, block)


def lamp_post(t, x: int, y0: int, z: int) -> None:
    """A wall-post of gingerbread brick two high with a lantern standing on it: a post and a lamp, nothing across."""
    t.fill(x, x, y0, y0 + 1, z, z, POST)
    t.set(x, y0 + 2, z, LANTERN)


def bauble(t, cx: int, y0: int, cz: int, shell: str, band: str = GOLD) -> None:
    """A giant tree ornament resting on the floor: a ball five blocks across (a three-block ball is a plus sign from the side), a gold band round
    its middle and a gold cap with a little loop on top."""
    r = 2.45
    for dx in range(-2, 3):
        for dy in range(0, 5):
            for dz in range(-2, 3):
                if sphere_r(dx, dy - 2, dz) <= r:
                    t.set(cx + dx, y0 + dy, cz + dz, band if dy == 2 and max(abs(dx), abs(dz)) == 2 else shell)
    t.set(cx, y0 + 5, cz, GOLD)


def panel_walls(t, f: int, top: int, wainscot: str, band: str, drip: str, plain: str = MUD) -> None:
    """The arena's four wall faces dressed like a gingerbread house: a two-high wainscot, an icing band over it, brick, then icing along the top
    with a drip every third block. Only plain wall is touched: windows, lamps, the door and the gate keep their blocks."""
    x0, x1 = H.ARENA_X
    z0, z1 = H.ARENA_Z

    def dress(x: int, y: int, z: int, along: int) -> None:
        if t.at(SX(t, x), y, z).split("[")[0] != plain:
            return
        if y <= f + 1:
            block = wainscot
        elif y == f + 2:
            block = band
        elif y == top or (y == top - 1 and along % 3 == 0):
            block = drip
        else:
            return
        t.set(x, y, z, block)

    for y in range(f, top + 1):
        for x in range(x0, x1 + 1):
            dress(x, y, z0 - 1, x)
            dress(x, y, z1 + 1, x)
        for z in range(z0, z1 + 1):
            dress(x0 - 1, y, z, z)
            dress(x1 + 1, y, z, z)


def SX(t, x: int) -> int:
    """The physical x of a floor-local x, for reading back what a write put there."""
    return H.SIZE_X - 1 - x if t.mirror else x


def hanging_ornament(t, x: int, y_ceiling: int, z: int, shell: str, drop: int) -> None:
    """A bauble on a chain from the ceiling: chain, a gold cap, the coloured ball."""
    for y in range(y_ceiling - drop + 2, y_ceiling):
        t.set(x, y, z, CHAIN)
    t.set(x, y_ceiling - drop + 1, z, GOLD)
    t.set(x, y_ceiling - drop, z, shell)


def icicles(t, f: int, top: int) -> None:
    """Glowing icicles (end rods pointing down) along the top of the arena's long walls, one or two long."""
    x0, x1 = H.ARENA_X
    z0, z1 = H.ARENA_Z
    rod = "minecraft:end_rod[facing=down]"
    for x in range(x0 + 1, x1, 2):
        for z in (z0, z1):
            if not t.free(x, top, z):
                continue
            t.set(x, top, z, rod)
            if H.noise(x, z, 21) % 3 == 0 and t.free(x, top - 1, z):
                t.set(x, top - 1, z, rod)


# ---- floors 1 to 4: the Gingerbread Hall --------------------------------------------------------------------------------------------

def set_free(t, x: int, y: int, z: int, block: str) -> None:
    """Sets a block only where the cell is still air, so a garland goes round the banners and lamps instead of through them."""
    if t.free(x, y, z):
        t.set(x, y, z, block)


def garland(t, a0: int, a1: int, y: int, fixed: int, along_x: bool, spacing: int = 6, bulbs: tuple[str, ...] = BULBS) -> None:
    """A lit garland under the eaves, dipping a block between its hooks, broken wherever something already hangs on the wall."""
    for a in range(a0, a1 + 1):
        phase = (a - a0) % spacing
        dip = 1 if 1 < phase < spacing - 1 else 0
        block = bulbs[(a // 3) % len(bulbs)] if (a - a0) % 3 == 1 else LEAVES
        x, z = (a, fixed) if along_x else (fixed, a)
        set_free(t, x, y - dip, z, block)


def wreath_disc(t, cx: int, cz: int, y: int, stripe: str, rim: str = DARK_OAK, holly: str = GREEN, berry: str = RED, dust: str | None = None,
                rug: tuple[str, str, str] = (RED, WHITE, GOLD)) -> None:
    """The battle disc as a wreath seen from above: a dark rim, a ring of candy stripes, holly green with red berries, and a peppermint middle."""
    for dx in range(-13, 14):
        for dz in range(-13, 14):
            r = math.hypot(dx, dz)
            if r > 12.5:
                continue
            if r > 11.3:
                block = rim
            elif r > 9.6:
                seg = int((math.degrees(math.atan2(dz, dx)) + 360) // 12)
                block = stripe if seg % 2 == 0 else WHITE
            elif r > 5.2:
                n = H.noise(cx + dx, cz + dz, 31)
                block = berry if n % 9 == 0 else dust if dust and n % 4 == 1 else holly
            else:
                continue
            t.set(cx + dx, y, cz + dz, block)
    peppermint_rug(t, cx, cz, y, 5.0, *rug)


def giant_candle(t, x: int, f: int, z: int, stripe: str, glass: str = "minecraft:yellow_stained_glass", flame: str = LAMP) -> None:
    """A candy-striped candle three blocks square where a brazier stood: diagonal stripes round it, a gold collar, and a flame that is a glowing
    square tapering to a point (never a plus)."""
    t.air(x - 1, x + 1, f, f + 6, z - 1, z + 1)
    ring = ((-1, -1), (0, -1), (1, -1), (1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0))      # round the outside, so the bands wind like a candy cane
    t.fill(x, x, f, f + 3, z, z, WHITE_C)
    for y in range(f, f + 4):
        for i, (dx, dz) in enumerate(ring):
            t.set(x + dx, y, z + dz, stripe if (i - (y - f)) % 4 < 2 else WHITE_C)
    t.fill(x - 1, x + 1, f + 4, f + 4, z - 1, z + 1, glass)
    t.set(x, f + 4, z, flame)
    t.set(x, f + 5, z, flame)
    t.set(x, f + 6, z, glass)


def gingerbread_hall(t, floor: int) -> None:
    """Floors 1 to 4, after the prep room's Hearth Lodge: a board floor with a wreath for the battle disc, a gingerbread wainscot with icing, a
    beamed ceiling with lanterns, lit garlands, the braziers turned to giant candy candles, little decorated firs with presents in the corners where
    the rubble was, and on the dais a tree between two nutcrackers. The banners, the window slits, the door and the gate keep their blocks."""
    f = H.feet(floor)
    t.mirror = H.mirrored(floor)
    top = f + H.CLEAR - 1
    ground = f - 1
    x0, x1 = H.ARENA_X
    z0, z1 = H.ARENA_Z
    stripe = RED_C if floor % 2 else GREEN_C
    # out with the Hollow's Eve furniture: the corner rubble, the braziers, the lanterns at the coffer crossings, the great present on the dais
    for (cx0, cx1, cz0, cz1) in ((20, 28, 37, 43), (68, 76, 37, 43), (20, 28, 66, 72), (68, 76, 66, 72)):
        for x in range(cx0, cx1 + 1):
            for z in range(cz0, cz1 + 1):
                for y in range(f, f + 3):
                    if t.at(SX(t, x), y, z).split("[")[0] in RUBBLE:
                        t.set(x, y, z, AIR)
    for x in (36, 60):
        for z in (41, 65):
            t.air(x, x, top - 2, top, z, z)
    t.air(73, 76, f + 2, f + 4, 47, 49)
    for z in (54, 60):                                    # the lamps on the floor at the side walls
        t.set(x0, f, z, AIR)
        t.set(x1, f, z, AIR)
    # the floor: spruce boards with a dark seam every sixth row, a dark border, and the wreath
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            t.set(x, ground, z, DARK_OAK if (z - z0) % 6 == 0 or x in (x0, x1) or z in (z0, z1) else SPRUCE)
    wreath_disc(t, 50, AXIS_Z, ground, stripe)
    # the dais keeps its two steps, in boards now
    t.fill(68, 76, f, f, 41, 68, SPRUCE)
    t.fill(67, 67, f, f, 41, 68, stairs("spruce", "east"))
    t.fill(72, 76, f + 1, f + 1, 45, 64, SPRUCE)
    t.fill(71, 71, f + 1, f + 1, 45, 64, stairs("spruce", "east"))
    # the ceiling: boards, dark beams across the hall with a lantern under each, lamps set in the boards between
    t.fill(x0, x1, f + H.CLEAR, f + H.CLEAR, z0, z1, SPRUCE)
    for x in range(24, 75, 8):
        t.fill(x, x, top, top, z0, z1, BEAM)
        t.set(x, top - 1, 42, HANGING)
        t.set(x, top - 1, 54, HANGING)
    for x in range(26, 75, 4):
        if (x - 24) % 8:
            for z in range(40, 71, 4):
                t.set(x, f + H.CLEAR, z, LAMP)
    panel_walls(t, f, top, DARK_OAK, SNOW, SNOW)
    # garlands under the eaves, round whatever already hangs on the walls
    garland(t, x0 + 1, x1 - 1, top - 1, z0, True)
    garland(t, x0 + 1, x1 - 1, top - 1, z1, True)
    garland(t, z0 + 1, z1 - 1, top - 1, x0, False)
    garland(t, z0 + 1, z1 - 1, top - 1, x1, False)
    # the four braziers become candles
    for bx, bz in ((38, 40), (62, 40), (38, 58), (62, 58)):
        giant_candle(t, bx, f, bz, stripe)
    # a little decorated fir in each corner with presents at its foot
    papers = (RED, GREEN, WHITE, "minecraft:light_blue_wool")
    for i, (tx, tz, side) in enumerate(((23, 40, 1), (23, 69, -1), (73, 39, 1), (73, 70, -1))):
        clip = lambda x, y, z: z0 <= z <= z1 and x0 <= x <= x1 and t.free(x, y, z)
        cone_tree(t, tx, f, tz, 6, 2.3, True, False, clip=clip)
        for j, (dx, dz) in enumerate(((3, 0), (2, 2 * side), (0, 3 * side), (-2, 2 * side))):
            px, pz = tx + dx, tz + dz
            if x0 <= px <= x1 and z0 <= pz <= z1 and t.free(px, f, pz):
                small_present(t, px, f, pz, papers[(i + j) % 4], j % 2 == 0)
    # the dais: a decorated fir in the middle of the upper step with presents round it, a nutcracker either side on the lower step
    cone_tree(t, 74, f + 2, AXIS_Z, 6, 2.6, True, False)
    for j, (dx, dz) in enumerate(((-2, -3), (-2, 3), (-3, -1), (-3, 1))):
        small_present(t, 74 + dx, f + 2, AXIS_Z + dz, papers[j], j < 2)
    for zc in (AXIS_Z - 4, AXIS_Z + 4):
        nutcracker(t, 69, f + 1, zc)
    t.mirror = False


# ---- floor 5: the Toy Workshop ---------------------------------------------------------------------------------------------------

def workshop(t) -> None:
    """Santa's workshop: a warm plank floor with a peppermint rug and a toy train going round it, workbenches of toys along the north wall, giant
    building blocks in the corners, garlands and bulbs on every wall, beams with lanterns under a lit ceiling, and on a stage at the far end a
    giant present between two nutcrackers and two little trees."""
    floor = 5
    f = H.feet(floor)
    t.mirror = H.mirrored(floor)
    top = f + H.CLEAR - 1
    x0, x1 = H.ARENA_X
    z0, z1 = H.ARENA_Z
    t.air(x0, x1, f, top, z0, z1)
    ground = f - 1
    # the floor: spruce boards with a dark oak board every sixth row, the rug and its track
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            t.set(x, ground, z, DARK_OAK if (z - z0) % 6 == 0 or x in (x0, x1) else SPRUCE)
    peppermint_rug(t, 44, AXIS_Z, ground, 8.5)
    rail_loop(t, 32, 56, f, 37 + 2, 72 - 13)
    # the ceiling: dark beams across the hall, lamps set in the boards between them, a lantern under each beam's middle
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            t.set(x, f + H.CLEAR, z, SPRUCE)
    for x in range(24, 75, 8):
        t.fill(x, x, top, top, z0, z1, BEAM)
        t.set(x, top - 1, 42, HANGING)
        t.set(x, top - 1, 54, HANGING)
    for x in range(26, 75, 4):
        if (x - 24) % 8 == 0:
            continue
        for z in range(40, 71, 4):
            t.set(x, f + H.CLEAR, z, LAMP)
    # baubles hung between the beams, over the edges of the floor (the middle stays clear for the battle)
    for i, x in enumerate(range(28, 73, 8)):
        for j, z in enumerate((40, 44, 52, 56, 64)):
            shell = (RED_C, GOLD, BLUE_C, GREEN_C, WHITE_C)[(i + j) % 5]
            hanging_ornament(t, x, f + H.CLEAR, z, shell, 2 + (i + j) % 2)
    panel_walls(t, f, top, DARK_OAK, SNOW, SNOW)
    # workbenches along the north wall, either side of the gate (x 45..51 stays open in front of it)
    for bx0, bx1 in ((29, 42), (54, 67)):
        t.fill(bx0, bx1, f, f, z0, z0, SPRUCE)
        t.fill(bx0, bx1, f, f, z0 + 1, z0 + 1, stairs("spruce", "north", "top"))
        props = (LANTERN, "minecraft:potted_spruce_sapling", candle("red"), "minecraft:cake[bites=0]", candle("green"),
                 "minecraft:potted_red_tulip", candle("white"))
        for i, x in enumerate(range(bx0, bx1 + 1)):
            t.set(x, f + 1, z0, props[i % len(props)])
        # a shelf of little presents above the bench
        t.fill(bx0, bx1, f + 3, f + 3, z0, z0, slab("spruce", "top"))
        for i, x in enumerate(range(bx0, bx1 + 1)):
            if i % 2 == 0:
                small_present(t, x, f + 4, z0, (RED, GREEN, WHITE, "minecraft:light_blue_wool")[(i // 2) % 4])
        swag(t, bx0, bx1, top, z0, True)
    # giant toy blocks in the two corners by the door and the two by the gallery
    for cx0, cz0 in ((20, 37), (20, 70)):
        toy_block(t, cx0, f, cz0 if cz0 == 37 else 70, RED_C, WHITE_C)
        toy_block(t, cx0 + 3, f, cz0 if cz0 == 37 else 70, "minecraft:light_blue_concrete", WHITE_C)
        toy_block(t, cx0 + 1, f + 3, cz0 if cz0 == 37 else 70, YELLOW_C, WHITE_C)
    # the south side under the gallery window: presents in piles at either end
    for px0 in (27, 59):
        for i, (dx, dz, paper, tall) in enumerate(((0, 0, RED, True), (1, 0, GREEN, False), (2, 0, WHITE, True), (3, 0, RED, False),
                                                    (1, -1, "minecraft:light_blue_wool", False), (2, -1, RED, False))):
            small_present(t, px0 + dx, f, 72 + dz, paper, tall)
    # garlands round the rest of the walls, and a wreath on the west wall either side of the door
    swag(t, 24, 72, top, z1, True)                                   # over the gallery window
    swag(t, 38, 46, top, z0, True)
    wall_x = x0
    swag(t, z0 + 4, 44, top, 0, False, wall_x=wall_x)
    swag(t, 52, z1 - 4, top, 0, False, wall_x=wall_x)
    # the stage at the far end, one step up
    sx0, sz0, sz1 = 66, 39, 57
    t.fill(sx0 + 1, x1, f, f, sz0, sz1, SPRUCE)
    t.fill(sx0, sx0, f, f, sz0, sz1, stairs("spruce", "east"))
    t.fill(sx0 + 1, x1, f, f, sz0, sz0, DARK_OAK)
    t.fill(sx0 + 1, x1, f, f, sz1, sz1, DARK_OAK)
    big_present(t, 71, 75, f + 1, 4, AXIS_Z - 3, AXIS_Z + 3, RED, GOLD)
    for zc in (AXIS_Z - 6, AXIS_Z + 6):
        nutcracker(t, 69, f + 1, zc)
    for zc in (sz0 + 2, sz1 - 2):
        cone_tree(t, 74, f + 1, zc, 6, 2.2, True, True)
    swag(t, sz0, sz1, top, 0, False, wall_x=x1)
    # light the stage
    for zc in (AXIS_Z - 3, AXIS_Z + 3):
        t.set(70, f + H.CLEAR, zc, LAMP)


# ---- floor 10: the Starlit Summit ------------------------------------------------------------------------------------------------

def summit(t) -> None:
    """The champion's floor, open to the night sky: a snow-white court with a gold five-pointed star under the champion, lamp posts round the edge,
    frosted pines and giant baubles in the corners, garlands on the walls, and on a round snowy planter at the far end the great tree, which climbs
    out of the roof and carries the star the whole island can see."""
    floor = H.FLOORS
    f = H.feet(floor)
    t.mirror = H.mirrored(floor)
    top = f + H.CLEAR - 1
    roof = f + H.CLEAR + 1
    x0, x1 = H.ARENA_X
    z0, z1 = H.ARENA_Z
    # the crown on the roof goes (the outside builds its own), and so does the slab over the arena: the court is open to the sky
    t.mirror = False
    t.air(0, H.SIZE_X - 1, roof + 1, H.SIZE_Y - 1, 0, H.SIZE_Z - 1)
    t.mirror = H.mirrored(floor)
    t.air(x0, x1, f, roof, z0, z1)
    ground = f - 1
    # the floor: snow block and calcite in a soft check, a diorite border, the star under the champion
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            border = x in (x0, x1) or z in (z0, z1)
            d = math.hypot(x - 46, z - AXIS_Z)
            if border:
                block = DIORITE
            elif 11.5 <= d <= 12.5:
                block = "minecraft:red_terracotta"                  # a red ring round the champion's star
            elif (x - x0) % 12 == 6 and (z - z0) % 12 == 5 and d > 13:
                block = LAMP                                        # a lamp set in the joints where they cross, every second crossing
            elif (x - x0) % 6 == 0 or (z - z0) % 6 == 5:
                block = CALCITE                                     # soft flagstone joints in the snow
            else:
                block = SNOW
            t.set(x, ground, z, block)
    pts = star_points(8.5)
    for dx in range(-10, 11):
        for dz in range(-10, 11):
            # the star lies flat, its top point toward the tree (+x): rotate so the 2-D star's "up" is +x
            if inside(pts, dz, dx):
                t.set(46 + dx, ground, AXIS_Z + dz, LAMP if math.hypot(dx, dz) < 2.2 else GOLD)
    # the walls' tops: a snowy cap on the parapet round the open court (the walls end at the old slab, y roof)
    for x in range(x0 - 2, x1 + 3):
        for z in (z0 - 2, z0 - 1, z1 + 1, z1 + 2):
            t.set(x, roof, z, MUD)
            t.set(x, roof + 1, z, SNOW)
    for z in range(z0 - 2, z1 + 3):
        for x in (x0 - 2, x0 - 1, x1 + 1, x1 + 2):
            t.set(x, roof, z, MUD)
            t.set(x, roof + 1, z, SNOW)
    for x in range(x0, x1 + 1, 8):
        for z in (z0 - 1, z1 + 1):
            t.set(x, roof + 2, z, LANTERN)
    for z in range(z0 + 3, z1, 8):
        for x in (x0 - 1, x1 + 1):
            t.set(x, roof + 2, z, LANTERN)
    # lamp posts round the court, a ring the champion stands inside
    for x in (28, 36, 56, 64):
        for z in (40, 69):
            lamp_post(t, x, f, z)
    # frosted pines in the corners by the door, giant baubles by the gallery
    cone_tree(t, 23, f, 40, 7, 2.6, False, True)
    cone_tree(t, 23, f, 69, 7, 2.6, False, True)
    for (bx, bz, shell) in ((30, 40, BLUE_C), (30, 69, RED_C), (60, 40, RED_C), (60, 69, BLUE_C)):
        bauble(t, bx, f, bz, shell)
    panel_walls(t, f, top, SPRUCE, SNOW, SNOW)
    # garlands on the walls under their snowy tops
    swag(t, 24, 72, top, z1, True)
    swag(t, 24, 44, top, z0, True)
    swag(t, 52, 72, top, z0, True)
    swag(t, z0 + 4, 44, top, 0, False, wall_x=x0)
    swag(t, 52, z1 - 4, top, 0, False, wall_x=x0)
    # the planter: a round bed two steps up, ringed in spruce with a red band, snow inside, presents round its foot
    pcx, pr = TREE_X, TREE_R
    for dx in range(-7, 8):
        for dz in range(-7, 8):
            d = math.hypot(dx, dz)
            x, z = pcx + dx, AXIS_Z + dz
            if not (x0 <= x <= x1 and z0 <= z <= z1):
                continue
            if d <= pr:
                t.set(x, f, z, SPRUCE if d > pr - 1 else SNOW)
                t.set(x, f + 1, z, RED_C if d > pr - 1 else SNOW)
            elif d <= pr + 1:
                t.set(x, f, z, slab("spruce"))
    for i, (dx, dz) in enumerate(((-6, -3), (-6, 3), (-5, -5), (-5, 5), (-7, 0))):
        small_present(t, pcx + dx, f, AXIS_Z + dz, (RED, GREEN, WHITE, "minecraft:light_blue_wool", RED)[i], i % 2 == 0)

    great_tree(t)


TREE_X, TREE_R = 71, 5.5          # the planter's middle (floor-local x on floor 10, on the door axis) and radius


def great_tree(w) -> None:
    """The court tree on the Summit's planter, behind the champion, written through `w` (the tower, or the outside canvas through a floor-10 view
    of it, as its top rises past the building's box). Inside the court its lowest tiers keep inside the planter; above the walls it spreads. The
    giant tree of the outside stands on the north hall's roof, on the front axis (tinsel_exterior.giant_tree), and looms over the court."""
    f = H.feet(H.FLOORS)
    top = f + H.CLEAR - 1
    x0, x1 = H.ARENA_X
    z0, z1 = H.ARENA_Z

    def clip(x: int, y: int, z: int) -> bool:
        if y <= top:
            return x0 <= x <= x1 and z0 <= z <= z1 and math.hypot(x - TREE_X, z - AXIS_Z) <= TREE_R + 0.5
        return True
    cone_tree(w, TREE_X, f + 2, AXIS_Z, 15, 6.0, True, True, clip=clip, star=True)


# ---- floors 6 to 9: the Frost Halls --------------------------------------------------------------------------------------------

FROST = {
    "minecraft:mud_bricks": "minecraft:quartz_bricks",
    "minecraft:mud_brick_stairs": "minecraft:smooth_quartz_stairs",
    "minecraft:mud_brick_slab": "minecraft:smooth_quartz_slab",
    "minecraft:mud_brick_wall": "minecraft:diorite_wall",
    "minecraft:packed_mud": "minecraft:polished_diorite",
    "minecraft:dark_oak_planks": "minecraft:diorite",
    "minecraft:calcite": "minecraft:packed_ice",                     # trims and capitals; the walk check refuses any ice under a foot
    "minecraft:stripped_dark_oak_wood": "minecraft:stripped_birch_wood",
    "minecraft:red_terracotta": "minecraft:light_blue_terracotta",
    "minecraft:red_concrete": "minecraft:light_blue_concrete",
    "minecraft:green_terracotta": "minecraft:cyan_terracotta",
    "minecraft:red_wool": "minecraft:light_blue_wool",
    "minecraft:red_carpet": "minecraft:light_blue_carpet",
    "minecraft:yellow_wool": "minecraft:white_wool",
    "minecraft:ochre_froglight": "minecraft:sea_lantern",
    "minecraft:spruce_planks": "minecraft:birch_planks",
    "minecraft:spruce_slab": "minecraft:birch_slab",
    "minecraft:red_stained_glass": "minecraft:white_stained_glass",
    "minecraft:yellow_stained_glass": "minecraft:light_blue_stained_glass",
}
ICE = ("ice", "packed_ice", "blue_ice", "frosted_ice")


def frost_name(name: str) -> str:
    base = name.split("[")[0]
    target = FROST.get(base)
    if target is None:
        return name
    props = name[len(base):]
    keeps = any(target.endswith(s) for s in ("_stairs", "_slab", "_wall"))
    return target + (props if keeps else "")


def frost(t) -> None:
    """Floors 6 to 9 in the cold: quartz brick and diorite instead of gingerbread, packed-ice trims, birch, light blue cloth and glass, sea-lantern
    light. The outermost layer of the walls is left alone, so the outside stays one gingerbread lodge."""
    import numpy as np
    y0, y1 = H.feet(6) - 1, H.feet(9) + H.CLEAR
    sub = t.grid[1:H.SIZE_X - 1, y0:y1 + 1, 1:H.SIZE_Z - 1]
    remap = np.array([t.block_id(frost_name(n)) for n in list(t.palette)], dtype=t.grid.dtype)
    t.grid[1:H.SIZE_X - 1, y0:y1 + 1, 1:H.SIZE_Z - 1] = remap[sub]
    # the ground of each floor: a snowfield of snow block, white concrete and calcite where the paving was three greys
    ground_map = {"minecraft:polished_diorite": SNOW, "minecraft:diorite": WHITE_C, "minecraft:quartz_bricks": CALCITE}
    gmap = np.array([t.block_id(ground_map.get(n, n)) for n in list(t.palette)], dtype=t.grid.dtype)
    for floor in range(6, 10):
        g = H.feet(floor) - 1
        t.grid[2:H.SIZE_X - 2, g, 2:H.SIZE_Z - 2] = gmap[t.grid[2:H.SIZE_X - 2, g, 2:H.SIZE_Z - 2]]
        t.mirror = H.mirrored(floor)
        icicles(t, H.feet(floor), H.feet(floor) + H.CLEAR - 1)
    t.mirror = False


SEA = "minecraft:sea_lantern"
PEARL = "minecraft:pearlescent_froglight"
BLUE_DEEP = "minecraft:blue_concrete"
FROST_TRIM = "minecraft:cyan_terracotta"
FROST_BULBS = (SEA, PEARL, SEA, "minecraft:verdant_froglight")
FROST_ORNAMENTS = (BLUE_C, SEA, BLUE_DEEP, PEARL, GOLD, WHITE_C)
FROST_RUBBLE = {"minecraft:tuff", "minecraft:cobbled_deepslate", "minecraft:diorite"}      # the corner outcrops after the cold re-skin


def snowman(t, x: int, y0: int, z: int, scarf: str) -> None:
    """A snowman 5 wide and 7 high where a nutcracker stands on floors 1 to 4: a big rounded body with coal buttons, a scarf with a tail, a head
    two high (the carrot on the lower row, coal eyes above it, so snow shows round both) and a black top hat with a band. No arms (a body with arms
    out is a cross). It looks down the arena (-x)."""
    for y in (y0, y0 + 1):
        for dx in (-1, 0, 1):
            for dz in range(-2, 3):
                if abs(dz) == 2 and dx != 0:
                    continue                                          # the corners off, so the body reads round
                t.set(x + dx, y, z + dz, SNOW)
    t.set(x - 1, y0, z, BLACK_C)                                      # coal buttons
    t.set(x - 1, y0 + 1, z, BLACK_C)
    t.fill(x - 1, x + 1, y0 + 2, y0 + 2, z - 1, z + 1, scarf)
    t.set(x - 1, y0 + 1, z + 1, scarf)                                # the scarf's tail
    t.fill(x - 1, x + 1, y0 + 3, y0 + 4, z - 1, z + 1, SNOW)
    t.set(x - 2, y0 + 3, z, "minecraft:orange_terracotta")            # the carrot
    t.set(x - 1, y0 + 4, z - 1, BLACK_C)                              # coal eyes
    t.set(x - 1, y0 + 4, z + 1, BLACK_C)
    t.fill(x - 1, x + 1, y0 + 5, y0 + 6, z - 1, z + 1, BLACK_C)
    t.fill(x - 1, x - 1, y0 + 5, y0 + 5, z - 1, z + 1, scarf)         # the hat band


def chandelier(t, x: int, ring: int, top: int, z: int) -> None:
    """An icicle chandelier hung from a beam: a chain, a frosted-glass crown with a lamp, and a full square of icicles round a lamp under it."""
    for y in range(ring + 2, top):
        t.set(x, y, z, CHAIN)
    t.fill(x - 1, x + 1, ring + 1, ring + 1, z - 1, z + 1, "minecraft:white_stained_glass")
    t.set(x, ring + 1, z, SEA)
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            t.set(x + dx, ring, z + dz, SEA if dx == dz == 0 else "minecraft:end_rod[facing=down]")


def frost_hall(t, floor: int) -> None:
    """Floors 6 to 9, the Gingerbread Hall gone cold: the snowfield floor with a frosted wreath for the battle disc and a trim round it, a sky-blue
    wainscot with a snow band, an ice ceiling on pale birch beams with icicle chandeliers and lanterns, cool-lit garlands, frost candles
    with blue flames, snowy firs in the corners, and on the dais a snowy tree between two snowmen. Runs after the cold re-skin."""
    f = H.feet(floor)
    t.mirror = H.mirrored(floor)
    top = f + H.CLEAR - 1
    ceiling = f + H.CLEAR
    ground = f - 1
    x0, x1 = H.ARENA_X
    z0, z1 = H.ARENA_Z
    stripe = BLUE_C if floor % 2 else BLUE_DEEP
    # out with the Hollow's Eve furniture, as on floors 1 to 4
    for (cx0, cx1, cz0, cz1) in ((20, 28, 37, 43), (68, 76, 37, 43), (20, 28, 66, 72), (68, 76, 66, 72)):
        for x in range(cx0, cx1 + 1):
            for z in range(cz0, cz1 + 1):
                for y in range(f, f + 3):
                    if t.at(SX(t, x), y, z).split("[")[0] in FROST_RUBBLE:
                        t.set(x, y, z, AIR)
    for x in (36, 60):
        for z in (41, 65):
            t.air(x, x, top - 2, top, z, z)
    t.air(73, 76, f + 2, f + 4, 47, 49)
    for z in (54, 60):
        t.set(x0, f, z, AIR)
        t.set(x1, f, z, AIR)
    # the floor: the snowfield stays, with a trim round the edge, lights set flush in it, and the wreath
    for x in range(x0, x1 + 1):
        for z in (z0, z1):
            t.set(x, ground, z, FROST_TRIM)
    for z in range(z0, z1 + 1):
        for x in (x0, x1):
            t.set(x, ground, z, FROST_TRIM)
    for x in range(30, 70, 12):
        for z in (47, 59):
            if math.hypot(x - 50, z - 48) > 13.5:
                t.set(x, ground, z, SEA)
    wreath_disc(t, 50, AXIS_Z, ground, stripe, rim=FROST_TRIM, berry="minecraft:light_blue_wool", dust=SNOW,
                rug=("minecraft:light_blue_wool", WHITE, FROST_TRIM))
    # the dais, two snowy steps
    t.fill(68, 76, f, f, 41, 68, SNOW)
    t.fill(67, 67, f, f, 41, 68, stairs("smooth_quartz", "east"))
    t.fill(72, 76, f + 1, f + 1, 45, 64, SNOW)
    t.fill(71, 71, f + 1, f + 1, 45, 64, stairs("smooth_quartz", "east"))
    # the ceiling: ice on pale beams, lamps set in the ice between them; icicle chandeliers and blue lanterns hang from the beams
    t.fill(x0, x1, ceiling, ceiling, z0, z1, "minecraft:packed_ice")
    for x in range(26, 75, 8):
        t.fill(x, x, top, top, z0, z1, "minecraft:stripped_birch_wood[axis=z]")
        if x in (42, 58):
            chandelier(t, x, f + 4, top, 42)
            chandelier(t, x, f + 4, top, 54)
        elif x == 50:
            chandelier(t, x, f + 5, top, AXIS_Z)
        else:
            t.set(x, top - 1, 42, HANGING)
            t.set(x, top - 1, 54, HANGING)
    for x in range(30, 75, 8):
        for z in range(40, 71, 4):
            t.set(x, ceiling, z, SEA)
    panel_walls(t, f, top, BLUE_C, SNOW, "minecraft:packed_ice", plain="minecraft:quartz_bricks")
    garland(t, x0 + 1, x1 - 1, top - 1, z0, True, bulbs=FROST_BULBS)
    garland(t, x0 + 1, x1 - 1, top - 1, z1, True, bulbs=FROST_BULBS)
    garland(t, z0 + 1, z1 - 1, top - 1, x0, False, bulbs=FROST_BULBS)
    garland(t, z0 + 1, z1 - 1, top - 1, x1, False, bulbs=FROST_BULBS)
    # the braziers become frost candles with blue flames
    for bx, bz in ((38, 40), (62, 40), (38, 58), (62, 58)):
        giant_candle(t, bx, f, bz, stripe, glass="minecraft:light_blue_stained_glass", flame=SEA)
    # snowy firs in the corners, presents in cold papers at their feet
    papers = ("minecraft:light_blue_wool", WHITE, "minecraft:cyan_wool", "minecraft:blue_wool")
    for i, (tx, tz, side) in enumerate(((23, 40, 1), (23, 69, -1), (73, 39, 1), (73, 70, -1))):
        clip = lambda x, y, z: z0 <= z <= z1 and x0 <= x <= x1 and t.free(x, y, z)
        cone_tree(t, tx, f, tz, 6, 2.3, True, True, clip=clip, palette=FROST_ORNAMENTS)
        for j, (dx, dz) in enumerate(((3, 0), (2, 2 * side), (0, 3 * side), (-2, 2 * side))):
            px, pz = tx + dx, tz + dz
            if x0 <= px <= x1 and z0 <= pz <= z1 and t.free(px, f, pz):
                small_present(t, px, f, pz, papers[(i + j) % 4], j % 2 == 0)
    # the dais: a snowy tree with presents, a snowman either side
    cone_tree(t, 74, f + 2, AXIS_Z, 6, 2.6, True, True, palette=FROST_ORNAMENTS)
    for j, (dx, dz) in enumerate(((-2, -3), (-2, 3), (-3, -1), (-3, 1))):
        small_present(t, 74 + dx, f + 2, AXIS_Z + dz, papers[j], j < 2)
    for zc in (AXIS_Z - 4, AXIS_Z + 4):
        snowman(t, 69, f + 1, zc, stripe)
    t.mirror = False


def ice_underfoot(t) -> list[str]:
    """No ice under a cell a player can stand on, on any floor, with every gate and door open."""
    problems = []
    for floor in range(1, H.FLOORS + 1):
        lay = H.layout(floor)
        opened = [lay["gate_a"]] + [d["open"] for d in lay["doors"]]
        cells = H.reach(t, H.cell_of(lay, "entry"), opened)
        bad = [c for c in cells if t.at(c[0], c[1] - 1, c[2]).split("[")[0].removeprefix("minecraft:") in ICE]
        if bad:
            problems.append(f"floor {floor}: {len(bad)} walkable cell(s) on ice, first {bad[0]}")
    return problems


def build_all(t) -> None:
    allow_walk_over()
    for floor in range(1, 5):
        gingerbread_hall(t, floor)
    frost(t)
    for floor in range(6, 10):
        frost_hall(t, floor)
    workshop(t)
    summit(t)
    t.mirror = False
