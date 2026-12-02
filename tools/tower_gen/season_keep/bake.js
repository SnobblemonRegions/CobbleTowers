// Season Keep: bakes the hand-painted cartoon atlas for the open Blockbench project and lays every face onto it.
// Run inside Blockbench after build.js (and again after any geometry edit). It is async:
//   eval(require('fs').readFileSync('<repo>/tools/tower_gen/season_keep/bake.js', 'utf8'))   -> a promise of a summary
//
// Owner, 30 Nov 2026: "retain the cartoonish look but with more texturing and shading to make it look high effort". Earlier he turned down
// fine, noisy stone as realistic, so the detail here is painted shapes, never per-texel noise:
//   - every material is a small shader over the keep's own coordinates (so stone courses, shingle rows and planks run on across parts):
//     chunky rounded cobbles, carved stone courses, chipped plaster showing bricks, quoins at the gate's corners, scalloped shingle rows on
//     the hats and the roof, planks with grain and knots, toon gold with a shine band and sparkles, faceted crystals, stamped coins;
//   - each material is shaded through a seven-tone ramp that turns cool in shadow and warm in light (pixel-art hue shifting), so the result
//     stays cel-shaded in clean bands;
//   - ambient occlusion baked from the real geometry darkens creases, wall feet and the undersides of brims, in two steps;
//   - an ink line at each face's foot and a lit lip on its top keep the cartoon outline.
// Every visible face gets its own patch at four texels a unit, padded so mipmaps do not bleed. Writes the atlas into the project as the
// texture "season_keep.png" and a copy to season_keep/season_keep.png.
(async function () {
  const fs = require('fs');
  // window.BAKE_CONFIG lets another project use this painter (the Gate Altars: tools/tower_gen/gate_altar_bb): its folder, seed file,
  // output texture, which top groups shade which (sets), and top groups never painted (skip). Unset, it bakes the Season Keep as always.
  const CFG = Object.assign({ root: (window.TOWERS_REPO ? window.TOWERS_REPO.replace(/\\/g, '/').replace(/\/?$/, '/') : (() => { throw new Error('Set window.TOWERS_REPO to the repo root first (README.md)'); })()) + 'tools/tower_gen/season_keep/', seed: 'seed_parts.json',
    out: 'season_keep.png', sets: null, skip: [], sparkleMin: 1.4 }, window.BAKE_CONFIG || {});   // sparkleMin: the smallest gold face given a sparkle
  const ROOT = CFG.root;
  const seed = JSON.parse(fs.readFileSync(ROOT + CFG.seed, 'utf8'));
  const MATS = seed.materials;
  const O = [8, 0, 8];
  const PX = 4;                                  // texels a unit
  const W = 1024;
  const PAD = 1;                                 // texels of extruded border round each patch

  // ---------------------------------------------------------------------------------------------------------------- colour
  const hex = h => [1, 3, 5].map(i => parseInt(h.substr(i, 2), 16) / 255);
  const to255 = c => c.map(v => Math.round(Math.max(0, Math.min(1, v)) * 255));
  const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
  function rgb2hsl([r, g, b]) {
    const mx = Math.max(r, g, b), mn = Math.min(r, g, b), l = (mx + mn) / 2;
    if (mx === mn) return [0, 0, l];
    const d = mx - mn, s = l > 0.5 ? d / (2 - mx - mn) : d / (mx + mn);
    const h = mx === r ? (g - b) / d + (g < b ? 6 : 0) : mx === g ? (b - r) / d + 2 : (r - g) / d + 4;
    return [h / 6, s, l];
  }
  function hsl2rgb([h, s, l]) {
    if (s === 0) return [l, l, l];
    const q = l < 0.5 ? l * (1 + s) : l + s - l * s, p = 2 * l - q;
    const f = t => { t = (t + 1) % 1; return t < 1 / 6 ? p + (q - p) * 6 * t : t < 1 / 2 ? q : t < 2 / 3 ? p + (q - p) * (2 / 3 - t) * 6 : p; };
    return [f(h + 1 / 3), f(h), f(h - 1 / 3)];
  }
  const towardHue = (h, target, amt) => { let d = ((target - h + 1.5) % 1) - 0.5; return (h + Math.sign(d) * Math.min(Math.abs(d), amt) + 1) % 1; };
  // seven tones, index 3 the material's own colour: darker turns toward blue-violet, lighter toward warm yellow
  function ramp(base) {
    const [h, s, l] = rgb2hsl(base);
    const out = [];
    for (let k = -3; k <= 3; k++) {
      const ll = k < 0 ? l + (l - 0.06) * k / 4.0 : l + (0.97 - l) * k / 3.6;
      const hh = k < 0 ? towardHue(h, 0.72, 0.011 * -k) : towardHue(h, 0.13, 0.01 * k);
      const lc = Math.max(0.03, Math.min(0.98, ll));
      // keep the colour's chroma, not its HSL saturation: a pale cream must not turn orange as it darkens
      const chroma = s * (1 - Math.abs(2 * l - 1)) * (k < 0 ? 1 + 0.05 * -k : 1 - 0.12 * k);
      const ss = Math.min(1, chroma / Math.max(0.02, 1 - Math.abs(2 * lc - 1)));
      out.push(hsl2rgb([hh, ss, lc]));
    }
    return out;
  }
  const INK = hex('#241a33');
  const RAMP = {}, INKS = {};
  for (const [k, m] of Object.entries(MATS)) {
    let base = hex(m.rgb);
    if (m.kind === 'crystal') {                  // gems are near white: build their ramp from a deeper, richer middle so facets have range
      const [h, sat, l] = rgb2hsl(base);
      base = hsl2rgb([h, Math.min(1, sat * (sat > 0.3 ? 1.0 : 1.3)), Math.min(l, 0.6)]);
    }
    RAMP[k] = ramp(base);
    INKS[k] = mix(RAMP[k][0], INK, 0.55);
  }
  RAMP.stone = ramp(hex('#cbb68e'));            // the bricks under the plaster
  const CREAM = hex('#fff6dc');

  // ---------------------------------------------------------------------------------------------------------------- noise
  const hash = (a, b, c) => {
    let h = Math.imul((a | 0) ^ 0x27d4eb2d, 0x165667b1) ^ Math.imul((b | 0) + 0x3c6ef372, 0x27d4eb2f) ^ Math.imul((c | 0) + 0x9e3779b9, 0x85ebca6b);
    h = Math.imul(h ^ (h >>> 15), 0x2c1b3c6d); h = Math.imul(h ^ (h >>> 12), 0x297a2d39);
    return ((h ^ (h >>> 15)) >>> 0) / 4294967296;
  };
  const smooth = t => t * t * (3 - 2 * t);
  function vnoise(x, y, s) {                     // soft value noise, for big blotches only
    const xi = Math.floor(x), yi = Math.floor(y), fx = smooth(x - xi), fy = smooth(y - yi);
    const a = hash(xi, yi, s), b = hash(xi + 1, yi, s), c = hash(xi, yi + 1, s), d = hash(xi + 1, yi + 1, s);
    return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
  }

  // ---------------------------------------------------------------------------------------------------------------- faces
  const NORMAL = { north: [0, 0, -1], south: [0, 0, 1], west: [-1, 0, 0], east: [1, 0, 0], up: [0, 1, 0], down: [0, -1, 0] };
  const keepBox = c => [c.from.map((v, i) => v - O[i]), c.to.map((v, i) => v - O[i])];
  function facePoint(a, b, f) {                  // (fu, fv) across the face -> a keep point; Java's own face orientation
    const L = (i, t) => a[i] + (b[i] - a[i]) * t, R = (i, t) => b[i] - (b[i] - a[i]) * t;
    switch (f) {
      case 'north': return (u, v) => [R(0, u), R(1, v), a[2]];
      case 'south': return (u, v) => [L(0, u), R(1, v), b[2]];
      case 'west': return (u, v) => [a[0], R(1, v), L(2, u)];
      case 'east': return (u, v) => [b[0], R(1, v), R(2, u)];
      case 'up': return (u, v) => [L(0, u), b[1], L(2, v)];
      case 'down': return (u, v) => [L(0, u), a[1], R(2, v)];
    }
  }
  function faceSize(a, b, f) {
    const s = [0, 1, 2].map(i => b[i] - a[i]);
    return { north: [s[0], s[1]], south: [s[0], s[1]], west: [s[2], s[1]], east: [s[2], s[1]], up: [s[0], s[2]], down: [s[0], s[2]] }[f];
  }
  const topGroup = c => { let g = c.parent; while (g && g.parent instanceof Group) g = g.parent; return g ? g.name : ''; };

  // ---------------------------------------------------------------------------------------------------------------- occluders
  // a face is darkened only by parts always shown with it and never moving against it
  const cubes = Cube.all.filter(c => MATS[c.name.split('|')[1]] && !CFG.skip.includes(topGroup(c)));
  const info = new Map(cubes.map(c => { const [a, b] = keepBox(c); return [c, { a, b, g: topGroup(c), rot: c.rotation.some(v => v !== 0) }]; }));
  const SETS = CFG.sets || {
    keep_body: ['keep_body', 'keep_body_glow', 'keep_crane'], keep_body_glow: ['keep_body', 'keep_body_glow', 'keep_crane'],
    keep_crane: ['keep_body', 'keep_body_glow', 'keep_crane'], keep_lid: ['keep_lid', 'keep_lid_glow'], keep_lid_glow: ['keep_lid', 'keep_lid_glow'],
    keep_hoard: ['keep_hoard', 'keep_body', 'keep_body_glow'],
  };
  const R_AO = 1.1;
  function occludersFor(c) {
    const I = info.get(c), set = SETS[I.g] || [I.g];
    return cubes.filter(o => o !== c).map(o => info.get(o)).filter(o => !o.rot && set.includes(o.g) &&
      [0, 1, 2].every(i => o.a[i] < I.b[i] + R_AO && o.b[i] > I.a[i] - R_AO));
  }
  // samples over the hemisphere round a face's normal: (along n, along t1, along t2, weight)
  const HEMI = [];
  for (const [r, w] of [[0.4, 1.4], [1.0, 1.0]]) {
    HEMI.push([r, 0, 0, w]);
    for (const [s1, s2] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) HEMI.push([r * 0.6, r * 0.8 * s1, r * 0.8 * s2, w]);
    for (const [s1, s2] of [[1, 1], [-1, 1], [1, -1], [-1, -1]]) HEMI.push([r * 0.45, r * 0.63 * s1, r * 0.63 * s2, w * 0.8]);
  }
  const HEMI_W = HEMI.reduce((s, h) => s + h[3], 0);
  function occlusion(p, n, t1, t2, occ) {
    let hit = 0;
    for (const [a, b, c, w] of HEMI) {
      const q = [0, 1, 2].map(i => p[i] + n[i] * (a + 0.02) + t1[i] * b + t2[i] * c);
      for (const o of occ) {
        if (q[0] > o.a[0] && q[0] < o.b[0] && q[1] > o.a[1] && q[1] < o.b[1] && q[2] > o.a[2] && q[2] < o.b[2]) { hit += w; break; }
      }
    }
    return hit / HEMI_W;
  }

  // ---------------------------------------------------------------------------------------------------------------- material shaders
  // Each returns a tone offset from the material's own tone (0), or { ink: true }, or { rgb } for a colour of its own, or { mat, t } to shade
  // through another ramp. ctx: p (keep point), f, n, h (the face's world-horizontal coordinate), y, u/v (units from the face's top-left),
  // su/sv (its size), part, cube box a/b.
  const isSide = f => f !== 'up' && f !== 'down';
  function cobble(ctx, cell) {
    const [s, t] = isSide(ctx.f) ? [ctx.h, ctx.p[1]] : [ctx.p[0], ctx.p[2]];
    const gx = Math.floor(s / cell), gy = Math.floor(t / cell);
    let d1 = 9, d2 = 9, best = null;
    for (let i = -1; i <= 1; i++) for (let j = -1; j <= 1; j++) {
      const cx = gx + i, cy = gy + j;
      const px = (cx + 0.2 + 0.6 * hash(cx, cy, 11)) * cell, py = (cy + 0.2 + 0.6 * hash(cx, cy, 12)) * cell;
      const d = Math.hypot(s - px, (t - py) * 1.15);
      if (d < d1) { d2 = d1; d1 = d; best = [cx, cy, px, py]; } else if (d < d2) d2 = d;
    }
    const edge = d2 - d1;
    if (edge < 0.22) return -3;
    const [cx, cy, px, py] = best;
    const dx = (s - px) / cell, dy = (t - py) / cell;               // t runs up the face (or toward +z on top)
    const tint = hash(cx, cy, 13) < 0.2 ? -1 : hash(cx, cy, 14) < 0.15 ? 1 : 0;
    const lit = -dx * 0.55 + dy * 0.85;
    if (edge < 0.45) return (lit > 0.05 ? 1 : -1) + tint;          // the stone's rounded rim
    return (lit > 0.32 ? 1 : lit < -0.3 ? -1 : 0) + tint;
  }
  function courses(ctx, rowH, blockW, rgbRamp) {                    // carved stone blocks, bevelled
    const y = ctx.p[1], s = isSide(ctx.f) ? ctx.h : ctx.p[0] + ctx.p[2];
    const row = Math.floor(y / rowH), ly = y - row * rowH;
    const off = (row % 2) * blockW / 2, col = Math.floor((s + off) / blockW), lx = s + off - col * blockW;
    if (ly < 0.25 || lx < 0.25) return -2;                           // mortar, a step off ink (critique: too much near-black)
    const tint = hash(col, row, 21) < 0.18 ? -1 : hash(col, row, 22) < 0.12 ? 1 : 0;
    if (ly > rowH - 0.25) return 1 + tint;                           // lit top bevel
    if (lx < 0.5) return 1 + tint;                                   // lit left bevel
    if (ly < 0.5 || lx > blockW - 0.25) return -1 + tint;            // shaded foot and right
    return tint;
  }
  function plaster(ctx) {
    const { f, h, p } = ctx;
    const y = p[1];
    // quoins: big dressed stones up the gate's and the walls' outer corners
    if (isSide(f) && (ctx.part === 'gate' || ctx.part === 'walls') && ctx.su >= 5 && ctx.sv >= 4) {
      const row = Math.floor(y / 1.5), ly = y - row * 1.5, wq = row % 2 ? 1.4 : 2.2;
      for (const d of [ctx.open.left ? ctx.u : 99, ctx.open.right ? ctx.su - ctx.u : 99]) {
        if (d < wq) {
          if (ly < 0.25) return { mat: 'stone', t: -2 };
          if (d > wq - 0.25) return { mat: 'stone', t: -2 };
          if (ly > 1.25) return { mat: 'stone', t: 2 };
          return { mat: 'stone', t: d < 0.5 ? 1 : 0 };
        }
      }
    }
    if (!isSide(f)) return 0;                                        // tops stay clean (critique: blotches on merlons read as dirt)
    const stain = vnoise(h * 0.28, y * 0.28, 5);
    // chipped plaster showing brick, only in deliberate clusters: at a face's real corners and along its foot, where wear would be
    const nearCorner = (ctx.open.left && ctx.u < 2.6) || (ctx.open.right && ctx.su - ctx.u < 2.6);
    const nearFoot = ctx.sv - ctx.v < 2.2;
    if (ctx.su >= 4 && ctx.sv >= 4 && (nearCorner || nearFoot) && stain < 0.42) {
      const row = Math.floor(y / 1.0), off = (row % 2) * 1.1, col = Math.floor((h + off) / 2.2);
      const lx = h + off - col * 2.2, ly = y - row;
      if (hash(col, row, 31) < 0.6) {
        if (ly < 0.25 || lx < 0.25) return { mat: 'stone', t: -2 };
        if (ly > 0.75) return { mat: 'stone', t: 1 };
        return { mat: 'stone', t: lx < 0.5 ? 0 : -1 };
      }
      return -1;                                                     // the chipped rim round them
    }
    if (stain > 0.78) return 1;                                      // sunlit patches
    if (stain < 0.3) return -1;
    return 0;
  }
  function planks(ctx, vertical) {
    const { p, f } = ctx;
    let along, across;
    if (isSide(f)) { if (vertical || ctx.sv > ctx.su) { along = p[1]; across = ctx.h; } else { along = ctx.h; across = p[1]; } }
    else { if (ctx.su >= ctx.sv) { along = p[0]; across = p[2]; } else { along = p[2]; across = p[0]; } }
    const k = Math.floor(across / 1.0), lc = across - k;
    if (lc < 0.25) return { ink: true };
    if (lc < 0.5) return 1;
    const seg = Math.floor((along + hash(k, 0, 41) * 4) / 4.5);
    const la = along + hash(k, 0, 41) * 4 - seg * 4.5;
    if (la < 0.25) return -3;                                        // a plank end
    const kn = hash(k, seg, 42);
    if (kn < 0.3) {                                                  // a knot
      const kx = 0.5 + 0.25, ky = 1 + kn * 8;
      const d = Math.hypot((lc - kx) * 2.2, (la - ky) * 1.0);
      if (d < 0.35) return -2;
      if (d < 0.6) return -1;
    }
    const g = Math.sin(along * 0.9 + hash(k, seg, 43) * 6.3 + Math.sin(along * 0.35 + k) * 1.6);
    if (g > 0.9) return -1;                                          // grain
    if (g < -0.93) return 1;
    return 0;
  }
  // Shingles (critique: tabs read as bricks): the steps themselves are the rows, so each row is a clean band, a lit lip, the body and a
  // soft shadow under it, with a soft rib every two units instead of hard joints. Tops run their rows in from the plane's outline.
  function shingles(ctx) {
    const { f } = ctx;
    if (f === 'down') return 1;                                      // bounce light under the eaves (the game halves undersides anyway)
    let ly, s;
    if (isSide(f)) { ly = ctx.v - Math.floor(ctx.v + 1e-4); s = ctx.h; }
    else {
      const { p } = ctx, E = ctx.extent;
      const dx = Math.min(p[0] - E[0], E[1] - p[0]), dz = Math.min(p[2] - E[2], E[3] - p[2]);
      const dist = Math.min(dx, dz);
      ly = 1 - (dist - Math.floor(dist)); s = dx < dz ? p[2] : p[0];
    }
    if (ly < 0.25) return 1;                                         // the lit lip
    if (ly > 0.75) return -1;                                        // the soft shadow under the row
    return (((s % 2) + 2) % 2) < 0.25 ? -1 : 0;                      // the body, a soft rib every two units
  }
  // one big gradient over a whole hat: lighter toward the tip, as if lit from the sky
  const hatForm = ctx => {
    const t = (ctx.p[1] - 20.5) / 15;
    return t > 0.62 ? 1 : 0;
  };
  function gold(ctx) {
    const { f, u, v, su, sv } = ctx;
    const s = isSide(f) ? ctx.h + ctx.p[1] * 0.8 : ctx.p[0] + ctx.p[2] * 0.8;
    const m = ((s % 4.5) + 4.5) % 4.5;
    if (su >= CFG.sparkleMin && sv >= CFG.sparkleMin) {              // a sparkle on bigger pieces
      const sx = Math.floor(su * 0.3 * 4) / 4 + 0.125, sy = Math.floor(sv * 0.35 * 4) / 4 + 0.125;
      const dx = Math.abs(u - sx), dy = Math.abs(v - sy);
      if ((dx < 0.13 && dy < 0.4) || (dy < 0.13 && dx < 0.4)) return 3;
    }
    if (isSide(f) && v > sv - 0.26 && sv >= 0.75) return -2;
    if (isSide(f) && v < 0.26 && sv >= 0.75) return 2;
    if (m < 0.5) return 2;                                           // the toon shine band
    if (m < 0.9) return 1;
    if (m > 3.4) return -1;
    return 0;
  }
  function iron(ctx) {
    const { u, v, su, sv } = ctx;
    if (su >= 1.2 && sv >= 1.2) {                                    // rivets in the corners
      for (const [rx, ry] of [[0.35, 0.35], [su - 0.35, 0.35], [0.35, sv - 0.35], [su - 0.35, sv - 0.35]]) {
        const dx = u - rx, dy = v - ry;
        if (Math.abs(dx) < 0.25 && Math.abs(dy) < 0.25) return dx + dy < 0 ? 2 : -1;
      }
    }
    return v / Math.max(sv, 0.01) > 0.6 ? -1 : 0;
  }
  function cloth(ctx) {
    const fold = Math.sin(ctx.h * Math.PI / 1.2);
    if (isSide(ctx.f) && ctx.v < 0.3) return -1;                    // shadow under the rod
    return fold > 0.55 ? 1 : fold < -0.6 ? -1 : 0;
  }
  // Crystals (critique: per-face triangles read as camouflage): each face takes one tone by the way it looks, a lit bevel along the top of
  // the side faces, and one glint on the body's front.
  const FACING = { up: 2, south: 1, west: 1, east: 0, north: -1, down: -2 };
  function facets(ctx) {
    let t = FACING[ctx.f];
    if (isSide(ctx.f) && ctx.v < 0.3) t += 1;                        // the bevel
    if (ctx.f === 'south' && ctx.su > 1.5 && ctx.sv > 1.5) {         // the glint, upper left of the front (crystal bodies and set gems alike)
      const gu = ctx.u / ctx.su, gv = ctx.v / ctx.sv;
      if (gu > 0.16 && gu < 0.4 && gv > 0.14 && gv < (ctx.sv > 3 ? 0.28 : 0.4)) return 3;
      if (ctx.sv <= 3 && gu + gv > 1.35) return t - 1;              // a set gem: its far corner falls away
    }
    return t;
  }
  function windowGlow(ctx) {
    const fu = ctx.u / ctx.su, fv = ctx.v / ctx.sv;
    const streak = fu - fv * 0.7;
    if (streak > 0.18 && streak < 0.36 && fv < 0.75) return 3;
    const g = 2 - fv * 2.6 - fu * 0.6;
    return g > 1.2 ? 2 : g > 0.2 ? 1 : 0;
  }
  function coinBed(ctx) {
    const s = ctx.p[0], t = ctx.p[2];
    const cell = 1.3, gx = Math.floor(s / cell), gy = Math.floor(t / cell);
    for (const [i, j] of [[0, 0], [1, 0], [0, 1], [-1, 0], [0, -1]]) {
      const cx = gx + i, cy = gy + j;
      const px = (cx + 0.5 + 0.35 * (hash(cx, cy, 61) - 0.5)) * cell, py = (cy + 0.5 + 0.35 * (hash(cx, cy, 62) - 0.5)) * cell;
      const d = Math.hypot(s - px, t - py);
      if (d < 0.6) return d > 0.45 ? (t < py ? 2 : -2) : (s - px + t - py < -0.3 ? 2 : 0);
    }
    return -2;
  }
  function coinRim(ctx) {
    const y = ctx.p[1], ly = y - Math.floor(y + 1e-4);
    if (ly > 0.74) return 2;                                         // each coin's lit top edge
    if (ly < 0.25) return -3;                                        // the seam under it
    return (Math.floor(ctx.h * 4) % 2) ? -1 : 0;                     // milled edge
  }
  function coinFace(ctx) {                                           // centred on the coin (its three boxes share a middle)
    const m = /@(-?[\d.]+),(-?[\d.]+)/.exec(ctx.part);
    const cx = m ? +m[1] : (ctx.a[0] + ctx.b[0]) / 2, cz = m ? +m[2] : (ctx.a[2] + ctx.b[2]) / 2;
    const dx = (ctx.p[0] - cx) / 1.4, dz = (ctx.p[2] - cz) / 1.4, d = Math.hypot(dx, dz);
    if (d > 0.84) return -2;                                         // the rim's inner groove
    if (d > 0.7) return dx + dz < 0 ? 2 : 0;
    // a stamped five-point star
    const ang = Math.atan2(dz, dx) + Math.PI / 2, k = Math.cos(5 * ang) * 0.5 + 0.5;
    const r = 0.26 + 0.22 * k;
    if (d < r) return dx + dz < 0 ? 2 : 1;
    if (d < r + 0.12) return -1;
    return 0;
  }
  function rope(ctx) {
    const k = Math.floor((ctx.v + ctx.u) * 4 + 1000) % 3;
    return k === 0 ? -2 : k === 1 ? 1 : 0;
  }
  function band(ctx) {
    if (!isSide(ctx.f)) return 1;
    if (ctx.v < 0.26) return 2;
    if (ctx.v > ctx.sv - 0.26) return -2;
    const m = ((ctx.h % 1.6) + 1.6) % 1.6 - 0.8, dv = ctx.v - ctx.sv / 2, d = Math.hypot(m, dv);
    if (d < 0.28) return m + dv < 0 ? 2 : 1;                         // round studs round the band (diamonds clipped into T shapes)
    return d < 0.4 ? -1 : 0;
  }
  // ---- the Gate Altars' stone (tools/tower_gen/gate_altar_bb)
  function polished(ctx) {                                         // smooth marble: a few soft veins, never speckle
    const s = isSide(ctx.f) ? ctx.h + ctx.p[1] * 0.6 : ctx.p[0] + ctx.p[2] * 0.6;
    if (ctx.part === 'dial' && ctx.f === 'up') {                     // a sundial engraved round the table's middle
      const dx = ctx.p[0], dz = ctx.p[2], r = Math.hypot(dx, dz), a = Math.atan2(dz, dx);
      const spoke = Math.abs(((a / (Math.PI / 8)) % 1 + 1) % 1 - 0.5) * 2;   // 0 on a spoke's line
      if (r > 4.2 && r < 15.2 && spoke * r < 0.32) return { mat: 'dial_line', t: 0 };
      if (Math.abs(r - 15.6) < 0.25 || Math.abs(r - 9.6) < 0.2) return { mat: 'dial_line', t: -1 };
    }
    const v = vnoise(s * 0.18, (isSide(ctx.f) ? ctx.p[1] : ctx.p[2]) * 0.5, 9);
    return v > 0.78 ? 1 : 0;                                       // only soft highlights: grey patches read as dirt on marble
  }
  function fluted(ctx) {                                           // upright flutes: lit edge, the channel, its shade
    if (!isSide(ctx.f)) return polished(ctx);
    const k = ((ctx.h % 1.5) + 1.5) % 1.5;
    return k < 0.25 ? 2 : k < 0.5 ? 0 : k < 1.0 ? -1 : k < 1.25 ? -2 : 0;
  }
  function moss(ctx) {                                             // soft clumps, lit on top
    const s = isSide(ctx.f) ? ctx.h : ctx.p[0], t = isSide(ctx.f) ? ctx.p[1] : ctx.p[2];
    const v = vnoise(s * 0.6, t * 0.6, 17);
    if (isSide(ctx.f) && ctx.v > ctx.sv - 0.5 && hash(Math.floor(s * 2), 0, 18) < 0.5) return -2;   // ragged hanging edge
    return v > 0.62 ? 1 : v < 0.3 ? -1 : 0;
  }
  const SHADER = {
    courses: c => courses(c, 1.25, 3.0), polished, fluted, moss,
    plaster: c => c.mat === 'plaster' ? plaster(c) : courses(c, 1.0, 2.5),
    cobble: c => cobble(c, c.mat === 'cobble_dk' ? 3.0 : 2.6),      // big cobbles: small ones read as gravel (critique)
    roof: c => shingles(c) + (c.part.startsWith('hat_') ? hatForm(c) : 0),
    gold, wood: c => planks(c, c.part === 'gate'), cloth, crystal: facets, window: windowGlow,
    glow: c => { const fu = c.u / c.su - 0.5, fv = c.v / c.sv - 0.5; return Math.hypot(fu, fv) < 0.35 ? 2 : 1; },
    rope, coinrim: coinRim, coinface: coinFace, coins: coinBed,
    flat: c => c.mat.startsWith('band_') ? band(c) : c.mat === 'iron' ? iron(c) : 0,
  };
  const OUTLINED = new Set(['plaster', 'cobble', 'gold', 'wood', 'cloth', 'flat', 'courses', 'polished', 'fluted', 'moss']);   // roofs draw their own shingle edges

  // ---- emblems, one a tower, upscaled to 12 x 12 with an ink outline, on the banner's top panel
  const EMBLEM = {
    neutral: ['..11..', '..11..', '111111', '.1111.', '.1..1.', '1....1'],     // a star
    rootvale: ['....11', '..1111', '.11111', '.1111.', '.11...', '1.....'],    // a leaf
    tideforge: ['..11..', '..11..', '.1111.', '111111', '111111', '.1111.'],   // a drop of water
    duskvale: ['..111.', '.11...', '11....', '11....', '.11...', '..111.'],    // a crescent moon
  };

  // ---------------------------------------------------------------------------------------------------------------- lay out
  const faces = [];
  for (const c of cubes) {
    const [part, mat] = c.name.split('|');
    const { a, b } = info.get(c);
    for (const f of ['north', 'south', 'west', 'east', 'up', 'down']) {
      if (c.faces[f].texture === null) continue;
      const [su, sv] = faceSize(a, b, f);
      if (su <= 1e-6 || sv <= 1e-6) continue;
      faces.push({ c, f, part, mat, su, sv, w: Math.max(1, Math.ceil(su * PX - 1e-6)), h: Math.max(1, Math.ceil(sv * PX - 1e-6)) });
    }
  }
  faces.sort((p, q) => q.h - p.h || q.w - p.w);
  let x = PAD, y = PAD, shelf = 0;
  for (const F of faces) {
    if (x + F.w + PAD > W) { x = PAD; y += shelf + 2 * PAD; shelf = 0; }
    F.x = x; F.y = y;
    x += F.w + 2 * PAD;
    shelf = Math.max(shelf, F.h);
  }
  let H = 16;
  while (H < y + shelf + PAD) H *= 2;

  // ---------------------------------------------------------------------------------------------------------------- seams
  // After disjoint.js a surface may be several touching pieces. An edge is drawn (ink, lip, rim, quoin) only where it is a silhouette:
  // not where the same surface carries on in a coplanar piece of the same material, nor where it runs into the same material.
  const planeKey = (f, c) => { const [ax, s] = { north: [2, 0], south: [2, 1], west: [0, 0], east: [0, 1], down: [1, 0], up: [1, 1] }[f];
    const I = info.get(c); return f + ':' + (s ? I.b[ax] : I.a[ax]).toFixed(3); };
  const planes = new Map();
  for (const F of faces) { const k = planeKey(F.f, F.c); if (!planes.has(k)) planes.set(k, []); planes.get(k).push(F); }
  const onFace = (q, F) => { const I = info.get(F.c); return [0, 1, 2].every(i => I.a[i] - 1e-3 <= q[i] && q[i] <= I.b[i] + 1e-3); };
  const sameMatInside = (q, mat, self) => cubes.some(o => o !== self && !info.get(o).rot && o.name.split('|')[1] === mat &&
    [0, 1, 2].every(i => info.get(o).a[i] + 1e-3 < q[i] && q[i] < info.get(o).b[i] - 1e-3));
  for (const F of faces) {
    const I = info.get(F.c), P = facePoint(I.a, I.b, F.f), list = planes.get(planeKey(F.f, F.c));
    const du = 0.06 / F.su, dv = 0.06 / F.sv;
    const carriesOn = pts => pts.filter(q => list.some(G => G !== F && G.mat === F.mat && onFace(q, G)) || sameMatInside(q, F.mat, F.c)).length >= 2;
    const along = t => [0.2, 0.5, 0.8].map(t);
    F.open = {
      top: !carriesOn(along(k => P(k, -dv))), bottom: !carriesOn(along(k => P(k, 1 + dv))),
      left: !carriesOn(along(k => P(-du, k))), right: !carriesOn(along(k => P(1 + du, k))),
    };
  }
  // each up-facing plane's outline, per part and material (shingle rows on the roof's tops run in from it)
  const extents = new Map();
  for (const F of faces) {
    if (F.f !== 'up') continue;
    const I = info.get(F.c), k = F.part + ':' + F.mat + ':' + I.b[1].toFixed(3);
    const E = extents.get(k) || [Infinity, -Infinity, Infinity, -Infinity];
    E[0] = Math.min(E[0], I.a[0]); E[1] = Math.max(E[1], I.b[0]); E[2] = Math.min(E[2], I.a[2]); E[3] = Math.max(E[3], I.b[2]);
    extents.set(k, E);
  }

  // ---------------------------------------------------------------------------------------------------------------- paint
  const img = new ImageData(W, H);
  const put = (px, py, rgb) => { const i = (py * W + px) * 4; const c = to255(rgb); img.data[i] = c[0]; img.data[i + 1] = c[1]; img.data[i + 2] = c[2]; img.data[i + 3] = 255; };
  const occCache = new Map();
  let aoTexels = 0;
  for (const F of faces) {
    const { c, f, mat, part } = F;
    const I = info.get(c);
    const kind = MATS[mat].kind, glow = MATS[mat].glow;
    const P = facePoint(I.a, I.b, f);
    const n = NORMAL[f];
    const t1 = n[0] ? [0, 1, 0] : [1, 0, 0], t2 = n[2] ? [0, 1, 0] : n[1] ? [0, 0, 1] : [0, 0, 1];
    if (!occCache.has(c)) occCache.set(c, I.rot ? [] : occludersFor(c));
    const occ = occCache.get(c);
    const hu = F.su * PX, hv = F.sv * PX;
    F.extent = f === 'up' ? extents.get(part + ':' + mat + ':' + I.b[1].toFixed(3)) : null;
    const shader = SHADER[kind] || (() => 0);
    const doAO = !glow && !I.rot && occ.length > 0;
    for (let j = 0; j < F.h; j++) {
      for (let i = 0; i < F.w; i++) {
        const fu = Math.min(1, (i + 0.5) / hu), fv = Math.min(1, (j + 0.5) / hv);
        const p = P(fu, fv);
        const ctx = { p, f, n, part, mat, a: I.a, b: I.b, u: fu * F.su, v: fv * F.sv, su: F.su, sv: F.sv, open: F.open, extent: F.extent,
                      h: f === 'north' || f === 'south' ? p[0] : p[2] };
        let r = shader(ctx);
        let rampOf = RAMP[mat], t = 0, rgb = null, ink = false;
        if (typeof r === 'number') t = r;
        else if (r.ink) ink = true;
        else if (r.rgb) rgb = r.rgb;
        else { rampOf = RAMP[r.mat]; t = r.t; }
        // the cartoon outline: an ink line at a side face's foot, a lit lip on top, a lit rim round tops
        if (OUTLINED.has(kind) && isSide(f)) {
          const lastRow = j >= Math.floor(hv - 1e-6) - (hv % 1 > 0.5 ? 0 : 1);
          const lastCol = i >= Math.floor(hu - 1e-6) - (hu % 1 > 0.5 ? 0 : 1);
          const inkRows = kind === 'gold' ? 0 : 1;                       // gold keeps a 1-texel foot; its shine carries the form
          if (F.open.bottom && F.sv >= 1.0 && j >= Math.floor(hv - 1e-6) - inkRows - (hv % 1 > 0.5 ? 0 : 1)) ink = true;
          else if (F.open.bottom && F.sv >= 0.5 && lastRow) t = Math.min(t, -2);
          else if (F.open.top && F.sv >= 0.75 && j === 0) t = Math.max(t, 2);
          else if (F.su >= 1.0 && ((i === 0 && F.open.left) || (lastCol && F.open.right))) t -= 1;
        } else if (OUTLINED.has(kind) && f === 'up') {
          if ((F.su >= 1 && ((i === 0 && F.open.left) || (i === F.w - 1 && F.open.right))) ||
              (F.sv >= 1 && ((j === 0 && F.open.top) || (j === F.h - 1 && F.open.bottom)))) t = Math.max(t, 2);
        }
        // ambient occlusion, in two clean steps
        if (doAO && !ink && !rgb) {
          const o = occlusion(p, n, t1, t2, occ);
          aoTexels++;
          if (o > 0.42) t -= 2; else if (o > 0.16) t -= 1;
        }
        const col = rgb || (ink ? INKS[mat] : rampOf[Math.max(0, Math.min(6, Math.round(3 + t)))]);
        put(F.x + i, F.y + j, col);
      }
    }
    // the banner's emblem, on the outward face of its top cloth panel
    if (part.startsWith('banner_') && kind === 'cloth' && isSide(f) && F.su >= 3.9 && F.sv >= 3.3) {
      const E = EMBLEM[part.slice(7)];
      if (E) {
        const S = 2, ox = F.x + Math.round((hu - 6 * S) / 2), oy = F.y + Math.round((hv - 6 * S) / 2);
        const on = (i, j) => { const ci = Math.floor(i / S), cj = Math.floor(j / S); return i >= 0 && j >= 0 && ci < 6 && cj < 6 && E[cj][ci] === '1'; };
        for (let j = -1; j <= 6 * S; j++) for (let i = -1; i <= 6 * S; i++) {
          if (on(i, j)) put(ox + i, oy + j, (i + j) % 7 === 0 && j < 6 ? mix(CREAM, [1, 1, 1], 0.6) : CREAM);
          else if (on(i + 1, j) || on(i - 1, j) || on(i, j + 1) || on(i, j - 1)) put(ox + i, oy + j, INKS[mat]);
        }
      }
    }
    // extrude the patch's border into its padding, so mipmaps and sub-texel UVs never sample a neighbour
    for (let k = 1; k <= PAD; k++) {
      for (let i = -k; i < F.w + k; i++) {
        const ci = Math.max(0, Math.min(F.w - 1, i));
        copyPx(F.x + ci, F.y, F.x + i, F.y - k); copyPx(F.x + ci, F.y + F.h - 1, F.x + i, F.y + F.h - 1 + k);
      }
      for (let j = 0; j < F.h; j++) { copyPx(F.x, F.y + j, F.x - k, F.y + j); copyPx(F.x + F.w - 1, F.y + j, F.x + F.w - 1 + k, F.y + j); }
    }
  }
  function copyPx(sx, sy, dx, dy) {
    if (dx < 0 || dy < 0 || dx >= W || dy >= H) return;
    const s = (sy * W + sx) * 4, d = (dy * W + dx) * 4;
    for (let k = 0; k < 4; k++) img.data[d + k] = img.data[s + k];
  }

  // ---------------------------------------------------------------------------------------------------------------- write
  const canvas = document.createElement('canvas');
  canvas.width = W; canvas.height = H;
  canvas.getContext('2d').putImageData(img, 0, 0);
  const url = canvas.toDataURL('image/png');
  fs.writeFileSync(ROOT + CFG.out, Buffer.from(url.split(',')[1], 'base64'));
  for (const t of [...Texture.all]) t.remove(true);
  const tex = new Texture({ name: CFG.out }).fromDataURL(url).add(false);   // from memory: a path would hit Blockbench's image cache
  Project.texture_width = W;
  Project.texture_height = H;
  for (const F of faces) {
    const fc = F.c.faces[F.f];
    fc.texture = tex.uuid;
    fc.uv = [F.x, F.y, F.x + F.su * PX, F.y + F.sv * PX];
    fc.rotation = 0;
  }
  Canvas.updateAll();
  return { faces: faces.length, atlas: W + ' x ' + H, used: Math.round(100 * faces.reduce((s, F) => s + (F.w + 2) * (F.h + 2), 0) / (W * H)) + '%', aoTexels };
})();
