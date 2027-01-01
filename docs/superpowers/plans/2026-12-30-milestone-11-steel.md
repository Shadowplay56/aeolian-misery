# Milestone 11: Steel Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Diamonds take a steel pickaxe, and steel is made in the world: graphite crucible, wind furnace, anvil, quenching.

**Architecture:** A new package `dev.aeolian.steel` with its own module switch. The two rules that need judgement, draught and cooling, are plain Java without Minecraft and get unit tests. Heating and hammering reuse the glowing iron: its classes learn a second metal instead of being copied.

**Tech Stack:** Minecraft 26.1.2, NeoForge 26.1.2.130, Java 25, JUnit, NeoForge game tests. Nothing new.

**Spec:** `docs/superpowers/specs/2026-12-30-steel-design.md`. This plan covers its milestone 11. Milestones 12 (firedamp) and 13 (lava, guidebook, Misery) get plans of their own after the user's playtest.

## Global Constraints

- Follow `CLAUDE.md`: names and signatures from the real sources in `build/moddev/artifacts`, no code or assets from other mods, mixins only without a hook and listed in `docs/MIXINS.md`.
- Every balance number is in `AeolianConfig.Preset`, section `steel`. Recipe costs stay in the recipe files. No existing default changes.
- Never load land: `getChunkNow` or `isLoaded` before every look at a block that may be far away.
- Wind only from `WorldState.wind`.
- Everything a player reads is in `lang/en_us.json`, in the short plain style of what is there.
- Textures come from `tools/textures.py` and are listed in `docs/ASSETS.md`.
- With the module off, diamond ore and the diamond recipes behave like in the normal game. Blocks and items that exist stay usable.
- Work on `main`, one commit per task, not pushed. Never run the client and the game tests at the same time.
- Commit messages end with `Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>`.

## Review Focus

1. **Anvil with anything else in the hand:** its normal screen must still open. (Task 5)
2. **Server restart or unloaded land in the middle of a batch:** fuel, progress and lull are as before, and no time counts in between. (Task 4)
3. **Full inventory** when raw steel or an ingot comes back: it drops at the player's feet, nothing is lost. (Tasks 4 and 6)
4. **Hot steel put into a chest and taken out later:** it is cold raw steel, not hot forever and not quenchable. (Task 6)
5. **Creative players and pickaxes of other mods:** creative breaks diamond ore with anything, and a pickaxe that can mine obsidian counts as good enough. (Task 7)

## Files

| File in `src/main/java/dev/aeolian/` | Job |
|---|---|
| `steel/Draught.java` | Wind, place and chimney in, draught and the one fault out. No Minecraft |
| `steel/Heat.java` | Seconds since the last hit in, yellow, cherry, dull or cold out. No Minecraft |
| `steel/Steel.java` | Registers the blocks, items, tags, feature and recipe type; `enabled()` |
| `steel/GraphiteFeature.java` | Puts graphite beside coal in new land |
| `steel/WindFurnaceBlock.java`, `WindFurnaceBlockEntity.java` | The furnace |
| `steel/HotSteelItem.java` | The forged piece that waits for water |
| `steel/DiamondOre.java` | Who may break diamond ore |
| `steel/SteelUpgradeRecipe.java` | Diamonds on a steel tool |
| `earlygame/HotMetal.java` | What differs between glowing iron and glowing steel |

Tests: `src/test/java/dev/aeolian/steel/` for the first two, `src/gametest/java/dev/aeolian/steel/SteelGameTests.java` for the rest, registered in `AeolianGameTests` like `IronGameTests`. The tests of Task 5 go into `IronGameTests`, because the primitive furnace and the glowing clump are package-private in `earlygame`. `EarlyGameTests.breakMany`, `count` and `dropsNear` become public.

---

### Task 1: Draught and heat

**Files:** Create `steel/Draught.java`, `steel/Heat.java`, `src/test/java/dev/aeolian/steel/DraughtTest.java`, `HeatTest.java`

