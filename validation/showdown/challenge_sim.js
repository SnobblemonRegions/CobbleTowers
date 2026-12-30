#!/usr/bin/env node
// Tuning aid for the challenge cards (7 Dec 2026): does a drafted card make the boss fight harder, and by how much? Run
// `node validation/showdown/challenge_sim.js --showdown-dir <rig>/showdown [--raids-dir <SnobblemonRaids>]`.
// Plays real Showdown battles with the real tower-fx.js: a strong level-100 rental team against a level-100 tower boss
// whose shared pool is mirrored as CobbleRaids does it, once with no card and once with each card. A relative yardstick, not a
// prediction: one player, one boss action a turn, a greedy player who never sets up or switches by choice (so
// No Retreat and No Setup cost it nothing here), no relics, items left on.
//
// Mirrors the Java: the pool is base_health x (boss level / definition level) (RaidScalingPolicy.forLevel), scaled by
// the card's boss_health_percent; drafted boss levels a level-100 boss cannot take come back as
// ModifierEffects.BOSS_HEALTH_PERCENT_PER_CLAMPED_LEVEL percent of health each; battle ops resolve `side` as Java does.

const fs = require('fs');
const path = require('path');

const args = process.argv.slice(2);
const opt = (name, fallback) => {
  const i = args.indexOf('--' + name);
  return i >= 0 ? args[i + 1] : fallback;
};
const ROOT = path.resolve(__dirname, '../..');
const SHOWDOWN = path.resolve(opt('showdown-dir', process.env.SHOWDOWN_DIR || 'showdown'));
const RAIDS = path.resolve(opt('raids-dir', path.join(ROOT, '../../SnobblemonRaids')));
const DATA = path.join(ROOT, 'src/main/resources/data');
const MODIFIERS = path.resolve(opt('modifiers-dir', path.join(DATA, 'cobbletowers/cobbletowers/modifiers')));
const SETS = path.join(DATA, 'cobbletowers/cobbletowers/rental_sets');
const POOLS = path.join(DATA, 'cobbletowers/cobbletowers/boss_pools');
const FX_FILE = path.join(ROOT, 'src/main/resources/assets/cobbletowers/showdown/tower-fx.js');
const TEAMS = Number(opt('teams', 4));            // teams per boss
const BOSSES = Number(opt('bosses', 66));          // how many of the tower bosses (sorted by id)
const LEVEL = 100;
const CLAMPED_PERCENT = Number(opt('clamped-percent', 5));   // ModifierEffects.BOSS_HEALTH_PERCENT_PER_CLAMPED_LEVEL
const ONLY = opt('cards', '');                     // comma-separated card ids; empty = every non-relic challenge card
const SEED = Number(opt('seed', 11));
const SETUP = opt('setup', 'on') !== 'off';        // the player uses a setup move while healthy

globalThis.__TOWER_FX_TEST__ = true;
const BS = require(path.join(SHOWDOWN, 'sim/battle-stream'));
const {Dex} = require(path.join(SHOWDOWN, 'sim/dex'));
const {Battle} = require(path.join(SHOWDOWN, 'sim/battle'));
require(FX_FILE).install({Battle});

// The shared pool, as CobbleRaids' raid-patch.js keeps it: the boss keeps its own HP stat, every point of damage it takes
// comes off the pool, and its simulated HP only mirrors the pool's fraction (never below 1 until the pool is empty). So
// weather, poison and other percentage chip deal what they would to the boss itself, not a share of the pool.
const {Pokemon} = require(path.join(SHOWDOWN, 'sim/pokemon'));
const fxStart = Battle.prototype.start;
Battle.prototype.start = function () {
  const pool = this.format && this.format.simPool;
  if (pool) this.simPool = {max: pool, cur: pool};
  return fxStart.apply(this, arguments);
};
const mirror = (mon, pool) => pool.cur >= pool.max ? mon.maxhp : Math.max(1, Math.min(mon.maxhp - 1, Math.floor(mon.maxhp * pool.cur / pool.max)));
const bossPool = mon => mon && mon.side && mon.side.id === 'p2' && mon.battle && mon.battle.simPool;
const showdownDamage = Pokemon.prototype.damage;
Pokemon.prototype.damage = function (d, source = null, effect = null) {
  const pool = bossPool(this);
  if (!pool || !this.hp) return showdownDamage.call(this, d, source, effect);
  d = this.battle.trunc(d);
  if (!(d > 0)) return 0;
  pool.cur = Math.max(0, pool.cur - d);
  if (pool.cur === 0) return showdownDamage.call(this, this.hp, source, effect);
  this.hp = mirror(this, pool);
  return d;
};
const showdownHeal = Pokemon.prototype.heal;
Pokemon.prototype.heal = function (d, source = null, effect = null) {
  const pool = bossPool(this);
  if (!pool || !this.hp) return showdownHeal.call(this, d, source, effect);
  d = this.battle.trunc(d);
  if (!(d > 0) || pool.cur >= pool.max) return false;
  const healed = Math.min(d, pool.max - pool.cur);
  pool.cur += healed;
  this.hp = mirror(this, pool);
  return healed;
};

