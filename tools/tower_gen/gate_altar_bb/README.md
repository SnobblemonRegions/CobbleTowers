# Gate Altars in Blockbench

The owner asked on 30 Nov 2026 to "redesign high quality altars using blockbench". This is a new look on the same working parts, so the
Java is untouched. Each tower's own altar models come from a Blockbench project here:

| Tower | Altar | Focus |
| --- | --- | --- |
| Neutral | Sun Altar: marble, gold, a sundial engraved under the runes | a gold sun with a glowing heart and 15 rays |
| Tideforge | Tide Altar: teal stone, silver trim, coral on the dais | a water orb in a sea-glass ring |
| Duskvale | Eclipse Altar: dark stone, violet trim, amethyst on the dais | a black moon on a violet corona |
| Rootvale | Root Altar: wood, moss, bark roots down the pedestal | a glowing seed cupped in four leaves |

The mod asks for `altar/<tower>/body`, `body_glow`, `focus` and `focus_glow` (`AltarModels`). These now use their own baked texture,
`textures/item/altar/<tower>_bb.png`. The tower's old atlas, `<tower>.png`, stays: the mode boards still use it. The shared runes, ready
strips and mode tiles are unchanged, and `altar_export.py` still writes them. It leaves these four models alone unless passed
`--overwrite-blockbench-models`.

## What the design must keep

These parts are fixed by the mod and `altar.json`, in units of 1/16 block from the altar's floor centre, with +z toward the hub's fountain:

- **Footprint:** within ±24, where the click zone is ±1.6 blocks.
- **Runes:** the seven Threat runes sit on a 12.5 ring on the table top at y 17.5.
- **Ready strips:** the four strips lie on the dais's lower rim at y 3.
- **Choice plates:** the FIRST FLOOR and BEST plates float at z 19.5, y 14.9, x ±10.6, in front of the table.
- **Focus:** it sits on its pivot (y 29; Tideforge 28; Rootvale 25.5), turns a quarter every 2 s and bobs from −0.3 to +1. The stand stays
  below its lowest reach.
- **No vote crystals:** they are deliberately not drawn (owner, 24 Nov 2026). The corbels mark the First floor and Best flanks instead.

Each project has a `ref` group holding the runes and strips where the mod draws them. It is never painted or exported.

## Scripts (run in Blockbench through the MCP or the dev console)

```js
window.TOWERS_REPO = 'C:/path/to/checkout/';   // once per Blockbench session: this checkout's root (the scripts read and write under it)
eval(require('fs').readFileSync(TOWERS_REPO + 'tools/tower_gen/gate_altar_bb/pipeline.js', 'utf8'))('neutral')
```

| Script | What it does |
| --- | --- |
| `seed_altar.py` (Python) | Writes `seed_altar.json`: every tower's materials (mapped to the painter's kinds), the reference runes and strips, and the fixed positions above. |
| `altar.js` | Builds one tower's altar from scratch as `gate_altar_<tower>`. All four share one skeleton; each adds its own stone, pieces and focus. A glowing material goes to the `_glow` model by itself. |
| `altar_config.js` | Points the Season Keep's painter and overlap fix (`../season_keep/bake.js`, `disjoint.js`) at the altar: its seed, its texture and which groups shade which. |
| `export_altar.js` | Writes the tower's four models and its texture. It refuses anything vanilla would reject: no faces, outside −16..32, or a bad turn. |
| `pipeline.js` | All of the above for one tower in one call (async; the result lands in `window.__altar[tower]`), and saves the `.bbmodel`. |

The four `.bbmodel` files are the result of the pipeline, not hand-edited, so change `altar.js` and rerun rather than editing them.
