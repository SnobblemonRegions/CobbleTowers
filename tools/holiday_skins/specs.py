"""The Tinselpeak skins (and the measurements they hang on). Coordinates are the base model's, in its bones' frame."""
import math

def C(name, f, t, paint, **kw):
    """A cube of whole-pixel size, centred where asked: Blockbench lays box-UV faces at fractional offsets for a fractional size, and those
    faces then sample past the painted island."""
    size = [max(1, round(t[i] - f[i])) for i in range(3)]
    mid = [(f[i] + t[i]) / 2 for i in range(3)]
    lo = [round(mid[i] - size[i] / 2, 2) for i in range(3)]
    return {"name": name, "from": lo, "to": [round(lo[i] + size[i], 2) for i in range(3)], "paint": paint, **kw}

def B(name, parent, cubes, pivot=(0, 0, 0), rotation=(0, 0, 0)):
    return {"name": name, "parent": parent, "pivot": list(pivot), "rotation": list(rotation), "cubes": cubes}

def mirror(c, name):
    return dict(c, name=name, **{"from": [-c["to"][0], c["from"][1], c["from"][2]], "to": [-c["from"][0], c["to"][1], c["to"][2]]})

BULB_COLOURS = ("berry", "gold", "blue")

def light_ring(prefix, x0, x1, z0, z1, y, sag, step, size=1.6):
    """A string of bulbs round a box (x0..x1, z0..z1) at height y, swagging `sag` between hooks every `step`."""
    cubes, n, h = [], 0, size / 2
    def bulb(x, z, yy):
        nonlocal n
        cubes.append(C(f"{prefix}{n}", (x - h, yy - h, z - h), (x + h, yy + h, z + h), BULB_COLOURS[n % 3], glow=True)); n += 1
    def run(a0, a1, fixed, along_x):
        span = a1 - a0; k = max(2, round(span / (step / 2)))
        for i in range(k + 1):
            a = a0 + span * i / k
            yy = y - sag * abs(math.sin(math.pi * ((a - a0) % step) / step))
            bulb(a, fixed, yy) if along_x else bulb(fixed, a, yy)
    run(x0, x1, z0, True); run(x0, x1, z1, True); run(z0 + step / 2, z1 - step / 2, x0, False); run(z0 + step / 2, z1 - step / 2, x1, False)
    return cubes

STAR = ["...X...", "...X...", "..XXX..", "XXXXXXX", ".XXXXX.", "..XXX..", ".XX.XX.", "XX...XX"]

def pixel_star(prefix, cx, y0, z, s, depth=None):
    """A five-pointed star drawn in pixels, one cube per run of a row, standing on y0."""
    cubes = []
    for r, row in enumerate(STAR):
        y = y0 + (len(STAR) - 1 - r) * s
        c = 0
        while c < len(row):
            if row[c] == "X":
                e = c
                while e < len(row) and row[e] == "X": e += 1
                x0 = cx + (c - 3.5) * s
                dz = (depth or s) / 2
                cubes.append(C(f"{prefix}{r}_{c}", (x0, y, z - dz), (x0 + (e - c) * s, y + s, z + dz), "gold", glow=True))
                c = e
            else:
                c += 1
    return cubes

