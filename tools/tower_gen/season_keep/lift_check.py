"""Checks the Season Keep's lid (the plank board, its bridle and ring) against everything that stays still, all the way up its lift.

Reads the shipped models, places them in the keep's frame as the mod does (zfight_check.py), and for each lift from 0.5 unit to --top units in
0.5 steps tests sample points of every lid element against every still element and the other way round, with each element's own turn.

    py -3.12 tools/tower_gen/season_keep/lift_check.py [--top 20.8]
"""
from __future__ import annotations

import json
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import zfight_check as Z  # noqa: E402


def solids(name, place):
    """Each element of a model as (lo, hi, rotation) in the keep's frame, its rotation origin moved with it."""
    d = json.loads((Z.MODELS / f"{name}.json").read_text())
    out = []
    for e in d["elements"]:
        lo, hi = place(e["from"]), place(e["to"])
        r = e.get("rotation")
        if r:
            r = dict(r, origin=list(place(r["origin"])))
        out.append((lo, hi, r))
    return out


def turn(p, r, sign):
    if not r:
        return p
    a = math.radians(r["angle"]) * sign
    o = r["origin"]
    ax = "xyz".index(r["axis"])
    i, j = {0: (1, 2), 1: (2, 0), 2: (0, 1)}[ax]
    q = [p[k] - o[k] for k in range(3)]
    qi, qj = q[i] * math.cos(a) - q[j] * math.sin(a), q[i] * math.sin(a) + q[j] * math.cos(a)
    q[i], q[j] = qi, qj
    return [q[k] + o[k] for k in range(3)]


def inside(p, s, eps=0.03):
    lo, hi, r = s
    q = turn(p, r, -1)
    return all(lo[k] + eps < q[k] < hi[k] - eps for k in range(3))


def samples(s, n=5):
    lo, hi, r = s
    t = [(k + 0.5) / n for k in range(n)]
    return [turn([lo[0] + (hi[0] - lo[0]) * a, lo[1] + (hi[1] - lo[1]) * b, lo[2] + (hi[2] - lo[2]) * c], r, 1) for a in t for b in t for c in t]


def main(argv) -> int:
    top = float(argv[argv.index("--top") + 1]) if "--top" in argv else 16.0
    C = Z.C
    lid = solids("keep_lid", Z.shift(C["SHIFT"])) + solids("keep_lid_glow", Z.shift(C["SHIFT"]))
    still = (solids("keep_body", Z.shift(C["SHIFT"])) + solids("keep_body_glow", Z.shift(C["SHIFT"]))
             + solids("keep_crane_lo", Z.shift(C["SHIFT_LO"])) + solids("keep_crane_hi", Z.shift(C["SHIFT_HI"])))
    for t, at in Z.SEED["crystals"].items():
        still += solids(f"crystal_{t}_on", Z.shift((8, 8, 8), at))
    lid_pts = [samples(s) for s in lid]
    still_pts = [samples(s) for s in still]
    clashes = 0
    lift = 0.5
    while lift <= top + 1e-9:
        moved = [(([lo[0], lo[1] + lift, lo[2]]), [hi[0], hi[1] + lift, hi[2]], r and dict(r, origin=[r["origin"][0], r["origin"][1] + lift, r["origin"][2]]))
                 for lo, hi, r in lid]
        for a, pts in zip(moved, lid_pts):
            for b in still:
                if any(inside([p[0], p[1] + lift, p[2]], b) for p in pts):
                    clashes += 1
                    print(f"lift {lift}: lid {a[0]}..{a[1]} meets {b[0]}..{b[1]}")
        for b, pts in zip(still, still_pts):
            for a in moved:
                if any(inside(p, a) for p in pts):
                    clashes += 1
                    print(f"lift {lift}: still {b[0]}..{b[1]} inside lid {a[0]}..{a[1]}")
        lift += 0.5
    print(f"lift 0.5..{top}: {clashes} clashes")
    return 1 if clashes else 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