**Interfaces, produces:**
- `record Draught(double value, Draught.Fault fault)` with `enum Fault { NONE, NO_CHIMNEY, BLOCKED, WRONG_WAY, TOO_LOW, WEAK_WIND }`
- `record Draught.Limits(double needed, double opening, double perBlock, double most)`
- `static Draught of(Wind wind, double openingYaw, boolean chimney, boolean free, double height, Limits limits)`. `openingYaw` is the direction the opening looks to; `height` is blocks above the land around. The first fault in the order of the enum counts. `TOO_LOW` means that the wind of this moment would do with the full bonus, `WEAK_WIND` that it would not.
- `enum Heat { YELLOW, CHERRY, DULL, COLD }` with `static Heat after(double seconds, double cherryFrom, double cherryTo, double coldAt)`

- [ ] **Step 1: Write the failing tests**

```java
private static final Draught.Limits LIMITS = new Draught.Limits(0.75, 70, 0.01, 0.2);
// Wind(0, s) blows to the south, so an opening that looks north (yaw 180) catches it.
@Test void flatLandNeedsStrongWind() {
    assertEquals(Fault.NONE, of(new Wind(0, 0.75), 180, true, true, 0, LIMITS).fault());
    assertEquals(Fault.TOO_LOW, of(new Wind(0, 0.74), 180, true, true, 0, LIMITS).fault());
    assertEquals(Fault.WEAK_WIND, of(new Wind(0, 0.54), 180, true, true, 0, LIMITS).fault());
}
@Test void aHillHelpsUpToTwentyBlocks() {
    assertEquals(0.75, of(new Wind(0, 0.55), 180, true, true, 20, LIMITS).value(), 1e-9);
    assertEquals(0.75, of(new Wind(0, 0.55), 180, true, true, 90, LIMITS).value(), 1e-9);
    assertEquals(0.55, of(new Wind(0, 0.55), 180, true, true, -30, LIMITS).value(), 1e-9);
}
@Test void theOpeningMustFaceTheWind() {
    assertEquals(Fault.NONE, of(new Wind(70, 0.9), 180, true, true, 0, LIMITS).fault());
    assertEquals(Fault.NONE, of(new Wind(290, 0.9), 180, true, true, 0, LIMITS).fault());
    assertEquals(Fault.WRONG_WAY, of(new Wind(71, 0.9), 180, true, true, 0, LIMITS).fault());
}
@Test void theFirstFaultCounts() {
    assertEquals(Fault.NO_CHIMNEY, of(new Wind(180, 0.1), 180, false, false, 0, LIMITS).fault());
    assertEquals(Fault.BLOCKED, of(new Wind(180, 0.1), 180, true, false, 0, LIMITS).fault());
}
/** 100 seeds over a year, each furnace built towards the wind of the moment it gets strong enough. */
@Test void nobodyIsLockedOut() { /* longest calm: at most 52 minutes flat and 35 on a 20 block hill (20 minutes a day);
    after 0.4 days (8 minutes) such a furnace never has WRONG_WAY */ }
```
```java
@Test void coolsInThreeSteps() { // after(seconds, 10, 20, 30)
    // 0 and 9.95 YELLOW; 10 and 19.95 CHERRY; 20 and 29.95 DULL; 30 and 500 COLD
}
```

- [ ] **Step 2:** `./gradlew test --tests '*DraughtTest' --tests '*HeatTest'`. Expected: does not compile, the classes are missing.
- [ ] **Step 3:** Implement both. A height below zero gives no bonus and no penalty. Angles wrap at 360.
- [ ] **Step 4:** Same command. Expected: PASS.
- [ ] **Step 5:** Add both names to the list of classes without Minecraft imports in `CLAUDE.md`. Commit "Draught and heat, without Minecraft".

### Task 2: Module, settings, graphite and crucible

