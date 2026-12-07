// Season Keep: owner, 30 Nov 2026 (in-game review): "crane not properly connected and the roofs tips look horrid, do better. Maybe instead
// of an enormous blue roof we do a flat brown plank textured board that the crane rises up." A one-off geometry pass, already applied to
// season_keep.bbmodel; kept as the record. Then run disjoint.js, bake.js, export.js and zfight_check.py.
//
//  - The lid: the stepped blue roof becomes a plank board on the wall tops, notched round the four turrets (lifted a block, square corners
//    would pierce the hats), framed and battened in dark wood with gold corner plates. Two ropes rise from iron eyes at its ends at
//    45 degrees to a gold ring, and the crane's hook sits in the ring with its top at HOOK_TOP (keep y 32.6) as before, so the rope and the
//    mod are unchanged. The season gem is set in the board's middle (keep_lid_glow).
//  - The crane: the gin strut goes (it crossed the boom and read as a beam that missed the pivot). The boom's foot is clamped to a bigger
//    pivot knuckle, and its head into the head block, by gold cheek plates either side, so every join reads as bolted.
//  - The hats: the bent tips go. Each cone stops where it is still chunky and carries a gold collar and cup, and the crystal stands upright
//    in the cup over the turret's middle: CRYSTALS below, which SeasonChestModels.CRYSTALS and seed_parts.json's crystals must say.
(function () {
  const O = [8, 0, 8];
  const out = {};
  const topOf = name => Group.all.find(g => g.name === name);
  const cubesIn = g => { const a = []; g.forEachChild(c => a.push(c), Cube); return a; };
  const sub = (top, part) => top.children.find(g => g instanceof Group && g.name === part) || new Group({ name: part }).addTo(top).init();
  const add = (top, part, mat, lo, hi, rot) => {
    const d = { name: part + '|' + mat, from: lo.map((v, i) => v + O[i]), to: hi.map((v, i) => v + O[i]), box_uv: false };
    if (rot) { d.rotation = [0, 0, 0]; d.rotation['xyz'.indexOf(rot.axis)] = rot.angle; d.origin = rot.origin.map((v, i) => v + O[i]); }
    return new Cube(d).addTo(sub(top, part)).init();
  };

  // ---------------------------------------------------------------------------------------------------- the lid: a plank board
  const lid = topOf('keep_lid'), lidGlow = topOf('keep_lid_glow');
  for (const g of [lid, lidGlow]) { cubesIn(g).forEach(c => c.remove()); [...g.children].forEach(ch => ch instanceof Group && ch.remove()); }
  const Y0 = 15.7, Y1 = 16.9, T = 17.3;                  // the board's foot (on the wall tops' lip), its top, the battens' top
  const BX = 14.6, BZ = 10.6, N = 2.4;                   // half its size; the notch at each corner, round the turrets
  add(lid, 'board', 'wood', [-BX + N, Y0, -BZ], [BX - N, Y1, BZ]);
  add(lid, 'board', 'wood', [-BX, Y0, -BZ + N], [BX, Y1, BZ - N]);
  // the frame along its edges and three battens across, in dark wood
  add(lid, 'frame', 'wood_dk', [-BX + N, Y1, BZ - 0.9], [BX - N, T, BZ]);
  add(lid, 'frame', 'wood_dk', [-BX + N, Y1, -BZ], [BX - N, T, -BZ + 0.9]);
  add(lid, 'frame', 'wood_dk', [BX - 0.9, Y1, -BZ + N], [BX, T, BZ - N]);
  add(lid, 'frame', 'wood_dk', [-BX, Y1, -BZ + N], [-BX + 0.9, T, BZ - N]);
  for (const x of [-7, 7]) add(lid, 'frame', 'wood_dk', [x - 0.5, Y1, -BZ + 0.9], [x + 0.5, T, BZ - 0.9]);
  // gold plates on the notched corners, iron studs on the battens
  for (const sx of [-1, 1]) for (const sz of [-1, 1]) {
    const cx = sx * (BX - N), cz = sz * (BZ - N);
    add(lid, 'frame', 'gold', [cx - 0.8, T, cz - 0.8], [cx + 0.8, T + 0.25, cz + 0.8]);
  }
  for (const x of [-7, 7]) for (const z of [-6, 0, 6]) add(lid, 'frame', 'iron', [x - 0.25, T, z - 0.25], [x + 0.25, T + 0.2, z + 0.25]);
  // the bridle: iron eyes at the board's ends, two ropes at 45 degrees up to a gold ring, the hook in the ring
  const EX = 12.0, EY = 18.0, AY = EY + EX;              // eye (x, y), the ropes' apex at (0, 30)
  for (const sx of [-1, 1]) {
    add(lid, 'bridle', 'iron', [sx * EX - 0.45, T, -0.45], [sx * EX + 0.45, EY + 0.3, 0.45]);
    const L = Math.SQRT2 * EX, c = [sx * EX / 2, (EY + AY) / 2];
    add(lid, 'bridle', 'rope', [c[0] - 0.22, c[1] - L / 2, -0.22], [c[0] + 0.22, c[1] + L / 2, 0.22], { axis: 'z', angle: sx < 0 ? -45 : 45, origin: [c[0], c[1], 0] });
  }
  const HOOK_TOP = 32.6, R0 = AY - 0.6;                  // the ring, round the ropes' apex; the hook's top where the crane's rope meets it
  add(lid, 'ring', 'gold', [-1.1, R0, -0.35], [1.1, R0 + 0.4, 0.35]);
  add(lid, 'ring', 'gold', [-1.1, R0 + 0.4, -0.35], [-0.65, R0 + 1.9, 0.35]);
  add(lid, 'ring', 'gold', [0.65, R0 + 0.4, -0.35], [1.1, R0 + 1.9, 0.35]);
  add(lid, 'ring', 'gold', [-1.1, R0 + 1.9, -0.35], [1.1, R0 + 2.3, 0.35]);
  add(lid, 'ring', 'gold', [-0.25, R0 + 2.3, -0.35], [0.25, HOOK_TOP, 0.35]);        // the hook's shank, up to the rope
  add(lid, 'ring', 'gold', [0.25, R0 + 2.3, -0.35], [0.9, R0 + 2.6, 0.35]);          // its curl, through the ring
  // the season gem set in the board's middle, in a gold bezel
  add(lid, 'gem', 'gold', [-1.6, Y1, -1.6], [1.6, Y1 + 0.35, 1.6]);
  add(lidGlow, 'gem', 'gem_season', [-1.1, Y1 + 0.35, -1.1], [1.1, Y1 + 1.0, 1.1]);
  out.lid = cubesIn(lid).length + cubesIn(lidGlow).length + ' cubes';

  // ---------------------------------------------------------------------------------------------------- the crane's joints
  const crane = topOf('keep_crane');
  const strut = cubesIn(crane).filter(c => c.name.split('|')[0] === 'strut');
  strut.forEach(c => c.remove());
  const MX = -20.0, P0 = [MX, 36.6], P1 = [-1.6, 55.0];
  const Lb = Math.hypot(P1[0] - P0[0], P1[1] - P0[1]), d = [(P1[0] - P0[0]) / Lb, (P1[1] - P0[1]) / Lb];
  const at = s => [P0[0] + d[0] * s, P0[1] + d[1] * s];
  // a bigger knuckle round the pivot, and gold cheek plates either side of the boom's foot and head (turned with the boom)
  cubesIn(crane).filter(c => c.name === 'mast|gold' && c.to[1] - c.from[1] > 2).forEach(c => c.remove());
  add(crane, 'mast', 'gold', [MX - 1.8, 35.0, -1.25], [MX + 1.8, 38.4, 1.25]);
  for (const [s0, s1] of [[-0.8, 2.6], [Lb - 2.6, Lb + 0.4]]) {
    const c = at((s0 + s1) / 2), h = (s1 - s0) / 2;
    for (const z of [-1, 1]) add(crane, 'boom', 'gold', [c[0] - 1.75, c[1] - h, z > 0 ? 0.8 : -1.15], [c[0] + 1.75, c[1] + h, z > 0 ? 1.15 : -0.8], { axis: 'z', angle: -45, origin: [c[0], c[1], 0] });
  }
  // the head, rebuilt whole (the overlap fix had cut it up): a block wide enough to take the plates, the pulley under it (its underside at
  // PULLEY_Y = 54) and the pennant flying east
  cubesIn(crane).filter(c => c.name.split('|')[0] === 'head').forEach(c => c.remove());
  add(crane, 'head', 'gold', [-1.7, 54.6, -1.25], [1.7, 57.2, 1.25]);
  add(crane, 'head', 'gold', [-0.8, 54.0, -0.95], [0.8, 54.6, -0.55]);
  add(crane, 'head', 'gold', [-0.8, 54.0, 0.55], [0.8, 54.6, 0.95]);
  add(crane, 'head', 'iron', [-0.7, 54.2, -0.5], [0.7, 54.6, 0.5]);
  add(crane, 'head', 'wood_dk', [-0.25, 57.2, -0.25], [0.25, 61.0, 0.25]);
  add(crane, 'head', 'flag', [0.25, 59.0, -0.1], [2.95, 60.8, 0.1]);
  add(crane, 'head', 'flag', [2.95, 59.5, -0.1], [3.75, 60.3, 0.1]);
  add(crane, 'head', 'gold', [-0.4, 61.0, -0.4], [0.4, 61.6, 0.4]);
  out.crane = { strut_removed: strut.length };

  // ---------------------------------------------------------------------------------------------------- the hats' finials
  const TURRETS = { neutral: [-1, 1], rootvale: [1, 1], tideforge: [-1, -1], duskvale: [1, -1] };
  const NECK = 30.4, S = 1.15, CUP = 31.8;
  const blob = (cx, cz, r, y0, y1) => { const k = r * 0.5, c = r * 0.82;
    return [[cx - r, y0, cz - k, cx + r, y1, cz + k], [cx - k, y0, cz - r, cx + k, y1, cz + r], [cx - c, y0, cz - c, cx + c, y1, cz + c]]; };
  const body = topOf('keep_body');
  out.crystals = {};
  for (const [tower, [sx, sz]] of Object.entries(TURRETS)) {
    const part = 'hat_' + tower;
    for (const c of Cube.all.filter(c => c.name.split('|')[0] === part)) {
      if (c.from[1] - O[1] >= NECK - 1e-4) c.remove();
      else if (c.to[1] - O[1] > NECK + 1e-4) c.to[1] = NECK + O[1];
    }
    const cx = sx * 15, cz = sz * 11;
    for (const b of blob(cx, cz, 1.95, NECK, NECK + 0.7)) add(body, part, 'gold', b.slice(0, 3), b.slice(3));          // the collar
    for (const b of blob(cx, cz, 1.5, NECK + 0.7, CUP)) add(body, part, 'gold', b.slice(0, 3), b.slice(3));           // the cup
    // the crystal stands in the cup, sunk 0.3: its foot is 2.8 x S under its middle
    const centre = [cx, CUP - 0.3 + 2.8 * S, cz];
    out.crystals[tower] = centre.map(v => +v.toFixed(4));
    for (const state of ['on', 'off']) {
      const g = topOf(`crystal_${tower}_${state}`), cs = cubesIn(g);
      const girdle = cs.find(c => c.rotation.some(v => v !== 0));
      const mid = girdle.origin.map((v, i) => v - O[i]);
      const dv = centre.map((v, i) => v - mid[i]);
      for (const c of cs) for (let i = 0; i < 3; i++) { c.from[i] += dv[i]; c.to[i] += dv[i]; c.origin[i] += dv[i]; }
    }
  }
  Canvas.updateAll();
  return out;
})();
