"""The Observatory of Season 1 as blocks: turns the approved design (season1/mock-world/src/obs.py) into the structure the mod places by hand.

    python tools/fallen_star/observatory.py --design DIR [--check]

DIR is a copy of mock-world/src with its cache made (hubload.py). The design draws into the real hub; this keeps every cell it touched, mends what
would not survive in the game (things that hang on nothing, containers a player could fill, magma that burns), checks that a player can walk
everywhere, and writes data/cobbletowers/structure/fallen_star_observatory.nbt: a normal structure whose air is stored too, because the ground has
to be cleared. Its origin is the hub's origin plus `at` in hub/fallen_star.json. All lamps are dark in it; the mod lights them.
"""
import argparse
import collections
import gzip
import json
import math
import os
import struct
import sys
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "src/main/resources/data/cobbletowers"
NBT = DATA / "structure/fallen_star_observatory.nbt"
SPOTS = DATA / "cobbletowers/hub/fallen_star.json"

ap = argparse.ArgumentParser()
ap.add_argument("--design", required=True)
ap.add_argument("--check", action="store_true", help="write nothing, only check")
args = ap.parse_args()
os.chdir(args.design)
sys.path.insert(0, args.design)
from obs import CX, CZ, F_, S_, GX, GZ, LAMPS, P, Y, B, build, hub, pol  # noqa: E402
from core.world import World  # noqa: E402

# ---- record every cell the design writes, also where it writes what is there already ------------------------------------------------------
touched = None
_set, _shape = World.set, World.shape_


def rec_set(w, x, y, z, m, only=None):
    done = _set(w, x, y, z, m, only)
    if done:
        touched[int(round(x)) - w.x0, int(round(y)) - w.y0, int(round(z)) - w.z0] = True
    return done


def rec_shape(w, b, sdf, m, only=None):
    if not callable(only):
        g = w.grid([(math.floor(p), math.ceil(q)) for p, q in b])
        if g is not None:
            s, x, y, z = g
            q = np.broadcast_to(sdf(x, y, z) <= 0, tuple(k.stop - k.start for k in s)).copy()
            v = w.a[s]
            if only == "air":
                q &= v == 0
            elif only == "solid":
                q &= v != 0
            touched[s] |= q
    return _shape(w, b, sdf, m, only)


World.set, World.shape_ = rec_set, rec_shape


def design():
    global touched
    w = hub()
    touched = np.zeros(w.shape, bool)
    before = w.a.copy()
    info = build(w, lit=0)
    return w, before, info


def nm(w, x, y, z):
    return w.name(x, y, z)


def full(name):
    """Solid enough to hang something under or stand a plant on."""
    return name != "air" and not B.passes(name) and not name.endswith(("_slab", "_stairs", "_wall", "_fence", "candle", "leaves", "chain", "lantern", "_rod"))


HANG = ("chain", "lantern", "soul_lantern", "spore_blossom", "cave_vines", "cave_vines_plant", "hanging_roots", "pointed_dripstone")
SOIL = {"grass_block", "dirt", "coarse_dirt", "podzol", "rooted_dirt", "moss_block", "farmland", "mud", "muddy_mangrove_roots"}
PLANT = {"short_grass", "fern", "oxeye_daisy", "cornflower", "azure_bluet", "allium", "blue_orchid", "poppy", "dandelion", "red_tulip",
         "lily_of_the_valley", "pink_petals", "azalea", "flowering_azalea", "tall_grass", "large_fern"}


