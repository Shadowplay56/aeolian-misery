# Progress

**This is the branch `misery`, the hard version.** What it changes, why, and what was checked: `docs/MISERY.md`. The user is playing it on a server. Everything below is the normal mod.

- [x] **1. Foundation:** project, config, scheduler, climate and wind service, debug commands, CI build, game-test setup.
  - Also done early, because blocks placed before it exists can never be recognised: placed-block tracking.
  - [x] User playtest (2026-12-27)
- [x] **2. Dunes:** solver with unit tests, in-world sand, villages, `/aeolian simulate`, `markbuilt`. Pictures at 0, 25, 100 and 200 sweeps: `docs/milestone2/`.
  - Measured in a real desert with a village (one player, simulation distance 16, 1 sweep per day): Aeolian 0.11 ms per tick on average, longest 5.2 ms, 9,390 blocks changed per minute. At 20 sweeps per day: 0.61 ms, longest 5.4 ms, 121,370 blocks. Sand count exactly the same before and after, also after reopening the world.
  - [x] User playtest and go for the whole idea (2026-12-27), 0.5 sweeps per day
  - [x] Changes the user asked for: sand takes the colour of its biome, `simulate` moves the wind on, dead bushes and cacti regrow
  - Plants per chunk in the same desert, new land and after 25, 100 and 200 sweeps: desert bushes 1.29, 0.85, 0.95, 0.90; desert cacti 0.20, 0.24, 0.26, 0.31; badlands bushes 11.7, 8.0, 8.1, 7.8
  - The pictures and timings above are from before these changes
  - [x] Dedicated server with two clients in two separate deserts (user, 2026-12-27), 513 and 528 dune chunks, simulation distance 10
    - While one player simulated 50 sweeps, 0.6% and 1.1% of the other desert's columns changed, which is the normal wind. Dunes survived the restart. No disconnects
    - 20 sweeps per day, both deserts loaded: 1.27 to 1.38 ms per tick on average, longest 6.7 ms, about 160,000 blocks changed per minute. Not measured at 0.5
    - Found in the save files and fixed: after a crash, plants could stay away for as long as had been simulated
- [x] **3. Early game:** steps 1 to 10, felling, thirst.
  - Every item of steps 1 to 10 is reachable in forest, desert, snowy plains and savanna, and no step needs a later one (progression test on the real biome features, drops and recipes)
  - Ways around a step that the test found are in section 11 of the design, rows 19 to 21
  - Felling is tested with trees the game grows: oak, fancy oak, birch, spruce, acacia, cherry, jungle, mangrove, dark oak, giant spruce, giant jungle. Every log of the tree is dropped, none twice, also when it is saved and loaded while it falls
  - Measured in two real deserts on new land: the nearest dead tree is 37 and 29 blocks away on average and 65 at most (411 spots)
  - Loose items per chunk on new land: 1.1 to 1.3 rocks and as many sticks in desert, badlands and plains, 0.7 and 0.6 in forest
  - A giant jungle tree: longest Aeolian tick 6.6 ms
  - [x] User playtest (2026-12-27): axe after 2 minutes, fire after 5. Log house and rain rule fine
    - Stuck at the copper pickaxe and at charcoal, because the game didn't say how. Hints added, see section 11 of the design, rows 24 to 26
    - Copper pickaxe and primitive furnace reached (user, 2026-12-27)
    - Not reported yet: desert start, two players
- [x] **4. Seasons and leaves:** autumn colours from the mountain tops down, bare branches, drifting leaf piles, plants stop in the cold, greenhouses.
  - Tested in the game: leaves of all five trees fall and come back in the same places, placed and evergreen leaves stay, bare trees can be felled, drifting loses no layer, players' piles stay, a full block of leaves breaks a fall, cold stops crops, saplings and bone meal, a greenhouse lets them grow
  - Looked at in the client: a year on a forested mountain, forest and house with leaves in the lee, all new blocks
  - Measured with render distance 16 in a forest (about 1,100 chunks): an ordinary autumn day costs 0.18 ms per tick, longest 5.3 ms. After `/aeolian season set` everything is up to date within 3 to 8 seconds
  - Drying racks, smoking and the snow cellar moved to milestone 5, see section 11 of the design, row 27
  - [x] User playtest (2026-12-27): everything on the list works
