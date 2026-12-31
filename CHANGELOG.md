# CobbleTowers changelog

Players last received 1.0.14. Versions 1.0.15 to 1.0.17 were never released on their own, so 1.0.18 brings all of them at once. The player release notes for everything since 1.0.14 are in `docs/releases/1.0.18.md`.

## Unreleased

### New
- Every floor 5 boss and floor 10 champion of the four year-round towers now changes twice during its fight, at 60% and 30% health. Each change makes it stronger in one way and weaker in another, so watch for the opening. Regieleki already did this; Registeel, Mewtwo, Xerneas, Zarude, Lugia, Dusknoir and Eternatus are new.
- 36 new regular bosses: Rootvale, Tideforge and Duskvale each have 20 instead of 8, so a climb no longer meets the same ones every time.
- Floor rules: every ordinary floor of the four year-round towers after your first now changes its fight, such as Rootvale's Thick Bark or Tideforge's Ebb and Flow. There are 10 for each tower, and none comes up twice in a cycle. The rule is shown as the floor begins and stays in chat. Floors 5 and 10 have boss phases instead.
- One room of its own for each year-round tower, a stop on its route map with its own hall, door icon and map icon:
  - Neutral, the Proving Ground: accept a challenge for the rest of the run and be paid Tower Tokens now.
  - Rootvale, the Elder Tree: pay Tower Tokens to heal the party and lift your harshest challenge (not one you locked in).
  - Tideforge, the Sunken Wreck: dive for a relic (40%) or a purse (35%), or be caught by an undertow, a challenge for the rest of the run (25%).
  - Duskvale, the Dark Mirror: give one relic for two others and a challenge.
- When a boss changes, it roars and a BOSS PHASE callout says what is different. Older clients read it in the battle log as before.

## 1.0.29 (2026-12-10)

### Added
- A title when you arrive on floor 1 tells you how aware the bosses are of your party's merit: Newcomer, Learning or Veteran.

### Changed
- Floors 1 to 5 now fit your experience (tower cycles cleared, all towers together). With no clears, floor 1 starts 14 levels under your party and the boss has 35% health; with 1 to 4 clears, 10 levels under and 50% (as before); with 5 or more, 5 levels under and 70%. Everyone meets the same fight from floor 6.
- A party meets partway between its players' experience, and a Threat run never starts harder than the 1 to 4 clears setting.

## 1.0.28 (2026-12-07)

### Changed
- The completion chest now rewards the share of risk you took: each challenge draft counts how risky your pick was against the riskiest card on offer, so taking the hardest card every time earns the best chest, with or without Threat.
- Severe challenge cards are much harder. Bulwark and Field Hospital give the boss 160% health (Bulwark can be taken once); Champion's Vigil's boss also hits 15% harder; Crowded Floor enrages every 3 turns and hits 15% harder; Double Trouble's boss rallies below half health (+1 Attack, Sp. Atk and Speed, takes 20% less damage); No Setup's boss starts at +1 Attack and Sp. Atk and hits 20% harder; No Retreat's boss hits 30% harder with +1 Speed.
- Boss levels the level cap takes away come back as 5% boss health each (was 3%).
- Fortune's Wheel is a moderate card now (it is a reward gamble, not a harder fight).

## 1.0.27 (2026-12-07)

### Fixed
- Tower rewards held because your inventory was full are handed over on their own the next time you join or leave a tower with room for them. `/tower claim` still works any time.
- A tower cell set aside after a fault returns to service on its own after 5 minutes when no player is inside and no run holds it, so towers no longer run short of cells. Cells an admin set aside stay out until released.

## 1.0.26 (2026-12-06)

### Changed
- While Tinselpeak is open, the Community Tree stands in the middle of the Tower Hub in the fountain's place, on a red and white tree skirt. The fountain comes back when the event ends.
- Players can no longer walk into the Community Tree or through the Gingerbread Arch's pillars. The arch's opening, up a stone step, is still the way in.

## 1.0.25 (2026-12-06)

### New
- The Gingerbread Arch: while Tinselpeak is open, a gingerbread arch stands on the south rim of the Tower Hub fountain. Walk through it to start a Tinselpeak climb, with a host standing by.

### Fixed
- The Gilded Merchant in Tinselpeak and Hollow's Eve halls stands behind his own stall and faces players instead of the wall.
- Tower bosses face the party when they appear, and exhibition opponents face their challenger.
- With SnobblemonServer 2.27.4, the relic card no longer overlaps the tower hints when you take a relic.

## 1.0.24 (2026-12-06)

