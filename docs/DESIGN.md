# Aeolian: design

The agreed rules of the mod. When a rule changes, change it here in place and add a line to section 11.
Rules marked **(changed)** differ from the first version of the spec.

Aeolian (mod id `aeolian`, package `dev.aeolian`, all easy to rename) combines three things: wind that really moves sand, snow and leaves; seasons that physically change the world; and a slow, tactile early game in the spirit of Better Than Wolves.

Design rule for every decision: **few simple rules, visible consequences.** The player should be able to see why something happened and what would have prevented it.

## 1. How to work

See `CLAUDE.md`.

## 2. Platform

- **Minecraft 26.1.2, NeoForge, Java 25, Gradle 9.1+, ModDevGradle.** Exact versions are in `gradle.properties` and `build.gradle`.
- Your memory of modding APIs is probably from older versions. Minecraft 26.1 ships unobfuscated, so **check names and signatures in the actual game and NeoForge sources before using them.** Known changes: `GuiGraphics` is now `GuiGraphicsExtractor`, `ItemStackTemplate` is used in recipes and data, `ChunkPos.containing(pos)` replaces the constructor.
- Must work on a dedicated server with several players. All simulation is server-side; the client only gets visuals.
- Prefer NeoForge events, data components, data attachments, tags, data maps and datagen. Use mixins only when there is no hook, and list each one with its reason in `docs/MIXINS.md`.
- No required dependencies on other mods. Reuse vanilla content where it exists, e.g. copper tools, leaf litter, mud, campfires, snow layers.

**Code and assets.** Write everything from scratch. Do not copy from Serene Seasons or Tough As Nails (all rights reserved), or from GPL/LGPL mods such as Panda's Falling Trees and FallingTree. Better Than Wolves CE is CC BY 4.0 but may contain Mojang-derived code, so use it only for design ideas and credit it. Generate simple 16x16 placeholder textures with a script and list them in `docs/ASSETS.md` so I can replace them.

## 3. Architecture

One jar with independent modules: `wind`, `seasons`, `snow`, `fire`, `water`, `earlygame`, `animals`, `caves`, `body` (thirst, temperature). Each has an on/off switch in the server config and must fail safely when another is off. Shared core:

- **Climate service.** One function, `temperature(pos, time)`, from biome + season + altitude + time of day, in degrees Celsius; water freezes at 0, which is where vanilla biomes switch from rain to snow. Snow, ice, leaf colour, crops and the player all read this. Nothing keeps its own idea of "is it winter".
- **Wind service.** One prevailing direction and strength per dimension. The direction may wobble by about ±20° and drift slowly over a season. It must not jump randomly, or dunes never migrate.
- **Drift solver.** One heightfield algorithm (section 4) for sand, snow and leaves with different parameters. It is **pure Java without Minecraft imports**, so it can be unit-tested headlessly at high speed.
- **Work scheduler.** All world changes go through one queue with a time budget per tick (default 3 ms total, configurable). When over budget, work is delayed, never dropped. **(changed)** Chunks are visited one after the other, the nearest to a player first. Land that is new or was left alone for more than a day is only sent to players once its visit is done, so nobody sees a winter's snow appear at once. A visit reads into the neighbouring chunks, so it waits until they are loaded. **(changed)** A tick that took too long is paid back by the next ones, so the average keeps to the budget. Only work in the background pays back, never what a player is waiting for. The first chunk of a village or another building, which knows how far the building reaches, is read in the background before a visit begins.
- **Placed-block tracking (changed).** A per-chunk record of every player-placed block, one bit per block, stored only for 16x16x16 sections that contain any. Generated structure pieces (villages etc.) also count as built, not natural. **(changed)** Sand the wind blew onto them does not: each chunk counts the blown sand per column on such protected ground, and only that much may be blown or dug away again. The mark follows a block that falls or is pushed by a piston. Saplings are not marked, so a planted tree is a natural tree. Blocks placed before the mod was installed, by commands or by dispensers are unknown, so the README recommends new worlds.
- **Balance numbers (new).** Every balance number (drop chances, drain rates, damage, collapse odds, warning times, yields) lives in the one server config, in a named preset (`preset = "normal"`, values under `[presets.normal]`). Never hardcode one. Only `normal` is built; a harsher preset may come later. Loot tables read their chances from the config. Recipe costs (3 fibres = 1 rope) stay in the recipe files, because recipes can't read a config.
- **Time.** Work follows the day counter. Aeolian keeps its own calendar that follows the game clock but never runs back when the time is set back. If players sleep, queue the skipped work over the next minutes. Store each chunk's last-simulated time. Seasonal state (snow depth, ice, leaves) is computed directly on load; dunes simply freeze while unloaded.
- **Scope.** Overworld only by default. The Nether and End keep only thirst.

Debug commands, needed from milestone 1: `/aeolian wind set|get`, `season set`, `simulate <sweeps>` (fast-forward the area around you), `debug heightmap|temperature|stability|air`, `debug built [pos]` (without a position: the block you look at), `markbuilt <from> <to>` (marks everything in a box as built, for test houses made with /fill), `perf`. Since 0.2.2 everything under `debug` is only in the dev runs (`src/gametest/.../DebugCommands`), because CurseForge refuses release files with debug commands. At startup the log lists every setting that differs from its current default.

## 4. Drift solver: sand

This is the Werner (1995) dune cellular automaton. Work on columns; `H` = surface height in blocks, `h` = movable sand on top of a solid base.

```
one poll:
  pick a random column; skip if h == 0 or it is in shadow
  take 1 sand; if a neighbour is now more than 1 block higher, its sand slides in (repeat)
  loop:
    move 5 columns downwind; if the path rises by more than 2 blocks, stop at the foot
    if in shadow            -> drop here, always
    else if sand below      -> drop with probability 0.6
    else (bare ground)      -> drop with probability 0.4
  add 1 sand; while a neighbour is more than 1 block lower, slide down the steepest side

in shadow = some column k steps upwind (k = 1..48) is at least max(1, 0.268 * k) blocks higher   // 15 degrees
one sweep = as many polls as there are columns (256 per chunk)
```

I prototyped this on a 256x256 wrap-around grid with a constant wind along one axis. Use the results as test targets with generous tolerance. For our tests a **bump** is a connected area (4 neighbours) at least 1 block above the average surface; counted that way the numbers differ, but the trend is the same. **Whole sand blocks**, average depth 3:

| Sweeps | Separate bumps | Tallest point | Bare ground |
|---|---|---|---|
| 2 | 334 | 7 | 0% |
| 10 | 161 | 6 | 0% |
| 25 | 63 | 8 | 9% |
| 50 | 32 | 11 | 23% |
| 100 | 13 | 12 | 40% |
| 200 | 7 | 14 | 49% |

- Dunes crept about 2 blocks per sweep when young and 0.5 to 1 when mature.
- In a second run, 16 test houses (9x9, 5 high) were placed in the dune field. All 16 were buried and later uncovered within 300 sweeps, at average sand depths of 1.5 and 3.
- Default speed: **0.5 sweeps per Minecraft day (changed)**, configurable. That is only 128 polls per chunk per day, so the costs to watch are block updates, lighting and chunk re-meshing.
- Start with whole blocks. Sand layers look smoother but needed several times more sweeps to form dunes, so treat them as optional later polish.
- The original idea was "almost 500 bumps on day 100, 20 on day 500". The merging is real, but the counts depend on area and speed. Test the trend, not those exact numbers.
- Diagonal wind: a prototype at 20 and 45 degrees gave the same trend and no visible grid pattern. Still, get one axis right first, then add other directions and check for grid artefacts.

