// Gate Altars: points the Season Keep's painter and overlap fix (../season_keep/bake.js, disjoint.js) at an altar project. Run before them:
//   eval(require('fs').readFileSync('<repo>/tools/tower_gen/gate_altar_bb/altar_config.js', 'utf8'))('neutral')
// The body and its glowing parts shade each other; the sun shades only itself (it turns and bobs); "ref" (the runes and ready strips the
// mod draws itself) is never painted, merged or culled.
(function (tower) {
  const ROOT = (window.TOWERS_REPO ? window.TOWERS_REPO.replace(/\\/g, '/').replace(/\/?$/, '/') : (() => { throw new Error('Set window.TOWERS_REPO to the repo root first (README.md)'); })()) + 'tools/tower_gen/gate_altar_bb/';
  const sets = { body: ['body', 'body_glow'], body_glow: ['body', 'body_glow'], focus: ['focus', 'focus_glow'], focus_glow: ['focus', 'focus_glow'] };
  window.BAKE_CONFIG = { root: ROOT, seed: 'seed_altar.json', out: tower + '_bb.png', sets, skip: ['ref'], sparkleMin: 3.0 };   // no sparkles on rays
  window.DISJOINT_CONFIG = { generic: true, sets, skip: ['ref'] };
  return tower;
})
