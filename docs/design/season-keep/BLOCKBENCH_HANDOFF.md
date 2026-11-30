# Season Keep: Blockbench detailing handoff

For a Claude agent picking up the next pass on the Records Hall's Season Keep. The owner asked for "a handoff for another Claude agent for
Blockbench detailing" on 30 Nov 2026, after the Keep shipped from a Python generator. Your job is to take the Keep's models into Blockbench
and raise the detail and the cartoon finish beyond what the generator can do, without changing how the mod drives them.

## What the Keep is

The Season Chest in the Tower Hub's Records Hall (the "progress room") was replaced by the **Season Keep**: a small cartoon castle that holds
the season track. A player walks up, a cartoon crane behind it hauls the roof off by a rope and hook while its winch wheel turns, a hoard of
coin stacks shows inside, and the player's next reward floats over it. Right-click opens the season track screen (a 9 x 6 chest UI, unchanged).
Each corner turret wears a witch-hat roof in one tower's colour with that tower's crystal on the tip, lit once the player has cleared a full
cycle of that tower.

Owner decisions so far, in order: concept B "Four-Tower Keep" from a sheet of four ("needs a lot of hard work and attention to detail"),
then "It needs to look more cartoonish", then "The gold should look more like stacked coins", then "a cartoonish crane open the lid".

## What the owner has rejected (do not bring these back)

- Fine, noisy stone texture and thin details: they read as realistic, not cartoon.
- Arrow loops or windows with a cross bar: rows of them read as crosses. Windows have one upright bar.
- A crane made of a straight post, a horizontal beam and a hanging rope: it reads as a gallows. Keep the angled boom.
- A smooth gold slab for treasure: it must read as stacked coins (a stripe per coin, a coin face on top).

## Where everything is

Repository `SnobblemonRegions/CobbleTowers` (local checkout `L:\Claude2\MinecraftProjects\_integration\towers-p59`).

| What | Path |
| --- | --- |
| Generator (geometry, paint, export) | `tools/tower_gen/season_keep_export.py` |
| Preview renderer (samples the real atlas, Minecraft face shading) | `tools/tower_gen/keep_preview.py` |
| Models | `src/main/resources/assets/cobbletowers/models/season_chest/keep_*.json`, `crystal_<tower>_on/_off.json` |
| Atlas (32 x 32 per material) | `src/main/resources/assets/cobbletowers/textures/item/season_keep.png` |
| Model registration and placement constants | `src/main/java/com/cobbletowers/hub/SeasonChestModels.java` |
| Per-player displays and animation | `src/main/java/com/cobbletowers/hub/RecordsHall.java` (class `View`, method `chest`) |
| Where the Keep stands in the hall | `src/main/resources/data/cobbletowers/cobbletowers/hub/tower_hub.json`, `records.chest` / `chest_facing` |
| Floor mark and screen icons (not part of this pass) | `tools/tower_gen/season_chest_export.py`, `inlay.json`, `locked.json`, `claimed.json` |

## The contract the mod relies on (keep it, or change the Java with it)

Every model is a vanilla item model shown on a Polymer item display (`ItemDisplayContext.NONE`), registered as paper with custom model data.

- **Frame.** Units are 1/16 block. The Keep's foot is the middle of its underside, +z is its front (toward the hall door), y is up. The
  display's origin is the model's point (8, 8, 8).
- **Coordinate limit.** Every element must stay inside -16..32 on every axis. That is why the Keep is drawn shifted and the crane is split.
- **Element rotation.** One axis per element, angles in 22.5 degree steps only (vanilla rule).
- **Models and where their displays sit** (blocks above the foot unless stated). The names must not change; the Java asks for them by name.

| Model | Shift applied (units) | Display at | Lit how | Moves how |
| --- | --- | --- | --- | --- |
| `keep_body` | (8, -16, 8) | foot + 1.5 | hall light (12) | still |
| `keep_body_glow` | (8, -16, 8) | foot + 1.5 | full bright | still (windows, lanterns, gems) |
| `keep_lid`, `keep_lid_glow` | (8, -16, 8) | foot + 1.5 | hall / full | translated up: 0, 0.09 (reward waiting), 1.0 (player near) |
| `keep_hoard` | (8, -16, 8) | foot + 1.5 | full bright | shown only while the lid is up |
| `keep_crane_lo` | (8, -18, 8) | foot + 1.625 | hall | still; crane geometry below y 44 |
| `keep_crane_hi` | (8, -60, 8) | foot + 4.25 | hall | still; crane geometry from y 44 up |
| `keep_crane_wheel` | centred | (0.2125, 0.475, -0.9875) | hall | turned about its own x axis in 100 degree steps |
| `keep_crane_rope` | centred | (0, 3.375, 0), the pulley's underside | hall | scaled in y to the hook: 3.375 - 2.0375 - lift |
| `crystal_<tower>_on` / `_off` | centred | `SeasonChestModels.CRYSTALS` (on the hat tips) | full / hall | the lit one spins about y |

- **The rope** is one block long hanging down from its origin (top at model y 8, bottom at y -8, x and z centred). The mod stretches it, so
  keep any texture on it vertically forgiving.
