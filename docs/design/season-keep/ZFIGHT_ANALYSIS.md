# Season Keep: z-fighting and overlapping layers

Analysis of the shipped models after the hand-painted Blockbench pass (30 Nov 2026). The tool is
`tools/tower_gen/season_keep/zfight_check.py`. It places every exported model where the mod displays it, in all three roof states, and compares
every visible face against every other.

## Why it matters now

The generator builds round things (turrets, hat steps, the roof's tiers, coins) as **three overlapping boxes that share their top and
bottom**. The old atlas was a world-aligned tile, so two coplanar faces showed identical pixels and the fight could not be seen. The
hand-painted bake gives every face its own picture (rims, ink lines, baked shadow), so where two faces share a plane the GPU alternates
between two different images. That is the torn, diagonal moiré in `blockbench/zfight_roof_closeup_before.png`, and it shimmers as the camera moves.

## Results

| State | Visible faces | Fighting pairs | Near pairs (< 0.05 u) | Faces ≥ 80% hidden |
| --- | --- | --- | --- | --- |
| Roof closed | 2,781 | 478 | 17 | 614 |
| Roof ajar (0.09 blocks) | 2,781 | 478 | 17 | 614 |
| Roof open, hoard shown | 4,450 | 860 | 362 | 1,274 |

The ajar lift doesn't create or clear any coplanar contacts between the roof and the walls.

### Fights, by what causes them (roof closed unless stated)

| Cause | Pairs | Overlap area (u²) | Seen? |
| --- | --- | --- | --- |
| **Blue roof**: each tier is three boxes sharing a top | 39 | 6,053 | Yes. The largest flat tops on the Keep, seen from above. |
| **Witch hats**: every step is three boxes (×4 hats) | 4 × 55 | 4 × 1,582 | Yes. Every step's top ring. |
| **Coin hoard**: each coin run and face is three boxes (open) | 265 + 114 | 1,288 | Yes, whenever the roof is up. |
| **Turret foot and lip** rings (×4) | 4 × 9 | 4 × 646 | Yes. The foot ledge at eye level. |
| **Wall skirt against the turret feet**: same top (y 6.2) and same outer face (z ±14.2, x ±18.2) | 20 | ~700 | Yes. Where each wall meets a turret. |
| Merlons on neighbouring wall runs share a face (z ±12.1 / 14.4, y 18.7) | 10 | 23 | Up close. |
| Crane boom braces: level and plumb braces have the same side planes (x ±0.3) at every joint | 32 | 10.5 | Small squares at the joints. |
| Hanging rope passes through a brace with the same side planes (x ±0.3) | 2 | 2 | Small. |
| Winch wheel: rim pieces and spokes share x ±0.3 | 16 | 0.4 | Small, and turning. |
| Roof crown: ring and hook parts share planes | 14 | 1.5 | Small. |
| Window bar against glass (body against body_glow), on their undersides | 12 | 0.2 | No. Undersides at eye level. |

### Near pairs (offsets too small for depth precision at range)

The depth buffer resolves about 0.02 units at 32 blocks and finer up close, so these hold near the Keep and shimmer from across the hall.

- Window glass sits only 0.05 proud of its surround (6 pairs).
- The backstay rope passes 0.02 from the boom's braces (6 pairs).
- Coin faces are 0.04 thick on their stacks (343 pairs, open only; only seen within 4.5 blocks, where the lid opens).
- Wheel parts are offset by 0.05 (5 pairs).

### Overlapping layers (overdraw and wasted atlas)

614 visible faces (1,274 with the hoard) are at least 80% inside another element: inner faces of the hat and roof blobs, the turret feet
and bands, and coins inside their own stacks. They are drawn every frame and each takes a full patch of the atlas. Faces that were wholly
hidden were already dropped by the seed; these are the partly hidden ones.

## Recommended fix

1. **Re-partition overlapping boxes of the same part and material into disjoint boxes** (a Blockbench script over the project). A three-box
   round becomes five boxes that touch but never overlap, and faces left inside are culled. That clears the roof, hats, coins and turret
   rings: over 95% of the fighting area, and most of the hidden layers.
2. **Teach the bake about seams**: draw rims and ink only on silhouette edges, not where two pieces of one surface meet. Otherwise step 1
   trades flicker for lines.
3. **Nudge the cross-part contacts**: pull the wall skirt in 0.1 and drop its top 0.1 under the turret foot.
4. **Separate thin members**: plumb braces 0.1 thinner than level ones; wheel spokes thinner than the rim; the window bar starting below
   the glass; the hanging rope and backstay thinner than the braces.
5. **Widen near offsets**: glass 0.1 proud, coin faces 0.1 thick.
6. **Re-run `zfight_check.py`**. The target is 0 fights and no near pairs except the coins.

Element counts rise by roughly 150 in the body and 200 in the hoard. Everything stays inside the vanilla limits.

## Result (applied 30 Nov 2026)

`tools/tower_gen/season_keep/disjoint.js` did steps 1, 3, 4 and 5 and `bake.js` gained step 2. The script is idempotent: a second run leaves the
geometry unchanged.

| State | Fighting pairs | Near pairs | Faces ≥ 80% hidden |
| --- | --- | --- | --- |
| Roof closed | 478 → **0** | 17 → **0** | 614 → 273 |
| Roof ajar | 478 → **0** | 17 → **0** | 614 → 272 |
| Roof open | 860 → **0** | 362 → **8** | 1,274 → 550 |

- The 8 near pairs left are wobble between neighbouring coin stacks, 0.003 to 0.013 apart. Coins only show within 4.5 blocks, where depth
  precision is about 0.0005 units, so they hold.
- The hidden faces left are only partly covered (steps of the hat under the step above, the roof tiers' inner sides), so they must stay.
- 181 overlapping clusters became disjoint boxes: 906 → 1,402 elements in the project. The heaviest models are `keep_body` (611) and
  `keep_hoard` (590).
- Buried layers no longer take atlas space: the atlas fell from 1024 × 2048 (518 KB) to 1024 × 1024 (335 KB).
- Same camera before and after: `blockbench/zfight_roof_closeup_before.png`, `blockbench/zfight_roof_closeup_after.png`.

After any geometry edit, run `disjoint.js`, then `bake.js` and `export.js`, then `zfight_check.py`.

## Banners (fixed 30 Nov 2026)

The z-fight check only finds faces in the same plane. The banners had a different fault: their volumes passed through other parts. Each
banner hung on the turret face that also carries a window, with its cloth 0.1 off the wall:

- the gold rod (y 9.4–10) ran through the window's sill (y 9.0–9.6) and surround;
- the lower cloth was sunk in the turret's foot ring, which stands 0.8 out from the wall.

`tools/tower_gen/season_keep/banners.js` rebuilt all four. The rod and knobs now sit under the sill (y 8.2–8.8) and reach past the ledge.
The cloth hangs 0.05 in front of the foot ring, the emblem panel is 4 × 3.4 with a gold hem along its foot, and the pennant's tip hangs
free over the lower plinth. Nothing else now intersects a banner. Before and after: `blockbench/banner_neutral_before.png`,
`blockbench/banner_neutral_after.png`, `blockbench/banner_duskvale_after.png`.

The body still has 303 solid overlaps between different materials, all deliberate: turret bodies run into the walls, the foot, lip and
band rings wrap the turrets, window glass and bars sit in their surrounds, and the door and plates sit in the gatehouse. Their inner faces
are hidden. The banners were the one case of a thin decoration buried in a thicker ledge.
