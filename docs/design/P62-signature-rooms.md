# P62 A room of its own for each tower

Status: built 2026-12-30, not yet seen in game. Owner: "we need more content inside the towers", then yes to one unique room per tower.

| Tower | Room | Accept | Refuse | Offered when |
|---|---|---|---|---|
| Neutral | Proving Ground | A challenge for the rest of the run, and 125 + 20 x floor Tokens each | Nothing | There is a challenge to take |
| Rootvale | Elder Tree | Each pays 75 + 20 x floor Tokens; heals the party and lifts the harshest challenge | Nothing | A challenge not locked in is held, and everyone can pay |
| Tideforge | Sunken Wreck | 40% a relic, 35% 125 + 25 x floor Tokens each, 25% a challenge | Nothing | There is a challenge to take |
| Duskvale | Dark Mirror | One held relic (by the seed) becomes two others, plus a challenge | Nothing | A relic is held, two others exist, there is room, and a challenge to take |

- **Where:** only a stop on its own tower's route map (`SignatureRooms`), row 2 up, weight 18. About 80% of maps have one. Never the random room
  of an intermission, never in the per-step draw, never in a rotating trial.
- **When it cannot be offered** it is a plain battle, as every room is. The Dark Mirror will be one often before the floor 5 relic.
- **Maps change:** the new stops shift the draw, so the four towers' maps differ from before for the same seed. A run in progress keeps its
  lanes; the rooms ahead of it can change once, on the update.
- **Lifting a challenge** also drops what it added to the run's rewards. The completion chest's score keeps the choice as it was drafted.
- **Map screen font:** stop names now have 32 characters a row (`NAME_STEP`), since 17 stops did not fit in 16.

Art: `tools/vendor/route_icons.json` (icons), `tools/tower_gen/rooms.py` (halls). All numbers are untuned.