- **The hook** sits on the lid, on the crown gem, and its top is at keep y 32.6 (`HOOK_TOP` 2.0375 blocks). The pulley's underside is at keep y
  54 (`PULLEY_Y` 3.375). If either moves, update both constants in `SeasonChestModels` and the exporter.
- **The wheel** is drawn in the y-z plane (thin in x) and turns about x. It sits on the winch cabin's +x side.
- **The crystals** sit on each turret's bent hat tip: turrets at (+-15, +-11) units, front left Neutral, front right Rootvale, back left
  Tideforge, back right Duskvale. The tips bend outward, so `CRYSTALS` is (+-1.0462, 2.5352, +-0.7962) blocks. If the hats change, the
  exporter prints the new values; copy them into `SeasonChestModels.CRYSTALS`.
- **Full-bright parts** go in the `_glow` models (and the hoard). Anything else is lit at the hall's level.

## How the generator works today (and its limits, which are your opportunity)

`season_keep_export.py` builds every part from boxes, paints one 32 x 32 tile per material, packs them into `season_keep.png`, and maps each
face's texels from its coordinates (texel = coordinate mod 16, times two). Boxes are cut on the 16-unit grid so faces never cross a tile.
That keeps brick and shingle rows lined up, but it means:

- **No per-face art.** Every face of a material shows the same tile, so there are no proper cartoon ink outlines around a face, no
  painted door planks that end at the door's edge, no per-tower emblems on the banners.
- **Stepped silhouettes.** Cones, the boom and the backstay rope are staircases of boxes.
- **Rotated parts** (crystal girdles, hoard gems) are kept whole and texture from their own corner (`rot = ("own", origin)` for faces that need
  a painted coin face centred). An earlier bug put other materials' colours on them in game; the preview did not show it.

Blockbench fixes the first point directly (per-face UV and painting) and makes the second much easier to hand-shape.

## Suggested approach

1. Load each `keep_*.json` and `crystal_*.json` into Blockbench as a Java Item model with `season_keep.png` (or start fresh textures; see 3).
2. Save the Blockbench projects as `.bbmodel` next to the generator, for example `tools/tower_gen/season_keep/*.bbmodel`, and from then on treat
   them as the source for the models you take over. Keep `season_keep_export.py` for anything you do not take over, and stop it writing the
   models you now own (or it will overwrite your work on the next run). Say which in its docstring.
3. Textures: per-face UV lets you give each part its own painted region. You may split the atlas (for example `season_keep_body.png`,
   `season_keep_crane.png`), as long as each model's `textures` points at its file and they stay under `textures/item/`.
4. Keep the cartoon style the owner approved: chunky, saturated, three clean tones plus an ink line, no texture noise. Ideas worth doing:
   ink outlines on every face edge; rounder turrets and smooth curved hats with the floppy tips; a plank door with iron studs that stop at the
   frame; tower emblems on each banner; a proper lattice boom with diagonal braces; a rope that reads as rope; coins with a stamped face and a
   milled edge; a small wobble on the coin stacks.
5. Mind element counts: `keep_body` is about 450 elements today. Detail where the eye goes (the front, the hats, the crane head, the hoard).

## How to check your work

- Preview without the game: `py -3.12 tools/tower_gen/keep_preview.py out.png` renders the generator's geometry, not Blockbench's. For
  Blockbench models, use Blockbench's own render, then check in game.
- Build: `./gradlew build -x test --offline` (Gradle wrapper in the repo). Run the tests with `./gradlew test --offline`. The pre-push hook
  runs CI locally and needs the pinned CobbleRaids in Maven Local.
- In game: the test rig is "rig 2" at `C:\CobbleRigSSD` (game port 25715, RCON 25716; password in its `server.properties`). Scripts live in
  `L:\Claude2\MinecraftProjects\_integration\rig2_scripts`:
  - `deploy_both.sh` stops the rig, copies the built Towers jar (and the GUI server jar), and starts it again. It refuses to copy while the
    server runs; never copy jars over a running server.
  - `relaunch_pilots.sh` brings the two test clients back in after a restart (they must rejoin to load the new resource pack).
  - `chest_shots.py <tag>` and `chest_detail.py <tag>` move TestPilot4 (spectator) round the Keep and take F2 screenshots into
    `rig2_scripts/chest/`. The hall turns the Keep with JOML `rotateY`, so its front is (sin f, cos f) for `chest_facing` f, not Minecraft's yaw.
    The lid only opens within 4.5 blocks of the Keep, measured in 3D.

## Rules from the owner that apply to you

- Use the `impeccable` skill for any design work.
- Test only with TestPilot3 and TestPilot4. Never drive TestPilot2 (the owner's account).
- Take in-game screenshots with F2 through the rig scripts only. Never capture the full desktop.
- Ask before restarting rig 2 if anyone other than the test pilots is online (`list` over RCON).
- Commit, push or open a PR only when the owner asks. Never hand the owner code to write.
- The owner often follows on Remote Control: end each turn with a short standalone summary and a question with its choices.

## Not yet verified (carry these into your testing)

- A real right-click on the Keep opening the season screen (synthetic clicks do not reach the game client).
- The haul animation watched live: the rope shortening in step with the roof and the wheel turning.
- A crystal changing from dull to lit (the test pilots had already cleared every tower).
