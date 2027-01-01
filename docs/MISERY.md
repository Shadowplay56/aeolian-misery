# Aeolian: Misery

The same mod, made to be as hard as Better Than Wolves and as real as Minecraft allows. It lives on its own branch, `misery`, so the normal
mod never changes because of it.

**Decided without the user, who was away and asked for "as difficult as that", "hyperrealistic", "go ham".** Everything here can be changed.

## Rules for the rules

1. It must be possible to win. Every danger has something a careful player can do about it. A start in the middle of an ice desert breaks this, so the game says so and offers another world.
2. Every death has a cause the player could see: a message the first time, an icon, a bar or a sound. It says what happens, not what helps: that is in the guidebook (the user, 2026-12-31: "This isn't supposed to be a very simple mod").
3. Real beats arbitrary. No monster in the dark that eats you: you stumble, because you can't see where you step.
4. Better Than Wolves is a source of ideas only. No code and no assets.

## How it is built

- The branch adds a second set of numbers, `presets.misery`, and uses it by default. `presets.normal` is still there and unchanged.
- New rules live in `dev.aeolian.misery`. Each group has its own switch under `modules`, and its numbers under `presets.<name>.hardship`.
- Its config file is `aeolian-misery-server.toml`, so it never reads settings of the normal mod.
- The mod id is still `aeolian`. **Never install both.** A world can go from normal to Misery. The other way loses the new blocks and items.

## The rules

| Switch | What happens | What helps |
|---|---|---|
| `darkness` | Nights without a moon and caves are black; the brightness slider does nothing. Whoever walks where it is pitch dark stumbles and gets hurt. Torches burn down, faster in the hand, and rain puts them out. | A torch in the hand gives light. Sneak to feel your way. Lanterns last. |
| `wounds` | Deep cuts bleed. Long falls break a leg: slow, and every jump hurts. Zombie bites and neglected wounds get infected, which kills. Health comes back very slowly, and only to those who are fed, watered and well. | Bandage, splint, dressing with herbs. Rest beside a fire, fed and watered. |
| `burden` | Everything weighs something. A heavy load makes slow, then stops running, and drowns you. | Carry less. Go twice. |
| `fatigue` | After a day and a half awake you nod off. A night's sleep costs food and water. Nobody sleeps while bleeding or freezing, or with less food and water than the night takes. | Sleep every night. A bed is better than a straw mat. |
| `imagination` | Whoever is awake for about a day now and then hears a twig, steps that stop when they stop, or their name, and later sees somebody between the trees. Only they do, and nothing is there. The game never says what it is. The first time they look for each of these and see nobody, they wonder about it. | Sleep. |
| `hunger` | The body burns food even at rest, and food gives less. Raw meat makes ill. Without fruit or vegetables you get scurvy, and nothing heals. Hungry, hurt and tired people are weak and slow. | Cook. Store apples and roots for the winter. |
| `heat` | The midday sun of summers and deserts gives heat stroke. What a desert has in warmth beyond a jungle only counts a quarter, or its nights would kill as well. | Shade, water, travelling at night, no warm clothing. |
| `monsters` | Always at least hard. They are faster and stronger, come to noise and blood, break doors, and dig through anything softer than stone. Creepers hiss for a second only. Wolves hunt people in winter. | Stone walls. Silence. Bandages. |
| `farming` | Fields grow at a quarter of the speed, and harvests use up the soil. Bone meal only feeds the soil. Wild animals run away, cows and horses kick, a cow has milk once a day, and young animals take days to grow. | Manure, letting soil rest, sneaking, feeding. |
| `death` | You wake up far away, weak, and with no idea where. Beds don't change that. The debug screen shows no coordinates. | Don't die. Leave marks in the land. |

And with the switches that were there before: a fire in a closed room uses up the air (`caves`), and nearly all numbers are harsher.
Loot chests and villages no longer hand out things that skip steps.

## Steel (2027-01-01, by the user's rule)

"For Misery, make sure it gets destroyed if you do not do it correctly."

- From the moment a glowing piece is out of the primitive furnace: if it goes cold, in the hand, on the ground, on the anvil or in a chest, or is quenched too early or too late, nothing is left of it. In the normal mod raw steel or a few nuggets come back.
- A batch that is lost in the wind furnace takes its 4 iron ingots with it. So does breaking the furnace while the batch is hot, or that would be the way around it.
- Raw steel waits for ever, and a piece that never left the primitive furnace is not lost. Nobody could see that as their mistake.
- Draught 0.8 instead of 0.75, 12 minutes instead of 8, cherry-red for 5 seconds instead of 10. All are defaults in `MiseryDefaults`; `steel.ruinedIsLost` is the only new setting.
- It stays possible: over 100 seeds and a year each, the longest wait until a batch can be started that succeeds is 48 minutes on a hill of 20 blocks and 65 on flat land (`DraughtTest`). On flat land the wind is only strong for about 20 minutes at a time, so whoever lights the furnace late loses the batch.
- A piece that is lost on the ground or on the anvil would just disappear. Smoke rises, and everybody within 8 blocks reads why.

## A start nobody survives

The user began in the middle of the ice, twice: about two minutes to live, and the nearest warm land some 700 blocks away. On their wish the game
now warns and lets them choose: "Create a new world" (the old one is kept) or "Try anyway". The game is paused meanwhile, unless it is open to others.

