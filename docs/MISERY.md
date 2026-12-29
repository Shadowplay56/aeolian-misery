# Aeolian: Misery

The same mod, made to be as hard as Better Than Wolves and as real as Minecraft allows. It lives on its own branch, `misery`, so the normal
mod never changes because of it.

**Decided without the user, who was away and asked for "as difficult as that", "hyperrealistic", "go ham".** Everything here can be changed.

## Rules for the rules

1. It must be possible to win. Every danger has something a careful player can do about it. A start in the middle of an ice desert breaks this, so the game says so and offers another world.
2. Every death has a cause the player could see: a message the first time, an icon, a bar or a sound.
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
| `hunger` | The body burns food even at rest, and food gives less. Raw meat makes ill. Without fruit or vegetables you get scurvy, and nothing heals. Hungry, hurt and tired people are weak and slow. | Cook. Store apples and roots for the winter. |
| `heat` | The midday sun of summers and deserts gives heat stroke. What a desert has in warmth beyond a jungle only counts a quarter, or its nights would kill as well. | Shade, water, travelling at night, no warm clothing. |
| `monsters` | Always at least hard. They are faster and stronger, come to noise and blood, break doors, and dig through anything softer than stone. Creepers hiss for a second only. Wolves hunt people in winter. | Stone walls. Silence. Bandages. |
| `farming` | Fields grow at a quarter of the speed, and harvests use up the soil. Bone meal only feeds the soil. Wild animals run away, cows and horses kick, a cow has milk once a day, and young animals take days to grow. | Manure, letting soil rest, sneaking, feeding. |
| `death` | You wake up far away, weak, and with no idea where. Beds don't change that. The debug screen shows no coordinates. | Don't die. Leave marks in the land. |

And with the switches that were there before: a fire in a closed room uses up the air (`caves`), and nearly all numbers are harsher.
Loot chests and villages no longer hand out things that skip steps.

## A start nobody survives

The user began in the middle of the ice, twice: about two minutes to live, and the nearest warm land some 700 blocks away. On their wish the game
now warns and lets them choose: "Create a new world" (the old one is kept) or "Try anyway". The game is paused meanwhile, unless it is open to others.

- It asks once per player, only within the first day of a world. Dying stays as cruel as it was, and may still end in the ice.
- `Start` walks from the player in 32 directions, at 4.5 blocks per second, with the real rules for cold. A direction leads out if it reaches land, not sea or river, where they live for another 5 minutes, enough for a fire. If less than a quarter of the directions lead out, it warns.
- It asks only the biomes, so no land has to load. It knows nothing about trees, grass, mountains or water in the way.
- The numbers are under `presets.misery.hardship.start`. `fireMinutes = 0` switches it off, and so does the switch `death`.
- `/aeolian debug start` says how long you would live where you are and how many directions lead out, and asks again if it looks bad.

## Limits known from the start

- Torches burn down by the world's clock, also while nobody is near. A torch that came with a structure never burns down, until somebody takes it.
- The light of a torch in the hand moves in steps of a block, and is put into the world as an invisible block that removes itself.
- What a dead player had lies where they died. The game only counts its five minutes while somebody is near, so there is time to look for it.
- The bar that shows where other players are stays. Without it, friends would never find each other again after a death.
- Zombies only dig for somebody they have noticed. Who stays quiet in a closed hut is left alone.
- A smoky room is one without any way out for the air. A door, even closed, counts as a way out.
- On Peaceful the body rules rest, as they do in the normal mod.

## Found on the way

- Mobs walked against the post of a support beam for ever, because the game took it for passable. Fixed here in `SupportBeamBlock`. **The normal mod on `main` still has this.**
- A zombie that digs out a post now brings down the ceiling, like a player would.
- The user's first night ended in a death nobody could see coming: with 5 food left they slept, woke up with none and starved 8 seconds later. The game only refused to let them sleep at 0. Now it refuses if the night would take all that is left.

## Other terrain and other mods (2026-12-29)

- **Nothing here needs vanilla terrain.** The mod only asks for heights, biomes and the height of the sea. Tried in a real client in a world 1,024 blocks high with smooth mountains: snow and avalanches work, 1.8 to 2.3 ms per tick, longest 19.
- **On high mountains avalanches stop half way.** One that started at height 376 ended at 285, on a slope that goes on to 157, because it had run over 3,000 columns (`largest`). With `largestSlab` 1000 and `largest` 20000 it was still running after 7,000 columns, at the same cost. The defaults are unchanged so far.
- **Terrain Diffusion**, not tried: the original is for Fabric only, `rmmh/terrain-diffusion-vulkan` says it runs on NeoForge 26.1 to 26.4. Its biomes already count the height, so `coolingPer100Blocks` would count it twice. Its biomes come from a neural network, so the look of `Start` at the land 3,000 blocks around may take long.
- **Mods that change the same things**, by reading their 26.1.2 files, not by playing: Serene Seasons and Ecliptic Seasons (seasons, rain, snow), Snow! Real Magic! (snow layers), Tough As Nails, Homeostatic and other thirst or temperature mods. Lithium, Iris, BadOptimizations, More Culling, Distant Horizons and Supplementaries touch some of the same methods, but replace nothing we use.

## What was checked

- 25 game tests, one or more for each rule (`MiseryGameTests`), beside the 176 of the normal rules, which run with the numbers of the normal mod.
- `./gradlew runGameTestServer -Phard` plays the 176 with the numbers and rules of Misery. **38 fail, and may:** judged by what each says, they name a number or a rule of the normal mod, or build something that fits only its numbers, like a shaft up to height 0. Compare the list after changing a number. The way from bare hands to iron (`steps_1_to_13...`) must always pass.
- Looked at in a real client: noon, midnight with and without a moon, a cave, torches in the hand, on the ground and in the rain, all bars and icons, eyelids, bandaging, used-up soil, nine deaths and where they led (always on land), the debug screen.
- Two real clients over a network connection on one PC: one sees the torch of the other, and gets their own illness, load and speed.
- 40 zombies digging into a hut: 4 to 5 ms per tick. They were through after 20 seconds.
- Temperatures in plains, day 1: 8 °C at noon, -5 °C at midnight. A closed hut adds 10, and it hurts below 5. Taiga and snow are no places to start.
- **Not checked: whether it is fun, and whether a real player survives the first days.** No one has played it yet. Also not checked: `runServer`, which needs the user's consent to Mojang's EULA in this folder.