### Fixed
- The Community Tree in the Tower Hub is green and lit with the rest of the hub instead of almost black.

## 1.0.23 (2026-12-05)

### New
- Santa Snorlax: the Christmas Day champion on Tinselpeak (24 to 26 Dec) wears a Santa hat, a white beard, a belt with a gold buckle and white cuffs.
- The Community Tree in the Tower Hub, while Tinselpeak is open: a fir round the fountain's spire. Each player's first Tinselpeak champion clear of the day hangs an ornament on it. Its lower lights come on at 250 ornaments, all its lights at 750 and its star at 1500, each announced to the whole server. On Christmas Day everyone who hung an ornament gets a Gift Box of Tinsel.

### Fixed
- The holiday boss skins no longer flicker where their scarves, collars, harnesses, crowns, lights and Santa gear meet the body.

### Changed
- Built against CobbleRaids 0.8.212.

## 1.0.22 (2026-12-05)

### New
- Tinselpeak, the Christmas event tower (18 Dec to 4 Jan): a gingerbread lodge on a snow island, the Toy Workshop and Starlit Summit boss floors, Frost Halls on floors 6 to 9, Christmas side rooms, the Present Pile and Gift Vault, a Hearth Lodge prep room, a "Tinsel today" tracker row and a "Climbed Tinselpeak 2026" Records Hall line. Its bosses wear holiday skins: Santa Delibird, a lit-up Abomasnow with a star, Ninetales with a ribbon, Cetitan in a scarf, Stantler with sleigh bells, Frosmoth with a bow and baubles, Froslass in a holly crown. Needs AscensionLib 1.1.4 and SnobblemonServer 2.27.3.
- Developer player stats (Snobble Stats) are back in the release build, with battles recorded correctly, read with `/cobbletowers devstats`. Players never see them.

## 1.0.21 (2026-12-04)

### Changed
- A tower's top floor (10, 20 and on up) has no stairs: the door vote takes the team straight up to the next Ascension. The tracker now says so, and a "No stairs here: vote a door" callout explains it once after the TOWER CONQUERED title.
- Built against CobbleRaids 0.8.211, which keeps raid and tower bosses their species near a Cobblemon Cards Binder.

## 1.0.20 (2026-12-04)

### New
- Tower cues: what you need to know now shows near the middle of the screen instead of in chat. A short callout for news (the floor you are on, the door opening, a Black Market), a tracker at the top in intermissions with the clock and what to do next, and an arrow on the screen's edge toward the Gilded Merchant while his Black Market waits. Needs Snobblemon Client 2.27.0; older clients get the callouts in chat as before.
- The Gilded Merchant has a gold "!" over his stall while his Black Market has a relic to sell.
- Leaving a Black Market nobody has visited: a LAST CHANCE warning, and the landing waits 6 seconds so the team can turn back.
- `/tower cues full|essentials|off`: experienced players can turn the hints down. Essentials keeps the tracker, the Black Market and its LAST CHANCE warning; Off hides every cue. Saved per player.

### Fixed
- Daily and weekly trials: a lane stair that crosses into another tower's hall now lands the party in that hall, not in the air or under its floor.

## 1.0.19 (2026-12-03)

### Changed
- Relics: 13 relics that did the same thing as another are gone (a run holding one stops counting it), and there are 20 new ones, such as Lullaby Box, Executioner's Mark, Clockwork Heart, Ember of Rebirth and Overclock Gear. 47 relics in all.
- Ember Brand, Tide Charm, Storm Coil and Verdant Seed now each start the battle with their own sun, rain or terrain, plus +10% to their type.
- Relic cards describe every effect in words.

## 1.0.18 (2026-12-02)

### New
- The Gate Altars are rebuilt by hand, with one look per tower.
- The Records Hall's trophies, trophy cases and medals are redone in the same hand-painted style. Each record has its own shape: a little keep for the deepest floor, a gem in claws for flawless clears, an hourglass for the fastest clear, a banner with the tower's emblem for solo clears, crossed swords behind a shield for modifiers held, and a loving cup for high score. Each tier adds to it: stone, bronze with a banded plinth, silver with gems, gold with laurels and a crown, and Ascended with a glowing halo.
- The Season Keep stands in its own bay on the Records Hall floor, so you can see the hoard when its lid lifts.

### Changed
- The last run's report is now `/tower lastrun` (add `share` to post it in chat, once a minute). `/tower report` is only the bug report.
- An Echo Duel or mimic fight that ends in a tie counts as a loss, and no longer heals your real party.
- Your rental draft packs are fixed for each tower and day, so leaving and coming back doesn't deal new ones.
- The forced modifiers for a given run code are different from 1.0.17's.
- `/tower rare` and `/tower route` work for every player.
- Tower Keys and the Route Map can't be put in a shulker box. A key is never dropped on the ground: if your inventory is full or you log out, it is kept and given back.

