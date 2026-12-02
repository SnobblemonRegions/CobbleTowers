// Records Hall: writes a tower's trophy case (from trophy_case_<tower>) or the shared medals and light pool (from trophy_medals, pass
// 'medals'), after bake.js.
//   eval(require('fs').readFileSync('<repo>/tools/tower_gen/trophy_bb/export_case.js', 'utf8'))('neutral')
//
// The case is bigger than an item model allows, so it is cut on a 48-unit grid from (-80, 0, -16) into chunks, each its own model
// trophy/<tower>/case_<i>_<j>_<k> (and _glow for its lit strips) drawn round the chunk's middle, as trophy_export.py did; a box crossing a
// grid line is cut there, each piece keeping its own part of the baked faces and dropping the face on the cut. Where every chunk's middle
// sits goes into trophy.json's "case" list. Texture: textures/item/trophy/<tower>_case_bb.png.
// The medals are written round their own middle (8, 8, 8) as trophy/common/medal_<a|b|dark> and pool, texture trophy/common_bb.png.
// Refuses to write anything a vanilla client would reject (no faces, outside -16..32).
(function (what) {
  const fs = require('fs');
  const REPO = (window.TOWERS_REPO ? window.TOWERS_REPO.replace(/\\/g, '/').replace(/\/?$/, '/') : (() => { throw new Error('Set window.TOWERS_REPO to the repo root first (README.md)'); })());
  const RES = REPO + 'src/main/resources/';
  const LAYOUT = RES + 'data/cobbletowers/cobbletowers/hub/trophy.json';
  const O = [8, 0, 8], CHUNK = 48, GRID0 = [-80, 0, -16];
  const W = Project.texture_width, H = Project.texture_height;
  const r4 = v => Math.round(v * 10000) / 10000;
  const problems = [];
  const medals = what === 'medals';
  const TEX_ID = medals ? 'cobbletowers:item/trophy/common_bb' : 'cobbletowers:item/trophy/' + what + '_case_bb';
  const TEXTURE = RES + 'assets/cobbletowers/textures/item/trophy/' + (medals ? 'common_bb' : what + '_case_bb') + '.png';
  const DIR = RES + 'assets/cobbletowers/models/trophy/' + (medals ? 'common' : what) + '/';
  const model = els => JSON.stringify({ textures: { t: TEX_ID, particle: TEX_ID }, elements: els,
    display: { fixed: { rotation: [0, 0, 0], translation: [0, 0, 0], scale: [1, 1, 1] } } }) + '\n';
  // a piece [pa, pb] of cube c (case frame), its faces' uvs cut down to the piece; faces on a cut are dropped
  const FR = {   // (fraction along the face's u, v) for a point on it, as bake.js lays faces out
    north: (A, B, p) => [(B[0] - p[0]) / (B[0] - A[0]), (B[1] - p[1]) / (B[1] - A[1])],
    south: (A, B, p) => [(p[0] - A[0]) / (B[0] - A[0]), (B[1] - p[1]) / (B[1] - A[1])],
    west: (A, B, p) => [(p[2] - A[2]) / (B[2] - A[2]), (B[1] - p[1]) / (B[1] - A[1])],
    east: (A, B, p) => [(B[2] - p[2]) / (B[2] - A[2]), (B[1] - p[1]) / (B[1] - A[1])],
    up: (A, B, p) => [(p[0] - A[0]) / (B[0] - A[0]), (p[2] - A[2]) / (B[2] - A[2])],
    down: (A, B, p) => [(p[0] - A[0]) / (B[0] - A[0]), (B[2] - p[2]) / (B[2] - A[2])],
  };
  const OUTWARD = { north: [2, 0], south: [2, 1], west: [0, 0], east: [0, 1], down: [1, 0], up: [1, 1] };
  function piece(c, A, B, pa, pb, shift, name) {
    const e = { from: pa.map((v, i) => r4(v + shift[i])), to: pb.map((v, i) => r4(v + shift[i])), faces: {} };
    for (const v of e.from.concat(e.to)) if (v < -16 - 1e-6 || v > 32 + 1e-6) { problems.push(name + ': ' + c.name + ' leaves -16..32'); break; }
    for (const f of ['north', 'east', 'south', 'west', 'up', 'down']) {
      const fc = c.faces[f];
      if (fc.texture === null || fc.texture === false) continue;
      const [ax, hi] = OUTWARD[f];
      if (Math.abs((hi ? pb : pa)[ax] - (hi ? B : A)[ax]) > 1e-6) continue;          // this side of the piece is a cut, inside the box
      const corners = [pa, pb];
      const [fu0, fv0] = FR[f](A, B, [0, 1, 2].map(i => i === ax ? (hi ? pb : pa)[i] : corners[0][i]));
      const [fu1, fv1] = FR[f](A, B, [0, 1, 2].map(i => i === ax ? (hi ? pb : pa)[i] : corners[1][i]));
      const [u0, v0, u1, v1] = fc.uv;
      const U = t => u0 + (u1 - u0) * t, V = t => v0 + (v1 - v0) * t;
      const ua = U(Math.min(fu0, fu1)), ub = U(Math.max(fu0, fu1)), va = V(Math.min(fv0, fv1)), vb = V(Math.max(fv0, fv1));
      e.faces[f] = { uv: [r4(ua * 16 / W), r4(va * 16 / H), r4(ub * 16 / W), r4(vb * 16 / H)], texture: '#t' };
    }
    return Object.keys(e.faces).length ? e : null;
  }
  const cubesOf = name => { const g = Group.all.find(g => g.name === name && !(g.parent instanceof Group)); const out = []; if (g) g.forEachChild(c => out.push(c), Cube); return out; };
  if (medals) {
    const out = {};
    ['medal_a', 'medal_b', 'medal_dark', 'pool'].forEach(name => {
      const at = name === 'pool' ? [0, 0, -20] : [(['medal_a', 'medal_b', 'medal_dark'].indexOf(name) - 1) * 16, 0, 0];
      const shift = [8 - at[0], 8 - at[1], 8 - at[2]];
      out[name] = cubesOf(name).map(c => {
        if (c.rotation.some(v => v !== 0)) { problems.push(c.name + ' is turned'); return null; }   // as the case: piece() writes no rotation
        const A = c.from.map((v, i) => v - O[i]), B = c.to.map((v, i) => v - O[i]); return piece(c, A, B, A, B, shift, name); }).filter(Boolean);
    });
    if (problems.length) return { written: false, problems };
    for (const [name, els] of Object.entries(out)) fs.writeFileSync(DIR + name + '.json', model(els));
    fs.writeFileSync(TEXTURE, Buffer.from(Texture.all[0].getDataURL().split(',')[1], 'base64'));
    return { written: true, medals: Object.fromEntries(Object.entries(out).map(([k, v]) => [k, v.length])) };
  }
  const bins = new Map();
  for (const [group, glow] of [['case', false], ['case_glow', true]]) {
    for (const c of cubesOf(group)) {
      const A = c.from.map((v, i) => v - O[i]), B = c.to.map((v, i) => v - O[i]);
      if (c.rotation.some(v => v !== 0)) { problems.push(c.name + ' is turned'); continue; }
      const cuts = [0, 1, 2].map(i => { const xs = [A[i]]; for (let g = GRID0[i] + CHUNK * Math.ceil((A[i] - GRID0[i]) / CHUNK + 1e-9); g < B[i] - 1e-6; g += CHUNK) xs.push(g); xs.push(B[i]); return xs; });
      for (let a = 0; a < cuts[0].length - 1; a++) for (let b = 0; b < cuts[1].length - 1; b++) for (let d = 0; d < cuts[2].length - 1; d++) {
        const pa = [cuts[0][a], cuts[1][b], cuts[2][d]], pb = [cuts[0][a + 1], cuts[1][b + 1], cuts[2][d + 1]];
        if ([0, 1, 2].some(i => pb[i] - pa[i] <= 1e-6)) continue;
        const k = [0, 1, 2].map(i => Math.floor((pa[i] - GRID0[i]) / CHUNK + 1e-6));
        const centre = k.map((v, i) => GRID0[i] + (v + 0.5) * CHUNK);
        const name = 'case_' + k.join('_') + (glow ? '_glow' : '');
        const e = piece(c, A, B, pa, pb, centre.map(v => 8 - v), name);
        if (!e) continue;
        if (!bins.has(name)) bins.set(name, { centre, glow, els: [] });
        bins.get(name).els.push(e);
      }
    }
  }
  if (problems.length) return { written: false, problems: problems.slice(0, 20) };
  for (const f of fs.readdirSync(DIR)) if (f.startsWith('case')) fs.unlinkSync(DIR + f);
  const list = [];
  for (const [name, b] of [...bins.entries()].sort()) {
    fs.writeFileSync(DIR + name + '.json', model(b.els));
    list.push([name, ...b.centre.map(v => r4(v / 16)), b.glow]);
  }
  const layout = JSON.parse(fs.readFileSync(LAYOUT, 'utf8'));
  layout.case[what] = list;
  fs.writeFileSync(LAYOUT, JSON.stringify(layout, null, 2) + '\n');
  fs.writeFileSync(TEXTURE, Buffer.from(Texture.all[0].getDataURL().split(',')[1], 'base64'));
  return { written: true, tower: what, atlas: W + ' x ' + H, chunks: list.length, elements: list.reduce((s, l) => s + bins.get(l[0]).els.length, 0) };
})
