"""Delibird's Santa texture: the base 128x64 on top, the hat's box-UV islands painted in the new bottom half (128x128)."""
import random, sys
from PIL import Image
base = Image.open(sys.argv[1]).convert("RGBA")
img = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
img.paste(base, (0, 0))
px = img.load()
rnd = random.Random(25)
# (name, uv u, uv v, w, h, d, kind)
HAT = [("brim", 0, 64, 10, 2, 10, "fur"), ("tier1", 40, 64, 8, 3, 8, "red"), ("tier2", 72, 64, 6, 3, 6, "red"),
       ("tier3", 96, 64, 4, 3, 4, "red"), ("tip", 112, 64, 2, 2, 2, "red"), ("pom", 0, 78, 3, 3, 3, "fur")]
RED = [(224, 58, 52), (196, 40, 40), (160, 28, 34), (122, 20, 28)]       # light top to deep shade
FUR = [(255, 255, 255), (238, 240, 244), (214, 218, 226), (186, 192, 204)]
def shade(kind, t, noise=True):
    pal = RED if kind == "red" else FUR
    i = min(len(pal) - 1, max(0, int(t * (len(pal) - 0.01))))
    c = pal[i]
    if noise and rnd.random() < (0.22 if kind == "fur" else 0.12):
        c = pal[min(len(pal) - 1, i + 1)]
    return c + (255,)
def rect(x0, y0, w, h, kind, top_t, bottom_t):
    for y in range(h):
        t = top_t + (bottom_t - top_t) * (y / max(1, h - 1))
        for x in range(w):
            px[x0 + x, y0 + y] = shade(kind, t)
for name, u, v, w, h, d, kind in HAT:
    rect(u + d, v, w, d, kind, 0.0, 0.15)                  # top face: brightest
    rect(u + d + w, v, w, d, kind, 0.85, 1.0)              # bottom face: darkest
    rect(u, v + d, d, h, kind, 0.3, 0.75)                  # east side
    rect(u + d, v + d, w, h, kind, 0.2, 0.65)              # north (front)
    rect(u + d + w, v + d, d, h, kind, 0.35, 0.8)          # west side
    rect(u + 2 * d + w, v + d, w, h, kind, 0.45, 0.9)      # south (back)
img.save(sys.argv[2])
print("wrote", sys.argv[2])