SKINS = {
    "abomasnow": {
        "name": "abomasnow_festive", "species": "cobblemon:abomasnow", "aspect": "snobble_abomasnow_festive",
        "folder": "0460_abomasnow", "model": "abomasnow_male.geo.json", "texture": "abomasnow.png",
        "bones": [
            B("festive_lights_low", "torso", light_ring("bulb_low", -14.0, 14.0, -11.4, 12.6, 15, 2.5, 9, size=2.2)),
            B("festive_lights_high", "torso2", light_ring("bulb_high", -13.0, 13.0, -10.5, 11.5, 23.5, 2.0, 8, size=2.2)),
            B("festive_star", "head", pixel_star("star", 0, 40, 0, 2.0, depth=2.4)),
        ],
    },
    "ninetales": {
        "name": "ninetales_alolan_ribbon", "species": "cobblemon:ninetales", "aspect": "snobble_ninetales_ribbon",
        "folder": "0038_ninetales", "model": "ninetales_alolan.geo.json", "texture": "ninetales_alolan.png",
        "bones": [B("ribbon_collar", "neck2", [
            C("collar", (-2.5, 23.2, -9.5), (2.5, 24.7, -3.5), "red"),
            C("bow_knot", (-0.75, 23.0, -10.3), (0.75, 24.9, -9.5), "red"),
            C("bow_left", (0.75, 22.6, -10.1), (3.0, 25.3, -9.5), "red"),
            C("bow_right", (-3.0, 22.6, -10.1), (-0.75, 25.3, -9.5), "red"),
            C("bell", (-0.8, 21.3, -10.5), (0.8, 22.9, -8.9), "gold"),
        ])],
    },
    "cetitan": {
        "name": "cetitan_scarf", "species": "cobblemon:cetitan", "aspect": "snobble_cetitan_scarf",
        "folder": "0975_cetitan", "model": "cetitan.geo.json", "texture": "cetitan.png",
        "bones": [B("winter_scarf", "torso", [
            C("scarf_wrap", (-17.5, 13.0, -29.0), (17.5, 18.0, 2.0), "red", stripe="white", band=3),
            C("scarf_knot", (-2.0, 12.0, -30.0), (2.0, 17.0, -29.0), "red", stripe="white", band=3),
            C("scarf_tail_left", (1.0, 2.0, -29.8), (5.0, 13.0, -28.2), "red", stripe="white", band=3, diagonal=True),
            C("scarf_tail_right", (-5.0, 2.0, -29.8), (-1.0, 13.0, -28.2), "red", stripe="white", band=3, diagonal=True),
            C("fringe_left", (1.0, 1.0, -29.8), (5.0, 2.0, -28.2), "white"),
            C("fringe_right", (-5.0, 1.0, -29.8), (-1.0, 2.0, -28.2), "white"),
        ])],
    },
    "stantler": {
        "name": "stantler_bells", "species": "cobblemon:stantler", "aspect": "snobble_stantler_bells",
        "folder": "0234_stantler", "model": "stantler.geo.json", "texture": "stantler.png",
        "bones": [
            B("bell_collar", "neck", [
                C("collar", (-2.5, 13.6, -6.7), (2.5, 15.1, -1.7), "red"),
                C("bell_front", (-0.9, 11.9, -7.7), (0.9, 13.7, -5.9), "gold"),
                C("bell_left", (2.3, 12.2, -5.0), (3.9, 13.8, -3.4), "gold"),
                C("bell_right", (-3.9, 12.2, -5.0), (-2.3, 13.8, -3.4), "gold"),
            ]),
            B("bell_harness", "torso", [
                C("strap", (-3.5, 7.7, -1.0), (3.5, 15.7, 1.0), "red"),
                C("bell_top", (-0.9, 15.7, -0.9), (0.9, 17.3, 0.9), "gold"),
            ]),
            B("red_nose", "muzzle", [C("nose", (-0.8, 19.5, -9.8), (0.8, 21.0, -9.0), "berry", glow=True)]),
        ],
    },
    "frosmoth": {
        "name": "frosmoth_festive", "species": "cobblemon:frosmoth", "aspect": "snobble_frosmoth_festive",
        "folder": "0873_frosmoth", "model": "frosmoth.geo.json", "texture": "frosmoth.png",
        "sparkle": ["wing_right", "wing_right2", "wing_left", "wing_left2", "wing_bottom_right", "wing_bottom_left"],
        "bones": [
            B("chest_bow", "torso", [
                C("bow_knot", (-1.0, 4.0, -6.5), (1.0, 6.0, -5.5), "berry"),
                C("bow_left", (1.0, 3.5, -6.0), (4.0, 6.5, -5.0), "red"),
                C("bow_right", (-4.0, 3.5, -6.0), (-1.0, 6.5, -5.0), "red"),
                C("tail_left", (0.5, 1.5, -6.0), (1.5, 3.5, -5.0), "red"),
                C("tail_right", (-1.5, 1.5, -6.0), (-0.5, 3.5, -5.0), "red"),
            ]),
            B("ornament_right", "wing_bottom_right2", [
                C("cap", (-4.5, -14.5, 2.9), (-3.5, -13.5, 3.9), "gold"),
                C("ball", (-5.25, -16.75, 2.15), (-2.75, -14.25, 4.65), "red", glow=True),
            ]),
            B("ornament_left", "wing_bottom_left2", [
                C("cap", (3.5, -14.5, 2.9), (4.5, -13.5, 3.9), "gold"),
                C("ball", (2.75, -16.75, 2.15), (5.25, -14.25, 4.65), "blue", glow=True),
            ]),
        ],
    },
    "froslass": {
        "name": "froslass_holly", "species": "cobblemon:froslass", "aspect": "snobble_froslass_holly",
        "folder": "0478_froslass", "model": "froslass.geo.json", "texture": "froslass.png",
        "restripe": ["ribbon_right"],
        "uv_remap": {"ribbon_left": [0, 49]},
        "bones": [B("holly_crown", "head", [
            C("leaves_front", (-3.5, 27.4, -4.8), (3.5, 28.9, -3.8), "holly"),
            C("leaves_back", (-3.5, 27.4, 4.9), (3.5, 28.9, 5.9), "holly"),
            C("leaves_left", (4.4, 27.4, -3.8), (5.4, 28.9, 4.9), "holly"),
            C("leaves_right", (-5.4, 27.4, -3.8), (-4.4, 28.9, 4.9), "holly"),
            C("berry_mid", (-0.6, 28.4, -5.3), (0.6, 29.6, -4.3), "berry", glow=True),
            C("berry_left", (1.6, 28.1, -5.2), (2.8, 29.3, -4.2), "berry", glow=True),
            C("berry_right", (-2.8, 28.1, -5.2), (-1.6, 29.3, -4.2), "berry", glow=True),
        ])],
    },
    "snorlax": {
        "name": "snorlax_santa", "species": "cobblemon:snorlax", "aspect": "snobble_snorlax_santa",
        "folder": "0143_snorlax", "model": "snorlax.geo.json", "texture": "snorlax.png",
        "bones": [
            B("santa_hat", "head", [
                C("brim", (-11.5, 52.0, -9.0), (11.5, 55.0, 9.0), "white"),
                C("tier1", (-9.0, 55.0, -7.0), (9.0, 59.0, 7.0), "red"),
            ], pivot=(0, 53, 0)),
            B("santa_hat_lean", "santa_hat", [
                C("tier2", (-7.0, 58.0, -5.0), (7.0, 62.0, 5.0), "red"),
                C("tier3", (-5.0, 61.0, -3.5), (5.0, 64.0, 3.5), "red"),
            ], pivot=(0, 59, 2), rotation=(20, 0, 0)),
            B("santa_hat_droop", "santa_hat_lean", [
                C("tip", (-3.0, 63.0, -2.0), (3.0, 67.0, 2.0), "red"),
                C("pom", (-2.5, 67.0, -2.5), (2.5, 72.0, 2.5), "white"),
            ], pivot=(0, 64, 1), rotation=(38, 0, 0)),
            B("santa_beard", "head", [
                C("beard", (-10.0, 33.0, -14.0), (10.0, 41.0, -8.0), "white"),
                C("beard_mid", (-8.0, 29.0, -15.0), (8.0, 33.0, -13.0), "white"),
                C("beard_tip", (-5.0, 26.0, -15.5), (5.0, 29.0, -14.5), "white"),
            ], pivot=(0, 38, 0)),
            B("santa_belt", "belly", [
                C("belt", (-20.0, 15.0, -15.0), (20.0, 19.0, 15.0), "coal"),
                C("buckle", (-3.0, 14.0, -16.0), (3.0, 20.0, -15.0), "gold"),
            ], pivot=(0, 20, 0)),
            B("santa_cuff_right", "arm_right", [C("cuff", (-29.5, 24.0, -8.0), (-26.5, 38.0, 8.0), "white")], pivot=(-15, 35, 0)),
            B("santa_cuff_left", "arm_left", [C("cuff", (26.5, 24.0, -8.0), (29.5, 38.0, 8.0), "white")], pivot=(15, 35, 0)),
        ],
    },
}
