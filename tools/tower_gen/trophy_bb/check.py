"""Checks the Records Hall trophies, cases and medals as shipped: what a vanilla client would refuse to load, and faces that fight (two
coplanar faces overlapping) inside each trophy with its glow part, inside each medal, and across each case's chunks put back together.
Reuses the Season Keep's checker (season_keep/zfight_check.py).

    py -3.12 tools/tower_gen/trophy_bb/check.py
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "season_keep"))
import zfight_check as Z  # noqa: E402

ROOT = HERE.parents[2]
MODELS = ROOT / "src/main/resources/assets/cobbletowers/models/trophy"
LAYOUT = json.loads((ROOT / "src/main/resources/data/cobbletowers/cobbletowers/hub/trophy.json").read_text())
TOWERS = ("neutral", "tideforge", "duskvale", "rootvale")
FAMILIES = ("depth", "flawless", "speed", "solo", "challenger", "score")
TIERS = ("stone", "bronze", "silver", "gold", "ascended")


def vanilla(folder: Path) -> list[str]:
    Z.MODELS = folder
    return Z.vanilla_problems()


def faces(folder: Path, names, place=lambda p: tuple(p)):
    Z.MODELS = folder
    out = []
    for n in names:
        if (folder / f"{n}.json").exists():
            out += Z.load(n, place)
    return out


def fights_of(faces) -> list:
    """Coplanar overlapping pairs, leaving out any pair with a face pressed against a solid (never seen)."""
    f, _, buried = Z.analyse(faces)
    hidden = {id(x) for x in buried}
    return [p for p in f if id(p[0]) not in hidden and id(p[1]) not in hidden]


def main() -> int:
    bad = []
    for d in [MODELS / t for t in TOWERS] + [MODELS / "common"]:
        bad += [f"{d.name}/{p}" for p in vanilla(d)]
    fights = 0
    for tower in TOWERS:
        d = MODELS / tower
        for fam in FAMILIES:
            for t in TIERS:
                if not (d / f"{fam}_{t}.json").exists():
                    bad.append(f"{tower}/{fam}_{t}: missing")
                    continue
                f = fights_of(faces(d, [f"{fam}_{t}", f"{fam}_{t}_glow"]))
                if f:
                    print(f"  {tower}/{fam}_{t}: {len(f)} fighting pairs")
                fights += len(f)
        glow = set(LAYOUT["glow"][tower])
        for p in d.glob("*_glow.json"):
            if not p.name.startswith("case") and p.stem[:-5] not in glow:
                bad.append(f"{tower}/{p.name}: not in trophy.json's glow list")
        case = []
        for name, x, y, z, _ in LAYOUT["case"][tower]:
            case += faces(d, [name], lambda p, c=(x, y, z): tuple(p[i] - 8 + c[i] * 16 for i in range(3)))
        f = fights_of(case)
        if f:
            print(f"  {tower} case: {len(f)} fighting pairs")
        fights += len(f)
    for m in ("medal_a", "medal_b", "medal_dark", "pool"):
        f = fights_of(faces(MODELS / "common", [m]))
        fights += len(f)
    for p in bad[:30]:
        print("  " + p)
    print(f"trophies: {len(bad)} vanilla problems, {fights} fighting face pairs")
    return 1 if bad or fights else 0


if __name__ == "__main__":
    raise SystemExit(main())
