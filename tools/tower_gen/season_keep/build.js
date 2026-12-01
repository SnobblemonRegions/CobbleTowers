// Season Keep: builds the Blockbench project from seed_parts.json (run once; afterwards season_keep.bbmodel is the source).
// Run inside Blockbench (desktop) with:  eval(require('fs').readFileSync('<repo>/tools/tower_gen/season_keep/build.js', 'utf8'))
//
// The whole keep is one Java Block/Item project, assembled in the keep's frame moved by (8, 0, 8) so its foot sits on the grid's middle:
// one group per model the mod asks for (keep_body, keep_lid, crystal_neutral_on, ...), and under each a group per part of the keep. Each cube
// is named "<part>|<material>"; bake.js paints by material and export.js writes each top group as its own item model.
(function () {
  const fs = require('fs');
  const ROOT = (window.TOWERS_REPO ? window.TOWERS_REPO.replace(/\\/g, '/').replace(/\/?$/, '/') : (() => { throw new Error('Set window.TOWERS_REPO to the repo root first (README.md)'); })()) + 'tools/tower_gen/season_keep/';
  const seed = JSON.parse(fs.readFileSync(ROOT + 'seed_parts.json', 'utf8'));
  const O = [8, 0, 8];
  settings.deactivate_size_limit.set(true);       // the assembled keep is 4 blocks tall; export.js enforces -16..32 per model
  newProject(Formats.java_block);
  Project.name = 'season_keep';
  const hiddenByDefault = new Set(['keep_hoard']);
  for (const [model, els] of Object.entries(seed.models)) {
    const top = new Group({ name: model }).init();
    if (hiddenByDefault.has(model) || model.endsWith('_off')) top.visibility = false;
    const parts = {};
    for (const e of els) {
      let g = parts[e.part];
      if (!g) {
        g = parts[e.part] = new Group({ name: e.part }).addTo(top).init();
      }
      const data = {
        name: e.part + '|' + e.material,
        from: e.from.map((v, i) => v + O[i]),
        to: e.to.map((v, i) => v + O[i]),
        box_uv: false,
      };
      if (e.rotation) {
        const ax = { x: 0, y: 1, z: 2 }[e.rotation.axis];
        data.rotation = [0, 0, 0];
        data.rotation[ax] = e.rotation.angle;
        data.origin = e.rotation.origin.map((v, i) => v + O[i]);
      }
      const c = new Cube(data).addTo(g).init();
      for (const f of e.hidden) c.faces[f].texture = null;
    }
  }
  Canvas.updateAll();
  return Object.keys(seed.models).length + ' models, ' + Cube.all.length + ' cubes';
})();
