# Aeolian: Misery

**This folder is the branch `misery`, a hard version of the mod, in a git worktree of `../aeolian`. Its rules, limits and checks are in `docs/MISERY.md`.** Fixes for both versions go to `main` first and are merged from there, never the other way.

NeoForge mod for Minecraft 26.1.2 (Java 25). The rules are in `docs/DESIGN.md`, the state of the work in `docs/PROGRESS.md`.

**Milestones 1 to 11 are built. The user has tested 1 to 9 alone; 10, 11 (steel) and everything with two people playing wait for their playtest.** Next are 12 (firedamp) and 13 (lava and the steel bucket), see `docs/superpowers/specs/2026-12-30-steel-design.md`. Each gets its own plan after the playtest before it.

## Commands

- `./gradlew build` compiles, runs the unit tests and writes the jar to `build/libs`
- `./gradlew test` unit tests only
- `./gradlew runGameTestServer` in-game tests, then exits; fails if one fails. `-Ptests='REGEX'` runs only the tests whose whole name matches
- `./gradlew runClient` plays it, in `run`. `./gradlew runClient2` is a second player (Dev2), in `run/client2`
- `./gradlew runServer` is a dedicated server in `run/server`, on this PC only. It refuses to start until the user has accepted Mojang's EULA in `run/server/eula.txt`; never write that file for them. Its console takes no input, so use commands in the game and `/stop`

## How to work

1. Milestones in order. Each must build, pass its tests and be playable. Commit at the end of each.
2. After each milestone, stop and give the user a short playtest list: what to do in-game, which commands, what they should see. Say which existing config defaults changed, because old config files keep the old values. Continue when they reply.
3. If a rule in the design doesn't work, don't silently drop or fake it. Say what failed, propose the smallest change and record it in `docs/DESIGN.md`.
4. Settle small details yourself and note them. Ask only when the answer changes the architecture or the feel of the game.
5. Say plainly which checks ran and which only the user can do. Compiled is not tested.
6. `update.json` tells every player with the mod that there is a newer version, as soon as it is on GitHub. Name a new version there only when CurseForge has approved it, in a commit of its own.

## Conventions

- Few simple rules, visible consequences.
- Check names and signatures in the real sources, not from memory: `build/moddev/artifacts/minecraft-patched-*-sources.jar` (after the first build).
- All simulation is server-side. World changes go through `AeolianServer.scheduler()` in small steps, and work reads what it owes from the world, so merged or repeated jobs are safe.
- `ChunkVisits` brings chunks up to date. New kinds of seasonal work go into its `visit`, and may look one chunk over the edge, no farther.
- Work that a player waits for goes through `submitUrgent`, and must be short.
- Never ask for a block, a chunk or a building where the land may not be loaded: the whole server stops until it is there. Chunks with `getChunkNow`, generated buildings only from `Structures`.
- Snow, ice and blown sand change through `AeolianServer.setLayer`, not `setBlock`, which asks every mob on the server for each block.
- Temperature and dryness only from `Climate`, wind only from `WorldState.wind`, "does rain get there?" only from `Rain`, "is this a build?" only from `PlacedBlocks.isBuilt`. Code that puts a natural block somewhere calls `PlacedBlocks.clear`.
- Every balance number goes into `AeolianConfig.Preset`. Never hardcode one.
- `Season`, `LeafYear`, `Wind`, `WorkScheduler`, `WaterFlow`, `Draught` and `Heat` have no Minecraft imports, so plain unit tests can run them. The drift solver has its own source set, `src/drift`, without Minecraft on its classpath; `SandField` connects it to the world.
- Wind moves sand one block at a time from one column to another. Whatever changes the ground must keep that exact, so run the dune game tests after touching `SandField` or `PlacedBlocks`. `LeafField` does the same for fallen leaves and `SnowField` for snow, both in layers.
- Game tests share one calendar, and the game brings chunks up to its day at any time. A test that needs another day does everything within one tick, see `SeasonGameTests`. The snow module is off on the test server, because the plates lie high and would snow in. `SnowGameTests` calls `Snow.Visit` itself.
- "Does this ceiling hold?" only from `Stability`, which the client uses too, and "is the air bad?" only from `Air`. Whatever removes rock in a new way calls `Collapse.disturb`. Loose ceilings always fall on the test server (`collapseChance` is 1).
- Drops and entities can only be found in a chunk that is awake. Every test waits until its own plate is (`AeolianGameTests.whenAwake`); for more room use `FellingGameTests.onPlate`.
- The test world is too cool for a dry summer, so such tests run in `SummerGameTests.inSummer`. Fire tests call `Wildfire.forget` first, because flames within 160 blocks count as one fire.
- Animals in tests get `removeFreeWill()` unless their own will is what is tested. A plate of `AnimalGameTests` is 5x5, because the next one is six blocks away.
- Test plates land in another place each time, and puddles depend on the place. So a puddle test digs its own hollow, and a new test must pass several runs in a row.
- A new vanilla-style way to get something must pass `ProgressionGameTests`. New hand work in the world gets a rule there and its own test beside the others of its part. What only chests and villagers may not hand out with `luckyFinds` off goes into the item tag `aeolian:skips_steel`, not into `skips_steps`, which also counts for blocks inside structures.
- New rules of Misery go into `dev.aeolian.misery`: numbers in `Hardship`, a switch in `Part`, harsher values of old numbers in `MiseryDefaults`. Ask `Misery.isOn(player, part)`, which knows about creative mode and Peaceful. Each needs something that helps against it, a message the first time that says what happens but not what helps, and a test in `MiseryGameTests`.
- The tests of the normal rules run with the preset `normal`, those of Misery in their own environment (`MiseryEnvironment`). `-Phard` runs all with Misery, see `docs/MISERY.md` for what may fail.
- What only a client can do goes into `dev.aeolian.client`. JEI is optional: only `dev.aeolian.compat` may use its classes.
- Mixins only when there is no hook; list each with its reason in `docs/MIXINS.md`. `docs/ASSETS.md` lists the placeholder textures; `python tools/textures.py` draws them.
- Write everything from scratch. No code or assets from Serene Seasons, Tough As Nails, GPL/LGPL mods or Better Than Wolves.