**Rules in the real world**
- Move sand directly between columns. Never spawn falling-block entities for it, and suppress the falling check.
- Total sand is conserved.
- **The sand loops (changed).** Each row of a dune field along the wind is a loop: sand that would leave at the downwind end (into an unloaded chunk or onto ground that is not part of the dune field) re-enters at the upwind end of the same row and keeps hopping under the normal drop rules. Only the sand wraps, never terrain height or wind shadow. A loop stays inside one contiguous loaded area, so two players far apart have separate loops. Without this, the upwind side runs empty and a huge ridge builds up at the other end.
- **Only desert and badlands sand moves by default (changed)**, chosen by a biome tag, so beaches don't blow away.
- Only natural sand moves. Player-placed sand stays. **(changed)** Moved sand takes the colour of the biome it lands in: red in badlands, yellow in desert. On ground just outside the dunes it takes the colour of the nearest dunes. Sand that never moved keeps its colour, and the total number of sand blocks stays the same.
- Never replace a non-replaceable block, a block entity or a fluid source. Never place sand into a player, villager or animal; skip that move.
- **(changed)** Sand never lands by a hop on grass, plants or water, so the desert does not spread over the map. The foot of a dune may slide onto them; that sand keeps moving with the dune. Keep the sandstone base; bare patches between dunes are intended.
- **Water is a flat edge at water level, not a pit (new).** A water column never receives or loses sand; sand that reaches it goes round the loop. Sand touching water stays, so shores don't wash away.
- **Small gaps don't end a row (new).** Sand is blown across up to 5 columns of grass, water or other blocked ground. Only a wider gap ends the dune field. So a cactus, a bush or a well doesn't cut it in two.
- **Plants (new).** A plant catches passing sand and holds the sand below it against the wind. It is lost when it is buried, or when the ground beside it is gone and its own sand slides away; otherwise every bush would end up on a pillar.
- **Regrowth (new).** Dead bushes and cacti come back on natural sand in deserts and badlands that has not moved for 8 days, until the 3x3 chunks around have about as many as new land. An empty chunk needs about 12 days. The desert start depends on them for sticks and fibre. All numbers are preset values under `desertPlants`.
- **Caves (new).** Sand with nothing solid right below it stays, so the wind never opens a cave.
- Sand never breaks roofs, otherwise nothing could be uncovered later. It piles against walls and doors but does not fill closed rooms.
- Villagers trapped by sand slowly dig out their own door **(new)**: one block every 5 seconds (preset value `villages.digSeconds`) from wooden doors within 6 blocks, thrown on a lower spot about 6 blocks away. Players can use fences and walls as sand traps.

## 5. Seasons, snow, leaves, water, fire

**Calendar.** Four seasons of 24 days (configurable). New worlds start in early spring so nobody spawns into winter.

**Autumn from the top down.** Leaf colour depends on local temperature, not the date, so mountain tops turn first and the line moves downhill. Leaves then fall: natural leaf blocks become a "bare branches" block that remembers its original type and regrows in spring. Player-placed leaves and unknown modded leaves are left alone. Fallen leaves drift with the solver and pile up behind walls. A pile at least one block deep cancels fall damage.

**How leaves and growth work in detail (new, milestone 4).** All numbers are defaults from the config.

- **One curve per place.** Leaves follow the average temperature of a day, so without day and night. In autumn they change colour from 15 to 9 °C and fall from 9 to 3 °C, in spring they come out from 1 to 6 °C. Trees in cold places are used to the cold: there everything happens at lower temperatures, so every tree has a green summer. Where winters are too mild, as in savannas and deserts, leaves stay on.
- **When:** plains turn from about autumn day 14 and are bare from winter day 2, forests start 4 days earlier, a forest 100 blocks higher up starts at the end of summer. A new world starts while the trees come out; forests are full after about 5 days.
- **Which leaf is gone** depends only on its position and that curve. So a chunk nobody visited for a year needs no history, and the same leaf comes back in the same place.
- **Trees:** oak, birch, dark oak, pale oak, cherry. Conifers and tropical trees stay green, azaleas too. Pale oak and cherry leaves have no colour of their own in the game, so they fall without turning.
- **Bare branches** still count as leaves: they decay, burn, and fall with the tree.
- **Colour** is drawn by the client from the calendar. No block changes for it, and it blends between biomes.
- **Fallen leaves** come in layers like snow, 8 to a block, but you walk through them. Every second leaf block leaves a layer behind. The wind gets 3 chances per day to move each column. Leaves only lie on solid ground without plants. Only what is higher than one block shelters them, so they gather behind walls and not behind every step in the ground. They fly over obstacles up to 4 blocks high. Half of them rot within 20 days above freezing. Piles a player placed stay. They are tinder, and they burn.
- **Growth** stops below 5 °C, by the current temperature, so also in cold nights. That goes for bone meal too. A greenhouse needs glass as the first thing overhead (tinted glass is too dark) and something warm within 5 blocks: a torch, fire, lit furnace, lava or magma.

**Winter**
- Crops and saplings stop unless they are warm (greenhouse: glass roof plus a heat source). So food must be storable: add drying racks, smoking, and a snow-packed cellar. **(moved to milestone 5, see row 27)**
- Snow stacks in vanilla layers and continues as snow blocks. Wind scours the windward side of houses and builds drifts on the lee side.
- **Roofs.** 8 layers break a flat roof block that is more than 3 blocks from a wall or support beam. Creaking and dust warn from layer 6. Stairs and slabs used as a slope shed snow at 3 layers onto the ground below the eaves, including in front of the door.
- Generated villages count as maintained while villagers live there: they clear snow at 5 layers. Without this rule every village would be wrecked in the first winter.
- **Blizzards** double hunger drain and make cold damage twice as fast. Warm clothing (wool, leather, fur) helps. Torches and other heat sources keep nearby snow away, so a line of torches marks a safe path.
- **Ice** grows from the shore inward, thickness 1 to 4. Sprinting, jumping or riding on thickness 1 cracks it, with sound and visible cracks first. Thickness 3+ carries everything and works as a boat highway.

**How snow, ice, cold and food work in detail (new, milestone 5).** All numbers are defaults from the config.

