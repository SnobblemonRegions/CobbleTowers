"""Finds z-fighting and overlapping layers in the Season Keep's shipped models.

Reads the exported item models (models/season_chest/keep_*.json, crystal_*_on.json), puts each where the mod displays it (in the keep's frame,
1/16 block, the foot at the origin), and for each display state (the roof closed, ajar, open with the hoard showing) reports:

  fight    two visible faces in the same plane, facing the same way, overlapping: the GPU flickers between them. Since each face now has its
           own baked paint (rims, ink, shadow), the overlap shows two different pictures, so the fight is visible.
  near     the same within NEAR units: fine up close, but depth precision runs out with distance (about 0.02 units at 32 blocks).
  buried   a visible face that lies wholly inside another element (drawn for nothing; a sign of stacked layers).

    py -3.12 tools/tower_gen/season_keep/zfight_check.py [--list N]
"""
from __future__ import annotations

import json
import math
import sys
from collections import Counter, defaultdict
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
MODELS = ROOT / "src/main/resources/assets/cobbletowers/models/season_chest"
SEED = json.loads((HERE / "seed_parts.json").read_text())
C = SEED["constants"]
NEAR = 0.05
SAMPLES = 5

FACE_N = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}


def rot_fn(r):
    """Java element rotation as a function on points (right-handed about the axis through its origin)."""
    if not r:
        return lambda p: p, lambda v: v
    a = math.radians(r["angle"])
    o = r["origin"]
    ax = "xyz".index(r["axis"])
    i, j = [k for k in range(3) if k != ax]
    c, s = math.cos(a), math.sin(a)
    if ax == 1:                       # about y: z -> x is positive
        i, j = 2, 0

    def vec(v):
        v = list(v)
        vi, vj = v[i], v[j]
        v[i], v[j] = vi * c - vj * s, vi * s + vj * c
        return tuple(v)

    def pt(p):
        q = vec(tuple(p[k] - o[k] for k in range(3)))
        return tuple(q[k] + o[k] for k in range(3))
    return pt, vec


def face_quad(lo, hi, f):
    """The face's corner, its two edge vectors and its size, unturned."""
    x0, y0, z0 = lo
    x1, y1, z1 = hi
    if f == "north": return (x0, y0, z0), (x1 - x0, 0, 0), (0, y1 - y0, 0)
    if f == "south": return (x0, y0, z1), (x1 - x0, 0, 0), (0, y1 - y0, 0)
    if f == "west": return (x0, y0, z0), (0, 0, z1 - z0), (0, y1 - y0, 0)
    if f == "east": return (x1, y0, z0), (0, 0, z1 - z0), (0, y1 - y0, 0)
    if f == "down": return (x0, y0, z0), (x1 - x0, 0, 0), (0, 0, z1 - z0)
    return (x0, y1, z0), (x1 - x0, 0, 0), (0, 0, z1 - z0)


def load(name, place, scale_y=1.0, pivot_y=None):
    """A model's faces in the keep's frame. place maps a model point to the keep frame (after the display's y scale about pivot_y)."""
    d = json.loads((MODELS / f"{name}.json").read_text())
    out = []
    for k, e in enumerate(d["elements"]):
        lo, hi = e["from"], e["to"]
        if scale_y != 1.0:
            lo = [lo[0], pivot_y + (lo[1] - pivot_y) * scale_y, lo[2]]
            hi = [hi[0], pivot_y + (hi[1] - pivot_y) * scale_y, hi[2]]
        pt, vec = rot_fn(e.get("rotation"))
        box = (tuple(map(place, [lo]))[0], tuple(map(place, [hi]))[0])
        el = {"model": name, "idx": k, "rot": e.get("rotation"), "box": box, "pt": lambda p, pt=pt: place(pt(p)), "vec": vec, "lo": lo, "hi": hi}
        for f in e["faces"]:
            o, a, b = face_quad(lo, hi, f)
            n = vec(FACE_N[f])
            O = place(pt(o))
            A, B = vec(a), vec(b)
            area = math.hypot(*A) * math.hypot(*B)
            if area < 1e-6:
                continue
            out.append({"el": el, "f": f, "O": O, "A": A, "B": B, "n": n, "d": sum(n[i] * O[i] for i in range(3)), "area": area})
    return out


