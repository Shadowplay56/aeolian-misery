package dev.aeolian.earlygame;

import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.PlacedBlocks;
import dev.aeolian.gametest.TestPlayer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;

/** Trees grown by the game itself, each on its own dirt plate far from the other tests. */
public final class FellingGameTests {
    public static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();
    private static final int GROUND = 150;
    private static final int RADIUS = 24;
    private static final int HEIGHT = 45;
    private static int spots;

    static {
        tree("oak", TreeFeatures.OAK, 1);
        tree("fancy_oak", TreeFeatures.FANCY_OAK, 1);
        tree("birch", TreeFeatures.BIRCH, 1);
        tree("spruce", TreeFeatures.SPRUCE, 1);
        tree("acacia", TreeFeatures.ACACIA, 1);
        tree("cherry", TreeFeatures.CHERRY, 1);
        tree("jungle", TreeFeatures.JUNGLE_TREE, 1);
        tree("mangrove", TreeFeatures.MANGROVE, 1);
        tree("dark_oak", TreeFeatures.DARK_OAK, 4);
        tree("mega_spruce", TreeFeatures.MEGA_SPRUCE, 4);
        tree("mega_jungle", TreeFeatures.MEGA_JUNGLE_TREE, 4);
        TESTS.put("a_tree_falls_only_once", helper -> onPlate(helper, FellingGameTests::once));
        TESTS.put("a_neighbouring_tree_stays", helper -> onPlate(helper, FellingGameTests::neighbour));
        TESTS.put("a_stump_stays", helper -> onPlate(helper, FellingGameTests::stump));
        TESTS.put("a_log_house_is_not_felled", helper -> onPlate(helper, FellingGameTests::logHouse));
        TESTS.put("a_falling_tree_hurts_what_it_hits", helper -> onPlate(helper, FellingGameTests::hurts));
        TESTS.put("a_falling_tree_survives_saving", helper -> onPlate(helper, FellingGameTests::saving));
        TESTS.put("trees_only_fall_in_survival_with_the_module_on", helper -> onPlate(helper, FellingGameTests::exceptions));
    }

    private FellingGameTests() {}