def rework(w, info):
    """Parts of the picture that do not work when you walk in them: the ceiling lanterns, the winding stair and the ball on the dome."""
    for a in (50, 86, 117, 152, -50, -86, -117, -152):                 # the chains began a block under the ceiling: a beam to hang them on
        x, _, z = pol(a, 11.4)
        w.set(x, Y + 10, z, "dark_oak_log[axis=y]")
    # the stair: two turns of half steps round the pillar, a landing at each door
    tx, tz = info["turret"]
    to = math.atan2(CZ - tz, CX - tx)
    for x in range(int(tx) - 6, int(tx) + 8):
        for z in range(int(tz) - 6, int(tz) + 8):
            r = math.hypot(x - tx, z - tz)
            if not 1.0 < r < 4.0:
                continue
            for y in range(Y, Y + 17):
                w.set(x, y, z, "air")
            turn = math.degrees(math.atan2(z - tz, x - tx) - to) % 360
            for lap in (0, 360):
                k = (turn + lap - 25) / (670 / 25)
                if not 0 <= k < 25:
                    continue
                h = int(k) * .5
                w.set(x, Y + int(h), z, "spruce_slab[type=%s]" % ("top" if h % 1 else "bottom"))
            if turn < 25 or turn >= 335:
                w.set(x, Y + 12, z, "spruce_planks")
    for lap, a in ((0, 90), (0, 200), (0, 300), (1, 90), (1, 200), (1, 300)):  # light on the steps, unseen
        q = to + math.radians(a); y = Y + 3 + int(((a + 360 * lap) - 25) / (670 / 25) * .5)
        w.set(tx + math.cos(q) * 2.6, y, tz + math.sin(q) * 2.6, "light[level=12]", only="air")
    for x in range(CX - 15, CX + 16):                                    # the gap behind the shelves: a hole to fall into
        for z in range(CZ - 15, CZ + 16):
            f, s = (x - CX) * F_[0] + (z - CZ) * F_[1], (x - CX) * S_[0] + (z - CZ) * S_[1]
            a, r = math.degrees(math.atan2(s, f)) % 360, math.hypot(x - CX, z - CZ)
            if 156 <= a <= 207 and r > 13.0 and w.name(x, Y, z) == "air":
                for h in range(3):
                    w.set(x, Y + h, z, "bookshelf" if h else "spruce_planks", only="air")
    # the ball on the dome hung over the telescope's slot: it goes on the closed side
    back = np.array([P(0, 1)[0] - CX, P(0, 1)[2] - CZ]) * 4
    bx, bz = CX + back[0], CZ + back[1]
    top = max(y for y in range(Y + 16, Y + 30) if w.name(round(bx), y, round(bz)) not in ("air", "light"))
    for y in range(Y + 26, Y + 31):
        for x in range(CX - 2, CX + 3):
            for z in range(CZ - 2, CZ + 3):
                if w.name(x, y, z) in ("gold_block", "lightning_rod") and y > top:
                    w.set(x, y, z, "air")
    w.ball((round(bx), top + 1, round(bz)), 1.2, "gold_block"); w.set(round(bx), top + 3, round(bz), "lightning_rod[facing=up]")


def mend(w, before):
    """What the picture allowed and the game does not. Returns a count of each mend."""
    n = collections.Counter()
    new = lambda x, y, z: touched[x, y, z] and w.a[x, y, z] != before[x, y, z]
    for x, y, z in np.argwhere(touched):
        name = nm(w, x, y, z)
        if name == "barrel":                                         # containers: a player could fill them, and an undo would lose the items
            w.set(x, y, z, "spruce_planks"); n["barrel to planks"] += 1
        elif name == "chiseled_bookshelf":
            w.set(x, y, z, "bookshelf"); n["chiseled bookshelf"] += 1
        elif name == "magma_block":
            w.set(x, y, z, "shroomlight"); n["magma to shroomlight"] += 1
        elif name in ("coal_block",):
            w.set(x, y, z, "coal_block")
    for i, lamp in enumerate(LAMPS):                                   # the live lamp's core stands here, drawn by the mod: a cell of air
        x, _, z = pol(lamp[4], 10.2); x, z = round(x), round(z)
        for h in (2, 3):
            w.set(x, Y + h, z, "air")
    # hanging things and plants, from the top down so a chain that goes takes its lantern with it
    box = np.argwhere(touched); lo, hi = box.min(0) - 2, box.max(0) + 2
    for y in range(hi[1], lo[1] - 1, -1):
        for x in range(lo[0], hi[0] + 1):
            for z in range(lo[2], hi[2] + 1):
                state = w.get(x, y, z); name = state.split("[")[0]
                up, down = nm(w, x, y + 1, z), nm(w, x, y - 1, z)
                bad = False
                if name == "air" or not (new(x, y, z) or new(x, y + 1, z)):          # the old garden's own oddities are not ours to change
                    continue
                if name == "chain" or (name in ("lantern", "soul_lantern") and "hanging=true" in state):
                    bad = up not in ("chain",) and not (full(up) or up.endswith(("_slab", "_wall", "_fence", "leaves")))
                elif name in ("spore_blossom", "hanging_roots"):
                    bad = not full(up)
                elif name in ("cave_vines", "cave_vines_plant"):
                    bad = up not in ("cave_vines_plant",) and not full(up) and not up.endswith("leaves")
                if bad:
                    w.set(x, y, z, "air"); n["hung on nothing: " + name] += 1
    for x, y, z in np.argwhere(touched.any(1))[:, [0, 0, 1]]:
        for y in range(lo[1], hi[1] + 1):
            name, down = nm(w, x, y, z), nm(w, x, y - 1, z)
            if not (new(x, y, z) or new(x, y - 1, z)):
                continue
            if name in PLANT and down not in SOIL or name in ("brown_mushroom", "red_mushroom", "moss_carpet") and not full(down) and down != "moss_block" \
                    or name in ("lantern", "candle") and "hanging=true" not in w.get(x, y, z) and down == "air":
                w.set(x, y, z, "air"); n["stood on nothing: " + name] += 1
    return n