- **Rain or snow** follows the temperature of the place, season and hour. In plains it freezes from about winter day 4 to 21, in forests from day 2 to 23. In deserts, savannas and badlands nothing falls.
- **Snow on the ground.** A whole day of snowfall brings 12 layers. Snow packs down to about a third within 12 days, so it never grows without end. 2 layers melt per day and degree above freezing. Plants below come back when it melts, and grass stays green.
- **A chunk nobody visited** gets the snow that this winter would have left there, as if it had snowed a tenth of the time.
- **Drifts.** The wind moves snow like sand, 3 chances per day for each column, and compares depth instead of height. The lowest 3 layers are packed and stay. A column holds at most 32 layers, 4 blocks. Snow that a player placed on something built stays.
- **Light** of 10 or more keeps the ground free, so a torch clears about 4 blocks around it.
- **Roofs.** A flat roof block more than 3 blocks from a wall or post creaks from 6 layers and breaks at 8, 4 seconds after a loud warning. It takes along all weak blocks around it that creak too. Stairs and slabs let snow slide off to the ground below the eaves. No roof breaks while nobody is near: it waits at 7 layers.
- **Ice** has a thickness from 1 to 4. The more frost adds up over the days, the thicker it gets, and each block from the shore needs more. In plains, the shore carries everything from winter day 10 and the middle of a lake from day 13; both are open again by the first days of spring. More than 12 blocks from the shore only seas that are cold all year freeze, so wide rivers keep a channel. Thickness 1 breaks under runners and jumpers, 2 under riders and boats. Cracks run ahead first, half a second before it gives way.
- **Blizzard:** snowfall while the wind is at 0.75 or more. You see about 26 blocks far and hear it howl. It counts only outside.
- **Cold.** Below -5 °C you cool down, in 5 minutes at -15 °C and twice as fast at -25 °C. It shows as the game's own frost. When frozen, you lose half a heart every 4 seconds and don't heal on your own. Each piece of leather keeps out 4 degrees, 3 more if lined with wool (craft it together with wool). Shelter gives up to 15 degrees, being wet takes 10. A fire within 4 blocks warms you up in 20 seconds. Nobody freezes on peaceful.
- **Food** shows the days it has left. Raw meat and fish keep for 3 days, cooked food, bread, pie, berries and melons for 8, roots and apples for 24. Everything else keeps, also soup and dried and smoked food. What spoils becomes spoiled food, which is good for the composter.
- **Cool storage.** Food in containers ages at a fifth of the speed when the day's average there is below 5 °C, or when at least 3 sides of the container touch snow or ice and it stands under a roof. That is the snow cellar.
- **Drying rack:** 4 pieces, 1.5 dry days at 5 °C or more. Over a lit campfire it takes half a day in any weather and gives smoked food, but only while somebody is near.

**Snow on slopes (changed).** In the drift solver, snow slides because of its own depth, not because the ground is steep: compare snow depths, not surface heights. It only ever slides to a neighbour whose surface is lower, never uphill. That lets a steep slope hold the 10 layers an avalanche needs.

**Avalanches.** "Two layers higher than the neighbour slides" would prevent snow from ever building up on a mountain, so use two states:
- *Settled:* snow on a slope holds and can grow deep.
- *Triggered:* when settled snow is at least 10 layers deep, a snowball that adds a layer, an explosion, or a player sprinting on it may release it. From there the two-layer rule runs as a cascade downhill, picks up more snow, pushes and buries entities, and stops on flat ground. Give an audible crack and about 2 seconds of warning. Cap the number of columns per event.
- Throwing a snowball at a surface adds one snow layer.

**Thaw.** Minecraft's sun travels straight overhead from east to west, so there is no naturally shaded north side. Define sun exposure by sampling the heightmap towards the morning, noon and evening sun. Exposed snow melts first, shaded snow last. Each melted layer becomes meltwater, stored as a finite **puddle** amount per column that flows downhill, soaks away and evaporates. It never creates water source blocks. Deep puddles drown crops and turn paths muddy. Ditches and rivers drain them.

**How avalanches, thaw and puddles work in detail (new, milestone 6).** All numbers are defaults from the config.

- **What can come loose:** at least 10 layers on natural ground that falls by about 0.7 blocks per block over the next 4 blocks. Built ground never releases, so nobody loses a house to a snowball on its own roof, but an avalanche from above runs over it.
- **What sets it off:** a snowball adds a layer and has a chance of 50%, sprinting has 25% per second, an explosion within 5 blocks always does. Walking is safe. All of this counts at the surface only: running or blasting in a cave deeper down does nothing.
- **How it runs.** It cracks, and after 2 seconds up to 600 connected columns slide at half a block per tick. They leave the 3 packed layers behind, pick up what they run over, never go uphill or turn back, and lose speed on flat ground, 16 blocks at most. Then the heap spreads until no step is higher than 2 layers. After 12,000 columns it stops wherever it is. One at a time within 64 blocks.
- **Who stands in it** or on it is carried along and buried. In a cave below, nothing happens. The fall hurts as any fall does. Snow blocks on your head suffocate you, but they dig fast.
- **Nothing is lost.** Every layer is in the world at any moment. If the game stops in the middle, the snow stays where it is.
- **Sun.** Noon counts half, morning and evening a quarter each. Only what stands to the east or west gives shade, and what is overhead. Snow in full shade melts at a quarter of the speed. An alley from north to south gets half the sun and keeps ten layers about 0.8 days longer than open ground.
- **Puddles.** A whole day of rain brings 10 eighths of a block, each melted layer 2. Soil takes in 7 per day, and when it doesn't rain, 0.2 per degree dry up. Water runs downhill, over chunk borders too, and collects in hollows. It shows from 2 eighths on and holds one block at most.
- **Flat ground is not quite flat.** Invisible bumps of less than one block decide where puddles stand. Otherwise flat land would be wet everywhere or nowhere.
- **Ditches.** Water finds the lowest way to a river, lake or sea, up to 128 blocks far. A ditch one block deep drains the ground beside it, but not a hollow a few blocks away.
- **Deep water,** from 4 eighths: paths turn to mud until they are dry again. Crops drown, 10% per game hour (50 seconds), with splashes and a hint first.
- **You walk and build through puddles** as if they weren't there. After more than a day without anybody near they are gone.

**Summer.** Natural ponds below about 60 surface blocks dry up layer by layer and refill with rain. In biomes without rain (desert, savanna, badlands) they refill in autumn **(changed)**. Remove a whole layer at once, or vanilla water refills itself. Grass yellows with dryness. Lightning can ignite dry grass; fire spreads mainly downwind and stops at water, bare ground, sand and wet areas. Cap the burning area, respect the fire game rule, make it configurable. Burnt ground gives saplings and crops triple growth speed for one season.

**Rain**
- Rain leaves puddles.
- **(changed)** Player-placed dirt turns to mud and slumps after a full day of rain in total. Exposure adds up across showers and dries off slowly in dry weather, so showers far apart don't add up. (A single vanilla shower lasts half a day to a day, and sleeping ends it.) A roof overhang protects it. Natural terrain is never affected.
- Wood exposed to rain gets wet and does not burn. It dries under a roof in half a day, faster near a fire. Logs cut under a tree canopy are dry, so a rainy start is not a dead end.

**How summer works in detail (new, milestone 9).** All numbers are defaults from the config.