function mulberry(seed) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6D2B79F5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

// ---- the bosses and teams
// ------------------------------------------------------------------------------------------

const json = file => JSON.parse(fs.readFileSync(file, 'utf8'));
const walk = dir => fs.readdirSync(dir, {withFileTypes: true}).flatMap(d => d.isDirectory() ? walk(path.join(dir, d.name)) : d.name.endsWith('.json') ? [path.join(dir, d.name)] : []);
const bossIds = [...new Set(walk(POOLS).flatMap(f => (fs.readFileSync(f, 'utf8').match(/"cobbleraids:[a-z0-9_]+"/g) || [])
  .map(s => s.slice(13, -1))))].sort();
function bossDef(id) {
  for (const dir of [path.join(DATA, 'cobbleraids/raids'), path.join(RAIDS, 'src/main/resources/data/cobbleraids/raids')]) {
    const file = path.join(dir, id + '.json');
    if (fs.existsSync(file)) return json(file);
  }
  return null;
}
const bosses = bossIds.map(id => ({id, def: bossDef(id)})).filter(b => b.def && Array.isArray(b.def.moves) && b.def.moves.length)
  .slice(0, BOSSES);

const sets = fs.readdirSync(SETS).filter(f => f.endsWith('.json')).sort().map(f => json(path.join(SETS, f)));
const RANKS = ['common', 'uncommon', 'rare', 'epic', 'legendary', 'mythic'];

/** A strong team: six distinct sets, at most two legendaries, the rest drawn from rare and up where it can. */
function team(rng) {
  const pick = [];
  const strong = sets.filter(s => RANKS.indexOf(s.rarity) >= 2);
  const shuffled = [...strong].sort(() => rng() - 0.5);
  for (const s of shuffled) {
    if (pick.length >= 6) break;
    if (RANKS.indexOf(s.rarity) >= 4 && pick.filter(p => RANKS.indexOf(p.rarity) >= 4).length >= 2) continue;
    pick.push(s);
  }
  return pick;
}

function pack(m, n) {
  const item = m.item ? m.item.replace('cobblemon:', '').replace(/_/g, '') : 'none';
  return [m.species, m.species, `00000000-0000-0000-0000-${String(n).padStart(12, '0')}`, '', '', '', item, m.ability,
    m.moves.join(','), m.moves.map(() => '32/32').join(','), m.nature, m.evs.join(','), '', (m.ivs || [31, 31, 31, 31, 31, 31]).join(','), '',
    String(LEVEL), ''].join('|');
}

function bossSet(def) {
  const species = Dex.species.get(def.species.split(':')[1]);
  const ability = def.ability || Object.values(species.abilities)[0];
  return {species: species.name, ability: String(ability).toLowerCase().replace(/[^a-z0-9]/g, ''), nature: 'Hardy',
    moves: def.moves.map(m => m.replace(/^cobblemon:/, '')), evs: [0, 0, 0, 0, 0, 0], ivs: [31, 31, 31, 31, 31, 31]};
}

const basePool = def => Math.round((def.base_health || 1100) * (def.level > 0 && LEVEL > def.level ? LEVEL / def.level : 1));

// ---- the cards
// ----------------------------------------------------------------------------------------------------

/** A card's effect at the top of the tower: the pool percentage and the concrete battle ops. */
function cardEffect(card) {
  const e = card.effect || {};
  const offset = Math.max(0, e.boss_level_offset || 0);
  const health = (e.boss_health_percent || 100) * (100 + CLAMPED_PERCENT * offset) / 100;
  const ops = (e.battle || []).map(op => resolve(op));
  if (e.weather) ops.push({op: 'weather', id: e.weather});
  if (e.terrain) ops.push({op: 'terrain', id: e.terrain});
  return {health, ops, items: e.allow_items !== false, banned: e.banned_moves || [], describe: [e.weather || '', e.terrain || '',
    e.allow_items === false ? 'no items' : '', e.banned_moves ? 'banned moves' : '', e.custom ? e.custom : '',offset ? `+${offset} lv` : '', e.boss_health_percent && e.boss_health_percent !== 100 ? `${e.boss_health_percent}% hp` : '',
    ...(e.battle || []).map(op => op.op + (op.every ? '/' + op.every : '') + (op.percent ? ' ' + op.percent + '%' : '') + (op.stages ? ' ' + op.stat + '+' + op.stages : ''))]
    .filter(Boolean).join(', ')};
}