**Files:** Create `steel/Steel.java`, `steel/GraphiteFeature.java`, `SteelGameTests.java`; modify `Aeolian.java`, `core/AeolianConfig.java`, `ProgressionGameTests.featureBlocks`, `AeolianGameTests.java`, `tools/textures.py`, `lang/en_us.json`. Resources: `worldgen/{configured,placed}_feature/graphite.json`, `neoforge/biome_modifier/graphite.json`, two loot tables, recipes `unfired_crucible`, `crucible`, block tags.

**Interfaces, produces:**
- `Part.STEEL`; `AeolianConfig.enabled(Part.STEEL)` is false while `EARLYGAME` is off
- `Preset` fields: `draughtNeeded` 0.75, `draughtOpening` 70, `draughtClear` 12, `hillPerBlock` 0.01, `hillMost` 0.2, `hillReach` 32, `firingMinutes` 8, `lullSeconds` 60, `steelPerBatch` 4, `steelHits` 8, `steelGlowSeconds` 30, `quenchFrom` 10, `quenchTo` 20, `crackNuggets` 3
- `Steel.GRAPHITE_ORE`, `DEEPSLATE_GRAPHITE_ORE`, `GRAPHITE`, `UNFIRED_CRUCIBLE`, `CRUCIBLE`, `static boolean enabled()`
- `GraphiteFeature extends Feature<NoneFeatureConfiguration>`

- [ ] **Step 1: Write the failing game tests**
  - `graphite_grows_only_beside_coal`: 30 plates of stone with one coal vein each, feature placed on each. Every graphite block touches coal or other graphite, each group has 2 to 5 blocks, no coal block is lost. On a plate without coal nothing changes.
  - `graphite_needs_an_iron_pickaxe`: 10 ores give 10 graphite with an iron pickaxe, more than 10 with Fortune 3 on it, and 0 with a copper one, for both ores.
  - `a_crucible_is_fired_at_a_campfire`: 3 clay balls and 2 graphite give `UNFIRED_CRUCIBLE`; the campfire recipe turns it into `CRUCIBLE`, in the time of `clay_pot`.
  - `steel_rests_without_the_early_game`.
- [ ] **Step 2:** `./gradlew runGameTestServer -Ptests='.*(graphite|crucible|steel_rests).*'`. Expected: does not compile.
- [ ] **Step 3: Implement.** The feature looks for coal ore in its own chunk between height 0 and 40, section by section with `maybeHas` first, picks one at random that borders on stone or deepslate, and grows from there. Rarity 1 in 2, step `underground_decoration`, because coal is placed one step before. In deepslate it places the deepslate ore. Both ores go into the tags `mineable/pickaxe`, `needs_iron_tool` and `aeolian:caves_in`. `featureBlocks` learns the feature like `DeadTreeFeature`.
- [ ] **Step 4:** Same command, three times. Expected: PASS each time.
- [ ] **Step 5: Measure on real land.** Generate at least 200 new chunks in a scratch world (never in `run/`; print and check the game folder first) and count. Expected: graphite in 30 to 60% of the chunks, none outside 0 to 40, none without coal beside it. Otherwise change the rarity and measure again. Write the result into `docs/PROGRESS.md`.
- [ ] **Step 6:** Commit "Graphite beside deep coal, and the crucible".

### Task 3: The filled crucible and the metal items

**Files:** Modify `steel/Steel.java`, `SteelGameTests.java`, textures, lang. Resources: recipe `filled_crucible`, item models.

**Interfaces, produces:** `Steel.FILLED_CRUCIBLE` (stacks to 1), `RAW_STEEL`, `STEEL_INGOT`, item tag `aeolian:steel_tool_materials` with the ingot

- [ ] **Step 1:** Failing test `a_crucible_takes_iron_and_charcoal`: 4 `iron_ingot`, 4 `charcoal` and a crucible fill the grid and give one filled crucible. With wrought iron ingots or coal in their place nothing comes out.
- [ ] **Step 2:** Run it. Expected: FAIL.
- [ ] **Step 3:** Implement. **Step 4:** Run it. Expected: PASS. **Step 5:** Commit "Filled crucible, raw steel and steel".

