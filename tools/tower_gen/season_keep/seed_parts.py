"""One-time seed for the Season Keep's Blockbench project (tools/tower_gen/season_keep/season_keep.bbmodel).

Takes the parts season_keep_export.py draws, uncut (the 16-unit grid cut only served its tiled atlas), labels each with the part of the keep it
belongs to, drops faces that are always hidden, and writes them assembled in the keep's frame (the foot at the origin, +z the front, y up),
grouped by the model the mod asks for. build.js reads that file into Blockbench. Once the .bbmodel exists it is the source; rerun this only to
start over.

    py -3.12 tools/tower_gen/season_keep/seed_parts.py
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
import season_keep_export as K  # noqa: E402

OUT = HERE / "seed_parts.json"

# ---- label every box with the part that drew it
_label = ["keep"]
_labels: dict[int, str] = {}
_box = K.box


def _tagged_box(*a, **kw):
    b = _box(*a, **kw)
    _labels[id(b)] = _label[-1]
    return b


K.box = _tagged_box


def labelled(name, fn, *a):
    _label.append(name)
    try:
        return fn(*a)
    finally:
        _label.pop()


def _wrap(fname, namer):
    orig = getattr(K, fname)

    def w(*a, **kw):
        _label.append(namer(*a))
        try:
            return orig(*a, **kw)
        finally:
            _label.pop()
    setattr(K, fname, w)


_wrap("hat", lambda tower, *a: f"hat_{tower}")
_wrap("banner", lambda tower, *a: f"banner_{tower}")
_wrap("arch_window", lambda *a: "window")
_wrap("disc", lambda *a: "coin")

# ---- the parts, assembled
FACES = ("north", "south", "west", "east", "down", "up")   # -z, +z, -x, +x, -y, +y


def body_parts():
    K.CRYSTALS.clear()
    els = labelled("plinth", K.plinth) + labelled("walls", K.walls) + labelled("gate", K.door)
    for tower, (sx, sz) in K.TURRETS.items():
        els += labelled(f"turret_{tower}", K.turret, tower, sx, sz)
    return els


def moved(parts, d):
    return [(tuple(lo[i] + d[i] for i in range(3)), tuple(hi[i] + d[i] for i in range(3)), m,
             None if rot is None else (rot[0], rot[1], tuple(rot[2][i] + d[i] for i in range(3))) if rot[0] != "own" else rot)
            for lo, hi, m, rot in parts]


def keep_labels(src, dst):
    for a, b in zip(src, dst):
        _labels[id(b)] = _labels.get(id(a), "keep")
    return dst


def hidden_faces(part, others):
    """Faces of `part` that every sample point just outside lies inside some unrotated box of `others`."""
    lo, hi, m, rot = part
    if rot is not None and rot[0] != "own":
        return []
    out = []
    for f, (ax, s) in zip(FACES, ((2, 0), (2, 1), (0, 0), (0, 1), (1, 0), (1, 1))):
        u, v = [i for i in range(3) if i != ax]
        covered = True
        for a in np.linspace(0.02, 0.98, 7):
            for b in np.linspace(0.02, 0.98, 7):
                p = [0.0, 0.0, 0.0]
                p[ax] = hi[ax] + 0.01 if s else lo[ax] - 0.01
                p[u] = lo[u] + a * (hi[u] - lo[u])
                p[v] = lo[v] + b * (hi[v] - lo[v])
                if not any(o is not part and all(o[0][i] - 1e-4 <= p[i] <= o[1][i] + 1e-4 for i in range(3)) for o in others):
                    covered = False
                    break
            if not covered:
                break
        if covered:
            out.append(f)
    return out


def main() -> int:
    body = body_parts()
    crystals_at = dict(K.CRYSTALS)
    lid = labelled("roof", K.lid)
    hoard = labelled("hoard", K.hoard)
    crane = labelled("crane", K.crane)
    wheel = keep_labels(w := labelled("wheel", K.wheel), moved(w, K.WHEEL_AT))
    rope = keep_labels(r := labelled("rope", K.rope), moved(r, (0, K.PULLEY_Y, 0)))
    glow = lambda ps: [p for p in ps if K.MATS[p[2]]["glow"]]  # noqa: E731
    lit = lambda ps: [p for p in ps if not K.MATS[p[2]]["glow"]]  # noqa: E731
    static = [p for p in body + crane if p[3] is None]
    models = {
        "keep_body": (lit(body), static), "keep_body_glow": (glow(body), static),
        "keep_lid": (lit(lid), lid), "keep_lid_glow": (glow(lid), lid),
        "keep_hoard": (hoard, [p for p in hoard + body if p[3] is None]),
        "keep_crane": (crane, static), "keep_crane_wheel": (wheel, wheel), "keep_crane_rope": (rope, rope),
    }
    for t in K.TOWERS:
        for state, m in (("on", f"crystal_{t}"), ("off", f"dull_{t}")):
            c = labelled(f"crystal_{t}", K.crystal, m)
            models[f"crystal_{t}_{state}"] = (keep_labels(c, moved(c, crystals_at[t])), [])
    # the approved material tiles (32 x 32, the generator's paint) and each material's tones, for bake.js
    atlas = K.Atlas(K.MATS)
    atlas.img.save(HERE / "materials.png")
    mats = {}
    for k, v in K.MATS.items():
        base = K.GA.hexrgb(v["rgb"])
        tones = [K.GA.shift(base, -2.4), K.GA.shift(base, -0.75), base, K.GA.shift(base, 0.6), K.GA.shift(base, 1.15)]
        mats[k] = dict(v, tile=list(atlas.at[k]), tones=["#" + "".join(f"{int(max(0, min(1, c)) * 255):02x}" for c in t) for t in tones])
    out = {"materials": mats, "crystals": crystals_at,
           "constants": {"PULLEY_Y": K.PULLEY_Y, "HOOK_TOP": K.HOOK_TOP, "WHEEL_AT": K.WHEEL_AT, "CRANE_CUT": K.CRANE_CUT,
                         "SHIFT": K.SHIFT, "SHIFT_LO": K.SHIFT_LO, "SHIFT_HI": K.SHIFT_HI},
           "models": {}}
    total = culled = 0
    for name, (parts, others) in models.items():
        els = []
        for p in parts:
            lo, hi, m, rot = p
            if min(hi[i] - lo[i] for i in range(3)) <= 1e-6:
                continue
            hid = hidden_faces(p, others) if others else []
            culled += len(hid)
            e = {"part": _labels.get(id(p), "keep"), "material": m, "from": [round(v, 4) for v in lo], "to": [round(v, 4) for v in hi],
                 "hidden": hid}
            if rot is not None and rot[0] != "own":
                e["rotation"] = {"angle": rot[0], "axis": rot[1], "origin": [round(v, 4) for v in rot[2]]}
            els.append(e)
        total += len(els)
        out["models"][name] = els
    OUT.write_text(json.dumps(out, indent=1))
    print(f"seed: {total} elements, {culled} hidden faces dropped -> {OUT}")
    for name, els in out["models"].items():
        print(f"  {name}: {len(els)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
