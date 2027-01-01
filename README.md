# Aeolian: Misery

The hard version of Aeolian, a survival overhaul for Minecraft 26.1.2 on NeoForge. Same world, but it wants you dead: black nights, wounds that bleed and fester, loads that slow you down, scurvy, heat stroke, zombies that dig through wooden walls, and no way back to your bed when you die.

It is meant to be as hard as Better Than Wolves, and still fair: every danger has something a careful player can do about it, and you should always be able to see what killed you.

**Never install it together with the normal Aeolian.** It is the same mod with other rules. A world can go from normal to Misery, but not back.

## What makes it hard

- **Darkness.** Nights without a moon and caves are black, whatever your brightness slider says. Walk where it is pitch dark and you stumble. A torch in the hand lights the way, but torches burn down, and rain puts them out. Lanterns last.
- **Wounds.** Cuts bleed until you bandage them. Falls break legs. Bites and neglected wounds get infected, and that kills. Health comes back slowly, and only if you are fed, watered and well.
- **Burden.** Everything weighs something. Too much makes you slow, then stops you from running, then drowns you.
- **Sleep.** Stay up too long and you nod off on your feet. A night costs food and water.
- **Hunger.** Food gives less, your body burns more. Raw meat makes ill. Without fruit and vegetables you get scurvy.
- **Heat.** Summers and deserts give heat stroke. Look for shade and water, or travel at night.
- **Monsters** are stronger and come to noise and blood. Zombies break doors and dig through everything softer than stone. Creepers hardly hiss. Wolves hunt people in winter.
- **Farming.** Crops grow at a quarter of the speed and use up the soil. Bone meal only feeds the soil. Wild animals run away until you feed them.
- **Fire** in a closed room uses up the air. Leave a door or a hole in the roof.
- **Steel** forgives nothing. A piece that goes cold, cracks or gets into the water too late is gone, and a batch that goes cold in the wind furnace takes its iron with it.
- **Death.** You wake up weak, 800 to 2000 blocks from where the world begins, and nobody tells you where. Beds don't change that.
- Nearly every number of the normal mod is harsher as well: colder winters, weaker ceilings, thinner ice, less from every plant, rock and animal.

The first time something happens to you, the chat says what it is. What helps is in the guidebook, or for you to find out. Two bars above your hearts show how tired you are and how heavy your load is. On Peaceful the rules about the body and the monsters rest.

**The first day:** find a place with trees, not snow. Make a fire and boil water before it gets dark. Build a closed hut with a door, and stay in it at night. Collect plant fibre, because four of them make a bandage.

**Start a new world.** Aeolian protects what players build by remembering every block they place. It can't know what was built before it was installed, so in an old world, wind, snow and cave-ins may damage existing builds. Loose stones, sticks and dead desert trees also only appear in land that is generated with Aeolian installed.

## Installing