### Task 4: Wind furnace

**Files:** Create `steel/WindFurnaceBlock.java`, `WindFurnaceBlockEntity.java`; modify `Steel.java`, `earlygame/FireDrillItem.java`, `SteelGameTests.java`, textures, lang. Resources: recipe, blockstate, models, loot table.

**Interfaces**
- Consumes: `Draught.of`, `WorldState.wind(ServerLevel, double windDay)`, `EarlyGame.HOT_FUELS`, `FireDrillItem.light(level, pos, player)`
- Produces: `Steel.WIND_FURNACE`, `WIND_FURNACE_ITEM`; block states `FACING` (where the opening looks to), `LIT`, `GLOW` 0 to 2; `WindFurnaceBlockEntity.second()` (one second of burning, so tests need not wait), `Draught draught()`

- [ ] **Step 1: Write the failing game tests.** They fix the wind with `WorldState.fixWind` and undo it at the end.
  - `eight_minutes_of_wind_make_raw_steel`: 479 seconds leave nothing to take, the 480th makes 4 raw steel; 8 pieces of charcoal are used up.
  - `a_lull_of_a_minute_spoils_the_batch`: 59 seconds of calm in two parts and it still succeeds; the 60th second gives 4 iron ingots back and no crucible.
  - `no_fuel_counts_as_a_lull`.
  - `a_chimney_taken_away_stops_the_draught`: 100 seconds, one brick out, 30 seconds of lull, brick back in, and the batch still succeeds.
  - `the_furnace_says_what_is_wrong`: one message each for `NO_CHIMNEY` (one brick missing; a block on top), `BLOCKED` (stone 12 blocks ahead; not at 13; 8 layers of snow; not 1 layer), `WRONG_WAY`, `TOO_LOW`, `WEAK_WIND`, and one for "good". With the wind not fixed, it also says whether it is picking up or dying down, for one day of each kind.
  - `the_glow_shows_the_draught`: 0 below 80% of `draughtNeeded` (0.6), 1 from there, 2 from `draughtNeeded`.
  - `a_batch_survives_saving`: save and load the block entity after 100 seconds and 20 of lull. All three numbers are the same and `second()` was not called. **(Review Focus 2)**
  - `raw_steel_never_gets_lost`: with a full inventory it lies on the ground; breaking the finished furnace drops 4 raw steel, breaking the burning one 4 iron ingots. **(Review Focus 3)**
  - `without_the_wind_module_there_is_always_enough`, and none in the Nether.
- [ ] **Step 2:** `./gradlew runGameTestServer -Ptests='.*(wind_|lull|furnace_says|glow_shows|batch|raw_steel|without_the_wind).*'`. Expected: does not compile.
- [ ] **Step 3: Implement**
  - `FireDrillItem.light` and `canLight` learn the wind furnace, and `light` becomes public. Flint and steel is handled by the furnace itself, because the item only knows campfires and candles.
  - Recipe: `BIB / BFB / BBB` with B brick, I iron ingot, F furnace.
  - Chimney: exactly 3 `minecraft:bricks` above, then a block without collision.
  - Free ahead: the `draughtClear` blocks in front of the opening at its height. A block is in the way if its collision shape reaches half a block or more. Land that isn't loaded counts as free.
  - Height: own height minus the average of `MOTION_BLOCKING_NO_LEAVES` at every 8th block up to `hillReach` to each side, only loaded chunks, worked out again after 60 seconds.
  - The draught is worked out once a second and only while it burns or somebody asks.
  - Clicks: filled crucible in; hot fuel in, one minute each, nine for a block of coal, and no more once it lasts 20; fire drill or flint and steel lights it, and only with a crucible and fuel inside; empty hand takes finished steel, otherwise says how it is, with the minutes left and "the wind is picking up" or "dying down" (wind of now against 0.1 days later); sneaking with an empty hand takes the batch out early.
  - A finished batch waits in the furnace. The fire goes on until its fuel is gone.
  - Client: smoke from the top of the chimney, streaks of `SMALL_GUST` or a similar particle into the opening while `GLOW` is 2.
