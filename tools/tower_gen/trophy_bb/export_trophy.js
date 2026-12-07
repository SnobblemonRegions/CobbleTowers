// Records Hall trophies: writes one tower's thirty ladder trophies from its open Blockbench project (trophies_<tower>), after bake.js.
//   eval(require('fs').readFileSync('<repo>/tools/tower_gen/trophy_bb/export_trophy.js', 'utf8'))('neutral')
//
// The mod asks for trophy/<tower>/<family>_<tier> and, when trophy.json's "glow" lists it, <family>_<tier>_glow (TrophyModels). It stands a
// trophy's display foot_up (0.75 block) over its foot and spins it, so each is written with its foot at (8, -4, 8). They take their own baked
// texture, textures/item/trophy/<tower>_bb.png. Rewrites the tower's "glow" list in trophy.json and removes _glow models no trophy has now.
// Refuses to write anything a vanilla client would reject: an element with no faces, outside -16..32, or turned other than one axis in
// 22.5-degree steps.
(function (tower) {
  const fs = require('fs');
  const REPO = (window.TOWERS_REPO ? window.TOWERS_REPO.replace(/\\/g, '/').replace(/\/?$/, '/') : (() => { throw new Error('Set window.TOWERS_REPO to the repo root first (README.md)'); })());
  const MODELS = REPO + 'src/main/resources/assets/cobbletowers/models/trophy/' + tower + '/';
  const TEXTURE = REPO + 'src/main/resources/assets/cobbletowers/textures/item/trophy/' + tower + '_bb.png';
  const LAYOUT = REPO + 'src/main/resources/data/cobbletowers/cobbletowers/hub/trophy.json';
  const TEX_ID = 'cobbletowers:item/trophy/' + tower + '_bb';
  const FAMILIES = ['depth', 'flawless', 'speed', 'solo', 'challenger', 'score'];
  const TIERS = ['stone', 'bronze', 'silver', 'gold', 'ascended'];
  const GRID = { x: 36, z: 32 };                       // as trophy.js lays them out
  const O = [8, 0, 8], FOOT = [8, -4, 8];
  const W = Project.texture_width, H = Project.texture_height;
  const r4 = v => Math.round(v * 10000) / 10000;
  const problems = [];
  let dropped = 0;
  function element(c, shift, model) {
    const a = c.from.map((v, i) => v - O[i]), b = c.to.map((v, i) => v - O[i]);
    const e = { from: a.map((v, i) => r4(v + shift[i])), to: b.map((v, i) => r4(v + shift[i])), faces: {} };
    const ax = [0, 1, 2].filter(i => c.rotation[i] !== 0);
    if (ax.length > 1 || (ax.length && (Math.abs(c.rotation[ax[0]]) % 22.5 > 1e-6 || Math.abs(c.rotation[ax[0]]) > 45))) problems.push(model + ': ' + c.name + ' turns ' + c.rotation);
    if (ax.length) e.rotation = { angle: c.rotation[ax[0]], axis: 'xyz'[ax[0]], origin: c.origin.map((v, i) => r4(v - O[i] + shift[i])) };
    for (const v of e.from.concat(e.to)) if (v < -16 - 1e-6 || v > 32 + 1e-6) { problems.push(model + ': ' + c.name + ' leaves -16..32'); break; }
    for (const f of ['north', 'east', 'south', 'west', 'up', 'down']) {
      const fc = c.faces[f];
      if (fc.texture === null || fc.texture === false) continue;
      const [u0, v0, u1, v1] = fc.uv;
      e.faces[f] = { uv: [r4(u0 * 16 / W), r4(v0 * 16 / H), r4(u1 * 16 / W), r4(v1 * 16 / H)], texture: '#t' };
    }
    if (!Object.keys(e.faces).length) { dropped++; return null; }
    return e;
  }
  const out = {};
  FAMILIES.forEach((fam, fi) => TIERS.forEach((t, ti) => {
    const at = [(fi - 2.5) * GRID.x, 0, -ti * GRID.z];
    const shift = FOOT.map((v, i) => v - at[i]);
    for (const name of [fam + '_' + t, fam + '_' + t + '_glow']) {
      const g = Group.all.find(g => g.name === name && !(g.parent instanceof Group));
      if (!g) continue;
      const cubes = []; g.forEachChild(c => cubes.push(c), Cube);
      const els = cubes.map(c => element(c, shift, name)).filter(Boolean);
      if (els.length) out[name] = els;
    }
  }));
  for (const fam of FAMILIES) for (const t of TIERS) if (!out[fam + '_' + t]) problems.push(fam + '_' + t + ': missing');
  if (problems.length) return { written: false, problems: problems.slice(0, 20) };
  for (const f of fs.readdirSync(MODELS)) {
    if (/_glow\.json$/.test(f) && !f.startsWith('case') && !out[f.slice(0, -5)]) fs.unlinkSync(MODELS + f);
  }
  const counts = {};
  for (const [name, els] of Object.entries(out)) {
    counts[name] = els.length;
    fs.writeFileSync(MODELS + name + '.json', JSON.stringify({ textures: { t: TEX_ID, particle: TEX_ID }, elements: els,
      display: { fixed: { rotation: [0, 0, 0], translation: [0, 0, 0], scale: [1, 1, 1] } } }) + '\n');
  }
  const layout = JSON.parse(fs.readFileSync(LAYOUT, 'utf8'));
  layout.glow[tower] = Object.keys(out).filter(n => n.endsWith('_glow')).map(n => n.slice(0, -5)).sort();
  fs.writeFileSync(LAYOUT, JSON.stringify(layout, null, 2) + '\n');
  fs.writeFileSync(TEXTURE, Buffer.from(Texture.all[0].getDataURL().split(',')[1], 'base64'));
  return { written: true, tower, atlas: W + ' x ' + H, models: Object.keys(out).length, glow: layout.glow[tower], faceless_dropped: dropped,
           elements: Object.values(counts).reduce((s, n) => s + n, 0) };
})
