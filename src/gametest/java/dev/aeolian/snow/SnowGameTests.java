package dev.aeolian.snow;

import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.core.PlacedBlocks;
import dev.aeolian.earlygame.EarlyGame;
import dev.aeolian.earlygame.FellingGameTests;
import dev.aeolian.gametest.AeolianGameTests;
import dev.aeolian.gametest.TestPlayer;
import dev.aeolian.seasons.SeasonGameTests;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;

/** Snow and ice on the high, cold plates of the felling tests. The module is off for all other tests, so whatever needs it happens within one tick. */
public final class SnowGameTests {
    public static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();
    private static final double MIDSUMMER = 36;
    private static final double MIDWINTER = 84;
    private static final int EDGE = 24;

    static {
        onPlate("snow_covers_plants_and_gives_them_back", SnowGameTests::plants);
        onPlate("only_fallen_snow_melts", SnowGameTests::builtSnow);
        onPlate("drifting_snow_piles_up_and_none_is_lost", SnowGameTests::drifts);
        onPlate("shovelling_uncovers_the_plant", SnowGameTests::shovel);
        onPlate("flat_roofs_break_unless_supported", SnowGameTests::flatRoofs);
        onPlate("steep_roofs_shed_their_snow", SnowGameTests::steepRoof);
        onPlate("villagers_clear_their_village", SnowGameTests::village);
        onPlate("ice_grows_from_the_shore", SnowGameTests::ice);
        onPlate("thin_ice_breaks_under_runners_and_riders", SnowGameTests::thinIce);
        onPlate("rain_turns_to_snow_in_the_cold", SnowGameTests::precipitation);
        onPlate("grass_survives_below_snow", SnowGameTests::grass);
        onPlate("evergreens_turn_white_and_can_be_felled", SnowGameTests::evergreen);
        onPlate("avalanches_sweep_away_and_bury", SnowGameTests::avalanche);
        onPlate("snowballs_runners_and_explosions_set_off_avalanches", SnowGameTests::triggers);
        onPlate("snow_in_the_shade_melts_last", SnowGameTests::shade);
        TESTS.put("snow_cover_survives_saving", SnowGameTests::saving);
    }

    private SnowGameTests() {}

    private static void onPlate(String name, BiConsumer<GameTestHelper, BlockPos> test) {
        TESTS.put(name, helper -> FellingGameTests.onPlate(helper, test));
    }

    private static void visit(ServerLevel level, BlockPos foot, double from, double to) {
        SeasonGameTests.eachChunk(foot, pos -> {
            Snow.Visit visit = new Snow.Visit(level, level.getChunk(pos.x(), pos.z()), from, to);
            while (!visit.step()) {}
        });
    }

    /** Lets it snow on this day of the year, in the short visits of loaded chunks. */
    private static void snowfall(ServerLevel level, BlockPos foot, double day, double days) {
        level.setRainLevel(1);
        try {
            for (double at = day; at < day + days; at += 0.05) visit(level, foot, at, at + 0.05);
        } finally {
            level.setRainLevel(0);
        }
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static void fill(ServerLevel level, BlockPos from, BlockPos to, Block block) {
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) set(level, pos, block.defaultBlockState());
    }

    private static int depth(ServerLevel level, BlockPos pos) {
        return Snow.depth(level, pos);
    }