- [x] **5. Snow:** stacking, drifts, roofs, ice, blizzards, body temperature and warm clothing. Also food that spoils, with drying racks, smoking and a snow cellar.
  - Unit tests: snow never slides uphill, a steep slope can hold 10 layers
  - Tested in the game: snow buries plants and gives them back, drifting loses no layer, flat roofs break unless they are supported, steep roofs shed, torches keep snow away, villagers shovel, ice grows from the shore, thin ice breaks under runners and riders, rain turns to snow, cold and blizzards hurt, clothing and shelter help, food spoils, stacks and keeps longer in a snow cellar, racks dry and smoke
  - Looked at in the client: winter landscape and thaw, drifts, a blizzard, a flat roof that broke and a steep one that didn't, river and sea ice, thin ice with cracks, frost, drying racks, all new items and their hints. Also started without JEI
  - Measured in a forest with render distance 16 (1,369 chunks): an ordinary winter day costs 0.75 ms per tick, longest 3.7 ms. A blizzard costs 1.4 to 1.6 ms, longest 8.2 ms, with about 200,000 blocks changed per minute. After `/aeolian season set` everything is up to date within 10 to 50 seconds. In the first seconds after the start of the game, such a jump had single ticks of 27 to 41 ms
  - Not measured: a dedicated server with 4 players
  - [x] User playtest (2026-12-27): roofs, torches, ice, food hints, drying and the snow cellar work
    - The cold never hurt. The user was out for 2 minutes, and at -15 °C it takes over 5. But the fix in section 11 of the design, row 38, was needed too
    - The pace stays as it is, 5 minutes at -15 °C (user, 2026-12-28)
    - In a copy of the user's world, frozen after 2.5 minutes in a blizzard at midnight and 6 minutes without one, and then losing hearts at once
- [x] **6. Avalanches, thaw, puddles.** Snow that comes loose, sun and shade, meltwater, rain, ditches, drowned crops, muddy paths.
  - Unit tests: avalanches never go uphill, lose no layer and leave no towers; water runs into hollows, through ditches and past humps to the river, and doesn't pile up between chunks
  - Tested in the game: an avalanche keeps every layer in the world at any tick, sweeps away and buries whoever stands in it or on it; snowballs, runners and explosions set it off, walking doesn't; shaded snow melts last; rain fills hollows and dries up; a ditch drains the ground beside it; crops drown and paths turn to mud and back; puddles are not in the way when building; saving
  - Looked at in the client: avalanches on a real mountain from outside and as a sprinting player, a thaw over a day, a shower over two fields with and without a ditch
  - Measured with render distance 16: rain costs 0.65 to 0.75 ms per tick, longest mostly 3 to 8 ms, once 13. A thaw costs 0.55 to 0.65 ms, longest mostly 3 to 13 ms, once 25. The minute with an avalanche costs 1.2 ms, longest 7.1 ms. In the first seconds after joining or a jump of the season there are single ticks of 20 to 230 ms
  - In the client, 15,000 ticks of rain drowned 49 of 81 wheat in a sunken field without a ditch, and 0 of 72 in the same field with one
  - Not measured: a dedicated server with 4 players
  - [x] User playtest (2026-12-28): avalanches, thaw and puddles look good. Food is very hard to find in a snowy start, and that is fine
    - Fixed: avalanches took along whoever was in a cave below, and running or explosions in a cave set them off
    - Fixed: snow appeared on land that was already in view. In the client at render distance 32, all 3,498 visible chunks were shown before they were done; now none of 1,436 is, also in a brand-new world and while walking. A new world needs about 15 seconds until 8 chunks around are there, longest Aeolian tick 16 ms
    - Fixed: the hint about rock came although the player had a copper pickaxe
- [x] **7. Iron, animals, wool, armour weight.** Crumbs, hammering, bellows, carcasses, hooks, hides, the way to a bed, straw mat, waterskin.
  - Every item of steps 1 to 13 is reachable in forest, desert, snowy plains and savanna, and no step needs a later one. No furnace makes iron without bellows
  - Tested in the game: crumbs, glowing and cooling, hammering, bellows; carrying, dragging, hanging and cutting a carcass, clean and stained floors, washing, spoiling, wolves; hide to leather, waterskin, wool to yarn, both beds; what sinks and what floats
  - Looked at in the client: carcasses of five animals on the ground, on hooks, on the back and on a rope, `gore` on and off, the clump in three stages, bellows, hide rug, sleeping on the mat, all item pictures, hints and JEI pages, the page behind the Config button
  - Measured in the client: 5.4 blocks in 2 seconds with a cow on the back, 7.2 with one on a rope, 9.1 without. In full iron a player sinks 3 blocks in 2 seconds while swimming up and walks out of a lake 6 blocks deep in 8 seconds with air left. Without the chestplate they float
  - 100 carcasses and 12 wolves made no measurable difference to the server tick (3.9 and 3.8 ms)
  - Not checked: how other players see a carrier or a sleeper on a mat, a dedicated server with 4 players
  - [x] User playtest (2026-12-28): carcass, hook, knife and cleaver, wool to bed, hide to leather and waterskin work. Iron armour sinks, without the chestplate you swim. Running in a cave below a snowy slope is safe now
    - Not reported yet: anything with two players
