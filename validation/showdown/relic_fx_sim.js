#!/usr/bin/env node
// Plays every relic added or reworked in the 3 Dec 2026 catalogue pass through the real Showdown simulator, with the
// battle operations read from its modifier file and resolved the way the mod resolves them (self -> p1, foe -> p2), and
// asserts what the simulator did. No Minecraft server:
//   node validation/showdown/relic_fx_sim.js --showdown-dir <rig>/showdown
// The player is Blastoise (p1), the floor boss Charizard (p2), on the same fixed seed as tower_fx_test.js.

const assert = require('assert');
const fs = require('fs');
const path = require('path');

const args = process.argv.slice(2);
const dirArg = args.indexOf('--showdown-dir');
const SHOWDOWN = path.resolve(dirArg >= 0 ? args[dirArg + 1] : (process.env.SHOWDOWN_DIR || 'showdown'));
const ROOT = path.resolve(__dirname, '../..');
const FX_FILE = path.join(ROOT, 'src/main/resources/assets/cobbletowers/showdown/tower-fx.js');
const MODIFIERS = path.join(ROOT, 'src/main/resources/data/cobbletowers/cobbletowers/modifiers');
if (!fs.existsSync(path.join(SHOWDOWN, 'sim', 'battle.js'))) {
  console.error('no Showdown simulator at ' + SHOWDOWN + ' (pass --showdown-dir)');
  process.exit(2);
}

globalThis.__TOWER_FX_TEST__ = true;
const BS = require(path.join(SHOWDOWN, 'sim/battle-stream'));
const {Battle} = require(path.join(SHOWDOWN, 'sim/battle'));
const fx = require(FX_FILE);

const sleep = ms => new Promise(resolve => setTimeout(resolve, ms));

function pack(species, ability, moves, level, item = 'none') {
  return [species, species, '00000000-0000-0000-0000-00000000000' + species.length, '', '', '', item, ability,
    moves.join(','), moves.map(() => '16/16').join(','), 'Hardy', '', '', '', '', String(level), ''].join('|');
}
const BLASTOISE = (item) => pack('Blastoise', 'torrent', ['hydropump', 'icebeam', 'surf', 'earthquake'], 50, item);
const CHARIZARD = (item) => pack('Charizard', 'blaze', ['flamethrower', 'airslash', 'dragonclaw', 'roost'], 50, item);

/** A relic's battle operations, as the mod sends them: side becomes sides, inside a phase's effects too. */
function opsOf(id) {
  const json = JSON.parse(fs.readFileSync(path.join(MODIFIERS, id + '.json'), 'utf8'));
  const resolve = op => {
    const out = Object.assign({}, op);
    if (out.side !== undefined) {
      out.sides = out.side === 'self' ? ['p1'] : out.side === 'foe' ? ['p2'] : ['p1', 'p2'];
      delete out.side;
    }
    if (Array.isArray(out.do)) out.do = out.do.map(resolve);
    return out;
  };
  return ((json.effect && json.effect.battle) || []).map(resolve);
}

async function battle({towerFx, moves = ['move 2', 'move 4'], turns = 1, items = ['none', 'none']} = {}) {
  const stream = new BS.BattleStream();
  const lines = [];
  (async () => {
    try {
      for await (const chunk of stream) lines.push(...String(chunk).split('\n'));
    } catch (err) { /* reported by the assertions */ }
  })();
  const format = {mod: 'gen9', gameType: 'singles', gen: 9, ruleset: [], effectType: 'Format'};
  if (towerFx !== undefined) format.towerFx = towerFx;
  stream.write('>start ' + JSON.stringify({format, seed: [1, 2, 3, 4]}));
  stream.write('>player p1 ' + JSON.stringify({name: 'A', team: BLASTOISE(items[0])}));
  stream.write('>player p2 ' + JSON.stringify({name: 'B', team: CHARIZARD(items[1])}));
  await sleep(200);
  for (let turn = 0; turn < turns && !stream.battle.ended; turn++) {
    stream.write('>p1 ' + moves[0]);
    stream.write('>p2 ' + moves[1]);
    await sleep(200);
  }
  return {lines, battle: stream.battle};
}

