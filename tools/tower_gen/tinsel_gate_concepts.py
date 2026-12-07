"""Concept board for the Tinselpeak gate in the Tower Hub (6 Dec 2026): three symmetric options drawn as shaded voxels in half-block steps,
standing on the hub's south axis between the warp pad and the fountain, with the Community Tree behind them.

Usage: python tools/tower_gen/tinsel_gate_concepts.py <out.png>
"""
import math
import random
import sys

from PIL import Image, ImageDraw, ImageFont

V = 0.5                                     # a voxel is half a block


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c)


class Scene:
    def __init__(self):
        self.vox = {}

    def put(self, x, y, z, c):
        self.vox[(round(x / V), round(y / V), round(z / V))] = c

    def box(self, x0, y0, z0, x1, y1, z1, c, jitter=0):
        """Fills [x0,x1) x [y0,y1) x [z0,z1) in blocks; c is a colour or a function of the voxel's block position."""
        rnd = random.Random(hash((x0, y0, z0)))
        f = lambda v: math.floor(v / V + 1e-6)              # floor, not round: round() sends halves to even and loses thin boxes
        for i in range(f(x0), f(x1)):
            for j in range(f(y0), f(y1)):
                for k in range(f(z0), f(z1)):
                    col = c(i * V, j * V, k * V) if callable(c) else c
                    if col is None:
                        continue
                    if jitter:
                        col = shade(col, 1 + rnd.uniform(-jitter, jitter))
                    self.vox[(i, j, k)] = col

    def render(self, size=(720, 720), scale=6.4, origin=(330, 560)):
        img = Image.new("RGB", size, (178, 206, 236))
        d = ImageDraw.Draw(img)
        for y in range(size[1]):                            # a soft winter sky
            t = y / size[1]
            d.line([(0, y), (size[0], y)], fill=(int(150 + 60 * t), int(190 + 40 * t), int(236 + 10 * t)))
        s = scale
        # view from the south-east, above: x to the right-down, z toward the viewer
        ax = (s * 0.9, s * 0.38)
        az = (-s * 0.55, s * 0.5)
        ay = (0, -s * 1.0)

        def p(i, j, k):
            return (origin[0] + i * ax[0] + k * az[0] + j * ay[0], origin[1] + i * ax[1] + k * az[1] + j * ay[1])

        for (i, j, k) in sorted(self.vox, key=lambda v: (v[0] + v[2], v[1], v[0])):
            c = self.vox[(i, j, k)]
            if (i, j + 1, k) not in self.vox:
                d.polygon([p(i, j + 1, k), p(i + 1, j + 1, k), p(i + 1, j + 1, k + 1), p(i, j + 1, k + 1)], fill=shade(c, 1.12))
            if (i, j, k + 1) not in self.vox:
                d.polygon([p(i, j, k + 1), p(i + 1, j, k + 1), p(i + 1, j + 1, k + 1), p(i, j + 1, k + 1)], fill=shade(c, 0.92))
            if (i + 1, j, k) not in self.vox:
                d.polygon([p(i + 1, j, k), p(i + 1, j, k + 1), p(i + 1, j + 1, k + 1), p(i + 1, j + 1, k)], fill=shade(c, 0.72))
        return img


# palette
STONE = (150, 150, 156)
STONE2 = (126, 126, 134)
WATER = (70, 120, 210)
NEEDLE = [(70, 150, 84), (52, 124, 70), (40, 102, 58)]
SNOW = (240, 245, 252)
GINGER = (176, 104, 52)
GINGER_D = (140, 78, 38)
ICING = (252, 250, 244)
RED = (210, 48, 46)
RED_D = (160, 30, 36)
GOLD = (242, 194, 64)
GREEN = (60, 150, 80)
BERRY = (200, 40, 50)
VEIL_GOLD = (255, 214, 120)
VEIL_PINK = (255, 170, 150)


