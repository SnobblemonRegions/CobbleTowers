// Season Keep: writes the mod's item models and atlas from the open Blockbench project (season_keep.bbmodel).
// Run inside Blockbench after bake.js:
//   eval(require('fs').readFileSync('<repo>/tools/tower_gen/season_keep/export.js', 'utf8'))
//
// Each top group is one model the mod asks for by name (SeasonChestModels). The project holds the keep assembled in its own frame moved by
// (8, 0, 8); each model is written in the frame the mod displays it in (BLOCKBENCH_HANDOFF.md, "The contract the mod relies on"):
//   keep_body(_glow), keep_lid(_glow), keep_hoard   moved by SHIFT (8, -16, 8)
//   keep_crane -> keep_crane_lo / keep_crane_hi     cut at CRANE_CUT (y 44), moved by SHIFT_LO (8, -18, 8) / SHIFT_HI (8, -60, 8); a turned
//                                                   element is never cut, it goes to the half its unturned box fits
//   keep_crane_wheel                                centred on WHEEL_AT; keep_crane_rope hanging from (0, PULLEY_Y, 0)
//   crystal_<tower>_on / _off                       centred on that tower's crystal
// Refuses to write anything if an element leaves -16..32 or turns by other than a 22.5 degree step on one axis.
(function () {
  const fs = require('fs');
  const REPO = (window.TOWERS_REPO ? window.TOWERS_REPO.replace(/\\/g, '/').replace(/\/?$/, '/') : (() => { throw new Error('Set window.TOWERS_REPO to the repo root first (README.md)'); })());
  const seed = JSON.parse(fs.readFileSync(REPO + 'tools/tower_gen/season_keep/seed_parts.json', 'utf8'));
  const C = seed.constants;
  const MODELS = REPO + 'src/main/resources/assets/cobbletowers/models/season_chest/';
  const TEXTURE = REPO + 'src/main/resources/assets/cobbletowers/textures/item/season_keep.png';
  const TEX_ID = 'cobbletowers:item/season_keep';
  const O = [8, 0, 8];
  const W = Project.texture_width, H = Project.texture_height;
  const FACES = ['north', 'east', 'south', 'west', 'up', 'down'];
  const r4 = v => Math.round(v * 10000) / 10000;
  const problems = [];
  let dropped = 0;

  // a cube as a Java element in a frame moved by `shift` from the keep's, optionally cut to keep-frame y0 <= y < y1
  function element(c, shift, y0, y1, model) {
    let a = c.from.map((v, i) => v - O[i]), b = c.to.map((v, i) => v - O[i]);
    const ca = a[1], cb = b[1];
    if (y0 !== undefined) { a = [a[0], Math.max(a[1], y0), a[2]]; b = [b[0], Math.min(b[1], y1), b[2]]; }
    if (b[1] - a[1] <= 1e-6) return null;
    const e = { from: a.map((v, i) => r4(v + shift[i])), to: b.map((v, i) => r4(v + shift[i])), faces: {} };
    const ax = [0, 1, 2].filter(i => c.rotation[i] !== 0);
    if (ax.length > 1 || (ax.length && Math.abs(c.rotation[ax[0]]) % 22.5 > 1e-6) || (ax.length && Math.abs(c.rotation[ax[0]]) > 45)) {
      problems.push(model + ': ' + c.name + ' turns ' + c.rotation.join(','));
    }
    if (ax.length) {
      e.rotation = { angle: c.rotation[ax[0]], axis: 'xyz'[ax[0]], origin: c.origin.map((v, i) => r4(v - O[i] + shift[i])) };
    }
    for (const v of e.from.concat(e.to)) if (v < -16 - 1e-6 || v > 32 + 1e-6) { problems.push(model + ': ' + c.name + ' leaves -16..32 ' + JSON.stringify([e.from, e.to])); break; }
    // a cut keeps each side face's matching strip of its patch; a face on the cut is inside the crane, so it goes
    const k0 = (a[1] - ca) / (cb - ca), k1 = (b[1] - ca) / (cb - ca);
    for (const f of FACES) {
      const fc = c.faces[f];
      if (fc.texture === null || fc.texture === false) continue;
      if ((f === 'down' && a[1] > ca + 1e-6) || (f === 'up' && b[1] < cb - 1e-6)) continue;
      let [u0, v0, u1, v1] = fc.uv;
      if (f !== 'up' && f !== 'down' && (k0 > 0 || k1 < 1)) {         // v runs top (y high) to bottom
        const top = v0 + (v1 - v0) * (1 - k1), bot = v0 + (v1 - v0) * (1 - k0);
        v0 = top; v1 = bot;
      }
      e.faces[f] = { uv: [r4(u0 * 16 / W), r4(v0 * 16 / H), r4(u1 * 16 / W), r4(v1 * 16 / H)], texture: '#t' };
    }
    // a box whose every face is covered draws nothing, and vanilla refuses the whole model over it ("Expected between 1 and 6 unique
    // faces, got 0": the Keep's body and hoard failed to load in game, 30 Nov 2026), so it is left out
    if (!Object.keys(e.faces).length) { dropped++; return null; }
    return e;
  }
  const cubesOf = g => { const out = []; g.forEachChild(c => out.push(c), Cube); return out; };
  const model = els => ({ textures: { t: TEX_ID, particle: TEX_ID }, elements: els,
    display: { fixed: { rotation: [0, 0, 0], translation: [0, 0, 0], scale: [1, 1, 1] } } });
  const out = {};
  for (const g of Group.all.filter(g => !(g.parent instanceof Group))) {
    const name = g.name, cubes = cubesOf(g);
    if (['keep_body', 'keep_body_glow', 'keep_lid', 'keep_lid_glow', 'keep_hoard'].includes(name)) {
      out[name] = cubes.map(c => element(c, C.SHIFT, undefined, undefined, name));
    } else if (name === 'keep_crane') {
      const lo = [], hi = [];
      const SL = C.SHIFT_LO, SH = C.SHIFT_HI, LO_TOP = 32 - SL[1], HI_FOOT = -16 - SH[1];   // keep-frame y 50 and 44
      for (const c of cubes) {
        if (c.rotation.some(v => v !== 0)) {
          const y0 = c.from[1] - O[1], y1 = c.to[1] - O[1];
          (y1 <= LO_TOP + 1e-6 ? lo : hi).push(element(c, y1 <= LO_TOP + 1e-6 ? SL : SH, undefined, undefined, y1 <= LO_TOP + 1e-6 ? 'keep_crane_lo' : 'keep_crane_hi'));
        } else {
          lo.push(element(c, SL, -99, C.CRANE_CUT, 'keep_crane_lo'));
          hi.push(element(c, SH, C.CRANE_CUT, 99, 'keep_crane_hi'));
        }
      }
      out.keep_crane_lo = lo; out.keep_crane_hi = hi;
    } else if (name === 'keep_crane_wheel') {
      out[name] = cubes.map(c => element(c, [8 - C.WHEEL_AT[0], 8 - C.WHEEL_AT[1], 8 - C.WHEEL_AT[2]], undefined, undefined, name));
    } else if (name === 'keep_crane_rope') {
      out[name] = cubes.map(c => element(c, [8, 8 - C.PULLEY_Y, 8], undefined, undefined, name));
    } else if (name.startsWith('crystal_')) {
      const at = seed.crystals[name.split('_')[1]];
      out[name] = cubes.map(c => element(c, [8 - at[0], 8 - at[1], 8 - at[2]], undefined, undefined, name));
    }
  }
  if (problems.length) return { written: false, problems };
  const counts = {};
  for (const [name, els] of Object.entries(out)) {
    const list = els.filter(Boolean);
    counts[name] = list.length;
    fs.writeFileSync(MODELS + name + '.json', JSON.stringify(model(list)) + '\n');
  }
  fs.writeFileSync(TEXTURE, Buffer.from(Texture.all[0].getDataURL().split(',')[1], 'base64'));
  return { written: true, atlas: W + ' x ' + H, counts, faceless_dropped: dropped };
})();
