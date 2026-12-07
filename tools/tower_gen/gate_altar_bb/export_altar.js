// Gate Altars: writes one tower's own altar models from its open Blockbench project (gate_altar_<tower>), after bake.js.
//   eval(require('fs').readFileSync('<repo>/tools/tower_gen/gate_altar_bb/export_altar.js', 'utf8'))('neutral')
//
// The mod asks for altar/<tower>/body, body_glow, focus and focus_glow (AltarModels); it shows body and body_glow 1.5 blocks over the floor
// (altar.json body_up), so they are written moved by (8, -16, 8), and the focus centred on its pivot (altar.json <tower>.focus), which it turns
// and bobs. They take their own baked texture, textures/item/altar/<tower>_bb.png: the tower's old atlas (<tower>.png) stays, since the mode
// boards still use it. The shared parts (runes, ready strips, tiles) and the "ref" group are not written. Refuses to write anything a vanilla
// client would reject: an element with no faces, outside -16..32, or turned other than one axis in 22.5-degree steps.
(function (tower) {
  const fs = require('fs');
  const REPO = (window.TOWERS_REPO ? window.TOWERS_REPO.replace(/\\/g, '/').replace(/\/?$/, '/') : (() => { throw new Error('Set window.TOWERS_REPO to the repo root first (README.md)'); })());
  const seed = JSON.parse(fs.readFileSync(REPO + 'tools/tower_gen/gate_altar_bb/seed_altar.json', 'utf8'));
  const MODELS = REPO + 'src/main/resources/assets/cobbletowers/models/altar/' + tower + '/';
  const TEXTURE = REPO + 'src/main/resources/assets/cobbletowers/textures/item/altar/' + tower + '_bb.png';
  const TEX_ID = 'cobbletowers:item/altar/' + tower + '_bb';
  const O = [8, 0, 8], BODY = [8, -16, 8];
  const pivot = seed.layout.focus[tower].map(v => v * 16);
  const FOCUS = [8 - pivot[0], 8 - pivot[1], 8 - pivot[2]];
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
  for (const [name, shift] of [['body', BODY], ['body_glow', BODY], ['focus', FOCUS], ['focus_glow', FOCUS]]) {
    const g = Group.all.find(g => g.name === name && !(g.parent instanceof Group));
    const cubes = []; if (g) g.forEachChild(c => cubes.push(c), Cube);
    out[name] = cubes.map(c => element(c, shift, name)).filter(Boolean);
  }
  if (problems.length) return { written: false, problems };
  const counts = {};
  for (const [name, els] of Object.entries(out)) {
    counts[name] = els.length;
    fs.writeFileSync(MODELS + name + '.json', JSON.stringify({ textures: { t: TEX_ID, particle: TEX_ID }, elements: els,
      display: { fixed: { rotation: [0, 0, 0], translation: [0, 0, 0], scale: [1, 1, 1] } } }) + '\n');
  }
  fs.writeFileSync(TEXTURE, Buffer.from(Texture.all[0].getDataURL().split(',')[1], 'base64'));
  return { written: true, tower, atlas: W + ' x ' + H, counts, faceless_dropped: dropped };
})