def leftovers(w, a=None):
    """Pieces of the old garden that the clearing cut loose: anything within 3 blocks of a touched cell that hangs in the air, joined to nothing."""
    from collections import deque
    ids = w.a if a is None else a
    solid = ids != 0
    lights = np.array([s.split("[")[0] in ("light", "barrier") for s in w.names])[ids]
    solid &= ~lights
    box = np.argwhere(touched); lo, hi = np.maximum(box.min(0) - 14, 0), np.minimum(box.max(0) + 14, np.array(w.shape) - 1)
    s = tuple(slice(a, b + 1) for a, b in zip(lo, hi)); sub = solid[s]
    seen = np.zeros_like(sub); q = deque()
    edge = np.zeros_like(sub); edge[0], edge[-1], edge[:, :1], edge[:, :, 0], edge[:, :, -1] = 1, 1, 1, 1, 1
    for c in np.argwhere(sub & edge):
        seen[tuple(c)] = True; q.append(tuple(c))
    near = [(a, b, c) for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1) if (a, b, c) != (0, 0, 0)]
    while q:
        x, y, z = q.popleft()
        for a, b, c in near:
            p = (x + a, y + b, z + c)
            if all(0 <= p[i] < sub.shape[i] for i in range(3)) and sub[p] and not seen[p]:
                seen[p] = True; q.append(p)
    return [tuple(int(v) for v in c + lo) for c in np.argwhere(sub & ~seen)]


# ---- walking ---------------------------------------------------------------------------------------------------------------------------------
class Walk:
    """Steps between the middles of cells. A height is where the feet are; stairs count as whole blocks, so this is stricter than the game."""

    def __init__(k, w):
        k.w = w

    def boxes(k, x, y, z):
        top, blocks = B.top(k.w.get(x, y, z))
        if not blocks:
            return None
        state = k.w.get(x, y, z)
        low = .5 if state.split("[")[0].endswith("_slab") and "type=top" in state else 0.
        return y + low, y + top

    def free(k, x, z, feet, tall=1.8):
        for y in range(math.floor(feet) - 1, math.ceil(feet + tall) + 1):
            b = k.boxes(x, y, z)
            if b and b[1] > feet + 1e-6 and b[0] < feet + tall - 1e-6:
                return False
        return True

    def stands(k, x, z):
        out = []
        for y in range(Y - 5, Y + 34):
            b = k.boxes(x, y, z)
            if b and k.free(x, z, b[1]):
                out.append(b[1])
        return out

    def walk(k, start, up=.6, down=.6, limit=24):
        """Every (x, z, feet) reached from start inside `limit` blocks of the building."""
        cache = {}
        def st(x, z):
            if (x, z) not in cache:
                cache[x, z] = k.stands(x, z)
            return cache[x, z]
        seen, todo = {start}, [start]
        while todo:
            x, z, f = todo.pop()
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                a, b = x + dx, z + dz
                if math.hypot(a - CX, b - CZ) > limit + 14 or (a, b) == (x, z):
                    continue
                for g in st(a, b):
                    if g - f <= up + 1e-6 and f - g <= down + 1e-6 and (a, b, g) not in seen \
                            and k.free(a, b, max(f, g)) and k.free(x, z, max(f, g)):
                        seen.add((a, b, g)); todo.append((a, b, g))
        return seen