- [ ] **Step 4:** Same command, three times. Expected: PASS.
- [ ] **Step 5:** Commit "Wind furnace".

### Task 5: Heating and hammering

**Files:** Create `earlygame/HotMetal.java`; modify `GlowingClumpItem`, `IronClumpBlock`, `IronClumpBlockEntity`, `PrimitiveFurnaceBlock`, `PrimitiveFurnaceBlockEntity`, `Iron`, `IronGameTests.java`, lang, models.

**Interfaces, produces:**
- `enum HotMetal { IRON, STEEL }` with `Item cold()`, `Item glowing()`, `Block clump()`, `TagKey<Block> rests()` (`KNAPPING_STONES` or `BlockTags.ANVIL`), `int hits()`, `int glowSeconds()`, `String wrongPlace()`
- `Iron.GLOWING_STEEL`, `Iron.STEEL_CLUMP`; `static ItemStack GlowingClumpItem.fresh(Level, HotMetal)` beside the `fresh(Level)` for iron
- After the last hit on steel the player gets `HotSteelItem.fresh(level)` (Task 6; until then `STEEL_INGOT`)

- [ ] **Step 1: Write the failing game tests**
  - `raw_steel_glows_in_the_primitive_furnace`: after `softenSeconds`, one at a time; iron lumps, copper and raw steel don't mix and the message `aeolian.furnace.other_metal` comes.
  - `steel_is_forged_on_an_anvil`: on stone it stays in the hand with `aeolian.steel.on_anvil`; on each of the three vanilla anvils 8 hits finish it and the anvil is unchanged; the hammer wears by 8.
  - `an_anvil_still_opens`: with a stick, with an empty hand and with cold raw steel its menu opens. **(Review Focus 1)**
  - `two_players_share_one_piece`: hits of both count, one result comes out.
  - All tests of `IronGameTests` stay unchanged.
- [ ] **Step 2:** `./gradlew runGameTestServer -Ptests='.*(steel|anvil|two_players_share|lump|hammering|clump|bellows).*'`. Expected: the new ones fail.
- [ ] **Step 3:** Implement. An anvil opens its screen before `Item.useOn` is asked, so glowing steel uses `onItemUseFirst`. The furnace saves which metal its lumps are; a save without that entry is iron.
- [ ] **Step 4:** Same command. Expected: PASS. **Step 5:** Commit "Steel glows and is forged on an anvil".

### Task 6: Quenching

**Files:** Create `steel/HotSteelItem.java`; modify `Steel.java`, `IronClumpBlockEntity.java`, `ClayPotBlock.java`, `SteelGameTests.java`, textures, lang. Resources: item model that selects by component, three textures.

**Interfaces**
- Consumes: `Heat.after`
- Produces: `Steel.HOT_STEEL` (stacks to 1), component `aeolian:heat`, `public static ItemStack HotSteelItem.fresh(Level)`, `static ItemStack quenched(Heat)`; `public static boolean ClayPotBlock.isFull(BlockState)`

- [ ] **Step 1: Write the failing game tests**
  - `quenching_at_the_right_moment_makes_steel`: at 5 seconds 3 iron nuggets, at 10 and 19 a steel ingot, at 25 raw steel, at 31 it has become raw steel by itself.
  - `any_water_will_do`: a water source, a water cauldron, a full clay pot, thrown into water. An empty cauldron and lava do nothing.
  - `hot_steel_says_how_hot_it_is`: the names are "Steel, yellow-hot", "Steel, cherry-red", "Steel, dull".
  - `hot_steel_goes_cold_in_a_chest`: 40 seconds in a chest, then into a player's inventory: raw steel within one tick, and clicking water in that tick gives raw steel too. **(Review Focus 4)**
  - `quenching_with_a_full_inventory`: 3 nuggets lie on the ground. **(Review Focus 3)**
