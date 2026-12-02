// Records Hall: one call builds, re-splits, bakes, exports and saves a tower's trophy case, or with 'medals' the shared medals and pool.
// Async: the result lands in window.__case[what].
//   eval(require('fs').readFileSync('<repo>/tools/tower_gen/trophy_bb/pipeline_case.js', 'utf8'))('neutral')
(async function (what) {
  const fs = require('fs');
  const R = (window.TOWERS_REPO ? window.TOWERS_REPO.replace(/\\/g, '/').replace(/\/?$/, '/') : (() => { throw new Error('Set window.TOWERS_REPO to the repo root first (README.md)'); })()) + 'tools/tower_gen/';
  const run = f => eval(fs.readFileSync(R + f, 'utf8'));
  window.__case = window.__case || {};
  const medals = what === 'medals';
  try {
    const built = medals ? run('trophy_bb/medals.js')() : run('trophy_bb/case.js')(what);
    const sets = medals ? {} : { case: ['case', 'case_glow'], case_glow: ['case', 'case_glow'] };
    window.BAKE_CONFIG = { root: R + 'trophy_bb/', seed: 'seed_trophy.json', out: medals ? 'common_bb.png' : what + '_case_bb.png', sets, skip: [], sparkleMin: 2.0 };
    window.DISJOINT_CONFIG = { generic: true, sets, skip: [] };
    const split = run('season_keep/disjoint.js');
    const baked = await run('season_keep/bake.js');
    const exported = run('trophy_bb/export_case.js')(what);
    const p = R + 'trophy_bb/' + (medals ? 'trophy_medals' : 'trophy_case_' + what) + '.bbmodel';
    Codecs.project.write(Codecs.project.compile(), p); Project.save_path = p; Project.saved = true;
    return (window.__case[what] = { built, split: { clusters: split.clusters, after: split.after }, baked, exported });
  } catch (e) {
    return (window.__case[what] = { error: String(e && e.stack || e) });
  } finally {
    window.BAKE_CONFIG = undefined; window.DISJOINT_CONFIG = undefined;
  }
})