    public static void onPlate(GameTestHelper helper, BiConsumer<GameTestHelper, BlockPos> test) {
        ServerLevel level = helper.getLevel();
        BlockPos foot = new BlockPos(16000 + 96 * spots++, GROUND, 32000);
        ChunkPos middle = ChunkPos.containing(foot);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setChunkForced(middle.x() + x, middle.z() + z, true);
        // The test server runs through its ticks faster than new land is made, so this waits here. Entities need two more chunks on each side.
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) level.getChunk(middle.x() + x, middle.z() + z);
        helper.startSequence().thenWaitUntil(() -> {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                helper.assertTrue(level.isPositionEntityTicking(foot.offset(x * 16, 0, z * 16)), "waiting for chunks");
            }
        }).thenExecute(() -> {
            for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-RADIUS, -1, -RADIUS), foot.offset(RADIUS, -1, RADIUS))) {
                level.setBlock(pos, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            test.accept(helper, foot);
        });
    }

    public static void grow(GameTestHelper helper, ResourceKey<ConfiguredFeature<?, ?>> kind, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        ConfiguredFeature<?, ?> feature = level.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE).getValueOrThrow(kind);
        for (int seed = 1; seed < 50; seed++) {
            if (feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), foot)) return;
        }
        helper.fail("no " + kind.identifier() + " would grow");
    }

    private static AABB around(BlockPos foot) {
        return AABB.encapsulatingFullBlocks(foot.offset(-RADIUS, -1, -RADIUS), foot.offset(RADIUS, HEIGHT, RADIUS));
    }

    public static List<BlockPos> logs(ServerLevel level, BlockPos foot) {
        List<BlockPos> logs = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-RADIUS, 0, -RADIUS), foot.offset(RADIUS, HEIGHT, RADIUS))) {
            if (level.getBlockState(pos).is(BlockTags.LOGS)) logs.add(pos.immutable());
        }
        return logs;
    }

    private static int droppedLogs(ServerLevel level, BlockPos foot) {
        // Tall trees reach over the edge of the plate.
        return level.getEntitiesOfClass(ItemEntity.class, around(foot).inflate(20, 0, 20).expandTowards(0, -300, 0)).stream().map(ItemEntity::getItem).filter(stack -> stack.is(ItemTags.LOGS)).mapToInt(stack -> stack.getCount()).sum();
    }

    public static TestPlayer lumberjack(GameTestHelper helper, BlockPos foot) {
        TestPlayer player = new TestPlayer(helper).hold(Items.DIAMOND_AXE);
        player.snapTo(foot.getX() - 1.5, foot.getY(), foot.getZ() + 0.5);
        return player;
    }

    /** With all tests at once, the cut itself waits a few ticks in the queue. */
    public static void waitUntilDown(GameTestHelper helper, BlockPos foot, Runnable then) {
        helper.startSequence().thenIdle(20).thenWaitUntil(() -> helper.assertTrue(helper.getLevel().getEntitiesOfClass(FallingTree.class, around(foot)).isEmpty(), "still falling"))
                .thenExecute(then).thenSucceed();
    }

    /** Cuts through the lowest logs of the trunk. Everything above must come down, no more and no less than was there. */
    private static void tree(String name, ResourceKey<ConfiguredFeature<?, ?>> kind, int trunk) {
        TESTS.put("felling_" + name, helper -> onPlate(helper, (h, foot) -> {
            ServerLevel level = h.getLevel();
            grow(h, kind, foot);
            List<BlockPos> logs = logs(level, foot);
            int bottom = logs.stream().mapToInt(BlockPos::getY).min().orElseThrow();
            List<BlockPos> lowest = logs.stream().filter(pos -> pos.getY() == bottom).toList();
            h.assertValueEqual(lowest.size(), trunk, "logs at the bottom");
            TestPlayer player = lumberjack(h, foot);
            for (int i = 0; i < trunk; i++) {
                BlockPos log = lowest.get(i);
                h.runAfterDelay(5L * i, () -> {
                    h.assertTrue(level.getEntitiesOfClass(FallingTree.class, around(foot)).isEmpty(), "must not fall before the trunk is cut through");
                    h.assertTrue(player.gameMode.destroyBlock(log), "the axe should cut the log");
                });
            }
            h.runAfterDelay(5L * trunk, () -> waitUntilDown(h, foot, () -> {
                h.assertValueEqual(logs(level, foot).size(), 0, "logs left standing");
                h.assertValueEqual(droppedLogs(level, foot), logs.size(), "logs dropped by a tree of " + logs.size());
                h.assertValueEqual(player.getMainHandItem().getDamageValue(), logs.size(), "wear of the axe");
            }));
        }));
    }

    /** On a slow server several cuts wait in the queue, and when it is their turn the whole trunk is already cut through. */
    private static void once(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        grow(helper, TreeFeatures.MEGA_JUNGLE_TREE, foot);
        List<BlockPos> logs = logs(level, foot);
        TestPlayer player = lumberjack(helper, foot);
        logs.stream().filter(pos -> pos.getY() == foot.getY()).forEach(player.gameMode::destroyBlock);
        waitUntilDown(helper, foot, () -> {
            helper.assertValueEqual(droppedLogs(level, foot), logs.size(), "logs dropped by a tree of " + logs.size());
            helper.assertValueEqual(player.getMainHandItem().getDamageValue(), logs.size(), "wear of the axe");
        });
    }

    private static void neighbour(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        BlockPos other = foot.offset(1, 0, 1);
        for (int y = 0; y < 5; y++) {
            level.setBlockAndUpdate(foot.above(y), Blocks.OAK_LOG.defaultBlockState());
            level.setBlockAndUpdate(other.above(y), Blocks.OAK_LOG.defaultBlockState());
        }
        for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-1, 4, -1), other.offset(1, 5, 1))) {
            if (level.isEmptyBlock(pos)) level.setBlockAndUpdate(pos, Blocks.OAK_LEAVES.defaultBlockState());
        }
        helper.runAfterDelay(20, () -> {
            lumberjack(helper, foot).gameMode.destroyBlock(foot.above());
            waitUntilDown(helper, foot, () -> {
                for (int y = 0; y < 5; y++) helper.assertTrue(level.getBlockState(other.above(y)).is(Blocks.OAK_LOG), "the other tree should stand, log " + y);
                helper.assertValueEqual(logs(level, foot).size(), 6, "logs left: the other tree and the stump");
            });
        });
    }

    private static void stump(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        grow(helper, TreeFeatures.SPRUCE, foot);
        int all = logs(level, foot).size();
        lumberjack(helper, foot).gameMode.destroyBlock(foot.above(3));
        waitUntilDown(helper, foot, () -> {
            helper.assertValueEqual(logs(level, foot), List.of(foot, foot.above(), foot.above(2)), "logs of the stump");
            helper.assertValueEqual(droppedLogs(level, foot), all - 3, "logs dropped");
        });
    }

    private static void logHouse(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        for (int y = 0; y < 4; y++) for (int x = 0; x < 5; x++) level.setBlockAndUpdate(foot.offset(x, y, 0), Blocks.OAK_LOG.defaultBlockState());
        PlacedBlocks.markAll(level, foot, foot.offset(4, 3, 0));
        // A natural crown right on top of the wall.
        for (BlockPos pos : BlockPos.betweenClosed(foot.offset(0, 4, -1), foot.offset(4, 5, 1))) level.setBlockAndUpdate(pos, Blocks.OAK_LEAVES.defaultBlockState());
        TestPlayer player = lumberjack(helper, foot);
        for (int x = 0; x < 4; x++) player.gameMode.destroyBlock(foot.offset(x, 0, 0));
        waitUntilDown(helper, foot, () -> helper.assertValueEqual(logs(level, foot).size(), 16, "logs of the house"));
    }

    private static void hurts(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        grow(helper, TreeFeatures.OAK, foot);
        List<Cow> cows = new ArrayList<>();
        for (int x : new int[] {3, -3}) {
            Cow cow = EntityType.COW.create(level, EntitySpawnReason.COMMAND);
            cow.setNoAi(true);
            cow.snapTo(foot.getX() + 0.5 + x, foot.getY(), foot.getZ() + 0.5);
            level.addFreshEntity(cow);
            cows.add(cow);
        }
        lumberjack(helper, foot).gameMode.destroyBlock(foot);
        waitUntilDown(helper, foot, () -> {
            helper.assertTrue(cows.get(0).getHealth() <= 0, "the cow behind the tree should be hit, health " + cows.get(0).getHealth());
            helper.assertValueEqual(cows.get(1).getHealth(), cows.get(1).getMaxHealth(), "health of the cow on the player's side");
        });
    }

    private static void saving(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        grow(helper, TreeFeatures.FANCY_OAK, foot);
        int all = logs(level, foot).size();
        lumberjack(helper, foot).gameMode.destroyBlock(foot);
        int[] reloads = {0};
        // Unload and load it again every few ticks, from the first blocks it takes to the last items it drops.
        for (int tick = 1; tick < 60; tick += 3) helper.runAfterDelay(tick, () -> {
            for (FallingTree tree : level.getEntitiesOfClass(FallingTree.class, around(foot))) {
                TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
                helper.assertTrue(tree.save(saved), "a falling tree must be saved");
                tree.discard();
                level.addFreshEntity(EntityType.create(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved.buildResult()), level, EntitySpawnReason.LOAD).orElseThrow());
                reloads[0]++;
            }
        });
        waitUntilDown(helper, foot, () -> {
            helper.assertTrue(reloads[0] > 5, "should have been reloaded a few times, was " + reloads[0]);
            helper.assertValueEqual(logs(level, foot).size(), 0, "logs left standing");
            helper.assertValueEqual(droppedLogs(level, foot), all, "logs dropped");
        });
    }

    private static void exceptions(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        grow(helper, TreeFeatures.OAK, foot);
        int all = logs(level, foot).size();
        AeolianConfig.toggle(AeolianConfig.Part.EARLYGAME).set(false);
        try {
            lumberjack(helper, foot).gameMode.destroyBlock(foot);
        } finally {
            AeolianConfig.toggle(AeolianConfig.Part.EARLYGAME).set(true);
        }
        TestPlayer creative = lumberjack(helper, foot);
        creative.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        creative.gameMode.destroyBlock(foot.above());
        waitUntilDown(helper, foot, () -> helper.assertValueEqual(logs(level, foot).size(), all - 2, "logs left standing"));
    }
}
