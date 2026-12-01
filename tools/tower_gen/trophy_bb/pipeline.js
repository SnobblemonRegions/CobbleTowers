// Records Hall trophies: one call builds, re-splits, bakes, exports and saves a tower's thirty trophies in Blockbench. Async: the result lands
// in window.__trophy[tower] (and the promise resolves to it).
//   eval(require('fs').readFileSync('<repo>/tools/tower_gen/trophy_bb/pipeline.js', 'utf8'))('rootvale')
// Each trophy shades only itself and its own glowing parts (it spins on its own); the painter and the overlap fix are the Season Keep's.
(async function (tower, opts) {
  const fs = require('fs');
  const R = (window.TOWERS_REPO ? window.TOWERS_REPO.replace(/\\/g, '/').replace(/\/?$/, '/') : (() => { throw new Error('Set window.TOWERS_REPO to the repo root first (README.md)'); })()) + 'tools/tower_gen/';
  const run = f => eval(fs.readFileSync(R + f, 'utf8'));
  window.__trophy = window.__trophy || {};
  opts = opts || {};
  try {
    const built = run('trophy_bb/trophy.js')(tower);
    const sets = {};
    for (const g of Group.all.filter(g => !(g.parent instanceof Group))) {
      const base = g.name.replace(/_glow$/, '');
      sets[g.name] = [base, base + '_glow'];
    }
    window.BAKE_CONFIG = { root: R + 'trophy_bb/', seed: 'seed_trophy.json', out: tower + '_bb.png', sets, skip: [], sparkleMin: 2.0 };
    window.DISJOINT_CONFIG = { generic: true, sets, skip: [] };
    const split = run('season_keep/disjoint.js');
    const baked = await run('season_keep/bake.js');
    const exported = opts.dry ? null : run('trophy_bb/export_trophy.js')(tower);
    const p = R + 'trophy_bb/trophies_' + tower + '.bbmodel';
    Codecs.project.write(Codecs.project.compile(), p); Project.save_path = p; Project.saved = true;
    return (window.__trophy[tower] = { built, split: { clusters: split.clusters, after: split.after }, baked, exported });
  } catch (e) {
    return (window.__trophy[tower] = { error: String(e && e.stack || e) });
  } finally {
    window.BAKE_CONFIG = undefined; window.DISJOINT_CONFIG = undefined;
  }
})
