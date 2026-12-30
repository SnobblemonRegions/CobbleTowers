# P61 Floor rules and wider boss pools

Status: built 2026-12-30, not yet seen in game. Owner request: "we need more content inside the towers".

## Why

Rootvale, Tideforge and Duskvale had four bosses for the four ordinary floors of each half, and a run never meets a boss twice, so every
climb met the same eight. Neutral had 23. The ordinary floors also had no mechanic of their own.

## Bosses

Six more in each regional pool, ten in all. Each is a species the Rental Draft already lends (so it has a model in Cobblemon 1.8.2), with
Neutral Haxorus's health and level. The raid files are `data/cobbleraids/raids/<tower>_<species>.json`.

## Floor rules

A boss pool may list `twists`; each ordinary floor using the pool gets one.

- **Drawn** from the run seed: the list is shuffled once a cycle and dealt by floor. A restart or a run code gives the same rule.
- **Not** on floor 1 of the first cycle, and not on floors 5 and 10. A rule that sets weather or terrain is left out when a drafted card
  already brings one.
- **Fair:** each opens a weakness, or applies to both sides.
- **Told** in the floor's callout and in chat.
- `ops` are ordinary tower-fx operations. Side self is every player's side (`TowerBattleFx.armBossBattle`).

### Neutral

| Floors | Rule | What it does |
|---|---|---|
| 1-4 | Quick Draw | The boss is twice as fast for 4 turns, then slows down. |
| 1-4 | Open Guard | Everyone takes 20% more damage, the boss included. |
| 1-4 | Slow Start | The boss starts weak and finds its strength on turn 4. |
| 1-4 | Heavy Armor | The boss starts with high Defense and low Sp. Def. |
| 1-4 | Warded Mind | The boss starts with high Sp. Def and low Defense. |
| 6-9 | Silent Arena | Psychic Terrain: priority moves fail against Pokemon on the ground. |
| 6-9 | Last Stand | Below 35% health the boss hits harder but takes 20% more damage. |
| 6-9 | Duelist's Pact | Everyone deals 25% more damage, the boss included. |
| 6-9 | Iron Tempo | The boss starts weak but grows stronger every 4 turns. |
| 6-9 | Fading Guard | The boss takes 30% less damage for 3 turns, then 20% more. |

### Rootvale

| Floors | Rule | What it does |
|---|---|---|
| 1-4 | Grassy Glade | Grassy Terrain: Pokemon on the ground heal each turn, and Grass moves are stronger. |
| 1-4 | Overgrowth | The boss's Grass moves are 20% stronger, but it is slower. |
| 1-4 | Spore Drift | A healthy lead starts poisoned. The boss starts with low Defense. |
| 1-4 | Sunlit Canopy | Harsh sun: Fire moves are stronger and Water moves weaker, for everyone. |
| 1-4 | Thick Bark | The boss takes 25% less damage for 3 turns, then 15% more. |
| 6-9 | Misty Hollow | Misty Terrain: Pokemon on the ground take no new status, and Dragon moves are halved. |
| 6-9 | Deep Roots | The boss heals from the damage it deals, but it is much slower. |
| 6-9 | Bramble Wall | Reflect guards the boss for 5 turns, but its Sp. Def is low. |
| 6-9 | Old Growth | The boss grows stronger every 4 turns, but takes 25% more damage. |
| 6-9 | Withering | The boss starts sturdy. On turn 5 it withers and both defenses drop. |

### Tideforge

| Floors | Rule | What it does |
|---|---|---|
| 1-4 | Rising Tide | Rain: Water moves are stronger, Fire moves weaker, and Thunder never misses. |
| 1-4 | Ebb and Flow | The boss's Water moves are 25% stronger until turn 5, then it takes 15% more damage. |
| 1-4 | Charged Deck | Electric Terrain: Electric moves are stronger, and Pokemon on the ground cannot fall asleep. |
| 1-4 | Slipstream | A tailwind doubles Speed on both sides for 4 turns. |
| 1-4 | Sea Spray | Light Screen guards the boss for 5 turns, but its Defense is low. |
| 6-9 | Undertow | Your lead starts much slower. The boss starts with low Sp. Atk. |
| 6-9 | Frozen Current | Snow: Ice types have more Defense, and Blizzard never misses. |
| 6-9 | Crushing Depths | The boss starts weak, with low Defense. The pressure peaks on turn 4. |
| 6-9 | Storm Break | Rain, and the boss takes 15% more damage. Below 40% health Electric Terrain covers the floor. |
| 6-9 | Forge Heat | Everyone deals 20% more damage, the boss included. |

### Duskvale

| Floors | Rule | What it does |
|---|---|---|
| 1-4 | Moonless Night | The boss's Dark and Ghost moves are 20% stronger, but it takes 10% more damage. |
| 1-4 | Creeping Dread | Your lead starts with low Sp. Atk. The boss starts with low Defense. |
| 1-4 | Grave Dust | A sandstorm wears down every Pokemon that is not Rock, Ground or Steel. |
| 1-4 | Bad Omen | The boss starts with low Defense. On turn 5 the omen comes true and it hits harder. |
| 1-4 | Thin Veil | Everyone takes 20% more damage, the boss included. |
| 6-9 | The Hush | Psychic Terrain: priority moves fail against Pokemon on the ground. |
| 6-9 | Soul Tithe | The boss heals from the damage it deals, but its Sp. Def is low. |
| 6-9 | Witching Hour | On turn 3 the boss becomes much faster, and its Defense drops. |
| 6-9 | Shadow Pact | Everyone deals 25% more damage, the boss included. |
| 6-9 | Waning Moon | The boss deals 20% more damage until turn 5, then 15% less. |

## Tuning

`validation/showdown/floor_twist_sim.js` plays every pool plain and under each rule. The aim is within 10 points of the plain win rate.
Duskvale's Kingambit, which was there before, won 19 of 20 simulated fights and is worth a look.
