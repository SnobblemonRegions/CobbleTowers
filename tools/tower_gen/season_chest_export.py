"""Exports the Records Hall's floor ring mark and the season screen's two icons (owner, 23 Nov 2026). The chest itself became the Season Keep
on 30 Nov 2026 and is drawn by season_keep_export.py.

Frames, in 1/16 block: inlay is a flat mark, centred on itself; its point (8, 8, 8) is its display's origin. Written:
  models/season_chest/inlay.json, locked.json, claimed.json
  textures/item/season_chest.png (the inlay's atlas), season_chest_locked.png, season_chest_claimed.png

    python tools/tower_gen/season_chest_export.py
"""
from __future__ import annotations

from pathlib import Path

import gate_altar as GA
from altar_export import Atlas, element, model, write

ROOT = Path(__file__).resolve().parents[2]
MODELS = ROOT / "src/main/resources/assets/cobbletowers/models/season_chest"
TEXTURE = ROOT / "src/main/resources/assets/cobbletowers/textures/item/season_chest.png"
M = GA.mat

CENTRE = (8, 8, 8)


def inlay() -> list[tuple]:
    """A tier mark lit in the floor: an eight-point star of gold."""
    y0, y1 = -0.1, 0.1
    return [((-6, y0, -1), (6, y1, 1), "mark"), ((-1, y0, -6), (1, y1, 6), "mark"), ((-3, y0, -3), (3, y1, 3), "mark"),
            ((-4, y0, -0.5), (4, y1, 0.5), "mark_hot"), ((-0.5, y0, -4), (0.5, y1, 4), "mark_hot"), ((-1.6, y0, -1.6), (1.6, y1, 1.6), "mark_hot")]


def main() -> int:
    mats = {
        "wood": M("wood", "#4a2f1c"), "lid": M("wood", "#5a3a22"), "band": M("metal", "#e0b23a"), "foot": M("metal", "#b8902c"),
        "inside": M("polished", "#140e0a"), "crest": M("crystal", "#ffd75a", glow=True),
        "light": M("glow", "#fff1c0", glow=True),
        "mark": M("glow", "#e0b23a", glow=True), "mark_hot": M("glow", "#fff1c0", glow=True),
    }
    atlas = Atlas(mats, "season_chest")
    TEXTURE.parent.mkdir(parents=True, exist_ok=True)
    atlas.img.save(TEXTURE)
    tex = "cobbletowers:item/season_chest"
    for name, build in (("inlay", inlay),):
        els = [x for lo, hi, mat in build() for x in element(lo, hi, mat, atlas, CENTRE, mat)]
        write(MODELS / f"{name}.json", model(els, tex))
    for name, rows, pal in (("locked", LOCKED, LOCKED_PAL), ("claimed", CLAIMED, CLAIMED_PAL)):
        icon(rows, pal).save(TEXTURE.parent / f"season_chest_{name}.png")
        write(MODELS / f"{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"cobbletowers:item/season_chest_{name}"}})
    print("season chest models written to", MODELS)
    return 0


# ---- the screen's two icons, drawn pixel by pixel: a tier still ahead (a dark tile with a gold padlock) and one claimed (a green medal with a
# check). The screen's background is empty slots, so the path reads as a line of icons.

LOCKED = (
    "................",
    ".oooooooooooooo.",
    "ohhhhhhhhhhhhhso",
    "ohdddddgggdddsso",
    "ohddddGdddgddsso",
    "ohddddGdddgddsso",
    "ohddddGdddgddsso",
    "ohdddYYYYYYYddso",
    "ohdddYyyyyyYddso",
    "ohdddYyykyyYddso",
    "ohdddYyykyyYddso",
    "ohdddYyyyyyYddso",
    "ohdddbbbbbbbddso",
    "ohdddddddddddsso",
    "osssssssssssssso",
    ".oooooooooooooo.",
)
LOCKED_PAL = {"o": "#0e0d12", "h": "#4a4656", "d": "#2c2935", "s": "#1b1922", "g": "#8f8a96", "G": "#c9c4d0", "Y": "#b88a2e",
              "y": "#e8c05a", "b": "#7a5a1e", "k": "#1a120a"}

CLAIMED = (
    "................",
    ".....oooooo.....",
    "...ooRRRRRRoo...",
    "..oRRggggggRro..",
    "..oRgggggggwRo..",
    ".oRggggggggwWro.",
    ".oRgggggggWWgro.",
    ".oRgWggggWWggro.",
    ".oRgWWggWWgggro.",
    ".oRggWWWWggggro.",
    ".oRgggWWgggggro.",
    "..oRgggggggGro..",
    "..orRGGGGGGrro..",
    "...oorrrrrroo...",
    ".....oooooo.....",
    "................",
)
CLAIMED_PAL = {"o": "#10140e", "R": "#f2c744", "r": "#9a7420", "g": "#3f9a4a", "G": "#2a6e33", "w": "#d8ffd8", "W": "#f4fff0"}


def icon(rows, pal) -> "Image.Image":
    from PIL import Image
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        assert len(row) == 16, (y, row)
        for x, ch in enumerate(row):
            if ch != ".":
                h = pal[ch]
                img.putpixel((x, y), (int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16), 255))
    return img


if __name__ == "__main__":
    raise SystemExit(main())
