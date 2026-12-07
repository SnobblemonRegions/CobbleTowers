# Threat, boss rush and the modifier pass (balance phase 2)

CobbleTowers' half of the Threat balance (AscensionLib's half is its `docs/BALANCE-THREAT.md`). Everything Threat-specific
switches on with AscensionLib's `threat.enabled`; with it off, towers fight and pay as before. The boss-only rule and the
modifier pass below apply whatever the Threat setting is.

## Threat at the door

- The lobby offers Threat 0-VI (`/tower threat <0-6>` or the lobby picker). 0 means the legacy scouting tiers.
- A fight's band is entry + Ascension cycle (+1 for the champion), capped at VII. VII is reached only through cycles.
- The old Ascension growth (extra opponents, boss health, enemy EVs) starts only past VII; the loot factor still counts every cycle.
- The door shows AscensionLib's recommendation from the party's mean rarity. It is advice, never a lock.

## Boss only

Towers have no ordinary battles. Every floor is its boss: a milestone floor's own boss, or one drawn from the floor's
`boss_pool`. `"boss_rush"` in a tower definition defaults to true; the opponent waves, the encounter pools, the enemy
`level_offset` and `extra_opponents` effects and the `encounter` modifier type no longer exist. An Ascension's extra
opponents are an enrage on the boss: one is an enrage every 5 turns, two every 4, three every 3.

Echo Duels and the Trick or Treat vault mimic are exhibition fights built from the floor's boss draw: the boss's level
and species stand in for one Pokemon (an Echo swaps in its own Pokemon, the mimic wears its Mimikyu costume).

## Modifier pass

| Rule | Value |
| --- | --- |
| Relic damage cap | together the party's damage rules deal at most x1.35 and take at least x0.80 (`cap` op) |
| Reward percent | drafted percentages add (+20% and +50% is +70%), capped at x3; Raid Points are never multiplied |
| Clamped levels | each boss level the level cap swallows comes back as +5% boss health (3% until 7 Dec 2026) |
| Completion score | share of risk taken (7 Dec 2026, Threat or not): each challenge draft adds what the picked card risks above minor (minor 0, moderate 1, severe 2; relic drafts skipped) and the most any card in it risked; the chest tier comes from 10 x taken / offered, rounded, against AscensionLib's 0/2/5/8 tiers |
| `enrage` op | `{"op":"enrage","side":"foe","every":N}`: +1 Atk and SpA every N turns |

Changed cards: War Banner x1.10 damage; Iron Hide x0.92 taken; Berserker's Mask x1.25 damage, 80% HP; Glass Cannon is a
relic, x1.40 damage, 60% HP; typed charms x1.15; Reckless Banner x1.20 dealt, x1.12 taken; Offense Set (4) x1.12;
Fragile Champion is a relic, boss 85% HP; Sharpened Claws boss +2 levels; Seasoned Ranks boss +3; Double Trouble boss
+5; Crowded Floor, Mob Rule, Gauntlet and Gambler's Coin enrage the boss every 4, 2, 5 and 4 turns; Golden Idol and
Giant Slayer move their levels to the boss; Veteran's Medal boss -2; No Setup is severe.

Harder severe cards (7 Dec 2026, owner: players could pick severe cards and still win). Measured with
`node validation/showdown/challenge_sim.js --showdown-dir <rig>/showdown`: strong level-100 rental teams against every
tower boss at level 100, with no card a team wins about 80%. Every severe card now costs about 15-28 win points there
(before: 0-10, apart from Colossus and Mob Rule), moderate cards 3-8:
Bulwark boss 160% HP, one copy; Field Hospital boss 160% HP; Champion's Vigil also deals x1.15 damage; Double Trouble
keeps +5 levels and rallies below half health (+1 Atk, SpA, Spe, takes x0.80); Crowded Floor enrages every 3 turns and
deals x1.15; No Setup's boss starts at +1 Atk and SpA and deals x1.20; No Retreat's boss deals x1.30 with +1 Speed;
Fortune's Wheel is moderate (a reward gamble worth x1.55 on average, no battle risk).

Not yet: Seasoned Ranks' and Double Trouble's extra rank credits and Unique need an AscensionLib hook; until then they
are boss levels only.

## Testing

- `./gradlew build` (JUnit: `ThreatPolicyTest`, `BossRushEnrageTest`, `ModifierEffectsTest`, `CustomEffectsTest`).
- `python3 validation/validate_definitions.py`.
- Battle ops against the real simulator: `node validation/showdown/tower_fx_test.js --showdown-dir <rig>/showdown`, or
  from a folder with the `pokemon-showdown` npm package, `node validation/showdown/balance_upstream_test.js`.