function resolve(op) {
  const out = JSON.parse(JSON.stringify(op));
  const side = s => s === 'self' ? ['p1'] : s === 'foe' ? ['p2'] : ['p1', 'p2'];
  if (out.side) { out.sides = side(out.side); delete out.side; }
  if (Array.isArray(out.do)) out.do = out.do.map(resolve);
  return out;
}

const cards = fs.readdirSync(MODIFIERS).filter(f => f.endsWith('.json')).map(f => ({id: f.slice(0, -5), ...json(path.join(MODIFIERS, f))}))
  .filter(c => c.relic !== true)
  .filter(c => !ONLY || ONLY.split(',').includes(c.id))
  .filter(c => ['severe', 'moderate'].includes(c.risk));

// ---- play
// ----------------------------------------------------------------------------------------------------------

function effectiveness(moveType, targetTypes) {
  let mod = 1;
  for (const t of targetTypes) {
    const e = Dex.types.get(moveType).damageTaken[t];
    mod *= e === 1 ? 2 : e === 2 ? 0.5 : e === 3 ? 0 : 1;
  }
  return mod;
}

function moveScore(mon, species, id, targetTypes) {
  const move = Dex.moves.get(id);
  if (!move.basePower) return 0;
  const stab = species.types.includes(move.type) ? 1.5 : 1;
  return (move.category === 'Physical' ? mon.stats.atk : mon.stats.spa) * move.basePower * stab
    * effectiveness(move.type, targetTypes) * (move.accuracy === true ? 1 : move.accuracy / 100) * (move.priority > 0 ? 1.1 : 1);
}

/** A real player's habit: set up once or twice while healthy, then attack. */
function setupMove(request, battle) {
  const mon = battle && battle.sides[0].active[0];
  if (!mon || mon.hp < mon.maxhp * 0.7) return 0;
  for (const [i, entry] of request.active[0].moves.entries()) {
    if (entry.disabled) continue;
    const move = Dex.moves.get(entry.id);
    const boosts = move.category === 'Status' && move.target === 'self' && move.boosts;
    if (!boosts || !(boosts.atk > 0 || boosts.spa > 0)) continue;
    if ((boosts.atk > 0 && mon.boosts.atk < 2) || (boosts.spa > 0 && mon.boosts.spa < 2)) return i + 1;
  }
  return 0;
}

function choose(request, foeTypes, rng, greed) {
  const side = request.side.pokemon;
  if (request.forceSwitch) {
    let pick = -1, best = -1;
    side.forEach((mon, i) => {
      if (mon.active || mon.condition.endsWith(' fnt')) return;
      const species = Dex.species.get(mon.details.split(',')[0]);
      const score = Math.max(0, ...mon.moves.map(id => moveScore(mon, species, id, foeTypes)));
      if (score > best) { best = score; pick = i; }
    });
    return pick < 0 ? 'pass' : `switch ${pick + 1}`;
  }
  const active = side.find(mon => mon.active);
  const species = Dex.species.get(active.details.split(',')[0]);
  const usable = request.active[0].moves.map((m, i) => ({m, i})).filter(x => !x.m.disabled);
  if (!usable.length) return 'move 1';
  if (rng() > greed) return `move ${usable[Math.floor(rng() * usable.length)].i + 1}`;
  let pick = usable[0].i, best = -1;
  for (const {m, i} of usable) {
    const score = moveScore(active, species, m.id, foeTypes) || 1;
    if (score > best) { best = score; pick = i; }
  }
  return `move ${pick + 1}`;
}