- **Dryness** goes from 0 to 1. Every rainless day of midsummer adds one dry day, spring and autumn days less, up to 10. A day of rain takes away 3. In cool places it stays lower: only where the summer reaches 25 °C does it get to 1. A player who sleeps through the nights also sleeps through much of the rain and sees drier summers. Where it never rains, only the calendar counts: driest from the middle of summer, wet again by the end of autumn. `/aeolian debug temperature` shows it.
- **Grass** turns yellow with it. That is only a colour in the client, no block changes.
- **Ponds** of at most 60 blocks lose up to 4 layers, each as a whole, and get them back in the same places. Lily pads sink to the bed and float up again. Ponds that touch a field, lie under a roof or are at least half poured by players keep their water.
- **Wildfire** is the game's own fire on dry grass, from a dryness of 0.5 on. It runs with the wind, burns up plants and turns the grass to scorched ground. Only grass blocks carry it, so water, sand, paths, fields and burnt ground stop it. It can jump over a gap of one block where plants grow, 3 blocks are safe. What stands in the grass, trees and wooden houses too, burns by the game's own rules.
- **Limits.** A fire ends after 1,500 blocks or 10 minutes. It respects the game rule for fire and the module switch. In rain it stops spreading at once and soon goes out.
- **Lightning without rain** starts such fires, 24 to 80 blocks from a player, about once in 12 days at full dryness.
- **Burnt ground** turns green again between a quarter of a season and a whole one. Until the season is over, crops and saplings on it grow three times as fast. You can hoe it and make paths on it like dirt.
- **Mud.** Dirt, grass and similar blocks that players placed soften when rain hits their top or a side. From half a day of rain on they look like mud and a hint appears, after a whole day they slump to the lowest ground beside them. A dry day takes back an eighth of a day of rain. A roof that sticks out by one block keeps a wall dry, and dirt that fills a hole in the ground stays.
- **Wet wood.** Logs and planks that stood in the rain are wet for half a day after it, and so is what lies on the ground in the rain for 30 seconds. They don't burn, neither as blocks nor as fuel, and planks from wet logs are wet too. In a pack or a chest they dry in half a day, 8 times as fast in the pack of somebody beside a fire. All wet wood in a pack dries together, or it wouldn't stack.

## 6. Early game: a progression that cannot deadlock

The original chain had loops (a knife needs a stick, an axe needs rope, rope needs a knife). This order resolves them. **Nothing may need an item from a later step.** Steps 1 to 3 work in the 2x2 inventory grid.

| Step | Get | How |
|---|---|---|
| 1 | Sticks | By hand from leaves (about 20%), dead bushes, and sticks lying on the ground |
| 1 | Flint | Dig gravel by hand (about 30%), or pick up loose flint. Loose flint, sticks and loose rocks **(changed)** generate in every biome including desert and snow |
| 1 | 2 blades | Right-click flint on stone or a loose rock |
| 2 | Flint knife | Blade + stick |
| 2 | Plant fibre, rope | Knife on grass, ferns, vines or dead bushes; 3 fibres = 1 rope |
| 3 | Flint axe | Second blade + stick + rope |
| 4 | Logs, planks, crafting table | Axe. Deserts have rare dead trees, at least one within about 150 blocks of any desert position **(changed)**. Trees fall over in the direction away from the player and hurt what they hit |
| 5 | Fire | Fire drill (2 sticks + rope) on dry tinder. Primitive campfire = logs + sticks, **no coal needed** |
| 6 | Clay pot, clay bucket, pickaxe mould | Shape clay by hand, fire it next to a campfire. The clay bucket carries water and replaces the iron bucket until later |
| 7 | Rubble, copper ore | Fire-setting: a campfire against rock heats it; pouring water cracks it and drops rubble. Works on copper ore too |
| 8 | Primitive furnace | Rubble + clay |
| 9 | Charcoal | Stack logs, cover with dirt, light it, wait. Uncovered stacks burn away |
| 10 | Copper pickaxe | Melt copper in the furnace, pour it into the mould, head + stick + rope |
| 11 | Iron | Copper pickaxe on iron ore drops crumbs. 9 crumbs = 1 lump. The primitive furnace with charcoal only softens it into a glowing red clump; hammer it on a stone block (rubble hammer, several hits before it cools) = 1 wrought iron ingot |
| 12 | Shears, cleaver | 2 ingots each |
| 13 | Regular furnace, iron tools | Bellows + brick furnace; from here most vanilla recipes take over |
| 14 | Anvil **(new, milestone 11)** | Vanilla recipe, 31 iron ingots |
| 15 | Wind furnace | Brick furnace, bricks and iron, with a chimney, on an open and windy place |
| 16 | Graphite, crucible | A new ore beside the deep coal seams, iron pickaxe; graphite + clay, fired on a campfire |
| 17 | Raw steel | Iron and charcoal in the crucible, 8 minutes of good wind |
| 18 | Steel | Heat it, hammer it on the anvil, quench it at the right moment |
| 19 | Steel tools | From steel ingots, like the iron ones |
| 20 | Diamonds | Steel pickaxe |
| 21 | Diamond tools | Diamonds on a finished steel tool |

- Punching a log costs half a heart and does nothing. Show a hint after the second time.
- The wooden pickaxe still exists as a joke: it breaks on the first stone and the stone is unharmed. Remove the stone pickaxe recipe. **(changed)** Also replace the vanilla furnace recipe (cobblestone from a copper pickaxe would skip steps 11 and 13) and the vanilla copper pickaxe recipe (it skips the mould).
- Tree detection only fells natural trees (logs connected to natural leaves), never log houses. Limit the size and spread giant trees over several ticks.
- Loot chests and villagers may let a lucky player skip steps. Accept that, but make it configurable.
- Ship an advancement tree that teaches this order, plus JEI support. EMI has no build for 26.1.2.

**Thirst.** River and lake water is unsafe: it quenches, but has a 40% chance of a stomach illness. Boil it in a clay pot over a campfire. Any fuel works; charcoal lasts longest and can also be used in a filter. Rainwater is safe, snow has to be melted. Use one compact HUD bar and slow drain (about one full bar per 1.5 days, faster in heat).

**How it works in detail (new, milestone 3).** All numbers are defaults from the config. Recipe costs and how many loose items lie around stay in data files, because those can't read a config.

- **Loose items:** about 1.3 rocks, 1.3 sticks and 0.4 flint per chunk. A click picks them up. The wind buries them like plants.
- **Dead trees:** the land is divided into squares of 7x7 chunks, and each square with desert in it gets one tree. They are bare stripped wood, so they are cut log by log and don't fall.
- **Felling:** a log falls if only the cut log held it up, that is, if no other way down to the ground is shorter. So a neighbouring tree stays, and so does the stump. A trunk two logs thick stands until all four are cut. A tree needs at least 4 natural leaves, and more than 400 logs don't fall. The falling tree carries its blocks with it and is saved with them, so nothing is lost or doubled. The axe wears by one per log. Creative players cut single blocks.
- **Fire:** hold the fire drill for 3 seconds. It uses up one piece of tinder: plant fibre, dead bush, dry grass or leaf litter. Not in the rain. A new campfire burns for 5 minutes, a log adds 2, charcoal 11. The vanilla campfire is unchanged, because it needs charcoal.
- **Fire-setting:** rock that touches a primitive campfire is hot after 60 seconds, and small flames show it. Water on the rock or the fire cracks all of it: 2 rubble per rock, 3 raw copper per ore.
- **Primitive furnace:** no window. Fuel, copper and mould go in with a click, an empty hand shows the state or takes the rest out. Only coal and charcoal burn hot enough. 20 seconds per copper, 3 for a pickaxe head.
- **Charcoal:** lighting one log lights the whole stack, up to 64 logs. Only logs a player placed can be lit. A log is covered when all six sides are solid and don't burn. Covered logs take about 5 minutes, open ones burn away in about 20 seconds.
- **Water:** one drink is 6 of 20 points. Drink with an empty hand from water or a pot, or from a bottle or clay bucket. A stomach illness lasts a minute and drains water 5 times faster. A clay pot boils in 30 seconds over a fire; charcoal cleans it at once. Bottles remember whether their water was clean.
- **Replaced recipes** (stone pickaxe, copper pickaxe, furnace) match nothing while the module is on. The config is loaded after the recipes, so they can't be removed.
- **Mobs never drop anything that skips a step**, such as iron from zombies and golems. Weapons a mob carries still drop. `luckyFinds = false` takes the same things out of loot chests and trades. `villageFinds = false` does it for the blocks of villages and other structures.