def shift(s, extra=(0.0, 0.0, 0.0)):
    return lambda p: tuple(p[i] - s[i] + extra[i] for i in range(3))


def part_of(face):
    """The seed's label for an element (its part|material), found by its keep-frame box."""
    return LABELS.get((face["el"]["model"], face["el"]["idx"]), "?")


def scene(lift):
    faces = []
    lid = (0.0, lift, 0.0)
    for m in ("keep_body", "keep_body_glow"):
        faces += load(m, shift(C["SHIFT"]))
    for m in ("keep_lid", "keep_lid_glow"):
        faces += load(m, shift(C["SHIFT"], lid))
    if lift >= 16:
        faces += load("keep_hoard", shift(C["SHIFT"]))
    faces += load("keep_crane_lo", shift(C["SHIFT_LO"])) + load("keep_crane_hi", shift(C["SHIFT_HI"]))
    w = C["WHEEL_AT"]
    faces += load("keep_crane_wheel", shift((8, 8, 8), w))
    rope_len = (C["PULLEY_Y"] - C["HOOK_TOP"] - lift)
    faces += load("keep_crane_rope", shift((8, 8, 8), (0, C["PULLEY_Y"], 0)), scale_y=rope_len / 16, pivot_y=8)
    for t, at in SEED["crystals"].items():
        faces += load(f"crystal_{t}_on", shift((8, 8, 8), at))
    return faces


def on_face(p, g, tol=1e-3):
    """Whether point p (in g's plane) lies inside face g."""
    rel = [p[i] - g["O"][i] for i in range(3)]
    la, lb = sum(g["A"][i] ** 2 for i in range(3)), sum(g["B"][i] ** 2 for i in range(3))
    u = sum(rel[i] * g["A"][i] for i in range(3)) / la
    v = sum(rel[i] * g["B"][i] for i in range(3)) / lb
    return -tol < u < 1 + tol and -tol < v < 1 + tol


def overlap(f, g):
    """The share of f's area that g covers (sampled), with g's plane taken as f's."""
    hit = 0
    for a in range(SAMPLES):
        for b in range(SAMPLES):
            s, t = (a + 0.5) / SAMPLES, (b + 0.5) / SAMPLES
            p = [f["O"][i] + f["A"][i] * s + f["B"][i] * t for i in range(3)]
            dist = sum(g["n"][i] * p[i] for i in range(3)) - g["d"]
            p = [p[i] - g["n"][i] * dist for i in range(3)]
            if on_face(p, g, 1e-4):
                hit += 1
    return hit / SAMPLES ** 2


def inside(p, el, eps=1e-3):
    if el["rot"]:
        return False
    lo, hi = el["box"]
    return all(lo[i] + eps < p[i] < hi[i] - eps for i in range(3))


def analyse(faces):
    groups = defaultdict(list)
    for f in faces:
        key = tuple(round(v, 3) for v in f["n"])
        groups[key].append(f)
    fights, near = [], []
    for key, fs in groups.items():
        fs.sort(key=lambda f: f["d"])
        for i, f in enumerate(fs):
            for g in fs[i + 1:]:
                if g["d"] - f["d"] > NEAR:
                    break
                if g["el"] is f["el"]:
                    continue
                ov = max(overlap(f, g), overlap(g, f))
                if ov <= 0:
                    continue
                (fights if abs(g["d"] - f["d"]) < 1e-4 else near).append((f, g, ov, g["d"] - f["d"]))
    buried = []
    els = list({id(f["el"]): f["el"] for f in faces}.values())
    for f in faces:
        c = [f["O"][i] + (f["A"][i] + f["B"][i]) / 2 + f["n"][i] * 0.02 for i in range(3)]
        corners = [[f["O"][i] + f["A"][i] * s + f["B"][i] * t + f["n"][i] * 0.02 for i in range(3)] for s, t in ((0.1, 0.1), (0.9, 0.1), (0.1, 0.9), (0.9, 0.9))]
        if any(e is not f["el"] and inside(c, e) and all(inside(q, e) for q in corners) for e in els):
            buried.append(f)
    return fights, near, buried