Download the jar from [CurseForge](https://www.curseforge.com/minecraft/mc-mods/aeolian-misery) or the [releases](../../releases) and put it into the `mods` folder. You need Minecraft 26.1.2 with NeoForge 26.1.2.130 or later. In multiplayer, the server and every player need the mod. JEI is optional and gets pages for everything that is done by hand.

When the game starts, NeoForge compares the version with the newest one on GitHub. If there is a newer one, the Mods button in the main menu and the list of mods show it. `versionCheck = false` in `config/fml.toml` switches that off for all mods.

## The world, as in the normal mod

- **Wind.** Desert dunes form, travel, bury villages and uncover them again. Villagers dig out their doors. Snow and fallen leaves drift too.
- **Seasons**, 24 days each. The temperature follows biome, season, height and time of day. Leaves turn, fall and come back. Crops only grow where it is warm enough, or in a greenhouse: under glass, near something warm.
- **Winter.** Snow piles up by the layer. Lakes freeze from the shore, and thin ice breaks under runners and riders. Flat roofs creak and break unless something holds them up, steep ones shed their snow. Steep slopes can come down as avalanches. Blizzards take your sight and your warmth.
- **Spring and summer.** Meltwater and rain stand in hollows, turn paths to mud and drown crops. In a dry summer ponds sink, grass turns yellow, and fire runs with the wind. Water, paths, sand and burnt ground stop it. Dirt walls slump in the rain, and wet wood doesn't burn.
- **Early game.** No punching trees. Knap flint, make a knife, rope and an axe, fell trees, drill fire, fire clay, crack rock with fire and water, burn charcoal, cast a copper pickaxe and hammer your first iron. The advancements lead through it.
- **Steel.** Iron is not the end: diamonds need steel tools. Steel takes graphite, a crucible, a furnace that only a strong wind heats enough, and a steady hand at the anvil and the water.
- **Animals.** Large animals leave a carcass that you carry or drag home, hang on a hook and cut up. Wool has to be washed, combed and spun before it becomes a bed.
- **Caves.** Wide ceilings come down when they lose their support, so leave pillars or put up support beams. Deep dead ends have bad air. A bird in a cage passes out before you do.
- **Your body.** Thirst, river water you should boil first, cold, and armour too heavy to swim in.
- **Food** spoils, but keeps longer dried, smoked or in a snow cellar.

## First steps

Every player gets a guidebook when they first join. It explains all of this in pictures, recipes and short texts. Right-click with it to read. Turn pages with the mouse wheel or the arrow keys.

1. Break leaves by hand for sticks, and pick up flint and rocks from the ground.
2. Right-click a stone with flint to get two blades. Blade and stick make a knife.
3. Cut grass with the knife for plant fibre, and twist three into a rope.
4. Second blade, stick and rope make an axe. From there, follow the advancements.

Before the first winter you need warm clothing, a fire, and food that keeps.

## Settings

`config/aeolian-misery-server.toml` holds every number of the balance, each with an explanation. `preset = "normal"` brings back the numbers of the normal mod. Each part of the mod can be switched off there on its own, under `modules`. When a new version changes a default, an existing file keeps the old value. At startup the log lists every setting that differs from the current default.

`gore` is each player's own setting, in the game under Mods.

## Other mods

- **Season mods** (Serene Seasons, Ecliptic Seasons): Aeolian's own seasons and snow rest, and with them avalanches, ice, wildfires and drying ponds.
- **Tough As Nails and Homeostatic:** Aeolian's own thirst, cold and heavy armour rest. Mods that only add thirst are not noticed, so you would have two bars. Take one of them out.
- **Dynamic Trees** fells its own trees. You still need an axe. Its leaves change colour, but don't fall.
- **Snow! Real Magic!** changes the same snow. Set `forceVanillaIceSnowLogic: true` in its config, so that it leaves snowfall to Aeolian.
- **Terrain Diffusion** (`terrain-diffusion-vulkan`) works and makes the best mountains for avalanches. In the settings of a new world, choose a vertical exaggeration of 2 or more. At 1 most slopes are too gentle.
- Tried in groups, without trouble: Lithium, Sodium, Iris, ImmediatelyFast, Entity Culling, More Culling, BadOptimizations, Distant Horizons, ModernFix, FerriteCore, Supplementaries, Carry On, Waystones, Lootr, Comforts, Jade, AppleSkin, Terralith, Tectonic, Biomes O' Plenty.

## Commands

`/aeolian guide` gives anybody a new guidebook. The others need operator rights.

| Command | What it does |
|---|---|
| `/aeolian season get`, `season set winter 10` | Shows or sets the season and its day |
| `/aeolian wind get`, `wind set 45 1`, `wind set natural` | Shows the wind, sets its direction in degrees and strength from 0 to 1, or lets it blow by itself again |
| `/aeolian simulate 50` | Lets the wind around you do the work of many days at once |
| `/aeolian perf` | How long Aeolian takes per tick |
| `/aeolian markbuilt <from> <to>` | Protects everything in a box as if players had built it. This helps for builds from before the mod |

## Servers

All changes to the world share 3 ms per tick (`tickBudgetMs`). What doesn't fit is done later, never dropped. Land that players come back to after more than a day is only shown once it has caught up, so distant land may appear a little later than usual.

## Licence

Free software under the [GNU Lesser General Public License, version 3](COPYING.LESSER), with two additional rules in [NOTICE](NOTICE): Shadowplay56 stays named as the author, and nobody may pass the mod off as their own. Modpacks are welcome, no need to ask. Whoever publishes a changed version says that it is changed and shares its source code.

## Credits

Ideas for the slow early game, and for how unforgiving this version is, come from Better Than Wolves. The dunes follow the model of B. T. Werner, "Eolian dunes: computer simulations and attractor interpretation" (Geology, 1995). Aeolian uses no code or assets of other mods.