**How iron works in detail (new, milestone 7).** All numbers are defaults from the config.

- **Crumbs:** a copper pickaxe gets 3 crumbs from an iron ore, a stone pickaxe from a chest too. An iron pickaxe gets raw iron as in the normal game.
- **Glowing:** the primitive furnace takes one lump at a time, only over charcoal or coal, for 40 seconds. Take it out with an empty hand. It glows for 30 seconds, also in the inventory and on the ground, then it is a cold lump again.
- **Hammering:** right-click the top of any stone or cobblestone to put the clump there, then hit it 6 times with the rubble hammer, half a second each. It gets flatter as you go. If it turns cold on the stone, the lump comes back and the hits are lost.
- **Bellows** stand beside a furnace, blast furnace or any other furnace of the game and pump on their own while iron is in it. Without them the iron stays in the furnace unmelted, and the game says why when you close it.
- **Furnace:** 8 bricks around a wrought iron ingot. Clay turns to bricks on a campfire too, so no furnace is needed for the first one.

**How steel works in detail (new, milestone 11).** Chosen by the user on 2026-12-30; why it is like this, and what still comes (firedamp, lava only in steel buckets), is in `docs/superpowers/specs/2026-12-30-steel-design.md`. All numbers are defaults from the config. The module `steel` rests without `earlygame`; without it, diamond ore and diamond tools follow the normal game.

- **Wind furnace:** one block, with 3 vanilla brick blocks on top as the chimney and air above them. Draught is the strength of the wind plus 0.01 for each block the furnace stands above the average land within 32 blocks, 0.2 at most. Steel needs 0.75. The wind must come from at most 70 degrees beside the opening, and the 12 blocks in front must be free, the last one under open sky. With the wind module off, it only needs the fire.
- **What it shows:** dull red fire is too weak, orange nearly enough, white is right. An empty hand names the one thing that is wrong, says whether the wind is picking up, and what comes next: crucible, fuel, light, the time to go, or the time until the batch is lost.
- **A batch:** 4 iron ingots, 4 charcoal and a crucible. 8 minutes of enough draught make 4 raw steel, one charcoal or coal a minute. Once it has got hot, 60 seconds without draught or fire, all together, spoil it, and only the iron comes back. Only time with the land loaded counts. Sneaking with an empty hand takes out a crucible that isn't hot yet. A hot batch stays in, unless somebody breaks the furnace: that leaves the iron.
- **Graphite** lies between height 0 and 40, always beside coal, only in newly generated land. An iron pickaxe breaks it.
- **Forging:** like the glowing iron, but on an anvil, one piece at a time, with 8 hits. The finished piece goes into the inventory, yellow-hot, and the hammer rests for a second and a half, so that a button still held doesn't open the anvil. It cools for 30 seconds, and its name and colour change.
- **Quenching:** click water, a water cauldron or a full clay pot, or throw it in. In the first 10 seconds it cracks and leaves 3 iron nuggets, from 10 to 20 it becomes a steel ingot, later it is raw steel again.
- **Steel tools** lie between iron and diamond: 750 uses, speed 7, damage bonus 2.5, enchantability 12. They can't mine obsidian.
- **Diamond ore** only breaks with a pickaxe of steel, or one that could mine obsidian. With anything else it stays whole and the game says why. Explosions leave it in place.
- **Diamond tools:** the normal recipe with the finished steel tool in place of the sticks. Enchantments, the name and the like carry over, wear doesn't.

## 7. Animals and wool

- Large animals leave a **carcass**, not steak. Carry it on your back (slower, no sprinting) or drag it with a rope. It spoils after 2 days, longer in the cold. Wolves smell it.
- Hang it on a hook (rope + stick, later iron) under a beam. With a grate below you get clean drops; without one the floor is stained until washed by water or rain. Gore is a client option with a neutral-colour alternative.
- The flint knife yields about 40% of the meat and no hide. The cleaver yields everything. So early players can eat before they have iron.
- Hides from cows, goats, sheep and similar become rugs, warm clothing and a waterskin. Small animals such as chickens and rabbits drop items normally.
- **Bed:** shear → dirty wool → wash in water → comb (sticks + flint) → spin on a hand spindle → yarn → bedding. Before that, a straw mat skips the night but does not set the spawn point.
- Heavy armour makes you sink: a weight value per item by tag. Iron sinks, leather floats, taking off the chestplate is enough to surface.

**How animals, wool and weight work in detail (new, milestone 7).** All numbers are defaults from the config.

- **Who leaves a carcass:** grown cows, mooshrooms, horses, donkeys, mules, llamas, camels, pigs, sheep and goats, by tag. Meat and leather come only from the carcass; wool, saddles and what they carried drop as always.
- **Carrying:** an empty hand takes it on the back (60% speed, no sprinting), sneak and right-click puts it down. A rope drags it at 80% speed, and a second click lets go. It stays behind when its carrier dies, leaves or changes the dimension.
- **Hooks** hang under a block. Click one while carrying. A rope hook breaks with a chance of 25% when its carcass is used up, an iron hook never does.
- **Cutting:** 5 cuts, half a second each, only while it hangs. A cleaver gets 5 meat, 2 hides and 2 bones, a flint knife 2 meat. Pigs have no hide.
- **Floor:** every cut leaves a stain within one block, unless a trapdoor or a copper grate is below. Water or rain washes it off. With `gore` off, stains are brown and the carcass only gets thinner.
- **Time:** spoilt after 2 warm days, only bones after 4. It keeps longer in the cool, like food. The meat is as old as the carcass.
- **Wolves** that aren't tame smell a carcass on the ground from 32 blocks. One wolf eats it in 30 seconds. On a hook or a back it is safe.
- **Hides** dry to leather on a drying rack. Two leather and a rope make a waterskin with 5 drinks. One dirty drink spoils all of it. A clay pot fills it with clean water.
- **Wool** from sheep is dirty. Right-click open water to wash it, one at a time. The comb and the spindle wear out. 3 yarn and 3 plant fibre make bedding, bedding and planks a white bed. The recipes for beds straight from wool are gone while the module is on.
- **Straw mat:** 6 plant fibre. It skips the night like a bed.
- **Weight:** the data map `aeolian:weight`. Every chestplate weighs 5, leggings 3, helmet and boots 1, leather nothing. Above 6 you sink wherever the water is deeper than one block, also from the surface. On the bottom you can walk and jump, so a sloping shore is a way out.

## 8. Caves