def near(seen, x, y, z, r=1.6, dy=.6):
    return any(math.hypot(a - x, b - z) <= r and abs(f - y) <= dy for a, b, f in seen)


def rp(f, s, y=0):
    x, yy, z = P(f, s, y)
    return round(x), yy, round(z)


def check(w, info):
    k = Walk(w); start = rp(30, 0)
    feet = [f for f in k.stands(start[0], start[2]) if abs(f - Y) < 1.1]
    assert feet, "no floor on the path"
    seen = k.walk((start[0], start[2], feet[0]))
    bx, bz = info["bench"]
    want = {"door": (*rp(15, 0),), "inside": rp(12, 0), "tamsin": rp(7.6, -4.2), "atlas": rp(7, -1.2), "desk": rp(-7.2, 0),
            "telescope": (*rp(0, 3.4),), "stair foot": rp(3, 15), "roof door": rp(3, 13.6, 13), "bench": (bx + 1, Y + 13, bz + 1), "garden": (GX, Y, GZ + 6)}
    for i, lamp in enumerate(LAMPS):
        x, _, z = pol(lamp[4], 8.2); want[f"lamp {i + 1}"] = (round(x), Y, round(z))
    for a in range(0, 360, 30):
        x, _, z = pol(a, 13.2); want[f"roof {a}"] = (round(x), Y + 13, round(z))
    bad = [n for n, p in want.items() if not near(seen, p[0], p[1], p[2])]
    # nobody gets stuck: from anywhere a player can jump or fall to near the building there is a way back (jumps of one block)
    fall = k.walk((start[0], start[2], feet[0]), up=1.25, down=30, limit=20)
    back = set()
    todo = [(start[0], start[2], feet[0])]
    by = collections.defaultdict(list)
    for a, b, f in fall:
        by[a, b].append(f)
    back = set(todo)
    while todo:
        x, z, f = todo.pop()
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for g in by.get((x + dx, z + dz), ()):
                if (x + dx, z + dz, g) not in back and f - g <= 1.25 and g - f <= 30 and k.free(x, z, max(f, g)) and k.free(x + dx, z + dz, max(f, g)):
                    back.add((x + dx, z + dz, g)); todo.append((x + dx, z + dz, g))
    stuck = sorted(p for p in fall - back if touched[p[0], :, p[1]].any())
    return seen, bad, stuck


# ---- writing ---------------------------------------------------------------------------------------------------------------------------------
def nbt_str(s):
    b = s.encode(); return struct.pack(">H", len(b)) + b


def write(w, path):
    cells = np.argwhere(touched); lo = cells.min(0); size = cells.max(0) - lo + 1
    pal, ids, rows = [], {}, []
    for x, y, z in cells:
        s = w.get(x, y, z)
        if s not in ids:
            ids[s] = len(pal); pal.append(s)
        rows.append((x - lo[0], y - lo[1], z - lo[2], ids[s]))
    rows.sort(key=lambda r: (r[1], r[0], r[2]))
    o = bytearray(b"\x0a\x00\x00")
    o += b"\x03" + nbt_str("DataVersion") + struct.pack(">i", 3955)
    o += b"\x09" + nbt_str("size") + b"\x03" + struct.pack(">iiii", 3, *map(int, size))
    o += b"\x09" + nbt_str("palette") + b"\x0a" + struct.pack(">i", len(pal))
    for s in pal:
        n, p = B.split(s)
        o += b"\x08" + nbt_str("Name") + nbt_str("minecraft:" + n)
        if p:
            o += b"\x0a" + nbt_str("Properties")
            for a in sorted(p):
                o += b"\x08" + nbt_str(a) + nbt_str(p[a])
            o += b"\x00"
        o += b"\x00"
    o += b"\x09" + nbt_str("blocks") + b"\x0a" + struct.pack(">i", len(rows))
    for x, y, z, i in rows:
        o += b"\x09" + nbt_str("pos") + b"\x03" + struct.pack(">iiii", 3, int(x), int(y), int(z)) + b"\x03" + nbt_str("state") + struct.pack(">i", i) + b"\x00"
    o += b"\x09" + nbt_str("entities") + b"\x0a" + struct.pack(">i", 0) + b"\x00"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(gzip.compress(bytes(o), 9, mtime=0))
    return lo, size, len(rows)


