"""Pictures of the Season Keep as the game will draw it (season_keep_export.py): every face textured from the exported atlas with the same
UVs as the models, shaded the way Minecraft shades item model faces (top 1.0, north and south 0.8, east and west 0.6, bottom 0.5), and the
lit parts at the hall's display light while the glowing ones are full bright.

    py -3.12 tools/tower_gen/keep_preview.py out.png
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import season_keep_export as K  # noqa: E402

FACE_SHADE = {0: 0.6, 1: 1.0, 2: 0.8}          # by axis: x faces, y (top) faces, z faces; bottoms 0.5
HALL_LIGHT = 0.86                               # Brightness(12, 12)


def rot_y(origin, deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)

    def f(p):
        q = p - origin
        out = p.copy()
        out[..., 0] = origin[0] + q[..., 0] * c + q[..., 2] * s
        out[..., 2] = origin[2] - q[..., 0] * s + q[..., 2] * c
        return out
    return f


def render(parts, tex, at, cam_yaw, cam_pitch, scale, size, centre, lift=None):
    """parts: (lo, hi, mat, rot, offset) in keep units. Orthographic, the camera at cam_yaw degrees round from the front (+z)."""
    yaw, pitch = math.radians(cam_yaw), math.radians(cam_pitch)
    C = np.array([math.sin(yaw) * math.cos(pitch), math.sin(pitch), math.cos(yaw) * math.cos(pitch)])
    D = -C
    R = np.array([-D[2], 0, D[0]]); R /= np.linalg.norm(R)
    U = np.cross(R, D)
    Wd, Ht = size
    zbuf = np.full((Ht, Wd), np.inf)
    img = np.zeros((Ht, Wd, 3))
    STEP = 0.55 / scale
    for lo, hi, m, rot, off in parts:
        lo, hi = np.array(lo, float), np.array(hi, float)
        glow = K.MATS[m]["glow"]
        ox, oy = at[m]
        for axis in range(3):
            for sgn in (1, -1):
                n = np.zeros(3); n[axis] = sgn
                a, b = [i for i in range(3) if i != axis]
                na, nb = max(2, int((hi[a] - lo[a]) / STEP) + 2), max(2, int((hi[b] - lo[b]) / STEP) + 2)
                ea, eb = min(0.02, (hi[a] - lo[a]) / 4), min(0.02, (hi[b] - lo[b]) / 4)
                ua, ub = np.meshgrid(np.linspace(lo[a] + ea, hi[a] - ea, na), np.linspace(lo[b] + eb, hi[b] - eb, nb))
                p = np.zeros((ua.size, 3))
                p[:, a], p[:, b] = ua.ravel(), ub.ravel()
                p[:, axis] = hi[axis] if sgn > 0 else lo[axis]
                # the texel, exactly as season_keep_export.elements() maps it: a coordinate's place in its 16-unit cell
                own = rot is not None and rot[0] == "own"
                loc = (p - (np.array(rot[1]) if own else lo) + 1.0) if rot else np.mod(p, 16.0)   # texels from a corner, as exported
                x, y, z = loc[:, 0], loc[:, 1], loc[:, 2]
                if axis == 2:
                    u, v = (x, 16 - y) if sgn > 0 else (16 - x, 16 - y)
                elif axis == 0:
                    u, v = (16 - z, 16 - y) if sgn > 0 else (z, 16 - y)
                else:
                    u, v = (x, z) if sgn > 0 else (x, 16 - z)
                k = K.TILE / 16
                tx = np.clip((u * k).astype(int), 0, K.TILE - 1) + ox
                ty = np.clip((v * k).astype(int), 0, K.TILE - 1) + oy
                col = tex[ty, tx, :3].astype(float)
                nw = n
                if rot and not own:
                    f = rot_y(np.array(rot[2], float), rot[0])
                    p = f(p)
                    nw = f(np.array([rot[2], np.array(rot[2]) + n]))
                    nw = nw[1] - nw[0]
                p = p + np.array(off)
                if nw @ C <= 1e-6:
                    continue
                shade = 0.5 if (axis == 1 and sgn < 0) else FACE_SHADE[axis]
                light = shade * (1.0 if glow else HALL_LIGHT)
                col = np.clip(col * light, 0, 255)
                sx = (p @ R) * scale + Wd / 2 + centre[0]
                sy = -(p @ U) * scale + centre[1]
                dep = p @ D
                ix, iy = np.round(sx).astype(int), np.round(sy).astype(int)
                ok = (ix >= 0) & (ix < Wd) & (iy >= 0) & (iy < Ht)
                ix, iy, dep, col = ix[ok], iy[ok], dep[ok], col[ok]
                order = np.argsort(-dep)
                ix, iy, dep, col = ix[order], iy[order], dep[order], col[order]
                keep = dep < zbuf[iy, ix] + 1e-4
                ix, iy, dep, col = ix[keep], iy[keep], dep[keep], col[keep]
                zbuf[iy, ix] = dep
                img[iy, ix] = col
    return img, np.isfinite(zbuf)


def scene(open_, lit=("neutral", "tideforge")):
    parts = [(lo, hi, m, rot, (0, 0, 0)) for lo, hi, m, rot in K.body()]
    lift = K.LID_LIFT * 16 if open_ else 0
    parts += [(lo, hi, m, rot, (0, lift, 0)) for lo, hi, m, rot in K.lid()]
    if open_:
        parts += [(lo, hi, m, rot, (0, 0, 0)) for lo, hi, m, rot in K.hoard()]
    parts += [(lo, hi, m, rot, (0, 0, 0)) for lo, hi, m, rot in K.crane()]
    parts += [(lo, hi, m, rot, K.WHEEL_AT) for lo, hi, m, rot in K.wheel()]
    top = K.HOOK_TOP + lift
    parts.append(((-0.3, top, -0.3), (0.3, K.PULLEY_Y, 0.3), "rope", None, (0, 0, 0)))
    for t, at in K.CRYSTALS.items():
        m = f"crystal_{t}" if t in lit else f"dull_{t}"
        parts += [(lo, hi, m, rot, at) for lo, hi, _, rot in K.crystal(m)]
    return parts


def panel(parts, tex, at, yaw, pitch, scale, size, centre, bg=(24, 23, 30)):
    img, mask = render(parts, tex, at, yaw, pitch, scale, size, centre)
    out = np.zeros((size[1], size[0], 3)); out[:] = bg
    yy, xx = np.mgrid[0:size[1], 0:size[0]]
    floor = ((xx - size[0] / 2 - centre[0]) / (size[0] * 0.46)) ** 2 + ((yy - centre[1] - 4) / (size[1] * 0.11)) ** 2 < 1
    out[floor] = (36, 35, 44)
    out[mask] = img[mask]
    return Image.fromarray(out.clip(0, 255).astype(np.uint8))


def sheet(out: Path):
    atlas = K.Atlas(K.MATS)
    tex = np.array(atlas.img.convert("RGB"))
    at = atlas.at
    try:
        big = ImageFont.truetype("C:/Windows/Fonts/segoeuib.ttf", 26)
        small = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 18)
    except OSError:
        big = small = ImageFont.load_default()
    W, H = 620, 520
    views = [
        ("Closed: front", scene(False), 32, 24, 9.0, (W, H), (0, 360)),
        ("A player walks up: the roof lifts", scene(True), 32, 24, 9.0, (W, H), (0, 380)),
        ("Back and side", scene(False), 205, 22, 9.0, (W, H), (0, 360)),
        ("The hoard, from above", scene(True), 20, 52, 9.0, (W, H), (0, 330)),
        ("The gatehouse, close", scene(False), 12, 8, 22.0, (W, H), (0, 470)),
        ("Rootvale's turret, close", scene(False), 50, 14, 16.0, (W, H), (-150, 640)),
    ]
    sheet_img = Image.new("RGB", (W * 2 + 60, 30 + 3 * (H + 60)), (16, 15, 21))
    d = ImageDraw.Draw(sheet_img)
    for i, (title, parts, yaw, pitch, sc, size, centre) in enumerate(views):
        c, r = i % 2, i // 2
        x0, y0 = 20 + c * (W + 20), 20 + r * (H + 60)
        sheet_img.paste(panel(parts, tex, at, yaw, pitch, sc, size, centre), (x0, y0 + 40))
        d.text((x0 + 4, y0 + 4), title, font=big if i == 0 else small, fill=(242, 199, 68) if i == 0 else (220, 224, 236))
    out.parent.mkdir(parents=True, exist_ok=True)
    sheet_img.save(out)
    print("wrote", out)


if __name__ == "__main__":
    sheet(Path(sys.argv[1]) if len(sys.argv) > 1 else K.ROOT / "validation/concepts/season_keep_preview.png")
