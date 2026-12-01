"""Seed for the Gate Altars' Blockbench projects (owner, 30 Nov 2026: "redesign high quality altars using blockbench"; scope: a new look on
the same working parts, so no Java changes).

Dumps each tower's altar from gate_altar.py uncut, in the altar's frame (1/16 block from its floor centre, +z its front toward the hub's
fountain), grouped as the mod asks for the models (body, body_glow, focus, focus_glow), with each material's pattern mapped to a kind
season_keep/bake.js paints. The working parts the mod draws on its own (the seven Threat runes, the four ready strips) and the choice
plates' place on the front face go in as reference only, so the redesign is built round them; export_altar.js never writes them.

    py -3.12 tools/tower_gen/gate_altar_bb/seed_altar.py
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
import gate_altar as GA  # noqa: E402

ROOT = HERE.parents[2]
LAYOUT = json.loads((ROOT / "src/main/resources/data/cobbletowers/cobbletowers/hub/altar.json").read_text())
OUT = HERE / "seed_altar.json"
TOWERS = ("neutral", "tideforge", "duskvale", "rootvale")
# the generator's patterns, as the kinds bake.js paints
KIND = {"brick": "courses", "polished": "polished", "fluted": "fluted", "metal": "gold", "stone": "cobble", "moss": "moss",
        "wood": "wood", "crystal": "crystal", "glow": "glow"}


def main() -> int:
    out = {"materials": {}, "towers": {}, "layout": {
        "body_up": LAYOUT["body_up"], "runes": LAYOUT["runes"], "ready": LAYOUT["ready"], "plates": {"x": 0.66, "y": 0.93, "z": 1.22},
        "focus": {t: LAYOUT[t]["focus"] for t in TOWERS}}}
    for tower in TOWERS:
        a = GA.build(tower)
        groups = {"body": [], "body_glow": [], "focus": [], "focus_glow": [], "ref": []}
        for e in a.elements:
            m = a.materials[e.mat]
            key = f"{tower}_{e.mat}" if e.mat in GA.THEMES[tower] or e.mat in GA.FOCUS[tower] else e.mat
            out["materials"][key] = {"kind": KIND.get(m["kind"], "polished"), "rgb": m["rgb"], "glow": bool(m.get("glow"))}
            el = {"part": e.tag or e.mat, "material": key, "from": [round(v, 4) for v in e.lo], "to": [round(v, 4) for v in e.hi]}
            if e.tag.startswith(("rune", "ready")):
                groups["ref"].append(el)                       # drawn by the mod from the common models: reference only
            elif e.tag in ("first", "best"):
                continue                                       # the vote crystals are not drawn (owner, 24 Nov 2026)
            elif e.tag == "focus":
                groups["focus_glow" if m.get("glow") else "focus"].append(el)
            else:
                groups["body_glow" if m.get("glow") else "body"].append(el)
        for name, mm in {**GA.THEMES[tower], **GA.FOCUS[tower]}.items():   # every material of the tower, used by the old altar or not
            out["materials"].setdefault(f"{tower}_{name}", {"kind": KIND.get(mm["kind"], "polished"), "rgb": mm["rgb"], "glow": bool(mm.get("glow"))})
        out["towers"][tower] = groups
        print(tower, {k: len(v) for k, v in groups.items()})
    out["materials"]["tideforge_accent"]["kind"] = "polished"   # coral, not cobbles
    out["materials"]["duskvale_focus"]["kind"] = "flat"          # the black moon stays flat: a polished highlight read as a face
    out["materials"]["rootvale_root"] = {"kind": "fluted", "rgb": "#5a3a22", "glow": False}   # bark: upright grooves
    out["materials"]["neutral_focus_glow"]["rgb"] = "#ffd65a"   # the sun's heart: a warm glowing gold, not cream
    out["materials"]["dial_line"] = {"kind": "gold", "rgb": "#c9971f", "glow": False}   # the sundial's engraving (bake.js polished)
    OUT.write_text(json.dumps(out, indent=1))
    print("->", OUT)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