def yaw(x, z, tx, tz):
    """Minecraft's yaw from a point toward another."""
    return round(math.degrees(math.atan2(-(tx - x), tz - z)), 2)


def spots(w, info, lo):
    eye = info["piv"] + info["D"] * -14.8 + .5
    clock = (83.0, Y + 15.0, 62.75)                                       # on the turret's south face, over the way to the door, before its gold bands
    r = lambda p: [round(float(v), 3) for v in p]
    mid = lambda x, y, z: r((x + .5, y, z + .5))
    lamps = []
    for i, (name, col, core, _, a) in enumerate(LAMPS):
        x, _, z = pol(a, 10.2); x, z = round(x), round(z)
        px, _, pz = pol([-50, -30, -10, 10, 30, 50][i], 15.6); px, pz = round(px), round(pz)
        qx, _, qz = pol(a, 12.95)
        dx, dz = CX - x, CZ - z                                      # the base's face that looks at the middle of the room
        face = (int(np.sign(dx)), 0) if abs(dx) >= abs(dz) else (0, int(np.sign(dz)))
        lamps.append({"n": i + 1, "core": [x, Y + 2, z], "glass": col, "roof": [px, Y + 15, pz], "roof_core": core, "face": face,
                      "plaque": r((qx + .5, Y + 5.5, qz + .5)), "plaque_yaw": yaw(qx, qz, CX, CZ)})
    tx, _, tz = P(6.6, -4.6); ax, _, az = P(5.6, -1.2); bx, bz = info["bench"]
    dx, _, dz = P(14, .2)
    ex, _, ez = P(0, 3.4)
    hx, _, hz = P(-12.2, -.1)
    return {"structure": "cobbletowers:fallen_star_observatory", "at": [int(v) for v in lo], "size": [int(v) for v in np.argwhere(touched).max(0) - lo + 1],
            "centre": [CX, Y, CZ], "door": mid(*rp(12, 0)), "tamsin": mid(round(tx), Y, round(tz)), "tamsin_yaw": yaw(tx, tz, dx, dz),
            "atlas": [round(ax), Y, round(az)], "telescope": mid(round(ex), Y, round(ez)), "eyepiece": r(eye), "bench": mid(bx + 1, Y + 13, bz + 1),
            "crater": mid(GX, Y, GZ + 6), "crater_middle": mid(GX, Y - 2, GZ), "board": r((hx + .5, Y + 5.2, hz + .5)),
            "board_yaw": yaw(hx, hz, CX, CZ), "clock": r((clock[0] + .5, clock[1], clock[2] + .5)), "clock_yaw": 0.0, "lamps": lamps}


def lanterns(w):
    """One lantern of the hub's own by each tower's gate, for chapter 4: low enough to click, with room to stand under it."""
    out = {}
    for tower, (x, z) in {"neutral": (100, 80), "tideforge": (142, 102), "duskvale": (120, 140), "rootvale": (78, 118)}.items():
        assert w.name(x, Y + 4, z) == "lantern", tower
        assert all(w.name(x, Y + k, z) == "air" for k in range(4)) and w.name(x, Y - 1, z) != "air", tower
        out[tower] = [x, Y + 4, z]
    return out


