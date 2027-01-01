package dev.aeolian.gametest;

import dev.aeolian.Aeolian;
import dev.aeolian.animals.AnimalGameTests;
import dev.aeolian.body.ThirstGameTests;
import dev.aeolian.body.WarmthGameTests;
import dev.aeolian.body.WeightGameTests;
import dev.aeolian.caves.CaveGameTests;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.core.AeolianServer;
import dev.aeolian.core.ChunkData;
import dev.aeolian.core.ChunkVisitsGameTests;
import dev.aeolian.core.GuideGameTests;
import dev.aeolian.core.Climate;
import dev.aeolian.core.DriftedSand;
import dev.aeolian.core.PlacedBlocks;
import dev.aeolian.core.Season;
import dev.aeolian.core.Wind;
import dev.aeolian.core.WorldState;
import dev.aeolian.earlygame.EarlyGameTests;
import dev.aeolian.earlygame.FellingGameTests;
import dev.aeolian.earlygame.IronGameTests;
import dev.aeolian.earlygame.ProgressionGameTests;
import dev.aeolian.fire.WildfireGameTests;
import dev.aeolian.food.FoodGameTests;
import dev.aeolian.misery.MiseryEnvironment;
import dev.aeolian.misery.MiseryGameTests;
import dev.aeolian.seasons.SeasonGameTests;
import dev.aeolian.snow.SnowGameTests;
import dev.aeolian.steel.SteelGameTests;
import dev.aeolian.water.PuddleGameTests;
import dev.aeolian.water.SummerGameTests;
import dev.aeolian.wind.DuneGameTests;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.DesertPyramidPiece;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class AeolianGameTests {
    private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();
    private static final Map<String, Consumer<GameTestHelper>> MISERY = new LinkedHashMap<>();

    static {
        TESTS.put("calendar_follows_clock_and_never_runs_back", AeolianGameTests::calendar);
        TESTS.put("temperature_reacts_to_season_height_and_hour", AeolianGameTests::temperature);
        TESTS.put("wind_and_seasons_can_be_switched_off", AeolianGameTests::switches);
        TESTS.put("only_player_placed_blocks_are_tracked", AeolianGameTests::placedBlocks);
        TESTS.put("falling_block_keeps_its_mark", AeolianGameTests::fallingBlock);
        TESTS.put("piston_moves_the_mark", AeolianGameTests::pistons);
        TESTS.put("structure_pieces_count_as_built", AeolianGameTests::structures);
        TESTS.put("chunk_data_survives_saving", AeolianGameTests::chunkSaving);
        TESTS.put("chunks_catch_up_on_a_new_day", AeolianGameTests::newDay);
        TESTS.put("commands_answer", AeolianGameTests::commands);
        TESTS.put("changed_settings_are_listed", AeolianGameTests::changedSettings);
        TESTS.putAll(ChunkVisitsGameTests.TESTS);
        TESTS.putAll(GuideGameTests.TESTS);
        TESTS.putAll(DuneGameTests.TESTS);
        TESTS.putAll(EarlyGameTests.TESTS);
        TESTS.putAll(IronGameTests.TESTS);
        TESTS.putAll(SteelGameTests.TESTS);
        MISERY.putAll(MiseryGameTests.TESTS);
        MISERY.putAll(SteelGameTests.MISERY);
        TESTS.putAll(FellingGameTests.TESTS);
        TESTS.putAll(ProgressionGameTests.TESTS);
        TESTS.putAll(ThirstGameTests.TESTS);
        TESTS.putAll(SeasonGameTests.TESTS);
        TESTS.putAll(SnowGameTests.TESTS);
        TESTS.putAll(PuddleGameTests.TESTS);
        TESTS.putAll(SummerGameTests.TESTS);
        TESTS.putAll(WildfireGameTests.TESTS);
        TESTS.putAll(WarmthGameTests.TESTS);
        TESTS.putAll(FoodGameTests.TESTS);
        TESTS.putAll(AnimalGameTests.TESTS);
        TESTS.putAll(WeightGameTests.TESTS);
        TESTS.putAll(CaveGameTests.TESTS);
    }

    private AeolianGameTests() {}

    /**
     * The world of the tests freezes in many places, and snow on top of everything would get in their way. Tests of snow bring their own.
     * Loose ceilings always come down, so the tests of caves don't depend on luck.
     */
    @SubscribeEvent
    static void onStarted(ServerStartedEvent event) {
        if (!(event.getServer() instanceof GameTestServer)) return;
        MiseryEnvironment.usual();
        AeolianConfig.toggle(Part.SNOW).set(false);
    }

    @SubscribeEvent
    static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, helper -> TESTS.forEach((name, test) -> helper.register(Aeolian.id(name), whenAwake(test))));
        event.register(Registries.TEST_FUNCTION, helper -> MISERY.forEach((name, test) -> helper.register(Aeolian.id(name), whenAwake(test))));
        event.register(Registries.TEST_ENVIRONMENT_DEFINITION_TYPE, helper -> helper.register(Aeolian.id("misery"), MiseryEnvironment.CODEC));
    }

    /**
     * The game keeps only one chunk of a plate awake and doesn't wait for it, and the server runs through its ticks faster than land is made.
     * Nothing falls or walks in a chunk that isn't awake, and drops can't be found there.
     */
    private static Consumer<GameTestHelper> whenAwake(Consumer<GameTestHelper> test) {
        return helper -> {
            ServerLevel level = helper.getLevel();
            List<BlockPos> corners = Stream.of(new BlockPos(0, 2, 0), new BlockPos(6, 2, 0), new BlockPos(0, 2, 6), new BlockPos(6, 2, 6)).map(helper::absolutePos).toList();
            for (BlockPos corner : corners) {
                ChunkPos chunk = ChunkPos.containing(corner);
                level.setChunkForced(chunk.x(), chunk.z(), true);
                for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.getChunk(chunk.x() + x, chunk.z() + z);
            }
            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(corners.stream().allMatch(level::isPositionEntityTicking), "waiting for the plate"))
                    .thenExecute(() -> test.accept(helper));
        };
    }

    @SubscribeEvent
    static void registerTests(RegisterGameTestsEvent event) {
        register(event, event.registerEnvironment(Aeolian.id("default")), TESTS);
        register(event, event.registerEnvironment(Aeolian.id("misery"), MiseryEnvironment.INSTANCE), MISERY);
    }

    private static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment, Map<String, Consumer<GameTestHelper>> tests) {
        for (String name : tests.keySet()) {
            if (!name.matches(System.getProperty("aeolian.tests", ".*"))) continue;
            event.registerTest(Aeolian.id(name), new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, Aeolian.id(name)),
                    new TestData<>(environment, Identifier.withDefaultNamespace("empty"), 3000, 0, true)));
        }
    }

    private static void calendar(GameTestHelper helper) {
        WorldState state = new WorldState();
        state.followClock(50 * 24000 + 6000); // Aeolian added to an old world: it still starts on day one of spring
        helper.assertValueEqual(state.season(), Season.SPRING, "season of a new calendar");
        helper.assertValueEqual(state.calendarDay(), 0.25, "calendar day at noon");
        state.followClock(75 * 24000);
        helper.assertValueEqual(state.season(), Season.SUMMER, "season 25 days later");
        state.followClock(0);
        helper.assertValueEqual(state.days(), 25L, "days after /time set 0");
        state.followClock(24000);
        helper.assertValueEqual(state.days(), 26L, "days one day after that");

        state.setSeason(Season.WINTER, 3);
        state.fixWind(helper.getLevel(), new Wind(90, 0.5));
        var saved = WorldState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        WorldState loaded = WorldState.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertValueEqual(loaded.season(), Season.WINTER, "season after reload");
        helper.assertValueEqual(Season.dayOfSeason(loaded.calendarDay(), 24), 3, "day of season after reload");
        helper.assertValueEqual(loaded.wind(helper.getLevel()), new Wind(90, 0.5), "wind after reload");
        state.advanceWind(12.5);
        double shifted = WorldState.CODEC.parse(NbtOps.INSTANCE, WorldState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow()).getOrThrow().windDay();
        ((CompoundTag) saved).remove("wind_shift"); // a world from before milestone 3
        helper.assertTrue(shifted - WorldState.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().windDay() >= 12.5, "the wind's clock after reload");
        helper.succeed();
    }

    private static void temperature(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBiome(Biomes.PLAINS);
        BlockPos ground = helper.absolutePos(BlockPos.ZERO).atY(level.getSeaLevel());
        BlockPos here = helper.absolutePos(BlockPos.ZERO);
        double summer = Climate.temperature(level, here, 36).total();
        double winter = Climate.temperature(level, here, 84).total();
        helper.assertTrue(winter < 0 && summer > 20, "plains should freeze in winter and be warm in summer, got " + winter + " and " + summer);
        helper.assertTrue(Climate.temperature(level, here, 0).total() > 0, "a new world must not start frozen");
        helper.assertTrue(Climate.temperature(level, here, 36.25).total() > Climate.temperature(level, here, 36.75).total(), "noon must be warmer than midnight");
        helper.assertTrue(Climate.temperature(level, ground.above(100), 36).altitude() < Climate.temperature(level, ground, 36).altitude(), "high ground must be colder");
        helper.succeed();
    }

    private static void switches(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos here = helper.absolutePos(BlockPos.ZERO);
        WorldState state = new WorldState();
        helper.assertTrue(state.wind(level).strength() > 0, "wind should blow by default");
        helper.assertTrue(Climate.temperature(level, here, 84).season() < 0, "winter should be cold by default");
        for (Part part : Part.values()) {
            boolean usual = AeolianConfig.enabled(part);
            AeolianConfig.toggle(part).set(false);
            try {
                if (part == Part.WIND) helper.assertValueEqual(state.wind(level), Wind.CALM, "wind when switched off");
                if (part == Part.SEASONS) helper.assertValueEqual(Climate.temperature(level, here, 84).season(), 0.0, "season effect when switched off");
                Climate.temperature(level, here, 84);
                state.wind(level);
            } finally {
                AeolianConfig.toggle(part).set(usual);
            }
        }
        helper.succeed();
    }

    /** Places a block the way a player does, so all placement events fire. */
    private static void place(GameTestHelper helper, Item item, BlockPos pos) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        helper.placeAt(player, player.getMainHandItem(), pos.below(), Direction.UP);
        helper.assertBlockPresent(Block.byItem(item), pos);
    }

    private static void placedBlocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos natural = new BlockPos(1, 1, 1);
        BlockPos placed = new BlockPos(3, 2, 3);
        helper.setBlock(natural, Blocks.SAND);
        helper.setBlock(placed.below(), Blocks.STONE);
        place(helper, Items.SAND, placed);
        helper.assertTrue(PlacedBlocks.isBuilt(level, helper.absolutePos(placed)), "sand placed by a player should be tracked");
        helper.assertFalse(PlacedBlocks.isBuilt(level, helper.absolutePos(natural)), "natural sand should not be tracked");
        helper.assertFalse(PlacedBlocks.isBuilt(level, helper.absolutePos(placed.below())), "a neighbour should not be tracked");

        BlockPos sapling = new BlockPos(5, 2, 5);
        helper.setBlock(sapling.below(), Blocks.DIRT);
        place(helper, Items.OAK_SAPLING, sapling);
        helper.assertFalse(PlacedBlocks.isBuilt(level, helper.absolutePos(sapling)), "a planted tree should stay natural");

        FakePlayerFactory.getMinecraft(level).gameMode.destroyBlock(helper.absolutePos(placed));
        helper.setBlock(placed, Blocks.SAND);
        helper.assertFalse(PlacedBlocks.isBuilt(level, helper.absolutePos(placed)), "breaking a block should forget it");
        helper.succeed();
    }

    private static void fallingBlock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos start = new BlockPos(2, 5, 2);
        BlockPos end = new BlockPos(2, 1, 2);
        helper.setBlock(end.below(), Blocks.STONE);
        place(helper, Items.SAND, start);
        helper.assertTrue(PlacedBlocks.isBuilt(level, helper.absolutePos(start)), "placed sand should be tracked before it falls");
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.SAND, end);
            helper.assertTrue(PlacedBlocks.isBuilt(level, helper.absolutePos(end)), "sand should still be tracked where it landed");
            helper.setBlock(start, Blocks.STONE);
            helper.assertFalse(PlacedBlocks.isBuilt(level, helper.absolutePos(start)), "the old spot should be forgotten");
        });
    }

    private static void pistons(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos piston = new BlockPos(1, 2, 2);
        BlockPos near = piston.east();
        BlockPos far = near.east();
        helper.setBlock(near.below(), Blocks.STONE);
        helper.setBlock(piston, Blocks.STICKY_PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
        place(helper, Items.OAK_PLANKS, near);
        helper.assertTrue(PlacedBlocks.isBuilt(level, helper.absolutePos(near)), "planks should be tracked");
        helper.setBlock(piston.below(), Blocks.REDSTONE_BLOCK);
        helper.runAfterDelay(10, () -> {
            helper.assertBlockPresent(Blocks.OAK_PLANKS, far);
            helper.assertTrue(PlacedBlocks.isBuilt(level, helper.absolutePos(far)), "pushed planks should still be tracked");
            helper.setBlock(piston.below(), Blocks.AIR);
        });
        helper.runAfterDelay(20, () -> {
            helper.assertBlockPresent(Blocks.OAK_PLANKS, near);
            helper.assertTrue(PlacedBlocks.isBuilt(level, helper.absolutePos(near)), "pulled planks should still be tracked");
            helper.setBlock(far, Blocks.STONE);
            helper.assertFalse(PlacedBlocks.isBuilt(level, helper.absolutePos(far)), "the spot they left should be forgotten");
            helper.succeed();
        });
    }

    private static void structures(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos wall = helper.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(wall, Blocks.SANDSTONE.defaultBlockState());
        helper.assertFalse(PlacedBlocks.isBuilt(level, wall), "sandstone outside a structure should be natural");

        insideStructure(helper, wall, () -> {
            helper.assertTrue(PlacedBlocks.isBuilt(level, wall), "a block inside a structure piece should count as built");
            helper.assertFalse(PlacedBlocks.isPlaced(level, wall), "but not as placed by a player");
            helper.assertFalse(PlacedBlocks.isBuilt(level, wall.above()), "air is never built");
        });
        helper.succeed();
    }

    public static void insideStructure(GameTestHelper helper, BlockPos wall, Runnable test) {
        insideStructure(helper, wall, BuiltinStructures.DESERT_PYRAMID, test);
    }

    /** Runs this while the test world believes that this structure, with the size of a desert pyramid, stands around the given block. */
    public static void insideStructure(GameTestHelper helper, BlockPos wall, ResourceKey<Structure> kind, Runnable test) {
        ServerLevel level = helper.getLevel();
        Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValueOrThrow(kind);
        StructurePiece piece = new DesertPyramidPiece(RandomSource.create(0), wall.getX(), wall.getZ());
        piece.move(0, wall.getY() - piece.getBoundingBox().minY(), 0);
        LevelChunk chunk = level.getChunkAt(wall);
        ChunkPos chunkPos = chunk.getPos();
        chunk.setStartForStructure(structure, new StructureStart(structure, chunkPos, 0, new PiecesContainer(List.of(piece))));
        chunk.addReferenceForStructure(structure, chunkPos.pack());
        try {
            test.run();
        } finally {
            chunk.setStartForStructure(structure, StructureStart.INVALID_START);
        }
    }

    private static void chunkSaving(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos placed = new BlockPos(2, 2, 2);
        helper.setBlock(placed.below(), Blocks.STONE);
        place(helper, Items.DIRT, placed);
        LevelChunk chunk = level.getChunkAt(helper.absolutePos(placed));
        double lastDay = chunk.getData(ChunkData.LAST_DAY); // 0 before its first visit
        chunk.setData(ChunkData.LAST_DAY, 17.5);
        chunk.setData(ChunkData.SAND_DEBT, 123.5);
        DriftedSand.add(chunk, 3, 5, 200);
        chunk.getData(ChunkData.SAND_AGE).moved(3, 5, 40);
        chunk.getData(ChunkData.SAND_AGE).regrownUntil = 41.5;
        CompoundTag saved = SerializableChunkData.copyOf(level, chunk).write();
        // Other tests share this chunk.
        chunk.setData(ChunkData.LAST_DAY, lastDay);
        chunk.removeData(ChunkData.SAND_DEBT);
        chunk.removeData(ChunkData.DRIFTED);
        chunk.removeData(ChunkData.SAND_AGE);

        ProtoChunk read = SerializableChunkData.parse(level, PalettedContainerFactory.create(level.registryAccess()), saved)
                .read(level, level.getPoiManager(), level.getChunkSource().chunkMap.storageInfo(), chunk.getPos());
        LevelChunk loaded = ((ImposterProtoChunk) read).getWrapped();
        helper.assertValueEqual(loaded.getData(ChunkData.LAST_DAY), 17.5, "last simulated day after reload");
        helper.assertValueEqual(loaded.getData(ChunkData.SAND_DEBT), 123.5, "work the wind still owes after reload");
        helper.assertValueEqual(DriftedSand.get(loaded, 3, 5), 200, "blown sand after reload");
        helper.assertValueEqual(loaded.getData(ChunkData.SAND_AGE).stillDays(3, 5, 50), 10.0, "days since the sand moved after reload");
        helper.assertValueEqual(loaded.getData(ChunkData.SAND_AGE).stillDays(4, 5, 50), Double.POSITIVE_INFINITY, "sand that never moved after reload");
        helper.assertValueEqual(loaded.getData(ChunkData.SAND_AGE).regrownUntil, 41.5, "regrowth after reload");
        var before = saved.getCompoundOrEmpty("neoforge:attachments").get("aeolian:placed");
        var after = SerializableChunkData.copyOf(level, loaded).write().getCompoundOrEmpty("neoforge:attachments").get("aeolian:placed");
        helper.assertTrue(before != null, "placed blocks should be saved");
        helper.assertValueEqual(after, before, "placed blocks after reload");
        helper.succeed();
    }

    private static void newDay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WorldState state = WorldState.get(level.getServer());
        LevelChunk chunk = level.getChunkAt(helper.absolutePos(BlockPos.ZERO));
        double[] before = new double[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chunk.getData(ChunkData.LAST_DAY) > 0, "waiting for the first visit"))
                .thenExecute(() -> before[0] = state.calendarDay())
                .thenExecute(() -> level.getServer().clockManager().addTicks(level.dimensionType().defaultClock().orElseThrow(), 3 * 24000))
                .thenIdle(1)
                .thenWaitUntil(() -> {
                    helper.assertTrue(chunk.getData(ChunkData.LAST_DAY) >= before[0] + 3, "the chunk should be three days further");
                    SeasonGameTests.assertCalendarShown(helper);
                    helper.assertValueEqual(AeolianServer.scheduler().stats().pending(), 0, "waiting jobs");
                })
                .thenSucceed();
    }

    private static void commands(GameTestHelper helper) {
        List<String> answers = new ArrayList<>();
        CommandSource listener = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                answers.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        ServerLevel level = helper.getLevel();
        BlockPos here = helper.absolutePos(BlockPos.ZERO);
        CommandSourceStack source = level.getServer().createCommandSourceStack().withSource(listener).withLevel(level).withPosition(here.getCenter());
        Map<String, String> expected = new LinkedHashMap<>();
        expected.put("wind set 0 0", "No wind here.");
        expected.put("simulate 10", "There is no wind here.");
        expected.put("wind set 270 0.8", "Wind blows to the east (270 degrees), strength 0.80, fixed by command");
        expected.put("wind set natural", "Wind blows to the ");
        expected.put("wind get", "Wind blows to the ");
        expected.put("season set winter 5", "winter, day 5 of 24");
        expected.put("season set spring", "spring, day 1 of 24");
        expected.put("season get", "spring, day 1 of 24");
        expected.put("simulate 3", "3 of 3 sweeps (");
        expected.put("markbuilt ~ ~-1 ~ ~1 ~-1 ~", "Marked ");
        expected.put("markbuilt ~-8 ~ ~-8 ~8 ~200 ~8", "limit is 32768");
        expected.put("debug built", "A player is required");
        expected.put("debug thirst 5", "A player is required");
        expected.put("debug heightmap", "Surface from y ");
        expected.put("debug temperature", " degrees C = biome ");
        expected.put("debug built ~ ~-1 ~", " is ");
        expected.put("debug stability", " never falls.");
        expected.put("debug air", "The air is bad here.");
        expected.put("perf", "Aeolian: average ");
        expected.forEach((command, answer) -> {
            answers.clear();
            level.getServer().getCommands().performPrefixedCommand(source, "aeolian " + command);
            Aeolian.LOGGER.info("/aeolian {} -> {}", command, answers);
            helper.assertTrue(answers.size() == 1 && answers.getFirst().contains(answer), "/aeolian " + command + " answered " + answers);
        });
        FakePlayer player = FakePlayerFactory.getMinecraft(level);
        BlockPos block = helper.absolutePos(new BlockPos(2, 1, 2));
        level.setBlockAndUpdate(block, Blocks.SANDSTONE.defaultBlockState());
        PlacedBlocks.markAll(level, block, block);
        player.snapTo(block.getX() + 0.5, block.getY() + 3, block.getZ() + 0.5, 0, 90);
        answers.clear();
        level.getServer().getCommands().performPrefixedCommand(source.withEntity(player), "aeolian debug built");
        helper.assertValueEqual(answers, List.of("Sandstone is built (placed by a player)"), "answer when looking straight down");
        helper.succeed();
    }

    private static void changedSettings(GameTestHelper helper) {
        // The test server itself has changed a few, see onStarted.
        List<String> before = AeolianConfig.changedSettings();
        helper.assertTrue(before.containsAll(List.of("modules.snow = false (default true)", "presets.normal.caves.chance = 1.0 (default 0.25)")), "changed settings of the test server: " + before);
        AeolianConfig.DAYS_PER_SEASON.set(30);
        AeolianConfig.preset().winter.set(-40.0);
        try {
            List<String> added = new ArrayList<>(AeolianConfig.changedSettings());
            added.removeAll(before);
            helper.assertValueEqual(List.copyOf(new TreeSet<>(added)), List.of("daysPerSeason = 30 (default 24)", "presets.normal.temperature.winter = -40.0 (default -24.0)"), "changed settings");
        } finally {
            AeolianConfig.DAYS_PER_SEASON.set(24);
            AeolianConfig.preset().winter.set(-24.0);
        }
        helper.succeed();
    }
}
