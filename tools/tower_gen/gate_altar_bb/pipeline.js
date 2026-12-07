// Gate Altars: one call builds, re-splits, bakes, exports and saves a tower's altar in Blockbench. Async: the result lands in
// window.__altar[tower] (and the promise resolves to it).
//   eval(require('fs').readFileSync('<repo>/tools/tower_gen/gate_altar_bb/pipeline.js', 'utf8'))('rootvale')
(async function (tower) {
  const fs = require('fs');
  const R = (window.TOWERS_REPO ? window.TOWERS_REPO.replace(/\\/g, '/').replace(/\/?$/, '/') : (() => { throw new Error('Set window.TOWERS_REPO to the repo root first (README.md)'); })()) + 'tools/tower_gen/';
  const run = f => eval(fs.readFileSync(R + f, 'utf8'));
  window.__altar = window.__altar || {};
  try {
    const built = run('gate_altar_bb/altar.js')(tower);
    run('gate_altar_bb/altar_config.js')(tower);
    const split = run('season_keep/disjoint.js');
    const baked = await run('season_keep/bake.js');
    const exported = run('gate_altar_bb/export_altar.js')(tower);
    const p = R + 'gate_altar_bb/gate_altar_' + tower + '.bbmodel';
    Codecs.project.write(Codecs.project.compile(), p); Project.save_path = p; Project.saved = true;
    return (window.__altar[tower] = { built, split: { clusters: split.clusters, after: split.after }, baked, exported });
  } catch (e) {
    return (window.__altar[tower] = { error: String(e && e.stack || e) });
  } finally {
    window.BAKE_CONFIG = undefined; window.DISJOINT_CONFIG = undefined;
  }
})