def looks(w, info):
    """Where the weekly looks stand: glowing mushrooms and snow drifts on open garden ground, icicles under the Observatory's gold band."""
    import random
    rnd = random.Random(24)
    hubj = json.loads((DATA / "cobbletowers/hub/tower_hub.json").read_text(encoding="utf8"))
    keep = [(p["back"]["x"], p["back"]["z"]) for p in hubj["portals"]] + [(p["host"]["x"], p["host"]["z"]) for p in hubj["portals"]]
    ground = {"grass_block", "moss_block", "podzol", "dirt", "coarse_dirt", "rooted_dirt"}
    level = lambda x, z: next((y for y in range(Y + 5, Y - 4, -1) if w.name(x, y, z) in ground), None)
    spare = {"air", "short_grass", "light"}

    def flat(x, z):
        y = level(x, z)
        return y is not None and all(level(x + a, z + b) == y and w.name(x + a, y + 1, z + b) in spare and w.name(x + a, y + 2, z + b) in spare
                                     for a in (-1, 0, 1) for b in (-1, 0, 1))
    open_sky = lambda x, z: all((n := w.name(x, y, z)) in spare or n.endswith("leaves") for y in range(level(x, z) + 1, w.a.shape[1]))
    free = [(x, z) for x in range(30, 191) for z in range(30, 191) if 30 < math.hypot(x - 110, z - 110) < 76 and math.hypot(x - GX, z - GZ) > 9
            and all(math.hypot(x - a, z - b) > 7 for a, b in keep) and flat(x, z) and open_sky(x, z)]
    rnd.shuffle(free)
    got = []

    def take(n, gap):
        out = []
        for x, z in free:
            if len(out) == n:
                break
            if all(math.hypot(x - a, z - b) >= gap for a, b in got):
                got.append((x, z)); out.append((x, z))
        return out
    piece = lambda name, kinds, x, z, s: {"model": f"{name}_{rnd.randint(1, kinds)}", "at": [x + .5, level(x, z) + 1.0, z + .5], "turn": rnd.randrange(0, 360, 15), "scale": s}
    shrooms = [piece("mushrooms", 3, x, z, rnd.choice((1.3, 1.6, 2.0))) for x, z in take(26, 9)]
    drifts = [piece("drift", 2, x, z, rnd.choice((1.2, 1.5, 1.8))) for x, z in take(22, 7)]
    ice = []
    for a in range(-150, 181, 30):
        if a in (0, 90) or 60 < a < 106:
            continue
        x, _, z = pol(a, 16.75)
        ice.append({"model": "icicles", "at": [round(x + .5, 3), Y + 11.5, round(z + .5, 3)], "turn": round(math.degrees(math.atan2(x - CX, z - CZ)), 1), "scale": 1.0})
    for p in shrooms + drifts:                                           # a model's foot is half a block under its middle
        p["at"][1] = round(p["at"][1] + .5 * p["scale"], 3)
    return {"mushrooms": shrooms, "drifts": drifts, "icicles": ice}


