package dev.aeolian.caves;

import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.core.AeolianServer;
import dev.aeolian.core.PlacedBlocks;
import dev.aeolian.earlygame.FellingGameTests;
import dev.aeolian.gametest.TestPlayer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Halls cut into a block of stone. The chance of a collapse is 1 on the test server, see AeolianGameTests. */
public final class CaveGameTests {
    public static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();
    /** The ceiling of the halls is this high above the floor of the plate, and the room below it is 4 high. */
    private static final int CEILING = 5;
    /** The hall ends this many blocks from its middle. */
    private static final int HALL = 9;
    /** Warning, fall and some time to land. */
    private static final int OVER = 90;

    static {
        inHall("ceilings_hold_near_walls_pillars_and_beams", CaveGameTests::supports);
        inHall("a_ceiling_falls_when_its_pillar_is_gone", CaveGameTests::pillar);
        inHall("a_post_put_up_in_time_saves_the_ceiling", CaveGameTests::savedInTime);
        inHall("large_caves_are_safe_except_for_their_ceiling", CaveGameTests::mining);
        inHall("a_collapse_has_a_limit", CaveGameTests::limit);
        inHall("built_ceilings_never_fall", CaveGameTests::built);
        inHall("a_beam_holds_until_its_post_goes", CaveGameTests::beam);
        inHall("explosions_bring_ceilings_down", CaveGameTests::explosion);
        inHall("nothing_falls_in_creative_or_with_the_module_off", CaveGameTests::exceptions);
        inHall("falling_rock_hurts", CaveGameTests::hurts);
        inHall("many_broken_blocks_are_one_check", CaveGameTests::merged);
        inHall("wide_and_deep_ceilings_are_riskier", CaveGameTests::chance);
        inTunnel("air_is_bad_far_from_open_caves", CaveGameTests::distance);
        inTunnel("bad_air_creeps_up_and_hurts", CaveGameTests::exposure);
        inTunnel("candles_go_out_in_bad_air", CaveGameTests::candles);
        inTunnel("a_caged_bird_warns_and_recovers", CaveGameTests::cage);
        inTunnel("a_parrot_falls_off_the_shoulder", CaveGameTests::parrot);
        inTunnel("a_parrot_passes_out_however_late_it_comes", CaveGameTests::lateParrot);
        inTunnel("animals_pass_out_in_bad_air", CaveGameTests::animals);
        inTunnel("a_lead_drags_out_who_has_passed_out", CaveGameTests::dragged);
    }

    private CaveGameTests() {}

    // --- collapses

    private static void inHall(String name, BiConsumer<GameTestHelper, BlockPos> test) {
        TESTS.put(name, helper -> FellingGameTests.onPlate(helper, (h, foot) -> {
            hall(h.getLevel(), foot, HALL);
            test.accept(h, foot);
        }));
    }

    /** A hall with a pillar in the middle that holds its ceiling, for tests of other ways to break it. */
    public static void withPillar(GameTestHelper helper, BiConsumer<GameTestHelper, BlockPos> test) {
        FellingGameTests.onPlate(helper, (h, foot) -> {
            hall(h.getLevel(), foot, HALL);
            pillar(h.getLevel(), foot, 0, 0);
            test.accept(h, foot);
        });
    }

    public static void assertCollapsed(GameTestHelper helper, BlockPos foot) {
        helper.runAfterDelay(OVER, () -> {
            int holes = holes(helper.getLevel(), foot, HALL);
            helper.assertTrue(holes > 30, "the ceiling should come down, but only " + holes + " blocks did");
            helper.succeed();
        });
    }

    private static void hall(ServerLevel level, BlockPos foot, int size) {
        fill(level, foot.offset(-size - 4, 0, -size - 4), foot.offset(size + 4, CEILING + 3, size + 4), Blocks.STONE.defaultBlockState());
        fill(level, foot.offset(-size, 1, -size), foot.offset(size, CEILING - 1, size), Blocks.AIR.defaultBlockState());
    }

