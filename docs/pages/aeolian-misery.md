Misery is the hard version of Aeolian: the same living world of wandering dunes, deep winters and collapsing caves, but this one wants you dead.

It is meant to be as hard as Better Than Wolves, and still fair. Every danger has something a careful player can do about it, and you should always be able to see what killed you.

**You only need this one mod.** Never install it together with the normal Aeolian.

## What makes it hard

- **Darkness:** Caves and moonless nights are black, whatever your brightness slider says. Torches burn down, and rain puts them out.
- **Wounds:** Cuts bleed until you bandage them. Falls break legs. Neglected wounds get infected, and that kills.
- **Burden:** Everything weighs something. Too much makes you slow, then stops you from running, then drowns you.
- **Hunger:** Food gives less and your body burns more. Raw meat makes you ill, and without fruit and vegetables you get scurvy.
- **Heat and cold:** Winters are colder, and summers and deserts give heat stroke.
- **Monsters:** They are stronger and come to noise and blood. Zombies dig through everything softer than stone. Creepers hardly hiss.
- **Farming:** Crops grow at a quarter of the speed and use up the soil.
- **Fire:** In a closed room it uses up the air. Leave a door or a hole in the roof.
- **Sleep:** A night costs food and water. Not sleeping is worse: stay awake too long and you may hear and see things that aren't there. You can switch this off in the settings.
- **Steel:** It forgives nothing. A piece that goes cold, cracks or gets into the water too late is gone, and a batch that goes cold in the furnace takes its iron with it.
- **Death:** You wake up weak and far from where the world begins, and nobody tells you where. Beds don't change that.

The first time something happens to you, the chat says what it is. What helps is in the guidebook, or for you to find out.

## The world

As in the normal Aeolian: dunes that travel and bury villages, four seasons, snow that piles up and comes down as avalanches, thin ice, mud, wildfires, caves that need support beams, food that spoils, and an early game with flint, rope, clay and copper instead of punched trees.

## Your first day

You get an illustrated guidebook when you first join. In short:

1. Find a place with trees, not snow.
2. Break leaves for sticks and pick up flint. Right-click a stone with flint for blades, and make a knife.
3. Cut grass for plant fibre. Three make a rope, four make a bandage. Blade, stick and rope make an axe.
4. Make a fire and boil water before it gets dark.
5. Build a closed hut with a door, and stay in it at night.

## Before you install

- **Start a new world.** The mod protects what players build by remembering every block they place. It can't know what was built before, so in an old world, wind, snow and cave-ins may damage your builds.
- A world can go from the normal Aeolian to Misery, but not back.
- **The server and every player need the mod,** in the same version.
- You need NeoForge 26.1.2.130 or later. No other mods are required. JEI is optional and gets pages for everything that is done by hand.
- This is a beta. The balance is still being worked on, and multiplayer hasn't been tested much yet.

## Settings

Every number of the balance is in `config/aeolian-misery-server.toml`, with an explanation. You can switch off each part of the mod there on its own. On Peaceful, the rules about the body and the monsters rest.

## Other mods

- **Serene Seasons, Ecliptic Seasons:** Aeolian's own seasons and snow rest, and with them avalanches, ice, wildfires and drying ponds.
- **Tough As Nails, Homeostatic:** Aeolian's own thirst, cold and heavy armour rest.
- **Snow! Real Magic!:** Set `forceVanillaIceSnowLogic: true` in its config.
- **Dynamic Trees** fells its own trees. You still need an axe.
- **Tried without trouble:** Sodium, Iris, Lithium, Distant Horizons, ModernFix, FerriteCore, Jade, AppleSkin, Supplementaries, Carry On, Waystones, Terralith, Tectonic, Biomes O' Plenty and others.

## Updates

The main menu and the list of mods show when there is a new version. For that, NeoForge asks GitHub for the newest version number when the game starts. `versionCheck = false` in `config/fml.toml` switches it off.

## How it was made

The code, the textures and most of the texts were generated with AI (Claude by Anthropic). The ideas, the decisions and the playtesting are mine. No code or assets of other mods are used. Better Than Wolves was the inspiration for how unforgiving it is.

## Links

[Source code](https://github.com/Shadowplay56/aeolian-misery) under the LGPL-3.0 with two additional rules about credit. Modpacks are welcome, no need to ask. Please report bugs under [Issues](https://github.com/Shadowplay56/aeolian-misery/issues).