- It asks once per player, only within the first day of a world. Dying stays as cruel as it was, and may still end in the ice.
- `Start` walks from the player in 32 directions, at 4.5 blocks per second, with the real rules for cold. A direction leads out if it reaches land, not sea or river, where they live for another 5 minutes, enough for a fire. If less than a quarter of the directions lead out, it warns.
- It asks only the biomes, so no land has to load. It knows nothing about trees, grass, mountains or water in the way.
- The numbers are under `presets.misery.hardship.start`. `fireMinutes = 0` switches it off, and so does the switch `death`.
- A new world that would begin in such a place begins in a forest somewhere else, at most `searchBlocks` (6000) away. It also looks 16 and 48 blocks around the start, because players appear around it. Of 400 seeds, 30 began badly, and none did after the search. The warning is still there for worlds without a better place, and it asks whoever joins on the first day.
- In the dev runs, `/aeolian debug start` says how long you would live where you are and how many directions lead out, and asks again if it looks bad.

## Imagination

The user's idea: whoever doesn't sleep starts to hear things, subtly. Rules for it:

- Everything goes to the client of that one player, as packets. Nothing is in the world, so nobody else hears or sees it and it can't be hit.
- **Real warnings never lie.** No creaking roofs, slipping snow or cracking ice here.
- The game doesn't explain it: no icon, no message in the chat. The guidebook only says "Get enough sleep", and the README keeps quiet about it.
- "Huh, I could've sworn I heard something" only comes if they look there and nobody is there. With a cow in that place, it was the cow.
- The figure looks like another player, if there is one, and is gone after a look of a fifth of a second.
- It starts at 0.6 of the time until they can't stay awake and gets more frequent, up to once in 12 minutes. Staying up from there to the very end (about 14 minutes) brings one in roughly two of five cases.
- In the dev runs, `/aeolian debug imagine twig|steps|name|figure` causes one.

## Limits known from the start

- Torches burn down by the world's clock, also while nobody is near. A torch that came with a structure never burns down, until somebody takes it.
- The light of a torch in the hand moves in steps of a block, and is put into the world as an invisible block that removes itself.
- What a dead player had lies where they died. The game only counts its five minutes while somebody is near, so there is time to look for it.
- The bar that shows where other players are stays. Without it, friends would never find each other again after a death.
- Zombies only dig for somebody they have noticed. Who stays quiet in a closed hut is left alone.
- A smoky room is one without any way out for the air. A door, even closed, counts as a way out.
- On Peaceful the body rules rest, as they do in the normal mod.

## Found on the way

- Mobs walked against the post of a support beam for ever, because the game took it for passable. Fixed in `SupportBeamBlock`, since 2026-12-30 on `main` too.
- A zombie that digs out a post now brings down the ceiling, like a player would.
- The user's first night ended in a death nobody could see coming: with 5 food left they slept, woke up with none and starved 8 seconds later. The game only refused to let them sleep at 0. Now it refuses if the night would take all that is left.

## Other terrain and other mods (2026-12-29)

- **Nothing here needs vanilla terrain.** The mod only asks for heights, biomes and the height of the sea.
- **Terrain Diffusion**, tried in a real client with `rmmh/terrain-diffusion-vulkan` 3.0.1, a brand-new port. It downloads 345 MB on the first start. `Start` takes 5 ms there.
  - Scale 2, exaggeration 1: nothing steeper than 0.65 within 1,000 blocks of the start, and avalanches need 0.7.
  - Scale 3, exaggeration 2: peaks of 635, slopes of 1.17. An avalanche of 600 columns ran from height 349 to 172 and came to rest on its own, after 7,700 columns and more. 6.7 ms per tick for the whole server on average, 38.6 at worst, while new land was still being made.
- **Large avalanches** waited their two ticks again after each wave that had taken longer than that. Now they don't.
- **Mods that do the same job:** ours rests, see `OtherMods`. With all game tests, only tests that name a resting part fail, and those that need its weather: fire, ponds and drying racks with a season mod. Serene Seasons also decides about crops and bone meal itself. Snow! Real Magic!: one layer of 8,363 too many in one avalanche, with its own snowfall switched off or not.
- **Dynamic Trees:** `steps_1_to_13...` fails, because the test looks for logs and knows nothing of its branches. In a real client the flint axe brought down a tree and gave 3 logs, and a bare hand couldn't.
- **Distant Horizons** can't run in the game-test server. In a real client it does.

## What was checked

- 29 game tests, one or more for each rule (`MiseryGameTests`, and three in `SteelGameTests`), beside the 223 of the normal rules, which run with the numbers of the normal mod.
- `./gradlew runGameTestServer -Phard` plays the 223 with the numbers and rules of Misery. **52 fail, and may** (14 of them about steel)**:** judged by what each says, they name a number or a rule of the normal mod, or build something that fits only its numbers, like a shaft up to height 0. Compare the list after changing a number. The way from bare hands to iron (`steps_1_to_13...`) must always pass.
- Looked at in a real client: noon, midnight with and without a moon, a cave, torches in the hand, on the ground and in the rain, all bars and icons, eyelids, bandaging, used-up soil, nine deaths and where they led (always on land), the debug screen.
- Two real clients over a network connection on one PC: one sees the torch of the other, and gets their own illness, load and speed.
- Imagination, in a real client: all four kinds, from behind and at the right distance, the thought only after looking there, the figure gone after a look. How it sounds and feels, and two players side by side, only people can tell.
- **Open:** on 2026-12-29 the user was asked for another world on a server (seed -7293032231955470987, at -75 73 -162), although 32 of 32 directions lead out there by the same code and numbers. The log now says why it asks.
- 40 zombies digging into a hut: 4 to 5 ms per tick. They were through after 20 seconds.
- Temperatures in plains, day 1: 8 °C at noon, -5 °C at midnight. A closed hut adds 10, and it hurts below 5. Taiga and snow are no places to start.
- **Not checked: whether it is fun, and whether a real player survives the first days.** The user is finding out. Also not checked: `runServer`, which needs the user's consent to Mojang's EULA in this folder.