def plaza(sc):
    sc.box(-12, -1, -16, 12, 0, 10, lambda x, y, z: STONE if (int(x) + int(z)) % 2 else STONE2, jitter=0.05)
    # the fountain's lower basin and spire behind, and the Community Tree on it
    for x in range(-9, 10):
        for z in range(-9, 10):
            r = math.hypot(x, z)
            if 7 <= r < 8.5:
                sc.box(x, 0, z - 18, x + 1, 1, z - 17, STONE2)
            elif r < 7:
                sc.box(x, 0, z - 18, x + 1, 0.5, z - 17, WATER)
    sc.box(-1.5, 0, -19.5, 1.5, 12, -16.5, (232, 228, 214))
    tiers = [(12, 7, 6.5, 4.0), (17, 6, 5.6, 3.2), (22, 6, 4.6, 2.8), (27, 6, 3.7, 1.0)]
    for t, (y0, h, rb, rt) in enumerate(tiers):
        for i in range(h):
            r = rb + (rt - rb) * i / (h - 1)
            col = NEEDLE[i % 3]
            sc.box(-r, y0 + i, -18 - r, r, y0 + i + 1, -18 + r, lambda x, y, z, col=col, top=(i == h - 1): SNOW if (top and random.random() < 0.3) else col,
                   jitter=0.06)
    for k in range(0, 3):
        sc.box(-0.5 + k * 0, 33 + k, -18.5, 0.5, 34 + k, -17.5, GOLD)


def mirror_box(sc, x0, y0, z0, x1, y1, z1, c, jitter=0):
    """A box and its mirror across x = 0: every concept is symmetric by construction."""
    sc.box(x0, y0, z0, x1, y1, z1, c, jitter)
    sc.box(-x1, y0, z0, -x0, y1, z1, c, jitter)


def ginger(x, y, z):
    """Baked gingerbread: warm brown, a darker crumb speckle, a lighter crust on the edges."""
    h = (int(x * 2) * 7 + int(y * 2) * 13 + int(z * 2) * 5) % 9
    return GINGER_D if h == 0 else (198, 124, 66) if h == 4 else GINGER


def veil(x, y, z):
    h = (int(x * 2) * 3 + int(y * 2) * 5) % 7
    return (255, 246, 214) if h == 0 else VEIL_PINK if h == 3 else VEIL_GOLD


def gingerbread_arch(sc, z=0.0):
    """A: a gingerbread-house front. Two thick iced pillars on peppermint plinths, a round arch with icing drips and gumdrops, a snow cap,
    a gold bell under the keystone and a TINSELPEAK sign board."""
    h = 7.0
    for side in (1,):
        mirror_box(sc, 2.5, 0, z - 1.5, 5.5, 1.0, z + 1.5, lambda x, y, zz: RED if (int(x * 2) + int(zz * 2)) % 4 < 2 else ICING)
        mirror_box(sc, 2.75, 1.0, z - 1.25, 5.25, 1.5, z + 1.25, ICING)
        mirror_box(sc, 3.0, 1.5, z - 1.0, 5.0, h, z + 1.0, ginger, jitter=0.03)
        for y in (3.0, 5.0):                                                           # icing bands with drips
            mirror_box(sc, 2.75, y, z - 1.25, 5.25, y + 0.5, z + 1.25, ICING)
            mirror_box(sc, 3.0, y - 0.5, z + 1.0, 3.5, y, z + 1.25, ICING)
            mirror_box(sc, 4.0, y - 0.5, z + 1.0, 4.5, y, z + 1.25, ICING)
    # the arch: a thick half ring, its outer rim iced
    cy = h
    for i in range(-12, 13):
        for j in range(0, 13):
            x, y = i * V + 0.25, j * V + 0.25
            r = math.hypot(x, y * 1.05)
            if 3.0 <= r <= 5.5:
                col = ICING if r > 5.0 else ginger(x, y, z)
                sc.box(i * V, cy + j * V, z - 1.0, i * V + V, cy + j * V + V, z + 1.0, col)
            elif 5.5 < r <= 6.0 and j > 2:
                sc.box(i * V, cy + j * V, z - 1.0, i * V + V, cy + j * V + V, z + 1.0, SNOW)
    for k, a in enumerate((25, 55, 90, 125, 155)):                                     # gumdrops, mirrored by their angles
        t = math.radians(a)
        x, y = 4.25 * math.cos(t), 4.25 * math.sin(t) / 1.05
        col = [RED, GREEN, GOLD, GREEN, RED][k]
        sc.box(math.floor(x / V) * V - 0.25, cy + math.floor(y / V) * V, z + 1.0, math.floor(x / V) * V + 0.75, cy + math.floor(y / V) * V + 1.0, z + 1.5, col)
    # the bell under the keystone
    sc.box(-0.25, cy + 2.0, z - 0.25, 0.25, cy + 3.0, z + 0.25, GOLD)
    sc.box(-0.75, cy + 1.0, z - 0.75, 0.75, cy + 2.0, z + 0.75, GOLD)
    sc.box(-1.0, cy + 0.5, z - 1.0, 1.0, cy + 1.0, z + 1.0, (226, 170, 40))
    # the sign board over the keystone
    sc.box(-2.5, cy + 6.0, z + 0.5, 2.5, cy + 7.5, z + 1.0, (120, 70, 36))
    sc.box(-2.0, cy + 6.25, z + 1.0, 2.0, cy + 7.25, z + 1.25, (244, 232, 200))
    # the veil between the pillars and up into the arch
    for i in range(-6, 6):
        for j in range(0, 22):
            x, y = i * V + 0.25, j * V + 0.25
            inside = abs(x) < 3.0 and (y < h or math.hypot(x, (y - h) * 1.05) < 3.0)
            if inside:
                sc.box(i * V, j * V, z - 0.25, i * V + V, j * V + V, z + 0.25, veil(x, y, z))


