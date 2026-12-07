// Records Hall medals and the light pool, shared by every tower: builds the Blockbench project trophy_medals.
//   eval(require('fs').readFileSync('<repo>/tools/tower_gen/trophy_bb/medals.js', 'utf8'))()
// Then the painter (pipeline_case.js runs it with the case) and export_medals.js.
//
// The mod draws a medal at half size round its middle (model (8, 8, 8)), facing the hall (TrophyModels.common): medal_a and medal_b are
// earned (red or blue ribbon), medal_dark not yet. Each is a gold disc with a silver face and a gold star boss, hung on a ribbon that runs 6
// units up from its middle to the case's rail (case.js). The pool is the glow laid on a pedestal under a gold or ascended trophy, drawn at
// 1.2 round its middle.
(function () {
  const fs = require('fs');
  const ROOT = (window.TOWERS_REPO ? window.TOWERS_REPO.replace(/\\/g, '/').replace(/\/?$/, '/') : (() => { throw new Error('Set window.TOWERS_REPO to the repo root first (README.md)'); })()) + 'tools/tower_gen/trophy_bb/';
  const MATS = JSON.parse(fs.readFileSync(ROOT + 'seed_trophy.json', 'utf8')).materials;
  const O = [8, 0, 8];
  settings.deactivate_size_limit.set(true);
  newProject(Formats.java_block);
  Project.name = 'trophy_medals';
  const tops = {}, subs = {};
  let at = [0, 0, 0], top = '';
  const add = (part, mat, lo, hi) => {
    if (!MATS[mat]) throw new Error('no material ' + mat);
    if (!tops[top]) tops[top] = new Group({ name: top }).init();
    const k = top + '/' + part;
    const g = subs[k] || (subs[k] = new Group({ name: part }).addTo(tops[top]).init());
    return new Cube({ name: part + '|' + mat, from: lo.map((v, i) => Math.min(v, hi[i]) + O[i] + at[i]), to: hi.map((v, i) => Math.max(v, lo[i]) + O[i] + at[i]), box_uv: false }).addTo(g).init();
  };
  const round = (part, mat, cy, r, z0, z1) => {                 // a disc facing +z, centred on (0, cy)
    for (const [hx, hy] of [[r, r * 0.5], [r * 0.5, r], [r * 0.82, r * 0.82]]) add(part, mat, [-hx, cy - hy, z0], [hx, cy + hy, z1]);
  };
  // each medal round its own middle at (0, 0, 0); in the project they stand side by side
  const MEDALS = { medal_a: ['common_gold', 'common_silver', 'common_ribbon_a', 'common_ribbon_b'],
                   medal_b: ['common_gold', 'common_silver', 'common_ribbon_b', 'common_ribbon_a'],
                   medal_dark: ['common_dark_rim', 'common_dark', 'common_ribbon_dark', 'common_ribbon_dark'] };
  Object.entries(MEDALS).forEach(([name, [rim, face, rib, stripe]], i) => {
    top = name; at = [(i - 1) * 16, 0, 0];
    add('ribbon', rib, [-2.2, 0, -0.5], [-0.35, 6, 0.5]);       // the ribbon, two straps meeting at the disc
    add('ribbon', rib, [0.35, 0, -0.5], [2.2, 6, 0.5]);
    add('ribbon', stripe, [-0.35, 0, -0.5], [0.35, 6, 0.5]);     // its stripe
    add('ribbon', rim, [-1.6, -0.6, -0.7], [1.6, 0.4, 0.7]);     // the ring it passes through
    round('disc', rim, -3.8, 3.3, -0.6, 0.6);
    round('disc', face, -3.8, 2.4, -0.85, 0.85);
    add('disc', rim, [-0.9, -4.7, -1.1], [0.9, -2.9, 1.1]);      // the star boss (painted as a coin's face would be)
    add('disc', rim, [-0.5, -5.1, -1.1], [0.5, -2.5, 1.1]);
  });
  top = 'pool'; at = [0, 0, -20];
  for (const [hx, hz] of [[7.5, 3.8], [3.8, 7.5], [6.2, 6.2]]) add('pool', 'common_pool', [-hx, -0.08, -hz], [hx, 0.08, hz]);
  Canvas.updateAll();
  return { cubes: Cube.all.length };
})