- [x] **8. Caves.** Collapses, support beams, bad air, bird cage, tallow candles. `/aeolian debug stability` and `air`
  - Tested in the game: walls, pillars, posts and beams hold what they should; a ceiling falls when its pillar, post or beam is gone, also through explosions and fire-setting; a support put up in time saves it; mining walls and floors is safe; the limits of 25 and 200 blocks; built ceilings, creative mode and the module switch; falling rock hurts. Air at the end of a tunnel, behind a wall and below a shaft; every stage of bad air and recovery; candles, birds in cages and on the shoulder
  - Looked at in the client: the green and red marks, building a frame by hand, a small and a large collapse, both birds awake and passed out, the dimmer view, a parrot falling off the shoulder, item pictures and JEI pages, a collapse in a natural cave
  - Measured in five areas of a real world: 5.5% of the cave floor below height 0 has bad air (5,863 spots), and about 5% of the natural ceilings are loose (6,744)
  - Following the air takes 0.07 ms per player and second, longest 0.17. A look at one broken block takes 0.2 ms, longest 12 while the game was still starting. The longest server tick during a collapse of 200 blocks was 9 to 13 ms, and 7 to 11 without one. The marks for the beam cost 0.6 ms twice a second in the client
  - Found by the tests and fixed: every broken block was a check of its own, so breaking thousands at once held up falling trees for minutes
  - Fixed in older tests, which failed by chance: they looked for drops in chunks that weren't awake yet
  - Not checked: several players, a dedicated server
  - [x] User playtest (2026-12-28): collapses, bad air, support beams, cages and candles work. Reported: the parrot falls off the shoulder but lives on. It only passed out if it was on the shoulder at second 12
    - Fixed: every animal and villager has its own time in bad air, passes out and gets up again (design row 64). Tested in the game, also with a lead. Looked at in the client: seven kinds, a calf and a parrot that comes late; the game would have laid them on their back, half in the floor. One look at the air of a closed room takes 0.03 ms per animal and second. A server tick took 3.9 ms with 9 animals and 7.0 with 200 cows that were out
    - Confirmed by the user: animals pass out and wake up again in fresh air. Asked whether bad air should kill them, no answer, so it doesn't
    - Not reported yet: anything with two players
- [x] **9. Summer.** Yellow grass, drying ponds, wildfire, lightning without rain, burnt ground, mud, wet wood. `/aeolian debug temperature` shows the dryness
  - Unit tests: dry days add up, rain and winter take them away, places without rain follow the calendar
  - Tested in the game: ponds sink layer by layer and come back in the same place with their lily pads; large lakes, fields, roofed and poured water stay; fire runs with the wind, stops at water and paths, leaves wet grass alone, keeps its limit, respects the game rule and leaves ground that turns green and helps crops; dirt walls warn and slump without losing a block, a roof protects them, showers add up and dry off; wet logs are no fuel, dry in the pack and faster at a fire, planks stay wet, logs from under a tree are dry
  - Looked at in the client: a meadow and its ponds in spring and summer, a fire on a real meadow and in a forest, lightning, burnt ground after half a season, two dirt huts in the rain, one of them below a roof, the tooltip
  - In a real world: two ponds with 70 blocks of water had 22 left on summer day 24 and exactly the old 70 a year later. A fire burned 417 blocks in 80 seconds, 1,491 burnt blocks were 461 half a season later and 0 after a whole one
  - Measured with render distance 16: Aeolian took 0.3 ms per tick during a fire, longest 1.5, and 0.75 ms in the rain, longest 7.8. A jump of the season had single steps of 7 to 16 ms. While the grass changes colour the client needs 1.1 ms per frame, as before
  - Fixed on the way: grass below trees burned while it rained
  - Not checked: several players, a dedicated server
  - [x] User playtest (2026-12-29): everything on the list works
    - Not reported yet: anything with two players
