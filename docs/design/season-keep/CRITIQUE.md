# Season Keep: art-direction critique (30 Nov 2026)

Method: design review only. The `impeccable` critique's markup detector and usability heuristics don't apply to a 3D item model, so it's
judged as art direction against the owner's brief. Renders are in `blockbench/critique_*.png`. They come from Blockbench, not the game:
in-game light (the hall at level 12, glowing parts full bright) and mipmaps aren't shown.

## Verdict

A strong, characterful centrepiece. Palette, value structure, coins, wood, banners and the gate are at a high-effort level. Four elements
hold it back from reading as one consistent piece of hand-painted art:

- the crystals look camouflaged;
- the shingles read as bricks;
- the walls carry too many competing surface systems;
- from the door, the crane reads as a pole.

None needs a new direction. Each is a paint or proportion fix, and one is a layout choice for the owner.

## Scorecard (0–4)

| Area | Score | Note |
| --- | --- | --- |
| Silhouette and read | 3 | Four hats in tower colours with a central roof read instantly. From the door the crane flattens to a vertical pole. |
| Value structure | 3 | Clean three bands: dark plinth, light body, saturated roofs. The gate area loses it to busy linework. |
| Colour and palette | 4 | Hue-shifted ramps hold together. Tower colours carry the meaning. About 200 colours across the atlas. |
| Material rendering | 3 | Coins, wood and gold are excellent. Crystals 2, shingles 2, cobbles too fine. |
| Detail hierarchy | 2 | The gate should be the one busy place. Windows, quoins, chipped brick and courses compete with it all round. |
| Fidelity to the brief | 3 | Cartoon look, stacked coins, angled boom and single-bar windows are all met. The "smooth curved hats with floppy tips" are still stepped pyramids. |
| Technical fidelity | 4 | 0 z-fights, nothing passing through the banners, a steady 64 texels a block, baked shadow agrees with the geometry. In game is untested. |

## What works (keep these)

1. **The coin hoard.** Milled edges, a lit rim on every coin and a stamped star on each top coin. It reads as stacked coins, exactly as
   the owner asked, and it is the best-rendered thing on the model.
2. **Palette and value bands.** Dark plinth, cream body and jewel-toned roofs give a clear figure. The tower colours do the storytelling.
3. **The gatehouse door and banners.** Vertical planks with grain, gold straps and studs, and banner emblems with ink outlines all read at
   play distance.

## Priority issues

### 1. The crystals read as camouflage, not gems (highest: the brightest element, on every hat tip)

Each crystal is four stacked boxes, and every face of every box paints its own four-triangle facet pattern. The result is a patchwork of
about 24 small light and dark patches per crystal (`critique_crystals_close.png`).

**Fix:** shade crystals by which way a face looks, not by triangles inside it. Tops are bright, the face toward the viewer is mid, sides
and undersides are dark. Add one bevel highlight on the body's upper edges and a single glint per crystal. Consider a scale of 1.15
instead of 1.35: at 1.35 they sit on the hats like lollipops in the door view.

### 2. The hat and roof shingles read as brick courses

Rectangular tabs with flat ends, on stepped geometry, say "stacked brick pyramid" rather than "tiled witch hat"
(`critique_three_quarter.png`, `critique_hoard_close.png`). A row is only 4 texels tall, so the scalloped end can't round off enough to
register.

**Fix:** let the steps be the shingle rows and paint each row as a clean band: a lit lip, the body, and a soft shadow under it. Drop the
hard joints between tabs, or keep one soft rib every 2 units. Keep the gradient that lightens toward the tip. This is calmer, more
cartoon, and still clearly a roof.

### 3. The walls carry too many surface systems

Stain blotches, chipped-brick patches, carved courses with near-black mortar, quoins and facet edges all sit on the same cream surfaces.
They crowd round the windows and banners (`critique_gate_close.png`), and the merlon tops carry brown blotches that read as dirt. About 16%
of the atlas is near-ink.

**Fix:**
- no stains on top faces;
- mortar one step lighter;
- chipped brick only in two or three deliberate clusters per face (corners, under sills) instead of wherever the noise lands;
- leave the gate as the busiest area, so the eye goes there first.

