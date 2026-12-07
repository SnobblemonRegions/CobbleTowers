// Season Keep: the hats' floppy tips and the crystals' size (critique, 30 Nov 2026). A one-off geometry pass, already applied to
// season_keep.bbmodel; kept as the record.
//
//  - Each hat's last five one-unit steps (a thin, jagged neck under a big crystal) become three chunkier steps that bend outward to the
//    same tip, so the crystals stay over the same x and z.
//  - The crystals shrink from 1.35 to 1.15 of the generator's size (they read as lollipops from the door), sinking into the gold ball
//    as far as before, so each centre drops CRYSTAL_DROP units: SeasonChestModels.CRYSTALS and seed_parts.json's crystals must drop with it.
// Then run disjoint.js, bake.js, export.js and zfight_check.py.
(function () {
  const O = [8, 0, 8];
  const TX = 15, TZ = 11, NECK = 30.4, TIP = 35.4;
  const TURRETS = { neutral: [-1, 1], rootvale: [1, 1], tideforge: [-1, -1], duskvale: [1, -1] };
  const OLD_S = 1.35, NEW_S = 1.15;
  const CRYSTAL_DROP = 2.8 * (OLD_S - NEW_S);              // its foot (2.8 x scale under the middle) stays where it was
  const out = { hats: {}, crystal_drop: +CRYSTAL_DROP.toFixed(4) };
  const body = Group.all.find(g => g.name === 'keep_body');
  const blob = (cx, cz, r, y0, y1) => {                   // the generator's round: a long box each way and a square between
    const k = r * 0.5, c = r * 0.82;
    return [[cx - r, y0, cz - k, cx + r, y1, cz + k], [cx - k, y0, cz - r, cx + k, y1, cz + r], [cx - c, y0, cz - c, cx + c, y1, cz + c]];
  };
  for (const [tower, [sx, sz]] of Object.entries(TURRETS)) {
    const part = 'hat_' + tower, roof = 'roof_' + tower;
    const cubes = Cube.all.filter(c => c.name.split('|')[0] === part);
    const group = cubes[0].parent;
    let removed = 0, clipped = 0;
    for (const c of cubes) {
      const y0 = c.from[1] - O[1], y1 = c.to[1] - O[1];
      if (y0 >= NECK - 1e-4) { c.remove(); removed++; }
      else if (y1 > NECK + 1e-4) { c.to[1] = NECK + O[1]; clipped++; }
    }
    const cx = sx * TX, cz = sz * TZ, n = [sx / Math.SQRT2, sz / Math.SQRT2];
    const steps = [[1.6, 0.4], [1.3, 1.2], [1.05, 2.46]];                      // radius, outward bend (the last as before: same tip)
    const h = (TIP - NECK) / steps.length;
    const add = (mat, b) => new Cube({ name: part + '|' + mat, from: [b[0] + O[0], b[1] + O[1], b[2] + O[2]], to: [b[3] + O[0], b[4] + O[1], b[5] + O[2]], box_uv: false }).addTo(group).init();
    steps.forEach(([r, k], i) => blob(cx + n[0] * k, cz + n[1] * k, r, NECK + i * h, NECK + (i + 1) * h).forEach(b => add(roof, b)));
    const t = [cx + n[0] * 2.46, TIP, cz + n[1] * 2.46];                     // the gold ball on the tip, as the generator drew it
    add('gold', [t[0] - 0.8, t[1], t[2] - 0.8, t[0] + 0.8, t[1] + 1.6, t[2] + 0.8]);
    add('gold', [t[0] - 0.55, t[1], t[2] - 1.05, t[0] + 0.55, t[1] + 1.85, t[2] + 1.05]);
    add('gold', [t[0] - 1.05, t[1], t[2] - 0.55, t[0] + 1.05, t[1] + 1.85, t[2] + 0.55]);
    out.hats[tower] = { removed, clipped, added: 12 };
  }
  // the crystals: scale about each one's middle, then drop
  for (const g of Group.all.filter(g => /^crystal_\w+_(on|off)$/.test(g.name))) {
    const cs = []; g.forEachChild(c => cs.push(c), Cube);
    const lo = [0, 1, 2].map(i => Math.min(...cs.map(c => c.from[i]))), hi = [0, 1, 2].map(i => Math.max(...cs.map(c => c.to[i])));
    const girdle = cs.find(c => c.rotation.some(v => v !== 0));                // turned about the crystal's own middle
    const mid = girdle ? [...girdle.origin] : [0, 1, 2].map(i => (lo[i] + hi[i]) / 2);
    const span = hi[1] - lo[1];
    if (Math.abs(span - 5.5 * NEW_S) < 0.05) continue;    // already this size (the crystal is 5.5 of the generator's units tall)
    const k = NEW_S / OLD_S;
    for (const c of cs) {
      for (let i = 0; i < 3; i++) {
        c.from[i] = mid[i] + (c.from[i] - mid[i]) * k - (i === 1 ? CRYSTAL_DROP : 0);
        c.to[i] = mid[i] + (c.to[i] - mid[i]) * k - (i === 1 ? CRYSTAL_DROP : 0);
        c.origin[i] = mid[i] + (c.origin[i] - mid[i]) * k - (i === 1 ? CRYSTAL_DROP : 0);
      }
    }
  }
  Canvas.updateAll();
  return out;
})();
