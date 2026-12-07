#!/usr/bin/env python3
"""Tinselpeak: the Christmas event tower (P60), a re-skin of the Hollow's Eve tower (hollow_tower.py) with the same walkable layout.

    python tools/halloween_tower/tinsel_tower.py            # build, validate, re-skin, check for Halloween leftovers, write the .schem, .npz, layout
    python tools/halloween_tower/tinsel_tower.py --check    # build, validate and check only

Same footprint, floors, gates, doors, chambers and lane stubs as Hollow's Eve, so the christmas floor definitions (copied from halloween) and
their anchors stay valid: only blocks change. Every block of the finished tower is mapped through SKIN, from the Halloween palette to a
gingerbread lodge (mud brick gingerbread, snow-block and calcite icing, spruce and dark oak timber, berry red, pine green, gold, warm froglight).
Pumpkins become wrapped presents, jack-o'-lanterns warm lamps, cobwebs are taken out, soul lanterns are plain lanterns.

The finished palette is checked against stray_check.FOREIGN (nothing from Halloween may survive) and against SKIN itself (a Halloween block the
map forgot fails the build), and the walkable checks run again on the re-skinned tower. Rules from the design doc: no ice of any kind and no
powder snow on a walking surface (nothing here maps to ice), no cross shapes (the layout has none; the map adds no geometry).

This is the first look for the owner: a concept to approve before it replaces the Hollow's Eve stand-in in the floor files.
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE.parent / "tower_gen"))
import hollow_tower as H  # noqa: E402

# Halloween block -> Tinselpeak block. Properties (facing, half, axis, ...) are kept when the new block has them: stairs stay stairs, slabs
# slabs, walls walls. A name not in here and not in KEEP fails the build, so a new Halloween block can never slip through.
SKIN = {
    # the masonry: gingerbread
    "polished_blackstone_bricks": "mud_bricks",
    "polished_blackstone_brick_stairs": "mud_brick_stairs",
    "polished_blackstone_brick_slab": "mud_brick_slab",
    "polished_blackstone_brick_wall": "mud_brick_wall",
    "cracked_polished_blackstone_bricks": "packed_mud",
    "polished_blackstone": "packed_mud",
    "blackstone": "dark_oak_planks",
    "chiseled_polished_blackstone": "calcite",               # icing on the trim
    "gilded_blackstone": "gold_block",
    "obsidian": "stripped_dark_oak_wood",
    "crying_obsidian": "red_terracotta",                     # berry-red trim where Halloween glowed violet
    "red_nether_bricks": "red_terracotta",
    "bone_block": "snow_block",
    "amethyst_block": "snow_block",
    "amethyst_cluster": "air",
    # colour: purple and orange to berry red, pine green, white and gold
    "purple_concrete": "red_concrete",
    "purple_terracotta": "green_terracotta",
    # the pennants: Halloween's carry a jack-o'-lantern face in orange wool; the face takes the pennant's own red so it vanishes (any
    # two-colour mark there reads as an X or a cross), and the black fringe turns gold
    "purple_wool": "red_wool",
    "purple_carpet": "red_carpet",
    "purple_stained_glass": "light_blue_stained_glass",
    "magenta_stained_glass": "red_stained_glass",
    "orange_stained_glass": "yellow_stained_glass",
    "orange_wool": "red_wool",                               # only the pennant faces use it: the same red as the pennant
    "orange_concrete": "white_concrete",
    "black_wool": "yellow_wool",
    "black_concrete": "spruce_planks",
    # props and light
    "pumpkin": "red_wool",                                   # a wrapped present where a pumpkin sat
    "jack_o_lantern": "ochre_froglight",                     # warm lamps
    "soul_lantern": "lantern",
    "shroomlight": "ochre_froglight",                        # the ceiling strips: warm yellow, not the orange that reads as lava
    "cobweb": "air",
    "deepslate_bricks": "mud_bricks",                         # the outer walls: one gingerbread lodge, inside and out
}
# Blocks the Halloween tower shares with Tinselpeak unchanged.
KEEP = {"air", "chain", "iron_bars", "water", "lantern", "tuff", "deepslate_tiles", "cobbled_deepslate",
        "spruce_slab", "spruce_planks", "dark_oak_planks", "ladder", "candle", "anvil", "smithing_table", "grindstone", "magma_block", "lava_cauldron",
        "cauldron", "iron_block", "hay_block", "bookshelf", "gold_block", "lodestone", "prismarine_bricks", "dark_prismarine", "sea_lantern",
        "lily_pad", "white_wool", "red_wool", "white_concrete", "pearlescent_froglight", "ochre_froglight"}


def base(name: str) -> str:
    return name.split("[")[0].removeprefix("minecraft:")


def reskin(name: str) -> str:
    b = base(name)
    if b in KEEP:
        return name
    if b not in SKIN:
        raise KeyError(f"no Tinselpeak block for {name}: add it to SKIN or KEEP")
    target = SKIN[b]
    props = name[len("minecraft:" + b):] if name.startswith("minecraft:") else name[len(b):]
    if target == "air":
        return "minecraft:air"
    # a lit candle stays lit; a full block taking a stair's place drops the stair's properties
    keeps_props = any(target.endswith(s) for s in ("_stairs", "_slab", "_wall")) or target in ("lantern",)
    return "minecraft:" + target + (props if keeps_props else "")


def banner_marks(t) -> int:
    """The arena banners carry an orange plus (a diamond of five blocks) on purple cloth: a cross, which the owner bans. Before the re-skin, its
    arms take the cloth's colour and its middle becomes one gold block, a bauble on a red banner. Found by shape, not by place: an orange
    concrete block whose four neighbours in the wall plane are orange concrete too, with purple wool beside the arms."""
    names = list(t.palette)
    # a palette may hold one block under more than one index (the exterior merges grids), so match every index of a name
    orange = np.isin(t.grid, [i for i, n in enumerate(names) if n == "minecraft:orange_concrete"])
    cloth = np.isin(t.grid, [i for i, n in enumerate(names) if n == "minecraft:purple_wool"])
    if not orange.any() or not cloth.any():
        return 0
    w = names.index("minecraft:purple_wool")
    if "minecraft:gold_block" not in names:
        t.palette.append("minecraft:gold_block")
    gold = list(t.palette).index("minecraft:gold_block")
    g, sx, sy, sz = t.grid, *t.grid.shape
    inside = lambda a, b, c: 0 <= a < sx and 0 <= b < sy and 0 <= c < sz
    found = 0
    for x, y, z in zip(*np.nonzero(orange)):
        for dx, dz in ((1, 0), (0, 1)):                     # the wall plane: x-y or z-y
            arms = [(x + dx, y, z + dz), (x - dx, y, z - dz), (x, y + 1, z), (x, y - 1, z)]
            if all(inside(a, b, c) and orange[a, b, c] for a, b, c in arms) and inside(x, y + 2, z) and cloth[x, y + 2, z]:
                for a, b, c in arms:
                    g[a, b, c] = w
                    orange[a, b, c] = False
                g[x, y, z] = gold
                orange[x, y, z] = False
                found += 1
                break
    return found


def apply(t) -> None:
    """Re-skins a built tower in place: one pass over the palette; equal results share an index."""
    new_names = [reskin(n) for n in t.palette]
    index: dict[str, int] = {}
    remap = np.zeros(len(new_names), dtype=t.grid.dtype)
    palette: list[str] = []
    for i, n in enumerate(new_names):
        if n not in index:
            index[n] = len(palette)
            palette.append(n)
        remap[i] = index[n]
    t.grid[:] = remap[t.grid]
    t.palette[:] = palette
    if hasattr(t, "index"):
        t.index = dict(index)


def leftovers(palette: list[str]) -> list[str]:
    from stray_check import FOREIGN
    return [n for n in palette if any(f in n for f in FOREIGN)]


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--bare", action="store_true", help="the building alone, no outside (quick looks at the rooms)")
    parser.add_argument("--out", type=Path, default=Path("validation/schematics"))
    args = parser.parse_args()
    import tinsel_build as TB
    t = H.build()
    problems = H.validate(t)
    marks = banner_marks(t)
    try:
        apply(t)
    except KeyError as missing:
        problems.append(str(missing))
        marks = 0
    TB.build_all(t)
    problems += [f"Tinselpeak rooms: {p}" for p in H.validate(t) + TB.ice_underfoot(t)]
    final, offset = t, (0, 0, 0)
    if not args.bare:
        import tinsel_exterior as TE
        final = TE.assemble(t)
        TE.dress(final)
        problems += [f"after the exterior: {p}" for p in H.validate(TE.building_view(final))]
        final, offset = TE.crop(final)
    problems += [f"Halloween leftover: {n}" for n in leftovers(final.palette)]
    if not problems and marks == 0:
        problems.append("no arena banner plus found to repaint: the banner shape changed, check banner_marks()")
    print(f"tinsel tower: {final.grid.shape[0]}x{final.grid.shape[1]}x{final.grid.shape[2]}, {int(np.count_nonzero(final.grid))} blocks, "
          f"{len(final.palette)} block states, {marks} banner marks repainted")
    for p in problems:
        print("FAIL", p)
    if problems:
        return 1
    print("validation: PASS (the Hollow's Eve walk with Tinselpeak's rooms; no Halloween block left; no ice underfoot)")
    if args.check:
        return 0
    stem = "tinsel_tower_bare" if args.bare else "tinsel_tower"
    count = H.write_schem(final, args.out / f"{stem}.schem") if not args.bare else 0
    np.savez_compressed(args.out / f"{stem}.npz", grid=final.grid, palette=np.array(final.palette, dtype=object))
    if not args.bare:
        layout_json = {str(k): TE.shift(H.layout(k), offset) for k in range(1, H.FLOORS + 1)}
        (args.out / "tinsel_tower.layout.json").write_text(json.dumps(layout_json, indent=2) + "\n")
        print(f"wrote {args.out / 'tinsel_tower.schem'} ({count} blocks), tinsel_tower.npz and tinsel_tower.layout.json (offset {offset})")
    else:
        print(f"wrote {args.out / (stem + '.npz')}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