- Natural caves are stable until disturbed. Check stability **only** when a block is broken or something explodes, never globally. **(changed)** Only two things can fall: ceiling that lost its support through that break, and, when a ceiling block is broken in a natural span that was already unsupported, a small local area (default cap 25 blocks) with the usual warning. Mining walls or floor of a large cavern is safe unless it removes support.
- A stone-like ceiling needs a wall or a support beam within 4 blocks. An unsupported span may collapse, with probability rising with span and depth. Dust, pebbles and cracking come about 1.5 seconds before the fall. Cap the collapse size (default 200 blocks) and never drop player-placed blocks.
- Support beam: vertical posts plus a horizontal beam, built from logs. Holding one shows the area it secures.
- **Bad air** collects in dead-end tunnels and pockets below Y 0. **(changed)** Calculate it only around players, along the open blocks that the air takes (section 11, row 58). Openings to large caves or the surface and simple ventilation shafts clear it. Effects build up slowly: dimmed view, slowness, then damage.
- Warnings: a parrot on the shoulder or in a cage passes out well before you do. Since parrots are rare, a candle that flickers and goes out works as a cheap early version, and a chicken in a cage also works. The parrot recovers in fresh air.

**How caves work in detail (new, milestone 8).** All numbers are defaults from the config.

- **What can fall:** natural stone, ore, cobble, sandstone, terracotta and similar, by the tag `aeolian:caves_in`, and only where nobody built it. Dirt and gravel never do.
- **What holds:** a wall, a pillar or a support beam within 4 blocks, counted like a square. So rooms up to 8 blocks wide always hold. A wall reaches the floor or goes down at least 3 blocks from the ceiling. Placed blocks count as walls too.
- **Support beams:** 2 logs make 4. A post stands on the floor, a beam lies between two posts, or between a post and a wall, and may be 8 blocks long. It carries rock up to two blocks above it. A single post works as a pillar.
- **Seeing it:** while a beam is in either hand, rock within 8 blocks is marked green where it is held and red where it is loose.
- **When:** if a player, an explosion or fire-setting takes away rock, or a post or beam goes. Creative mode is excepted. Everything broken in one place in one tick is one check. What comes down is not checked again, so a collapse never runs on by itself.
- **Chance:** 25%, plus 10% for each block that the nearest support is out of reach, plus 0.5% per block below the surface.
- **Fall:** 1.5 seconds of dust and cracking. A support put up in that time saves the ceiling. All that lost its support comes down, up to 200 blocks. If that is less than 25, loose ceiling around it comes along until it is 25. Stone falls as cobblestone, and nothing drops as an item. It does 3 damage per block of fall, 12 at most.
- **Bad air:** below height 0. The air is fresh if, on the way through open blocks, a space of 600 blocks or height 0 is no more than 40 blocks away. That is about 30 blocks of tunnel from a large cave. Doors and trapdoors let air through, solid blocks and water don't.
- **Effects:** after 12 seconds a bird passes out, after 36 the view gets dimmer, after 72 you walk at 60% speed, after 2 minutes it does 1 damage every 4 seconds and nobody heals on their own. 20 seconds of fresh air undo all of it. Peaceful has no bad air.
- **Birds:** a cage is 7 sticks and a rope. Right-click a grown chicken or your own parrot with it. In the hand it warns like a parrot on the shoulder. Put down, it is checked every 10 seconds, and the bird gets up again in fresh air. An empty hand opens the cage. A parrot that falls off a shoulder can be picked up with an empty hand, and stays out until it is in fresh air.
- **Loose animals** and villagers pass out too: birds after 12 seconds, the others after 72, each by its own time in bad air. They lie on their side, do nothing and make no sound, and a rider falls off. A lead drags them. In fresh air a bird is up after 2 seconds, the others after 12. Bad air never kills them. The undead don't breathe, and monsters are used to it.
- **Candles** near a player flicker when the air is nearly bad, and go out within seconds when it is. Torches don't react. One piece of raw beef, pork or mutton and one plant fibre make 2 candles, and the fire drill lights them.

## 9. Milestones

See `docs/PROGRESS.md`.

## 10. Tests and definition of done

- **Solver unit tests:** sand conserved exactly; no slope steeper than allowed; bump count falls by at least 80% between sweeps 10 and 100; dunes move downwind; a test house is buried and later uncovered. Fixed seeds. Also: the sand loop on hilly ground and with two separate loaded areas; snow never slides uphill; a steep slope can hold 10 layers.
- **Progression test:** walk the recipe and drop graph from an empty inventory and prove that every item in section 6 is reachable without a loop, separately for forest, desert, snowy plains and savanna. The desert may use rivers for water and clay. It also lists every vanilla recipe or drop that skips a step, and fails on any that is not deliberately allowed. Loot chests and villager trades are exempt.
- **Game tests:** flat roof breaks at 8 layers and a supported one does not; steep roof sheds; torch keeps snow away; avalanche ends; collapse respects its cap; log house is not felled; fire stops at water; dirt under a roof stays dry; each module can be switched off.
- **Performance:** a dedicated server with simulation distance 10 and 4 separate players averages at most 3 ms per tick for Aeolian, with no spike above 15 ms. Report real numbers from `/aeolian perf`.
- **Persistence:** save, stop and reload in the middle of an avalanche, thaw and dune move without lost or duplicated blocks.
- State plainly which checks you ran and which only I can do in-game. Never report something as tested if you only compiled it.

## 11. Changes to the first spec

Agreed on 2026-12-27, before milestone 1.

| # | Change | Why |
|---|---|---|
| 1 | Sand loops inside each loaded area | Prototype, 336x336 loaded, depth 3, 200 sweeps, moves into unloaded chunks cancelled: the upwind 144 blocks were bare and a 34-block ridge stood at the other end. With the loop, sand stayed spread out for 300 sweeps on flat and hilly ground and in two separate areas, and none was lost. |
| 2 | Only desert and badlands sand moves | Beaches are natural sand too. |
| 3 | All placed blocks and structure pieces are tracked | Log houses, roofs and collapses need it; otherwise snow would break natural overhangs. |
| 4 | Snow compares depth, never slides uphill | Comparing surface height keeps every steep slope bare. Not prototyped yet. |
| 5 | Collapses need lost support, plus a small local fall | Every large cavern already fails the 4-block rule, so mining one ore would bring it down. |
| 6 | Dead trees in deserts, loose rocks everywhere | Vanilla deserts have no trees, and blades need stone. |
| 7 | Vanilla furnace and copper pickaxe recipes replaced | Both skip steps. |
| 8 | Rain exposure adds up and dries off | "A full rainy day" almost never happens in one go. |
| 9 | Balance numbers in config presets | Requested on 2026-12-27. |

Found while building milestone 2:

| # | Change | Why |
|---|---|---|
| 10 | Water columns are closed at water level | Requested. The heightmap already counts water as surface: in the playtest world all 146,250 water columns were reported at water level, and the points as low as y 19 are stone in dry ravines. |
| 11 | Blown sand on structures is counted per column | A village's box also contains its natural sand floor. Without the count the wind either digs up the floor or never uncovers the village. |
| 12 | Rows cross gaps of up to 5 columns | A single cactus or well would cut a dune field in two. |
| 13 | Plants topple when the ground beside them is gone | In a real desert, bushes and dry grass were left on pillars 3 to 4 blocks high. |
| 14 | Sand right above a cave stays | Natural sand often lies over caves. Taking it opened the cave, and the dune fell in. |

