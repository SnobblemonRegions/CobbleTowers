"""Finds floating parts: an added cube that does not touch the base model, directly or through other added cubes, in the rest pose.

Usage: python connect_check.py <skin key>...   (reads out/<skin>/<name>.geo.json)
"""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import specs  # noqa: E402
import zfight_check as z  # noqa: E402

SLACK = 0.25    # model pixels of daylight still counted as touching


def boxes(geo):
    """(bone name, centre, three unit axes, three half sizes) for every cube, in world space."""
    bones = {b["name"]: b for b in geo["bones"]}
    memo = {}

    def tf(name):
        if name not in memo:
            b = bones[name]
            own = z.affine(b.get("pivot", [0, 0, 0]), b["rotation"]) if b.get("rotation") else z.IDENT
            memo[name] = z.compose(tf(b["parent"]) if b.get("parent") in bones else z.IDENT, own)
        return memo[name]

    for name, bone in bones.items():
        for c in bone.get("cubes", []):
            own = z.affine(c.get("pivot", [0, 0, 0]), c["rotation"]) if c.get("rotation") else z.IDENT
            m, off = z.compose(tf(name), own)
            inflate = c.get("inflate", 0)
            half = [c["size"][i] / 2 + inflate for i in range(3)]
            centre = [a + d for a, d in zip(z.app(m, [c["origin"][i] + c["size"][i] / 2 for i in range(3)]), off)]
            yield name, centre, [[m[r][i] for r in range(3)] for i in range(3)], half


def dot(a, b):
    return sum(x * y for x, y in zip(a, b))


def cross(a, b):
    return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]


def touching(a, b):
    """Separating-axis test for two boxes, allowing SLACK."""
    between = [b[1][i] - a[1][i] for i in range(3)]
    for axis in a[2] + b[2] + [cross(u, v) for u in a[2] for v in b[2]]:
        length = dot(axis, axis) ** 0.5
        if length < 1e-6:
            continue
        n = [v / length for v in axis]
        reach = sum(a[3][i] * abs(dot(a[2][i], n)) + b[3][i] * abs(dot(b[2][i], n)) for i in range(3))
        if abs(dot(between, n)) > reach + SLACK:
            return False
    return True


def floating(key):
    spec = specs.SKINS[key]
    geo = json.load(open(Path(__file__).parent / "out" / key / f"{spec['name']}.geo.json"))["minecraft:geometry"][0]
    added = {b["name"] for b in spec["bones"]}
    all_boxes = list(boxes(geo))
    held = [b for b in all_boxes if b[0] not in added]
    loose = [b for b in all_boxes if b[0] in added]
    frontier = held
    while frontier:
        found = [c for c in loose if any(touching(c, h) for h in frontier)]
        loose = [c for c in loose if c not in found]
        frontier = found
    return sorted(c[0] for c in loose)


if __name__ == "__main__":
    bad = 0
    for key in sys.argv[1:]:
        loose = floating(key)
        bad += len(loose)
        counts = {n: loose.count(n) for n in loose}
        print(f"{key}: {len(loose)} floating cubes {counts if loose else ''}")
    sys.exit(1 if bad else 0)
