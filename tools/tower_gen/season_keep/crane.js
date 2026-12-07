// Season Keep: rebuilds the crane's mast, boom, head and backstay in the open Blockbench project (a one-off geometry pass, already applied to
// season_keep.bbmodel; kept as the record of how the parts were placed). The cabin, its counterweight and the winch axle stay as seeded.
//
// The boom is straight now: it leans exactly 45 degrees (Java turns an element in 22.5 degree steps), from a pivot on top of the mast to the
// head over the roof's middle. Because it leans 45 degrees, its lattice braces run plain horizontal and vertical between its two chords, so
// they need no turn of their own. The backstay leans 22.5 degrees, one straight rope from the head to the cabin roof.
// Every long piece is cut where each half fits one crane model (keep_crane_lo shows world y 2..50, keep_crane_hi 44..92; a turned element is
// checked on its unturned box).
(function () {
  const O = [8, 0, 8];
  const MZ = -15.8;                                   // the mast's z (keep frame)
  const P0 = [MZ, 38.7], P1 = [0.5, 55.0];            // the boom: pivot to head, (z, y); dz == dy, so it leans 45 degrees
  const crane = Group.all.find(g => g.name === 'keep_crane');
  // drop the old mast, boom, head and backstay
  const old = crane.children.flatMap(g => g.children || []).filter(c => c instanceof Cube && (c.from[1] - O[1] >= 12 - 1e-6 || c.name.endsWith('|rope')));
  old.forEach(c => c.remove());
  const groups = {};
  const add = (part, mat, lo, hi, rot) => {
    const g = groups[part] || (groups[part] = new Group({ name: part }).addTo(crane).init());
    const d = { name: part + '|' + mat, from: lo.map((v, i) => v + O[i]), to: hi.map((v, i) => v + O[i]), box_uv: false };
    if (rot) { d.rotation = [rot.angle, 0, 0]; d.origin = rot.origin.map((v, i) => v + O[i]); }
    return new Cube(d).addTo(g).init();
  };
  // ---- the mast, its gold collars and the pivot knuckle
  add('mast', 'wood', [-1.0, 12.0, MZ - 1.0], [1.0, 38.2, MZ + 1.0]);
  for (const y of [18.0, 26.0, 33.0]) add('mast', 'gold', [-1.3, y, MZ - 1.3], [1.3, y + 0.8, MZ + 1.3]);
  add('mast', 'gold', [-1.6, 37.3, MZ - 1.4], [1.6, 40.1, MZ + 1.4]);
  add('mast', 'iron', [-1.75, 38.2, MZ - 0.5], [1.75, 39.2, MZ + 0.5]);         // the pivot pin, poking out each side
  // ---- the boom: two chords (A above, B below) in two halves each, and the zig-zag between them
  const L = Math.hypot(P1[0] - P0[0], P1[1] - P0[1]);
  const d = [(P1[0] - P0[0]) / L, (P1[1] - P0[1]) / L];   // along the boom (z, y)
  const n = [d[1], -d[0]];                                 // across it, toward the front and down: +z before turning
  const H = 1.2;                                           // half the gap between the chords
  const at = (s, k) => [P0[0] + d[0] * s + n[0] * k, P0[1] + d[1] * s + n[1] * k];   // (z, y)
  for (const [s0, s1] of [[-0.6, L / 2], [L / 2, L + 0.4]]) {
    const c = at((s0 + s1) / 2, 0), h = (s1 - s0) / 2;
    for (const k of [-H, H]) {
      add('boom', 'wood_dk', [-0.8, c[1] - h, c[0] + k - 0.32], [0.8, c[1] + h, c[0] + k + 0.32], { angle: 45, origin: [0, c[1], c[0]] });
    }
  }
  // braces: A(s) across to B(s + 2H) runs level, B(s) up to A(s + 2H) runs plumb
  let s = 0.8, onA = true;
  while (s + 2 * H <= L - 0.4) {
    const a = at(s, onA ? -H : H), b = at(s + 2 * H, onA ? H : -H);
    const lo = [-0.3, Math.min(a[1], b[1]) - 0.25, Math.min(a[0], b[0]) - 0.25];
    const hi = [0.3, Math.max(a[1], b[1]) + 0.25, Math.max(a[0], b[0]) + 0.25];
    add('boom', 'gold', lo, hi);
    s += 2 * H;
    onA = !onA;
  }
  // ---- the head, the pulley under it (its underside is PULLEY_Y = 54) and the pennant on top, as before
  add('head', 'gold', [-1.4, 54.6, -0.6], [1.4, 57.0, 1.6]);
  add('head', 'gold', [-0.95, 54.0, -0.8], [-0.55, 54.8, 0.8]);
  add('head', 'gold', [0.55, 54.0, -0.8], [0.95, 54.8, 0.8]);
  add('head', 'iron', [-0.5, 54.2, -0.7], [0.5, 54.7, 0.7]);
  add('head', 'wood_dk', [-0.25, 57.0, 0.2], [0.25, 61.0, 0.7]);
  add('head', 'flag', [-0.1, 59.0, 0.7], [0.1, 60.8, 3.4]);
  add('head', 'flag', [-0.1, 59.5, 3.4], [0.1, 60.3, 4.2]);
  add('head', 'gold', [-0.4, 61.0, 0.05], [0.4, 61.6, 0.85]);
  // ---- the backstay: head to the cabin roof, leaning 22.5 degrees, cut at y 44.5
  const t = Math.tan(Math.PI / 8);
  const top = [0.1, 56.0], foot = [0.1 - (56.0 - 12.0) * t, 12.0];
  for (const [y0, y1] of [[foot[1], 44.5], [44.5, top[1]]]) {
    const yc = (y0 + y1) / 2, zc = foot[0] + (yc - foot[1]) * t, h = (y1 - y0) / 2 / Math.cos(Math.PI / 8);
    add('backstay', 'rope', [-0.28, yc - h, zc - 0.28], [0.28, yc + h, zc + 0.28], { angle: 22.5, origin: [0, yc, zc] });
  }
  Canvas.updateAll();
  return { removed: old.length, added: Object.values(groups).reduce((n, g) => n + g.children.length, 0), boom_length: L.toFixed(2), backstay_foot_z: foot[0].toFixed(2) };
})();