Decided by the user after the milestone 2 playtest (2026-12-27): go for the whole idea.

| # | Change | Why |
|---|---|---|
| 15 | 0.5 sweeps per day | User's choice after comparing. |
| 16 | Sand takes the colour of the biome it lands in | With every block keeping its colour, red and yellow mixed for good near the border. |
| 17 | `/aeolian simulate` moves the wind's own clock on | One fixed direction for 200 sweeps is not what the game does. The calendar and the season don't move. The clock runs in steps of a quarter day; steps of a whole sweep fell into rhythm with the gusts and got stuck in weak wind. |
| 18 | Dead bushes and cacti regrow | The desert start depends on them. Measured numbers are in `docs/PROGRESS.md`. |

Found while building milestone 3:

| # | Change | Why |
|---|---|---|
| 19 | Villages may be taken apart by hand | The progression test found it: planks, crafting tables, campfires, and furnaces with a copper pickaxe. Accepted by the user for the normal preset. With `villageFinds = false`, blocks that came with a structure drop none of these, and its crafting tables, furnaces and campfires are "worn out". A player's own blocks in a village still work. |
| 20 | Until milestone 7, a village furnace or blast furnace can smelt iron | A copper pickaxe still gets raw iron from ore. **Closed in milestone 7** by row 23. |
| 21 | Mobs drop no iron | Zombies, husks and golems would skip step 11. |
| 22 | Trunks that stand side by side count as one | From the blocks alone, two trees next to each other look the same as one thick trunk. Corner to corner they are told apart. |

Decided by the user after the milestone 3 playtest (2026-12-27): villages are fine as they are but need an option (row 19), no iron from mobs is fine, and a found furnace must not skip the iron steps.

| # | Change | Why |
|---|---|---|
| 23 | **(user OK 2026-12-28)** No furnace of any kind smelts iron unless bellows stand beside it, and bellows need a wrought iron ingot | Crumbs alone don't close the gap, because 9 of them are a lump that a found furnace could smelt. This is one rule for all furnaces, so nobody has to know where a furnace came from. A found furnace is still good for food, glass, stone and charcoal. The first ingots always come from the primitive furnace and the hammer, and step 13 already needs bellows. |
| 24 | The game says how to get through rock | The user got to the clay bucket and the mould, then looked for a pickaxe in a village. Fire-setting was only described in an advancement and in JEI. Now the hint comes when the wooden pickaxe breaks or on the second punch against rock. In the playtest world, 57% of the chunks have copper ore open to the air, nearly all of it in caves, so the hint says that too. |
| 25 | Lighting logs says that they need a cover, and the charcoal step shows right after the first fire | The user lit a stack, left it open and lost it. The advancement stood behind the furnace, and the game only shows two steps ahead. |
| 26 | Untreated water always says so, also when it does no harm | At 40% most drinks have no effect, which looked like a bug. |
- Buried and toppled dry grass doesn't come back. Nothing in the early game needs it.
- A cactus keeps the sand below it, so it can end up on a small pillar.

Found while building milestone 4:

| # | Change | Why |
|---|---|---|
| 27 | Drying racks, smoking and the snow cellar move to milestone 5 | Food never spoils in this game, so storing it would be work without a purpose. It needs spoilage first, and the cellar needs snow. Both fit together with the first real winter. |
| 28 | Trees in cold places are used to the cold | With the same thresholds everywhere, taiga and mountain trees would be bare for most of the year or never get leaves. |
| 29 | What players start runs before everything else in the queue | A cut tree waited behind hundreds of chunks after the season was set, so it stayed standing. |

Found while building milestone 5:

| # | Change | Why |
|---|---|---|
| 30 | Five mixins | The game decides about rain, snow and ice from the biome alone, and there is no hook to change that. Each is listed with its reason in `docs/MIXINS.md`. |
| 31 | The lowest 3 layers of snow are packed | Otherwise the wind blows open ground bare, down to the grass. |
| 32 | A breaking roof takes the creaking blocks around it along | The wind leaves roofs uneven. In the client, a single block fell out of an overloaded roof and the rest stayed. |
| 33 | Roofs don't break while nobody is near | You would come home to a ruin without ever having heard the warning. |
| 34 | Stairs and slabs shed snow at any depth | The game can't put a snow layer on them, so there is nothing to count up to 3. Every slope drops portions of 3 layers instead. |
| 35 | Food carries the day it spoils, on a grid of a sixth of its shelf life | With exact times, no two pieces of meat would stack. When stacks are put together, the date is the average, rounded down. |
| 36 | Food in furnaces and in loot chests nobody opened doesn't age | Nobody could have done anything about it. |
| 37 | Smoking needs somebody near | The campfire burns without fuel, so an unattended smokehouse would be free. |

Found in the milestone 5 playtest (2026-12-27):

| # | Change | Why |
|---|---|---|
| 38 | Nobody heals on their own while frozen or without water | A full stomach heals half a heart every 4 seconds, exactly what the cold takes. A well-fed player stood frozen for 40 seconds and lost nothing. Potions and golden apples still work. |

Found while building milestone 6:

| # | Change | Why |
|---|---|---|
| 39 | Built ground releases no avalanches | Snow on a steep roof is deep and steep enough. One snowball would have emptied it onto the door. |
| 40 | One avalanche at a time within 64 blocks, and a limit of 3,000 columns | Two that run into each other would never settle, and a whole mountain at once would stall the server. |
| 41 | Whoever stands on the snow goes along with it, not only who is hit by it | In the client, the snow slid out from under a sprinting player and left them standing at the top, unharmed. |
| 42 | Water on its way to a known river is gone at once | Handed from chunk to chunk, it went back and forth between two of them after the river was built over, and piled up without end. |
| 43 | The bumps in flat ground stay below one block | With higher ones, a bump could dam a ditch, and nobody would have seen why. |
| 44 | No puddle holds more than one block of water | Deep pits stayed wet for weeks. |
| 45 | Puddles are gone after a day without anybody near | How the water ran in the meantime can't be worked out afterwards. |
| 46 | Nothing dries up while it rains | On a mild day, drying and soaking together took nearly all the rain. A field without a ditch never flooded. |
| 47 | Chunks tell each other not only how far the river is, but also how high the water must stand to get there | Without the height, two chunks each took the other one for a low way out, and flooded fields ran dry over the chunk border. |

Found while building milestone 7:

| # | Change | Why |
|---|---|---|
| 48 | A carcass follows its carrier instead of riding on them | The server doesn't let anything ride on a player. |
| 49 | Grates are trapdoors and copper grates | The game has no other grate, and a trapdoor can be made from the first planks. |
| 50 | A knife gets no bones either, and cuts only what hangs | Otherwise nobody would need the hook. |
| 51 | Wrought iron is an item of its own, and becomes a normal ingot in a furnace with bellows | With normal ingots, one lump would open all iron recipes of the game and skip step 13. |
| 52 | A stone pickaxe gets crumbs too, and iron nuggets need bellows as well | Stone pickaxes still lie in chests, and melted iron tools give nuggets. |
| 53 | Heavy armour sinks from the surface too, not only below it | In the client, a player in full iron crossed deep water by holding the jump key. |
| 54 | Whoever sinks can still jump from the bottom | Without it, a step of one block at the bottom of a lake was a trap. |

