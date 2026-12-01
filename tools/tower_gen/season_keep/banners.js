// Season Keep: rebuilds the four tower banners in the open Blockbench project (a one-off geometry pass, already applied to
// season_keep.bbmodel; kept as the record of where the parts went).
//
// The generator hung each banner on the turret face that also carries a window, with the cloth 0.1 off the wall: its rod ran through the
// window's sill and the lower cloth sank into the turret's foot ring, which stands 0.8 proud. Now the rod hangs under the sill and reaches
// past the ledge, the cloth hangs just in front of the foot ring, and the pennant's tip hangs free over the lower plinth.
// Then run disjoint.js, bake.js, export.js and zfight_check.py.
(function () {
  const O = [8, 0, 8];
  const TX = 15, TZ = 11, TR = 5.6;
  const FOOT = TR + 0.8;                                 // the foot ring's outer face, from the turret's middle
  const TURRETS = { neutral: [-1, 1], rootvale: [1, 1], tideforge: [-1, -1], duskvale: [1, -1] };
  const report = {};
  for (const [tower, [sx, sz]] of Object.entries(TURRETS)) {
    const part = 'banner_' + tower;
    const old = Cube.all.filter(c => c.name.split('|')[0] === part);
    const group = old[0] ? old[0].parent : null;
    if (!group) { report[tower] = 'no banner found'; continue; }
    old.forEach(c => c.remove());
    const cx = sx * TX, cz = sz * TZ;
    const [nx, nz] = sz > 0 ? [0, 1] : [1 * sx, 0];       // the face a player sees first: the front for the front pair, the side for the back
    // a box on that face: `along` the face (centred, w wide), from d0 to d1 out from the turret's middle, y0..y1
    const add = (mat, w, y0, y1, d0, d1, along = 0) => {
      let lo, hi;
      if (nx) { const a = cx + nx * d0, b = cx + nx * d1; lo = [Math.min(a, b), y0, cz + along - w / 2]; hi = [Math.max(a, b), y1, cz + along + w / 2]; }
      else { const a = cz + nz * d0, b = cz + nz * d1; lo = [cx + along - w / 2, y0, Math.min(a, b)]; hi = [cx + along + w / 2, y1, Math.max(a, b)]; }
      new Cube({ name: part + '|' + mat, from: lo.map((v, i) => v + O[i]), to: hi.map((v, i) => v + O[i]), box_uv: false }).addTo(group).init();
    };
    const cloth = 'cloth_' + tower;
    const c0 = FOOT + 0.05, c1 = c0 + 0.3;                // the cloth, just in front of the foot ring
    add('gold', 4.8, 8.2, 8.8, TR, c1 + 0.12);            // the rod, out from the wall, under the window's sill (y 9.0)
    add('gold', 0.9, 7.95, 9.05, TR, c1 + 0.32, -2.6);    // its knobs, clear of the sill's ends
    add('gold', 0.9, 7.95, 9.05, TR, c1 + 0.32, 2.6);
    add(cloth, 4.0, 4.8, 8.2, c0, c1);                    // the emblem panel (bake.js paints the emblem on its outward face)
    add(cloth, 2.8, 3.9, 4.8, c0, c1);                    // the pennant, narrowing to a point over the lower plinth
    add(cloth, 1.4, 3.1, 3.9, c0, c1);
    add('gold', 4.0, 4.8, 5.0, c1, c1 + 0.12);            // a gold hem along the panel's foot
    report[tower] = old.length + ' -> 7';
  }
  Canvas.updateAll();
  return report;
})();