    private static void fill(ServerLevel level, BlockPos from, BlockPos to, BlockState state) {
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static void pillar(ServerLevel level, BlockPos foot, int x, int z) {
        fill(level, foot.offset(x, 1, z), foot.offset(x, CEILING - 1, z), Blocks.STONE.defaultBlockState());
    }

    private static BlockState beam(Direction.Axis axis) {
        return Caves.SUPPORT_BEAM.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    /** Two posts and a beam between them, along the x axis through the middle. */
    private static void frame(ServerLevel level, BlockPos foot, int half) {
        fill(level, foot.offset(-half, CEILING - 1, 0), foot.offset(half, CEILING - 1, 0), beam(Direction.Axis.X));
        for (int x : new int[] {-half, half}) fill(level, foot.offset(x, 1, 0), foot.offset(x, CEILING - 2, 0), beam(Direction.Axis.Y));
    }

    private static boolean holds(ServerLevel level, BlockPos foot, int x, int z) {
        BlockPos ceiling = foot.offset(x, CEILING, z);
        return new Stability(level, new BoundingBox(ceiling)).holds(ceiling);
    }

    private static int holes(ServerLevel level, BlockPos foot, int size) {
        return count(level, foot.offset(-size, CEILING, -size), foot.offset(size, CEILING, size), BlockState::isAir);
    }

    private static int count(ServerLevel level, BlockPos from, BlockPos to, Predicate<BlockState> what) {
        return (int) BlockPos.betweenClosedStream(from, to).filter(pos -> what.test(level.getBlockState(pos))).count();
    }

    /** Takes these blocks away and looks whether something starts to crack. */
    private static boolean mine(ServerLevel level, BlockPos... blocks) {
        Map<BlockPos, BlockState> gone = new HashMap<>();
        for (BlockPos pos : blocks) {
            gone.put(pos, level.getBlockState(pos));
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        return Collapse.check(level, gone, null, 0);
    }

    private static TestPlayer miner(GameTestHelper helper, BlockPos at) {
        TestPlayer player = new TestPlayer(helper);
        player.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        return player;
    }

    private static void supports(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(holds(level, foot, HALL - 3, 0), "4 blocks from a wall is near enough");
        helper.assertFalse(holds(level, foot, HALL - 4, 0), "5 blocks are too far");

        fill(level, foot.offset(0, 3, 0), foot.offset(0, 4, 0), Blocks.STONE.defaultBlockState());
        helper.assertFalse(holds(level, foot, 1, 0), "a bump in the ceiling supports nothing");
        pillar(level, foot, 0, 0);
        helper.assertTrue(holds(level, foot, 4, -4) && !holds(level, foot, 5, 0), "a pillar should hold 4 blocks around it");
        fill(level, foot.offset(0, 1, 0), foot.offset(0, 4, 0), Blocks.AIR.defaultBlockState());

        fill(level, foot.offset(0, 1, 0), foot.offset(0, 4, 0), beam(Direction.Axis.Y));
        helper.assertTrue(holds(level, foot, 4, 0), "a single post is a pillar");
        level.setBlock(foot.above(1), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.assertFalse(holds(level, foot, 4, 0), "a post must stand on something");
        fill(level, foot.offset(0, 1, 0), foot.offset(0, 4, 0), Blocks.AIR.defaultBlockState());

        frame(level, foot, 4);
        helper.assertTrue(holds(level, foot, 0, 4) && holds(level, foot, 1, 4) && holds(level, foot, 5, 4), "a beam should hold 4 blocks around all of it");
        helper.assertFalse(holds(level, foot, 0, 5), "but no more");
        level.setBlock(foot.offset(4, 1, 0), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.assertFalse(holds(level, foot, 1, 4), "a beam needs both ends");
        helper.assertTrue(holds(level, foot, 0, 4), "the post that is left should still hold 4 blocks around it");
        fill(level, foot.offset(-4, 1, 0), foot.offset(4, 4, 0), Blocks.AIR.defaultBlockState());
        frame(level, foot, 5);
        helper.assertFalse(holds(level, foot, 0, 4), "a beam can be too long");
        level.setBlock(foot.offset(0, 3, 0), beam(Direction.Axis.Y), Block.UPDATE_CLIENTS);
        fill(level, foot.offset(0, 1, 0), foot.offset(0, 2, 0), beam(Direction.Axis.Y));
        helper.assertTrue(holds(level, foot, 0, 4), "unless there is another post in the middle");
        fill(level, foot.offset(-5, 1, 0), foot.offset(5, 4, 0), Blocks.AIR.defaultBlockState());

        fill(level, foot.offset(2, 1, 0), foot.offset(2, 4, 0), beam(Direction.Axis.Y));
        fill(level, foot.offset(3, 4, 0), foot.offset(HALL, 4, 0), beam(Direction.Axis.X));
        helper.assertTrue(holds(level, foot, 5, 3), "a beam may lie between the side of a post and a wall");
        helper.succeed();
    }

    private static void pillar(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        pillar(level, foot, 0, 0);
        BlockPos from = foot.offset(-HALL, 1, -HALL);
        BlockPos to = foot.offset(HALL, CEILING, HALL);
        TestPlayer player = miner(helper, foot.offset(1, 1, 0));
        BlockPos broken = foot.above(2);
        player.gameMode.destroyBlock(broken);
        int rock = count(level, from, to, state -> !state.isAir());
        helper.runAfterDelay(20, () -> {
            helper.assertValueEqual(holes(level, foot, HALL), 0, "blocks that fell before the warning was over");
            helper.assertTrue(player.messages.contains("aeolian.cave.cracking"), "the player should be told why");
        });
        helper.runAfterDelay(OVER, () -> {
            // Everything the pillar held, except for right above it: a piece of the pillar still hangs there.
            helper.assertValueEqual(holes(level, foot, HALL), 9 * 9 - 1, "missing blocks of the ceiling");
            helper.assertValueEqual(count(level, from, to, state -> !state.isAir()), rock, "rock before and after");
            helper.assertTrue(count(level, from, to.below(), state -> state.is(Blocks.COBBLESTONE)) >= 9 * 9 - 1, "it should lie on the floor as rubble");
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(from, to), item -> item.getItem().is(Blocks.STONE.asItem())).isEmpty(), "no stone should drop as items");
            helper.succeed();
        });
    }

    private static void savedInTime(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        pillar(level, foot, 0, 0);
        helper.assertTrue(mine(level, foot.above(2)), "the ceiling should crack");
        helper.runAfterDelay(10, () -> level.setBlock(foot.above(2), Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_CLIENTS));
        helper.runAfterDelay(OVER, () -> {
            helper.assertValueEqual(holes(level, foot, HALL), 0, "missing blocks of the ceiling");
            helper.succeed();
        });
    }

    private static void mining(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        helper.assertFalse(mine(level, foot), "digging into the floor should be safe");
        for (int y = 1; y < CEILING; y++) helper.assertFalse(mine(level, foot.offset(HALL + 1, y, 0)), "digging into a wall should be safe, at height " + y);
        helper.assertFalse(mine(level, foot.offset(HALL, CEILING, 0)), "digging into a ceiling that holds should be safe");
        helper.assertTrue(mine(level, foot.above(CEILING)), "digging into a loose ceiling should not");
        helper.runAfterDelay(OVER, () -> {
            // The hole itself, one block higher up, and the ceiling around it.
            helper.assertValueEqual(holes(level, foot, HALL), 2 + AeolianConfig.preset().collapseLocal.get() - 1, "missing blocks of the ceiling");
            helper.assertTrue(level.isEmptyBlock(foot.above(CEILING + 1)), "the rock above the hole should have come down");
            helper.succeed();
        });
    }

    private static void limit(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        hall(level, foot, 16);
        List<BlockPos> pillars = new ArrayList<>();
        for (int x : new int[] {-5, 5}) for (int z : new int[] {-5, 5}) {
            pillar(level, foot, x, z);
            for (int y = 1; y < CEILING; y++) pillars.add(foot.offset(x, y, z));
        }
        helper.assertTrue(mine(level, pillars.toArray(BlockPos[]::new)), "the ceiling should crack");
        helper.runAfterDelay(OVER, () -> {
            helper.assertValueEqual(holes(level, foot, 16), AeolianConfig.preset().collapseLargest.get(), "missing blocks of the ceiling");
            helper.succeed();
        });
    }

    private static void built(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        pillar(level, foot, 0, 0);
        PlacedBlocks.markAll(level, foot.offset(-HALL, CEILING, -HALL), foot.offset(HALL, CEILING, HALL));
        helper.assertFalse(mine(level, foot.above(1), foot.above(2), foot.above(3), foot.above(4)), "a ceiling that a player built should stay");
        helper.succeed();
    }

    private static void beam(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        frame(level, foot, 4);
        TestPlayer player = miner(helper, foot.offset(4, 1, 1));
        level.setBlock(foot.offset(0, 1, 1), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        player.gameMode.destroyBlock(foot.offset(0, 1, 1));
        helper.runAfterDelay(OVER, () -> {
            helper.assertValueEqual(holes(level, foot, HALL), 0, "missing blocks while the beam holds");
            player.gameMode.destroyBlock(foot.offset(4, 1, 0));
        });
        helper.runAfterDelay(2 * OVER, () -> {
            // The other post holds everything up to the middle, and the walls hold what is farther out than 5. What lies right on the beam stays there.
            helper.assertValueEqual(holes(level, foot, HALL), 5 * 9 - 4, "missing blocks of the ceiling");
            helper.assertValueEqual(count(level, foot.offset(-4, CEILING - 1, 0), foot.offset(4, CEILING - 1, 0), state -> state.is(Caves.SUPPORT_BEAM)), 9, "blocks of the beam");
            helper.succeed();
        });
    }

    private static void explosion(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        pillar(level, foot, 0, 0);
        level.explode(null, foot.getX() + 1.5, foot.getY() + 2.5, foot.getZ() + 0.5, 2, Level.ExplosionInteraction.TNT);
        assertCollapsed(helper, foot);
    }

    private static void exceptions(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        pillar(level, foot, 0, 0);
        TestPlayer player = miner(helper, foot.offset(1, 1, 0));
        player.setGameMode(GameType.CREATIVE);
        player.gameMode.destroyBlock(foot.above(2));
        AeolianConfig.toggle(Part.CAVES).set(false);
        try {
            Collapse.disturb(level, Map.of(foot.above(2), Blocks.STONE.defaultBlockState()), null);
        } finally {
            AeolianConfig.toggle(Part.CAVES).set(true);
        }
        helper.runAfterDelay(OVER, () -> {
            helper.assertValueEqual(holes(level, foot, HALL), 0, "missing blocks of the ceiling");
            helper.succeed();
        });
    }

    private static void hurts(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        pillar(level, foot, 0, 0);
        Pig pig = EntityType.PIG.create(level, EntitySpawnReason.COMMAND);
        pig.snapTo(foot.getX() + 3.5, foot.getY() + 1, foot.getZ() + 0.5);
        pig.setNoAi(true);
        level.addFreshEntity(pig);
        helper.assertTrue(mine(level, foot.above(2)), "the ceiling should crack");
        helper.runAfterDelay(OVER, () -> {
            helper.assertTrue(pig.getHealth() < pig.getMaxHealth(), "the pig should be hurt");
            pig.discard();
            helper.succeed();
        });
    }

    private static void merged(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        int before = AeolianServer.scheduler().stats().pending();
        for (int i = 0; i < 1000; i++) Collapse.disturb(level, Map.of(foot.offset(i % 10, 0, 0), Blocks.STONE.defaultBlockState()), null);
        int more = AeolianServer.scheduler().stats().pending() - before;
        helper.assertTrue(more <= 2, "1000 blocks should not be " + more + " jobs");
        helper.succeed();
    }

    private static void chance(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        AeolianConfig.Preset preset = AeolianConfig.preset();
        BlockPos near = foot.offset(HALL - 4, CEILING, 0);
        BlockPos middle = foot.above(CEILING);
        Stability stability = new Stability(level, BoundingBox.fromCorners(near, middle));
        double usual = preset.collapseChance.get();
        preset.collapseChance.set(0.25);
        try {
            double depth = 4 * preset.collapsePerDepth.get();
            assertNear(helper, Collapse.chance(level, stability, near), 0.25 + preset.collapsePerSpan.get() + depth, "chance 5 blocks from a wall");
            assertNear(helper, Collapse.chance(level, stability, middle), 0.25 + 6 * preset.collapsePerSpan.get() + depth, "chance 10 blocks from a wall");
            helper.assertTrue(Collapse.describe(level, foot.above(1)).contains("is loose. The nearest support is 10 blocks away"), Collapse.describe(level, foot.above(1)));
            helper.assertTrue(Collapse.describe(level, foot.offset(HALL, 1, 0)).contains("holds. Its support is 1 blocks away"), Collapse.describe(level, foot.offset(HALL, 1, 0)));
        } finally {
            preset.collapseChance.set(usual);
        }
        helper.succeed();
    }

    private static void assertNear(GameTestHelper helper, double value, double expected, String what) {
        helper.assertTrue(Math.abs(value - expected) < 1e-6, what + " should be " + expected + " but is " + value);
    }

    // --- bad air

    /** Below zero, but not much, so a shaft to the top is short. */
    private static final int DEEP = -20;
    /** From the open cave the tunnel first runs along x, then along z. */
    private static final int TUNNEL_X = 22;
    private static final int TUNNEL_Z = 20;

    /** In solid rock, a cave of 1,125 blocks and a tunnel with a dead end. The test gets the end of the tunnel, where the air is bad. */
    private static void inTunnel(String name, BiConsumer<GameTestHelper, BlockPos> test) {
        TESTS.put(name, helper -> FellingGameTests.onPlate(helper, (h, plate) -> {
            ServerLevel level = h.getLevel();
            BlockPos foot = plate.atY(DEEP);
            BlockState air = Blocks.AIR.defaultBlockState();
            fill(level, foot.offset(-24, -2, -24), foot.offset(24, 8, 24), Blocks.STONE.defaultBlockState());
            fill(level, foot.offset(-20, 0, -7), foot.offset(-6, 4, 7), air);
            fill(level, foot.offset(-5, 0, 0), foot.offset(TUNNEL_X, 1, 0), air);
            fill(level, foot.offset(TUNNEL_X, 0, 0), foot.offset(TUNNEL_X, 1, TUNNEL_Z), air);
            test.accept(h, foot.offset(TUNNEL_X, 0, TUNNEL_Z));
        }));
    }

    private static BlockPos cave(BlockPos end) {
        return end.offset(-TUNNEL_X - 12, 0, -TUNNEL_Z);
    }

    /** Lets fresh air into the end of the tunnel. */
    private static void digShaft(ServerLevel level, BlockPos end) {
        fill(level, end.offset(-1, 9, -1), end.offset(1, -DEEP + 2, 1), Blocks.STONE.defaultBlockState());
        fill(level, end.above(2), end.above(-DEEP), Blocks.AIR.defaultBlockState());
    }

    private static void distance(GameTestHelper helper, BlockPos end) {
        ServerLevel level = helper.getLevel();
        int reach = AeolianConfig.preset().airReach.get();
        helper.assertTrue(Air.isBad(level, end), "the air at the end of a long tunnel should be bad");
        helper.assertFalse(Air.isBad(level, cave(end)), "the air in a large cave should be good");
        helper.assertFalse(Air.isBad(level, end.offset(-TUNNEL_X, 0, -TUNNEL_Z)), "the air near a large cave should be good");
        int whole = Air.distance(level, end, 1000, null);
        helper.assertTrue(whole > reach && whole < TUNNEL_X + TUNNEL_Z + 25, "way to fresh air: " + whole);

        digShaft(level, end);
        helper.assertValueEqual(Air.distance(level, end, reach, null), -DEEP, "way up the shaft");
        level.setBlock(end.above(10), Blocks.OAK_TRAPDOOR.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.assertFalse(Air.isBad(level, end), "air should pass a trapdoor");
        level.setBlock(end.above(10), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.assertTrue(Air.isBad(level, end), "a closed shaft should not help");
        level.setBlock(end.offset(-TUNNEL_X, 0, -TUNNEL_Z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(end.offset(-TUNNEL_X, 1, -TUNNEL_Z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        helper.assertValueEqual(Air.distance(level, end, 1000, null), Air.FAR, "way out of a closed tunnel");
        helper.assertValueEqual(Air.distance(level, end.atY(150), reach, null), 0, "way to fresh air above ground");
        helper.succeed();
    }

    /** Breathes until this is so. Returns the seconds, or -1. */
    private static int secondsUntil(TestPlayer player, Predicate<TestPlayer> what) {
        for (int second = 1; second < 1000; second++) {
            player.tickCount += 20;
            Air.breathe(player);
            if (what.test(player)) return second;
        }
        return -1;
    }

    private static void exposure(GameTestHelper helper, BlockPos end) {
        AeolianConfig.Preset preset = AeolianConfig.preset();
        TestPlayer player = miner(helper, end);
        double whole = preset.airMinutes.get() * 60;
        int dims = secondsUntil(player, p -> Air.dimness(p) > 0);
        helper.assertTrue(Math.abs(dims - whole * preset.airDims.get()) <= 2, "seconds until the view gets dim: " + dims);
        helper.assertTrue(player.messages.contains("aeolian.air.bad"), "the player should be told why");
        int slow = dims + secondsUntil(player, p -> p.getAttributeValue(Attributes.MOVEMENT_SPEED) < 0.09);
        helper.assertTrue(Math.abs(slow - whole * preset.airSlows.get()) <= 2, "seconds until the player gets slower: " + slow);
        helper.assertTrue(player.damage == 0 && player.heals() > 0, "it should not hurt yet");
        int hurts = slow + secondsUntil(player, p -> p.damage > 0);
        helper.assertTrue(hurts >= whole - 1 && hurts <= whole + preset.airDamageSeconds.get() + 1, "seconds until it hurts: " + hurts);
        helper.assertValueEqual(player.heals(), 0F, "nobody should heal on their own in bad air");

        BlockPos fresh = cave(end);
        player.snapTo(fresh.getX() + 0.5, fresh.getY(), fresh.getZ() + 0.5);
        int better = secondsUntil(player, p -> Air.exposure(p) == 0);
        helper.assertTrue(Math.abs(better - preset.airRecoverSeconds.get()) <= 1, "seconds to recover: " + better);
        helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.09, "the player should walk normally again");
        helper.succeed();
    }

    private static void candles(GameTestHelper helper, BlockPos end) {
        ServerLevel level = helper.getLevel();
        BlockState lit = Blocks.CANDLE.defaultBlockState().setValue(AbstractCandleBlock.LIT, true);
        BlockPos fresh = cave(end);
        level.setBlock(end.north(2), lit, Block.UPDATE_CLIENTS);
        level.setBlock(fresh.north(2), lit, Block.UPDATE_CLIENTS);
        TestPlayer player = miner(helper, end);
        int seconds = secondsUntil(player, p -> !level.getBlockState(end.north(2)).getValue(AbstractCandleBlock.LIT));
        helper.assertTrue(seconds > 0 && level.getBlockState(end.north(2)).is(Blocks.CANDLE), "the candle should go out and stay there, after " + seconds);
        player.snapTo(fresh.getX() + 0.5, fresh.getY(), fresh.getZ() + 0.5);
        secondsUntil(player, p -> false);
        helper.assertTrue(level.getBlockState(fresh.north(2)).getValue(AbstractCandleBlock.LIT), "a candle in fresh air should burn on");
        helper.succeed();
    }

    private static void cage(GameTestHelper helper, BlockPos end) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = miner(helper, end.north(2));
        Chicken chicken = EntityType.CHICKEN.create(level, EntitySpawnReason.COMMAND);
        chicken.snapTo(end.getX() + 0.5, end.getY(), end.getZ() - 0.5);
        chicken.setCustomName(Component.literal("Tweety"));
        chicken.removeFreeWill();
        level.addFreshEntity(chicken);
        player.hold(Caves.CAGE_ITEM, 2).interactOn(chicken, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(chicken.isRemoved(), "the chicken should be in the cage");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "empty cages left");
        int slot = 0;
        while (!Air.isCagedBird(player.getInventory().getItem(slot))) slot++;
        player.setItemInHand(InteractionHand.MAIN_HAND, player.getInventory().removeItemNoUpdate(slot));
        player.click(end.below());
        helper.assertTrue(level.getBlockState(end).is(Caves.CAGE), "the cage should stand there");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the cage should have left the hand");

        int wait = AeolianConfig.preset().birdSeconds.get() * 20 + 5;
        helper.startSequence().thenIdle(wait).thenExecute(() -> {
            helper.assertTrue(level.getBlockState(end).getValue(CageBlock.FAINTED), "the bird should pass out in bad air");
            digShaft(level, end.north());
        }).thenIdle(wait).thenExecute(() -> {
            helper.assertFalse(level.getBlockState(end).getValue(CageBlock.FAINTED), "the bird should wake up in fresh air");
            player.gameMode.destroyBlock(end);
        }).thenIdle(2).thenExecute(() -> {
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(end).inflate(2));
            helper.assertTrue(drops.size() == 1 && Air.isCagedBird(drops.getFirst().getItem()), "the cage should drop with its bird, not " + drops);
            ItemStack cage = drops.getFirst().getItem().copy();
            helper.assertValueEqual(cage.get(DataComponents.ENTITY_DATA).type(), EntityType.CHICKEN, "bird in the cage");
            drops.getFirst().discard();
            player.setItemInHand(InteractionHand.MAIN_HAND, cage);
            player.click(end.below());
            player.click(end);
            List<Chicken> free = level.getEntitiesOfClass(Chicken.class, new AABB(end).inflate(3));
            helper.assertTrue(free.size() == 1 && free.getFirst().getCustomName().getString().equals("Tweety"), "the same chicken should come out, not " + free);
            helper.assertTrue(level.getBlockEntity(end) instanceof CageBlockEntity left && left.isEmpty(), "the cage should be empty now");
            free.getFirst().discard();
        }).thenSucceed();
    }

    private static void parrot(GameTestHelper helper, BlockPos end) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = miner(helper, end);
        // The game looks up owners among the players of the level.
        level.addFreshEntity(player);
        player.setOnGround(true);
        Parrot parrot = EntityType.PARROT.create(level, EntitySpawnReason.COMMAND);
        parrot.snapTo(player.position());
        parrot.tame(player);
        level.addFreshEntity(parrot);
        helper.assertTrue(parrot.setEntityOnShoulder(player), "the parrot should sit on the shoulder");
        helper.runAfterDelay(30, () -> {
            int seconds = secondsUntil(player, p -> p.getShoulderEntityLeft().isEmpty());
            double expected = AeolianConfig.preset().airMinutes.get() * 60 * AeolianConfig.preset().airBird.get();
            helper.assertTrue(Math.abs(seconds - expected) <= 1, "seconds until the parrot passes out: " + seconds);
            helper.assertTrue(player.messages.contains("aeolian.air.bird") && Air.dimness(player) == 0, "it should warn before the player feels anything");
            Parrot fallen = only(helper, end);
            helper.assertTrue(fallen.hasPose(Pose.SLEEPING), "it should lie on the ground");
            player.hold(Blocks.AIR).interactOn(fallen, InteractionHand.MAIN_HAND, Vec3.ZERO);
            helper.assertTrue(fallen.isRemoved() && !player.getShoulderEntityLeft().isEmpty(), "an empty hand should pick it up");
            secondsUntil(player, p -> Air.dimness(p) > 0);
            helper.assertFalse(player.getShoulderEntityLeft().isEmpty(), "it should stay there on the way out");
        });
        helper.runAfterDelay(60, () -> {
            BlockPos fresh = cave(end);
            player.snapTo(fresh.getX() + 0.5, fresh.getY(), fresh.getZ() + 0.5);
            secondsUntil(player, p -> Air.exposure(p) == 0);
            Air.breathe(player);
            helper.assertFalse(player.getShoulderEntityLeft().isEmpty(), "it should recover on the shoulder");
            player.snapTo(end.getX() + 0.5, end.getY(), end.getZ() + 0.5);
            int seconds = secondsUntil(player, p -> p.getShoulderEntityLeft().isEmpty());
            helper.assertTrue(seconds > 5 && only(helper, end).hasPose(Pose.SLEEPING), "it should pass out again, after " + seconds);
            digShaft(level, end);
        });
        helper.runAfterDelay(90, () -> {
            Parrot awake = only(helper, end);
            helper.assertTrue(!awake.hasPose(Pose.SLEEPING), "it should wake up in fresh air");
            awake.discard();
            player.discard();
            helper.succeed();
        });
    }

    /** Its owner has been down here for a while, and rock or bad air knocks it off the shoulder. */
    private static void lateParrot(GameTestHelper helper, BlockPos end) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = miner(helper, end);
        level.addFreshEntity(player);
        player.setOnGround(true);
        player.setData(Air.EXPOSURE, 0.75);
        Parrot parrot = EntityType.PARROT.create(level, EntitySpawnReason.COMMAND);
        parrot.snapTo(player.position());
        parrot.tame(player);
        level.addFreshEntity(parrot);
        helper.assertTrue(parrot.setEntityOnShoulder(player), "the parrot should sit on the shoulder");
        helper.runAfterDelay(30, () -> {
            Air.breathe(player);
            helper.assertTrue(only(helper, end).hasPose(Pose.SLEEPING), "it should pass out");
            helper.assertTrue(player.messages.contains("aeolian.air.bird"), "the player should be told");
        });
        // Picked up, it stays out, also when it falls off again.
        helper.runAfterDelay(60, () -> {
            player.hold(Blocks.AIR).interactOn(only(helper, end), InteractionHand.MAIN_HAND, Vec3.ZERO);
            Air.breathe(player);
            helper.assertFalse(player.getShoulderEntityLeft().isEmpty(), "its owner should be able to carry it out");
        });
        helper.runAfterDelay(90, () -> {
            player.fallDistance = 1;
            player.handleShoulderEntities();
            player.fallDistance = 0;
        });
        helper.runAfterDelay(95, () -> {
            helper.assertTrue(only(helper, end).hasPose(Pose.SLEEPING), "it should still be out when it falls off again");
            only(helper, end).discard();
            player.discard();
            helper.succeed();
        });
    }

    private static <T extends Mob> T put(ServerLevel level, EntityType<T> type, BlockPos pos, double exposure) {
        T mob = type.create(level, EntitySpawnReason.COMMAND);
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        if (exposure > 0) mob.setData(Air.EXPOSURE, exposure);
        level.addFreshEntity(mob);
        return mob;
    }

    private static void animals(GameTestHelper helper, BlockPos end) {
        ServerLevel level = helper.getLevel();
        AeolianConfig.Preset preset = AeolianConfig.preset();
        // They keep their own will, so nobody may walk out.
        fill(level, end.north(5), end.north(5).above(), Blocks.STONE.defaultBlockState());
        BlockPos fresh = cave(end);
        double tired = preset.airSlows.get();
        Chicken chicken = put(level, EntityType.CHICKEN, end, 0);
        Pig pig = put(level, EntityType.PIG, end.north(1), tired - 0.02);
        Pig outside = put(level, EntityType.PIG, fresh, tired - 0.02);
        SkeletonHorse dead = put(level, EntityType.SKELETON_HORSE, end.north(3), tired);
        pig.setSprinting(true);
        Vec3[] lay = new Vec3[1];
        int bird = (int) (preset.airMinutes.get() * 60 * preset.airBird.get());
        helper.startSequence().thenIdle((bird - 2) * 20).thenExecute(() -> {
            helper.assertFalse(chicken.hasPose(Pose.SLEEPING), "the chicken should still be awake");
            helper.assertTrue(pig.hasPose(Pose.SLEEPING) && !pig.isSprinting(), "the pig should have passed out");
            helper.assertTrue(pig.getBbWidth() > 0.8 && pig.getBbHeight() > 0.8, "a pig on the ground should be easy to click, not " + pig.getBoundingBox());
            helper.assertFalse(outside.hasPose(Pose.SLEEPING), "fresh air should harm nobody");
            helper.assertFalse(dead.hasPose(Pose.SLEEPING), "the dead don't breathe");
            lay[0] = pig.position();
            pig.hurtServer(level, level.damageSources().generic(), 1);
        }).thenIdle(100).thenExecute(() -> {
            helper.assertTrue(chicken.hasPose(Pose.SLEEPING), "the chicken should have passed out");
            helper.assertTrue(chicken.onGround(), "the chicken should lie on the ground");
            helper.assertTrue(pig.position().distanceTo(lay[0]) < 0.1, "a pig that passed out should not run away");
            helper.assertValueEqual(pig.getHealth(), pig.getMaxHealth() - 1, "bad air should not kill animals");
            digShaft(level, end);
        }).thenIdle(60).thenExecute(() -> {
            helper.assertFalse(chicken.hasPose(Pose.SLEEPING), "the chicken should be up again soon");
        }).thenIdle((int) (tired * preset.airRecoverSeconds.get() * 20)).thenExecute(() -> {
            helper.assertFalse(pig.hasPose(Pose.SLEEPING), "the pig should be up again");
            for (Mob mob : List.of(chicken, pig, outside, dead)) mob.discard();
        }).thenSucceed();
    }

    private static void dragged(GameTestHelper helper, BlockPos end) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = miner(helper, end.north(9));
        level.addFreshEntity(player);
        Pig pig = put(level, EntityType.PIG, end, AeolianConfig.preset().airSlows.get());
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            helper.assertTrue(pig.hasPose(Pose.SLEEPING), "the pig should have passed out");
            pig.setLeashedTo(player, true);
        }).thenIdle(80).thenExecute(() -> {
            double moved = end.getZ() + 0.5 - pig.getZ();
            helper.assertTrue(pig.hasPose(Pose.SLEEPING) && moved > 1.5, "the lead should pull it along, but it moved " + moved);
            pig.discard();
            player.discard();
        }).thenSucceed();
    }

    private static Parrot only(GameTestHelper helper, BlockPos at) {
        List<Parrot> parrots = helper.getLevel().getEntitiesOfClass(Parrot.class, new AABB(at).inflate(6, 30, 6));
        helper.assertValueEqual(parrots.size(), 1, "parrots");
        return parrots.getFirst();
    }
}