Found in the playtest of milestones 6 and 7:

| # | Change | Why |
|---|---|---|
| 55 | Land is held back until its snow and leaves are done | At render distance 32 more than 4,000 chunks shared 3 ms per tick, and all of them were finished last. The snow came up to 50 seconds after the land. The far land now takes longer to appear in a new world, because it comes finished. |
| 56 | Avalanches only concern what is at the surface | They took along whoever was in a cave below, and running in the cave set them off. |
| 57 | The hint about rock only comes without a pickaxe in the inventory | It looked at the hand alone. |

Found while building milestone 8:

| # | Change | Why |
|---|---|---|
| 58 | Bad air follows the open blocks from the player instead of a 4x4x4 grid | A grid leaks through thin walls and closes narrow shafts. Block by block it takes 0.07 ms per player and second, so the grid would save nothing. |
| 59 | A small collapse takes loose ceiling around it along, up to 25 blocks, also when the support was removed | Otherwise a single block fell from the middle of a loose ceiling. |
| 60 | Falling rock never drops as an item, and stone falls as cobblestone | Whole ore and stone from a collapse would be more than mining gives. |
| 61 | A wall must go down 3 blocks or reach the floor | Natural ceilings are bumpy, and every bump would have been a wall. The rest of a pillar that still hangs 3 blocks down counts too. |
| 62 | Tallow candles, and the fire drill lights candles | Candles need honeycomb, honeycomb needs iron shears, and only flint and steel lit them. They were neither cheap nor early. |
| 63 | Creative mode never causes a collapse | As with felling: builders want to be left alone. |

Found in the playtest of milestone 8:

| # | Change | Why |
|---|---|---|
| 64 | All animals and villagers pass out in bad air, not only birds on a shoulder or in a cage | A parrot only passed out at the very moment its owner had been in bad air for 12 seconds. One that came later, or walked beside them, lived on as if nothing was wrong. |
| 65 | Dryness counts dry days instead of the days since the last rain | The game's showers come at random, so ponds would have jumped between full and empty. With the usual weather it reaches about 0.8 by the end of summer for a player who stays awake, and 1 for one who sleeps. |
| 66 | Lightning without rain in dry weather | The game's lightning only comes with rain, which puts out every fire. |
| 67 | Fire spreads over the grass itself | The game's fire needs something that burns, and between two tufts of grass there is nothing. |
| 68 | Wood dries anywhere out of the rain, not only under a roof | Items in a pack have no roof. Known limit: a wet log that is placed and broken again below a roof is dry at once. |
| 69 | Ponds that are at least half poured never dry up | A pond a player made is a build. Water poured before this version isn't marked, so it counts as natural. |
| 70 | Planks from an autocrafter are always dry | It would need one more mixin for a rare case. |
| 71 | Ticks that go over the budget are paid back | A single step can't be interrupted. Without this, the average of a busy server was 3.4 to 3.7 ms instead of 3. |
| 72 | Buildings are looked up in the background before land is brought up to date | The game stops the whole server until the first chunk of a building has been read. With four players joining in winter, one tick took 458 ms. |
| 73 | Snow, ice and blown sand don't make mobs look for a new way | The game asks every mob on the server about every changed block. With 942 of them that was more than half of all the time. A mob notices the change the next time it looks for a way. |
| 74 | A guidebook | Wish of the user: new players know none of this. An item of its own with its own screen: the chapters on the left, a picture or up to three recipes and a text on the right. It needs no other mod. It leaves out what is switched off and takes its numbers from the config. Clients of this game version don't know any recipes, so the server sends those in the book when somebody opens it. The pictures are photos taken in the game, so they have to be taken again when the looks of something change. A text may have 83 pixels of height, which only a client can measure. |
| 75 | Parts rest while another mod does the same job (`OtherMods`) | Two winters or two thirst bars help nobody. The parts are the same as the switches under `modules`, so with a season mod the snow rests too. |
| 76 | Avalanches: up to 600 columns come loose and 12,000 are run over, before 200 and 3,000 | On mountains higher than the game's own they stopped half way. |
| 77 | It gets no colder above 257 blocks over the sea | That is as high as the game's own worlds go. Mods with higher mountains already give them icy biomes. |
| 78 | Lithium leaves campfires alone | It stops ticking those where nothing cooks, and ours would have burned for ever. |
| 79 | Land gets its snow only when the game knows who is there (2026-12-30) | The user woke up below 19 layers of snow. The game finds players and animals in a chunk only once the land two chunks around is loaded too, the visit waited for one. Nobody was lifted, and animals in new winter land suffocated as well |
| 80 | Whoever hits a tree with something in the hand is told about the axe, not about bare hands | Report of the user, with a knife |
| 81 | Both mods are under LGPL-3.0 with two additional terms, see `NOTICE` (2026-12-30) | Decision of the user: modpacks and changed versions are fine, claiming the mod as one's own is not |

Found while building milestone 11:

| # | Change | Why |
|---|---|---|
| 82 | The diamond block hidden in two rooms of a woodland mansion may be taken with an iron pickaxe | The progression test found it: 9 diamonds without steel. It is the same kind of luck as a chest (row 19). With `villageFinds = false` it drops nothing. |
| 83 | `luckyFinds = false` also takes diamonds, obsidian and steel out of chests and trades, but not out of the blocks of a structure | They have a list of their own, `aeolian:skips_steel`. Mines and strongholds have natural diamond ore between their walls, and with one list for both it would have dropped nothing. |
| 84 | A batch only cools once it has been hot | Lighting it in a calm would have used up the 60 seconds before anything had begun. A batch that never got hot comes back whole. |
| 85 | Everything on a steel tool carries over to the diamond one, not only enchantments and the name | As with netherite in a smithing table. |
| 86 | A hot batch can't be taken out by sneaking | The plan allowed it. Somebody who sneaks at the edge of a hill and only wants to ask how it is going would lose up to 8 minutes. |
| 87 | **(user, 2026-12-31)** An advancement names the goal in at most 60 characters. How it is done stands in the guidebook, in JEI and in the hints on the spot | They explained whole steps, up to 206 characters. A game test keeps them short. |
| 88 | **(user, 2026-12-31)** Messages and tooltips in the game say what is happening, not what to do about it | "This isn't supposed to be a very simple mod." The armour hint said that you would float without the chestplate, the tooltip from which weight on you sink. Solutions stand in the guidebook and JEI, which nobody has to open. Rows 24 and 25 stay as clues: fire cracks rock, logs burn away in the open. |
| 89 | **(user, 2026-12-31)** Smoke in the open leans with the wind, and the wind can be heard outside, both by its strength. The wind furnace no longer names the direction | "You can't really see the wind", so nobody knew where the opening belongs. Dust in the air would be there all the time and hard to read in light wind, a weather vane one more block. Below a roof smoke rises straight. Indoors, in caves and under water the sound fades. The weather volume of the game turns it down. |
| 90 | **(user, 2026-12-31)** An avalanche raises a cloud of powder that can be seen from far away, by how much snow is moving | The snow dust was only sent to players within 32 blocks. From the valley, where somebody could still get away, the slope seemed to move silently and thinly. |