- [ ] **Step 2:** `./gradlew runGameTestServer -Ptests='.*(quench|water_will_do|hot_steel).*'`. Expected: does not compile.
- [ ] **Step 3:** Implement. The time of cooling is the truth, the component only follows it for name and texture. A crack makes the sound of breaking glass and ticks the advancement `cracked`.
- [ ] **Step 4:** Same command. Expected: PASS. **Step 5:** Commit "Steel is quenched".

### Task 7: Steel tools and diamond ore

**Files:** Create `steel/DiamondOre.java`; modify `Steel.java`, `SteelGameTests.java`, textures, lang. Resources: six recipes, item tags of the game (`pickaxes`, `axes`, `shovels`, `hoes`, `swords`, `spears`), block tag `aeolian:needs_steel_tool`.

**Interfaces, produces:** `Steel.PICKAXE`, `AXE`, `SHOVEL`, `HOE`, `SWORD`, `SPEAR`; `static boolean DiamondOre.canBreak(ItemStack tool)`

- [ ] **Step 1: Write the failing game tests**
  - `steel_tools`: 750 uses each, all six can be enchanted at a table and repaired with a steel ingot, the pickaxe gets nothing from obsidian.
  - `diamond_ore_needs_steel`: for both ores, stone, copper, iron and golden pickaxe leave the block in place with `aeolian.steel.needs_steel`; steel, diamond and netherite give a diamond; so does a stone pickaxe whose `tool` component is the one of the diamond pickaxe, which stands for other mods; creative breaks it with an empty hand. **(Review Focus 5)**
  - `explosions_leave_diamond_ore`: primed TNT beside one diamond ore and one stone. The stone is gone, the ore is there.
  - `without_the_module_iron_mines_diamonds`.
- [ ] **Step 2:** `./gradlew runGameTestServer -Ptests='.*(steel_tools|diamond_ore|mines_diamonds).*'`. Expected: does not compile.
- [ ] **Step 3: Implement.** `new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 750, 7.0F, 2.5F, 12, aeolian:steel_tool_materials)`. Attack values and spear numbers halfway between the iron and the diamond tool in `Items.java`. Gate by events as in `Gathering`: speed 0, `BreakBlockEvent` cancelled, a hint on the first hit, `ExplosionEvent.Detonate` drops the ore from its list.
- [ ] **Step 4:** Same command. Expected: PASS. **Step 5:** Commit "Diamond ore needs steel".

### Task 8: Diamond tools from steel tools

**Files:** Create `steel/SteelUpgradeRecipe.java`; modify `Steel.java`, `VanillaOnlyRecipe.java`, `SteelGameTests.java`. Resources: recipes `aeolian:diamond_{pickaxe,axe,shovel,hoe,sword,spear}`.

**Interfaces, produces:** recipe type `aeolian:steel_upgrade`, a subclass of `ShapedRecipe`, so JEI and `ProgressionGameTests` see it as a shaped one

- [ ] **Step 1: Write the failing game tests**
  - `diamonds_go_on_a_steel_tool`: pickaxe `DDD / _S_`, axe `DD / DS`, shovel `D / S`, hoe `DD / _S`, sword `D / D / S`, spear `D / S`-diagonal, each with the matching steel tool as S and full durability after it. The recipes of the normal game give nothing.
  - `enchantments_carry_over`: Efficiency 3, Unbreaking 2 and the name "Molly" are on the diamond pickaxe; 300 damage is not.
  - `without_the_module_diamond_tools_are_vanilla`.