    /** Everything on the plate, for comparing before and after. */
    private static Map<BlockPos, BlockState> look(ServerLevel level, BlockPos foot) {
        Map<BlockPos, BlockState> seen = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-EDGE, -1, -EDGE), foot.offset(EDGE, 8, EDGE))) seen.put(pos.immutable(), level.getBlockState(pos));
        return seen;
    }

    private static int total(ServerLevel level, BlockPos foot, int chunks) {
        SnowField field = new SnowField(level);
        ChunkPos middle = ChunkPos.containing(foot);
        int sum = 0;
        for (int x = middle.getMinBlockX() - 16 * chunks; x <= middle.getMaxBlockX() + 16 * chunks; x++) {
            for (int z = middle.getMinBlockZ() - 16 * chunks; z <= middle.getMaxBlockZ() + 16 * chunks; z++) sum += field.column(x, z).layers;
        }
        return sum;
    }

    private static void plants(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        fill(level, foot.offset(-EDGE, -1, -EDGE), foot.offset(EDGE, -1, EDGE), Blocks.GRASS_BLOCK);
        BlockState[] plants = {Blocks.SHORT_GRASS.defaultBlockState(), Blocks.POPPY.defaultBlockState(), Blocks.OAK_SAPLING.defaultBlockState(), Blocks.LEAF_LITTER.defaultBlockState(), Blocks.FERN.defaultBlockState()};
        SplittableRandom random = new SplittableRandom(4);
        for (int i = 0; i < 400; i++) set(level, foot.offset(random.nextInt(-20, 21), 0, random.nextInt(-20, 21)), plants[i % plants.length]);
        BlockPos tall = foot.offset(9, 0, 9);
        DoublePlantBlock.placeAt(level, Blocks.TALL_GRASS.defaultBlockState(), tall, Block.UPDATE_CLIENTS);
        BlockPos rock = foot.offset(-8, 0, 4);
        set(level, rock, EarlyGame.LOOSE_ROCK.get().defaultBlockState());
        BlockPos branch = foot.offset(-10, 1, -10);
        set(level, branch, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        Map<BlockPos, BlockState> before = look(level, foot);

        withoutWind(() -> visit(level, foot, MIDWINTER - 20, MIDWINTER));
        helper.assertValueEqual(depth(level, branch), 8, "layers below a low branch");
        int deep = depth(level, foot);
        helper.assertTrue(deep >= 8 && deep <= 16, "layers of snow in midwinter: " + deep);
        int covered = 0;
        for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) if (depth(level, foot.offset(x, 0, z)) > 0) covered++;
        helper.assertTrue(covered == 41 * 41 - 1, "all ground but one spot should be covered, not " + covered + " columns");
        helper.assertTrue(level.getBlockState(rock).is(EarlyGame.LOOSE_ROCK), "a loose rock should keep its hole in the snow");
        helper.assertTrue(level.getBlockState(foot.below()).getValue(net.minecraft.world.level.block.SnowyBlock.SNOWY), "grass below snow should have white sides");
        helper.assertTrue(level.getBlockState(tall).is(Blocks.SNOW_BLOCK), "tall grass should be buried");

        visit(level, foot, MIDWINTER, MIDWINTER + 48);
        Map<BlockPos, BlockState> after = look(level, foot);
        before.forEach((pos, state) -> helper.assertValueEqual(after.get(pos), state, "block at " + pos.subtract(foot) + " in summer"));

        // A torch keeps a place free, also from snow that is already there.
        visit(level, foot, MIDWINTER - 20, MIDWINTER);
        level.setBlockAndUpdate(foot.offset(-8, 1, 4), Blocks.TORCH.defaultBlockState());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(level.getBrightness(LightLayer.BLOCK, rock.offset(2, 1, 1)) >= 10, "waiting for light")).thenExecute(() -> {
            for (int i = 0; i < 3; i++) visit(level, foot, MIDWINTER, MIDWINTER);
            helper.assertValueEqual(depth(level, rock.offset(2, 0, 1)), 0, "snow three blocks from a torch");
            helper.assertTrue(depth(level, rock.offset(-6, 0, 3)) > 0, "snow nine blocks from a torch should stay");
            helper.succeed();
        });
    }

    private static void builtSnow(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        BlockPos igloo = foot.offset(5, 0, 5);
        BlockPos own = foot.offset(-5, 0, 5);
        fill(level, igloo, igloo.offset(2, 2, 2), Blocks.SNOW_BLOCK);
        set(level, own, Blocks.SNOW_BLOCK.defaultBlockState());
        set(level, own.offset(1, 0, 0), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3));
        PlacedBlocks.markAll(level, own, own.offset(1, 0, 0));
        BlockPos game = foot.offset(-9, 0, -9); // a layer the game itself put there
        set(level, game, Blocks.SNOW.defaultBlockState());

        visit(level, foot, MIDWINTER - 20, MIDWINTER);
        helper.assertTrue(depth(level, igloo) > 4 && depth(level, own) > 4 && depth(level, game) > 4, "it should snow on top of all of them");
        visit(level, foot, MIDWINTER, MIDWINTER + 48);
        for (BlockPos pos : BlockPos.betweenClosed(igloo, igloo.offset(2, 2, 2))) helper.assertTrue(level.getBlockState(pos).is(Blocks.SNOW_BLOCK), "the igloo should stand in summer");
        helper.assertTrue(level.getBlockState(igloo.above(3)).isAir(), "but without the snow on its roof");
        helper.assertTrue(level.getBlockState(own).is(Blocks.SNOW_BLOCK), "a snow block of a player should stay");
        helper.assertValueEqual(level.getBlockState(own.offset(1, 0, 0)), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3), "layers a player placed");
        helper.assertTrue(level.getBlockState(game).isAir(), "snow the game put down should melt");
        helper.succeed();
    }

    private static void drifts(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        fill(level, foot.offset(-4, 0, -4), foot.offset(4, 3, 4), Blocks.STONE);
        visit(level, foot, MIDWINTER - 8, MIDWINTER);
        int before = total(level, foot, 2);
        int moved;
        try {
            AeolianConfig.toggle(Part.SNOW).set(true);
            moved = Snow.simulate(level, ChunkPos.containing(foot), 2, 15);
        } finally {
            AeolianConfig.toggle(Part.SNOW).set(false);
        }
        helper.assertTrue(moved > 5000, "the wind should move the snow about, not " + moved + " times");
        helper.assertValueEqual(total(level, foot, 2), before, "layers after 15 sweeps");
        int deepest = 0;
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) if (Math.max(Math.abs(x), Math.abs(z)) > 4) deepest = Math.max(deepest, depth(level, foot.offset(x, 0, z)));
        helper.assertTrue(deepest >= 12, "behind the house the snow should be deep, not only " + deepest);
        // The same in the small steps of the game. No snow falls and none melts within a moment.
        for (int i = 0; i < 40; i++) {
            SnowField field = new SnowField(level);
            var solver = new dev.aeolian.drift.DriftSolver(field, new SplittableRandom(i), 1, 0, dev.aeolian.drift.DriftSolver.Material.SNOW);
            SplittableRandom random = new SplittableRandom(i);
            for (int poll = 0; poll < 50; poll++) solver.poll(foot.getX() + random.nextInt(-14, 15), foot.getZ() + random.nextInt(-14, 15));
        }
        int after = total(level, foot, 5);
        helper.assertTrue(after >= before, "layers after polling the real world: " + after + ", before " + before);
        helper.succeed();
    }

    private static void shovel(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        set(level, foot, Blocks.SHORT_GRASS.defaultBlockState());
        visit(level, foot, MIDWINTER - 3, MIDWINTER);
        helper.assertTrue(level.getBlockState(foot).is(Blocks.SNOW), "a few layers of snow on the grass");
        TestPlayer player = new TestPlayer(helper).hold(net.minecraft.world.item.Items.WOODEN_SHOVEL);
        player.snapTo(foot.getX() + 2.5, foot.getY(), foot.getZ() + 0.5);
        player.gameMode.destroyBlock(foot);
        helper.succeedWhen(() -> helper.assertTrue(level.getBlockState(foot).is(Blocks.SHORT_GRASS), "the grass should be back once the snow is shovelled away"));
    }

    /** Walls of stone 4 high around a floor of 11 by 11, and a flat roof of planks. */
    private static void house(ServerLevel level, BlockPos middle) {
        fill(level, middle.offset(-6, 0, -6), middle.offset(6, 3, 6), Blocks.STONE);
        fill(level, middle.offset(-5, 0, -5), middle.offset(5, 3, 5), Blocks.AIR);
        fill(level, middle.offset(-6, 4, -6), middle.offset(6, 4, 6), Blocks.OAK_PLANKS);
    }

    private static int hole(ServerLevel level, BlockPos middle) {
        int missing = 0;
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-6, 4, -6), middle.offset(6, 4, 6))) if (level.getBlockState(pos).isAir()) missing++;
        return missing;
    }

    private static void load(ServerLevel level, BlockPos middle, int layers) {
        SnowField field = new SnowField(level);
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) field.set(field.column(middle.getX() + x, middle.getZ() + z), layers);
    }

    private static void flatRoofs(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        BlockPos weak = foot.offset(-12, 0, -12);
        BlockPos post = foot.offset(12, 0, -12);
        BlockPos light = foot.offset(-12, 0, 12);
        BlockPos natural = foot.offset(12, 0, 12);
        for (BlockPos house : new BlockPos[] {weak, post, light, natural}) house(level, house);
        fill(level, post, post.above(3), Blocks.OAK_FENCE);
        for (BlockPos house : new BlockPos[] {weak, post, light}) PlacedBlocks.markAll(level, house.offset(-6, 0, -6), house.offset(6, 4, 6));
        for (BlockPos house : new BlockPos[] {post, natural}) load(level, house, 9);
        // Uneven, as the wind leaves it: one spot is too much and takes along what creaks around it.
        load(level, weak, 6);
        SnowField field = new SnowField(level);
        field.set(field.column(weak.getX() + 1, weak.getZ()), 9);
        field.set(field.column(weak.getX() - 2, weak.getZ() - 2), 4);
        load(level, light, 5);
        withoutWind(() -> visit(level, foot, MIDWINTER - 0.001, MIDWINTER));
        helper.assertValueEqual(hole(level, weak), 0, "roof blocks missing before the warning is over");
        helper.runAfterDelay((long) (AeolianConfig.preset().roofSeconds.get() * 20) + 10, () -> {
            helper.assertValueEqual(hole(level, weak), 24, "roof blocks that fell, more than three blocks from any wall and all but one with six layers");
            helper.assertTrue(depth(level, weak) >= 5, "the snow should lie on the floor now, not " + depth(level, weak) + " layers");
            helper.assertValueEqual(hole(level, post), 0, "roof blocks missing above a post");
            helper.assertValueEqual(hole(level, light), 0, "roof blocks missing below five layers");
            helper.assertValueEqual(hole(level, natural), 0, "blocks missing from a roof nobody built");
            helper.succeed();
        });
    }

    private static void steepRoof(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        // A ridge along z, with four steps of stairs down to both sides. The eaves are at x = -5 and 5.
        for (int step = 0; step < 4; step++) {
            for (int z = -4; z <= 4; z++) {
                set(level, foot.offset(-4 + step, 3 + step, z), Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
                set(level, foot.offset(4 - step, 3 + step, z), Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
            }
        }
        for (int z = -4; z <= 4; z++) set(level, foot.offset(0, 6, z), Blocks.OAK_SLAB.defaultBlockState());
        try {
            AeolianConfig.toggle(Part.SNOW).set(true);
            AeolianConfig.toggle(Part.WIND).set(false);
            snowfall(level, foot, MIDWINTER, 0.6);
        } finally {
            AeolianConfig.toggle(Part.SNOW).set(false);
            AeolianConfig.toggle(Part.WIND).set(true);
        }
        double eaves = 0;
        double open = 0;
        for (int z = -4; z <= 4; z++) {
            eaves += (depth(level, foot.offset(-5, 0, z)) + depth(level, foot.offset(5, 0, z))) / 18.0;
            open += (depth(level, foot.offset(-18, 0, z)) + depth(level, foot.offset(18, 0, z))) / 18.0;
            for (int x = -4; x <= 4; x++) helper.assertValueEqual(depth(level, foot.offset(x, 0, z)), 0, "snow on a roof of stairs and slabs");
        }
        helper.assertTrue(open > 5 && open < 9, "0.6 days of snowfall should give about 7 layers in the open, not " + open);
        helper.assertTrue(eaves > open + 5, "snow should heap up below the eaves: " + eaves + " layers there, " + open + " in the open");
        helper.succeed();
    }

    private static void village(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        Villager villager = EntityType.VILLAGER.create(level, EntitySpawnReason.COMMAND);
        villager.snapTo(foot.getX() + 20.5, foot.getY(), foot.getZ() + 0.5);
        villager.setNoAi(true);
        level.addFreshEntity(villager);
        BlockPos corner = foot.offset(1, -1, 1);
        // In the middle of the village. Snow from outside drifts in at its edge.
        BlockPos path = corner.offset(9, 0, 9);
        AeolianGameTests.insideStructure(helper, corner, BuiltinStructures.VILLAGE_PLAINS, () -> {
            visit(level, foot, MIDWINTER - 20, MIDWINTER);
            double average = 0;
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) average += depth(level, path.offset(x, 0, z)) / 81.0;
            helper.assertTrue(average > 1 && average < 5.5, "a village after a long winter should have some snow, not " + average + " layers");
            helper.assertTrue(depth(level, foot.offset(-20, 0, -20)) >= 8, "outside the snow should be deep");
            SnowField field = new SnowField(level);
            field.set(field.column(path.getX(), path.getZ()), 6);
            // The wind may blow snow onto a path that has just been cleared, so it rests for this visit.
            double usual = AeolianConfig.SNOW_SWEEPS_PER_DAY.get();
            AeolianConfig.SNOW_SWEEPS_PER_DAY.set(0.0);
            visit(level, foot, MIDWINTER, MIDWINTER + 0.001);
            AeolianConfig.SNOW_SWEEPS_PER_DAY.set(usual);
            helper.assertValueEqual(depth(level, path), 1, "layers left once villagers have shovelled");
        });
        helper.succeed();
    }

    private static int thickness(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(Snow.THIN_ICE) ? state.getValue(ThinIceBlock.THICKNESS) : state.is(Blocks.ICE) ? 3 : 0;
    }

    private static void ice(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        int radius = 10;
        fill(level, foot.offset(-radius, -3, -radius), foot.offset(radius, -3, radius), Blocks.STONE);
        fill(level, foot.offset(-radius, -2, -radius), foot.offset(radius, -1, radius), Blocks.WATER);
        BlockPos shore = foot.offset(-radius, -1, 0);
        BlockPos middle = foot.below();
        BlockPos own = foot.offset(3, -1, 3);
        set(level, own, Blocks.ICE.defaultBlockState());
        PlacedBlocks.markAll(level, own, own);
        // Neither water plants nor things that float are a shore.
        BlockPos kelp = middle.south();
        set(level, kelp.below(), Blocks.KELP_PLANT.defaultBlockState());
        set(level, kelp, Blocks.KELP.defaultBlockState());
        ItemEntity stick = new ItemEntity(level, shore.getX() + 0.5, shore.getY() + 0.5, shore.getZ() + 0.5, new ItemStack(Items.STICK));
        level.addFreshEntity(stick);
        double cooling = AeolianConfig.preset().coolingPer100Blocks.get();
        try {
            // As if the plate lay in a valley.
            AeolianConfig.preset().coolingPer100Blocks.set(0.0);
            visit(level, foot, MIDWINTER - 20, 72);
            helper.assertValueEqual(thickness(level, shore), 0, "ice on the first day of winter");
            int[] first = new int[4];
            int[] last = new int[4];
            double before = 72;
            for (double day = 72; day <= 92; day += 0.5) {
                visit(level, foot, before, day);
                before = day;
                helper.assertTrue(thickness(level, shore) >= thickness(level, middle), "ice must not be thicker in the middle of a lake on day " + day);
                for (int step = 1; step < 4; step++) {
                    if (first[step] == 0 && thickness(level, shore) >= step) first[step] = (int) day;
                    if (last[step] == 0 && thickness(level, middle) >= step) last[step] = (int) day;
                }
            }
            for (int step = 1; step < 4; step++) helper.assertTrue(first[step] > 0 && last[step] > first[step] + 1, "thickness " + step + " at the shore on day " + first[step] + ", in the middle on day " + last[step]);
            helper.assertValueEqual(depth(level, middle), 0, "snow on ice");
            visit(level, foot, 92, 96 + 24);
            for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
                BlockPos pos = foot.offset(x, -1, z);
                helper.assertTrue(pos.equals(own) || pos.equals(kelp) || level.getBlockState(pos).is(Blocks.WATER), "the lake should be open in summer, but there is " + level.getBlockState(pos));
            }
            helper.assertTrue(level.getBlockState(own).is(Blocks.ICE), "ice a player placed should stay");
        } finally {
            stick.discard();
            AeolianConfig.preset().coolingPer100Blocks.set(cooling);
        }
        helper.succeed();
    }

    private static void thinIce(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        fill(level, foot.offset(-20, -2, -20), foot.offset(20, -2, 20), Blocks.STONE);
        BlockPos[] lakes = {foot.offset(-12, -1, -12), foot.offset(12, -1, -12), foot.offset(-12, -1, 12), foot.offset(12, -1, 12)};
        BlockState thin = Snow.THIN_ICE.get().defaultBlockState();
        for (int i = 0; i < lakes.length; i++) {
            for (BlockPos pos : BlockPos.betweenClosed(lakes[i].offset(-6, 0, -6), lakes[i].offset(6, 0, 6))) set(level, pos, thin.setValue(ThinIceBlock.THICKNESS, i < 2 ? 1 : 2));
        }
        TestPlayer player = new TestPlayer(helper);
        Consumer<BlockPos> step = pos -> level.getBlockState(pos).getBlock().stepOn(level, pos, level.getBlockState(pos), player);
        step.accept(lakes[0]);
        helper.assertValueEqual(level.getBlockState(lakes[0]), thin, "ice under someone who walks");
        player.setSprinting(true);
        step.accept(lakes[1]);
        step.accept(lakes[2]);
        helper.assertTrue(level.getBlockState(lakes[1]).getValue(ThinIceBlock.CRACKED) && level.getBlockState(lakes[1].offset(3, 0, 0)).getValue(ThinIceBlock.CRACKED), "a runner should see cracks run ahead first");
        helper.assertFalse(level.getBlockState(lakes[2]).getValue(ThinIceBlock.CRACKED), "thickness 2 should carry a runner");
        var horse = EntityType.HORSE.create(level, EntitySpawnReason.COMMAND);
        var rider = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        horse.snapTo(lakes[3].getCenter().add(0, 0.5, 0));
        rider.snapTo(horse.position());
        rider.startRiding(horse, true, false);
        level.getBlockState(lakes[3]).getBlock().stepOn(level, lakes[3], level.getBlockState(lakes[3]), horse);
        helper.assertTrue(level.getBlockState(lakes[3]).getValue(ThinIceBlock.CRACKED), "thickness 2 should crack under a rider");
        helper.runAfterDelay((long) (AeolianConfig.preset().iceBreakSeconds.get() * 20) + 5, () -> {
            helper.assertTrue(level.getBlockState(lakes[1]).is(Blocks.WATER) && level.getBlockState(lakes[3]).is(Blocks.WATER), "cracked ice should give way");
            helper.assertTrue(level.getBlockState(lakes[1].offset(6, 0, 6)).is(Snow.THIN_ICE), "but not the whole lake");
            // A jump comes down harder than a step.
            level.getBlockState(lakes[0]).getBlock().fallOn(level, level.getBlockState(lakes[0]), lakes[0], player, 1.2);
            helper.assertTrue(level.getBlockState(lakes[0]).getValue(ThinIceBlock.CRACKED), "a jump should crack thin ice");
            helper.succeed();
        });
    }

    private static void precipitation(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        BlockPos low = helper.absolutePos(new BlockPos(0, 40, 0)).atY(level.getSeaLevel() + 1);
        BlockPos sky = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, low);
        level.setRainLevel(1);
        try {
            helper.assertValueEqual(level.precipitationAt(foot), Biome.Precipitation.RAIN, "weather of plains with the module off, however cold");
            AeolianConfig.toggle(Part.SNOW).set(true);
            helper.assertValueEqual(level.precipitationAt(foot), Biome.Precipitation.SNOW, "weather on a cold height");
            if (dev.aeolian.core.Climate.temperature(level, sky).total() > 0) helper.assertValueEqual(level.precipitationAt(sky), Biome.Precipitation.RAIN, "weather on low ground");
            // The game's own snowfall must not add to Aeolian's.
            for (int i = 0; i < 500; i++) level.tickPrecipitation(foot.offset(i % 9, 0, i % 7));
            for (int i = 0; i < 63; i++) helper.assertTrue(level.getBlockState(foot.offset(i % 9, 0, i % 7)).isAir(), "the game's own snow should stay away");
        } finally {
            AeolianConfig.toggle(Part.SNOW).set(false);
            level.setRainLevel(0);
        }
        helper.succeed();
    }

    private static void grass(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        BlockPos layers = foot.below();
        BlockPos block = foot.offset(3, -1, 0);
        for (BlockPos pos : new BlockPos[] {layers, block}) set(level, pos, Blocks.GRASS_BLOCK.defaultBlockState());
        set(level, layers.above(), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 6));
        set(level, block.above(), Blocks.SNOW_BLOCK.defaultBlockState());
        try {
            AeolianConfig.toggle(Part.SNOW).set(true);
            for (BlockPos pos : new BlockPos[] {layers, block}) {
                for (int i = 0; i < 20; i++) level.getBlockState(pos).randomTick(level, pos, level.getRandom());
                helper.assertTrue(level.getBlockState(pos).is(Blocks.GRASS_BLOCK), "grass below " + level.getBlockState(pos.above()));
            }
        } finally {
            AeolianConfig.toggle(Part.SNOW).set(false);
        }
        helper.succeed();
    }

    private static void evergreen(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        FellingGameTests.grow(helper, TreeFeatures.SPRUCE, foot);
        visit(level, foot, MIDWINTER - 20, MIDWINTER);
        Runnable check = () -> {
            for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-12, 1, -12), foot.offset(12, 40, 12))) {
                if (level.getBlockState(pos).is(Blocks.SNOW)) helper.assertTrue(level.getBlockState(pos).canSurvive(level, pos), "snow hangs in the air at " + pos.subtract(foot));
            }
        };
        int white = 0;
        for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-6, 1, -6), foot.offset(6, 40, 6))) {
            if (level.getBlockState(pos).is(Blocks.SNOW) && level.getBlockState(pos.below()).getBlock() instanceof LeavesBlock) white++;
        }
        helper.assertTrue(white > 5, "a spruce should turn white in winter, not only in " + white + " places");
        check.run();
        FellingGameTests.lumberjack(helper, foot).gameMode.destroyBlock(foot);
        FellingGameTests.waitUntilDown(helper, foot, check);
    }

    /** A slope of 45 degrees down to the east, 12 blocks high, with snow this deep on it and on the ground below. */
    private static void slope(ServerLevel level, BlockPos foot, int layers) {
        SnowField field = new SnowField(level);
        for (int x = -20; x <= 20; x++) {
            for (int z = -8; z <= 8; z++) {
                if (x < -8) fill(level, foot.offset(x, 0, z), foot.offset(x, -9 - x, z), Blocks.STONE);
                field.set(field.column(foot.getX() + x, foot.getZ() + z), layers);
            }
        }
    }

    /** It stays where it is put, so only the snow moves it. */
    private static LivingEntity cow(ServerLevel level, double x, double y, double z) {
        var cow = EntityType.COW.create(level, EntitySpawnReason.COMMAND);
        cow.setInvulnerable(true);
        cow.removeFreeWill();
        cow.snapTo(x, y, z);
        level.addFreshEntity(cow);
        return cow;
    }

    private static void avalanche(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        slope(level, foot, 9);
        BlockPos start = foot.offset(-17, 0, 0);
        helper.assertFalse(Avalanches.release(level, start.getX(), start.getZ()), "9 layers should hold");
        slope(level, foot, 12);
        helper.assertFalse(Avalanches.release(level, foot.getX() + 8, foot.getZ()), "snow on flat ground should hold");
        // So that nothing slides down the back.
        fill(level, foot.offset(-21, 0, -8), foot.offset(-21, 14, 8), Blocks.STONE);
        int before = total(level, foot, 2);
        var cow = cow(level, start.getX() + 4.5, foot.getY() + 6 + 1.5, start.getZ() + 0.5);
        var climber = cow(level, start.getX() - 2.5, foot.getY() + 12 + 1.5, start.getZ() + 3.5);
        // A cave right below the slope.
        fill(level, foot.offset(-15, 0, -7), foot.offset(-12, 1, -5), Blocks.AIR);
        var caver = cow(level, start.getX() + 3.5, foot.getY(), start.getZ() - 5.5);
        double top = climber.getX();
        double from = cow.getX();
        double inside = caver.getX();
        helper.assertTrue(Avalanches.release(level, start.getX(), start.getZ()), "12 layers on a steep slope should come loose");
        helper.assertFalse(Avalanches.release(level, start.getX(), start.getZ() + 1), "one at a time");
        int[] deepest = {0};
        // The game may be saved at any moment, and only the snow in the world is.
        helper.onEachTick(() -> helper.assertValueEqual(total(level, foot, 2), before, "layers while it runs"));
        helper.onEachTick(() -> deepest[0] = Math.max(deepest[0], (int) Math.round(8 * (depth(level, cow.blockPosition()) / 8.0 + groundY(level, cow.blockPosition()) - cow.getY()))));
        helper.runAfterDelay(30, () -> helper.assertValueEqual(depth(level, start), 12, "layers during the warning"));
        helper.startSequence().thenIdle(60).thenWaitUntil(() -> helper.assertFalse(Avalanches.isNear(level, start), "waiting for the snow to settle")).thenExecute(() -> {
            helper.assertValueEqual(total(level, foot, 2), before, "layers after the avalanche");
            helper.assertTrue(depth(level, start) <= 5, "the slope should be almost bare, not " + depth(level, start) + " layers deep");
            int foothill = 0;
            for (int x = -8; x <= 12; x++) foothill = Math.max(foothill, depth(level, foot.offset(x, 0, 0)));
            helper.assertTrue(foothill >= 16, "and the snow heaped up below, not only " + foothill + " layers");
            // Until the snow heaps up in front of it, which is chance: 3 to 10 blocks.
            helper.assertTrue(cow.getX() > from + 1, "the cow should be taken along, not only by " + (cow.getX() - from));
            helper.assertTrue(deepest[0] >= 10, "and buried, not only " + deepest[0] + " layers deep");
            helper.assertTrue(climber.getX() > top + 5, "the snow should not slide away from under whoever stands at the top: " + (climber.getX() - top) + " blocks");
            helper.assertValueEqual(caver.getX(), inside, "where somebody in a cave below stands");
            cow.discard();
            caver.discard();
            climber.discard();
        }).thenSucceed();
    }

    private static int groundY(ServerLevel level, BlockPos pos) {
        return new SnowField(level).column(pos.getX(), pos.getZ()).y;
    }

    private static void triggers(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        AeolianConfig.Preset preset = AeolianConfig.preset();
        slope(level, foot, 12);
        BlockPos start = foot.offset(-15, 0, 0);
        BlockPos top = start.atY(groundY(level, start) + 1);
        double snowball = preset.snowballRelease.get();
        double sprint = preset.sprintRelease.get();
        Runnable calm = () -> helper.assertFalse(Avalanches.isNear(level, start), "waiting for the snow to settle");
        Runnable loose = () -> helper.assertTrue(Avalanches.isNear(level, start), "should set off an avalanche");
        preset.snowballRelease.set(0.0);
        Avalanches.land(level, top);
        Avalanches.land(level, top.below(6));
        preset.snowballRelease.set(1.0);
        helper.assertValueEqual(depth(level, start), 13, "layers after one snowball on the snow and one far below it");
        calm.run();
        helper.startSequence().thenExecute(() -> withSnow(() -> {
            var ball = new net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball(level, top.getX() + 0.5, top.getY() + 2, top.getZ() + 0.5, new ItemStack(Items.SNOWBALL));
            net.neoforged.neoforge.event.EventHooks.onProjectileImpact(ball, new net.minecraft.world.phys.BlockHitResult(top.getCenter(), Direction.UP, top, false));
        })).thenWaitUntil(loose).thenWaitUntil(calm).thenExecute(() -> {
            preset.snowballRelease.set(snowball);
            slope(level, foot, 12);
            TestPlayer player = new TestPlayer(helper);
            player.snapTo(top.getX() + 0.5, top.getY() + 0.5, top.getZ() + 0.5);
            player.setOnGround(true);
            player.tickCount = 20;
            preset.sprintRelease.set(1.0);
            withSnow(() -> net.neoforged.neoforge.event.EventHooks.firePlayerTickPost(player));
        }).thenIdle(10).thenExecute(calm).thenExecute(() -> {
            // Deep below the snow, in a cave.
            TestPlayer player = new TestPlayer(helper);
            player.snapTo(top.getX() + 0.5, foot.getY(), top.getZ() + 0.5);
            player.setOnGround(true);
            player.tickCount = 20;
            player.setSprinting(true);
            withSnow(() -> {
                net.neoforged.neoforge.event.EventHooks.firePlayerTickPost(player);
                level.explode(null, top.getX() + 0.5, foot.getY() - 3, top.getZ() + 0.5, 1, net.minecraft.world.level.Level.ExplosionInteraction.NONE);
            });
        }).thenIdle(10).thenExecute(calm).thenExecute(() -> {
            TestPlayer player = new TestPlayer(helper);
            player.snapTo(top.getX() + 0.5, top.getY() + 0.5, top.getZ() + 0.5);
            player.setOnGround(true);
            player.tickCount = 20;
            player.setSprinting(true);
            withSnow(() -> net.neoforged.neoforge.event.EventHooks.firePlayerTickPost(player));
            preset.sprintRelease.set(sprint);
        }).thenWaitUntil(loose).thenWaitUntil(calm).thenExecute(() -> {
            slope(level, foot, 12);
            withSnow(() -> level.explode(null, top.getX() + 0.5, top.getY() + 3, top.getZ() + 0.5, 1, net.minecraft.world.level.Level.ExplosionInteraction.NONE));
        }).thenWaitUntil(loose).thenWaitUntil(calm).thenSucceed();
    }

    /** Even a moment of wind may take a layer from the one column that counts. */
    private static void withoutWind(Runnable job) {
        try {
            AeolianConfig.toggle(Part.WIND).set(false);
            job.run();
        } finally {
            AeolianConfig.toggle(Part.WIND).set(true);
        }
    }

    private static void withSnow(Runnable job) {
        try {
            AeolianConfig.toggle(Part.SNOW).set(true);
            job.run();
        } finally {
            AeolianConfig.toggle(Part.SNOW).set(false);
        }
    }

    private static void shade(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        // An alley from north to south, and a wall from east to west, which gives no shade.
        fill(level, foot.offset(-6, 0, -20), foot.offset(-6, 9, 0), Blocks.STONE);
        fill(level, foot.offset(-3, 0, -20), foot.offset(-3, 9, 0), Blocks.STONE);
        fill(level, foot.offset(5, 0, 8), foot.offset(20, 9, 8), Blocks.STONE);
        BlockPos alley = foot.offset(-5, 0, -15);
        BlockPos beside = foot.offset(-2, 0, -15);
        BlockPos behindWall = foot.offset(8, 0, 7);
        BlockPos open = foot.offset(12, 0, -15);
        helper.assertValueEqual(java.util.List.of(sun(level, open), sun(level, behindWall), sun(level, beside), sun(level, alley)), java.util.List.of(1.0, 1.0, 0.75, 0.5), "sunlight in the open, north of a wall, east of a wall, in an alley");
        // Snow added up over the thaw, in rows of ten that start with the same. The day when a single column melts depends on where it is.
        // One wall alone makes less of a difference than that, so only the alley is compared.
        Map<BlockPos, Integer> snow = new HashMap<>();
        boolean[] wet = {false};
        SnowField field = new SnowField(level);
        for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) field.set(field.column(foot.getX() + x, foot.getZ() + z), 10);
        withoutWind(() -> {
            for (double day = MIDWINTER + 26; day < MIDWINTER + 33; day += 0.04) {
                visit(level, foot, day, day + 0.04);
                for (BlockPos pos : new BlockPos[] {alley, beside, open}) snow.merge(pos, row(level, pos, Direction.SOUTH), Integer::sum);
                snow.merge(behindWall, row(level, behindWall, Direction.EAST), Integer::sum);
                wet[0] |= dev.aeolian.water.Puddles.water(level, open) > 0;
            }
        });
        String all = "in the open " + snow.get(open) + ", north of a wall " + snow.get(behindWall) + ", east of a wall " + snow.get(beside) + ", in an alley " + snow.get(alley);
        helper.assertValueEqual(row(level, alley, Direction.SOUTH), 0, "layers left in the alley at the end");
        helper.assertTrue(snow.get(alley) > snow.get(open) && snow.get(alley) > snow.get(behindWall), "in the alley it should last longest: " + all);
        helper.assertTrue(wet[0], "melted snow should leave water");
        helper.succeed();
    }

    private static int row(ServerLevel level, BlockPos from, Direction side) {
        int sum = 0;
        for (int i = 0; i < 10; i++) sum += depth(level, from.relative(side, i));
        return sum;
    }

    private static double sun(ServerLevel level, BlockPos pos) {
        return Snow.sunlight(level, pos.getX(), pos.getY(), pos.getZ());
    }

    private static void saving(GameTestHelper helper) {
        SnowCover cover = new SnowCover();
        cover.begin(3, 5, -12, Blocks.TALL_GRASS.defaultBlockState());
        cover.begin(35, 21, 70, null); // the same column of another chunk: 3, 5
        cover.begin(4, 5, 71, Blocks.POPPY.defaultBlockState());
        var codec = SnowCover.CODEC.codec();
        SnowCover loaded = codec.parse(NbtOps.INSTANCE, codec.encodeStart(NbtOps.INSTANCE, cover).getOrThrow()).getOrThrow();
        helper.assertValueEqual(loaded.base(3, 5), 70, "where the snow begins");
        helper.assertValueEqual(loaded.base(9, 9), SnowCover.NONE, "a column without snow");
        helper.assertValueEqual(loaded.end(4, 5), Blocks.POPPY.defaultBlockState(), "the plant below the snow");
        helper.assertTrue(loaded.end(3, 5) == null && loaded.isEmpty(), "nothing should be left");
        helper.succeed();
    }
}
