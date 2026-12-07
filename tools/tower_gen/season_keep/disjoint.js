// Season Keep: clears z-fighting from the open Blockbench project (docs/design/season-keep/ZFIGHT_ANALYSIS.md). Run once, then bake.js and
// export.js; zfight_check.py confirms. Safe to run again: a project with nothing overlapping comes out unchanged.
//
//  1. Nudges thin parts so they no longer share planes: the glass sits 0.1 proud, the backstay is thinner than the boom's braces, the wheel's light spokes thinner than its rim, coin faces 0.1 thick.
//  2. Re-splits every cluster of overlapping, unturned boxes of one material within a model into boxes that touch but never overlap (the
//     generator drew rounds as three overlapping boxes sharing a top). Each cell of the cluster keeps the part of the first box that holds
//     it, so per-part art still knows where it is. Coin faces carry their coin's middle in their part ("coin@x,z") so the stamp stays
//     centred once the coin is cut up.
//  3. Hides every face that something always shown with it covers completely, as the seed did.
(function () {
  const O = [8, 0, 8];
  const EPS = 1e-4;
  const report = { nudged: 0, clusters: 0, before: Cube.all.length, after: 0, culled: 0 };
  // window.DISJOINT_CONFIG lets another project use the re-split and the cull (the Gate Altars): generic skips the Keep's own nudges, sets
  // says which top groups cover which, skip names top groups left alone. Unset, it treats the Season Keep as always.
  const CFG = Object.assign({ generic: false, sets: null, skip: [] }, window.DISJOINT_CONFIG || {});
  const topGroup = c => { let g = c.parent; while (g && g.parent instanceof Group) g = g.parent; return g; };
  const nameOf = c => c.name.split('|');
  const rotated = c => c.rotation.some(v => v !== 0);
  const setSpan = (c, ax, half) => {                       // centre c on its own middle along ax, half wide; counts only a real change
    const m = (c.from[ax] + c.to[ax]) / 2;
    if (Math.abs(c.to[ax] - c.from[ax] - 2 * half) < EPS) return;
    c.from[ax] = m - half; c.to[ax] = m + half; report.nudged++;
  };

  if (!CFG.generic) {
  // ---------------------------------------------------------------------------------------------------- 1. nudges
  const thinAxis = c => { const s = [0, 1, 2].map(i => c.to[i] - c.from[i]); return s.indexOf(Math.min(...s)); };
  for (const c of Cube.all) {
    const [part, mat] = nameOf(c);
    const g = topGroup(c).name;
    if (mat === 'window' && (g === 'keep_body_glow' || g === 'keep_lid_glow')) {
      const ax = thinAxis(c), t = c.to[ax] - c.from[ax];
      if (t < 0.075) {                                    // glass 0.05 thick -> 0.1, growing outward (away from the keep's middle)
        const mid = (c.from[ax] + c.to[ax]) / 2 - O[ax];
        if (mid > 0) c.to[ax] = c.from[ax] + 0.1; else c.from[ax] = c.to[ax] - 0.1;
        report.nudged++;
      }
    } else if (part === 'backstay') {
      setSpan(c, 0, 0.22); setSpan(c, 2, 0.22);
    } else if (part === 'wheel' && mat === 'wood') {
      setSpan(c, 0, 0.2);
    } else if (mat === 'coin_face' && c.to[1] - c.from[1] < 0.075) {
      c.to[1] = c.from[1] + 0.1; report.nudged++;
    }
  }
  // coin faces: tag each with its coin's middle (its three boxes share it)
  for (const c of Cube.all) {
    const [part, mat] = nameOf(c);
    if (mat === 'coin_face' && part === 'coin') {
      const x = (c.from[0] + c.to[0]) / 2 - O[0], z = (c.from[2] + c.to[2]) / 2 - O[2];
      c.name = `coin@${x.toFixed(3)},${z.toFixed(3)}|coin_face`;
    }
  }

  }
  // ---------------------------------------------------------------------------------------------------- 2. re-split
  const overlaps = (p, q) => [0, 1, 2].every(i => p.from[i] < q.to[i] - EPS && q.from[i] < p.to[i] - EPS);
  const tops = Group.all.filter(g => !(g.parent instanceof Group));
  for (const top of tops) {
    if (CFG.skip.includes(top.name)) continue;
    const byMat = new Map();
    top.forEachChild(c => {
      if (rotated(c)) return;
      const mat = nameOf(c)[1];
      if (!byMat.has(mat)) byMat.set(mat, []);
      byMat.get(mat).push(c);
    }, Cube);
    for (const [mat, list] of byMat) {
      // clusters of boxes joined by overlap
      const seen = new Set();
      for (const start of list) {
        if (seen.has(start)) continue;
        const comp = [start];
        seen.add(start);
        for (let k = 0; k < comp.length; k++) {
          for (const o of list) if (!seen.has(o) && overlaps(comp[k], o)) { seen.add(o); comp.push(o); }
        }
        if (comp.length < 2) continue;
        report.clusters++;
        splitCluster(top, mat, comp);
      }
    }
  }

  function splitCluster(top, mat, comp) {
    const axes = [0, 1, 2].map(i => {
      const vs = [];
      for (const c of comp) vs.push(c.from[i], c.to[i]);
      vs.sort((a, b) => a - b);
      return vs.filter((v, k) => k === 0 || v - vs[k - 1] > EPS);
    });
    const [nx, ny, nz] = axes.map(a => a.length - 1);
    const idx = (a, v) => { let k = 0; while (k < a.length - 1 && a[k + 1] <= v + EPS) k++; return k; };
    const label = new Int32Array(nx * ny * nz).fill(-1);
    const at = (x, y, z) => (y * nz + z) * nx + x;
    const parts = [];
    for (const c of comp) {                               // first box to hold a cell names it
      const part = nameOf(c)[0];
      let li = parts.indexOf(part);
      if (li < 0) { parts.push(part); li = parts.length - 1; }
      const lo = [0, 1, 2].map(i => idx(axes[i], c.from[i])), hi = [0, 1, 2].map(i => idx(axes[i], c.to[i]));
      for (let y = lo[1]; y < hi[1]; y++) for (let z = lo[2]; z < hi[2]; z++) for (let x = lo[0]; x < hi[0]; x++) {
        if (label[at(x, y, z)] < 0) label[at(x, y, z)] = li;
      }
    }
    // keep each old box's subgroup, by part
    const groupOf = {};
    for (const c of comp) groupOf[nameOf(c)[0]] = groupOf[nameOf(c)[0]] || c.parent;
    const used = new Uint8Array(nx * ny * nz);
    const free = (x, y, z, l) => label[at(x, y, z)] === l && !used[at(x, y, z)];
    const made = [];
    for (let y = 0; y < ny; y++) for (let z = 0; z < nz; z++) for (let x = 0; x < nx; x++) {
      const l = label[at(x, y, z)];
      if (l < 0 || used[at(x, y, z)]) continue;
      let x1 = x + 1;
      while (x1 < nx && free(x1, y, z, l)) x1++;
      let z1 = z + 1;
      while (z1 < nz && [...Array(x1 - x).keys()].every(i => free(x + i, y, z1, l))) z1++;
      let y1 = y + 1;
      const slabFree = yy => { for (let zz = z; zz < z1; zz++) for (let xx = x; xx < x1; xx++) if (!free(xx, yy, zz, l)) return false; return true; };
      while (y1 < ny && slabFree(y1)) y1++;
      for (let yy = y; yy < y1; yy++) for (let zz = z; zz < z1; zz++) for (let xx = x; xx < x1; xx++) used[at(xx, yy, zz)] = 1;
      made.push({ part: parts[l], from: [axes[0][x], axes[1][y], axes[2][z]], to: [axes[0][x1], axes[1][y1], axes[2][z1]] });
    }
    for (const c of comp) c.remove();
    for (const m of made) {
      new Cube({ name: m.part + '|' + mat, from: m.from, to: m.to, box_uv: false }).addTo(groupOf[m.part]).init();
    }
  }

  if (!CFG.generic) {
  // ---------------------------------------------------------------------------------------------------- 2b. contacts between materials
  // the re-split only merges one material; these are the few places two materials met in one plane (zfight_check.py found them)
  const box = c => ({ a: c.from.map((v, i) => v - O[i]), b: c.to.map((v, i) => v - O[i]) });
  const inTop = name => { const g = tops.find(t => t.name === name); const out = []; if (g) g.forEachChild(c => out.push(c), Cube); return out; };
  for (const c of inTop('keep_body')) {
    const [part, mat] = nameOf(c), B = box(c);
    if (part.startsWith('hat_') && mat === 'gold') {           // the tip's ball starts on the last step, not inside it
      const top = Math.max(...inTop('keep_body').filter(o => nameOf(o)[0] === part && nameOf(o)[1] !== 'gold' && overlaps(c, o)).map(o => o.to[1]), -Infinity);
      if (top > c.from[1] + EPS && top < c.to[1]) { c.from[1] = top; report.nudged++; }
    } else if (part === 'gate' && mat === 'gold' && B.a[1] > 14 && B.b[1] < 18.5 && c.to[0] - c.from[0] > 3) {
      if (Math.abs(c.to[2] - O[2] - 17.1) < 0.01) { c.to[2] += 0.1; report.nudged++; }               // the keystone plate, 0.1 proud
    } else if (part === 'gate' && mat === 'wood_dk' && c.to[1] - c.from[1] > 8) {
      const y = O[1] + 14.05;                                                                            // the door's middle seam, 0.15 under the top row
      if (c.to[1] > y + EPS && c.to[1] < O[1] + 14.21) { c.to[1] = y; report.nudged++; }
    } else if (part.startsWith('banner_') && Math.abs(B.a[1] - 4.0) < 0.01) {
      c.from[1] += 0.05; report.nudged++;                                                                 // off the turret foot's plane
    } else if (part === 'window' && mat === 'wood_dk' && c.to[1] - c.from[1] > 2) {                    // the bar starts 0.15 under its glass
      const glass = inTop('keep_body_glow').filter(o => nameOf(o)[1] === 'window' &&
        [0, 2].every(i => o.from[i] < c.to[i] + 0.2 && c.from[i] < o.to[i] + 0.2) && o.to[1] > c.from[1] && o.from[1] < c.to[1] + 1);
      if (glass.length) { const y = Math.min(...glass.map(o => o.from[1])) - 0.15; if (Math.abs(c.from[1] - y) > EPS) { c.from[1] = y; report.nudged++; } }
    }
  }
  for (const c of inTop('keep_crane_wheel')) {                 // the crank's handle drops 0.15 below its arm
    const [, mat] = nameOf(c);
    if (mat === 'gold' && c.to[0] - c.from[0] < 0.6 && c.to[1] - c.from[1] > 1 && c.to[1] - c.from[1] < 1.3) {
      const arm = inTop('keep_crane_wheel').find(o => nameOf(o)[1] === 'iron' && Math.abs(o.to[1] - o.from[1] - 0.4) < 0.01);
      if (arm && Math.abs(c.from[1] - (arm.from[1] - 0.15)) > EPS) { c.from[1] = arm.from[1] - 0.15; report.nudged++; }
    }
  }
  for (const c of inTop('keep_crane_rope')) { setSpan(c, 0, 0.2); setSpan(c, 2, 0.2); }   // 0.1 clear of the braces it passes through
  for (const c of inTop('keep_crane')) {
    const [part, mat] = nameOf(c), B = box(c);
    if (part === 'crane' && mat === 'iron' && c.to[0] - c.from[0] < 1 && B.a[0] > 2.5) {                 // the winch axle, thinner than the hub
      setSpan(c, 1, 0.4); setSpan(c, 2, 0.4);
    }
  }

  }
  // ---------------------------------------------------------------------------------------------------- 3. cull
  const SETS = CFG.sets || {
    keep_body: ['keep_body', 'keep_body_glow', 'keep_crane'], keep_body_glow: ['keep_body', 'keep_body_glow', 'keep_crane'],
    keep_crane: ['keep_body', 'keep_body_glow', 'keep_crane'], keep_lid: ['keep_lid', 'keep_lid_glow'], keep_lid_glow: ['keep_lid', 'keep_lid_glow'],
    keep_hoard: ['keep_hoard', 'keep_body', 'keep_body_glow'],
  };
  const all = Cube.all.map(c => ({ c, g: topGroup(c).name, rot: rotated(c) })).filter(e => !CFG.skip.includes(e.g));
  const FACE = { north: [2, 0], south: [2, 1], west: [0, 0], east: [0, 1], down: [1, 0], up: [1, 1] };
  for (const e of all) {
    if (e.rot) continue;
    const c = e.c, set = SETS[e.g] || [e.g];
    const occ = all.filter(o => o !== e && !o.rot && set.includes(o.g) && [0, 1, 2].every(i => o.c.from[i] <= c.to[i] + 0.02 && o.c.to[i] >= c.from[i] - 0.02));
    for (const [f, [ax, s]] of Object.entries(FACE)) {
      const [u, v] = [0, 1, 2].filter(i => i !== ax);
      let covered = occ.length > 0;
      // a 7 x 7 grid and a second one between its points (the trophy case: seven evenly spaced pilasters fell exactly on the first
      // grid's columns, so a tier's whole front read as covered); the second can only keep a face, never cull one
      for (const off of [0, 0.5]) for (let a = 0; a < 7 - 2 * off && covered; a++) for (let b = 0; b < 7 - 2 * off && covered; b++) {
        const p = [0, 0, 0];
        p[ax] = s ? c.to[ax] + 0.01 : c.from[ax] - 0.01;
        p[u] = c.from[u] + (0.02 + 0.96 * (a + off) / 6) * (c.to[u] - c.from[u]);
        p[v] = c.from[v] + (0.02 + 0.96 * (b + off) / 6) * (c.to[v] - c.from[v]);
        if (!occ.some(o => [0, 1, 2].every(i => o.c.from[i] - EPS <= p[i] && p[i] <= o.c.to[i] + EPS))) covered = false;
      }
      if (!covered) {                                     // or lying wholly on a larger coplanar face that faces the same way
        const plane = s ? c.to[ax] : c.from[ax], area = (c.to[u] - c.from[u]) * (c.to[v] - c.from[v]);
        covered = occ.some(o => o.c.faces[f].texture !== null && Math.abs((s ? o.c.to[ax] : o.c.from[ax]) - plane) < EPS &&
          (o.c.to[u] - o.c.from[u]) * (o.c.to[v] - o.c.from[v]) > area + EPS &&
          o.c.from[u] <= c.from[u] + EPS && o.c.to[u] >= c.to[u] - EPS && o.c.from[v] <= c.from[v] + EPS && o.c.to[v] >= c.to[v] - EPS);
      }
      if (covered) { if (c.faces[f].texture !== null) report.culled++; c.faces[f].texture = null; }
      else if (c.faces[f].texture === null) c.faces[f].texture = false;
    }
  }
  report.after = Cube.all.length;
  Canvas.updateAll();
  return report;
})();