def treats(w, info):
    """Places of the lamps' treats and of the finale, all on ground a player reaches on foot from the warp pad, with the open sky above it."""
    import random
    rnd = random.Random(12)
    hubj = json.loads((DATA / "cobbletowers/hub/tower_hub.json").read_text(encoding="utf8"))
    clear = {"air", "light", "cave_air"}
    hub_mid, pad, door = (110, 110), (hubj["pad"]["x"], hubj["pad"]["z"]), rp(15, 0)
    shut = [q for p in hubj["portals"] for q in ((p["back"]["x"], p["back"]["z"]), (p["host"]["x"], p["host"]["z"]), (p["altar"]["x"], p["altar"]["z"]))] + [pad]
    top = np.zeros(w.a.shape[::2], int)
    empty = np.isin(w.a, [i for i, n in enumerate(w.names) if n.split("[")[0] in clear])
    for y in range(w.a.shape[1]):
        top[~empty[:, y, :]] = y
    k = Walk(w); f0 = [f for f in k.stands(*pad) if abs(f - Y) < 1.1][0]
    seen = {(x, z) for x, z, f in k.walk((pad[0], pad[1], f0), limit=130) if abs(f - Y) < .01}
    good = lambda x, z, r: all((x + a, z + b) in seen and top[x + a, z + b] == Y - 1 for a in range(-r, r + 1) for b in range(-r, r + 1))
    far = lambda x, z, ps, d: all(math.hypot(x - a, z - b) >= d for a, b in ps)

    def off_path(x, z):                                                  # how far from the straight way between the hub's middle and the door
        dx, dz = door[0] - hub_mid[0], door[2] - hub_mid[1]
        return abs((x - hub_mid[0]) * dz - (z - hub_mid[1]) * dx) / math.hypot(dx, dz)
    fires = [(x, z) for x, z in seen if 15 < math.hypot(x - 110, z - 110) < 34 and good(x, z, 3) and far(x, z, shut, 9) and off_path(x, z) >= 6]
    fire = min(fires, key=lambda c: (math.hypot(c[0] - door[0], c[1] - door[2]), c))
    piles = [(x, z) for x, z in seen if good(x, z, 1) and 3 <= off_path(x, z) and math.hypot(x - fire[0], z - fire[1]) > 7 and math.hypot(x - 110, z - 110) > 14 and far(x, z, shut, 7)]
    pile = min(piles, key=lambda c: (abs(math.hypot(c[0] - door[0], c[1] - door[2]) - 9), c))
    open_ = sorted(c for c in seen if good(*c, 1) and far(*c, [fire], 5) and far(*c, [pile], 3) and far(*c, shut, 4) and math.hypot(c[0] - 110, c[1] - 110) > 9)
    rnd.shuffle(open_)

    def take(n, gap, ok):
        out = []
        for c in open_:
            if len(out) < n and ok(*c) and far(*c, out, gap):
                out.append(c)
        return out
    dd = lambda x, z: math.hypot(x - door[0], z - door[2])
    sparks = take(60, 4.5, lambda x, z: 14 < dd(x, z) < 62 and math.hypot(x - 110, z - 110) < 40)
    paper = take(28, 7, lambda x, z: math.hypot(x - 110, z - 110) < 44)
    dome = int(max(top[x, z] for x in range(CX - 12, CX + 13) for z in range(CZ - 12, CZ + 13)))
    c = lambda q, up=0.: [q[0] + .5, Y + up, q[1] + .5]
    assert len(sparks) >= 40 and len(paper) >= 20, (len(sparks), len(paper))
    home = [CX + .5, Y + 18., CZ + .5]
    assert empty[CX - 1:CX + 2, Y + 16:Y + 21, CZ - 1:CZ + 2].all(), "the star has no room under the dome"
    print("fire", fire, "pile", pile, "sparks", len(sparks), "lanterns", len(paper), "dome", dome)
    return {"fire": c(fire), "snow": c(pile), "beam": [CX + .5, dome + 2., CZ + .5], "home": home, "middle": [110.5, Y + 0., 110.5],
            "sparks": [c(q) for q in sorted(sparks)], "paper": [c(q) for q in sorted(paper)]}


if __name__ == "__main__":
    w, before, info = design()
    rework(w, info)
    print("mended", dict(mend(w, before)))
    old = set(leftovers(w, before))                                      # what already hung in the air in the hub's garden stays as it was
    loose = [c for c in leftovers(w) if c not in old]
    print("cut loose", len(loose), collections.Counter(w.name(*c) for c in loose).most_common(12))
    for c in loose:
        w.set(*c, "air")
    print("mended again", dict(mend(w, before)))
    seen, bad, stuck = check(w, info)
    print("reached", len(seen), "missing", bad, "stuck", len(stuck), stuck[:12])
    wet = [tuple(c) for c in np.argwhere(touched) for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, 0, 1), (0, 0, -1))
           if w.name(*(c + d)) in B.WET and w.name(*c) in ("air",)]
    print("water beside a cleared cell", len(wet), wet[:5])
    replaced = collections.Counter(w.names[i].split("[")[0] for i in before[touched & (before != w.a)])
    ents = [n for n in replaced if B.entity(n)]
    print("cells", int(touched.sum()), "changed", int((before != w.a)[touched].sum()), "with data in the hub file", ents)
    if bad or stuck or wet or ents:
        raise SystemExit("not good enough to place")
    decor = json.loads((DATA / "cobbletowers/hub/decor.json").read_text(encoding="utf8"))["pieces"]
    hit = [(p["model"], p["at"]) for p in decor if touched[int(p["at"][0]), int(p["at"][1]), int(p["at"][2])]]
    print("Tinselpeak's displays inside the plot", hit)
    if not args.check:
        lo, size, n = write(w, NBT)
        SPOTS.write_text(json.dumps({**spots(w, info, lo), "lanterns": lanterns(w), "looks": looks(w, info), "treats": treats(w, info)}, indent=1) + "\n", encoding="utf8", newline="\n")
        print("wrote", NBT, NBT.stat().st_size, "bytes,", n, "cells, at", lo, "size", size)
        import pickle
        pickle.dump((w.a, w.names), open("cache/observatory.pkl", "wb"))     # for the pictures