const mon = (b, side) => b.battle.sides[side].active[0];
const pct = (b, side) => Math.round(mon(b, side).hp * 100 / mon(b, side).maxhp);
const said = (b, pattern) => b.lines.some(line => pattern.test(line));
/** Damage p2's first attack did to p1, from the log's first -damage line on p1. */
function firstHitOnP1(b) {
  for (const line of b.lines) {
    const m = /^\|-damage\|p1a: [^|]+\|(\d+)\/(\d+)/.exec(line);
    if (m && Number(m[2]) === mon(b, 0).maxhp) return Number(m[2]) - Number(m[1]);
  }
  return null;
}

const tests = [];
const test = (name, fn) => tests.push({name, fn});

test('Lullaby Box: the boss starts asleep', async () => {
  const b = await battle({towerFx: opsOf('lullaby_box'), turns: 0});
  assert.strictEqual(mon(b, 1).status, 'slp');
});
test('Thief\'s Gloves: the boss\'s Leftovers never heal it', async () => {
  const b = await battle({towerFx: opsOf('thiefs_gloves'), turns: 2, items: ['none', 'leftovers']});
  assert.ok(!said(b, /\|-heal\|p2a: .*\[from\] item: Leftovers/), 'Leftovers healed');
  const control = await battle({turns: 2, items: ['none', 'leftovers']});
  assert.ok(said(control, /\|-heal\|p2a: .*\[from\] item: Leftovers/), 'the control battle should show Leftovers working');
});
test('Withering Thorns: the boss starts -1 Atk and -1 Sp. Atk', async () => {
  const b = await battle({towerFx: opsOf('withering_thorns'), turns: 0});
  assert.strictEqual(mon(b, 1).boosts.atk, -1); assert.strictEqual(mon(b, 1).boosts.spa, -1);
});
test('Shield Breaker: the boss starts -1 Def and -1 Sp. Def', async () => {
  const b = await battle({towerFx: opsOf('shield_breaker'), turns: 0});
  assert.strictEqual(mon(b, 1).boosts.def, -1); assert.strictEqual(mon(b, 1).boosts.spd, -1);
});
test('Vile Thorn: the boss starts badly poisoned', async () => {
  const b = await battle({towerFx: opsOf('vile_thorn'), turns: 0});
  assert.strictEqual(mon(b, 1).status, 'tox');
});
test('Trailblazer\'s Map: your lead starts +1 Speed', async () => {
  const b = await battle({towerFx: opsOf('trailblazers_map'), turns: 0});
  assert.strictEqual(mon(b, 0).boosts.spe, 1);
});
test('Ranger\'s Spyglass: +1 Accuracy for you, -1 Evasion for the boss', async () => {
  const b = await battle({towerFx: opsOf('rangers_spyglass'), turns: 0});
  assert.strictEqual(mon(b, 0).boosts.accuracy, 1); assert.strictEqual(mon(b, 1).boosts.evasion, -1);
});
test('Clockwork Heart: from turn 4 your lead is +1 Atk, Sp. Atk and Speed (not before)', async () => {
  const early = await battle({towerFx: opsOf('clockwork_heart'), moves: ['move 4', 'move 4'], turns: 2});
  assert.strictEqual(mon(early, 0).boosts.spa, 0);
  const b = await battle({towerFx: opsOf('clockwork_heart'), moves: ['move 4', 'move 4'], turns: 4});
  assert.ok(said(b, /Clockwork Heart winds up/), 'announced');
  assert.strictEqual(mon(b, 0).boosts.atk, 1); assert.strictEqual(mon(b, 0).boosts.spa, 1); assert.strictEqual(mon(b, 0).boosts.spe, 1);
});
test('Executioner\'s Mark: fires once the boss drops below 30% HP', async () => {
  const b = await battle({towerFx: opsOf('executioners_mark').concat([{op: 'hp', sides: ['p2'], percent: 50}]), moves: ['move 2', 'move 2'], turns: 2});
  assert.ok(said(b, /Executioner's Mark glows/), 'announced: ' + b.lines.filter(l => l.startsWith('|-damage|p2a')).join(' '));
});
test('Ember of Rebirth: below 25% HP your lead recovers to 60%', async () => {
  const b = await battle({towerFx: opsOf('ember_of_rebirth').concat([{op: 'hp', sides: ['p1'], percent: 20}]), moves: ['move 2', 'move 4'], turns: 1});
  assert.ok(said(b, /Ember of Rebirth flares/), 'announced');
  assert.ok(pct(b, 0) >= 55, 'your lead is at ' + pct(b, 0) + '%');
});
test('Spring Water Flask: on turn 3 your lead is back to 70% and its stat drops are gone', async () => {
  const extra = [{op: 'hp', sides: ['p1'], percent: 40}, {op: 'boost', sides: ['p1'], stat: 'def', stages: -2}];
  const b = await battle({towerFx: opsOf('spring_flask').concat(extra), moves: ['move 3', 'move 4'], turns: 3});
  assert.ok(said(b, /Spring Water Flask refreshes/), 'announced');
  assert.strictEqual(mon(b, 0).boosts.def, 0);
  assert.ok(pct(b, 0) >= 60, 'your lead is at ' + pct(b, 0) + '%');
});
test('Oaken Buckler: the first hit you take is a quarter smaller', async () => {
  const moves = ['move 4', 'move 1'];   // Earthquake misses nothing that matters; Flamethrower into Blastoise
  const control = await battle({moves, turns: 1});
  const b = await battle({towerFx: opsOf('oaken_buckler'), moves, turns: 1});
  const d0 = firstHitOnP1(control), d1 = firstHitOnP1(b);
  assert.ok(d0 && d1 && Math.abs(d1 / d0 - 0.75) < 0.08, 'took ' + d1 + ' against ' + d0);
});
test('Oaken Buckler: guarded on turns 1 to 3, a plain hit on turn 4', async () => {
  const moves = ['move 4', 'move 1'];
  const b = await battle({towerFx: opsOf('oaken_buckler'), moves, turns: 5});
  const control = await battle({moves, turns: 5});
  // p1's HP after each hit it takes; the size of a hit is the drop from the one before
  const full = mon(control, 0).maxhp;
  const after = log => log.lines.map(l => /^\|-damage\|p1a: [^|]+\|(\d+)\/(\d+)$/.exec(l)).filter(m => m && Number(m[2]) === full).map(m => Number(m[1]));
  const drops = hp => hp.map((v, k) => (k === 0 ? mon(control, 0).maxhp : hp[k - 1]) - v);
  const guarded = drops(after(b)), plain = drops(after(control));
  assert.ok(guarded.length >= 4 && plain.length >= 4, 'four hits each: ' + guarded + ' / ' + plain);
  for (const turn of [0, 1, 2]) assert.ok(guarded[turn] < plain[turn], 'turn ' + (turn + 1) + ' guarded: ' + guarded + ' vs ' + plain);
  assert.strictEqual(guarded[3], plain[3], 'turn 4 unguarded: ' + guarded + ' vs ' + plain);
});
test('Adrenaline Vial: below 40% HP your lead gains +2 Atk and +2 Sp. Atk', async () => {
  const b = await battle({towerFx: opsOf('adrenaline_vial').concat([{op: 'hp', sides: ['p1'], percent: 35}]), turns: 1});
  assert.ok(said(b, /Adrenaline Vial kicks in/), 'announced');
  assert.strictEqual(mon(b, 0).boosts.atk, 2); assert.strictEqual(mon(b, 0).boosts.spa, 2);
});
test('Kindling Fuse: your lead enrages at the end of turn 3', async () => {
  const b = await battle({towerFx: opsOf('kindling_fuse'), moves: ['move 4', 'move 4'], turns: 4});
  assert.ok(mon(b, 0).boosts.atk >= 1 && mon(b, 0).boosts.spa >= 1, JSON.stringify(mon(b, 0).boosts));
});
test('Blood Pact: start at 70% HP, and your hits heal you', async () => {
  const start = await battle({towerFx: opsOf('blood_pact'), turns: 0});
  assert.ok(Math.abs(pct(start, 0) - 70) <= 1, pct(start, 0) + '%');
  const b = await battle({towerFx: opsOf('blood_pact'), moves: ['move 1', 'move 4'], turns: 1});
  assert.ok(said(b, /\|-heal\|p1a: .*\[from\] drain/), 'no drain heal in the log');
});
test('Gilded Tooth: your hits heal you a little', async () => {
  const b = await battle({towerFx: opsOf('gilded_tooth').concat([{op: 'hp', sides: ['p1'], percent: 50}]), moves: ['move 1', 'move 4'], turns: 1});
  assert.ok(said(b, /\|-heal\|p1a: .*\[from\] drain/), 'no drain heal in the log');
});
test('Overclock Gear: +2 Speed, +1 Atk, +1 Sp. Atk at once, and it overheats on turn 4', async () => {
  const start = await battle({towerFx: opsOf('overclock_gear'), turns: 0});
  assert.strictEqual(mon(start, 0).boosts.spe, 2); assert.strictEqual(mon(start, 0).boosts.atk, 1); assert.strictEqual(mon(start, 0).boosts.spa, 1);
  const b = await battle({towerFx: opsOf('overclock_gear'), moves: ['move 4', 'move 4'], turns: 4});
  assert.ok(said(b, /Overclock Gear overheats/), 'announced');
});
test('Cursed Doubloon: your lead starts at 85% HP', async () => {
  const b = await battle({towerFx: opsOf('cursed_doubloon'), turns: 0});
  assert.ok(Math.abs(pct(b, 0) - 85) <= 1, pct(b, 0) + '%');
});
test('Miser\'s Lockbox: your hits are a tenth smaller', async () => {
  const hitOnP2 = log => { for (const l of log.lines) { const m = /^\|-damage\|p2a: [^|]+\|(\d+)\/(\d+)/.exec(l); if (m && Number(m[2]) === mon(log, 1).maxhp) return Number(m[2]) - Number(m[1]); } return null; };
  const control = await battle({moves: ['move 3', 'move 4'], turns: 1});
  const b = await battle({towerFx: opsOf('misers_lockbox'), moves: ['move 3', 'move 4'], turns: 1});
  const d0 = hitOnP2(control), d1 = hitOnP2(b);
  assert.ok(d0 && d1 && Math.abs(d1 / d0 - 0.9) < 0.06, 'dealt ' + d1 + ' against ' + d0);
});
for (const [id, kind, value, pattern] of [['ember_brand', 'weather', 'sunnyday', /\|-weather\|SunnyDay/], ['tide_charm', 'weather', 'raindance', /\|-weather\|RainDance/],
  ['storm_coil', 'terrain', 'electricterrain', /Electric Terrain/], ['verdant_seed', 'terrain', 'grassyterrain', /Grassy Terrain/]]) {
  test(id + ': sets its field for five turns', async () => {
    const b = await battle({towerFx: opsOf(id), turns: 0});
    assert.strictEqual(kind === 'weather' ? b.battle.field.weather : b.battle.field.terrain, value);
    assert.ok(said(b, pattern), 'the log shows it');
  });
}

(async () => {
  fx.install({Battle});
  let failed = 0;
  for (const {name, fn} of tests) {
    try {
      await fn();
      console.log('  [PASS] ' + name);
    } catch (err) {
      failed++;
      console.log('  [FAIL] ' + name + ': ' + (err && err.message));
    }
  }
  console.log('\n' + (tests.length - failed) + '/' + tests.length + ' relic checks passed');
  process.exit(failed ? 1 : 0);
})();
