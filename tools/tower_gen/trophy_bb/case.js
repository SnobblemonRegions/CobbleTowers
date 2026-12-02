// Records Hall trophy case: builds one tower's case as the Blockbench project trophy_case_<tower>, in that tower's stone and trim (owner,
// 1 Dec 2026: the trophies redone and "the case" with them).
//   eval(require('fs').readFileSync('<repo>/tools/tower_gen/trophy_bb/case.js', 'utf8'))('neutral')
//
// The case's frame, in 1/16 block: the origin is the alcove panel's face at floor level, mid-alcove; +z runs out into the hall, +x along
// the panel. Its footprint is the one the mod and trophy.json already use, so the trophies' feet, the medals and the hit zones stay put:
//   a base 120 x 48 x 3; three stepped tiers -- back (x +-58, z 0..14, top 64), middle (x +-56, z 14..30, top 32), front (x +-52, z 30..46,
//   top 16); a round pedestal 2 tall under each trophy (feet at x -36 / 0 / 36: y 34 z 22 on the middle tier, y 18 z 38 on the front); and
//   six medals hanging at x -40 + 16 i, z 7, their middles at y 73.5, from a rail over the back tier.
// Each tier is a stone body under a moulded cornice in the tower's trim, pilasters in front, a lit strip under the cornice's nose.
(function (tower) {
  const fs = require('fs');
  const ROOT = (window.TOWERS_REPO ? window.TOWERS_REPO.replace(/\\/g, '/').replace(/\/?$/, '/') : (() => { throw new Error('Set window.TOWERS_REPO to the repo root first (README.md)'); })()) + 'tools/tower_gen/trophy_bb/';
  const MATS = JSON.parse(fs.readFileSync(ROOT + 'seed_trophy.json', 'utf8')).materials;
  const O = [8, 0, 8];
  settings.deactivate_size_limit.set(true);
  newProject(Formats.java_block);
  Project.name = 'trophy_case_' + tower;
  const M = s => tower + '_case_' + s;
  const tops = {}, subs = {};
  const add = (part, mat, lo, hi) => {
    if (!MATS[mat]) throw new Error('no material ' + mat);
    const g0 = MATS[mat].glow ? 'case_glow' : 'case';
    if (!tops[g0]) tops[g0] = new Group({ name: g0 }).init();
    const k = g0 + '/' + part;
    const g = subs[k] || (subs[k] = new Group({ name: part }).addTo(tops[g0]).init());
    return new Cube({ name: part + '|' + mat, from: lo.map((v, i) => Math.min(v, hi[i]) + O[i]), to: hi.map((v, i) => Math.max(v, lo[i]) + O[i]), box_uv: false }).addTo(g).init();
  };
  const disc = (part, mat, cx, cz, r, y0, y1) => {
    for (const [hx, hz] of [[r, r * 0.5], [r * 0.5, r], [r * 0.82, r * 0.82]]) add(part, mat, [cx - hx, y0, cz - hz], [cx + hx, y1, cz + hz]);
  };
  const stone = M('base'), body = M('core'), panel = M('base2'), top = M('top'), trim = M('trim'), strip = M('strip');

  // ---- the base: a plinth course with a trim band, its front corners cut
  add('base', stone, [-60, 0, 0], [60, 3, 46.5]);
  add('base', stone, [-58.5, 0, 46.5], [58.5, 3, 48]);
  add('base', trim, [-58.8, 2.2, 45.5], [58.8, 3.2, 48.3]);                                   // a trim band round its front and flanks
  for (const s of [-1, 1]) add('base', trim, [s > 0 ? 58.6 : -60.3, 2.2, 0.1], [s > 0 ? 60.3 : -58.6, 3.2, 46.8]);

  // ---- the tiers: x half-width, z0, z1, top
  const TIERS = [[58, 0, 14, 64], [56, 14, 30, 32], [52, 30, 46, 16]];
  for (const [hw, z0, z1, h] of TIERS) {
    add('tier', body, [-hw, 3, z0], [hw, h - 3, z1]);
    add('tier', trim, [-hw - 0.6, h - 3, z0], [hw + 0.6, h - 2.2, z1 + 0.6]);                 // the cornice's trim band
    add('tier', top, [-hw - 1.2, h - 2.2, z0], [hw + 1.2, h, z1 + 1.2]);                       // its slab, overhanging
    add('tier', strip, [-hw + 3, h - 3.8, z1], [hw - 3, h - 3.2, z1 + 0.25]);                  // the lit strip under its nose
    // pilasters across the front, with plain panels between
    const n = Math.round(hw * 2 / 20);
    for (let i = 0; i <= n; i++) {
      const x = -hw + 1.6 + (hw * 2 - 3.2) * i / n;
      add('pilaster', panel, [x - 1.6, 3, z1], [x + 1.6, h - 3.8, z1 + 0.8]);
      add('pilaster', trim, [x - 2.0, 3, z1], [x + 2.0, 4.4, z1 + 1.1]);                     // its foot
      add('pilaster', trim, [x - 2.0, h - 5, z1], [x + 2.0, h - 3.8, z1 + 1.1]);               // its capital, under the strip
    }
    for (const s of [-1, 1]) {                                                                   // the tier's flanks: a pilaster on each corner
      const xa = s > 0 ? hw : -hw - 0.8, xb = s > 0 ? hw + 0.8 : -hw;
      add('pilaster', panel, [xa, 3, z0 + 1.6], [xb, h - 3.8, z1 - 1.6]);
    }
  }

  // ---- the pedestals under the trophies
  const SPOTS = [[-36, 32, 22], [0, 32, 22], [36, 32, 22], [-36, 16, 38], [0, 16, 38], [36, 16, 38]];
  for (const [x, y, z] of SPOTS) {
    disc('pedestal', trim, x, z, 6.6, y, y + 0.6);
    disc('pedestal', top, x, z, 6.0, y + 0.6, y + 2);
  }

  // ---- the medal rail over the back tier: a bar on two posts, each medal's ribbon hanging from a peg on it. The mod draws a medal at half
  // size round its middle (y 73.5, z 7): its ribbon (medals.js) runs up 6 units, so it ends at y 76.5, 0.25 either side of z 7.
  add('rail', trim, [-51, 76.4, 6.1], [51, 77.8, 7.9]);
  for (const s of [-1, 1]) {
    const x = s * 52;
    add('rail', top, [x - 2.2, 64, 4.8], [x + 2.2, 65.4, 9.2]);
    add('rail', trim, [x - 1, 65.4, 6], [x + 1, 78.4, 8]);
    add('rail', trim, [x - 1.6, 78.4, 5.4], [x + 1.6, 79.4, 8.6]);
    add('rail', top, [x - 0.9, 79.4, 6.1], [x + 0.9, 81, 7.9]);
  }
  for (let i = 0; i < 6; i++) {                                                                 // a peg for each ribbon, wider than it
    const x = -40 + 16 * i;
    add('rail', trim, [x - 1.1, 75.8, 6.5], [x + 1.1, 76.4, 7.5]);
  }
  Canvas.updateAll();
  return { tower, cubes: Cube.all.length };
})
