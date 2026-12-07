"""Seed for the Records Hall trophies' Blockbench projects (owner, 1 Dec 2026: "a high quality redesign of each trophy. They look out of
place right now"; chosen: one look per family, each tier adding to it -- stone plain, bronze a banded plinth, silver set gems, gold a laurel
and a crown, ascended a glowing halo -- and the case repainted to match).

Writes seed_trophy.json: every material the trophies and the case use, per tower, as the kinds season_keep/bake.js paints. Keys are
"<tower>_<name>"; trophy.js and case.js ask for them by name.

    py -3.12 tools/tower_gen/trophy_bb/seed_trophy.py
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
import gate_altar as GA  # noqa: E402

OUT = HERE / "seed_trophy.json"
TOWERS = ("neutral", "tideforge", "duskvale", "rootvale")
KIND = {"brick": "courses", "polished": "polished", "fluted": "fluted", "metal": "gold", "stone": "cobble", "moss": "moss",
        "wood": "wood", "crystal": "crystal", "glow": "glow"}
GLOW = {"neutral": "#ffd65a", "tideforge": "#46b4ff", "duskvale": "#c08af0", "rootvale": "#86de5e"}       # each tower's light
ENAMEL = {"neutral": "#c23a30", "tideforge": "#2a78c8", "duskvale": "#7a3fc0", "rootvale": "#3f8a34"}     # its colour on cloth and enamel
TIER_METAL = {"bronze": "#c47a3a", "silver": "#d2d8e2", "gold": "#f0c23c", "ascended": "#fbe7a6"}
GEM = {"stone": "#a7a4b4", "bronze": "#f0a050", "silver": "#bfe0ff", "gold": "#e8394e"}                  # a ruby: a yellow gem in gold claws read as one lump


def mat(kind, rgb, glow=False):
    return {"kind": kind, "rgb": rgb, "glow": glow}


def main() -> int:
    mats = {}
    for tower in TOWERS:
        m = {"t_stone": mat("polished", "#a19eaa"),                     # carved grey stone: light enough to read, never a dark lump
             "t_stone_dk": mat("polished", "#7c7987"),
             "ebony": mat("polished", "#3b3040"),                       # the plinth's band, the well of a cup, a door
             "blade": mat("gold", "#e3e8ee"), "blade_stone": mat("polished", "#b9b6c2"),
             "sand": mat("polished", "#ecd08a"), "glass": mat("window", "#cfe6ee"),
             "linen": mat("cloth", "#d9ccaa"), "cloth": mat("cloth", ENAMEL[tower]), "enamel": mat("polished", ENAMEL[tower]),
             "gem_glow": mat("crystal", GLOW[tower], True), "glow": mat("glow", GLOW[tower], True), "halo": mat("glow", GLOW[tower], True),
             "sand_glow": mat("glow", "#ffe7a0", True)}
        for t, rgb in TIER_METAL.items():
            m["t_" + t] = mat("gold", rgb)
        for t, rgb in GEM.items():
            m["gem_" + t] = mat("crystal", rgb)
        for k, v in GA.THEMES[tower].items():                           # the case's stone and trim, as the altars paint them
            m["case_" + k] = mat(KIND.get(v["kind"], "polished"), v["rgb"], bool(v.get("glow")))
        m["case_strip"] = mat("glow", GLOW[tower], True)
        for k, v in m.items():
            mats[f"{tower}_{k}"] = v
    mats.update({"common_gold": mat("gold", "#f0c23c"), "common_silver": mat("gold", "#d2d8e2"), "common_dark": mat("polished", "#2a2530"),
                 "common_dark_rim": mat("polished", "#3a3442"), "common_ribbon_a": mat("cloth", "#b8362e"),
                 "common_ribbon_b": mat("cloth", "#2f5fae"), "common_ribbon_dark": mat("cloth", "#231f29"),
                 "common_pool": mat("glow", "#fff1c0", True)})              # the medals and the light pool, shared by every tower
    OUT.write_text(json.dumps({"materials": mats}, indent=1))
    print(len(mats), "materials ->", OUT)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
