#!/usr/bin/env node
// How hard are the regular bosses, and does a floor rule (a boss pool's `twists`) keep a fight about as hard? Run
// `node validation/showdown/floor_twist_sim.js --showdown-dir <rig>/showdown --raids-dir <SnobblemonRaids> [--teams 12] [--tower rootvale] [--bosses-only]`.
// Plays challenge_sim.js's fights: each pool's bosses plain, then the whole pool under each of its rules. A relative yardstick, not a
// prediction. Exits 1 on a fight that does not finish or an effect that could not be applied.

const fs = require('fs');
const path = require('path');
const POOLS = path.resolve(__dirname, '../../src/main/resources/data/cobbletowers/cobbletowers/boss_pools');
const {fight, team, mulberry, bossDef, resolve} = require('./challenge_sim.js');
const args = process.argv.slice(2);
const TEAMS = args.includes('--teams') ? Number(args[args.indexOf('--teams') + 1]) : 12;
const TOWERS = args.includes('--tower') ? [args[args.indexOf('--tower') + 1]] : ['neutral', 'rootvale', 'tideforge', 'duskvale'];

(async () => {
  const log = console.log;
  let faults = 0;
  console.log = line => {
    const hit = /Phase (\S+) fired \((\d+) of (\d+)|Applied (\d+) of (\d+) tower/.exec(String(line));
    if (hit && (hit[2] !== hit[3] || hit[4] !== hit[5])) { faults++; log('FAULT', line); }
  };
  for (const tower of TOWERS) {
    for (const half of ['early', 'late']) {
      const pool = JSON.parse(fs.readFileSync(path.join(POOLS, tower, half + '.json'), 'utf8'));
      const bosses = pool.entries.map(e => e.definition.split(':')[1]).map(id => ({id, def: bossDef(id)}));
      for (const boss of bosses) if (!boss.def) throw new Error(`no raid definition for ${boss.id} (pass --raids-dir)`);
      const play = async ops => {
        const rng = mulberry(11);
        const rows = [];
        for (const boss of bosses) {
          let win = 0, turns = 0;
          for (let i = 0; i < TEAMS; i++) {
            const r = await fight(team(rng), boss, {health: 100, ops}, 9000 + i);
            if (r.timeout) { faults++; log('FAULT timeout', boss.id); }
            win += r.won ? 1 : 0;
            turns += r.turns;
          }
          rows.push({id: boss.id, win: 100 * win / TEAMS, turns: turns / TEAMS});
        }
        return rows;
      };
      const mean = rows => rows.reduce((s, r) => s + r.win, 0) / rows.length;
      const plain = await play([]);
      log(`\n${tower} ${half}: ${mean(plain).toFixed(0)}% won plain`);
      log('  ' + plain.map(r => `${r.id} ${r.win.toFixed(0)}% ${r.turns.toFixed(0)}t`).join(', '));
      if (args.includes('--bosses-only')) continue;
      for (const twist of pool.twists || []) {
        const change = mean(await play(twist.ops.map(resolve))) - mean(plain);
        log(`  ${twist.name.padEnd(18)} ${change >= 0 ? '+' : ''}${change.toFixed(0)}`);
      }
    }
  }
  log(faults ? `\n${faults} FAULTS` : '\nno faults');
  process.exit(faults ? 1 : 0);
})().catch(err => { console.error(err); process.exit(1); });
