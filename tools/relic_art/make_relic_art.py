#!/usr/bin/env python3
"""Paints a 48 x 48 shaded, textured pixel-art icon for every relic (P59 relic reveal), one recipe per relic, all in one style.

    py -3.14 -I tools/relic_art/make_relic_art.py [--sheet out.png] [--bridge <pack dir>]

Each recipe lays down shapes with a material (gold, iron, wood, leather, cloth, gem, glass, fire...) in 32-unit coordinates; relic_render.py
lights them as surfaces (domes, cylinders, bevelled plates), shades each through its material's hue-shifted tone ramp with dithering and
texture, adds contact shadows, a material-tinted outline and a drop shadow. Icons are named by relic id (modifiers/<id>.json); --bridge
copies them into the SnobbleGUIOverhaul pack as relic_<id>.png, shown at 2x on the reveal card (96 x 96). --sheet writes a contact sheet.
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent))
from relic_render import (Canvas, FIRE_RAMP, ICE_RAMP, Mat, mat, tex_brushed, tex_cloth, tex_fire, tex_gold, tex_leaf,  # noqa: E402
                          tex_leather, tex_soft, tex_stone, tex_wood)

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "tools" / "relic_art" / "out"
MODIFIERS = ROOT / "src/main/resources/data/cobbletowers/cobbletowers/modifiers"
N = 48

# ---- materials (the recipes' palette) ------------------------------------------------------------------------------------------
GOLD = mat("gold", (226, 170, 46), shine=0.55, power=10, texture=tex_gold)
GOLD_D = GOLD.shade(-1.2)
IRON = mat("iron", (168, 176, 192), shine=0.75, power=18, texture=tex_brushed)
IRON_D = mat("iron", (110, 116, 132), shine=0.45, power=14, texture=tex_brushed)
WOOD = mat("wood", (142, 92, 52), texture=tex_wood)
WOOD_D = mat("wood", (100, 62, 36), texture=tex_wood)
LEATHER = mat("leather", (156, 98, 58), shine=0.12, power=6, texture=tex_leather)
LEATHER_D = LEATHER.shade(-1.3)
RED = mat("cloth", (190, 40, 50), texture=tex_cloth)
RED_D = RED.shade(-1.3)
BLUE = mat("cloth", (62, 108, 196), texture=tex_cloth)
BLUE_D = BLUE.shade(-1.3)
BONE = mat("bone", (232, 222, 196), shine=0.15, power=8, texture=tex_soft)
PAPER = mat("paper", (236, 222, 178), texture=tex_soft)
GEM_R = mat("gem", (226, 44, 70), shine=1.0, power=30)
GEM_B = mat("gem", (64, 146, 238), shine=1.0, power=30)
GEM_G = mat("gem", (62, 196, 116), shine=1.0, power=30)
GEM_P = mat("gem", (164, 92, 228), shine=1.0, power=30)
FIRE = mat("fire", (255, 128, 36), emissive=True, texture=tex_fire, ramp_override=FIRE_RAMP)
FIRE_Y = FIRE.shade(+1.6)
ICE = mat("ice", (170, 228, 250), shine=0.9, power=24, fresnel=0.35, ramp_override=ICE_RAMP)
GLASS = mat("glass", (190, 230, 244), shine=1.0, power=26, fresnel=0.45)
LEAF = mat("leaf", (88, 178, 70), shine=0.1, texture=tex_leaf)
LEAF_D = LEAF.shade(-1.4)
INK = mat("ink", (52, 40, 62))
DARK = mat("void", (26, 20, 32), ramp_override=[(16, 12, 22), (30, 22, 38), (44, 34, 56)])
SKIN = mat("bone", (226, 214, 190), texture=tex_soft)
STONE = mat("stone", (150, 146, 160), texture=tex_stone)
RED_LAC = mat("lacquer", (198, 44, 50), shine=0.35, power=10, texture=tex_soft)       # the berserker's painted mask
WHITE = mat("glint", (250, 250, 255), ramp_override=[(232, 236, 248), (246, 248, 255), (255, 255, 255)])
WHITE_HOT = WHITE
MAP_LINE = mat("ink", (96, 150, 84))
MAP_BLUE = mat("ink", (80, 130, 200))
CLOUD = mat("cloud", (226, 232, 244), texture=tex_soft)
RUNE = mat("rune", (196, 140, 255), emissive=True, ramp_override=[(120, 70, 190), (160, 100, 230), (200, 150, 255), (236, 210, 255)])
SAND = mat("sand", (232, 196, 110), texture=tex_stone)
MIRROR = mat("glass", (150, 128, 216), shine=1.0, power=28, fresnel=0.5)
COPPER = mat("copper", (204, 116, 64), shine=0.6, power=12, texture=tex_brushed)
LIGHTNING = mat("fire", (255, 236, 120), emissive=True, ramp_override=[(220, 180, 60), (255, 220, 90), (255, 244, 170), (255, 255, 236)])
FEATHER = mat("feather", (230, 236, 248), texture=tex_soft)
SKY = mat("feather", (160, 196, 236), texture=tex_soft)
TARNISH = mat("gold", (178, 150, 72), shine=0.25, power=8, texture=tex_stone)
PATINA = mat("stone", (96, 168, 140))
SHELL = mat("shell", (240, 198, 178), shine=0.2, texture=tex_soft)
PEARL = mat("pearl", (238, 236, 246), shine=0.9, power=20, fresnel=0.3)
BURLAP = mat("cloth", (180, 152, 108), texture=tex_cloth)
BLOOD = mat("gem", (190, 20, 36), shine=0.9, power=24)
VEIL = mat("cloth", (156, 128, 200), texture=tex_cloth)
SEED = mat("wood", (150, 100, 56), shine=0.2, texture=tex_leather)
WAX = mat("wax", (184, 34, 44), shine=0.45, power=10, texture=tex_soft)


class Icon(Canvas):
    """The recipe surface: Canvas, taking either a material or a plain colour (a matte material is made for it)."""

    def __init__(self):
        super().__init__(N, 48)

    @staticmethod
    def _m(c):
        return c if isinstance(c, Mat) else mat("generic", c, texture=tex_soft)

    def rect(self, x0, y0, x1, y1, c, profile="bevel"):
        super().rect(x0, y0, x1, y1, self._m(c), profile)

    def ell(self, x0, y0, x1, y1, c, profile="dome"):
        super().ell(x0, y0, x1, y1, self._m(c), profile)

    def poly(self, pts, c, profile="bevel"):
        super().poly(pts, self._m(c), profile)

    def line(self, pts, c, w=1):
        super().line(pts, self._m(c), w)

    def ring(self, cx, cy, r, w, c):
        super().ring(cx, cy, r, w, self._m(c))

    def px(self, x, y, c):
        super().px(x, y, self._m(c))

    def finish(self):
        return self.render()


# ---- the recipes, one per relic (48 x 48 grid; keep 3 px clear at the edges for the outline and the drop shadow) ------------------------------

def berserkers_mask(i):
    i.poly([(13, 17), (5, 3), (3, 8), (9, 20)], BONE); i.poly([(34, 17), (42, 3), (44, 8), (38, 20)], BONE)          # horns
    for x0, x1, y in ((5, 9, 9), (7, 10, 13), (42, 38, 9), (40, 37, 13)):
        i.line([(x0, y), (x1, y + 1)], BONE.shade(-2), 1)                                                       # horn ridges
    i.ell(9, 11, 38, 43, RED_LAC)
    i.ell(22, 13, 25, 16, GOLD)                                                                                 # forehead stud
    i.poly([(11, 20), (24, 24), (36, 20), (36, 23), (24, 27), (11, 23)], RED_LAC.shade(-1.5))                    # brow ridge
    i.poly([(13, 25), (21, 27), (13, 29)], DARK); i.poly([(34, 25), (26, 27), (34, 29)], DARK)                   # slanted eyes
    i.px(15, 27, FIRE_Y); i.px(32, 27, FIRE_Y)                                                                  # their glow
    i.poly([(22, 28), (25, 28), (24, 33)], RED_LAC.shade(-1.5))                                                 # nose
    i.rect(15, 35, 32, 39, DARK, "flat")                                                                        # mouth
    for x in (16, 19, 22, 25, 28, 31):
        i.rect(x, 35, x + 1, 37, BONE, "flat")
    i.line([(10, 31), (15, 34)], INK, 1); i.line([(37, 31), (32, 34)], INK, 1)                                  # war paint




def ember_brand(i):
    i.poly([(39, 3), (44, 8), (21, 31), (16, 26)], FIRE.shade(-1.8))                                           # a blade glowing like a coal
    i.line([(41, 6), (19, 28)], FIRE, 1)
    i.line([(12, 25), (23, 36)], IRON_D, 4)                                                                     # cross-guard
    i.ell(16, 29, 20, 33, GEM_R)
    i.line([(6, 42), (16, 32)], LEATHER, 4)                                                                     # wrapped grip
    for k in range(3):
        i.line([(9 + k * 3, 36 + -k * 3 + 4), (11 + k * 3, 38 - k * 3 + 4)], LEATHER_D, 1)
    i.ell(2, 40, 9, 47, GOLD)                                                                                   # pommel
    for x, y in ((36, 2), (45, 13), (30, 9), (44, 3)):
        i.px(x, y, FIRE_Y)                                                                                      # sparks




def gale_banner(i):
    i.line([(8, 6), (8, 45)], WOOD, 3)
    i.ell(5, 1, 11, 7, GOLD)
    i.poly([(10, 7), (40, 9), (33, 17), (40, 26), (10, 26)], BLUE)
    i.rect(10, 7, 13, 26, BLUE_D, "flat")                                                                       # hem along the pole
    i.ring(22, 17, 5, 1.5, CLOUD); i.px(22, 17, CLOUD)                                                          # a swirl of wind
    i.line([(15, 32), (38, 32)], ICE, 2); i.line([(21, 37), (44, 37)], ICE, 2); i.line([(13, 42), (31, 42)], ICE, 2)


def gamblers_coin(i):
    i.ell(5, 5, 42, 42, GOLD)
    i.ring(24, 24, 16, 2, GOLD_D)
    for k in range(16):                                                                                         # milled rim
        a = k / 16 * 6.2832
        i.px(24 + 18 * __import__("math").cos(a), 24 + 18 * __import__("math").sin(a), GOLD_D)
    i.ell(11, 11, 36, 36, GOLD)
    i.poly([(24, 12), (27, 20), (35, 20), (29, 25), (31, 33), (24, 28), (17, 33), (19, 25), (13, 20), (21, 20)], GOLD_D)
    i.ell(22, 21, 26, 25, GEM_R)


def giant_slayer(i):
    i.line([(7, 43), (31, 19)], WOOD, 4)
    for k in range(3):
        i.line([(10 + 2 * k, 37 - 2 * k), (13 + 2 * k, 40 - 2 * k)], LEATHER, 2)                                # grip wraps
    i.poly([(25, 6), (43, 13), (44, 33), (33, 26), (27, 20)], IRON)
    i.line([(43, 13), (44, 33)], WHITE, 1)                                                                      # honed edge
    i.line([(26, 21), (32, 15)], GOLD, 5)                                                                       # collar
    i.px(36, 18, IRON_D); i.px(37, 22, IRON_D)


def glass_cannon(i):
    i.poly([(6, 28), (35, 13), (40, 22), (11, 36)], GLASS)
    i.line([(8, 30), (35, 16)], WHITE, 1)
    for a, b in (((12, 25), (16, 32)), ((27, 17), (31, 24))):
        i.line([a, b], GOLD, 3)                                                                                 # bands
    i.ell(35, 11, 44, 22, GLASS); i.ell(38, 14, 42, 19, DARK)                                                   # muzzle
    i.ell(9, 27, 27, 45, WOOD); i.ring(18, 36, 7, 2, IRON_D); i.ell(15, 33, 21, 39, IRON_D)                     # wheel, tyre, hub
    for a, b in (((18, 29), (18, 43)), ((11, 36), (25, 36))):
        i.line([a, b], WOOD_D, 1)


def golden_idol(i):
    i.rect(8, 38, 39, 44, STONE)
    i.rect(13, 34, 34, 38, GOLD_D)
    i.poly([(15, 34), (32, 34), (30, 19), (17, 19)], GOLD)
    i.line([(17, 22), (11, 30)], GOLD, 3); i.line([(30, 22), (36, 30)], GOLD, 3)                                # arms
    i.ell(15, 5, 32, 21, GOLD)
    i.poly([(15, 9), (19, 2), (24, 7), (29, 2), (32, 9)], GOLD_D)                                               # headdress
    i.px(19, 12, GEM_R); i.px(27, 12, GEM_R)                                                                    # ruby eyes
    i.line([(21, 16), (26, 16)], GOLD_D, 1)
    i.ell(21, 24, 26, 29, GEM_G)                                                                                # chest gem


def guardian_ward(i):
    i.poly([(24, 3), (42, 10), (39, 30), (24, 45), (9, 30), (6, 10)], IRON)
    i.poly([(24, 7), (37, 13), (35, 28), (24, 40), (13, 28), (11, 13)], RED)
    i.rect(22, 10, 26, 37, GOLD); i.rect(14, 18, 34, 22, GOLD)
    i.ell(21, 17, 27, 23, GEM_B)
    for x, y in ((9, 11), (39, 11), (11, 29), (37, 29), (24, 43)):
        i.px(x, y, IRON_D)


def healing_bell(i):
    i.ring(24, 6, 3, 2, IRON_D)
    i.poly([(24, 7), (32, 12), (35, 32), (41, 37), (6, 37), (13, 32), (16, 12)], GOLD)
    i.line([(14, 18), (34, 18)], GOLD_D, 1)
    i.rect(5, 36, 42, 40, GOLD_D)                                                                               # lip
    i.ell(20, 39, 28, 47, IRON_D)                                                                               # clapper
    i.rect(22, 21, 26, 32, GEM_R); i.rect(18, 24, 30, 28, GEM_R)                                                 # the healing cross
    i.px(18, 14, WHITE); i.px(17, 16, WHITE)


def hunters_compass(i):
    i.ring(24, 5, 3, 2, GOLD)
    i.ell(5, 7, 43, 45, GOLD)
    i.ell(9, 11, 39, 41, PAPER)
    for k in range(8):                                                                                          # the eight points
        a = k / 8 * 6.2832
        import math as _m
        i.px(24 + 12 * _m.cos(a), 26 + 12 * _m.sin(a), INK)
    i.poly([(24, 13), (27, 26), (24, 24), (21, 26)], GEM_R)                                                     # north needle
    i.poly([(24, 39), (27, 26), (24, 28), (21, 26)], IRON_D)
    i.ell(22, 24, 26, 28, GOLD)




def lucky_charm(i):
    i.ring(24, 6, 3, 2, GOLD)
    for cx, cy in ((16, 16), (32, 16), (16, 32), (32, 32)):
        i.ell(cx - 9, cy - 9, cx + 8, cy + 8, LEAF)
    for cx, cy in ((16, 16), (32, 16), (16, 32), (32, 32)):
        i.line([(24, 24), (cx, cy)], LEAF_D, 1)                                                                 # veins
    i.ell(20, 20, 28, 28, LEAF_D)
    i.line([(27, 28), (35, 44)], LEAF_D, 2)
    i.px(15, 13, LEAF.shade(2)); i.px(31, 13, LEAF.shade(2))


def numbing_frost(i):
    import math as _m
    for k in range(6):
        a = k / 6 * 6.2832 - 1.5708
        ex, ey = 24 + 20 * _m.cos(a), 24 + 20 * _m.sin(a)
        i.line([(24, 24), (ex, ey)], ICE, 3)
        for t in (0.55, 0.8):                                                                                   # branches
            bx, by = 24 + 20 * t * _m.cos(a), 24 + 20 * t * _m.sin(a)
            for s in (-0.6, 0.6):
                i.line([(bx, by), (bx + 5 * _m.cos(a + s * 1.7), by + 5 * _m.sin(a + s * 1.7))], ICE, 2)
    i.ell(18, 18, 30, 30, ICE)
    i.ell(21, 21, 27, 27, GEM_B)


def oracles_bone(i):
    i.line([(10, 37), (37, 10)], BONE, 7)
    for cx, cy in ((8, 33), (13, 39), (34, 8), (39, 13)):
        i.ell(cx - 5, cy - 5, cx + 5, cy + 5, BONE)
    for x, y in ((19, 27), (23, 23), (27, 19)):
        i.line([(x - 1, y + 1), (x + 1, y - 1)], RUNE, 1)                                                       # glowing runes
        i.px(x + 1, y + 1, RUNE)
    i.line([(14, 34), (16, 32)], BONE.shade(-2), 1)




def prism_shard(i):
    i.poly([(24, 2), (38, 17), (31, 45), (17, 45), (10, 17)], GEM_B)
    i.poly([(24, 2), (38, 17), (24, 20)], GEM_P)
    i.poly([(10, 17), (24, 20), (17, 45)], GEM_B)
    i.poly([(24, 20), (38, 17), (31, 45)], GEM_G)
    i.poly([(17, 45), (24, 20), (31, 45)], GEM_B.shade(-1))
    for x, y in ((21, 10), (20, 12), (33, 24)):
        i.px(x, y, WHITE)




def smoldering_torch(i):
    i.line([(15, 45), (26, 20)], WOOD, 5)
    for k in range(3):
        i.line([(17 + 2 * k, 37 - 4 * k), (22 + 2 * k, 39 - 4 * k)], LEATHER, 2)                                # wrapping
    i.poly([(20, 17), (32, 17), (30, 23), (22, 23)], IRON_D)                                                    # the cup
    i.ell(17, 2, 35, 20, FIRE)
    i.ell(21, 6, 31, 17, FIRE_Y)
    i.px(25, 9, WHITE_HOT)


def snare_wire(i):
    for r in (16, 12, 8):
        i.ring(22, 22, r, 2, IRON)
    i.line([(36, 32), (42, 41)], IRON_D, 2)
    i.poly([(40, 40), (45, 46), (38, 45)], IRON)                                                                # hook
    i.ell(20, 20, 25, 25, WOOD)


def storm_coil(i):
    i.rect(13, 36, 34, 44, STONE)
    for y in range(17, 36, 4):
        i.rect(15, y, 32, y + 2, COPPER)                                                                        # the coil windings
    i.line([(23, 16), (23, 36)], IRON_D, 2)
    i.ell(17, 6, 30, 19, IRON)
    i.poly([(32, 0), (22, 13), (28, 13), (21, 26), (37, 10), (30, 10)], LIGHTNING)






def tarnished_crown(i):
    i.poly([(5, 36), (5, 13), (14, 22), (24, 8), (34, 22), (43, 13), (43, 36)], TARNISH)
    i.rect(5, 32, 43, 39, TARNISH.shade(-1))                                                                    # band
    for x in (5, 24, 43):
        i.ell(x - 2, 6 if x == 24 else 11, x + 2, 10 if x == 24 else 15, TARNISH)                              # point knobs
    i.ell(21, 24, 27, 30, DARK)                                                                                 # the empty setting
    i.ell(10, 25, 15, 30, GEM_B); i.ell(33, 25, 38, 30, GEM_B)
    for x, y in ((13, 34), (30, 36), (38, 20), (17, 18)):
        i.px(x, y, PATINA)                                                                                      # verdigris


def tide_charm(i):
    i.line([(24, 1), (24, 8)], LEATHER, 1)
    i.poly([(24, 8), (40, 20), (36, 38), (12, 38), (8, 20)], SHELL)
    for x in (12, 18, 24, 30, 36):
        i.line([(24, 10), (x, 37)], SHELL.shade(-2), 1)                                                         # ridges
    i.rect(14, 38, 34, 41, SHELL.shade(-1))
    i.ell(20, 39, 28, 47, PEARL)


def titans_bane(i):
    i.line([(6, 44), (30, 20)], WOOD, 4)
    i.poly([(26, 16), (44, 3), (33, 22)], IRON)
    i.line([(43, 4), (30, 19)], WHITE, 1)
    i.line([(25, 21), (30, 16)], GOLD, 6)
    i.poly([(26, 23), (21, 32), (24, 33), (28, 25)], RED)                                                       # tassel
    i.poly([(28, 24), (25, 34), (29, 33), (30, 25)], RED_D)


def traders_pouch(i):
    i.ell(5, 14, 31, 44, BURLAP)
    i.poly([(11, 16), (25, 16), (29, 6), (7, 6)], BURLAP.shade(-1))
    i.ell(8, 3, 28, 9, BURLAP)
    i.rect(9, 14, 27, 16, RED, "flat")
    for y in (40, 36, 32, 28, 24):
        i.rect(30, y, 42, y + 3, GOLD)                                                                          # a stack of coins
        i.line([(30, y + 3), (42, y + 3)], GOLD_D, 1)


def training_weights(i):
    i.rect(12, 21, 35, 26, IRON_D)
    i.rect(14, 21, 33, 26, LEATHER, "flat")                                                                     # grip
    for x0 in (4, 34):
        i.rect(x0, 11, x0 + 9, 36, IRON)
        i.line([(x0 + 4, 12), (x0 + 4, 35)], IRON_D, 1)
    i.rect(1, 17, 4, 30, IRON_D); i.rect(43, 17, 46, 30, IRON_D)


def vampiric_fang(i):
    i.poly([(13, 3), (34, 3), (31, 20), (25, 41), (22, 41), (16, 20)], BONE)
    i.line([(20, 6), (23, 36)], BONE.shade(2), 1)
    i.rect(13, 3, 34, 7, RED_D, "flat")                                                                         # the gum
    i.ell(28, 33, 37, 44, BLOOD)
    i.poly([(32, 27), (36, 35), (29, 35)], BLOOD)
    i.px(30, 36, WHITE)


def veil_of_mist(i):
    i.poly([(12, 4), (36, 4), (42, 38), (33, 33), (24, 42), (15, 33), (6, 38)], VEIL)
    i.poly([(16, 4), (32, 4), (29, 17), (19, 17)], VEIL.shade(1.5))
    for x in (17, 24, 31):
        i.line([(x, 18), (x - 1 if x < 24 else x + 1, 36)], VEIL.shade(-1.5), 1)                                # folds
    i.line([(2, 38), (16, 38)], CLOUD, 2); i.line([(26, 43), (45, 43)], CLOUD, 2); i.line([(32, 36), (44, 36)], CLOUD, 1)


def verdant_seed(i):
    i.ell(11, 22, 36, 45, SEED)
    i.line([(23, 25), (23, 44)], SEED.shade(-2), 1)
    i.line([(23, 23), (23, 10)], LEAF_D, 3)
    i.poly([(23, 14), (7, 6), (12, 18)], LEAF)
    i.poly([(24, 11), (41, 3), (36, 15)], LEAF)
    i.line([(23, 14), (11, 9)], LEAF_D, 1); i.line([(24, 11), (37, 6)], LEAF_D, 1)




def war_banner(i):
    i.line([(8, 5), (8, 45)], WOOD, 3)
    i.ell(5, 1, 11, 7, GOLD)
    i.poly([(10, 6), (40, 6), (40, 27), (25, 33), (10, 27)], RED)
    i.line([(10, 25), (40, 25)], GOLD, 2)                                                                       # gold hem
    i.ell(17, 9, 33, 25, GOLD)
    i.ell(20, 12, 30, 22, RED_D)
    i.poly([(25, 13), (28, 18), (25, 21), (22, 18)], GOLD)


def wardens_seal(i):
    i.rect(20, 1, 28, 12, WOOD)                                                                                 # the stamp's handle
    i.ell(18, 0, 30, 6, WOOD)
    i.ell(5, 11, 43, 46, WAX)
    i.ring(24, 28, 13, 2, WAX.shade(-1.5))
    i.poly([(24, 18), (32, 23), (29, 36), (19, 36), (16, 23)], WAX.shade(-1))                                   # the warden's mark
    i.poly([(24, 22), (28, 25), (26, 32), (22, 32), (20, 25)], WAX.shade(1))
    for x, y in ((6, 20), (41, 33), (12, 42)):
        i.px(x, y, WAX)                                                                                         # drips


# ---- the twenty relics added on 3 Dec 2026 ---------------------------------------------------------------------------------------

def adrenaline_vial(i):
    i.rect(19, 4, 28, 9, WOOD)                                                                                  # cork
    i.rect(20, 9, 27, 14, GLASS, "flat")                                                                        # neck
    i.poly([(20, 14), (27, 14), (36, 24), (36, 40), (31, 44), (16, 44), (11, 40), (11, 24)], GLASS)
    i.poly([(12, 28), (35, 28), (35, 40), (31, 43), (16, 43), (12, 40)], BLOOD)                                 # the dose
    for x, y in ((17, 33), (24, 37), (29, 31), (20, 39)):
        i.px(x, y, GEM_R.shade(1.5))                                                                            # bubbles
    i.line([(14, 18), (14, 26)], WHITE, 1)                                                                      # glass glint
    i.poly([(39, 5), (34, 13), (38, 13), (33, 21), (42, 11), (38, 11), (43, 5)], LIGHTNING)                    # the jolt


def blood_pact(i):
    i.rect(10, 6, 37, 40, PAPER)                                                                                # the contract
    i.ell(7, 3, 13, 9, PAPER.shade(-1)); i.ell(34, 37, 40, 43, PAPER.shade(-1))                                 # rolled ends
    for y in (11, 15, 19, 23):
        i.line([(14, y), (33, y)], INK, 1)
    i.line([(14, 30), (25, 30)], INK, 1)                                                                        # the signature line
    i.line([(15, 28), (18, 26), (21, 29), (24, 27)], BLOOD, 1)                                                  # signed in red
    i.ell(26, 29, 38, 41, WAX); i.ell(29, 32, 35, 38, WAX.shade(-1.2))                                          # the seal
    i.poly([(20, 36), (23, 41), (21, 46), (18, 46), (16, 41)], BLOOD)                                           # a drop
    i.px(18, 41, WHITE)


def clockwork_heart(i):
    i.ell(6, 8, 26, 28, COPPER); i.ell(22, 8, 42, 28, COPPER)                                                   # the heart's lobes
    i.poly([(7, 20), (41, 20), (24, 43)], COPPER)
    i.ring(24, 23, 8, 2.5, GOLD)                                                                                # a gear set in it
    for k in range(8):
        a = k / 8 * 6.2832
        import math as _m
        i.rect(24 + 10 * _m.cos(a) - 1, 23 + 10 * _m.sin(a) - 1, 24 + 10 * _m.cos(a) + 1, 23 + 10 * _m.sin(a) + 1, GOLD, "flat")
    i.ell(21, 20, 27, 26, GEM_R)
    i.line([(38, 30), (44, 36)], IRON_D, 2); i.ring(44, 38, 3, 1.5, IRON_D)                                      # the winding key
    i.px(12, 12, WHITE); i.px(13, 11, WHITE)


def cursed_doubloon(i):
    i.ring(24, 24, 20, 2, RUNE)                                                                                 # the curse's glow
    i.ell(7, 7, 41, 41, TARNISH)
    i.ring(24, 24, 14, 2, TARNISH.shade(-1.4))
    i.ell(16, 13, 32, 29, BONE)                                                                                 # a grinning skull stamped in it
    i.rect(19, 27, 29, 33, BONE, "flat")
    i.ell(18, 18, 23, 23, DARK); i.ell(25, 18, 30, 23, DARK)
    i.px(20, 20, RUNE); i.px(27, 20, RUNE)
    for x in (20, 23, 26):
        i.rect(x, 30, x + 1, 32, DARK, "flat")
    i.line([(33, 10), (29, 17), (33, 21)], DARK, 1)                                                             # a crack


def ember_of_rebirth(i):
    i.poly([(10, 37), (38, 37), (34, 45), (14, 45)], IRON_D)                                                    # the brazier
    i.rect(8, 35, 40, 38, IRON)
    i.poly([(30, 3), (37, 12), (37, 22), (31, 31), (22, 35), (15, 33), (13, 27), (19, 22), (17, 15), (24, 16), (25, 8)], FIRE)   # a fiery feather
    i.poly([(29, 9), (33, 15), (32, 23), (26, 29), (20, 31), (23, 24), (21, 19), (26, 19)], FIRE_Y)
    i.line([(14, 34), (30, 6)], GOLD_D, 1)                                                                      # its quill
    for x, y in ((9, 18), (41, 10), (40, 27), (11, 8), (6, 28)):
        i.px(x, y, FIRE_Y)                                                                                      # rising sparks


def executioners_mark(i):
    i.poly([(24, 4), (43, 24), (24, 44), (5, 24)], BONE)                                                        # a bone token
    i.ring(24, 24, 12, 2, BLOOD)                                                                                # the mark: a red target
    i.ring(24, 24, 6, 2, BLOOD)
    i.ell(22, 22, 27, 27, GEM_R)
    for a, b in (((24, 6), (24, 13)), ((24, 35), (24, 42)), ((6, 24), (13, 24)), ((35, 24), (42, 24))):
        i.line([a, b], INK, 1)                                                                                  # the sight's ticks
    i.ring(24, 4, 2, 1, GOLD)


def gilded_tooth(i):
    i.poly([(11, 10), (17, 6), (24, 9), (31, 6), (37, 10), (37, 24), (33, 42), (28, 42), (26, 30), (22, 30), (20, 42), (15, 42), (11, 24)], GOLD)
    i.line([(14, 12), (14, 24)], WHITE, 1)                                                                      # shine
    i.line([(24, 10), (24, 20)], GOLD_D, 1)                                                                     # the cusp
    i.ell(19, 14, 29, 24, GEM_G)                                                                                # an inlaid stone
    for x, y in ((40, 6), (42, 8), (40, 10), (38, 8), (40, 8)):
        i.px(x, y, WHITE)                                                                                       # a twinkle


def kindling_fuse(i):
    for k, c in enumerate((WOOD_D, WOOD, WOOD_D, WOOD)):
        o = k * 3
        i.line([(6 + o, 34 + o - 4), (30 + o, 10 + o - 4)], c, 4)                                               # a bundle of sticks
    i.line([(13, 38), (23, 28)], BURLAP, 2); i.line([(25, 26), (35, 16)], BURLAP, 2)                             # twine round it
    i.line([(13, 26), (19, 32)], BURLAP, 2); i.line([(23, 16), (29, 22)], BURLAP, 2)
    i.line([(33, 6), (38, 4), (40, 8)], LEATHER_D, 1)                                                           # the fuse
    i.ell(37, 3, 45, 11, FIRE); i.ell(39, 5, 43, 9, FIRE_Y)                                                    # its spark
    for x, y in ((35, 1), (46, 4), (45, 13)):
        i.px(x, y, FIRE_Y)


def lullaby_box(i):
    i.poly([(8, 8), (38, 4), (40, 16), (10, 20)], WOOD)                                                         # the open lid
    i.poly([(11, 10), (36, 7), (37, 14), (12, 17)], BLUE)                                                       # its lining
    i.rect(7, 22, 41, 42, WOOD)
    i.rect(7, 22, 41, 25, WOOD_D)
    i.rect(11, 28, 37, 38, WOOD_D)                                                                              # the panel
    i.ell(20, 29, 28, 37, GOLD)                                                                                 # a moon on it
    i.ell(23, 29, 29, 35, WOOD_D)
    i.line([(41, 31), (45, 31)], GOLD, 2); i.line([(45, 29), (45, 34)], GOLD, 2)                                # the crank
    i.ell(30, 13, 34, 17, INK); i.line([(33, 15), (33, 9)], INK, 1)                                             # a note drifting up
    i.ell(36, 17, 39, 20, INK); i.line([(38, 18), (38, 13)], INK, 1)


def misers_lockbox(i):
    i.rect(6, 16, 42, 42, IRON_D)
    i.rect(6, 12, 42, 18, IRON)                                                                                 # the lid
    i.rect(9, 20, 39, 39, IRON)
    for x in (9, 38):
        for y in (21, 38):
            i.px(x, y, GOLD)                                                                                    # rivets
    i.rect(20, 7, 28, 13, GOLD_D, "flat")                                                                       # a coin slot crammed full
    i.ell(19, 3, 29, 9, GOLD)
    i.ring(24, 26, 4, 2, GOLD)                                                                                  # the padlock
    i.rect(18, 28, 30, 38, GOLD)
    i.ell(22, 31, 26, 35, DARK); i.rect(23, 33, 25, 37, DARK, "flat")


def oaken_buckler(i):
    i.ell(4, 4, 44, 44, IRON_D)                                                                                 # iron rim
    i.ell(7, 7, 41, 41, WOOD)
    for x in (14, 20, 27, 33):
        i.line([(x, 8), (x, 40)], WOOD_D, 1)                                                                    # planks
    i.ell(16, 16, 32, 32, IRON)                                                                                 # the boss
    i.ell(20, 20, 28, 28, IRON.shade(1))
    for x, y in ((12, 12), (36, 12), (12, 36), (36, 36)):
        i.px(x, y, GOLD)
    i.px(19, 19, WHITE)


def overclock_gear(i):
    import math as _m
    for k in range(10):                                                                                         # teeth
        a = k / 10 * 6.2832
        cx, cy = 24 + 17 * _m.cos(a), 26 + 17 * _m.sin(a)
        i.ell(cx - 3, cy - 3, cx + 3, cy + 3, COPPER)
    i.ell(8, 10, 40, 42, COPPER)
    i.ring(24, 26, 10, 2, COPPER.shade(-1.4))
    i.ell(17, 19, 31, 33, FIRE)                                                                                 # running hot
    i.ell(21, 23, 27, 29, FIRE_Y)
    for x0, y0 in ((36, 8), (40, 4)):
        i.line([(x0, y0), (x0 + 3, y0 - 3)], CLOUD, 2)                                                           # a puff of steam
    i.ell(38, 1, 45, 6, CLOUD)


def rangers_spyglass(i):
    i.line([(6, 40), (18, 28)], LEATHER, 7)                                                                     # the eyepiece tube
    i.line([(16, 30), (30, 16)], GOLD, 8)
    i.line([(28, 18), (40, 6)], GOLD_D, 10)                                                                     # the wide end
    for a, b in (((15, 26), (20, 31)), ((27, 14), (32, 19))):
        i.line([a, b], GOLD_D, 2)                                                                               # its bands
    i.ell(35, 1, 46, 12, GLASS); i.px(38, 4, WHITE)                                                             # the lens
    i.ell(3, 39, 9, 45, IRON_D)


def scouts_whistle(i):
    i.line([(6, 10), (12, 6), (18, 10), (16, 20)], BURLAP, 2)                                                   # the cord
    i.ring(16, 22, 3, 1.5, GOLD_D)
    i.rect(16, 22, 34, 31, GOLD)                                                                                # a brass whistle
    i.ell(26, 18, 42, 36, GOLD)                                                                                 # its round chamber
    i.ell(30, 22, 38, 32, GOLD_D)
    i.rect(16, 22, 20, 31, GOLD_D, "flat")                                                                      # the mouthpiece
    i.rect(23, 22, 27, 25, DARK, "flat")                                                                        # the vent
    i.px(30, 21, WHITE)
    for a, b in (((40, 12), (44, 8)), ((43, 18), (47, 17)), ((35, 9), (36, 4))):
        i.line([a, b], CLOUD, 1)                                                                                # its call


def shield_breaker(i):
    i.poly([(5, 14), (18, 10), (21, 26), (14, 36), (6, 30)], IRON)                                              # a shield split in two
    i.poly([(23, 30), (30, 42), (20, 45), (12, 40)], IRON.shade(-0.6))
    i.line([(18, 10), (21, 26), (14, 36)], DARK, 1)
    i.line([(26, 18), (42, 34)], WOOD, 4)                                                                       # the hammer's haft
    i.rect(24, 4, 44, 16, IRON_D)                                                                               # its head, swung down
    i.rect(24, 4, 27, 16, IRON)
    for x, y in ((20, 8), (22, 22), (10, 24)):
        i.px(x, y, WHITE)                                                                                       # sparks of the hit


def spring_flask(i):
    i.rect(20, 3, 28, 8, LEAF)                                                                                  # a leaf stopper
    i.rect(21, 8, 27, 15, GLASS, "flat")
    i.ell(8, 13, 40, 45, GLASS)
    i.ell(10, 24, 38, 44, ICE)                                                                                  # spring water
    i.ell(14, 28, 22, 34, WHITE)
    i.line([(12, 20), (14, 16)], WHITE, 1)
    for x, y in ((36, 8), (40, 13)):
        i.ell(x, y, x + 3, y + 4, ICE)                                                                          # droplets


def thiefs_gloves(i):
    i.poly([(10, 44), (10, 26), (6, 18), (10, 16), (14, 22), (14, 8), (18, 8), (19, 20), (20, 5), (24, 5), (25, 19),
            (26, 7), (30, 7), (31, 21), (32, 11), (36, 11), (36, 30), (32, 44)], LEATHER_D)                       # a dark glove
    i.rect(9, 38, 33, 44, LEATHER)                                                                              # its cuff
    for x in (12, 18, 24, 30):
        i.px(x, 41, GOLD_D)
    i.ell(28, 22, 44, 38, GOLD); i.ell(31, 25, 41, 35, GOLD_D)                                                  # a coin palmed
    i.px(36, 30, GOLD)


def trailblazers_map(i):
    i.poly([(5, 10), (17, 6), (30, 10), (43, 6), (43, 38), (30, 42), (17, 38), (5, 42)], PAPER)                  # a folded map
    i.line([(17, 6), (17, 38)], PAPER.shade(-1.5), 1); i.line([(30, 10), (30, 42)], PAPER.shade(-1.5), 1)       # folds
    i.ell(8, 26, 16, 34, LEAF); i.ell(32, 13, 40, 21, MAP_BLUE)                                                  # a wood and a lake
    for k in range(7):
        x, y = 10 + k * 4, 36 - k * 3 - (k % 2) * 2
        i.px(x, y, BLOOD)                                                                                       # the blazed trail
    i.line([(36, 24), (40, 28)], BLOOD, 2); i.line([(40, 24), (36, 28)], BLOOD, 2)                              # the spot


def vile_thorn(i):
    i.line([(6, 42), (16, 30), (22, 22), (30, 14), (40, 6)], VEIL.shade(-1.2), 4)                               # a twisting purple stem
    for (x, y, dx, dy) in ((14, 33, -5, -2), (19, 26, 4, 4), (26, 19, -5, -1), (33, 12, 4, 4)):
        i.poly([(x, y), (x + dx, y + dy), (x + 1, y + 2)], VEIL)                                                 # thorns
    i.ell(28, 26, 38, 38, LEAF)                                                                                 # a drop of poison
    i.poly([(33, 20), (37, 28), (29, 28)], LEAF)
    i.px(31, 30, WHITE)
    i.ell(37, 3, 44, 10, GEM_P)                                                                                 # a sickly bud


def withering_thorns(i):
    i.line([(5, 40), (20, 26), (32, 20), (43, 8)], WOOD_D, 3)                                                    # a dry branch
    i.line([(20, 26), (16, 14)], WOOD_D, 2); i.line([(32, 20), (40, 28)], WOOD_D, 2)
    for (x, y, dx, dy) in ((12, 33, 3, 4), (24, 23, -3, -4), (36, 15, 4, 3), (18, 19, -4, 1), (38, 26, 3, -3)):
        i.poly([(x, y), (x + dx, y + dy), (x + 1, y)], BONE.shade(-1))                                           # thorns
    for (x, y) in ((13, 10), (41, 31), (8, 30)):
        i.ell(x - 3, y - 2, x + 3, y + 3, SAND.shade(-1.2))                                                     # withered leaves
    i.px(28, 40, SAND.shade(-1.6)); i.px(33, 43, SAND.shade(-1.6))                                              # falling


RECIPES = {f.__name__: f for f in (
    adrenaline_vial, berserkers_mask, blood_pact, clockwork_heart, cursed_doubloon, ember_brand, ember_of_rebirth, executioners_mark,
    gale_banner, gamblers_coin, giant_slayer, gilded_tooth, glass_cannon, golden_idol, guardian_ward, healing_bell, hunters_compass,
    kindling_fuse, lucky_charm, lullaby_box, misers_lockbox, numbing_frost, oaken_buckler, oracles_bone, overclock_gear, prism_shard,
    rangers_spyglass, scouts_whistle, shield_breaker, smoldering_torch, snare_wire, spring_flask, storm_coil, tarnished_crown,
    thiefs_gloves, tide_charm, titans_bane, traders_pouch, trailblazers_map, training_weights, vampiric_fang, veil_of_mist, verdant_seed,
    vile_thorn, war_banner, wardens_seal, withering_thorns)}


def relic_ids() -> list[str]:
    import json
    ids = []
    for p in sorted(MODIFIERS.glob("*.json")):
        if json.loads(p.read_text(encoding="utf-8")).get("relic"):
            ids.append(p.stem)
    return ids


def main() -> int:
    OUT.mkdir(parents=True, exist_ok=True)
    ids = relic_ids()
    missing = [r for r in ids if r not in RECIPES]
    if missing:
        print("no recipe for", missing)
        return 1
    icons = {}
    for rid in ids:
        icon = Icon()
        RECIPES[rid](icon)
        icons[rid] = icon.finish()
        icons[rid].save(OUT / f"{rid}.png")
    print(f"wrote {len(icons)} icons to {OUT}")
    if "--sheet" in sys.argv:
        z = 3                                                        # 48 px at 3x: every pixel square
        cols, cell = 8, N * z + 24
        rows = (len(ids) + cols - 1) // cols
        sheet = Image.new("RGB", (cols * cell, rows * (cell + 16)), (28, 22, 34))
        d = ImageDraw.Draw(sheet)
        for k, rid in enumerate(ids):
            x, y = (k % cols) * cell, (k // cols) * (cell + 16)
            d.rectangle((x + 6, y + 6, x + 6 + N * z + 11, y + 6 + N * z + 11), fill=(44, 36, 54))
            big = icons[rid].resize((N * z, N * z), Image.NEAREST)
            sheet.paste(big, (x + 12, y + 12), big)
            d.text((x + 8, y + N * z + 20), rid.replace("_", " "), fill=(230, 220, 200))
        path = Path(sys.argv[sys.argv.index("--sheet") + 1])
        sheet.save(path)
        print("sheet", path)
    if "--bridge" in sys.argv:
        dest = Path(sys.argv[sys.argv.index("--bridge") + 1])
        for rid, im in icons.items():
            im.save(dest / f"relic_{rid}.png")
        print("copied to", dest)
    return 0


if __name__ == "__main__":
    sys.exit(main())
