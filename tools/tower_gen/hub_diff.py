"""Compares two hub structures block by block (and their layouts), so a hub.py change can be shown to touch only what it means to.

    py -3.12 tools/tower_gen/hub_diff.py <old.nbt> <new.nbt> [<old layout.json> <new layout.json>]

Prints how many positions differ, which blocks changed into which, and the box they fall in.
"""
from __future__ import annotations

import json
import sys
from collections import Counter

import nbtlib


def blocks(path: str) -> dict[tuple[int, int, int], str]:
    f = nbtlib.load(path)
    pal = []
    for p in f["palette"]:
        props = p.get("Properties")
        name = str(p["Name"])
        if props:
            name += "[" + ",".join(f"{k}={v}" for k, v in sorted(props.items())) + "]"
        pal.append(name)
    return {tuple(int(v) for v in b["pos"]): pal[int(b["state"])] for b in f["blocks"]}


def main(argv) -> int:
    old, new = blocks(argv[1]), blocks(argv[2])
    keys = set(old) | set(new)
    changed = [k for k in keys if old.get(k, "air") != new.get(k, "air")]
    print(f"positions: old {len(old):,}, new {len(new):,}; differing {len(changed):,}")
    if changed:
        kinds = Counter((old.get(k, "air"), new.get(k, "air")) for k in changed)
        for (a, b), n in kinds.most_common(15):
            print(f"  {n:6d}  {a}  ->  {b}")
        lo = [min(k[i] for k in changed) for i in range(3)]
        hi = [max(k[i] for k in changed) for i in range(3)]
        print(f"  all inside x {lo[0]}..{hi[0]}, y {lo[1]}..{hi[1]}, z {lo[2]}..{hi[2]}")
    if len(argv) >= 5:
        a, b = json.loads(open(argv[3]).read()), json.loads(open(argv[4]).read())

        def walk(x, y, path=""):
            if isinstance(x, dict) and isinstance(y, dict):
                for k in sorted(set(x) | set(y)):
                    walk(x.get(k), y.get(k), f"{path}/{k}")
            elif x != y:
                print(f"  layout {path}: {x} -> {y}")
        print("layout differences:")
        walk(a, b)
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))
