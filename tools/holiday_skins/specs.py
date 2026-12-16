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

def both(cube_fn):
    """The same part on both sides: cube_fn(side) with side -1 (spec left) or 1 (spec right)."""
    return [cube_fn(-1), cube_fn(1)]

def X(side, a, b):
    """An x range given for the right-hand side, mirrored for the left."""
    return (a, b) if side > 0 else (-b, -a)

def box(name, x, y, z, paint, **kw):
    return C(name, (x[0], y[0], z[0]), (x[1], y[1], z[1]), paint, **kw)

def bulbs(prefix, points, size=2, start=0):
    h = size / 2
    return [C(f"{prefix}{i}", (x - h, y - h, z - h), (x + h, y + h, z + h), BULB_COLOURS[(i + start) % 3], glow=True)
            for i, (x, y, z) in enumerate(points)]

def santa_hat(bone, x, y, z, w, parent="head"):
    """A drooping Santa hat w pixels wide whose brim rests with its underside at y, centred on (x, z)."""
    h = w / 2
    def tier(name, lo, hi, half, paint="red"):
        return box(name, (x - half, x + half), (lo, hi), (z - half, z + half), paint)
    u = w / 6
    return [
        B(f"{bone}", parent, [tier("brim", y, y + 1.3 * u, h, "white"), tier("tier1", y + 1.3 * u, y + 2.6 * u, h * 0.78)], pivot=(x, y, z)),
        B(f"{bone}_lean", bone, [tier("tier2", y + 2.4 * u, y + 3.8 * u, h * 0.56)], pivot=(x, y + 2.6 * u, z), rotation=(20, 0, 0)),
        B(f"{bone}_droop", f"{bone}_lean", [tier("tip", y + 3.6 * u, y + 5.0 * u, h * 0.34),
                                            tier("pom", y + 4.9 * u, y + 6.6 * u, h * 0.3, "white")], pivot=(x, y + 3.8 * u, z), rotation=(32, 0, 0)),
    ]

def present(prefix, x, y, z, paint, ribbon):
    """A wrapped box with a ribbon round it both ways and a bow."""
    mx, mz = (x[0] + x[1]) / 2, (z[0] + z[1]) / 2
    return [
        box(f"{prefix}_box", x, y, z, paint),
        box(f"{prefix}_wrap_a", (mx - 1, mx + 1), (y[0], y[1] + 0.4), (z[0] - 0.4, z[1] + 0.4), ribbon),
        box(f"{prefix}_wrap_b", (x[0] - 0.4, x[1] + 0.4), (y[0], y[1] + 0.2), (mz - 1, mz + 1), ribbon),
        box(f"{prefix}_bow_l", (mx - 3, mx - 0.5), (y[1] + 0.4, y[1] + 2.4), (mz - 1, mz + 1), ribbon),
        box(f"{prefix}_bow_r", (mx + 0.5, mx + 3), (y[1] + 0.4, y[1] + 2.4), (mz - 1, mz + 1), ribbon),
    ]

def articuno_wing(side):
    """Bulbs along one wing's leading edge, open and folded, so the string flies or rests with the wing."""
    name = "right" if side > 0 else "left"
    spots = {"": (7, 12, 17), "2": (22, 27), "3": (32, 37, 42), "4": (47, 52, 57), "5": (62, 67, 72)}
    out, n = [], 0
    for suffix, xs in spots.items():
        out.append(B(f"lights_{name}{suffix}", f"wing_open_{name}{suffix}",
                     bulbs(f"{name}{suffix}_", [(side * a, 28.6, -27.2) for a in xs], size=2, start=n)))
        n += len(xs)
    for suffix, zs in (("1", (-19.5, -14.5)), ("2", (-9, -4))):
        out.append(B(f"lights_folded_{name}{suffix}", f"wing_closed_{name}{suffix}",
                     bulbs(f"folded_{name}{suffix}_", [(side * 10.6, 31.5 - 0.6 * i, a) for i, a in enumerate(zs)], size=3, start=int(suffix))))
    return out

