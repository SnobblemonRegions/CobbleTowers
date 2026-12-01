// Season Keep: turns the crane a quarter so its boom leans across the door's view (critique, 30 Nov 2026: from the door the old boom,
// leaning toward the viewer, flattened into a pole). A one-off geometry pass, already applied to season_keep.bbmodel; kept as the record.
//
// The winch cabin now stands beside the keep's west wall (the player's left at the door) on a cobble footing, its window toward the door.
// The mast rises from its roof; the boom leans 45 degrees east to the head over the roof's middle (the pulley's underside stays at
// PULLEY_Y = 54, so the rope and the hook are unchanged). A gin strut at 22.5 degrees from the mast to the boom's middle closes the triangle
// (a backstay at 22.5 degrees from the head would run through the west wall). The west wall's window behind the cabin goes. The winch wheel
// moves to the cabin's outer face and is mirrored so its crank points away from the cabin: SeasonChestModels.WHEEL must say WHEEL_AT below.
// Then run disjoint.js, bake.js, export.js and zfight_check.py.
(function () {
  const O = [8, 0, 8];
  const LO_TOP = 50, HI_FOOT = 44;                       // keep_crane_lo shows y 2..50, keep_crane_hi y 44..92 (unturned boxes)
  const MX = -20.0;                                      // the mast's x (z 0)
  const P0 = [MX, 36.6], P1 = [-1.6, 55.0];              // the boom, (x, y): dx == dy, so it leans 45 degrees
  const WHEEL_AT = [-22.35, 7.6, 0];
  const out = { removed: 0, added: 0 };
  const crane = Group.all.find(g => g.name === 'keep_crane');
  const toRemove = [];
  crane.forEachChild(c => toRemove.push(c), Cube);
  toRemove.forEach(c => c.remove());
  out.removed = toRemove.length;
  for (const g of [...crane.children]) if (g instanceof Group) g.remove();
  const groups = {};
  const add = (part, mat, lo, hi, rot) => {
    const g = groups[part] || (groups[part] = new Group({ name: part }).addTo(crane).init());
    const d = { name: part + '|' + mat, from: lo.map((v, i) => v + O[i]), to: hi.map((v, i) => v + O[i]), box_uv: false };
    if (rot) { d.rotation = [0, 0, rot.angle]; d.origin = rot.origin.map((v, i) => v + O[i]); }
    out.added++;
    return new Cube(d).addTo(g).init();
  };
  // ---- the cabin, on a cobble footing where it overhangs the plinth's top step
  add('cabin', 'cobble', [-22.3, 2.5, -2.6], [-21.0, 4.0, 2.6]);
  add('cabin', 'wood', [-21.8, 4.0, -2.4], [-18.6, 10.6, 2.4]);
  add('cabin', 'wood_dk', [-22.0, 4.0, -2.6], [-18.45, 5.0, 2.6]);
  for (const y of [5.5, 10.0]) add('cabin', 'wood_dk', [-21.95, y, -2.55], [-18.5, y + 0.5, 2.55]);
  add('cabin', 'lid', [-22.1, 10.6, -2.9], [-18.3, 11.4, 2.9]);
  add('cabin', 'lid', [-21.6, 11.4, -2.4], [-18.8, 12.0, 2.4]);
  add('cabin', 'window', [-21.0, 6.6, 2.4], [-19.4, 9.0, 2.5]);                       // its window, toward the door
  add('cabin', 'wood_dk', [-21.3, 6.25, 2.4], [-19.1, 6.6, 2.75]);
  add('cabin', 'iron', [WHEEL_AT[0] + 0.3, WHEEL_AT[1] - 0.4, -0.4], [-21.8, WHEEL_AT[1] + 0.4, 0.4]);   // the winch axle
  // ---- the mast, its collars and the pivot
  add('mast', 'wood', [MX - 1, 12.0, -1], [MX + 1, 35.8, 1]);
  for (const y of [19.0, 25.5, 31.0]) add('mast', 'gold', [MX - 1.3, y, -1.3], [MX + 1.3, y + 0.8, 1.3]);
  add('mast', 'gold', [MX - 1.6, 35.2, -1.4], [MX + 1.6, 38.0, 1.4]);
  add('mast', 'iron', [MX - 0.5, 36.1, -1.75], [MX + 0.5, 37.1, 1.75]);
  // ---- the boom: two chords turned -45 degrees about z (y leans toward +x), cut where each half fits one crane model
  const L = Math.hypot(P1[0] - P0[0], P1[1] - P0[1]);
  const d = [(P1[0] - P0[0]) / L, (P1[1] - P0[1]) / L];
  const n = [d[1], -d[0]];                               // across the boom, down and to the east: +x before turning
  const H = 1.2, S0 = -0.6, S1 = L + 0.2;
  const at = (s, k) => [P0[0] + d[0] * s + n[0] * k, P0[1] + d[1] * s + n[1] * k];
  const fits = (s0, s1, lo) => { const c = at((s0 + s1) / 2, 0), h = (s1 - s0) / 2; return lo ? c[1] + h <= LO_TOP : c[1] - h >= HI_FOOT; };
  let cut = null;
  for (let s = S0 + 1; s < S1 - 1; s += 0.05) if (fits(S0, s, true) && fits(s, S1, false)) { cut = s; break; }
  if (cut === null) throw new Error('no cut fits both crane models');
  for (const [s0, s1] of [[S0, cut], [cut, S1]]) {
    const c = at((s0 + s1) / 2, 0), h = (s1 - s0) / 2;
    for (const k of [-H, H]) add('boom', 'wood_dk', [c[0] + k - 0.32, c[1] - h, -0.8], [c[0] + k + 0.32, c[1] + h, 0.8], { angle: -45, origin: [c[0], c[1], 0] });
  }
  // braces between the chords: A (above) across to B runs level, B up to A runs plumb; plumb ones a little thinner, so no two share a plane
  let s = 0.8, onA = true;
  while (s + 2 * H <= L - 0.6) {
    const a = at(s, onA ? -H : H), b = at(s + 2 * H, onA ? H : -H);
    const t = onA ? 0.3 : 0.2;                           // 0.1 apart where they cross: the depth buffer keeps them apart at range
    add('boom', 'gold', [Math.min(a[0], b[0]) - 0.25, Math.min(a[1], b[1]) - 0.25, -t], [Math.max(a[0], b[0]) + 0.25, Math.max(a[1], b[1]) + 0.25, t]);
    s += 2 * H; onA = !onA;
  }
  // ---- the gin strut: from the mast at 22.5 degrees to the boom's middle
  const sn = Math.sin(Math.PI / 8), cs = Math.cos(Math.PI / 8);
  const y0 = 22.0, tMeet = (P0[1] - P0[0] + MX - y0) / (cs - sn);       // where it meets the boom's line y = P0y + (x - P0x)
  const sc = [MX + sn * tMeet / 2, y0 + cs * tMeet / 2], sh = tMeet / 2;
  add('strut', 'wood_dk', [sc[0] - 0.4, sc[1] - sh, -0.5], [sc[0] + 0.4, sc[1] + sh, 0.5], { angle: -22.5, origin: [sc[0], sc[1], 0] });
  // ---- the head, the pulley under it (its underside at PULLEY_Y = 54) and a pennant flying east, across the door's view
  add('head', 'gold', [-1.4, 54.6, -1.1], [1.4, 57.0, 1.1]);
  add('head', 'gold', [-0.8, 54.0, -0.95], [0.8, 54.8, -0.55]);
  add('head', 'gold', [-0.8, 54.0, 0.55], [0.8, 54.8, 0.95]);
  add('head', 'iron', [-0.7, 54.2, -0.5], [0.7, 54.7, 0.5]);
  add('head', 'wood_dk', [-0.25, 57.0, -0.25], [0.25, 61.0, 0.25]);
  add('head', 'flag', [0.25, 59.0, -0.1], [2.95, 60.8, 0.1]);
  add('head', 'flag', [2.95, 59.5, -0.1], [3.75, 60.3, 0.1]);
  add('head', 'gold', [-0.4, 61.0, -0.4], [0.4, 61.6, 0.4]);
  // ---- the west wall's window, now behind the cabin
  const gone = Cube.all.filter(c => c.name.split('|')[0] === 'window' && (c.from[0] + c.to[0]) / 2 - O[0] < -17 && Math.abs((c.from[2] + c.to[2]) / 2 - O[2]) < 3);
  gone.forEach(c => c.remove());
  out.window_cubes_removed = gone.length;
  // ---- the winch wheel: to the cabin's outer face, mirrored in x so its crank points away
  const wheel = Group.all.find(g => g.name === 'keep_crane_wheel');
  const wc = []; wheel.forEachChild(c => wc.push(c), Cube);
  const oldX = (Math.min(...wc.map(c => c.from[0])) + Math.max(...wc.map(c => c.to[0]))) / 2;
  const hubX = wc.filter(c => c.name.endsWith('|gold') && c.to[1] - c.from[1] < 1.2).map(c => (c.from[0] + c.to[0]) / 2)[0];
  const cx = hubX !== undefined ? hubX : oldX;           // the wheel's own middle is its hub
  const dx = WHEEL_AT[0] + O[0], dy = WHEEL_AT[1] + O[1], dz = WHEEL_AT[2] + O[2];
  const cyz = wc.filter(c => c.name.endsWith('|gold') && c.to[1] - c.from[1] < 1.2).map(c => [(c.from[1] + c.to[1]) / 2, (c.from[2] + c.to[2]) / 2])[0];
  for (const c of wc) {
    const fx = c.from[0], tx = c.to[0];
    c.from[0] = dx - (tx - cx); c.to[0] = dx - (fx - cx);
    c.from[1] += dy - cyz[0]; c.to[1] += dy - cyz[0];
    c.from[2] += dz - cyz[1]; c.to[2] += dz - cyz[1];
  }
  out.WHEEL_AT = WHEEL_AT;
  out.boom = { length: +L.toFixed(2), cut: +cut.toFixed(2) };
  out.strut = { meets_boom_at: at(0, 0) && [+(MX + sn * tMeet).toFixed(2), +(y0 + cs * tMeet).toFixed(2)] };
  Canvas.updateAll();
  return out;
})();
