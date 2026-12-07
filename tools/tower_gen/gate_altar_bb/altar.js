// Gate Altars: builds one tower's altar as the Blockbench project gate_altar_<tower> (owner, 30 Nov 2026: "redesign high quality altars using
// blockbench"; a new look on the same working parts, so no Java changes).
//   eval(require('fs').readFileSync('<repo>/tools/tower_gen/gate_altar_bb/altar.js', 'utf8'))('tideforge')
// Then altar_config.js, ../season_keep/disjoint.js, ../season_keep/bake.js and export_altar.js (see README.md).
//
// Every altar shares one skeleton: a carved dais whose lower rim carries the four ready strips (y 3), a step with a trim band, a pedestal
// (foot, shaft, collar, four pilasters, a medallion front and back), corbels under the table's First floor (left) and Best (right) flanks,
// the table (top at y 17.5, where the seven Threat runes sit on a 12.5 ring), its rim, and a stand low enough that the focus clears it at
// every turn and bob (it turns a quarter every two seconds and bobs -0.3..+1 unit). The choice plates float at z 19.5, y 14.9, x +-10.6, in
// front of the table. Each tower dresses it in its own stone and adds its own pieces and focus. A glowing material goes to the _glow model.
(function (tower) {
  const fs = require('fs');
  const ROOT = (window.TOWERS_REPO ? window.TOWERS_REPO.replace(/\\/g, '/').replace(/\/?$/, '/') : (() => { throw new Error('Set window.TOWERS_REPO to the repo root first (README.md)'); })()) + 'tools/tower_gen/gate_altar_bb/';
  const seed = JSON.parse(fs.readFileSync(ROOT + 'seed_altar.json', 'utf8'));
  const MATS = seed.materials;
  const O = [8, 0, 8];
  settings.deactivate_size_limit.set(true);
  newProject(Formats.java_block);
  Project.name = 'gate_altar_' + tower;
  const tops = {};
  for (const name of ['body', 'body_glow', 'focus', 'focus_glow', 'ref']) tops[name] = new Group({ name }).init();
  const subs = {};
  const add = (top, part, mat, lo, hi, rot) => {
    if (!MATS[mat]) throw new Error('no material ' + mat);
    if (top !== 'ref' && MATS[mat].glow) top = top.replace(/_glow$/, '') + '_glow';
    const k = top + '/' + part;
    const g = subs[k] || (subs[k] = new Group({ name: part }).addTo(tops[top]).init());
    const d = { name: part + '|' + mat, from: lo.map((v, i) => Math.min(v, hi[i]) + O[i]), to: hi.map((v, i) => Math.max(v, lo[i]) + O[i]), box_uv: false };
    if (rot) { d.rotation = [0, 0, 0]; d.rotation['xyz'.indexOf(rot.axis)] = rot.angle; d.origin = rot.origin.map((v, i) => v + O[i]); }
    return new Cube(d).addTo(g).init();
  };
  const rounded = (top, part, mat, x0, x1, z0, z1, y0, y1, cut) => {
    add(top, part, mat, [x0 + cut, y0, z0], [x1 - cut, y1, z1]);
    add(top, part, mat, [x0, y0, z0 + cut], [x1, y1, z1 - cut]);
    add(top, part, mat, [x0 + cut * 0.4, y0, z0 + cut * 0.4], [x1 - cut * 0.4, y1, z1 - cut * 0.4]);
  };
  const blobXZ = (top, part, mat, cx, cz, r, y0, y1) => {      // a round column (a long box each way and a square between)
    for (const [hx, hz] of [[r, r * 0.5], [r * 0.5, r], [r * 0.82, r * 0.82]]) add(top, part, mat, [cx - hx, y0, cz - hz], [cx + hx, y1, cz + hz]);
  };
  const corners = f => { for (const sx of [-1, 1]) for (const sz of [-1, 1]) f(sx, sz); };
  const m = s => tower + '_' + s;
  const T = {                                                    // each tower's stone, trim and pieces
    neutral: { dais: m('base'), step: m('base2'), piece: m('base2'), shaft: m('core'), trim: m('trim'), top: m('top'), table: 'dial' },
    tideforge: { dais: m('base'), step: m('base2'), piece: m('base2'), shaft: m('core'), trim: m('trim'), top: m('top'), table: 'table' },
    duskvale: { dais: m('base'), step: m('base2'), piece: m('base2'), shaft: m('core'), trim: m('trim'), top: m('top'), table: 'table' },
    rootvale: { dais: m('base'), step: m('base2'), piece: m('trim'), shaft: m('core'), trim: m('trim'), top: m('top'), table: 'table' },
  }[tower];

  // ---- the skeleton
  rounded('body', 'dais', T.dais, -24, 24, -24, 24, 0, 3, 3);
  rounded('body', 'step', T.step, -21, 21, -21, 21, 3, 6, 2.5);
  rounded('body', 'step', T.trim, -21.3, 21.3, -21.3, 21.3, 4.6, 5.4, 2.6);
  rounded('body', 'pedestal', T.piece, -14, 14, -14, 14, 6, 7.5, 2);
  rounded('body', 'pedestal', T.shaft, -11, 11, -11, 11, 7.5, 12.5, 1.5);
  rounded('body', 'pedestal', T.trim, -13, 13, -13, 13, 12.5, 14, 2);
  corners((sx, sz) => {
    const lo = v => Math.min(v * 10.5, v * 13.5), hi = v => Math.max(v * 10.5, v * 13.5);
    add('body', 'pilaster', T.piece, [lo(sx), 8.1, lo(sz)], [hi(sx), 11.8, hi(sz)]);
    for (const [y0, y1] of [[7.5, 8.1], [11.8, 12.5]]) add('body', 'pilaster', T.trim, [lo(sx) - 0.3 * (sx < 0), y0, lo(sz) - 0.3 * (sz < 0)], [hi(sx) + 0.3 * (sx > 0), y1, hi(sz) + 0.3 * (sz > 0)]);
  });
  for (const sx of [-1, 1]) for (const z of [-6, 6]) {
    for (const [a, b, y0] of [[11, 13, 9.5], [13, 15, 11], [15, 16.4, 12.3]]) add('body', 'corbel', T.piece, [sx * a, y0, z - 1.6], [sx * b, 14, z + 1.6]);
    add('body', 'corbel', T.trim, [sx * 15, 13.4, z - 1.8], [sx * 16.6, 14, z + 1.8]);
  }
  rounded('body', 'table', T.top, -17, 17, -17, 17, 14, 16.8, 3);
  rounded('body', T.table, T.top, -16.2, 16.2, -16.2, 16.2, 16.8, 17.5, 2.6);
  for (const s of [-1, 1]) {
    add('body', 'rim', T.trim, [-14, 16.8, s * 16.2], [14, 17.7, s * 17.3]);
    add('body', 'rim', T.trim, [s * 16.2, 16.8, -14], [s * 17.3, 17.7, 14]);
    for (const t of [-1, 1]) add('body', 'rim', T.trim, [s * 13.6, 16.8, t * 13.6], [s * 16.2, 17.7, t * 16.2]);
  }
  add('body', 'stand', T.trim, [-1.4, 17.5, -1.4], [1.4, 21.0, 1.4]);
  rounded('body', 'stand', T.trim, -2.2, 2.2, -2.2, 2.2, 21.0, 21.8, 0.8);
  // a medallion on the shaft's front and back: a round boss in the tower's trim, with its own face in front
  const medallion = (face) => { for (const sz of [-1, 1]) {
    const z0 = sz > 0 ? 11 : -11.6, z1 = sz > 0 ? 11.6 : -11;
    for (const [hx, hy] of [[2.2, 1.1], [1.1, 2.2], [1.8, 1.8]]) add('body', 'medallion', T.trim, [-hx, 10 - hy, z0], [hx, 10 + hy, z1]);
    if (face) { const fz0 = sz > 0 ? 11.6 : -11.9, fz1 = sz > 0 ? 11.9 : -11.6; for (const [hx, hy] of [[1.1, 0.55], [0.55, 1.1], [0.9, 0.9]]) add('body', 'medallion', face, [-hx, 10 - hy, fz0], [hx, 10 + hy, fz1]); }
  } };

  // ---- each tower's own pieces and focus (centred on its pivot from altar.json)
  const P = seed.layout.focus[tower].map(v => v * 16);
  const fadd = (part, mat, lo, hi, rot) => add('focus', part, mat, lo.map((v, i) => v + P[i]), hi.map((v, i) => v + P[i]), rot && { axis: rot.axis, angle: rot.angle, origin: [rot.origin[0] + P[0], rot.origin[1] + P[1], rot.origin[2] + P[2]] });
  // rays round a disc in the x-y plane: long every 45 degrees but straight down (the stand is there), short between; one axis, 22.5 steps
  const rays = (mat, r0, longLen, shortLen, z0, z1) => {
    const ray = (dir, angle, long) => {
      const r1 = r0 + (long ? longLen : shortLen), w = long ? 0.8 : 0.6;
      const b = { '+y': [[-w, r0, z0], [w, r1, z1]], '-y': [[-w, -r1, z0], [w, -r0, z1]], '+x': [[r0, -w, z0], [r1, w, z1]], '-x': [[-r1, -w, z0], [-r0, w, z1]] }[dir];
      fadd('rays', mat, b[0], b[1], angle ? { axis: 'z', angle, origin: [0, 0, 0] } : null);
    };
    [['+y', 0], ['+y', 45], ['+y', -45], ['+x', 0], ['-x', 0], ['-y', 45], ['-y', -45]].forEach(([d, a]) => ray(d, a, true));
    [['+y', 22.5], ['+y', -22.5], ['+x', 22.5], ['+x', -22.5], ['-x', 22.5], ['-x', -22.5], ['-y', 22.5], ['-y', -22.5]].forEach(([d, a]) => ray(d, a, false));
  };
  const discXY = (part, mat, r, z0, z1) => { for (const [hx, hy] of [[r, r * 0.5], [r * 0.5, r], [r * 0.82, r * 0.82]]) fadd(part, mat, [-hx, -hy, z0], [hx, hy, z1]); };

  if (tower === 'neutral') {                                     // the Sun Altar: a sun medallion, a gold sun with a glowing heart
    medallion(null);
    discXY('disc', m('focus'), 5.5, -1.0, 1.0);
    discXY('heart', m('focus_glow'), 3.3, -1.3, 1.3);
    rays(m('focus'), 6.2, 3.6, 2.2, -0.6, 0.6);
  } else if (tower === 'tideforge') {                            // the Tide Altar: coral on the dais, a shell medallion, a water orb in a sea-glass ring
    medallion(m('accent'));
    corners((sx, sz) => {                                         // branching coral on each corner of the dais
      const x = sx * 20.5, z = sz * 20.5;
      add('body', 'coral', m('accent'), [x - 1, 3, z - 1], [x + 1, 9, z + 1]);
      add('body', 'coral', m('accent'), [x - 0.7, 6, z - 0.7 - sz * 2.2], [x + 0.7, 7.4, z + 0.7 - sz * 0.6]);
      add('body', 'coral', m('accent'), [x - sx * 2.2 - 0.7, 7, z - 0.7], [x - sx * 0.6 + 0.7, 8.4, z + 0.7]);
      add('body', 'coral', m('accent'), [x - sx * 2.2 - 0.6, 8.4, z - 0.6], [x - sx * 1.0 + 0.6, 10.6, z + 0.6]);
      add('body', 'coral', m('accent'), [x - 0.6, 7.4, z - sz * 2.2 - 0.6], [x + 0.6, 9.8, z - sz * 1.0 + 0.6]);
    });
    for (const [y0, y1, r] of [[-5, -3.5, 2.5], [-3.5, -1.5, 4.2], [-1.5, 1.5, 5], [1.5, 3.5, 4.2], [3.5, 5, 2.5]]) {
      for (const [hx, hz] of [[r, r * 0.5], [r * 0.5, r], [r * 0.82, r * 0.82]]) fadd('orb', m('focus'), [-hx, y0, -hz], [hx, y1, hz]);
    }
    for (const [hx, hz] of [[2.6, 1.3], [1.3, 2.6]]) fadd('orb', m('focus_glow'), [-hx, -1.2, -hz], [hx, 1.2, hz]);   // a bright core band
    for (const ang of [0, 45]) {                                  // the sea-glass ring round its middle: an octagon of bars
      for (const s of [-1, 1]) {
        fadd('ring', m('trim'), [-3.0, -0.6, s * 6.0], [3.0, 0.6, s * 7.0], ang ? { axis: 'y', angle: ang, origin: [0, 0, 0] } : null);
        fadd('ring', m('trim'), [s * 6.0, -0.6, -3.0], [s * 7.0, 0.6, 3.0], ang ? { axis: 'y', angle: ang, origin: [0, 0, 0] } : null);
      }
    }
  } else if (tower === 'duskvale') {                             // the Eclipse Altar: amethyst on the dais, a crescent medallion, a black moon on a violet corona
    medallion(m('accent'));
    corners((sx, sz) => {                                         // amethyst clusters on each corner
      const x = sx * 20.5, z = sz * 20.5;
      add('body', 'amethyst', m('accent'), [x - 1.1, 3, z - 1.1], [x + 1.1, 10, z + 1.1]);
      add('body', 'amethyst', m('accent'), [x - 0.5, 10, z - 0.5], [x + 0.5, 11.2, z + 0.5]);
      add('body', 'amethyst', m('accent'), [x - sx * 2.6 - 0.8, 3, z - 0.8], [x - sx * 2.6 + 0.8, 7.5, z + 0.8], { axis: 'z', angle: sx * 22.5, origin: [x - sx * 2.6, 3, z] });
      add('body', 'amethyst', m('accent'), [x - 0.8, 3, z - sz * 2.6 - 0.8], [x + 0.8, 6.5, z - sz * 2.6 + 0.8], { axis: 'x', angle: -sz * 22.5, origin: [x, 3, z - sz * 2.6] });
    });
    discXY('moon', m('focus'), 5.5, -0.2, 1.2);                   // the black moon in front
    discXY('corona', m('focus_glow'), 6.5, -1.4, -0.2);           // the corona behind it, and its flares
    rays(m('focus_glow'), 6.8, 3.0, 1.8, -1.2, -0.4);
  } else {                                                       // the Root Altar: roots down the pedestal, moss on the step, a glowing seed in leaves
    medallion(m('accent'));
    corners((sx, sz) => {                                         // roots: a trunk under each table corner, a knee out, a foot into the dais
      const R = 'rootvale_root', lo = (v, a, b) => Math.min(v * a, v * b), hi = (v, a, b) => Math.max(v * a, v * b);
      add('body', 'roots', R, [lo(sx, 12, 15), 6, lo(sz, 12, 15)], [hi(sx, 12, 15), 14, hi(sz, 12, 15)]);           // the trunk
      add('body', 'roots', R, [lo(sx, 15, 18.6), 6, lo(sz, 12.4, 14.6)], [hi(sx, 15, 18.6), 8.4, hi(sz, 12.4, 14.6)]);   // a knee out along x
      add('body', 'roots', R, [lo(sx, 18.6, 21), 3, lo(sz, 12.6, 14.4)], [hi(sx, 18.6, 21), 6.8, hi(sz, 12.6, 14.4)]);    // its foot, into the dais
      add('body', 'roots', R, [lo(sx, 12.4, 14.6), 6, lo(sz, 15, 17.6)], [hi(sx, 12.4, 14.6), 7.6, hi(sz, 15, 17.6)]);   // a shorter one along z
    });
    for (const [x0, x1, z0, z1] of [[-19, -9, 9, 19], [9, 19, -19, -9], [-6, 6, -19.6, -15]]) add('body', 'moss', m('accent'), [x0, 6, z0], [x1, 6.6, z1]);
    for (const [y0, y1, r] of [[-3, -1.5, 2.2], [-1.5, 1.5, 3.0], [1.5, 3, 2.4], [3, 4, 1.4]]) {
      for (const [hx, hz] of [[r, r * 0.5], [r * 0.5, r], [r * 0.82, r * 0.82]]) fadd('seed', m('focus'), [-hx, y0, -hz], [hx, y1, hz]);
    }
    for (const s of [-1, 1]) {                                    // four leaves cupping the seed, leaning out
      fadd('leaves', m('focus_glow'), [s * 3.0 - (s < 0 ? 0.5 : 0), -3, -1.2], [s * 3.0 + (s > 0 ? 0.5 : 0), 2, 1.2], { axis: 'z', angle: -s * 22.5, origin: [s * 3.0, -3, 0] });
      fadd('leaves', m('focus_glow'), [-1.2, -3, s * 3.0 - (s < 0 ? 0.5 : 0)], [1.2, 2, s * 3.0 + (s > 0 ? 0.5 : 0)], { axis: 'x', angle: s * 22.5, origin: [0, -3, s * 3.0] });
    }
  }
  for (const e of seed.towers[tower].ref) add('ref', e.part, e.material, e.from, e.to);
  Canvas.updateAll();
  return { tower, cubes: Cube.all.length };
})