### 4. From the door, the crane reads as a pole

The boom leans 45° toward the front, so from the main view (`critique_front_door_view.png`) it foreshortens into a vertical line with a
rope rising out of the roof. The derrick only reads from the sides and the back.

**Options:**
- (a) Turn the crane so the boom leans across the door view, with the mast beside the keep. That means moving a side window and the
  cabin, and updating `SeasonChestModels.WHEEL`.
- (b) Keep the layout and make the boom read from the front: a wider lattice, and the head pennant flying sideways.

This is the owner's call.

### 5. The plinth cobbles are too fine

Each cobble is about 1.6 units (6 texels) across. At hall distance that's gravel, close to the "fine, noisy stone" the owner rejected.

**Fix:** cobbles of 2.6 units, with fewer and softer gaps.

## Minor

- The turret bands' diamond pattern, clipped by the band's lip and foot, reads as rows of a "T" glyph. Draw whole diamonds or round studs.
- Gold side faces get the full 2-texel ink foot, so knobs, collars and rods look dark-bottomed. Give gold a 1-texel line and let its shine
  carry the form.
- The keystone gem is one flat box. It would read as a gem if it got the face-direction shading from issue 1.
- The bent hat tips are thin and jagged stacks under the big crystals. Fewer, larger bend steps would read as one floppy tip.
- The atlas packs 84% and is 335 KB. There's room to raise the gate and hoard to 6 texels a unit later if they need it.

## Not yet verified

- In-game lighting. The hall at level 12 dims the body while glowing parts stay full bright, so crystals and windows will pop more than
  in these renders.
- Mipmapping at hall distance. 1-texel ink lines at 64 texels a block may shimmer from across the room.
- The haul animation and the lid opening, live.

## Applied (30 Nov 2026, owner: "fix all")

| Issue | What changed | Where |
| --- | --- | --- |
| 1. Crystals as camouflage | Each face takes one tone by the way it faces, with a lit bevel and one glint. Set gems (the keystone, the crown) get the glint and a shaded far corner. Crystals shrink from 1.35× to 1.15× the generator's size, their feet staying put, so their centres drop 0.56 units. | `bake.js` facets, `proportions.js`, `SeasonChestModels.CRYSTALS` y 2.5352 → 2.5002, `seed_parts.json` |
| 2. Shingles as bricks | The steps are the rows: a lit lip, the body, a soft shadow under it, and a soft rib every 2 units. No hard tab joints. | `bake.js` shingles |
| 3. Busy walls | Tops have no stains. Mortar and quoin joints are one step off ink. Chipped brick appears only in clusters at a face's real corners and along its foot. | `bake.js` plaster, courses |
| 4. Crane reads as a pole | The crane is turned a quarter. The cabin stands beside the west wall on a cobble footing, with its window toward the door. The boom leans 45° east across the door's view. A gin strut at 22.5° braces it, since a backstay would cut through the west wall. The pennant flies east. The west window behind the cabin is gone. The wheel is on the cabin's outer face, mirrored. | `crane2.js`, `SeasonChestModels.WHEEL` → (-1.396875, 0.475, 0) |
| 5. Gravel cobbles | Cobbles are 2.6 units (3.0 on the lower step), with softer rims. | `bake.js` cobble |
| Minor | The bands carry round studs instead of clipped diamonds, gold gets a 1-texel ink foot, and the hat tips are three chunky bend steps to the same tip. | `bake.js`, `proportions.js` |

Checks after the fixes: 0 fighting pairs, and 0 near pairs with the roof closed or ajar (8 with it open, all coin wobble, accepted
before). The models stay inside the vanilla limits. `./gradlew build` passes, tests included. The atlas is 1024 × 1024, now 267 KB (was
335 KB); calmer paint compresses better.

Renders: `blockbench/after_*.png`, from the same cameras as `blockbench/critique_*.png`.