### Fixed
- Dying in a tower no longer loses your items and XP.
- Fixed an item duplication issue with rental Pokémon.
- Fixed an issue that let spectators travel where they shouldn't.
- The Hub is now fully protected, from outside its walls too.
- Cashing out at the floor-5 boss pays its risk bonus and counts toward the day's completions.
- Fixed several smaller exploits involving votes, club rewards, rental drafts and run codes.
- Rewards are no longer lost with a full inventory or in creative mode, and a reward that can't be placed is kept for you instead of disappearing.
- Club tags work for player names with an underscore.
- The Season Keep's Next button stops at the last page.
- A leftover Halloween booth is taken down after a restart.
- Many smaller fixes to parties, lobbies, the Black Market vote and the server's memory use.

## 1.0.17 (2026-11-30)

### New
- The Black Market: some route maps in the regional towers now have a Black Market stop. Take its door and the Gilded Merchant sells relics: four on the shelf, one of them 40% off. The party buys one relic together; everyone agrees and each pays their share, or nobody is charged. Needs Snobblemon Client 2.26.0.
- The Season Keep replaces the Records Hall's Season Chest: a little castle with a turret in each tower's colour, its crystal lit once you have cleared a full cycle of that tower. Walk up and a crane hoists the plank lid off a hoard of coins, with your next reward floating above it. Right-click it for the season track as before.
- Beat floor 10 of a tower with Ascension and the hall says so: TOWER CONQUERED, a banner over the route doors, and a cash-out stand you can right-click to vote to cash out or take your vote back. Picking a door still climbs on.

### Changed
- The Gate Altar shows FIRST FLOOR and your best Ascension on plates at its front. Looking at a plate, a rune or a mode tile lifts it just for you, so party members don't see each other's hovers.
- Mode names sit on plates under the tiles, and the rules board shows one short line per mode, with a preview of the mode you are looking at.
- The cash-out stand reads from across the hall, and the TOWER CONQUERED title waits until you close the Tower Completion screen.

## 1.0.16 (2026-11-29)

### New
- The Tower Hub: a floating island with a gate, portal and host for every tower. Form a party of up to four at a gate, ready up at the Gate Altar, pick a mode on the gate's board and walk in together. You can also go in alone.
- The Trials Pavilion holds the Daily and Weekly trial shrines, each with its own portal. The Records Hall shows the best climbs, trophy cases and the Season Chest.
- The Tutorial Tower: a short coached climb with a lent team that teaches how a tower run works.
- Every tower has been rebuilt: Neutral's two-act hall with its prep room and market stand, Duskvale's shattered cathedral, Rootvale's hollow tree and Tideforge's glass-domed sea temple. Floors 5 and 10 are boss halls of their own.
- The Gilded Merchant sells from his counter for Tower Tokens.
- A card shows every relic your party gains along the climb.
- The route map hangs on the prep room wall and over the route doors on every floor. It shows where your party stands and which stops you can reach next, and stays fogged past what you have scouted.

### Changed
- Route doors are Split Seal doors in each tower's own trim.
- The hub and the towers are protected: blocks cannot be broken, placed or changed, containers stay shut, and workstations do not open.
- Lane climbs no longer count as falls, and arrivals face into the hall.

### Fixed
- Logging out or dying during a run no longer leaves a ghost player behind or strands you.
- Battle messages and reward names no longer show raw ids.
- Magma floors no longer hurt you in a tower.
- Lanterns, coral, sand, rails and fences no longer break when a tower is built.

## 1.0.15 (2026-11-27)

### Changed
- Tower screens open through Snobblemon Client. You no longer need the WebGUI mod; update to Snobblemon Client 2.25.0.
- Raid Points earned in towers count toward a daily cap of 150, resetting at 00:00 UTC (set by CobbleRaids 0.8.209).
- A boss now pays 2 to 5 Raid Points instead of 5 to 10. A clean ten-floor run pays about 42, down from about 51.
- Cashing out after at least half the tower counts as a completion toward the day's limit, as reaching the top does.
- Instead of freezing the server while your arena is built, the lobby says "Your arena is being prepared..." for a moment.

### Fixed
- A run interrupted by a server restart closes as soon as you are back online, and banks the floors you cleared.
- Pedestals and the merchant answer any click, and you are put back if you fall on arrival.
- Fixed an exploit that could give a free run.