- [x] **10. Balance, polish, performance, README and credits.** No default changed: the numbers are those the user played with
  - Measured on a dedicated server on this PC with four simulated players in four places, simulation and view distance 10, 60 ticks per second. Milliseconds of Aeolian per tick, average and longest:

    | Situation | Average | Longest |
    |---|---|---|
    | Joining a new world in winter | 1.25 | 6.5 |
    | Walking into new land in a blizzard | 1.94 | 12.4 (11 of it garbage collection) |
    | Joining a known world in winter | 1.34 | 13.6 |
    | Winter day / blizzard | 1.04 / 2.04 | 4.0 / 3.4 |
    | Jump to spring 3 | 2.91 | 5.9 |
    | Joining in summer | 2.36 | 10.4 |
    | Summer day / rain | 1.26 / 1.36 | 5.2 / 6.2 |
    | Walking into new land in summer | 1.62 | 12.2 (11 of it garbage collection) |
    | Jump from winter to autumn 18 in a storm / the days after | 3.00 / 0.77 | 5.0 / 3.1 |

    The first four rows are from before the last fix (blown sand).
  - Over 15 ms: only two steps of 16.3 and 16.5 ms in the first second after a server start
  - Fixed: one tick of 458 ms when joining in winter (the server waited for the first chunks of villages), more than half of all the time spent on asking every mob about every changed block, averages of 3.4 to 3.7 ms, villagers at a door making the server wait for land (design rows 71 to 73)
  - The game's own saving takes longer with Aeolian, because it changes more chunks: 139 to 189 ms instead of 100 to 133 for 2,500 chunks, after 400 ticks each. That is not part of the numbers above
  - Stopped and started again in the middle of an avalanche, of a dune move and of a thaw with 500 chunks still to do: 1,250 chunks came back exactly as they were, and the thaw went on. Of 26,598 plants 21 were gone after it. The 12 looked at were buried by blown sand or had stood on a village street
  - Two real clients on a dedicated server: both see a carcass on a back and on a rope, a sleeper on a straw mat, animals that passed out, a wildfire and a blizzard. A carcass stays behind when its carrier leaves. After dunes, snow and ice had changed the land, both had exactly the blocks of the server
  - Not checked: a server over a real network, more than two real players
  - [ ] User playtest
- [ ] **11. Steel.** Graphite, crucible, wind furnace, forging, quenching, steel tools, diamond ore that needs them. Plan: `docs/superpowers/plans/2026-12-30-milestone-11-steel.md`
  - Graphite counted in 324 chunks of normal new land in four places: in 53% of them, 571 blocks in groups of 2 to 5, all between height 0 and 40, every group beside coal. 94% of the chunks have coal at that height
  - Steps 14 to 21 are reachable in forest, desert, snowy plains and savanna, and nothing leads around steel (progression test). The one way it found, diamond blocks in woodland mansions, is in section 11 of the design, row 82
  - Tested in the game: draught by wind, direction, height, chimney and free land; a batch that finishes, goes cold, is taken out early, saved and loaded; steel on the anvil with two players; quenching at each colour in every kind of water; tools, enchanting and repair; diamond ore against every tool, explosions and creative; diamond tools with their enchantments; everything also with the module off
  - Played by a script in a real client, in a new world with its own wind, in survival: from iron and bricks to a wind furnace, 8 minutes for 4 raw steel, one piece cracked on purpose, 3 ingots, steel pickaxe, 3 diamonds, diamond pickaxe with the name of the steel one. All advancements on the way came, also the hidden one
  - Looked at in the client: graphite beside coal in a cave wall, the three fires, smoke and drawn-in air, steel in its colours in the hand and on the anvil, all icons, JEI pages. Graphite looked like coal at first and got silvery flakes
  - Reviewed by a fresh pair of eyes, and fixed after it: a held button opened the anvil's screen after the last hit, held flint and steel set fire to the grass beside the furnace, sneaking threw away a hot batch, some messages were missing, misleading or too long for the screen
  - Ten burning wind furnaces take 0.001 ms per tick (measured directly, because `/aeolian perf` only counts the scheduler)
  - The guidebook has a chapter on steel since 0.3.0, brought forward from milestone 13: without JEI nothing explained steel
  - Not checked: a dedicated server, two real players, how the wait for wind feels
  - [ ] User playtest
