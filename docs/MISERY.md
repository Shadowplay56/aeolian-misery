# Aeolian: Misery

The same mod, made to be as hard as Better Than Wolves and as real as Minecraft allows. It lives on its own branch, `misery`, so the normal
mod never changes because of it.

**Decided without the user, who was away and asked for "as difficult as that", "hyperrealistic", "go ham".** Everything here can be changed.

## Rules for the rules

1. It must be possible to win. Every danger has something a careful player can do about it.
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
| `fatigue` | After a day and a half awake you nod off. A night's sleep costs food and water. Nobody sleeps while bleeding, freezing or starving. | Sleep every night. A bed is better than a straw mat. |
| `hunger` | The body burns food even at rest, and food gives less. Raw meat makes ill. Without fruit or vegetables you get scurvy, and nothing heals. Hungry, hurt and tired people are weak and slow. | Cook. Store apples and roots for the winter. |
| `heat` | The midday sun of summers and deserts gives heat stroke. | Shade, water, travelling at night, no warm clothing. |
| `monsters` | Always at least hard. They are faster and stronger, come to noise and blood, break doors, and dig through anything softer than stone. Creepers hiss for a second only. Wolves hunt people in winter. | Stone walls. Silence. Bandages. |
| `farming` | Fields grow at a quarter of the speed, and harvests use up the soil. Bone meal only feeds the soil. Wild animals run away, cows and horses kick, a cow has milk once a day, and young animals take days to grow. | Manure, letting soil rest, sneaking, feeding. |
| `death` | You wake up far away, weak, and with no idea where. Beds don't change that. The debug screen shows no coordinates. | Don't die. Leave marks in the land. |

And with the switches that were there before: a fire in a closed room uses up the air (`caves`), and nearly all numbers are harsher.
Loot chests and villages no longer hand out things that skip steps.

## Limits known from the start

- Torches burn down by the world's clock, also while nobody is near. A torch that came with a structure never burns down, until somebody takes it.
- The light of a torch in the hand moves in steps of a block, and is put into the world as an invisible block that removes itself.
- A smoky room is one without any way out for the air. A door, even closed, counts as a way out.
- On Peaceful the body rules rest, as they do in the normal mod.
