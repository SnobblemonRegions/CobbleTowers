# Season Keep in Blockbench

`season_keep.bbmodel` is the source for the Season Keep's 21 item models and their atlas, `textures/item/season_keep.png`. The handoff is in
`docs/design/season-keep/BLOCKBENCH_HANDOFF.md`.

The project holds the whole keep assembled in its own frame, moved by (8, 0, 8). Each top group is one model the mod asks for by name, and
each cube is named `<part>|<material>`. `keep_hoard` and the `crystal_*_off` groups are hidden so the closed keep reads cleanly. Show them
to work on them.

## Scripts (run in Blockbench through the MCP or the dev console)

```js
window.TOWERS_REPO = 'C:/path/to/checkout/';   // once per Blockbench session: this checkout's root (the scripts read and write under it)
eval(require('fs').readFileSync(TOWERS_REPO + 'tools/tower_gen/season_keep/<script>.js', 'utf8'))
```

| Script | When | What it does |
| --- | --- | --- |
| `bake.js` | after any change to geometry or a paint rule | Gives every visible face its own patch of the atlas, 4 texels per unit with a 1-texel extruded border. Paints each material as a hand-painted shader in the keep's own coordinates (cobbles, carved courses, quoins, chipped plaster showing brick, shingle rows, planks, toon gold, crystal facets, stamped coins). Shades through seven-tone ramps that hold chroma and shift hue, bakes ambient occlusion from the real geometry in two steps, and adds the cartoon outline and the banner emblems. Takes about 25 s (the seam tests). It is async: it returns a promise. |
| `export.js` | after `bake.js` | Writes every model into `models/season_chest/` in the frame the mod shows it in, cuts the crane at y 44 into `keep_crane_lo` / `_hi`, and writes the atlas. It writes nothing if an element leaves -16..32 or turns by other than a 22.5° step on one axis. |
| `disjoint.js` | after any geometry edit, before `bake.js` | Clears z-fighting. It re-splits overlapping boxes of one material into touching, non-overlapping ones, moves the few contacts between materials apart, and hides fully covered faces. Rerunning it changes nothing. |
| `zfight_check.py` (Python) | after `export.js` | Checks the shipped models in all three roof states for coplanar fights, near-coplanar pairs and buried faces. The target is 0 fights. |
| `build.js` | only to start over | Builds a fresh project from `seed_parts.json` (made by `seed_parts.py` from the old generator's geometry). |
| `crane.js` | superseded | The first crane rebuild (boom leaning toward the door). Replaced by `crane2.js`; don't run it. |
| `crane2.js` | already applied | The record of the crane as it stands: a cabin beside the west wall, a 45° lattice boom across the door's view and a gin strut. Running it again rebuilds the crane and resets the wheel. |
| `board.js` | already applied | The record of the owner's in-game review: the blue roof replaced by a plank board lid on a two-rope bridle, the crane's strut removed and its boom clamped to the pivot and head, and the bent hat tips replaced by gold finials with upright crystals. It moves the crystals (see its header). |
| `board2.js` | already applied | The board's outline stepped round the hats' footprints, with fixed stone ledges on the turrets. Rerunning it rebuilds the board and ledges and keeps the bridle, ring and gem. |
| `banners.js`, `proportions.js` | already applied | Records of the banner rebuild and of the hat tips and crystal size. Each changes positions the Java reads; see their headers. |

`bake.js` repaints the whole atlas each run, so paint by changing its rules rather than by hand on the texture.

## Contract

The pulley's underside (keep y 54) and the hook top (32.6, now on the board's bridle ring) are where the generator put them. The wheel
(`crane2.js`) and the crystals (`board.js`, over each turret's middle) have moved, and `SeasonChestModels.WHEEL` and `CRYSTALS` say where. If a part moves, update the constants in `seed_parts.json`'s `constants` and in `SeasonChestModels`
together.
