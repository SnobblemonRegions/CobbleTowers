# Records Hall trophies in Blockbench

The owner asked on 1 Dec 2026 for "a high quality redesign of each trophy. They look out of place right now". He chose:

- **One shape per family, built up by tier.** Each tier keeps the family's shape and adds to it.
- **The case redone with the trophies.**

They are painted with the Season Keep's painter (`../season_keep/bake.js`) and overlap fix (`../season_keep/disjoint.js`), so they match
the Keep and the Gate Altars. The Java is untouched: the models keep their names, every trophy stands on the same foot, and the case keeps
its footprint, its trophy spots, its medal spots and its hit zones.

## The trophies

Six families, one per achievement ladder. Each trophy stands about 11 wide and 15 to 27 tall in model units.

| Family | Ladder | Shape |
| --- | --- | --- |
| `depth` | deepest floor | a round keep: a door, slit windows, battlements, a cone roof |
| `flawless` | flawless clears | a brilliant-cut gem held in claws on a stem |
| `speed` | fastest clear | an hourglass: two caps on four turned posts, sand run into the lower bulb |
| `solo` | solo clears | a pointed banner bearing the tower's emblem, hung from a crossbar |
| `challenger` | modifiers held | two swords crossed behind a round shield |
| `score` | high score | a two-handled loving cup |

Each tier adds to the one below:

| Tier | Material | Added |
| --- | --- | --- |
| stone | carved grey stone | a stepped stone plinth |
| bronze | bronze | a banded plinth: a metal foot and cap round a dark band |
| silver | silver | gems set in the band (and in the cup's band and the shield's boss) |
| gold | gold, with ruby gems | laurel sprays on the plinth's flanks, plus a crown or finial on top |
| ascended | pale gold | its heart glows in the tower's light, with a glowing halo over it (the `_glow` model) |

Each tower colours the banner, the enamel, the glow and the halo. The mod spins each trophy about its foot, so every one is modelled to
read from all round.

## The case and the medals

**The case** (`case.js`) is three stepped tiers in the tower's own stone. Each tier is a fluted body under a moulded cornice in the tower's
trim, with pilasters across its front and a lit strip under the cornice's nose. Every trophy stands on a round pedestal. The medals hang by
their ribbons from a rail on two posts over the back tier.

**The medals and the light pool** (`medals.js`) are shared by every tower. Each medal is a gold disc with a silver face and a star boss, on
a striped ribbon. The dark medal is a medal not yet earned.

## Scripts

Run them in Blockbench, through the MCP or the dev console:

```js
window.TOWERS_REPO = 'C:/path/to/checkout/';   // once per Blockbench session: this checkout's root (the scripts read and write under it)
eval(require('fs').readFileSync(TOWERS_REPO + 'tools/tower_gen/trophy_bb/pipeline.js', 'utf8'))('neutral')
eval(require('fs').readFileSync(TOWERS_REPO + 'tools/tower_gen/trophy_bb/pipeline_case.js', 'utf8'))('neutral')   // or 'medals'
```

| Script | What it does |
| --- | --- |
| `seed_trophy.py` (Python) | Writes `seed_trophy.json`: every material, per tower, as the kinds `bake.js` paints. |
| `trophy.js` | Builds one tower's 30 trophies, laid out in a grid with a row per tier and a column per family. |
| `export_trophy.js` | Writes `trophy/<tower>/<family>_<tier>(_glow)` with the foot at (8, −4, 8), and the texture `textures/item/trophy/<tower>_bb.png`. It also rewrites the tower's `glow` list in `trophy.json`. |
| `case.js`, `medals.js` | Build a tower's case, or the shared medals and pool. |
| `export_case.js` | Writes the case, cut into 48-unit chunks as before, with each piece keeping its share of the baked faces. It updates `trophy.json`'s `case` list and writes the texture `<tower>_case_bb.png`. With `'medals'`, it writes `common/medal_*` and `pool` instead, with the texture `common_bb.png`. |
| `pipeline.js`, `pipeline_case.js` | Run all of the above for one tower, or for the medals, in one call, and save the `.bbmodel`. |
| `check.py` (Python) | Checks what was shipped: anything vanilla would refuse to load, and coplanar faces that fight. |

The exporters refuse anything vanilla would reject: an element with no faces, outside −16..32, or a bad turn.

The `.bbmodel` files are output from the pipeline, so change the scripts and rerun them rather than editing the files by hand.

`../trophy_export.py`, the old generator, refuses to run unless passed `--overwrite-blockbench-models`.