def present_gate(sc, z=0.0):
    """B: a giant wrapped present, its front opened into the gate. One ribbon runs front to back over the lid (no crossing bands), a big
    bow with tails on top, snow on the lid, a gift tag on a string."""
    w, d, h = 4.5, 2.5, 8.0
    def paper(x, y, zz):
        if abs(x) < 0.75:
            return GOLD
        k = (int(x * 2) + int(y * 2)) % 6
        return RED_D if k == 0 else RED
    sc.box(-w, 0, z - d, w, h, z + d, paper, jitter=0.03)
    sc.box(-w - 0.5, h, z - d - 0.5, w + 0.5, h + 1.0, z + d + 0.5, lambda x, y, zz: GOLD if abs(x) < 0.75 else RED)
    sc.box(-w - 0.5, h - 0.5, z + d, w + 0.5, h, z + d + 0.5, RED_D)                  # the lid's lip
    for i in range(-10, 10):                                                           # snow on the lid, mirrored
        for k in range(-6, 6):
            x, zz = i * V + 0.25, k * V + 0.25
            if (abs(i * 7 + k * 3) % 5) < 3 and abs(x) > 0.75:
                sc.box(i * V, h + 1.0, z + k * V, i * V + V, h + 1.5, z + k * V + V, SNOW)
    # the bow: two loops, a knot, two tails
    for i in range(-8, 8):
        for j in range(0, 8):
            x, y = abs(i * V + 0.25), j * V + 0.25
            loop = math.hypot((x - 2.0) / 1.9, (y - 1.8) / 1.6)
            if 0.55 < loop <= 1.0:
                sc.box(i * V, h + 1.5 + j * V, z - 0.75, i * V + V, h + 1.5 + j * V + V, z + 0.75, GOLD if loop < 0.85 else (226, 170, 40))
    sc.box(-0.75, h + 1.5, z - 1.0, 0.75, h + 3.25, z + 1.0, (226, 170, 40))
    mirror_box(sc, 0.75, h + 1.0, z + d, 1.25, h + 1.5, z + d + 0.5, GOLD)
    # the opening: an iced door frame and the veil
    sc.box(-2.5, 0, z + d - 0.5, 2.5, 6.0, z + d + 0.01, veil)
    mirror_box(sc, 2.5, 0, z + d, 3.0, 6.5, z + d + 0.5, ICING)
    sc.box(-3.0, 6.0, z + d, 3.0, 6.5, z + d + 0.5, ICING)
    for i in range(-6, 6):                                                             # icing drips under the frame's top
        if i % 2 == 0:
            sc.box(i * V, 5.5, z + d, i * V + V, 6.0, z + d + 0.25, ICING)
    sc.box(w, 3.5, z + 0.75, w + 0.25, 5.5, z + 2.0, (244, 232, 200))                # gift tag
    sc.box(w, 5.5, z + 1.25, w + 0.25, 6.5, z + 1.5, (90, 60, 40))


