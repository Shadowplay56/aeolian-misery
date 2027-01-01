package dev.aeolian.steel;

import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.Wind;
import dev.aeolian.core.WorldState;
import dev.aeolian.earlygame.EarlyGame;
import dev.aeolian.earlygame.EarlyGameTests;
import dev.aeolian.earlygame.FellingGameTests;
import dev.aeolian.earlygame.FireDrillItem;
import dev.aeolian.earlygame.Iron;
import dev.aeolian.gametest.TestPlayer;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** One test for every rule on the way from iron to diamonds that isn't a plain recipe. */
public final class SteelGameTests {
    public static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

    static {
        TESTS.put("graphite_grows_only_beside_coal", helper -> FellingGameTests.onPlate(helper, SteelGameTests::graphite));
        TESTS.put("graphite_needs_an_iron_pickaxe", SteelGameTests::miningGraphite);
        TESTS.put("a_crucible_is_fired_at_a_campfire", SteelGameTests::crucible);
        TESTS.put("a_crucible_takes_iron_and_charcoal", SteelGameTests::filling);
        TESTS.put("lighting_a_wind_furnace_takes_a_crucible_and_fuel", helper -> onLand(helper, SteelGameTests::lighting));
        TESTS.put("eight_minutes_of_wind_make_raw_steel", helper -> onLand(helper, SteelGameTests::batch));
        TESTS.put("a_lull_of_a_minute_spoils_the_batch", helper -> onLand(helper, SteelGameTests::lull));
        TESTS.put("no_fuel_counts_as_a_lull", helper -> onLand(helper, SteelGameTests::noFuel));
        TESTS.put("a_chimney_taken_away_stops_the_draught", helper -> onLand(helper, SteelGameTests::chimneyGone));
        TESTS.put("the_furnace_says_what_is_wrong", helper -> onLand(helper, SteelGameTests::faults));
        TESTS.put("the_furnace_says_where_the_wind_is_going", helper -> onLand(helper, SteelGameTests::trend));
        TESTS.put("the_furnace_says_what_comes_next", helper -> onLand(helper, SteelGameTests::nextStep));
        TESTS.put("what_the_furnace_says_fits_on_the_screen", helper -> onLand(helper, SteelGameTests::widths));
        TESTS.put("holding_flint_and_steel_lights_only_the_furnace", helper -> onLand(helper, SteelGameTests::heldLighter));
        TESTS.put("a_hot_batch_stays_in_the_furnace", helper -> onLand(helper, SteelGameTests::staysIn));
        TESTS.put("fuel_lasts_as_long_as_the_settings_say", helper -> onLand(helper, SteelGameTests::fuelSetting));
        TESTS.put("a_hill_helps_the_furnace", helper -> onLand(helper, SteelGameTests::hill));
        TESTS.put("the_glow_shows_the_draught", helper -> onLand(helper, SteelGameTests::glow));
        TESTS.put("a_batch_survives_saving", helper -> onLand(helper, SteelGameTests::saving));
        TESTS.put("raw_steel_never_gets_lost", helper -> onLand(helper, SteelGameTests::contents));
        TESTS.put("without_the_wind_module_there_is_always_enough", helper -> onLand(helper, SteelGameTests::noWind));
        TESTS.put("quenching_at_the_right_moment_makes_steel", SteelGameTests::quenching);
        TESTS.put("any_water_will_do_for_quenching", SteelGameTests::waters);
        TESTS.put("quenching_says_when_there_is_too_little_water", SteelGameTests::tooLittleWater);
        TESTS.put("hot_steel_says_how_hot_it_is", SteelGameTests::hotNames);
        TESTS.put("hot_steel_goes_cold_in_a_chest", SteelGameTests::chest);
        TESTS.put("quenching_with_a_full_inventory", SteelGameTests::fullInventory);
        TESTS.put("steel_tools_can_be_used_enchanted_and_repaired", SteelGameTests::tools);
        TESTS.put("diamond_ore_needs_steel", SteelGameTests::diamondOre);
        TESTS.put("explosions_leave_diamond_ore", SteelGameTests::explosions);
        TESTS.put("without_the_module_iron_mines_diamonds", SteelGameTests::ironMinesDiamonds);
        TESTS.put("diamonds_go_on_a_steel_tool", SteelGameTests::upgrades);
        TESTS.put("enchantments_carry_over_to_diamond", SteelGameTests::enchantmentsCarryOver);
        TESTS.put("without_the_module_diamond_tools_are_vanilla", SteelGameTests::vanillaDiamondTools);
        TESTS.put("advancements_lead_to_diamonds", SteelGameTests::advancements);
        TESTS.put("steel_rests_without_the_early_game", SteelGameTests::rests);
    }

    /** Those that run with the numbers of Misery. */
    public static final Map<String, Consumer<GameTestHelper>> MISERY = Map.of(
            "misery_ruined_steel_is_gone", SteelGameTests::ruined,
            "misery_cold_steel_is_gone_everywhere", SteelGameTests::coldEverywhere,
            "misery_a_lost_batch_takes_its_iron", helper -> onLand(helper, SteelGameTests::lostBatch));

    private SteelGameTests() {}

    /** What this grid of 3 by 3 gives. Null is an empty slot. */
    static ItemStack craft(ServerLevel level, ItemLike... grid) {
        return craft(level, Arrays.stream(grid).map(item -> item == null ? ItemStack.EMPTY : new ItemStack(item)).toArray(ItemStack[]::new));
    }

