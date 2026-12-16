"""Stops the holiday skins' added cubes fighting with the faces they rest on (z-fighting).

A cube we added that lies flat against another face (a collar round a neck, a harness on a torso, a bulb on a spike) is given a small inflate,
so its face stands just off the other one; when two added cubes fight, the later one grows. Repeats until no pair is within GAP. Writes both the
mod's geo and the skin's .bbmodel, so a later Blockbench export keeps the fix.
Usage: python tools/holiday_skins/fix_zfight.py [--check]
"""
import glob
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import specs  # noqa: E402
import zfight_check  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
MODELS = ROOT / "src/main/resources/assets/cobblemon/bedrock/pokemon/models"
GAP = 0.15                  # model pixels; raid bosses are drawn several times life size, so a nearer face still flickers at a distance
STEP = 0.1                  # how much a fighting cube grows each round, in model pixels


def added_bones():
    out = {sp.get("name", key): {b["name"] for b in sp["bones"]} for key, sp in specs.SKINS.items()}
    out["delibird_santa"] = {"santa_hat", "santa_hat_lean", "santa_hat_droop"}
    return out


def fights(geo, added):
    return [f for f in zfight_check.fights(geo, GAP) if f[0].split("#")[0] in added or f[1].split("#")[0] in added]


def cube(geo, ref):
    bone, i = ref.split("#")
    for b in geo["minecraft:geometry"][0]["bones"]:
        if b["name"] == bone:
            return b["cubes"][int(i)]
    raise KeyError(ref)


def bb_cube(bb, ref):
    """The .bbmodel element for a geo cube: the bone's group lists its cubes in the order the geo was written."""
    bone, i = ref.split("#")
    by_uuid = {e["uuid"]: e for e in bb["elements"]}

    names = {g["uuid"]: g["name"] for g in bb.get("groups", [])}         # newer files keep the names beside the outliner

    def find(nodes):
        for n in nodes:
            if isinstance(n, dict):
                if n.get("name", names.get(n.get("uuid"))) == bone:
                    return [by_uuid[c] for c in n.get("children", []) if isinstance(c, str) and c in by_uuid]
                got = find(n.get("children", []))
                if got is not None:
                    return got
        return None

    return find(bb["outliner"])[int(i)]


def settle(geo, added, grown):
    """Settles the added cubes one at a time: each grows until it is clear of the base model and of the cubes settled before it. Growing both
    cubes of a pair by the same step would leave them flush for ever."""
    later = [f"{b['name']}#{i}" for b in geo["minecraft:geometry"][0]["bones"] if b["name"] in added for i in range(len(b.get("cubes", [])))]
    while later:
        ref = later.pop(0)
        unsettled = set(later)
        c = cube(geo, ref)
        for _ in range(12):
            against = [f for f in zfight_check.fights(geo, GAP, only=ref) if (f[1] if f[0] == ref else f[0]) not in unsettled]
            if not against:
                break
            c["inflate"] = grown[ref] = round(c.get("inflate", 0) + STEP, 3)


def main():
    check = "--check" in sys.argv
    dirty = 0
    for name, added in added_bones().items():
        path = glob.glob(str(MODELS / "*" / f"{name}.geo.json"))[0]
        geo = json.load(open(path, encoding="utf-8"))
        bb_path = ROOT / "tools/holiday_skins" / f"{name}.bbmodel"
        bb = json.load(open(bb_path, encoding="utf-8")) if bb_path.exists() else None
        grown = {}
        if not check and fights(geo, added):
            settle(geo, added, grown)
        left = fights(geo, added)
        print(f"{name}: {'fights left ' + str(len(left)) if left else 'clean'}" + (f", grew {len(grown)} cubes" if grown else ""))
        for f in left:
            print("   ", *f)
        dirty += len(left)
        if grown and not check:
            Path(path).write_text(json.dumps(geo, indent=2) + "\n", encoding="utf-8")
            if bb is not None:
                for ref, inf in grown.items():
                    bb_cube(bb, ref)["inflate"] = inf
                bb_path.write_text(json.dumps(bb), encoding="utf-8")
    sys.exit(1 if dirty and check else 0)


if __name__ == "__main__":
    main()