def wreath_gate(sc, z=0.0):
    """C: a standing wreath as the gate's ring: thick needles with berries and gold baubles, a red bow with two tails at the top, on an iced
    gingerbread plinth flanked by two candy-cane posts with their hooks turned outward."""
    R, th = 4.75, 1.5
    cy = 6.5
    for i in range(-14, 14):
        for j in range(-14, 14):
            x, y = i * V + 0.25, j * V + 0.25
            r = math.hypot(x, y)
            if R - th <= r <= R + 0.25:
                h = (abs(i) * 7 + j * 11) % 9
                col = NEEDLE[0] if h < 3 else NEEDLE[1] if h < 7 else NEEDLE[2]
                depth = 1.0 if r < R - 0.5 else 0.75
                sc.box(i * V, cy + j * V, z - depth, i * V + V, cy + j * V + V, z + depth, col)
                if r > R - 0.25 and (abs(i) + j) % 3 == 0:
                    sc.box(i * V, cy + j * V, z + depth, i * V + V, cy + j * V + V, z + depth + 0.25, NEEDLE[0])
    for k, a in enumerate(range(-80, 90, 24)):                                         # berries and baubles at mirrored angles
        for t in (math.radians(a), math.radians(180 - a)):
            x, y = (R - 0.75) * math.cos(t), (R - 0.75) * math.sin(t)
            col = BERRY if k % 2 else GOLD
            sz = 0.5 if col == BERRY else 1.0
            sc.box(math.floor(x / V) * V, cy + math.floor(y / V) * V, z + 1.0, math.floor(x / V) * V + sz, cy + math.floor(y / V) * V + sz, z + 1.5, col)
    # the bow at the top: loops, knot, tails
    for i in range(-8, 8):
        for j in range(0, 6):
            x, y = abs(i * V + 0.25), j * V + 0.25
            loop = math.hypot((x - 1.6) / 1.5, (y - 1.2) / 1.1)
            if 0.5 < loop <= 1.0:
                sc.box(i * V, cy + R - 0.75 + j * V, z + 1.0, i * V + V, cy + R - 0.75 + j * V + V, z + 1.75, RED if loop < 0.85 else RED_D)
    sc.box(-0.5, cy + R - 0.5, z + 1.0, 0.5, cy + R + 1.0, z + 2.0, RED_D)
    for j in range(0, 6):
        mirror_box(sc, 0.5 + j * 0.25, cy + R - 1.0 - j * 0.5, z + 1.5, 1.0 + j * 0.25, cy + R - 0.5 - j * 0.5, z + 2.0, RED)
    # the plinth
    sc.box(-4.0, 0, z - 1.75, 4.0, 1.0, z + 1.75, ginger, jitter=0.03)
    sc.box(-4.25, 1.0, z - 2.0, 4.25, 1.5, z + 2.0, ICING)
    for i in range(-8, 8):
        if i % 2 == 0:
            sc.box(i * V, 0.5, z + 1.75, i * V + V, 1.0, z + 2.0, ICING)
    # candy-cane posts, hooks turned outward
    stripe = lambda x, y, zz: RED if int((y + x) * 2) % 2 else ICING
    mirror_box(sc, 6.0, 0, z - 0.5, 7.0, 6.0, z + 0.5, stripe)
    mirror_box(sc, 6.0, 6.0, z - 0.5, 8.5, 7.0, z + 0.5, stripe)
    mirror_box(sc, 7.5, 5.0, z - 0.5, 8.5, 6.0, z + 0.5, stripe)
    # the veil fills the ring
    for i in range(-8, 8):
        for j in range(-8, 8):
            x, y = i * V + 0.25, j * V + 0.25
            if math.hypot(x, y) < R - th:
                sc.box(i * V, cy + j * V, z - 0.25, i * V + V, cy + j * V + V, z + 0.25, veil(x, y, z))


def main(out):
    panels = [("A  Gingerbread Arch", "an iced gingerbread-house front"), ("B  The Big Present", "a giant gift, opened at the front"),
              ("C  Wreath Gate", "a standing wreath on a gingerbread plinth")]
    fns = [gingerbread_arch, present_gate, wreath_gate]
    try:
        f = ImageFont.truetype("arialbd.ttf", 28)
        f2 = ImageFont.truetype("arial.ttf", 18)
    except OSError:
        f = f2 = ImageFont.load_default()
    imgs = []
    for (title, sub), fn in zip(panels, fns):
        random.seed(3)
        sc = Scene()
        plaza(sc)
        fn(sc, z=0.0)
        img = sc.render(size=(720, 760), scale=13, origin=(330, 650))
        wide = sc.render(size=(720, 720), scale=6.4, origin=(330, 560)).resize((200, 200))
        d = ImageDraw.Draw(img)
        d.rectangle([0, 0, img.width, 64], fill=(30, 36, 52))
        d.text((16, 6), title, fill=(255, 236, 180), font=f)
        d.text((18, 38), sub, fill=(200, 206, 224), font=f2)
        img.paste(wide, (img.width - 212, img.height - 212))
        d.rectangle([img.width - 213, img.height - 213, img.width - 11, img.height - 11], outline=(30, 36, 52), width=2)
        imgs.append(img)
    board = Image.new("RGB", (sum(i.width for i in imgs) + 20 * (len(imgs) + 1), imgs[0].height + 40), (24, 28, 40))
    x = 20
    for i in imgs:
        board.paste(i, (x, 20))
        x += i.width + 20
    board.save(out)
    print(out, board.size)


if __name__ == "__main__":
    main(sys.argv[1])