- [ ] **Step 2:** `./gradlew runGameTestServer -Ptests='.*(diamonds_go|enchantments_carry|are_vanilla).*'`. Expected: FAIL.
- [ ] **Step 3:** Implement. The six vanilla ids go into `VanillaOnlyRecipe.REPLACED` with `Part.STEEL`. `result` in `ShapedRecipe` is private, so the recipe keeps its own copy for the codec. `getSerializer` must return a `RecipeSerializer<ShapedRecipe>`, so the codecs are typed as `ShapedRecipe` and build a `SteelUpgradeRecipe`. `assemble` finds the tool by the tag of its slot and must cope with `CraftingInput.EMPTY`, which `ProgressionGameTests` passes.
- [ ] **Step 4:** Same command. Expected: PASS. **Step 5:** Commit "Diamond tools are made from steel tools".

### Task 9: No way around

**Files:** Modify `ProgressionGameTests.java`, `tags/item/skips_steps.json`, `EarlyGameTests.java` if a rule needs a proof, `docs/DESIGN.md` section 11.

- [ ] **Step 1: Extend the test.** Steps 14 to 21 without lava: anvil; wind furnace; graphite, crucible; raw steel; steel ingot; steel pickaxe; diamond; diamond pickaxe. Tools of `reachable`: also iron and steel pickaxe. Hand work: "a batch" (wind furnace, filled crucible, hot fuel, fire), "forging" (raw steel, primitive furnace, hot fuel, hammer, anvil, water). The tests are now called `steps_1_to_21_can_be_reached_in_*`.
- [ ] **Step 2:** `./gradlew runGameTestServer -Ptests='(steps_1_to_21|no_vanilla).*'`. Expected: `no_vanilla_recipe_or_drop_skips_a_step` lists every way around that is left.
- [ ] **Step 3:** Close each way, or allow it. Only luck of the kind the design already accepts may go into `ALLOWED` (blocks of generated structures), each with a line in section 11 of `docs/DESIGN.md`.
- [ ] **Step 4:** `luckyFinds = false` also takes `minecraft:diamond`, `minecraft:diamond_block`, `minecraft:obsidian` and all steel items. Test: the chest `village/village_weaponsmith`, rolled 200 times, has none of them.
- [ ] **Step 5:** Run both. Expected: PASS. Commit "Nothing leads around steel".

### Task 10: Teaching, a look, and the whole run

**Files:** `advancement/early_game/{anvil,wind_furnace,graphite,crucible,raw_steel,steel,cracked,steel_pickaxe,diamond}.json`, `compat/AeolianJei.java`, lang, `docs/DESIGN.md`, `PROGRESS.md`, `ASSETS.md`, `CLAUDE.md`

- [ ] **Step 1:** Advancements, following from `iron`; `cracked` is hidden. JEI pages `graphite`, `wind_furnace`, `forging`, `quenching`, `diamond_ore`. Test: every advancement loads, and every `aeolian.jei.` and `aeolian.steel.` key used in the code has a text.
- [ ] **Step 2:** Move the rules of the spec that are built now into `docs/DESIGN.md`, sections 6 and 11.
- [ ] **Step 3:** `./gradlew build` and the whole `./gradlew runGameTestServer`. Expected: all pass. Run the game tests a second time, because plates land elsewhere.
- [ ] **Step 4: Look at it in a real client,** in a scratch game folder: graphite in a cave wall, the furnace with all three glows, particles, steel in its three colours in the hand and on the anvil, all icons, and one whole way from iron to a diamond pickaxe in survival with the wind left to itself. Name what each picture shows.
- [ ] **Step 5: Measure** ten burning wind furnaces with `/aeolian perf`. Expected: less than 0.1 ms per tick more than without.
- [ ] **Step 6:** Take off `-Ptests`, remove what the evidence run left behind, commit "Milestone 11: steel". Then stop and give the user the playtest list: what to do, commands (`/aeolian wind set`), what to see, new settings, graphite only in new land, and what nobody has checked.