Still open:
- From the door, the boom's lower end passes behind the Neutral crystal. They don't touch in 3D, but their outlines cross.
- The Neutral crystal's yellow reads a little dull next to the others.
- Nothing is verified in game yet: light level 12 against the glowing parts, mipmaps at hall distance, and the haul animation with the
  wheel in its new place.

## In game (rig 2, 30 Nov 2026)

- **First deploy failed:** the Keep's body and hoard drew as the magenta-and-black missing-model cube. The client log said `Expected
  between 1 and 6 unique faces, got 0`. The z-fight fix had left 33 interior boxes with every face culled (5 in `keep_body`, 28 in
  `keep_hoard`), and vanilla refuses a whole model over one such element. Blockbench drew them as nothing, and no offline check tested
  the rule. Now `export.js` leaves faceless boxes out, and `zfight_check.py` runs a vanilla validity pass first: no faces, out of
  -16..32, or a bad rotation. Shot: `ingame/broken_angle.jpg`.
- **Second deploy:** no model errors in the client log, and the deployed jar matched the build byte for byte. Every part renders:
  body, hats, crystals, banners, roof, crane, rope, and the hoard with the roof lifted (`ingame/*.jpg`).
- **From the door,** the turned crane reads as an angled derrick over the roof, as intended.
- **From the keep's west side,** the mast and cabin stand in front, so from there the crane reads as a tower. That's the cost of making
  the door view read.
- **With the roof lifted 1 block,** the boom and strut clear every roof tier by at least 1.5 units (checked against the geometry).
- **Not seen yet:**
  - The winch wheel: the cabin is in place, but at the client's 1280 × 720 the wheel is too small to make out in `ingame/wheel.jpg`.
  - The haul in motion: the rope shortening and the wheel turning.
  - A real right-click opening the season screen.
  - A crystal changing from dull to lit.

## Owner's in-game review (30 Nov 2026)

> "crane not properly connected and the roofs tips look horrid, do better. Maybe instead of an enormous blue roof we do a flat brown plank
> textured board that the crane rises up."

Applied with `tools/tower_gen/season_keep/board.js`:

- **The lid** is now a plank board on the wall tops, notched round the turrets so its corners clear the hats when lifted. It has a dark
  frame and battens, gold corner plates and the season gem in a gold bezel. Two ropes run at 45° from iron eyes at its ends up to a gold
  ring, and the crane's hook sits in the ring with its top at `HOOK_TOP`, which is unchanged.
- **The crane:**
  - The gin strut is removed. It rose from the mast below the pivot and crossed the boom, so from most angles it read as a beam that
    missed the joint.
  - The boom's foot is clamped by gold cheek plates into a bigger pivot knuckle, and its head into a wider head block.
- **The hat tips:** the bent steps are gone. Each cone ends in a gold collar and cup, and the crystal stands upright over the turret's
  middle. `SeasonChestModels.CRYSTALS` is now (±0.9375, 2.17, ±0.6875).

Checks: no vanilla model problems, 0 fights, and 0 near pairs with the board down or ajar. The build and tests pass. The client log on
rig 2 shows no model errors. Shots: `ingame/board_*.jpg`.

## Board outline (30 Nov 2026)

> "maybe make the top board outlined properly with the roofs so it doesnt overlap during animations"

Applied with `tools/tower_gen/season_keep/board2.js`.

- **The outline:** the board steps round each hat's footprint, 0.25 clear. A brim is three overlapping boxes, so its footprint is an
  octagon reaching 9.3 units out on the diagonal.
- **The ledges:** fixed stone ledges on the turrets fill that footprint at the board's height, so the closed lid still covers the
  courtyard, with a 0.25 seam like a hatch.
- **The frame** follows every step of the outline.
- **The gatehouse:** the board's front and back edges moved to z ±10.4, clear of the gatehouse, which stands into the courtyard to 10.5.
- **The coins:** 24 coin pieces that reached up into the ledges were removed. They sat under the ledges, out of sight.
- **The lift is checked exactly,** both ways (moving parts into fixed ones and fixed into moving), every 0.5 units from closed to fully
  open, and nothing touches. Render: `blockbench/board_midlift.png`. In game: `ingame/outline_*.jpg`.
