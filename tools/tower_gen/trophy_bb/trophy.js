// Records Hall trophies: builds one tower's thirty ladder trophies (six families, five tiers) as the Blockbench project trophies_<tower>.
//   eval(require('fs').readFileSync('<repo>/tools/tower_gen/trophy_bb/trophy.js', 'utf8'))('neutral')
// Then trophy_config.js, ../season_keep/disjoint.js, ../season_keep/bake.js and export_trophy.js (pipeline.js runs them all).
//
// Owner, 1 Dec 2026: "a high quality redesign of each trophy. They look out of place right now". One shape per family; each tier adds to it:
//   stone     carved grey stone, a stepped stone plinth
//   bronze    in bronze, on a banded plinth (metal foot and cap round a dark band)
//   silver    in silver, gems set in the band
//   gold      in gold, laurel sprays on the plinth's flanks and a crown or finial on top
//   ascended  pale gold, its heart glowing in the tower's light, a glowing halo over it
// The mod spins each trophy about its foot, so every one reads from all round. Each stands on its foot at (0, 0, 0) in its own frame and
// fits 11 wide and 30 tall (the item model's -16..32 with the foot at (8, -4, 8)); in the project they are laid out in a grid, a row per tier
// and a column per family, and export_trophy.js moves each back to its foot. A glowing material goes to the trophy's _glow group.
(function (tower) {
  const fs = require('fs');
  const ROOT = (window.TOWERS_REPO ? window.TOWERS_REPO.replace(/\\/g, '/').replace(/\/?$/, '/') : (() => { throw new Error('Set window.TOWERS_REPO to the repo root first (README.md)'); })()) + 'tools/tower_gen/trophy_bb/';
  const MATS = JSON.parse(fs.readFileSync(ROOT + 'seed_trophy.json', 'utf8')).materials;
  const O = [8, 0, 8];
  const FAMILIES = ['depth', 'flawless', 'speed', 'solo', 'challenger', 'score'];
  const TIERS = ['stone', 'bronze', 'silver', 'gold', 'ascended'];
  const GRID = { x: 36, z: 32 };
  settings.deactivate_size_limit.set(true);
  newProject(Formats.java_block);
  Project.name = 'trophies_' + tower;
  const M = s => tower + '_' + s;
  const tops = {};
  const subs = {};
  let at = [0, 0, 0], top = '';
  // a box in the current trophy's frame; rot = { axis, angle, origin } with the origin in that frame too
  const add = (part, mat, lo, hi, rot) => {
    if (!MATS[mat]) throw new Error('no material ' + mat);
    const g0 = MATS[mat].glow ? top + '_glow' : top;
    if (!tops[g0]) tops[g0] = new Group({ name: g0 }).init();
    const k = g0 + '/' + part;
    const g = subs[k] || (subs[k] = new Group({ name: part }).addTo(tops[g0]).init());
    const d = { name: part + '|' + mat, from: lo.map((v, i) => Math.min(v, hi[i]) + O[i] + at[i]), to: hi.map((v, i) => Math.max(v, lo[i]) + O[i] + at[i]), box_uv: false };
    if (rot) { d.rotation = [0, 0, 0]; d.rotation['xyz'.indexOf(rot.axis)] = rot.angle; d.origin = rot.origin.map((v, i) => v + O[i] + at[i]); }
    return new Cube(d).addTo(g).init();
  };
  // a round column: a long box each way and a square between (an octagon in plan)
  const disc = (part, mat, r, y0, y1, cx = 0, cz = 0) => {
    if (r < 0.9) return add(part, mat, [cx - r, y0, cz - r], [cx + r, y1, cz + r]);
    for (const [hx, hz] of [[r, r * 0.5], [r * 0.5, r], [r * 0.82, r * 0.82]]) add(part, mat, [cx - hx, y0, cz - hz], [cx + hx, y1, cz + hz]);
  };
  // a box with its upright corners cut
  const rbox = (part, mat, hx, hz, y0, y1, cut) => {
    add(part, mat, [-hx + cut, y0, -hz], [hx - cut, y1, hz]);
    add(part, mat, [-hx, y0, -hz + cut], [hx, y1, hz - cut]);
    add(part, mat, [-hx + cut * 0.4, y0, -hz + cut * 0.4], [hx - cut * 0.4, y1, hz - cut * 0.4]);
  };
  const lvl = t => TIERS.indexOf(t);
  const metal = t => M('t_' + t);
  const gemOf = t => t === 'ascended' ? M('gem_glow') : M('gem_' + t);

  // ---- the plinth every trophy stands on, 4 tall
  function plinth(t) {
    if (t === 'stone') {
      rbox('plinth', M('t_stone_dk'), 5, 5, 0, 2, 1.2);
      rbox('plinth', M('t_stone'), 4.1, 4.1, 2, 4, 1.0);
      return;
    }
    const k = metal(t);
    rbox('plinth', k, 5, 5, 0, 1, 1.4);
    rbox('plinth', M('ebony'), 4.3, 4.3, 1, 3.4, 1.1);
    rbox('plinth', k, 4.7, 4.7, 3.4, 4, 1.3);
    if (lvl(t) >= 2) {                                   // a gem set in the band, front and back
      const g = gemOf(t);
      for (const s of [-1, 1]) {
        const z0 = s > 0 ? 4.3 : -4.75, z1 = s > 0 ? 4.75 : -4.3;
        add('plinth_gem', g, [-0.85, 1.8, z0], [0.85, 2.6, z1]);
        add('plinth_gem', g, [-0.45, 1.4, z0], [0.45, 3.0, z1]);
      }
    }
    if (lvl(t) >= 3) {                                   // laurel sprays up both flanks, leaves leaning out of the stem
      for (const sx of [-1, 1]) {
        const x0 = sx > 0 ? 4.3 : -4.75, x1 = sx > 0 ? 4.75 : -4.3;
        add('laurel', k, [x0, 1.2, -0.3], [x1, 1.9, 0.3]);
        for (const sz of [-1, 1]) {
          for (const [z, y] of [[0.9, 1.6], [1.8, 2.1], [2.7, 2.6]]) {
            const c = [sx * 4.52, y, sz * z];
            add('laurel', k, [x0, y - 0.32, sz * z - 0.55], [x1, y + 0.32, sz * z + 0.55], { axis: 'x', angle: sz * 22.5 * sx * sx, origin: c });
          }
        }
      }
    }
  }
  // a glowing ring hanging over an ascended trophy: eight bars round an octagon
  function halo(y, r) {
    const h = r * 0.414 + 0.2;
    for (const s of [-1, 1]) {
      const bar = [[-h, y, s * r - 0.25], [h, y + 0.45, s * r + 0.25]], side = [[s * r - 0.25, y, -h], [s * r + 0.25, y + 0.45, h]];
      add('halo', M('halo'), ...bar);
      add('halo', M('halo'), ...side);
      // the diagonal bars a little thinner, so where they cross the straight ones no two tops or bottoms share a plane
      const thin = ([lo, hi]) => [[lo[0], lo[1] + 0.06, lo[2]], [hi[0], hi[1] - 0.06, hi[2]]];
      add('halo', M('halo'), ...thin(bar), { axis: 'y', angle: 45, origin: [0, y, 0] });
      add('halo', M('halo'), ...thin(side), { axis: 'y', angle: 45, origin: [0, y, 0] });
    }
  }

  // ---- the six families; each builds from the plinth's top (y 4) and returns its own top
  const FAMILY = {
    depth(t) {                                           // the tower climbed: a round keep with a door, slit windows, battlements, a cone roof
      const k = t === 'stone' ? M('t_stone') : metal(t), roof = t === 'stone' ? M('t_stone_dk') : metal(t);
      const win = t === 'ascended' ? M('glow') : M('ebony');
      disc('spire', k, 3.6, 4, 5);
      disc('spire', k, 3.0, 5, 15);
      if (lvl(t) >= 1) disc('spire', k, 3.3, 11.2, 11.8);
      add('door', M('ebony'), [-0.85, 5, 2.98], [0.85, 7.8, 3.14]);
      add('door', M('ebony'), [-0.5, 7.8, 2.98], [0.5, 8.3, 3.14]);
      for (const [x, z, w] of [[0, -1, 'z'], [1, 0, 'x'], [-1, 0, 'x'], [0, 1, 'z']]) {
        if (z === 1) { add('window', win, [-0.3, 12.4, 2.98], [0.3, 14, 3.14]); continue; }
        if (w === 'z') add('window', win, [-0.3, 9, -3.14], [0.3, 10.6, -2.98]);
        else add('window', win, [x > 0 ? 2.98 : -3.14, 9, -0.3], [x > 0 ? 3.14 : -2.98, 10.6, 0.3]);
      }
      disc('battlement', k, 3.7, 15, 16.2);
      for (let i = 0; i < 8; i++) {
        const a = i * Math.PI / 4, cx = Math.sin(a) * 3.15, cz = Math.cos(a) * 3.15;
        add('battlement', k, [cx - 0.5, 16.2, cz - 0.5], [cx + 0.5, 17.2, cz + 0.5]);
      }
      disc('roof', roof, 2.7, 16.2, 18.2);
      disc('roof', roof, 2.05, 18.2, 20.2);
      disc('roof', roof, 1.4, 20.2, 22.2);
      add('roof', roof, [-0.75, 22.2, -0.75], [0.75, 24, 0.75]);
      if (t === 'stone') { add('finial', roof, [-0.3, 24, -0.3], [0.3, 25.2, 0.3]); return 25.2; }
      if (t === 'ascended') { disc('finial', M('gem_glow'), 0.6, 24, 25.6); add('finial', M('gem_glow'), [-0.25, 25.6, -0.25], [0.25, 26.6, 0.25]); return 26.6; }
      disc('finial', metal(t), 0.55, 24, 25);
      add('finial', metal(t), [-0.2, 25, -0.2], [0.2, 26.6, 0.2]);
      if (lvl(t) >= 3) add('pennant', M('cloth'), [0.2, 25.4, -0.12], [2.4, 26.5, 0.12]);
      return 26.6;
    },
    flawless(t) {                                        // the flawless gem: a brilliant held in claws on a stem
      const k = t === 'stone' ? M('t_stone') : metal(t), g = t === 'stone' ? M('gem_stone') : gemOf(t);
      disc('stem', k, 1.1, 4, 7.6);
      disc('stem', k, 1.7, 5.4, 6.4);
      disc('stem', k, 2.8, 7.6, 8.6);
      add('gem', g, [-0.5, 8.4, -0.5], [0.5, 9.2, 0.5]);            // the pavilion runs down to a point
      disc('gem', g, 1.4, 9.2, 10.2);
      disc('gem', g, 2.5, 10.2, 11.2);
      disc('gem', g, 3.5, 11.2, 12.2);
      disc('gem', g, 4.5, 12.2, 13.4);                                // the girdle, the widest
      disc('gem', g, 3.7, 13.4, 14.6);
      disc('gem', g, 2.6, 14.6, 15.4);                                // the table
      if (t !== 'stone') {
        for (const [sx, sz] of [[1, 1], [1, -1], [-1, 1], [-1, -1]]) {
          const seg = (d, y0, y1) => add('claw', k, [sx * d - 0.3, y0, sz * d - 0.3], [sx * d + 0.3, y1, sz * d + 0.3]);
          seg(1.75, 8.2, 10.2); seg(2.75, 10.2, 11.6); seg(3.95, 11.4, 14.0);
          if (lvl(t) >= 3) disc('claw', k, 0.45, 14.0, 14.8, sx * 3.95, sz * 3.95);
        }
      }
      return 15.4;
    },
    speed(t) {                                           // the hourglass: two caps on four turned posts, sand run into the lower bulb
      const k = t === 'stone' ? M('t_stone') : metal(t), sand = t === 'ascended' ? M('sand_glow') : M('sand'), gl = M('glass');
      rbox('frame', k, 4.2, 4.2, 4, 5.4, 1.2);
      rbox('frame', k, 4.2, 4.2, 19.6, 21, 1.2);
      disc('frame', k, 1.3, 21, 22);
      for (const sx of [-1, 1]) for (const sz of [-1, 1]) {
        add('post', k, [sx * 3.2 - 0.35, 5.4, sz * 3.2 - 0.35], [sx * 3.2 + 0.35, 19.6, sz * 3.2 + 0.35]);
        for (const y of lvl(t) >= 1 ? [5.4, 12.1, 18.8] : [12.1]) add('post', k, [sx * 3.2 - 0.6, y, sz * 3.2 - 0.6], [sx * 3.2 + 0.6, y + 0.8, sz * 3.2 + 0.6]);
      }
      disc('bulb', sand, 1.3, 5.4, 6.0);
      disc('bulb', sand, 2.5, 6.0, 7.2);
      disc('bulb', sand, 2.9, 7.2, 9.2);
      disc('bulb', gl, 2.5, 9.2, 10.6);
      disc('bulb', gl, 1.3, 10.6, 11.8);
      add('bulb', gl, [-0.5, 11.8, -0.5], [0.5, 13.2, 0.5]);
      disc('bulb', gl, 1.3, 13.2, 14.4);
      disc('bulb', gl, 2.5, 14.4, 15.8);
      disc('bulb', gl, 2.9, 15.8, 18.4);
      disc('bulb', gl, 2.5, 18.4, 19.0);
      disc('bulb', gl, 1.3, 19.0, 19.6);
      if (lvl(t) >= 3) { disc('finial', k, 0.7, 22, 23.2); return 23.2; }
      return 22;
    },
    solo(t) {                                            // the lone standard: a pointed banner bearing the tower's emblem, on a crossbar
      const k = t === 'stone' ? M('t_stone') : metal(t), cloth = t === 'stone' ? M('linen') : M('cloth');
      disc('pole', k, 1.6, 4, 5.2);
      add('pole', k, [-0.5, 5.2, -0.5], [0.5, 23, 0.5]);
      add('pole', k, [-5, 21.2, -0.45], [5, 22, 0.45]);
      for (const s of [-1, 1]) add('pole', k, [s > 0 ? 5 : -5.8, 21, -0.6], [s > 0 ? 5.8 : -5, 22.2, 0.6]);
      const P = 'banner_' + tower;                         // bake.js paints the tower's emblem on this cloth's broad faces
      add(P, cloth, [-4.2, 9.6, 0.55], [4.2, 21.2, 1.05]);
      add(P, cloth, [-3.0, 8.4, 0.55], [3.0, 9.6, 1.05]);
      add(P, cloth, [-1.8, 7.2, 0.55], [1.8, 8.4, 1.05]);
      add(P, cloth, [-0.7, 6.0, 0.55], [0.7, 7.2, 1.05]);
      if (lvl(t) >= 1) add('pole', k, [-4.4, 20.4, 0.5], [4.4, 21.2, 1.15]);       // a metal header the cloth hangs from
      if (t === 'ascended') { disc('finial', M('gem_glow'), 1.0, 23, 25); return 25; }
      if (lvl(t) >= 3) {                                  // a crown
        disc('finial', k, 1.2, 23, 23.8);
        for (const [x, z] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) add('finial', k, [x * 0.9 - 0.25, 23.8, z * 0.9 - 0.25], [x * 0.9 + 0.25, 24.8, z * 0.9 + 0.25]);
        return 24.8;
      }
      disc('finial', k, t === 'stone' ? 0.7 : 0.9, 23, 24.2);
      return 24.2;
    },
    challenger(t) {                                      // the challenger's arms: two swords crossed behind a round shield
      const k = t === 'stone' ? M('t_stone') : metal(t), b = t === 'stone' ? M('blade_stone') : M('blade');
      const face = t === 'stone' ? M('t_stone_dk') : M('enamel');
      const C = 11;                                      // the shield's middle and the swords' crossing
      rbox('stand', k, 3, 1.8, 4, 5.2, 0.6);
      add('stand', k, [-0.7, 5.2, -0.3], [0.7, 7.4, 0.5]);        // the post the shield is set on
      for (const s of [-1, 1]) {
        const z0 = s > 0 ? -0.9 : -1.5, z1 = z0 + 0.5, rot = { axis: 'z', angle: 45 * s, origin: [0, C, (z0 + z1) / 2] };
        add('sword', k, [-0.6, C - 7.2, z0 - 0.1], [0.6, C - 6.4, z1 + 0.1], rot);
        add('sword', M('ebony'), [-0.35, C - 6.4, z0 + 0.05], [0.35, C - 4.2, z1 - 0.05], rot);
        add('sword', k, [-2.0, C - 4.2, z0 - 0.15], [2.0, C - 3.4, z1 + 0.15], rot);
        add('sword', b, [-0.6, C - 3.4, z0], [0.6, C + 6.4, z1], rot);
        add('sword', b, [-0.3, C + 6.4, z0], [0.3, C + 7.6, z1], rot);
      }
      const ring = (mat, r, z0, z1) => { for (const [hx, hy] of [[r, r * 0.5], [r * 0.5, r], [r * 0.82, r * 0.82]]) add('shield', mat, [-hx, C - hy, z0], [hx, C + hy, z1]); };
      ring(k, 4.2, 0, 0.8);
      ring(face, 3.4, 0.8, 1.05);
      const boss = t === 'ascended' ? M('gem_glow') : lvl(t) >= 2 ? gemOf(t) : k;
      add('shield', boss, [-0.9, C - 0.9, 1.05], [0.9, C + 0.9, 1.5]);
      if (lvl(t) >= 3) for (const [x, y] of [[0, 3.6], [0, -3.6], [3.6, 0], [-3.6, 0]]) add('shield', k, [x - 0.35, C + y - 0.35, 0.8], [x + 0.35, C + y + 0.35, 1.2]);
      return 17.2;
    },
    score(t) {                                           // the high score: a two-handled loving cup
      const k = t === 'stone' ? M('t_stone') : metal(t);
      const well = t === 'ascended' ? M('glow') : M('ebony');
      disc('cup', k, 3.6, 4, 5);
      disc('cup', k, 2.6, 5, 6.2);
      disc('cup', k, 0.9, 6.2, 9.4);
      disc('cup', k, 1.6, 7.2, 8.4);
      disc('cup', k, 2.4, 9.4, 10.4);
      disc('cup', k, 3.2, 10.4, 11.6);
      disc('cup', k, 4.1, 11.6, 13.4);
      disc('cup', k, 4.6, 13.4, 17.2);
      disc('well', well, 3.9, 17.2, 17.6);
      for (const s of [-1, 1]) {                         // the lip, a ring round the well
        add('lip', k, [-3.2, 17.2, s > 0 ? 3.9 : -5.0], [3.2, 18.8, s > 0 ? 5.0 : -3.9]);
        add('lip', k, [s > 0 ? 3.9 : -5.0, 17.2, -3.2], [s > 0 ? 5.0 : -3.9, 18.8, 3.2]);
        for (const u of [-1, 1]) add('lip', k, [s > 0 ? 2.9 : -4.25, 17.2, u > 0 ? 2.9 : -4.25], [s > 0 ? 4.25 : -2.9, 18.8, u > 0 ? 4.25 : -2.9]);
      }
      if (lvl(t) >= 1) disc('band', M('enamel'), 4.75, 14.6, 15.6);
      if (lvl(t) >= 2) for (const [x, z] of [[0, 1], [0, -1], [1, 0], [-1, 0]]) {
        const g = gemOf(t), lo = [x ? x * 4.75 : -0.5, 14.6, z ? z * 4.75 : -0.5], hi = [x ? x * 5.1 : 0.5, 15.6, z ? z * 5.1 : 0.5];
        add('band', g, lo, hi);
      }
      for (const sx of [-1, 1]) {
        const X = (a, b) => [Math.min(sx * a, sx * b), Math.max(sx * a, sx * b)];
        const [v0, v1] = X(5.6, 6.4), [t0, t1] = X(4.6, 6.4), [b0, b1] = X(4.1, 6.4);
        add('handle', k, [v0, 12.4, -0.5], [v1, 16.6, 0.5]);
        add('handle', k, [t0, 16.6, -0.5], [t1, 17.4, 0.5]);
        add('handle', k, [b0, 11.6, -0.5], [b1, 12.4, 0.5]);
        if (lvl(t) >= 3) { const [c0, c1] = X(6.4, 7.0); add('handle', k, [c0, 16.7, -0.4], [c1, 17.8, 0.4]); }
      }
      return 18.8;
    },
  };

  const counts = {};
  FAMILIES.forEach((fam, fi) => TIERS.forEach((t, ti) => {
    top = fam + '_' + t;
    at = [(fi - 2.5) * GRID.x, 0, -ti * GRID.z];
    plinth(t);
    const h = FAMILY[fam](t);
    if (t === 'ascended') halo(h + 1.6, 2.8);
    counts[top] = (tops[top] ? tops[top].children.length : 0);
  }));
  Canvas.updateAll();
  return { tower, groups: Object.keys(tops).length, cubes: Cube.all.length, grid: GRID };
})