# The Regice torso's outline, measured every 15 degrees from the front (it is faceted, so a square ring would cut its corners).
REGICE_RADIUS = [7.0, 7.2, 8.1, 9.9, 12.1, 12.2, 10.0, 12.2, 12.1, 9.9, 8.1, 7.2] * 2
REGICE_TOP = [4.5, 4.7, 5.2, 6.4, 7.7, 7.8, 6.5, 7.8, 7.7, 6.4, 5.2, 4.7] * 2

def regice_ring(prefix, radius, y, off, every=1, lift=0.0):
    pts = []
    for i in range(0, 24, every):
        a = math.radians(i * 15)
        r = radius[i] + 0.8
        pts.append((round(-r * math.sin(a), 2), y + lift * math.cos(a), round(-r * math.cos(a), 2)))
    return bulbs(prefix, pts, size=2, start=off)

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
    "articuno": {
        "name": "articuno_festive", "species": "cobblemon:articuno", "aspect": "snobble_articuno_festive",
        "folder": "0144_articuno", "model": "articuno.geo.json", "texture": "articuno.png",
        "sparkle": ["wing_open_left4", "wing_open_left5", "wing_open_right4", "wing_open_right5"],
        "bones": [
            *articuno_wing(-1), *articuno_wing(1),
            B("holly_wreath", "neck", [
                box("wreath_top", (-5.6, 5.6), (28.75, 30.4), (-28.0, -25.0), "holly"),
                box("wreath_bottom", (-5.6, 5.6), (17.1, 18.75), (-28.0, -25.0), "holly"),
                box("wreath_left", (-6.2, -4.5), (18.75, 28.75), (-27.9, -25.1), "holly"),
                box("wreath_right", (4.5, 6.2), (18.75, 28.75), (-27.9, -25.1), "holly"),
                *bulbs("berry", [(-4.0, 30.6, -26.5), (4.0, 30.6, -26.5), (-6.4, 23.5, -26.5), (6.4, 23.5, -26.5)], size=2),
                box("bow", (-3.0, 3.0), (16.1, 17.1), (-28.1, -24.9), "red"),
                box("bell", (-1.5, 1.5), (13.1, 16.1), (-28.0, -25.0), "gold", glow=True),
                box("clapper", (-0.5, 0.5), (12.1, 13.1), (-27.0, -26.0), "coal"),
            ]),
            B("crest_star", "crown_mid", pixel_star("topper", 0, 47.75, -41.65, 1.0, depth=2)),
            *[B(f"tail_bauble_{seg}", f"tail{seg}", [box("ball", (-2.0, 2.0), (30.75, 34.75), (z - 2, z + 2), paint, glow=True)])
              for seg, z, paint in ((5, 46, "red"), (9, 82, "gold"), (13, 127, "red"))],
        ],
    },
    "avalugg": {
        "name": "avalugg_tree", "species": "cobblemon:avalugg", "aspect": "snobble_avalugg_tree",
        "folder": "0713_avalugg", "model": "avalugg.geo.json", "texture": "avalugg.png",
        "bones": [
            B("back_tree", "torso", [
                box("trunk", (-3, 3), (43, 47), (3, 9), "brown"),
                box("tier1", (-15, 15), (47, 52), (-9, 21), "green"),
                box("tier2", (-11.5, 11.5), (52, 57), (-5.5, 17.5), "holly"),
                box("tier3", (-8, 8), (57, 62), (-2, 14), "green"),
                box("tier4", (-4.5, 4.5), (62, 67), (1.5, 10.5), "holly"),
                *bulbs("orn_low", [(-15.4, 49, -4), (-15.4, 49, 12), (15.4, 49, -2), (15.4, 49, 15), (-7, 49, -9.4), (8, 49, -9.4), (-3, 49, 21.4), (10, 49, 21.4)], size=3),
                *bulbs("orn_mid", [(-11.9, 54, 6), (11.9, 54, 2), (1, 54, -5.9), (-7, 54, 17.9)], size=3, start=1),
                *bulbs("orn_top", [(-8.4, 59, 2), (8.4, 59, 9), (-2, 59, -2.4), (3, 59, 14.4)], size=3, start=2),
                *pixel_star("star", 0, 67, 6, 2.0, depth=2),
            ]),
            B("back_presents", "torso", [
                *present("gift_red", (-27, -18), (43, 51), (-20, -11), "red", "gold"),
                *present("gift_blue", (17, 27), (43, 49), (-14, -4), "blue", "white"),
                *present("gift_green", (19, 26), (43, 50), (20, 27), "green", "berry"),
                *present("gift_gold", (-24, -17), (43, 48), (24, 31), "gold", "red"),
            ]),
        ],
    },
    "beartic": {
        "name": "beartic_santa", "species": "cobblemon:beartic", "aspect": "snobble_beartic_santa",
        "folder": "0614_beartic", "model": "beartic.geo.json", "texture": "beartic.png",
        "bones": [
            B("sweater", "torso2", [
                box("body", (-6.5, 6.5), (18.0, 28.0), (-3.7, 6.3), "red"),
                box("hem", (-7.0, 7.0), (17.0, 19.0), (-4.2, 6.8), "white"),
                box("band", (-6.8, 6.8), (22.0, 24.0), (-4.0, 6.6), "green"),
                box("collar_roll", (-4.0, 4.0), (28.0, 29.6), (-2.8, 5.2), "white"),
                *[box(f"dot{i}", (x - 0.5, x + 0.5), (22.5, 23.5), (-4.6, -3.6), "white") for i, x in enumerate((-4.5, -1.5, 1.5, 4.5))],
            ]),
            *[B(f"sleeve_{n}", f"{n}_arm", [box("sleeve", X(s, 6.6, 13.0), (22.4, 26.6), (-1.4, 3.8), "red")]) for n, s in (("left", -1), ("right", 1))],
            *[B(f"forearm_{n}", f"{n}_elbow", [box("sleeve", X(s, 13.0, 19.0), (22.4, 26.6), (-2.4, 4.6), "red"),
                                               box("cuff", X(s, 19.0, 20.6), (22.0, 27.0), (-2.9, 5.1), "white")]) for n, s in (("left", -1), ("right", 1))],
            *santa_hat("santa_hat", 0, 35.9, 0.9, 7),
        ],
    },
    "lapras": {
        "name": "lapras_sleigh", "species": "cobblemon:lapras", "aspect": "snobble_lapras_sleigh",
        "folder": "0131_lapras", "model": "lapras.geo.json", "texture": "lapras.png",
        "bones": [
            B("sleigh_blanket", "shell", [
                box("blanket", (-13.0, 13.0), (22.4, 23.8), (-8.0, 6.0), "red"),
                *both(lambda s: box(f"flap{s}", X(s, 12.6, 13.8), (16.0, 22.4), (-8.0, 6.0), "red")),
                *both(lambda s: box(f"flap_trim{s}", X(s, 12.4, 14.0), (14.6, 16.0), (-8.4, 6.4), "gold")),
            ]),
            B("sleigh_presents", "shell", [
                *present("gift_red", (-8.5, 1.5), (23.8, 32.0), (-7.0, 2.0), "green", "gold"),
                *present("gift_blue", (2.5, 10.5), (23.8, 30.0), (-4.0, 4.0), "blue", "white"),
                *present("gift_small", (-6.5, 0.5), (34.4, 39.0), (-5.5, 0.5), "gold", "red"),
            ]),
            B("bell_collar", "neck2", [
                box("front", (-5.4, 5.4), (19.0, 21.0), (-17.4, -16.0), "red"),
                box("back", (-5.4, 5.4), (19.0, 21.0), (-7.5, -6.1), "red"),
                box("left", (-5.6, -4.4), (19.0, 21.0), (-16.0, -7.5), "red"),
                box("right", (4.4, 5.6), (19.0, 21.0), (-16.0, -7.5), "red"),
                box("bell", (-2.0, 2.0), (15.4, 19.0), (-19.0, -16.2), "gold", glow=True),
                box("clapper", (-0.6, 0.6), (14.2, 15.4), (-18.2, -17.0), "coal"),
            ]),
            *santa_hat("santa_hat", 0, 39.7, -10.5, 9, parent="head_angle"),
        ],
    },
    "weavile": {
        "name": "weavile_elf", "species": "cobblemon:weavile", "aspect": "snobble_weavile_elf",
        "folder": "0461_weavile", "model": "weavile_male.geo.json", "texture": "weavile.png",
        "bones": [
            B("elf_tunic", "torso2", [
                box("chest", (-2.5, 2.5), (10.2, 14.2), (-1.9, 2.1), "green"),
                box("button1", (-0.5, 0.5), (12.6, 13.6), (-2.4, -1.4), "gold", glow=True),
                box("button2", (-0.5, 0.5), (10.9, 11.9), (-2.4, -1.4), "gold", glow=True),
            ]),
            B("elf_skirt", "torso", [
                box("belt", (-2.5, 2.5), (9.2, 10.4), (-2.0, 2.0), "coal", inflate=0.3),
                box("buckle", (-1.0, 1.0), (8.9, 10.9), (-2.8, -1.8), "gold"),
                box("skirt", (-2.5, 2.5), (6.9, 9.2), (-2.0, 2.0), "green", inflate=0.15),
                *[box(f"point{i}", (x - 0.5, x + 0.5), (5.8, 7.0), (z - 0.5, z + 0.5), "red") for i, (x, z) in
                  enumerate(((-2, -1.8), (0, -1.8), (2, -1.8), (-2, 1.8), (0, 1.8), (2, 1.8)))],
            ]),
            B("elf_collar", "torso2", [
                *[box(f"point{i}", (x - 0.7, x + 0.7), (13.1, 14.6), (-3.0, -2.0), "red" if i % 2 else "white") for i, x in enumerate((-2.8, -1.4, 0, 1.4, 2.8))],
                *bulbs("bell", [(-2.1, 12.4, -3.1), (2.1, 12.4, -3.1)], size=1, start=1),
            ]),
            *[B(f"elf_shoe_{n}", f"foot_{n}", [box("shoe", X(s, 0.4, 2.4), (0.0, 2.0), (-2.0, 1.0), "green", inflate=0.3),
                                               box("toe", X(s, 0.9, 1.9), (1.0, 3.0), (-3.3, -2.3), "green"),
                                               box("toe_bell", X(s, 0.9, 1.9), (3.0, 4.0), (-3.3, -2.3), "gold", glow=True)]) for n, s in (("left", -1), ("right", 1))],
            B("candy_cane", "arm_right2", [
                box("stick", (9.6, 11.6), (6.0, 20.0), (-2.4, -0.4), "red", stripe="white", band=2, diagonal=True),
                box("hook_top", (6.6, 9.6), (18.0, 20.0), (-2.4, -0.4), "red", stripe="white", band=2, diagonal=True),
                box("hook_end", (6.6, 8.6), (16.0, 18.0), (-2.4, -0.4), "red", stripe="white", band=2, diagonal=True),
            ]),
        ],
    },
    "regice": {
        "name": "regice_lights", "species": "cobblemon:regice", "aspect": "snobble_regice_lights",
        "folder": "0378_regice", "model": "regice.geo.json", "texture": "regice.png", "emissive_base": "regice_emissive.png", "glow_layer": "emissive",
        "bones": [
            B("lights_low", "torso", regice_ring("low", REGICE_RADIUS, 16.0, 0, lift=1.6)),
            B("lights_mid", "torso", regice_ring("mid", REGICE_RADIUS, 24.0, 1, lift=-1.6)),
            B("lights_top", "torso_top", regice_ring("top", REGICE_TOP, 41.0, 2, every=2)),
            B("tree_star", "torso_top", [*pixel_star("star", 0, 45.5, 0, 2.0, depth=2)]),
        ],
    },
    "mamoswine": {
        "name": "mamoswine_santa", "species": "cobblemon:mamoswine", "aspect": "snobble_mamoswine_santa",
        "folder": "0473_mamoswine", "model": "mamoswine_male.geo.json", "texture": "mamoswine.png",
        "bones": [
            *santa_hat("santa_hat", 0, 55.0, -16.0, 26, parent="chest"),
            B("saddle_blanket", "torso", [
                box("top", (-20.0, 20.0), (50.2, 52.0), (8.0, 23.0), "red"),
                *both(lambda s: box(f"flap{s}", X(s, 19.2, 20.8), (30.0, 50.2), (8.0, 23.0), "red")),
                *both(lambda s: box(f"stripe{s}", X(s, 19.2, 21.2), (38.0, 42.0), (7.6, 23.4), "green")),
                *both(lambda s: box(f"trim{s}", X(s, 19.0, 21.4), (27.0, 30.0), (7.4, 23.6), "white")),
                *both(lambda s: box(f"snowflake{s}", X(s, 20.6, 21.8), (43.0, 47.0), (13.0, 17.0), "white")),
                *bulbs("light_l", [(-21.6, 26.0, z) for z in (9, 13, 17, 21)], size=3),
                *bulbs("light_r", [(21.6, 26.0, z) for z in (9, 13, 17, 21)], size=3, start=2),
            ]),
            *[B(f"tusk_bauble_{n}{seg}", f"tusk_{n}{seg}", [box("cap", X(s, 12.0, 14.0), (top - 2, top + 0.4), (z - 1, z + 1), "gold"),
                                                            box("ball", X(s, 10.0, 16.0), (top - 8, top - 2), (z - 3, z + 3), paint, glow=True)],
                pivot=(s * 13, top, z), rotation=(tilt, 0, 0))
              for n, s in (("left", -1), ("right", 1))
              for seg, z, top, tilt, paint in ((2, -46, 16.0, 0, "red" if s < 0 else "green"), (3, -58, 18.0, -47.5, "blue" if s < 0 else "gold"))],
        ],
    },
    "empoleon": {
        "name": "empoleon_nutcracker", "species": "cobblemon:empoleon", "aspect": "snobble_empoleon_nutcracker",
        "folder": "0395_empoleon", "model": "empoleon.geo.json", "texture": "empoleon.png",
        "bones": [
            B("coat_waist", "waist", [
                box("coat", (-9.2, 9.2), (19.0, 27.2), (-7.4, 8.2), "red"),
                box("belt", (-9.6, 9.6), (18.0, 20.4), (-7.8, 8.6), "coal"),
                box("buckle", (-2.0, 2.0), (17.4, 21.4), (-8.6, -7.6), "gold"),
                box("button1", (-3.4, -1.4), (22.0, 24.0), (-8.0, -7.0), "gold", glow=True),
                box("button2", (1.4, 3.4), (22.0, 24.0), (-8.0, -7.0), "gold", glow=True),
                box("placket", (-0.9, 0.9), (20.4, 27.2), (-10.4, -7.4), "white"),
            ]),
            B("coat_chest", "chest", [
                box("coat", (-6.8, 6.8), (26.6, 31.4), (-6.3, 5.7), "red"),
                box("button1", (-3.4, -1.4), (27.8, 29.8), (-7.4, -6.4), "gold", glow=True),
                box("button2", (1.4, 3.4), (27.8, 29.8), (-7.4, -6.4), "gold", glow=True),
            ]),
            *[B(f"sleeve_{n}", f"arm_{n}", [box("sleeve", X(s, 6.8, 14.0), (28.0, 32.0), (-4.9, 4.9), "red"),
                                            box("cuff", X(s, 14.0, 16.0), (27.6, 32.4), (-5.3, 5.3), "gold"),
                                            box("epaulette", X(s, 6.0, 11.0), (32.0, 33.6), (-4.0, 4.0), "gold"),
                                            *[box(f"fringe{i}", X(s, 10.2, 11.4), (30.4, 32.0), (z - 0.5, z + 0.5), "gold") for i, z in enumerate((-5.6, 5.6))]])
              for n, s in (("left", -1), ("right", 1))],
        ],
    },
}