async function fight(team, boss, effect, seed) {
  const rng = mulberry(seed);
  const mine = team.map(m => ({...m, item: effect.items === false ? null : m.item,
    moves: m.moves.filter(id => !(effect.banned || []).includes(id)).concat(m.moves.every(id => (effect.banned || []).includes(id)) ? ['struggle'] : [])}));
  const stream = new BS.BattleStream();
  const streams = BS.getPlayerStreams(stream);
  const format = {mod: 'gen9', gameType: 'singles', gen: 9, ruleset: [], effectType: 'Format',
    towerFx: effect.ops, simPool: Math.max(1, Math.round(basePool(boss.def) * effect.health / 100))};
  let done;
  const finished = new Promise(resolve => { done = resolve; });
  const typesOf = i => { const p = stream.battle && stream.battle.sides[i].active[0]; return p ? p.getTypes() : []; };
  const decide = async (s, who) => {
    for await (const chunk of s) {
      for (const line of String(chunk).split('\n')) {
        if (line.startsWith('|request|')) {
          const request = JSON.parse(line.slice(9));
          if (request.wait) continue;
          const setup = who === 'p1' && SETUP && !request.forceSwitch ? setupMove(request, stream.battle) : 0;
          if (setup) streams.p1.write(`move ${setup}`);
          else if (who === 'p1') streams.p1.write(choose(request, typesOf(1), rng, 1));
          else streams.p2.write(choose(request, typesOf(0), rng, 0.7));
        } else if (line.startsWith('|win|') || line === '|tie') {
          done(line);
        }
      }
    }
  };
  decide(streams.p1, 'p1');
  decide(streams.p2, 'p2');
  streams.omniscient.write('>start ' + JSON.stringify({format, seed: [seed & 0xffff, 2, 3, 4]}));
  streams.omniscient.write('>player p1 ' + JSON.stringify({name: 'Player', team: mine.map((m, n) => pack(m, n + 1)).join(']')}));
  streams.omniscient.write('>player p2 ' + JSON.stringify({name: 'Boss', team: pack(bossSet(boss.def), 101)}));
  const result = await Promise.race([finished, new Promise(resolve => setTimeout(() => resolve('timeout'), 30000))]);
  const party = stream.battle.sides[0].pokemon;
  const won = result === '|win|Player';
  const lost = 1 - party.reduce((s, p) => s + p.hp, 0) / party.reduce((s, p) => s + p.maxhp, 0);
  const pool = stream.battle.simPool;
  return {won, lost, bossLeft: pool ? pool.cur / pool.max : 1, turns: stream.battle.turn, timeout: result === 'timeout'};
}

// ---- the report
// ----------------------------------------------------------------------------------------------------

module.exports = {fight, team, mulberry, bossDef, resolve};   // boss_phase_sim.js and floor_twist_sim.js play their fights with these

if (require.main === module) (async () => {
  const rng = mulberry(SEED);
  const teams = [];
  for (const b of bosses) for (let t = 0; t < TEAMS; t++) teams.push({boss: b, team: team(rng), seed: 9000 + teams.length});
  const rows = [];
  const run = async (label, risk, effect) => {
    let wins = 0, lost = 0, left = 0, turns = 0, timeouts = 0;
    for (const t of teams) {
      const r = await fight(t.team, t.boss, effect, t.seed);
      if (r.won) wins++;
      lost += r.lost;
      left += r.bossLeft;
      turns += r.turns;
      if (r.timeout) timeouts++;
    }
    const n = teams.length;
    const row = {label, risk, describe: effect.describe || '', win: wins / n, lost: lost / n, left: left / n, turns: turns / n, timeouts};
    rows.push(row);
    console.error(`${label}: ${(100 * row.win).toFixed(0)}% won`);
    return row;
  };
  const base = await run('(no card)', '', {health: 100, ops: [], describe: ''});
  for (const card of cards) await run(card.id, card.risk, cardEffect(card));
  console.log(`${teams.length} fights a card: ${bosses.length} tower bosses x ${TEAMS} strong level-100 rental teams, the pool mirrored as in raid-patch.js`);
  console.log('card                 risk      win   party HP lost  boss pool left  turns   effect');
  const order = {'': 0, severe: 1, moderate: 2};
  for (const r of rows.sort((a, b) => order[a.risk] - order[b.risk] || a.win - b.win)) {
    const dWin = r === base ? '' : ` (${r.win >= base.win ? '+' : ''}${(100 * (r.win - base.win)).toFixed(0)})`;
    console.log(`${r.label.padEnd(20)} ${r.risk.padEnd(9)} ${(100 * r.win).toFixed(0).padStart(3)}%${dWin.padEnd(6)} ${(100 * r.lost).toFixed(0).padStart(6)}%       ${(100 * r.left).toFixed(0).padStart(6)}%      ${r.turns.toFixed(0).padStart(4)}   ${r.describe}${r.timeouts ? '  [' + r.timeouts + ' timed out]' : ''}`);
  }
  process.exit(0);
})().catch(err => { console.error(err); process.exit(1); });
