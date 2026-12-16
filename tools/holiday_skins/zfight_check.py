"""Finds z-fighting in Bedrock geo models: two cube faces that point the same way, lie in (nearly) one plane and overlap.

Usage: python tools/holiday_skins/zfight_check.py <model.geo.json>... [--gap 0.05]
Prints each fighting pair (bone/cube index, the face's direction, the overlap in square pixels). The rest pose is used; a pair that only
meets in an animation is not found.
"""
import json
import math
import sys


def rot(deg):
    x, y, z = (math.radians(v) for v in deg)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    rx = [[1, 0, 0], [0, cx, -sx], [0, sx, cx]]
    ry = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    rz = [[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]
    return mul(mul(rz, ry), rx)


def mul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def app(m, v):
    return [sum(m[i][k] * v[k] for k in range(3)) for i in range(3)]


def affine(pivot, deg):
    """(matrix, offset) for turning by deg about pivot. Bedrock turns X and Y the other way to the usual sense."""
    r = rot([-deg[0], -deg[1], deg[2]])
    p = pivot
    rp = app(r, p)
    return r, [p[i] - rp[i] for i in range(3)]


def compose(a, b):
    """a after b."""
    (ma, oa), (mb, ob) = a, b
    return mul(ma, mb), [x + y for x, y in zip(app(ma, ob), oa)]


IDENT = ([[1, 0, 0], [0, 1, 0], [0, 0, 1]], [0, 0, 0])


def faces(model):
    geo = model["minecraft:geometry"][0]
    bones = {b["name"]: b for b in geo.get("bones", [])}
    world = {}

    def bone_tf(name):
        if name in world:
            return world[name]
        b = bones[name]
        own = affine(b.get("pivot", [0, 0, 0]), b.get("rotation", [0, 0, 0])) if b.get("rotation") else IDENT
        parent = bone_tf(b["parent"]) if b.get("parent") in bones else IDENT
        world[name] = compose(parent, own)
        return world[name]

    out = []
    for name, b in bones.items():
        tf = bone_tf(name)
        for ci, c in enumerate(b.get("cubes", [])):
            inf = c.get("inflate", 0)
            o = [c["origin"][i] - inf for i in range(3)]
            s = [c["size"][i] + 2 * inf for i in range(3)]
            ctf = compose(tf, affine(c.get("pivot", [0, 0, 0]), c["rotation"])) if c.get("rotation") else tf
            corners = {}
            for dx in (0, 1):
                for dy in (0, 1):
                    for dz in (0, 1):
                        v = [o[0] + dx * s[0], o[1] + dy * s[1], o[2] + dz * s[2]]
                        m, off = ctf
                        corners[(dx, dy, dz)] = [a + b2 for a, b2 in zip(app(m, v), off)]
            for axis in range(3):
                for side in (0, 1):
                    if s[axis] == 0 and side == 1:
                        continue                      # a flat plane: one face pair, both directions drawn from the same quad
                    keys = [k for k in corners if k[axis] == side]
                    a2, b2 = [i for i in range(3) if i != axis]
                    keys.sort(key=lambda k: (k[a2], k[b2]))
                    quad = [corners[keys[0]], corners[keys[1]], corners[keys[3]], corners[keys[2]]]
                    n = [0, 0, 0]
                    n[axis] = 1 if side else -1
                    nw = app(ctf[0], n)
                    out.append((f"{name}#{ci}", "xyz"[axis] + ("+" if side else "-"), nw, quad, s[axis] == 0))
    return out


def clip(subject, clipper):
    def inside(p, a, b):
        return (b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0]) >= -1e-9

    def inter(p, q, a, b):
        x1, y1, x2, y2, x3, y3, x4, y4 = *p, *q, *a, *b
        d = (x1 - x2) * (y3 - y4) - (y1 - y2) * (x3 - x4)
        if abs(d) < 1e-12:
            return q
        t = ((x1 - x3) * (y3 - y4) - (y1 - y3) * (x3 - x4)) / d
        return (x1 + t * (x2 - x1), y1 + t * (y2 - y1))

    out = subject
    for i in range(len(clipper)):
        a, b = clipper[i], clipper[(i + 1) % len(clipper)]
        src, out = out, []
        for j in range(len(src)):
            p, q = src[j], src[(j + 1) % len(src)]
            if inside(q, a, b):
                if not inside(p, a, b):
                    out.append(inter(p, q, a, b))
                out.append(q)
            elif inside(p, a, b):
                out.append(inter(p, q, a, b))
        if not out:
            return []
    return out


def area(poly):
    return abs(sum(poly[i][0] * poly[(i + 1) % len(poly)][1] - poly[(i + 1) % len(poly)][0] * poly[i][1] for i in range(len(poly)))) / 2


def ccw(poly):
    s = sum(poly[i][0] * poly[(i + 1) % len(poly)][1] - poly[(i + 1) % len(poly)][0] * poly[i][1] for i in range(len(poly)))
    return poly if s > 0 else poly[::-1]


def fights(model, gap, only=None):
    """only: a "bone#index" to report just the pairs that involve that cube."""
    fs = faces(model)
    found = []
    for i in range(len(fs)):
        ni, qi = fs[i][2], fs[i][3]
        for j in range(i + 1, len(fs)):
            if fs[i][0] == fs[j][0] or (only and only != fs[i][0] and only != fs[j][0]):
                continue
            nj, qj = fs[j][2], fs[j][3]
            dot = sum(a * b for a, b in zip(ni, nj))
            flat = fs[i][4] or fs[j][4]
            if dot < 0.999 and not (flat and dot < -0.999):
                continue
            d = sum(ni[k] * (qj[0][k] - qi[0][k]) for k in range(3))
            if abs(d) > gap:
                continue
            # a 2D frame on face i's plane
            u = [qi[1][k] - qi[0][k] for k in range(3)]
            ul = math.sqrt(sum(x * x for x in u)) or 1
            u = [x / ul for x in u]
            v = [ni[1] * u[2] - ni[2] * u[1], ni[2] * u[0] - ni[0] * u[2], ni[0] * u[1] - ni[1] * u[0]]
            to2 = lambda p: (sum((p[k] - qi[0][k]) * u[k] for k in range(3)), sum((p[k] - qi[0][k]) * v[k] for k in range(3)))
            pi, pj = ccw([to2(p) for p in qi]), ccw([to2(p) for p in qj])
            if area(pi) < 1e-6 or area(pj) < 1e-6:
                continue
            a = area(clip(pi, pj)) if clip(pi, pj) else 0
            if a > 0.01:
                found.append((fs[i][0], fs[j][0], fs[i][1], round(d, 3), round(a, 2)))
    return found


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    gap = 0.05
    if "--gap" in sys.argv:
        gap = float(sys.argv[sys.argv.index("--gap") + 1])
        args = [a for a in args if a != str(sys.argv[sys.argv.index("--gap") + 1])]
    for path in args:
        found = fights(json.load(open(path, encoding="utf-8")), gap)
        print(f"{path}: {len(found)} fighting pairs")
        for f in found:
            print("  ", *f)


if __name__ == "__main__":
    main()
