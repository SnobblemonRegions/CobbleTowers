#!/usr/bin/env node
// Do the milestone bosses' phases (P58) fire, and do they keep the fight about as hard? Run
// `node validation/showdown/boss_phase_sim.js --showdown-dir <rig>/showdown --raids-dir <SnobblemonRaids> [--teams 60]`.
// Reuses challenge_sim.js's fights (same teams, seeds, greedy player and mirrored pool): each boss once without its phases and once
// with them. A relative yardstick for one player, not a prediction. The player never reacts to a phase, so a real team does better.

const fs = require('fs');
const path = require('path');
const MILESTONES = path.resolve(__dirname, '../../src/main/resources/data/cobbletowers/cobbletowers/milestones');
const {fight, team, mulberry, bossDef, resolve} = require('./challenge_sim.js');
const args = process.argv.slice(2);
const opt = (name, fallback) => args.includes('--' + name) ? args[args.indexOf('--' + name) + 1] : fallback;
const TEAMS = Number(opt('teams', 60));
const HEALTH = Number(opt('health', 100));   // percent of the boss's own pool

(async () => {
  let failed = false;
  const log = console.log;
  log(`${TEAMS} fights a boss each way, boss health ${HEALTH}%`);
  log('boss                      win plain -> phased   party HP lost   turns     phases fired (share of fights)');
  for (const tower of ['neutral', 'rootvale', 'tideforge', 'duskvale']) {
    for (const file of ['boss_05', 'champion_10']) {
      const milestone = JSON.parse(fs.readFileSync(path.join(MILESTONES, tower, file + '.json'), 'utf8'));
      const id = milestone.raid_definition.split(':')[1];
      const boss = {id, def: bossDef(id)};
      if (!boss.def) throw new Error(`no raid definition for ${id} (pass --raids-dir)`);
      const phases = (milestone.phases || []).map(p => resolve({op: 'phase', ...p}));
      const totals = [];
      const fired = {};
      let faults = 0;
      for (const ops of [[], phases]) {
        const rng = mulberry(11);
        const sum = {win: 0, lost: 0, turns: 0};
        for (let i = 0; i < TEAMS; i++) {
          console.log = line => {
            const hit = /Phase (\S+) fired \((\d+) of (\d+)/.exec(String(line));
            if (!hit) return;
            fired[hit[1]] = (fired[hit[1]] || 0) + 1;
            if (hit[2] !== hit[3]) faults++;
          };
          const r = await fight(team(rng), boss, {health: HEALTH, ops}, 9000 + i);
          console.log = log;
          sum.win += r.won ? 1 : 0;
          sum.lost += r.lost;
          sum.turns += r.turns;
          if (r.timeout) faults++;
        }
        totals.push(sum);
      }
      const pct = n => (100 * n / TEAMS).toFixed(0).padStart(3) + '%';
      const [a, b] = totals;
      const names = phases.map(p => `${p.id} ${pct(fired[p.id] || 0).trim()}`).join(', ');
      if (faults || !phases.length || phases.some(p => !fired[p.id])) failed = true;
      log(`${(tower + ' ' + id).padEnd(26)}${pct(a.win)} -> ${pct(b.win)}         ${pct(a.lost)} -> ${pct(b.lost)}   ${(a.turns / TEAMS).toFixed(0)} -> ${(b.turns / TEAMS).toFixed(0)}   ${names}${faults ? `  [${faults} FAULTS]` : ''}`);
    }
  }
  process.exit(failed ? 1 : 0);
})().catch(err => { console.error(err); process.exit(1); });