# labels: match exported elements back to the bbmodel's names through the seed order is not possible after edits, so read the bbmodel
LABELS: dict = {}


def read_labels():
    bb = json.loads((HERE / "season_keep.bbmodel").read_text())
    by_uuid = {e["uuid"]: e for e in bb["elements"]}
    group_name = {g["uuid"]: g["name"] for g in bb.get("groups", [])}

    def walk(node, top):
        for ch in node.get("children", []):
            if isinstance(ch, str):
                yield top, by_uuid[ch]
            else:
                yield from walk(ch, top or group_name.get(ch["uuid"], ch.get("name")))
    order = defaultdict(list)
    for top, e in walk({"children": bb["outliner"]}, None):
        order[top].append(e)
    for top, es in order.items():
        if top == "keep_crane":
            lo = hi = 0
            for e in es:
                y0, y1 = e["from"][1], e["to"][1]
                if any(e.get("rotation", [0, 0, 0])):
                    tgt = "keep_crane_lo" if y1 <= 50 + 1e-6 else "keep_crane_hi"
                    LABELS[(tgt, lo if tgt == "keep_crane_lo" else hi)] = e["name"]
                    if tgt == "keep_crane_lo": lo += 1
                    else: hi += 1
                else:
                    if y0 < C["CRANE_CUT"]:
                        LABELS[("keep_crane_lo", lo)] = e["name"]; lo += 1
                    if y1 > C["CRANE_CUT"]:
                        LABELS[("keep_crane_hi", hi)] = e["name"]; hi += 1
        else:
            for k, e in enumerate(es):
                LABELS[(top, k)] = e["name"]


def vanilla_problems() -> list[str]:
    """What the game's own model parser would refuse in any season_chest model (one bad element and the whole model fails to load)."""
    out = []
    for p in sorted(MODELS.glob("*.json")):
        for k, e in enumerate(json.loads(p.read_text()).get("elements", [])):
            where = f"{p.name} element {k}"
            if not e.get("faces"):
                out.append(f"{where}: no faces (Expected between 1 and 6 unique faces, got 0)")
            if any(v < -16 or v > 32 for v in e["from"] + e["to"]):
                out.append(f"{where}: leaves -16..32")
            r = e.get("rotation")
            if r and (r["angle"] not in (-45, -22.5, 0, 22.5, 45) or r["axis"] not in "xyz"):
                out.append(f"{where}: rotation {r}")
    return out


def main(argv) -> int:
    bad = vanilla_problems()
    print(f"vanilla model check: {len(bad)} problems")
    for b in bad[:20]:
        print("  " + b)
    read_labels()
    n_list = int(argv[argv.index("--list") + 1]) if "--list" in argv else 12
    for state, lift in (("closed", 0.0), ("ajar", 0.09 * 16), ("open", 16.0)):
        faces = scene(lift)
        fights, near, buried = analyse(faces)
        print(f"\n== {state}: {len(faces)} visible faces, {len(fights)} fighting pairs, {len(near)} near pairs (< {NEAR}), {len(buried)} buried faces")
        kinds = Counter()
        area = Counter()
        for f, g, ov, dd in fights:
            a, b = part_of(f), part_of(g)
            k = " vs ".join(sorted((a, b)))
            kinds[k] += 1
            area[k] += ov * min(f["area"], g["area"])
        for k, n in kinds.most_common(n_list):
            print(f"  fight {n:4d} pairs  {area[k]:7.1f} u^2  {k}")
        cross = Counter((f["el"]["model"], g["el"]["model"]) for f, g, _, _ in fights if f["el"]["model"] != g["el"]["model"])
        if cross:
            print("  across models:", dict(cross))
        nk = Counter(" vs ".join(sorted((part_of(f), part_of(g)))) + f"  (gap {dd:.3f})" for f, g, _, dd in near)
        for k, n in nk.most_common(n_list):
            print(f"  near  {n:4d}  {k}")
        bk = Counter(part_of(f) for f in buried)
        if bk:
            print("  buried:", ", ".join(f"{k} x{n}" for k, n in bk.most_common(n_list)))
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
