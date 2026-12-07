// Season Keep: owner, 30 Nov 2026: "maybe make the top board outlined properly with the roofs so it doesnt overlap during animations".
// A one-off geometry pass, already applied to season_keep.bbmodel; kept as the record. Then run disjoint.js, bake.js, export.js and
// zfight_check.py.
//
// The board rises a block on the crane, and the hats' brims overhang the courtyard, so its square corners passed through them. Its outline
// now steps round each hat's footprint (a brim is three overlapping boxes, so its footprint is an octagon reaching 9.3 units out on the
// diagonal), 0.25 clear of it, so nothing is in its path at any height. A fixed stone ledge on each turret fills that footprint at the board's
// height, so the closed lid still covers the courtyard: board and ledges meet at a 0.25 seam, like a hatch.
(function () {
  const O = [8, 0, 8];
  const out = {};
  const topOf = name => Group.all.find(g => g.name === name);
  const cubesIn = g => { const a = []; g.forEachChild(c => a.push(c), Cube); return a; };
  const sub = (top, part) => top.children.find(g => g instanceof Group && g.name === part) || new Group({ name: part }).addTo(top).init();
  const add = (top, part, mat, lo, hi) => new Cube({ name: part + '|' + mat, from: lo.map((v, i) => v + O[i]), to: hi.map((v, i) => v + O[i]), box_uv: false }).addTo(sub(top, part)).init();
  const mirror = (top, part, mat, x0, x1, y0, y1, z0, z1) => {               // a box in the +x +z quarter, and its three mirror images
    for (const sx of [-1, 1]) for (const sz of [-1, 1]) {
      add(top, part, mat, [Math.min(sx * x0, sx * x1), y0, Math.min(sz * z0, sz * z1)], [Math.max(sx * x0, sx * x1), y1, Math.max(sz * z0, sz * z1)]);
    }
  };

  // the hat brim's footprint round a turret at (15, 11): |dx| <= 8 & |dz| <= 4, |dx| <= 4 & |dz| <= 8, |dx| <= 6.56 & |dz| <= 6.56
  const TX = 15, TZ = 11, R = 8.0, K = 4.0, C = 6.56, GAP = 0.25;
  const BX = 14.6, BZ = 10.4, Y0 = 15.7, Y1 = 16.9, T = 17.3;            // BZ: 0.1 clear of the gatehouse, which stands into the courtyard to z 10.5
  // the board's outline in the +x +z quarter, stepping round the footprint grown by GAP
  const xa = TX - (R + GAP), xb = TX - (C + GAP), xc = TX - (K + GAP);   // 6.75, 8.19, 10.75
  const za = TZ - (R + GAP), zb = TZ - (C + GAP), zc = TZ - (K + GAP);   // 2.75, 4.19, 6.75

  // ---- the board: replace the old one, keep the bridle, ring and gem
  const lid = topOf('keep_lid');
  const keep = new Set(['bridle', 'ring', 'gem']);
  const old = cubesIn(lid).filter(c => !keep.has(c.name.split('|')[0]));
  old.forEach(c => c.remove());
  out.board_removed = old.length;
  add(lid, 'board', 'wood', [-xa, Y0, -BZ], [xa, Y1, BZ]);
  add(lid, 'board', 'wood', [-xb, Y0, -zc], [xb, Y1, zc]);
  add(lid, 'board', 'wood', [-xc, Y0, -zb], [xc, Y1, zb]);
  add(lid, 'board', 'wood', [-BX, Y0, -za], [BX, Y1, za]);
  // a dark frame along every edge of the outline, so the board reads as one framed hatch
  const F = 0.8;
  add(lid, 'frame', 'wood_dk', [-xa, Y1, BZ - F], [xa, T, BZ]);
  add(lid, 'frame', 'wood_dk', [-xa, Y1, -BZ], [xa, T, -BZ + F]);
  add(lid, 'frame', 'wood_dk', [BX - F, Y1, -za], [BX, T, za]);
  add(lid, 'frame', 'wood_dk', [-BX, Y1, -za], [-BX + F, T, za]);
  mirror(lid, 'frame', 'wood_dk', xa - F, xa, Y1, T, zc, BZ);            // the steps round each hat
  mirror(lid, 'frame', 'wood_dk', xa - F, xb, Y1, T, zc - F, zc);
  mirror(lid, 'frame', 'wood_dk', xb - F, xb, Y1, T, zb, zc);
  mirror(lid, 'frame', 'wood_dk', xb - F, xc, Y1, T, zb - F, zb);
  mirror(lid, 'frame', 'wood_dk', xc - F, xc, Y1, T, za, zb);
  mirror(lid, 'frame', 'wood_dk', xc - F, BX, Y1, T, za - F, za);
  // two battens across, studded, and gold plates on the outline's outer corners
  for (const x of [-3.5, 3.5]) {
    add(lid, 'frame', 'wood_dk', [x - 0.5, Y1, -BZ + F], [x + 0.5, T, BZ - F]);
    for (const z of [-6.5, 6.5]) add(lid, 'frame', 'iron', [x - 0.25, T, z - 0.25], [x + 0.25, T + 0.2, z + 0.25]);
  }
  mirror(lid, 'frame', 'gold', xa - 1.4, xa - 0.1, T, T + 0.25, BZ - 1.4, BZ - 0.1);
  mirror(lid, 'frame', 'gold', BX - 1.4, BX - 0.1, T, T + 0.25, za - 1.4, za - 0.1);

  // ---- the ledges: the footprint itself (not grown), inside the courtyard's opening, at the board's height, on the body
  const body = topOf('keep_body');
  cubesIn(body).filter(c => c.name.split('|')[0] === 'ledge').forEach(c => c.remove());
  const la = TX - R, lb = TX - C, lc = TX - K, ma = TZ - R, mb = TZ - C, mc = TZ - K;   // 7.0, 8.44, 11.0 / 3.0, 4.44, 7.0
  mirror(body, 'ledge', 'plaster_dk', la, BX, Y0, Y1, mc, BZ);
  mirror(body, 'ledge', 'plaster_dk', lb, BX, Y0, Y1, mb, BZ);
  mirror(body, 'ledge', 'plaster_dk', lc, BX, Y0, Y1, ma, BZ);
  out.outline = { quarter: [[0, BZ], [xa, BZ], [xa, zc], [xb, zc], [xb, zb], [xc, zb], [xc, za], [BX, za], [BX, 0]].map(p => p.map(v => +v.toFixed(2))) };
  out.board_cubes = cubesIn(lid).length;
  Canvas.updateAll();
  return out;
})();