    static ItemStack craft(ServerLevel level, ItemStack... grid) {
        CraftingInput input = CraftingInput.of(3, 3, List.of(grid));
        return level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    // --- graphite

    private static boolean isGraphite(BlockState state) {
        return state.is(Steel.GRAPHITE_ORE) || state.is(Steel.DEEPSLATE_GRAPHITE_ORE);
    }

    /** Fills a chunk with rock at the height where graphite grows, high above the land of the test world. */
    private static void graphite(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        var feature = level.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE).getValueOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, Aeolian.id("graphite")));
        ChunkPos chunk = ChunkPos.containing(foot);
        BlockPos from = new BlockPos(chunk.getMinBlockX(), 0, chunk.getMinBlockZ());
        List<BlockPos> all = BlockPos.betweenClosedStream(from, from.offset(15, 45, 15)).map(BlockPos::immutable).toList();
        for (int run = 0; run < 30; run++) {
            RandomSource random = RandomSource.create(run);
            BlockState rock = (run % 2 == 0 ? Blocks.STONE : Blocks.DEEPSLATE).defaultBlockState();
            for (BlockPos pos : all) level.setBlock(pos, rock, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            // The last three runs: no coal, coal only above height 40, and coal in air, where there is no rock for graphite.
            boolean grows = run < 27;
            BlockPos seam = from.offset(3 + random.nextInt(9), run == 28 ? 42 : 3 + random.nextInt(34), 3 + random.nextInt(9));
            if (run == 29) for (BlockPos pos : BlockPos.betweenClosed(seam.offset(-3, -3, -3), seam.offset(3, 3, 3))) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            if (run != 27) for (BlockPos pos : BlockPos.betweenClosed(seam, seam.offset(1, 1, 2))) level.setBlock(pos, Blocks.COAL_ORE.defaultBlockState(), Block.UPDATE_CLIENTS);
            helper.assertValueEqual(feature.place(level, level.getChunkSource().getGenerator(), random, from.offset(random.nextInt(16), 0, random.nextInt(16))), grows, "graphite in run " + run);

            List<BlockPos> graphite = all.stream().filter(pos -> isGraphite(level.getBlockState(pos))).toList();
            helper.assertTrue(grows ? graphite.size() >= 2 && graphite.size() <= 5 : graphite.isEmpty(), graphite.size() + " blocks of graphite in run " + run);
            helper.assertValueEqual(all.stream().filter(pos -> level.getBlockState(pos).is(BlockTags.COAL_ORES)).count(), run == 27 ? 0L : 12L, "coal left in run " + run);
            for (BlockPos pos : graphite) {
                helper.assertTrue(level.getBlockState(pos).is(run % 2 == 0 ? Steel.GRAPHITE_ORE : Steel.DEEPSLATE_GRAPHITE_ORE), "the ore should fit the rock");
                helper.assertTrue(pos.getY() >= 0 && pos.getY() <= 40, "graphite at height " + pos.getY());
            }
            if (!grows) continue;
            helper.assertValueEqual(together(graphite), graphite.size(), "blocks that hang together in run " + run);
            helper.assertTrue(graphite.stream().anyMatch(pos -> Direction.stream().anyMatch(side -> level.getBlockState(pos.relative(side)).is(BlockTags.COAL_ORES))), "graphite should touch the coal in run " + run);
        }
        for (BlockPos pos : all) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        helper.succeed();
    }

    /** How many of these blocks can be reached from the first one, side by side. */
    private static int together(List<BlockPos> blocks) {
        Set<BlockPos> reached = new HashSet<>(Set.of(blocks.getFirst()));
        Deque<BlockPos> open = new ArrayDeque<>(reached);
        while (!open.isEmpty()) {
            BlockPos pos = open.pop();
            for (Direction side : Direction.values()) if (blocks.contains(pos.relative(side)) && reached.add(pos.relative(side))) open.add(pos.relative(side));
        }
        return reached.size();
    }

    private static void miningGraphite(GameTestHelper helper) {
        TestPlayer player = new TestPlayer(helper);
        ItemStack fortunate = new ItemStack(Items.IRON_PICKAXE);
        fortunate.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE), 3);
        for (Block ore : List.of(Steel.GRAPHITE_ORE.get(), Steel.DEEPSLATE_GRAPHITE_ORE.get())) {
            helper.assertValueEqual(EarlyGameTests.count(EarlyGameTests.breakMany(helper, player.hold(Items.IRON_PICKAXE), ore.defaultBlockState(), 10), Steel.GRAPHITE), 10, "graphite from 10 " + ore);
            helper.assertValueEqual(EarlyGameTests.breakMany(helper, player.hold(Items.COPPER_PICKAXE), ore.defaultBlockState(), 10).size(), 0, "drops with a copper pickaxe");
            player.setItemInHand(InteractionHand.MAIN_HAND, fortunate.copy());
            int lucky = EarlyGameTests.count(EarlyGameTests.breakMany(helper, player, ore.defaultBlockState(), 60), Steel.GRAPHITE);
            helper.assertTrue(lucky > 80, "Fortune 3 should give more than twice as much on average, not " + lucky + " from 60");
        }
        helper.succeed();
    }

    // --- crucible

    private static void crucible(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemLike clay = Items.CLAY_BALL;
        ItemLike graphite = Steel.GRAPHITE;
        helper.assertTrue(craft(level, clay, null, clay, graphite, clay, graphite, null, null, null).is(Steel.UNFIRED_CRUCIBLE), "3 clay balls and 2 graphite should make a crucible");
        helper.assertValueEqual(cookingTime(level, Steel.UNFIRED_CRUCIBLE, Steel.CRUCIBLE.get(), helper), cookingTime(level, EarlyGame.UNFIRED_CLAY_POT, EarlyGame.CLAY_POT_ITEM.get(), helper), "ticks to fire it, like a clay pot");
        helper.succeed();
    }

    private static int cookingTime(ServerLevel level, ItemLike raw, Item fired, GameTestHelper helper) {
        SingleRecipeInput input = new SingleRecipeInput(new ItemStack(raw));
        CampfireCookingRecipe recipe = level.recipeAccess().getRecipeFor(RecipeType.CAMPFIRE_COOKING, input, level).orElseThrow().value();
        helper.assertTrue(recipe.assemble(input).is(fired), "a campfire should make " + fired);
        return recipe.cookingTime();
    }

    private static void filling(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack filled = craft(level, filledWith(Items.IRON_INGOT, Items.CHARCOAL));
        helper.assertTrue(filled.is(Steel.FILLED_CRUCIBLE) && filled.getCount() == 1 && filled.getMaxStackSize() == 1, "4 iron ingots, 4 charcoal and a crucible should make one filled crucible, not " + filled);
        helper.assertTrue(craft(level, filledWith(Iron.WROUGHT_INGOT, Items.CHARCOAL)).isEmpty(), "wrought iron is not what steel is made from");
        helper.assertTrue(craft(level, filledWith(Items.IRON_INGOT, Items.COAL)).isEmpty(), "coal is no charcoal");
        helper.succeed();
    }

    private static ItemLike[] filledWith(ItemLike iron, ItemLike coal) {
        return new ItemLike[] {iron, coal, iron, coal, Steel.CRUCIBLE, coal, iron, coal, iron};
    }

    // --- wind furnace

    private static final Wind GOOD = new Wind(0, 0.8);
    private static final Wind WEAK = new Wind(0, 0.5);

    /** Runs this on wide flat land. The plate that comes with such a spot would throw off the average height. */
    private static void onLand(GameTestHelper helper, BiConsumer<GameTestHelper, BlockPos> test) {
        FellingGameTests.onPlate(helper, (h, foot) -> {
            ServerLevel level = h.getLevel();
            int far = FellingGameTests.RADIUS;
            for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-far, -1, -far), foot.offset(far, -1, far))) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            WorldState state = WorldState.get(level.getServer());
            state.fixWind(level, GOOD);
            try {
                test.accept(h, level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, foot));
            } finally {
                state.fixWind(level, null);
            }
        });
    }

    private static void blow(ServerLevel level, Wind wind) {
        WorldState.get(level.getServer()).fixWind(level, wind);
    }

    /** A furnace that looks to the north, where the wind of these tests comes from, with its chimney. */
    private static WindFurnaceBlockEntity build(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos, Steel.WIND_FURNACE.get().defaultBlockState().setValue(WindFurnaceBlock.FACING, Direction.NORTH));
        for (int i = 1; i <= 3; i++) level.setBlockAndUpdate(pos.above(i), Blocks.BRICKS.defaultBlockState());
        return (WindFurnaceBlockEntity) level.getBlockEntity(pos);
    }

    /** The same one, burning. */
    private static WindFurnaceBlockEntity fire(GameTestHelper helper, TestPlayer player, BlockPos pos, int charcoal) {
        WindFurnaceBlockEntity furnace = build(helper.getLevel(), pos);
        player.hold(Steel.FILLED_CRUCIBLE).click(pos);
        player.hold(Items.CHARCOAL, charcoal);
        for (int i = 0; i < charcoal; i++) player.click(pos);
        player.hold(Items.AIR).getInventory().add(EarlyGame.PLANT_FIBRE.toStack());
        helper.assertTrue(FireDrillItem.light(helper.getLevel(), pos, player), "the drill should light the furnace: " + player.messages);
        return furnace;
    }

    private static void burn(WindFurnaceBlockEntity furnace, int seconds) {
        for (int i = 0; i < seconds; i++) furnace.second();
    }

    /** What an empty hand gets, and what the furnace says to it. */
    private static String ask(TestPlayer player, BlockPos pos) {
        player.messages.clear();
        player.hold(Items.AIR).click(pos);
        return player.messages.isEmpty() ? "nothing" : player.messages.getLast();
    }

    private static boolean isLit(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getValue(WindFurnaceBlock.LIT);
    }

    private static void lighting(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        build(level, pos);
        player.hold(Items.FLINT_AND_STEEL).click(pos);
        helper.assertTrue(!isLit(level, pos) && player.messages.getLast().equals("aeolian.wind_furnace.no_crucible"), "it takes a filled crucible: " + player.messages);
        player.hold(Steel.FILLED_CRUCIBLE).click(pos);
        helper.assertFalse(player.has(Steel.FILLED_CRUCIBLE.get()), "the crucible should be in the furnace");
        player.hold(Steel.FILLED_CRUCIBLE).click(pos);
        helper.assertTrue(player.has(Steel.FILLED_CRUCIBLE.get()), "only one crucible fits");
        player.hold(Items.FLINT_AND_STEEL).click(pos);
        helper.assertTrue(!isLit(level, pos) && player.messages.getLast().equals("aeolian.furnace.no_fuel"), "it takes fuel: " + player.messages);
        player.hold(Items.OAK_LOG).click(pos);
        helper.assertTrue(player.has(Items.OAK_LOG) && player.messages.getLast().equals("aeolian.furnace.not_hot_enough"), "wood is not hot enough");
        player.hold(Items.CHARCOAL, 30);
        for (int i = 0; i < 30; i++) player.click(pos);
        helper.assertValueEqual(player.count(Items.CHARCOAL), 10, "charcoal left, because it takes 20 minutes of fuel");
        player.hold(Items.FLINT_AND_STEEL).click(pos);
        helper.assertTrue(isLit(level, pos), "flint and steel should light it");
        helper.assertValueEqual(player.getMainHandItem().getDamageValue(), 1, "wear of flint and steel");
        helper.assertTrue(level.isEmptyBlock(pos.north()) && level.isEmptyBlock(pos.above(4)), "no fire beside the furnace");
        helper.succeed();
    }

    private static void batch(GameTestHelper helper, BlockPos pos) {
        TestPlayer player = new TestPlayer(helper);
        WindFurnaceBlockEntity furnace = fire(helper, player, pos, 8);
        burn(furnace, 479);
        helper.assertValueEqual(ask(player, pos), "aeolian.wind_furnace.none", "after 479 seconds");
        helper.assertTrue(player.getInventory().isEmpty(), "nothing to take after 479 seconds");
        helper.assertTrue(isLit(helper.getLevel(), pos), "8 pieces of charcoal should burn for 8 minutes");
        burn(furnace, 1);
        ask(player, pos);
        helper.assertValueEqual(player.count(Steel.RAW_STEEL), 4, "raw steel after 480 seconds");
        helper.assertFalse(player.has(Steel.CRUCIBLE.get()), "the crucible should be used up");
        helper.assertFalse(isLit(helper.getLevel(), pos), "the charcoal should be used up");
        ask(player, pos);
        helper.assertTrue(player.getInventory().isEmpty(), "it only gives its steel once");
        helper.succeed();
    }

    private static void lull(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        WindFurnaceBlockEntity furnace = fire(helper, player, pos, 12);
        blow(level, WEAK);
        burn(furnace, 70);
        blow(level, GOOD);
        burn(furnace, 200);
        blow(level, WEAK);
        burn(furnace, 30);
        blow(level, GOOD);
        burn(furnace, 100);
        blow(level, WEAK);
        burn(furnace, 29);
        blow(level, GOOD);
        burn(furnace, 180);
        ask(player, pos);
        helper.assertValueEqual(player.count(Steel.RAW_STEEL), 4, "raw steel after 59 seconds of calm, and 70 before the batch was hot");

        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        furnace = fire(helper, player, pos, 12);
        burn(furnace, 400);
        blow(level, WEAK);
        burn(furnace, 60);
        blow(level, GOOD);
        burn(furnace, 100);
        helper.assertValueEqual(ask(player, pos), "aeolian.wind_furnace.spoilt", "what it says after a minute of calm");
        helper.assertValueEqual(player.count(Items.IRON_INGOT), 4, "iron that comes back");
        helper.assertTrue(player.count(Steel.CRUCIBLE) + player.count(Steel.FILLED_CRUCIBLE) + player.count(Steel.RAW_STEEL) + player.count(Items.CHARCOAL) == 0, "everything else is gone");
        helper.succeed();
    }

    private static void noFuel(GameTestHelper helper, BlockPos pos) {
        TestPlayer player = new TestPlayer(helper);
        WindFurnaceBlockEntity furnace = fire(helper, player, pos, 1);
        burn(furnace, 60 + 59);
        helper.assertFalse(isLit(helper.getLevel(), pos), "one piece burns for a minute");
        helper.assertValueEqual(ask(player, pos), "aeolian.wind_furnace.unlit", "59 seconds without fuel");
        burn(furnace, 1);
        ask(player, pos);
        helper.assertValueEqual(player.count(Items.IRON_INGOT), 4, "iron that comes back after a minute without fuel");
        helper.succeed();
    }

    private static void chimneyGone(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        WindFurnaceBlockEntity furnace = fire(helper, player, pos, 10);
        burn(furnace, 100);
        level.setBlockAndUpdate(pos.above(2), Blocks.AIR.defaultBlockState());
        burn(furnace, 30);
        helper.assertValueEqual(ask(player, pos), "aeolian.wind_furnace.no_chimney", "without a brick");
        level.setBlockAndUpdate(pos.above(2), Blocks.BRICKS.defaultBlockState());
        burn(furnace, 379);
        ask(player, pos);
        helper.assertFalse(player.has(Steel.RAW_STEEL.get()), "the time without a chimney doesn't count");
        burn(furnace, 1);
        ask(player, pos);
        helper.assertValueEqual(player.count(Steel.RAW_STEEL), 4, "raw steel");
        helper.succeed();
    }

    private static void faults(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        build(level, pos);
        helper.assertValueEqual(ask(player, pos), "aeolian.wind_furnace.none", "with everything right");

        level.setBlockAndUpdate(pos.above(4), Blocks.BRICKS.defaultBlockState());
        helper.assertValueEqual(ask(player, pos), "aeolian.wind_furnace.no_chimney", "with a lid on the chimney");
        level.setBlockAndUpdate(pos.above(4), Blocks.AIR.defaultBlockState());

        BlockState deep = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 8);
        record Case(int ahead, int up, BlockState state, String says) {}
        for (Case at : List.of(new Case(1, 0, Blocks.STONE.defaultBlockState(), "blocked"), new Case(12, 0, Blocks.STONE.defaultBlockState(), "blocked"), new Case(13, 0, Blocks.STONE.defaultBlockState(), "none"),
                new Case(5, 0, deep, "blocked"), new Case(5, 0, Blocks.SNOW.defaultBlockState(), "none"), new Case(5, 0, Blocks.SHORT_GRASS.defaultBlockState(), "none"),
                new Case(12, 3, Blocks.STONE.defaultBlockState(), "blocked"), new Case(5, 3, Blocks.STONE.defaultBlockState(), "none"), new Case(12, 3, Blocks.OAK_LEAVES.defaultBlockState(), "none"))) {
            BlockPos ahead = pos.north(at.ahead).above(at.up);
            level.setBlockAndUpdate(ahead, at.state);
            helper.assertValueEqual(ask(player, pos), "aeolian.wind_furnace." + at.says, at.state + ", " + at.ahead + " blocks ahead and " + at.up + " up");
            level.setBlockAndUpdate(ahead, Blocks.AIR.defaultBlockState());
        }

        blow(level, new Wind(90, 0.9));
        helper.assertValueEqual(ask(player, pos), "aeolian.wind_furnace.wrong_way", "with wind from the side");
        blow(level, new Wind(0, 0.6));
        helper.assertValueEqual(ask(player, pos), "aeolian.wind_furnace.too_low", "with wind that would do on a hill");
        blow(level, WEAK);
        helper.assertValueEqual(ask(player, pos), "aeolian.wind_furnace.weak_wind", "with weak wind");
        helper.succeed();
    }

    /** The keys of a message and of everything appended to it. */
    private static List<String> keys(Component message) {
        return message.toFlatList().isEmpty() ? List.of() : Stream.concat(Stream.of(message), message.getSiblings().stream()).filter(part -> part.getContents() instanceof TranslatableContents)
                .map(part -> ((TranslatableContents) part.getContents()).getKey()).toList();
    }

    private static void trend(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        WorldState state = WorldState.get(level.getServer());
        WindFurnaceBlockEntity furnace = build(level, pos);
        helper.assertTrue(keys(furnace.describe()).stream().noneMatch(key -> key.endsWith("rising") || key.endsWith("falling")), "a fixed wind doesn't change: " + keys(furnace.describe()));
        state.fixWind(level, null);
        Set<String> seen = new HashSet<>();
        double day = state.windDay();
        try {
            // The furnace should face any wind here, only its strength matters.
            AeolianConfig.preset().draughtOpening.set(180);
            for (int step = 0; step < 40; step++) {
                double change = state.wind(level, state.windDay() + 0.1).strength() - state.wind(level).strength();
                String expected = "aeolian.wind_furnace." + (change > 0 ? "rising" : "falling");
                helper.assertTrue(keys(furnace.describe()).contains(expected), expected + " missing in " + keys(furnace.describe()));
                seen.add(expected);
                state.advanceWind(0.25);
            }
        } finally {
            AeolianConfig.preset().draughtOpening.set(70);
            state.advanceWind(day - state.windDay());
        }
        helper.assertValueEqual(seen.size(), 2, "kinds of change seen in ten days");
        helper.succeed();
    }

    /** The keys without the part they share. */
    private static String says(WindFurnaceBlockEntity furnace) {
        return String.join(" ", keys(furnace.describe())).replace("aeolian.wind_furnace.", "").replace("aeolian.furnace.", "");
    }

    private static void nextStep(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        WindFurnaceBlockEntity furnace = build(level, pos);
        helper.assertValueEqual(says(furnace), "none no_crucible", "an empty furnace");
        player.hold(Steel.FILLED_CRUCIBLE).click(pos);
        helper.assertValueEqual(says(furnace), "none no_fuel", "a furnace without fuel");
        player.hold(Items.CHARCOAL).click(pos);
        helper.assertValueEqual(says(furnace), "none not_lit fuel", "a furnace that isn't lit");
        player.hold(Items.FLINT_AND_STEEL).click(pos);
        helper.assertValueEqual(says(furnace), "none fuel", "a furnace just lit");
        burn(furnace, 20);
        helper.assertValueEqual(says(furnace), "none left fuel", "a hot batch");
        blow(level, WEAK);
        burn(furnace, 18);
        helper.assertValueEqual(says(furnace), "weak_wind lost", "a batch that cools down");
        helper.assertTrue(furnace.describe().getString().contains("0:42"), "it should say how long the batch still lasts: " + furnace.describe().getString());
        burn(furnace, 22);
        helper.assertValueEqual(says(furnace), "unlit lost", "a batch without fire");
        helper.assertTrue(furnace.describe().getString().contains("0:20"), "it should say how long the batch still lasts: " + furnace.describe().getString());
        helper.succeed();
    }

    /** How wide the game draws this. Most letters take 6. */
    private static int width(String text) {
        return text.chars().map(letter -> switch (letter) {
            case 'i', '.', ',', ':', '\'', '!' -> 2;
            case 'l' -> 3;
            case 't', 'I', ' ' -> 4;
            case 'k', 'f' -> 5;
            default -> 6;
        }).sum();
    }

    /** The automatic size leaves a wide screen 426 for a line, and what is longer gets cut off at both ends. */
    private static void widths(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        int trend = Stream.of("rising", "falling").mapToInt(key -> width(" " + Component.translatable("aeolian.wind_furnace." + key).getString())).max().orElseThrow();
        Map<String, Runnable> faults = new LinkedHashMap<>();
        faults.put("none", () -> {});
        faults.put("weak_wind", () -> blow(level, WEAK));
        faults.put("too_low", () -> blow(level, new Wind(0, 0.6)));
        faults.put("wrong_way", () -> blow(level, new Wind(135, 0.9)));
        faults.put("blocked", () -> level.setBlockAndUpdate(pos.north(3), Blocks.STONE.defaultBlockState()));
        faults.put("no_chimney", () -> level.setBlockAndUpdate(pos.above(2), Blocks.AIR.defaultBlockState()));
        faults.forEach((fault, cause) -> {
            for (String state : List.of("empty", "no fuel", "not lit", "lit", "hot")) {
                blow(level, GOOD);
                level.setBlockAndUpdate(pos.north(3), Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                WindFurnaceBlockEntity furnace;
                if (state.equals("lit") || state.equals("hot")) {
                    furnace = fire(helper, player, pos, 20);
                    if (state.equals("hot")) burn(furnace, 1);
                } else {
                    furnace = build(level, pos);
                    if (!state.equals("empty")) player.hold(Steel.FILLED_CRUCIBLE).click(pos);
                    if (state.equals("not lit")) for (int i = 0; i < 20; i++) player.hold(Items.CHARCOAL).click(pos);
                }
                cause.run();
                String text = furnace.describe().getString();
                helper.assertTrue(says(furnace).startsWith(fault), fault + " expected, not " + text);
                int wide = width(text) + (List.of("none", "weak_wind", "too_low").contains(fault) ? trend : 0);
                helper.assertTrue(wide <= 426, wide + " wide, " + state + ": " + text);
            }
        });
        helper.succeed();
    }

    /** The game repeats a held click every 4 ticks. */
    private static void heldLighter(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        build(level, pos);
        player.hold(Steel.FILLED_CRUCIBLE).click(pos);
        player.hold(Items.CHARCOAL).click(pos);
        player.hold(Items.FLINT_AND_STEEL);
        for (int click = 0; click < 3; click++) player.click(pos, Direction.NORTH);
        helper.assertTrue(isLit(level, pos), "the furnace should burn");
        helper.assertTrue(level.isEmptyBlock(pos.north()), "nothing else should burn, but there is " + level.getBlockState(pos.north()));
        helper.assertValueEqual(player.getMainHandItem().getDamageValue(), 1, "wear of flint and steel");
        helper.succeed();
    }

    private static void staysIn(GameTestHelper helper, BlockPos pos) {
        TestPlayer player = new TestPlayer(helper);
        WindFurnaceBlockEntity furnace = fire(helper, player, pos, 9);
        player.setShiftKeyDown(true);
        ask(player, pos);
        helper.assertTrue(player.has(Steel.FILLED_CRUCIBLE.get()), "sneaking takes out a crucible that isn't hot yet");
        player.click(pos);
        player.setShiftKeyDown(false);
        player.click(pos);
        burn(furnace, 400);
        player.setShiftKeyDown(true);
        helper.assertValueEqual(ask(player, pos), "aeolian.wind_furnace.none", "what a hot batch says");
        player.setShiftKeyDown(false);
        helper.assertTrue(player.getInventory().isEmpty(), "a hot batch should stay in");
        burn(furnace, 80);
        ask(player, pos);
        helper.assertValueEqual(player.count(Steel.RAW_STEEL), 4, "raw steel");
        helper.succeed();
    }

    private static void fuelSetting(GameTestHelper helper, BlockPos pos) {
        AeolianConfig.preset().fuelSeconds.set(10);
        try {
            WindFurnaceBlockEntity furnace = fire(helper, new TestPlayer(helper), pos, 2);
            burn(furnace, 19);
            helper.assertTrue(isLit(helper.getLevel(), pos), "two pieces should burn for 20 seconds");
            burn(furnace, 1);
            helper.assertFalse(isLit(helper.getLevel(), pos), "two pieces should not burn longer than 20 seconds");
        } finally {
            AeolianConfig.preset().fuelSeconds.set(60);
        }
        helper.succeed();
    }

    private static void hill(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        blow(level, new Wind(0, 0.6));
        helper.assertValueEqual(build(level, pos).draught().fault(), Draught.Fault.TOO_LOW, "on flat land");
        Draught half = build(level, pos.offset(0, 10, 0)).draught();
        helper.assertTrue(Math.abs(half.value() - 0.7) < 0.005, "10 blocks up the draught should be 0.7, not " + half.value());
        helper.assertValueEqual(build(level, pos.offset(0, 20, 0)).draught().fault(), Draught.Fault.NONE, "20 blocks up");
        helper.assertTrue(build(level, pos.offset(0, 60, 0)).draught().value() <= 0.8 + 1e-9, "a hill gives 0.2 at most");
        helper.succeed();
    }

    private static void glow(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        WindFurnaceBlockEntity furnace = fire(helper, player, pos, 10);
        Map<Double, Integer> glows = Map.of(0.5, 0, 0.59, 0, 0.61, 1, 0.74, 1, 0.75, 2, 0.9, 2);
        glows.forEach((strength, glow) -> {
            blow(level, new Wind(0, strength));
            burn(furnace, 1);
            helper.assertValueEqual(level.getBlockState(pos).getValue(WindFurnaceBlock.GLOW), glow, "glow at a draught of " + strength);
        });
        helper.succeed();
    }

    private static void saving(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        WindFurnaceBlockEntity furnace = fire(helper, player, pos, 12);
        burn(furnace, 100);
        blow(level, WEAK);
        burn(furnace, 20);
        CompoundTag saved = furnace.saveWithFullMetadata(level.registryAccess());

        WindFurnaceBlockEntity loaded = load(level, pos, saved);
        helper.assertValueEqual(loaded.saveWithFullMetadata(level.registryAccess()), saved, "the furnace after loading");
        burn(loaded, 39);
        blow(level, GOOD);
        burn(loaded, 379);
        ask(player, pos);
        helper.assertTrue(player.getInventory().isEmpty(), "the batch should neither be done nor lost yet");
        burn(loaded, 1);
        ask(player, pos);
        helper.assertValueEqual(player.count(Steel.RAW_STEEL), 4, "raw steel after 480 good seconds in two parts");

        loaded = load(level, pos, saved);
        blow(level, WEAK);
        burn(loaded, 40);
        ask(player, pos);
        helper.assertValueEqual(player.count(Items.IRON_INGOT), 4, "iron after a minute of calm in two parts");
        helper.succeed();
    }

    private static WindFurnaceBlockEntity load(ServerLevel level, BlockPos pos, CompoundTag saved) {
        level.setBlockAndUpdate(pos, Steel.WIND_FURNACE.get().defaultBlockState().setValue(WindFurnaceBlock.LIT, true));
        WindFurnaceBlockEntity furnace = (WindFurnaceBlockEntity) BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, level.registryAccess());
        level.setBlockEntity(furnace);
        return furnace;
    }

    private static void contents(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        burn(fire(helper, player, pos, 8), 480);
        player.hold(Items.AIR);
        for (int slot = 0; slot < 36; slot++) if (slot != player.getInventory().getSelectedSlot()) player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        player.click(pos);
        helper.assertValueEqual(player.count(Steel.RAW_STEEL), 4, "raw steel in the only free slot");

        record Case(int seconds, ItemLike item, int count) {}
        for (Case at : List.of(new Case(0, Steel.FILLED_CRUCIBLE, 1), new Case(1, Items.IRON_INGOT, 4), new Case(479, Items.IRON_INGOT, 4), new Case(480, Steel.RAW_STEEL, 4))) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            burn(fire(helper, player, pos, 9), at.seconds);
            level.destroyBlock(pos, true);
            List<ItemStack> drops = EarlyGameTests.dropsNear(helper, pos, 2);
            helper.assertValueEqual(EarlyGameTests.count(drops, at.item), at.count, "dropped by a furnace broken after " + at.seconds + " seconds");
            helper.assertValueEqual(EarlyGameTests.count(drops, Steel.WIND_FURNACE_ITEM), 1, "the furnace itself");
            helper.assertValueEqual(drops.size(), 2, "stacks on the ground");
        }

        helper.succeed();
    }

    private static void noWind(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        blow(level, new Wind(90, 0.1));
        build(level, pos);
        AeolianConfig.toggle(Part.WIND).set(false);
        try {
            helper.assertValueEqual(ask(player, pos), "aeolian.wind_furnace.none", "with the wind module off");
        } finally {
            AeolianConfig.toggle(Part.WIND).set(true);
        }
        blow(level, GOOD);
        List<? extends String> dimensions = AeolianConfig.DIMENSIONS.get();
        AeolianConfig.DIMENSIONS.set(List.of());
        try {
            helper.assertValueEqual(ask(player, pos), "aeolian.wind_furnace.weak_wind", "in a dimension without wind");
        } finally {
            AeolianConfig.DIMENSIONS.set(dimensions);
        }
        helper.succeed();
    }

    // --- quenching

    private static final BlockPos SPOT = new BlockPos(3, 2, 3);

    /** A piece that came off the anvil this many seconds ago. */
    private static ItemStack hot(ServerLevel level, int seconds) {
        ItemStack stack = HotSteelItem.fresh(level);
        stack.set(Iron.COOLS_AT.get(), stack.get(Iron.COOLS_AT.get()) - seconds * 20L);
        return stack;
    }

    /** Clicks this block with a piece of this age and returns what the player has afterwards. */
    private static ItemStack quench(TestPlayer player, BlockPos water, int seconds) {
        player.hold(Items.AIR).setItemInHand(InteractionHand.MAIN_HAND, hot(player.level(), seconds));
        if (!player.click(water).consumesAction()) {
            player.snapTo(water.getX() + 0.5, water.getY() + 1, water.getZ() + 0.5, 0, 90);
            player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        }
        return player.getMainHandItem();
    }

    private static void quenching(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        BlockPos water = helper.absolutePos(SPOT);
        level.setBlockAndUpdate(water, Blocks.WATER_CAULDRON.defaultBlockState());
        record Case(int seconds, ItemLike result, int count, String says) {}
        for (Case at : List.of(new Case(0, Items.IRON_NUGGET, 3, "cracked"), new Case(5, Items.IRON_NUGGET, 3, "cracked"), new Case(10, Steel.STEEL_INGOT, 1, "hard"), new Case(19, Steel.STEEL_INGOT, 1, "hard"),
                new Case(20, Steel.RAW_STEEL, 1, "soft"), new Case(25, Steel.RAW_STEEL, 1, "soft"))) {
            ItemStack result = quench(player, water, at.seconds);
            helper.assertTrue(result.is(at.result.asItem()) && result.getCount() == at.count, "after " + at.seconds + " seconds it should become " + at.count + " " + at.result + ", not " + result);
            helper.assertFalse(player.has(Steel.HOT_STEEL.get()), "the hot piece should be gone");
            helper.assertValueEqual(player.messages.getLast(), "aeolian.steel." + at.says, "message after " + at.seconds + " seconds");
        }
        ItemStack late = hot(level, 31);
        player.hold(Items.AIR).setItemInHand(InteractionHand.MAIN_HAND, late);
        late.getItem().inventoryTick(late, level, player, null);
        helper.assertTrue(player.getMainHandItem().is(Steel.RAW_STEEL), "cold steel is soft, not " + player.getMainHandItem());
        helper.succeed();
    }

    private static void tooLittleWater(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        BlockPos pos = helper.absolutePos(SPOT);
        level.setBlockAndUpdate(pos, EarlyGame.CLAY_POT.get().defaultBlockState());
        player.hold(EarlyGame.CLAY_WATER_BUCKET).click(pos);
        player.hold(Items.GLASS_BOTTLE).click(pos);
        BlockState used = level.getBlockState(pos);
        for (BlockState dry : List.of(used, EarlyGame.CLAY_POT.get().defaultBlockState(), Blocks.CAULDRON.defaultBlockState())) {
            level.setBlockAndUpdate(pos, dry);
            player.messages.clear();
            helper.assertTrue(quench(player, pos, 15).is(Steel.HOT_STEEL), dry + " holds too little water");
            helper.assertTrue(player.messages.contains("aeolian.steel.too_little_water"), dry + " should say so: " + player.messages);
        }
        helper.succeed();
    }

    private static void waters(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        BlockPos pos = helper.absolutePos(SPOT);
        level.setBlockAndUpdate(pos.below(), Blocks.OBSIDIAN.defaultBlockState());
        for (Direction side : Direction.Plane.HORIZONTAL) level.setBlockAndUpdate(pos.relative(side), Blocks.OBSIDIAN.defaultBlockState());

        for (Block dry : List.of(Blocks.CAULDRON, Blocks.LAVA_CAULDRON, Blocks.LAVA, EarlyGame.CLAY_POT.get(), Blocks.STONE)) {
            level.setBlockAndUpdate(pos, dry.defaultBlockState());
            helper.assertTrue(quench(player, pos, 15).is(Steel.HOT_STEEL), dry + " is no water");
        }
        level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        helper.assertTrue(quench(player, pos, 15).is(Steel.STEEL_INGOT), "open water should quench");
        level.setBlockAndUpdate(pos, Blocks.WATER_CAULDRON.defaultBlockState());
        helper.assertTrue(quench(player, pos, 15).is(Steel.STEEL_INGOT), "a cauldron with water should quench");
        level.setBlockAndUpdate(pos, EarlyGame.CLAY_POT.get().defaultBlockState());
        player.hold(EarlyGame.CLAY_WATER_BUCKET).click(pos);
        helper.assertTrue(quench(player, pos, 15).is(Steel.STEEL_INGOT), "a full clay pot should quench");

        level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        ItemEntity thrown = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, hot(level, 15), 0, 0, 0);
        level.addFreshEntity(thrown);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(thrown.getItem().is(Steel.STEEL_INGOT), "thrown into water it should become steel, not " + thrown.getItem());
            thrown.discard();
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            helper.succeed();
        });
    }

    private static void hotNames(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        Map.of(0, "yellow", 12, "cherry", 22, "dull").forEach((seconds, name) -> {
            ItemStack stack = hot(level, seconds);
            player.hold(Items.AIR).setItemInHand(InteractionHand.MAIN_HAND, stack);
            stack.getItem().inventoryTick(stack, level, player, null);
            helper.assertValueEqual(keys(stack.getHoverName()), List.of("item.aeolian.hot_steel." + name), "name after " + seconds + " seconds");
            helper.assertValueEqual(stack.get(Steel.HEAT.get()), Heat.valueOf(name.toUpperCase(Locale.ROOT)).ordinal(), "colour after " + seconds + " seconds");
        });
        helper.succeed();
    }

    private static void chest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        BlockPos water = helper.absolutePos(SPOT);
        level.setBlockAndUpdate(water, Blocks.WATER_CAULDRON.defaultBlockState());
        // Nothing ticks an item in a chest, so it comes out with the colour it went in with.
        helper.assertTrue(quench(player, water, 40).is(Steel.RAW_STEEL), "clicked into water right away");
        ItemStack stack = hot(level, 40);
        player.hold(Items.AIR).setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.getItem().inventoryTick(stack, level, player, null);
        helper.assertTrue(player.has(Steel.RAW_STEEL.get()) && !player.has(Steel.HOT_STEEL.get()), "in the inventory");
        helper.succeed();
    }

    private static void fullInventory(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        BlockPos water = helper.absolutePos(SPOT);
        level.setBlockAndUpdate(water, Blocks.WATER_CAULDRON.defaultBlockState());
        player.hold(Items.AIR).setItemInHand(InteractionHand.MAIN_HAND, hot(level, 5));
        for (int slot = 0; slot < 36; slot++) if (slot != player.getInventory().getSelectedSlot()) player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        player.click(water);
        helper.assertValueEqual(player.count(Items.IRON_NUGGET) + EarlyGameTests.count(EarlyGameTests.dropsNear(helper, water, 6), Items.IRON_NUGGET), 3, "nuggets in the hand or on the ground");
        helper.succeed();
    }

    // --- tools and diamonds

    private static void tools(GameTestHelper helper) {
        var enchantments = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Map.of(Steel.PICKAXE, Enchantments.EFFICIENCY, Steel.AXE, Enchantments.EFFICIENCY, Steel.SHOVEL, Enchantments.EFFICIENCY, Steel.HOE, Enchantments.EFFICIENCY, Steel.SWORD, Enchantments.SHARPNESS, Steel.SPEAR, Enchantments.LUNGE).forEach((tool, enchantment) -> {
            ItemStack stack = tool.toStack();
            helper.assertValueEqual(stack.getMaxDamage(), 750, "uses of " + stack);
            helper.assertTrue(stack.isEnchantable() && enchantments.getOrThrow(enchantment).value().isPrimaryItem(stack), stack + " should take " + enchantment.identifier() + " at a table");
            helper.assertTrue(stack.isValidRepairItem(Steel.STEEL_INGOT.toStack()) && !stack.isValidRepairItem(new ItemStack(Items.IRON_INGOT)), stack + " should be repaired with steel");
        });
        ServerLevel level = helper.getLevel();
        ItemLike s = Steel.STEEL_INGOT;
        ItemLike i = Items.STICK;
        helper.assertTrue(craft(level, s, s, s, null, i, null, null, i, null).is(Steel.PICKAXE), "recipe of the pickaxe");
        helper.assertTrue(craft(level, s, s, null, s, i, null, null, i, null).is(Steel.AXE), "recipe of the axe");
        helper.assertTrue(craft(level, s, null, null, i, null, null, i, null, null).is(Steel.SHOVEL), "recipe of the shovel");
        helper.assertTrue(craft(level, s, s, null, null, i, null, null, i, null).is(Steel.HOE), "recipe of the hoe");
        helper.assertTrue(craft(level, s, null, null, s, null, null, i, null, null).is(Steel.SWORD), "recipe of the sword");
        helper.assertTrue(craft(level, null, null, s, null, i, null, i, null, null).is(Steel.SPEAR), "recipe of the spear");
        TestPlayer player = new TestPlayer(helper);
        helper.assertTrue(EarlyGameTests.breakMany(helper, player.hold(Steel.PICKAXE), Blocks.OBSIDIAN.defaultBlockState(), 1).isEmpty(), "obsidian is too hard for steel");
        helper.assertValueEqual(EarlyGameTests.count(EarlyGameTests.breakMany(helper, player.hold(Steel.PICKAXE), Blocks.IRON_ORE.defaultBlockState(), 5), Items.RAW_IRON), 5, "raw iron with a steel pickaxe");
        helper.succeed();
    }

    /** Hits this ore and then breaks it, as far as the game lets this player. Returns the diamonds. */
    private static int mine(GameTestHelper helper, TestPlayer player, Block ore, ItemStack tool) {
        BlockPos pos = helper.absolutePos(SPOT);
        helper.getLevel().setBlockAndUpdate(pos, ore.defaultBlockState());
        player.messages.clear();
        player.hold(Items.AIR).setItemInHand(InteractionHand.MAIN_HAND, tool);
        player.punch(pos);
        if (helper.getLevel().getBlockState(pos).getDestroyProgress(player, helper.getLevel(), pos) > 0) player.gameMode.destroyBlock(pos);
        return EarlyGameTests.count(EarlyGameTests.dropsNear(helper, pos, 2), Items.DIAMOND);
    }

    private static void diamondOre(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(SPOT);
        TestPlayer player = new TestPlayer(helper);
        // A pickaxe of another mod that can mine what a diamond one can.
        ItemStack foreign = new ItemStack(Items.STONE_PICKAXE);
        foreign.set(DataComponents.TOOL, new ItemStack(Items.DIAMOND_PICKAXE).get(DataComponents.TOOL));
        for (Block ore : List.of(Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE)) {
            for (ItemLike soft : List.of(Items.AIR, Items.STONE_PICKAXE, Items.COPPER_PICKAXE, Items.GOLDEN_PICKAXE, Items.IRON_PICKAXE, Steel.AXE, Items.DIAMOND_AXE)) {
                helper.assertValueEqual(mine(helper, player, ore, new ItemStack(soft)), 0, "diamonds with " + soft);
                helper.assertTrue(level.getBlockState(pos).is(ore), ore + " should stay whole with " + soft);
                helper.assertTrue(player.messages.contains("aeolian.steel.needs_steel"), "it should say why: " + player.messages);
                player.gameMode.destroyBlock(pos);
                helper.assertTrue(level.getBlockState(pos).is(ore), ore + " should stay whole, even if a client says it is broken");
            }
            for (ItemStack hard : List.of(Steel.PICKAXE.toStack(), new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.NETHERITE_PICKAXE), foreign.copy())) {
                helper.assertValueEqual(mine(helper, player, ore, hard), 1, "diamonds with " + hard);
                helper.assertTrue(player.messages.isEmpty() && level.isEmptyBlock(pos), "nothing to complain about with " + hard + ": " + player.messages);
            }
            player.setGameMode(GameType.CREATIVE);
            mine(helper, player, ore, ItemStack.EMPTY);
            helper.assertTrue(level.isEmptyBlock(pos), "creative players break " + ore + " with anything");
            player.setGameMode(GameType.SURVIVAL);
        }
        helper.succeed();
    }

    private static void explosions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = helper.absolutePos(SPOT);
        level.setBlockAndUpdate(middle.east(), Blocks.DIAMOND_ORE.defaultBlockState());
        level.setBlockAndUpdate(middle.south(), Blocks.DEEPSLATE_DIAMOND_ORE.defaultBlockState());
        level.setBlockAndUpdate(middle.west(), Blocks.DIRT.defaultBlockState());
        level.explode(null, middle.getX() + 0.5, middle.getY() + 0.5, middle.getZ() + 0.5, 2.5F, Level.ExplosionInteraction.TNT);
        helper.assertTrue(level.isEmptyBlock(middle.west()), "the dirt should be gone");
        helper.assertTrue(level.getBlockState(middle.east()).is(Blocks.DIAMOND_ORE) && level.getBlockState(middle.south()).is(Blocks.DEEPSLATE_DIAMOND_ORE), "the ore should still be there");
        helper.succeed();
    }

    private static void ironMinesDiamonds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        AeolianConfig.toggle(Part.STEEL).set(false);
        try {
            helper.assertValueEqual(mine(helper, player, Blocks.DIAMOND_ORE, new ItemStack(Items.IRON_PICKAXE)), 1, "diamonds with an iron pickaxe");
            BlockPos pos = helper.absolutePos(SPOT);
            level.setBlockAndUpdate(pos.east(), Blocks.DIAMOND_ORE.defaultBlockState());
            level.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 2.5F, Level.ExplosionInteraction.TNT);
            helper.assertTrue(level.isEmptyBlock(pos.east()), "explosions break the ore");
        } finally {
            AeolianConfig.toggle(Part.STEEL).set(true);
        }
        helper.succeed();
    }

    // --- diamond tools

    private static final ItemLike D = Items.DIAMOND;
    private static final ItemLike I = Items.STICK;

    /** How the normal game makes each diamond tool. */
    private static final Map<Item, ItemLike[]> VANILLA = Map.of(
            Items.DIAMOND_PICKAXE, new ItemLike[] {D, D, D, null, I, null, null, I, null},
            Items.DIAMOND_AXE, new ItemLike[] {D, D, null, D, I, null, null, I, null},
            Items.DIAMOND_SHOVEL, new ItemLike[] {D, null, null, I, null, null, I, null, null},
            Items.DIAMOND_HOE, new ItemLike[] {D, D, null, null, I, null, null, I, null},
            Items.DIAMOND_SWORD, new ItemLike[] {D, null, null, D, null, null, I, null, null},
            Items.DIAMOND_SPEAR, new ItemLike[] {null, null, D, null, I, null, I, null, null});

    private static void upgrades(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Map<Item, ItemLike[]> grids = Map.of(
                Items.DIAMOND_PICKAXE, new ItemLike[] {D, D, D, null, Steel.PICKAXE, null, null, null, null},
                Items.DIAMOND_AXE, new ItemLike[] {D, D, null, D, Steel.AXE, null, null, null, null},
                Items.DIAMOND_SHOVEL, new ItemLike[] {D, null, null, Steel.SHOVEL, null, null, null, null, null},
                Items.DIAMOND_HOE, new ItemLike[] {D, D, null, null, Steel.HOE, null, null, null, null},
                Items.DIAMOND_SWORD, new ItemLike[] {D, null, null, D, null, null, Steel.SWORD, null, null},
                Items.DIAMOND_SPEAR, new ItemLike[] {null, D, null, Steel.SPEAR, null, null, null, null, null});
        grids.forEach((tool, grid) -> {
            ItemStack made = craft(level, grid);
            helper.assertTrue(made.is(tool) && made.getCount() == 1 && made.getDamageValue() == 0 && made.getMaxDamage() == new ItemStack(tool).getMaxDamage(), tool + " should be made from steel, not " + made);
            helper.assertTrue(ItemStack.isSameItemSameComponents(made, new ItemStack(tool)), made + " should be an ordinary one: " + made.getComponentsPatch());
            helper.assertTrue(craft(level, VANILLA.get(tool)).isEmpty(), "sticks are no longer enough for " + tool);
        });
        helper.assertTrue(craft(level, D, D, D, null, Items.IRON_PICKAXE, null, null, null, null).isEmpty() && craft(level, D, D, D, null, Steel.SHOVEL, null, null, null, null).isEmpty(), "only the matching steel tool");
        helper.succeed();
    }

    private static void enchantmentsCarryOver(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        ItemStack old = Steel.PICKAXE.toStack();
        old.enchant(enchantments.getOrThrow(Enchantments.EFFICIENCY), 3);
        old.enchant(enchantments.getOrThrow(Enchantments.UNBREAKING), 2);
        old.set(DataComponents.CUSTOM_NAME, Component.literal("Molly"));
        old.setDamageValue(300);
        ItemStack d = new ItemStack(Items.DIAMOND);
        ItemStack made = craft(level, d, d, d, ItemStack.EMPTY, old, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY);
        helper.assertTrue(made.is(Items.DIAMOND_PICKAXE), "a used pickaxe will do, not " + made);
        helper.assertValueEqual(made.getEnchantments(), old.getEnchantments(), "enchantments");
        helper.assertValueEqual(made.getHoverName().getString(), "Molly", "name");
        helper.assertValueEqual(made.getDamageValue(), 0, "wear");
        helper.assertValueEqual(old.getDamageValue(), 300, "wear of the old one, which is still in the grid while the player looks at the result");
        helper.succeed();
    }

    private static void vanillaDiamondTools(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        AeolianConfig.toggle(Part.STEEL).set(false);
        try {
            VANILLA.forEach((tool, grid) -> helper.assertTrue(craft(level, grid).is(tool), "the normal recipe should make " + tool));
        } finally {
            AeolianConfig.toggle(Part.STEEL).set(true);
        }
        helper.succeed();
    }

    // --- teaching

    private static void advancements(GameTestHelper helper) {
        var all = helper.getLevel().getServer().getAdvancements();
        String before = "iron";
        for (String name : List.of("anvil", "wind_furnace", "graphite", "crucible", "raw_steel", "steel", "steel_pickaxe", "diamond")) {
            var advancement = all.get(Aeolian.id("early_game/" + name));
            helper.assertTrue(advancement != null, "advancement " + name + " should load");
            helper.assertValueEqual(advancement.value().parent().orElseThrow(), Aeolian.id("early_game/" + before), "what comes before " + name);
            before = name;
        }
        helper.assertTrue(all.get(Aeolian.id("early_game/cracked")).value().display().orElseThrow().isHidden(), "nobody should be told to crack one");
        Set<String> untold = new TreeSet<>();
        for (var advancement : all.getAllAdvancements()) {
            if (!advancement.id().getNamespace().equals(Aeolian.MOD_ID)) continue;
            advancement.value().display().ifPresent(display -> {
                for (Component text : List.of(display.getTitle(), display.getDescription())) if (!Language.getInstance().has(keys(text).getFirst())) untold.addAll(keys(text));
                helper.assertTrue(display.getDescription().getString().length() <= 60, advancement.id() + " should name the goal, the how belongs into the guidebook and JEI");
            });
        }
        helper.assertValueEqual(untold, Set.of(), "advancements without a text");
        // Test players never earn one, so this is only the name the code ticks.
        helper.assertTrue(all.get(Aeolian.id("early_game/cracked")).value().criteria().containsKey("done"), "the code ticks \"done\"");
        helper.succeed();
    }

    // --- switches

    private static void rests(GameTestHelper helper) {
        helper.assertTrue(Steel.enabled(), "steel should be on by default");
        for (Part part : List.of(Part.EARLYGAME, Part.STEEL)) {
            AeolianConfig.toggle(part).set(false);
            try {
                helper.assertFalse(Steel.enabled(), "steel should rest without " + part);
            } finally {
                AeolianConfig.toggle(part).set(true);
            }
        }
        helper.succeed();
    }

    // --- Misery

    private static void ruined(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        BlockPos water = helper.absolutePos(SPOT);
        level.setBlockAndUpdate(water, Blocks.WATER_CAULDRON.defaultBlockState());
        record Case(int seconds, boolean hard, String says) {}
        for (Case at : List.of(new Case(0, false, "cracked"), new Case(9, false, "cracked"), new Case(10, true, "hard"), new Case(14, true, "hard"), new Case(15, false, "soft_lost"), new Case(40, false, "soft_lost"))) {
            player.getInventory().clearContent();
            quench(player, water, at.seconds);
            helper.assertValueEqual(player.count(Steel.STEEL_INGOT), at.hard ? 1 : 0, "steel after " + at.seconds + " seconds");
            if (!at.hard) helper.assertTrue(player.getInventory().isEmpty(), "nothing should be left after " + at.seconds + " seconds");
            helper.assertValueEqual(player.messages.getLast(), "aeolian.steel." + at.says, "message after " + at.seconds + " seconds");
        }
        helper.succeed();
    }

    /** A piece from the furnace and one from the anvil, in the hand, on the ground and on the anvil. */
    private static void coldEverywhere(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        BlockPos pos = helper.absolutePos(SPOT);
        ItemStack glowing = Iron.GLOWING_STEEL.toStack();
        glowing.set(Iron.COOLS_AT.get(), level.getGameTime());
        for (ItemStack cold : List.of(glowing, hot(level, 30))) {
            ItemStack held = cold.copy();
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
            held.getItem().inventoryTick(held, level, player, null);
            helper.assertTrue(player.getInventory().isEmpty(), cold + " should be gone from the hand, not " + player.getMainHandItem());
            helper.assertValueEqual(player.messages.getLast(), "aeolian.steel.cold_lost", "message for " + cold);
        }
        List<ItemEntity> thrown = Stream.of(glowing, hot(level, 30)).map(cold -> new ItemEntity(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, cold.copy(), 0, 0, 0)).toList();
        thrown.forEach(level::addFreshEntity);

        BlockPos anvil = pos.offset(-2, 0, 0);
        level.setBlockAndUpdate(anvil, Blocks.ANVIL.defaultBlockState());
        ItemStack warm = glowing.copy();
        warm.set(Iron.COOLS_AT.get(), level.getGameTime() + 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, warm);
        player.click(anvil);
        helper.assertTrue(level.getBlockState(anvil.above()).is(Iron.STEEL_CLUMP), "it should lie on the anvil");
        helper.runAfterDelay(6, () -> {
            for (ItemEntity entity : thrown) helper.assertTrue(entity.isRemoved(), "it should be gone from the ground, not " + entity.getItem());
            helper.assertTrue(level.getBlockState(anvil.above()).isAir(), "it should be gone from the anvil");
            helper.assertValueEqual(EarlyGameTests.dropsNear(helper, pos, 4).size(), 0, "things on the ground");
            helper.assertFalse(player.has(Steel.RAW_STEEL.get()), "no raw steel should come back");
            helper.succeed();
        });
    }

    private static void lostBatch(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        WindFurnaceBlockEntity furnace = fire(helper, player, pos, 12);
        burn(furnace, 719);
        ask(player, pos);
        helper.assertTrue(player.getInventory().isEmpty(), "nothing to take after 719 seconds");
        burn(furnace, 1);
        ask(player, pos);
        helper.assertValueEqual(player.count(Steel.RAW_STEEL), 4, "raw steel after 720 seconds");

        player.getInventory().clearContent();
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        furnace = fire(helper, player, pos, 12);
        burn(furnace, 400);
        blow(level, WEAK);
        burn(furnace, 60);
        helper.assertValueEqual(ask(player, pos), "aeolian.wind_furnace.spoilt_lost", "what it says after a minute of calm");
        helper.assertTrue(player.getInventory().isEmpty(), "the iron should be lost with the batch");
        helper.assertTrue(furnace.fill() == null, "it should take the next crucible");
        furnace.takeOut();

        blow(level, GOOD);
        for (int seconds : List.of(0, 1, 719)) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            burn(fire(helper, player, pos, 12), seconds);
            level.destroyBlock(pos, true);
            List<ItemStack> drops = EarlyGameTests.dropsNear(helper, pos, 2);
            helper.assertValueEqual(EarlyGameTests.count(drops, Steel.WIND_FURNACE_ITEM), 1, "the furnace itself");
            helper.assertValueEqual(EarlyGameTests.count(drops, Steel.FILLED_CRUCIBLE), seconds == 0 ? 1 : 0, "a crucible that was hot for " + seconds + " seconds");
            helper.assertValueEqual(drops.size(), seconds == 0 ? 2 : 1, "stacks on the ground after " + seconds + " seconds");
        }
        helper.succeed();
    }
}
