package dev.aeolian.earlygame;

import dev.aeolian.Aeolian;
import dev.aeolian.caves.CaveGameTests;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.core.PlacedBlocks;
import dev.aeolian.gametest.AeolianGameTests;
import dev.aeolian.gametest.TestPlayer;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.LongPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;

/** One test for every rule of steps 1 to 10 that isn't a plain recipe. */
public final class EarlyGameTests {
    public static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();
    private static final BlockPos SPOT = new BlockPos(3, 2, 3);

    static {
        TESTS.put("hands_find_sticks_and_flint", EarlyGameTests::gathering);
        TESTS.put("loose_items_are_picked_up_with_a_click", EarlyGameTests::looseItems);
        TESTS.put("flint_on_rock_gives_blades", EarlyGameTests::knapping);
        TESTS.put("a_knife_cuts_fibre", EarlyGameTests::fibre);
        TESTS.put("logs_need_an_axe", EarlyGameTests::logs);
        TESTS.put("the_wooden_pickaxe_breaks_and_the_stone_does_not", EarlyGameTests::woodenPickaxe);
        TESTS.put("skipping_recipes_only_work_with_the_early_game_off", EarlyGameTests::replacedRecipes);
        TESTS.put("a_fire_drill_needs_tinder_fuel_and_dry_weather", EarlyGameTests::fireDrill);
        TESTS.put("a_campfire_burns_its_fuel_and_goes_out", EarlyGameTests::campfireFuel);
        TESTS.put("the_game_says_how_to_get_through_rock", EarlyGameTests::rockHints);
        TESTS.put("open_logs_warn_that_they_burn_away", EarlyGameTests::openStack);
        TESTS.put("every_step_is_announced_before_it_is_needed", EarlyGameTests::advancements);
        TESTS.put("clay_is_fired_on_a_campfire", EarlyGameTests::pottery);
        TESTS.put("water_cracks_hot_rock", EarlyGameTests::fireSetting);
        TESTS.put("cracked_rock_holds_no_ceiling", helper -> CaveGameTests.withPillar(helper, EarlyGameTests::crackedPillar));
        TESTS.put("the_primitive_furnace_casts_a_pickaxe_head", EarlyGameTests::furnace);
        TESTS.put("covered_logs_become_charcoal", EarlyGameTests::charcoal);
        TESTS.put("a_clay_bucket_carries_water_but_no_lava", EarlyGameTests::clayBucket);
        TESTS.put("a_clay_pot_makes_water_safe", EarlyGameTests::clayPot);
        TESTS.put("mobs_drop_no_iron_but_chests_may", EarlyGameTests::luckyFinds);
        TESTS.put("village_finds_can_be_switched_off", EarlyGameTests::villageFinds);
        TESTS.put("every_square_of_desert_has_one_dead_tree", EarlyGameTests::deadTreeGrid);
        TESTS.put("everything_has_a_name_and_a_picture", EarlyGameTests::assets);
    }

    private EarlyGameTests() {}

    public static List<ItemStack> dropsNear(GameTestHelper helper, BlockPos pos, double radius) {
        List<ItemStack> stacks = new ArrayList<>();
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(radius))) {
            stacks.add(entity.getItem());
            entity.discard();
        }
        return stacks;
    }

    public static int count(List<ItemStack> stacks, ItemLike item) {
        return stacks.stream().filter(stack -> stack.is(item.asItem())).mapToInt(ItemStack::getCount).sum();
    }

    /** Breaks this block many times and returns everything it dropped. */
    public static List<ItemStack> breakMany(GameTestHelper helper, TestPlayer player, BlockState state, int times) {
        BlockPos pos = helper.absolutePos(SPOT);
        List<ItemStack> drops = new ArrayList<>();
        ItemStack tool = player.getMainHandItem().copy();
        for (int i = 0; i < times; i++) {
            player.setItemInHand(InteractionHand.MAIN_HAND, tool.copy());
            helper.getLevel().setBlock(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            helper.getLevel().setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            player.gameMode.destroyBlock(pos);
            drops.addAll(dropsNear(helper, pos, 1.5));
        }
        return drops;
    }

    static void assertAbout(GameTestHelper helper, int actual, double expected, String what) {
        // Five standard deviations: fails by chance about once in a million runs.
        helper.assertTrue(Math.abs(actual - expected) <= 5 * Math.sqrt(expected), what + ": expected about " + expected + " but got " + actual);
    }

    private static void gathering(GameTestHelper helper) {
        TestPlayer player = new TestPlayer(helper);
        AeolianConfig.Preset preset = AeolianConfig.preset();
        assertAbout(helper, count(breakMany(helper, player, Blocks.OAK_LEAVES.defaultBlockState(), 500), Items.STICK), 500 * (preset.sticksFromLeaves.get() + 0.03), "sticks from 500 leaves");
        List<ItemStack> gravel = breakMany(helper, player, Blocks.GRAVEL.defaultBlockState(), 500);
        assertAbout(helper, count(gravel, Items.FLINT), 500 * preset.flintFromGravel.get(), "flint from 500 gravel by hand");
        helper.assertValueEqual(count(gravel, Items.FLINT) + count(gravel, Items.GRAVEL), 500, "flint and gravel together");
        assertAbout(helper, count(breakMany(helper, player.hold(Items.IRON_SHOVEL), Blocks.GRAVEL.defaultBlockState(), 500), Items.FLINT), 50, "flint from 500 gravel with a shovel");
        helper.succeed();
    }

    private static void looseItems(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(SPOT);
        ServerLevel level = helper.getLevel();
        Map<Block, Item> loose = Map.of(EarlyGame.LOOSE_ROCK.get(), EarlyGame.LOOSE_ROCK_ITEM.get(), EarlyGame.LOOSE_STICK.get(), Items.STICK, EarlyGame.LOOSE_FLINT.get(), Items.FLINT);
        loose.forEach((block, item) -> {
            level.setBlockAndUpdate(pos.below(), Blocks.SAND.defaultBlockState());
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            TestPlayer player = new TestPlayer(helper);
            player.click(pos);
            helper.assertValueEqual(player.count(item), 1, "picked up from " + block);
            helper.assertTrue(level.isEmptyBlock(pos), block + " should be gone");
            helper.assertValueEqual(count(breakMany(helper, player, block.defaultBlockState(), 1), item), 1, "dropped by " + block);
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            level.setBlockAndUpdate(pos.below(), Blocks.AIR.defaultBlockState());
            helper.assertTrue(level.isEmptyBlock(pos), block + " should not float");
        });
        helper.succeed();
    }

    private static void knapping(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(SPOT);
        for (Block rock : List.of(Blocks.STONE, EarlyGame.LOOSE_ROCK.get(), Blocks.DEEPSLATE)) {
            helper.getLevel().setBlock(pos, rock.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            TestPlayer player = new TestPlayer(helper).hold(Items.FLINT, 2);
            player.click(pos);
            helper.assertValueEqual(player.count(EarlyGame.FLINT_BLADE), 2, "blades from one flint on " + rock);
            helper.assertValueEqual(player.count(Items.FLINT), 1, "flint left");
            helper.assertTrue(helper.getLevel().getBlockState(pos).is(rock), rock + " should stay");
        }
        helper.getLevel().setBlockAndUpdate(pos, Blocks.DIRT.defaultBlockState());
        TestPlayer player = new TestPlayer(helper).hold(Items.FLINT);
        player.click(pos);
        helper.assertValueEqual(player.count(EarlyGame.FLINT_BLADE), 0, "blades from dirt");
        helper.succeed();
    }

    private static void fibre(GameTestHelper helper) {
        TestPlayer player = new TestPlayer(helper);
        for (Block plant : List.of(Blocks.SHORT_GRASS, Blocks.DEAD_BUSH, Blocks.SHORT_DRY_GRASS)) {
            helper.assertValueEqual(count(breakMany(helper, player.hold(Items.AIR), plant.defaultBlockState(), 100), EarlyGame.PLANT_FIBRE), 0, "fibre by hand from " + plant);
            assertAbout(helper, count(breakMany(helper, player.hold(EarlyGame.FLINT_KNIFE), plant.defaultBlockState(), 200), EarlyGame.PLANT_FIBRE),
                    200 * AeolianConfig.preset().fibreFromPlants.get(), "fibre with a knife from 200 " + plant);
        }
        helper.succeed();
    }

    private static void logs(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(SPOT);
        ServerLevel level = helper.getLevel();
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        level.setBlockAndUpdate(pos, log);
        TestPlayer player = new TestPlayer(helper);
        for (Item tool : List.of(Items.AIR, Items.DIAMOND_PICKAXE, EarlyGame.FLINT_KNIFE.get())) {
            helper.assertTrue(log.getDestroyProgress(player.hold(tool), level, pos) == 0, "a log should not break with " + tool);
        }
        helper.assertTrue(log.getDestroyProgress(player.hold(EarlyGame.FLINT_AXE), level, pos) > 0, "a flint axe should cut a log");
        helper.assertValueEqual(player.damage, 0F, "damage so far");
        player.hold(Items.AIR).punch(pos);
        helper.assertValueEqual(player.damage, 1F, "damage for punching a log");
        player.punch(pos);
        helper.assertValueEqual(player.messages, List.of("aeolian.hint.punched_log"), "hints for bare hands");
        TestPlayer cutter = new TestPlayer(helper).hold(EarlyGame.FLINT_KNIFE);
        for (int i = 0; i < 5; i++) cutter.punch(pos);
        helper.assertValueEqual(cutter.messages, List.of("aeolian.hint.log_needs_axe"), "hints for somebody with a knife");
        AeolianConfig.toggle(Part.EARLYGAME).set(false);
        try {
            helper.assertTrue(log.getDestroyProgress(player, level, pos) > 0, "with the module off, hands should do");
        } finally {
            AeolianConfig.toggle(Part.EARLYGAME).set(true);
        }
        helper.succeed();
    }

    private static void woodenPickaxe(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(SPOT);
        helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        TestPlayer player = new TestPlayer(helper).hold(Items.WOODEN_PICKAXE);
        player.gameMode.destroyBlock(pos);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the pickaxe should be broken");
        helper.assertTrue(helper.getLevel().getBlockState(pos).is(Blocks.STONE), "the stone should be unharmed");
        player.hold(Items.COPPER_PICKAXE).gameMode.destroyBlock(pos);
        helper.assertTrue(helper.getLevel().isEmptyBlock(pos), "a copper pickaxe should mine it");
        helper.succeed();
    }

    private static boolean canCraft(GameTestHelper helper, Item result, Item... grid) {
        List<ItemStack> stacks = new ArrayList<>();
        for (Item item : grid) stacks.add(new ItemStack(item));
        CraftingInput input = CraftingInput.of(3, 3, stacks);
        return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).filter(recipe -> recipe.value().assemble(input).is(result)).isPresent();
    }

    private static void replacedRecipes(GameTestHelper helper) {
        Item no = Items.AIR;
        Item cobble = Items.COBBLESTONE;
        Item stick = Items.STICK;
        for (boolean on : new boolean[] {true, false}) {
            AeolianConfig.toggle(Part.EARLYGAME).set(on);
            try {
                helper.assertValueEqual(canCraft(helper, Items.STONE_PICKAXE, cobble, cobble, cobble, no, stick, no, no, stick, no), !on, "stone pickaxe with the module " + on);
                helper.assertValueEqual(canCraft(helper, Items.FURNACE, cobble, cobble, cobble, cobble, no, cobble, cobble, cobble, cobble), !on, "furnace with the module " + on);
                Item copper = Items.COPPER_INGOT;
                helper.assertValueEqual(canCraft(helper, Items.COPPER_PICKAXE, copper, copper, copper, no, stick, no, no, stick, no), !on, "copper pickaxe with the module " + on);
            } finally {
                AeolianConfig.toggle(Part.EARLYGAME).set(true);
            }
        }
        helper.assertTrue(canCraft(helper, Items.COPPER_PICKAXE, EarlyGame.COPPER_PICKAXE_HEAD.get(), stick, EarlyGame.ROPE.get(), no, no, no, no, no, no), "head, stick and rope should give a copper pickaxe");
        helper.succeed();
    }

    /** Puts a campfire down like a player would, on stone. */
    private static BlockPos placeCampfire(GameTestHelper helper, TestPlayer player) {
        BlockPos pos = helper.absolutePos(SPOT);
        helper.getLevel().setBlockAndUpdate(pos.below(), Blocks.OBSIDIAN.defaultBlockState());
        player.hold(EarlyGame.PRIMITIVE_CAMPFIRE_ITEM).click(pos.below());
        helper.assertTrue(helper.getLevel().getBlockState(pos).is(EarlyGame.PRIMITIVE_CAMPFIRE), "the campfire should be placed");
        return pos;
    }

    private static Hearth light(GameTestHelper helper, BlockPos fire) {
        helper.getLevel().setBlockAndUpdate(fire, helper.getLevel().getBlockState(fire).setValue(BlockStateProperties.LIT, true));
        return Hearth.of(helper.getLevel(), fire);
    }

    private static boolean isLit(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getBlockState(pos).getValue(BlockStateProperties.LIT);
    }

    private static void fireDrill(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        BlockPos fire = placeCampfire(helper, player);
        helper.assertFalse(isLit(helper, fire), "a new campfire should not burn");
        player.hold(EarlyGame.FIRE_DRILL);
        helper.assertFalse(FireDrillItem.light(level, fire, player), "should need tinder");
        player.getInventory().add(EarlyGame.PLANT_FIBRE.toStack(3));
        level.setRainLevel(1);
        boolean wet = level.isRainingAt(fire.above());
        boolean litInRain = FireDrillItem.light(level, fire, player);
        level.setRainLevel(0);
        helper.assertTrue(wet, "it should have rained for this test");
        helper.assertFalse(litInRain, "should not light in the rain");
        Hearth hearth = Hearth.of(level, fire);
        int fuel = hearth.fuel;
        hearth.fuel = 0;
        helper.assertFalse(FireDrillItem.light(level, fire, player), "should need fuel");
        hearth.fuel = fuel;
        helper.assertValueEqual(player.count(EarlyGame.PLANT_FIBRE), 3, "tinder left after failing");

        // Now the way a player does it: hold the button until it is done.
        player.snapTo(fire.getX() + 0.5, fire.getY() + 1, fire.getZ() + 0.5, 0, 90);
        player.click(fire);
        helper.assertTrue(player.isUsingItem(), "the drill should be in use");
        player.getMainHandItem().finishUsingItem(level, player);
        player.stopUsingItem();
        helper.assertTrue(isLit(helper, fire), "the campfire should burn");
        helper.assertValueEqual(player.count(EarlyGame.PLANT_FIBRE), 2, "tinder left");
        helper.assertValueEqual(player.getMainHandItem().getDamageValue(), 1, "wear of the drill");
        level.setBlockAndUpdate(fire, Blocks.CANDLE.defaultBlockState());
        player.click(fire);
        player.getMainHandItem().finishUsingItem(level, player);
        helper.assertTrue(isLit(helper, fire), "the drill should light candles too, nothing else does without iron");
        helper.succeed();
    }

    private static void campfireFuel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        BlockPos fire = placeCampfire(helper, player);
        Hearth hearth = Hearth.of(level, fire);
        helper.assertValueEqual(hearth.fuel, AeolianConfig.preset().campfireStartSeconds.get() * 20, "fuel of a new campfire");
        hearth.fuel = 0;
        player.hold(Items.OAK_LOG).click(fire);
        int log = hearth.fuel;
        player.hold(Items.CHARCOAL).click(fire);
        helper.assertTrue(hearth.fuel - log > 4 * log && log > 0, "charcoal should last much longer than a log: " + (hearth.fuel - log) + " and " + log);
        helper.assertFalse(player.has(Items.CHARCOAL), "the charcoal should be used up");
        player.hold(Items.LAVA_BUCKET).click(fire);
        helper.assertTrue(player.has(Items.LAVA_BUCKET) || level.getBlockState(fire).is(EarlyGame.PRIMITIVE_CAMPFIRE), "a lava bucket is not campfire fuel");
        light(helper, fire).fuel = 30;
        helper.runAfterDelay(20, () -> helper.assertTrue(isLit(helper, fire), "should still burn after 20 ticks"));
        helper.runAfterDelay(40, () -> {
            helper.assertFalse(isLit(helper, fire), "should be out after 40 ticks");
            helper.assertValueEqual(count(breakMany(helper, player.hold(Items.AIR), level.getBlockState(fire), 1), Items.STICK), 2, "sticks from a broken campfire");
            helper.succeed();
        });
    }

    private static void pottery(GameTestHelper helper) {
        TestPlayer player = new TestPlayer(helper);
        BlockPos fire = placeCampfire(helper, player);
        light(helper, fire);
        for (ItemLike clay : List.of(EarlyGame.UNFIRED_CLAY_POT, EarlyGame.UNFIRED_CLAY_BUCKET, EarlyGame.UNFIRED_PICKAXE_MOULD)) {
            player.hold(clay).click(fire);
            helper.assertFalse(player.has(clay.asItem()), clay + " should lie on the campfire");
        }
        helper.runAfterDelay(590, () -> helper.assertValueEqual(dropsNear(helper, fire, 2).size(), 0, "pots that are done early"));
        helper.runAfterDelay(603, () -> {
            List<ItemStack> fired = dropsNear(helper, fire, 3);
            for (ItemLike pot : List.of(EarlyGame.CLAY_POT_ITEM, EarlyGame.CLAY_BUCKET, EarlyGame.PICKAXE_MOULD)) helper.assertValueEqual(count(fired, pot), 1, "fired " + pot);
            helper.succeed();
        });
    }

    private static void crackedPillar(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        BlockPos fire = foot.offset(1, 2, 0);
        level.setBlockAndUpdate(fire.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(fire, EarlyGame.PRIMITIVE_CAMPFIRE.get().defaultBlockState());
        Hearth.of(level, fire).heat = AeolianConfig.preset().heatSeconds.get() * 20;
        FireSetting.pour(level, fire, null);
        helper.assertTrue(level.isEmptyBlock(foot.above(2)), "the pillar should crack");
        CaveGameTests.assertCollapsed(helper, foot);
    }

    private static void fireSetting(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        AeolianConfig.Preset preset = AeolianConfig.preset();
        TestPlayer player = new TestPlayer(helper);
        for (boolean onRock : new boolean[] {false, true}) {
            BlockPos fire = placeCampfire(helper, player);
            level.setBlockAndUpdate(fire.north(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(fire.east(), Blocks.COPPER_ORE.defaultBlockState());
            level.setBlockAndUpdate(fire.south(), Blocks.IRON_ORE.defaultBlockState());
            level.setBlockAndUpdate(fire.north(2), Blocks.STONE.defaultBlockState());
            Hearth hearth = light(helper, fire);
            BlockPos target = onRock ? fire.north() : fire;
            hearth.heat = preset.heatSeconds.get() * 20 - 1;
            player.hold(EarlyGame.CLAY_WATER_BUCKET).click(target);
            helper.assertFalse(isLit(helper, fire), "water should put the fire out");
            helper.assertTrue(player.has(EarlyGame.CLAY_BUCKET.get()), "the empty bucket should come back");
            helper.assertTrue(level.getBlockState(fire.north()).is(Blocks.STONE), "rock that is not hot yet should stay");
            helper.assertValueEqual(hearth.heat, 0, "heat after dousing");

            light(helper, fire).heat = preset.heatSeconds.get() * 20;
            player.hold(Items.WATER_BUCKET).click(target);
            helper.assertTrue(player.has(Items.BUCKET), "an iron bucket should come back too");
            helper.assertTrue(level.isEmptyBlock(fire.north()) && level.isEmptyBlock(fire.east()), "hot rock should crack");
            helper.assertTrue(level.getBlockState(fire.south()).is(Blocks.IRON_ORE), "iron ore is too tough");
            helper.assertTrue(level.getBlockState(fire.north(2)).is(Blocks.STONE), "rock further away should stay");
            List<ItemStack> drops = dropsNear(helper, fire, 2);
            helper.assertValueEqual(count(drops, EarlyGame.RUBBLE), preset.rubblePerRock.get(), "rubble");
            helper.assertValueEqual(count(drops, Items.RAW_COPPER), preset.copperPerOre.get(), "raw copper");
            level.removeBlock(fire, false);
        }
        helper.succeed();
    }

    private static void furnace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(SPOT);
        level.setBlockAndUpdate(pos, EarlyGame.PRIMITIVE_FURNACE.get().defaultBlockState());
        PrimitiveFurnaceBlockEntity furnace = (PrimitiveFurnaceBlockEntity) level.getBlockEntity(pos);
        TestPlayer player = new TestPlayer(helper);
        player.hold(Items.OAK_LOG).click(pos);
        helper.assertTrue(player.has(Items.OAK_LOG) && furnace.hearth.fuel == 0, "wood should not burn hot enough");
        player.hold(Items.CHARCOAL).click(pos);
        helper.assertTrue(furnace.hearth.fuel > 0, "charcoal should be taken");
        player.hold(Items.RAW_COPPER, 5);
        for (int i = 0; i < 5; i++) player.click(pos);
        helper.assertFalse(player.has(Items.RAW_COPPER), "the copper should be in the furnace");
        player.hold(EarlyGame.FIRE_DRILL).getInventory().add(EarlyGame.PLANT_FIBRE.toStack());
        helper.assertTrue(FireDrillItem.light(level, pos, player), "the drill should light the furnace");

        int melt = AeolianConfig.preset().meltSeconds.get() * 20;
        for (int i = 0; i < 3 * melt - 1; i++) PrimitiveFurnaceBlockEntity.burn(level, pos, level.getBlockState(pos), furnace);
        player.hold(EarlyGame.PICKAXE_MOULD).click(pos);
        helper.assertFalse(player.has(EarlyGame.COPPER_PICKAXE_HEAD.get()), "two molten pieces are not enough");
        PrimitiveFurnaceBlockEntity.burn(level, pos, level.getBlockState(pos), furnace);
        player.click(pos);
        helper.assertTrue(player.has(EarlyGame.COPPER_PICKAXE_HEAD.get()) && !player.has(EarlyGame.PICKAXE_MOULD.get()), "the mould should become a pickaxe head");

        for (int i = 0; i < melt; i++) PrimitiveFurnaceBlockEntity.burn(level, pos, level.getBlockState(pos), furnace);
        furnace.hearth.fuel = 1;
        PrimitiveFurnaceBlockEntity.burn(level, pos, level.getBlockState(pos), furnace);
        helper.assertFalse(isLit(helper, pos), "the furnace should go out");
        player.hold(Items.AIR).click(pos);
        helper.assertValueEqual(player.count(Items.COPPER_INGOT), 1, "molten copper comes out as an ingot");
        helper.assertValueEqual(player.count(Items.RAW_COPPER), 1, "raw copper that did not melt");
        player.hold(Items.RAW_COPPER).click(pos);
        helper.assertValueEqual(count(breakMany(helper, player.hold(Items.AIR), level.getBlockState(pos), 1), EarlyGame.PRIMITIVE_FURNACE_ITEM), 1, "the furnace itself");
        helper.succeed();
    }

    private static void charcoal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        AeolianConfig.Preset preset = AeolianConfig.preset();
        BlockPos covered = helper.absolutePos(new BlockPos(3, 3, 3));
        for (BlockPos pos : BlockPos.betweenClosed(covered.offset(-1, -1, -1), covered.offset(2, 1, 1))) level.setBlockAndUpdate(pos, Blocks.DIRT.defaultBlockState());
        level.setBlockAndUpdate(covered, Blocks.OAK_LOG.defaultBlockState());
        level.setBlockAndUpdate(covered.east(), Blocks.OAK_LOG.defaultBlockState());
        helper.assertTrue(SmoulderingLogBlock.light(level, covered) != null, "a natural log should not be lit");
        PlacedBlocks.markAll(level, covered, covered.east());
        BlockPos open = covered.above(4);
        level.setBlockAndUpdate(open, Blocks.OAK_LOG.defaultBlockState());
        PlacedBlocks.markAll(level, open, open);
        helper.assertTrue(SmoulderingLogBlock.light(level, covered) == null && SmoulderingLogBlock.light(level, open) == null, "stacked logs should be lit");
        helper.assertTrue(level.getBlockState(covered.east()).is(EarlyGame.SMOULDERING_LOG), "the whole stack should smoulder");
        // The world ticks a smouldering log every two seconds. Do it by hand, or this test would take five minutes.
        int seconds = 0;
        int openFor = 0;
        for (; seconds < 10 * preset.charSeconds.get() && !level.getBlockState(covered).is(EarlyGame.CHARCOAL_LOG); seconds += 2) {
            level.getBlockState(covered).tick(level, covered, level.getRandom());
            if (level.getBlockState(open).is(EarlyGame.SMOULDERING_LOG)) {
                level.getBlockState(open).tick(level, open, level.getRandom());
                openFor += 2;
            }
        }
        helper.assertTrue(level.getBlockState(covered).is(EarlyGame.CHARCOAL_LOG), "a covered log should turn into charcoal");
        helper.assertTrue(seconds > preset.charSeconds.get() / 5, "charcoal after only " + seconds + " seconds");
        helper.assertTrue(level.isEmptyBlock(open), "the open log should burn away");
        helper.assertTrue(openFor < preset.coverSeconds.get() * 10, "the open log took " + openFor + " seconds");
        helper.assertValueEqual(count(breakMany(helper, new TestPlayer(helper), EarlyGame.CHARCOAL_LOG.get().defaultBlockState(), 1), Items.CHARCOAL), 1, "charcoal from one log");
        helper.succeed();
    }

    private static void rockHints(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(SPOT);
        ServerLevel level = helper.getLevel();
        String hint = "aeolian.hint.rock";
        for (Block rock : List.of(Blocks.COPPER_ORE, Blocks.STONE)) {
            level.setBlockAndUpdate(pos, rock.defaultBlockState());
            TestPlayer player = new TestPlayer(helper).hold(Items.AIR);
            player.punch(pos);
            helper.assertFalse(player.messages.contains(hint), "one punch may be an accident");
            for (int i = 0; i < 5; i++) player.punch(pos);
            helper.assertValueEqual(java.util.Collections.frequency(player.messages, hint), 1, "hints after punching " + rock);
        }
        TestPlayer player = new TestPlayer(helper).hold(Items.WOODEN_PICKAXE);
        player.gameMode.destroyBlock(pos);
        helper.assertTrue(player.messages.contains(hint), "a broken wooden pickaxe should come with a hint");
        TestPlayer miner = new TestPlayer(helper).hold(Items.COPPER_PICKAXE);
        for (int i = 0; i < 5; i++) miner.punch(pos);
        miner.hold(Items.STICK).getInventory().add(new ItemStack(Items.COPPER_PICKAXE));
        for (int i = 0; i < 5; i++) miner.punch(pos);
        helper.assertFalse(miner.messages.contains(hint), "whoever has a pickaxe needs no hint, in the hand or not");
        helper.succeed();
    }

    private static void openStack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 3, 3));
        level.setBlockAndUpdate(pos, Blocks.OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        PlacedBlocks.markAll(level, pos, pos);
        TestPlayer player = new TestPlayer(helper).hold(EarlyGame.PLANT_FIBRE);
        helper.assertTrue(FireDrillItem.light(level, pos, player), "a stacked log should catch fire");
        helper.assertTrue(player.messages.contains("aeolian.fire.cover_logs"), "lighting logs should say that they need a cover");
        helper.assertValueEqual(level.getBlockState(pos).getValue(BlockStateProperties.AXIS), Direction.Axis.X, "direction of the log");
        level.removeBlock(pos, false);
        helper.succeed();
    }

    /** The game shows an advancement only when one of the two before it is done. */
    private static void advancements(GameTestHelper helper) {
        var tree = helper.getLevel().getServer().getAdvancements().tree();
        Set<String> done = Set.of("root", "blade", "knife", "rope", "axe", "logs", "fire");
        Set<String> visible = new java.util.HashSet<>();
        net.minecraft.server.advancements.AdvancementVisibilityEvaluator.evaluateVisibility(tree.get(Aeolian.id("early_game/root")),
                node -> done.contains(name(node.holder().id())), (node, shown) -> { if (shown) visible.add(name(node.holder().id())); });
        for (String step : List.of("pottery", "fire_setting", "charcoal")) helper.assertTrue(visible.contains(step), step + " should be shown after the first fire, not only " + visible);
        helper.succeed();
    }

    private static String name(Identifier advancement) {
        return advancement.getPath().substring(advancement.getPath().lastIndexOf('/') + 1);
    }

    private static void clayBucket(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(SPOT);
        level.setBlockAndUpdate(pos.below(), Blocks.OBSIDIAN.defaultBlockState());
        for (Direction side : Direction.Plane.HORIZONTAL) level.setBlockAndUpdate(pos.relative(side), Blocks.OBSIDIAN.defaultBlockState());
        TestPlayer player = new TestPlayer(helper);
        player.snapTo(pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5, 0, 90);
        level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        player.hold(EarlyGame.CLAY_BUCKET);
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        helper.assertTrue(player.has(EarlyGame.CLAY_WATER_BUCKET.get()) && level.isEmptyBlock(pos), "the bucket should take the water");
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        helper.assertTrue(player.has(EarlyGame.CLAY_BUCKET.get()) && !player.has(Items.BUCKET), "pouring should give the clay bucket back");
        helper.assertTrue(level.getBlockState(pos).is(Blocks.WATER), "the water should be poured out");
        level.setBlockAndUpdate(pos, Blocks.LAVA.defaultBlockState());
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        helper.assertTrue(player.has(EarlyGame.CLAY_BUCKET.get()) && level.getBlockState(pos).is(Blocks.LAVA), "lava should stay where it is");
        level.removeBlock(pos, false);
        helper.succeed();
    }

    private static void clayPot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        BlockPos fire = placeCampfire(helper, player);
        BlockPos pot = fire.above();
        BlockState empty = EarlyGame.CLAY_POT.get().defaultBlockState();
        level.setBlockAndUpdate(pot, empty);
        player.hold(EarlyGame.CLAY_WATER_BUCKET).click(pot);
        helper.assertTrue(player.has(EarlyGame.CLAY_BUCKET.get()), "the bucket should be empty");
        player.click(pot);
        helper.assertTrue(player.has(EarlyGame.CLAY_WATER_BUCKET.get()), "untreated water should stay untreated");
        player.click(pot);
        player.hold(Items.CHARCOAL, 2).click(pot);
        helper.assertValueEqual(player.count(Items.CHARCOAL), 1, "charcoal left");
        player.hold(Items.GLASS_BOTTLE).click(pot);
        helper.assertTrue(player.getMainHandItem().is(Items.POTION) && player.getMainHandItem().has(EarlyGame.CLEAN_WATER.get()), "a bottle of clean water");
        helper.assertValueEqual(level.getBlockState(pot).getValue(ClayPotBlock.LEVEL), 2, "drinks left");

        level.setBlockAndUpdate(pot, empty);
        ((ClayPotBlock) empty.getBlock()).handlePrecipitation(empty, level, pot, net.minecraft.world.level.biome.Biome.Precipitation.RAIN);
        helper.assertValueEqual(level.getBlockState(pot).getValue(ClayPotBlock.WATER), ClayPotBlock.Water.CLEAN, "rain is");
        player.hold(EarlyGame.CLAY_WATER_BUCKET).click(pot);
        helper.assertValueEqual(level.getBlockState(pot).getValue(ClayPotBlock.WATER), ClayPotBlock.Water.DIRTY, "mixed with river water it is");

        // The fire is lit after the pot was filled.
        light(helper, fire);
        int boil = AeolianConfig.preset().boilSeconds.get() * 20;
        helper.runAfterDelay(boil - 20, () -> helper.assertValueEqual(level.getBlockState(pot).getValue(ClayPotBlock.WATER), ClayPotBlock.Water.DIRTY, "before it has boiled it is"));
        helper.runAfterDelay(boil + 20, () -> {
            player.hold(EarlyGame.CLAY_BUCKET).click(pot);
            helper.assertTrue(player.has(EarlyGame.CLAY_CLEAN_WATER_BUCKET.get()), "boiled water should be clean");
            player.hold(Items.SNOW_BLOCK).click(pot);
            helper.assertValueEqual(level.getBlockState(pot), empty.setValue(ClayPotBlock.LEVEL, 1).setValue(ClayPotBlock.OVER_FIRE, true), "a pot with melted snow");
            helper.succeed();
        });
    }

    private static List<ItemStack> roll(GameTestHelper helper, String table, boolean entity, int times) {
        ServerLevel level = helper.getLevel();
        LootTable loot = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.withDefaultNamespace(table)));
        LootParams.Builder params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, helper.absolutePos(SPOT).getCenter());
        if (entity) {
            params.withParameter(LootContextParams.THIS_ENTITY, EntityType.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND)).withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic());
        }
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < times; i++) items.addAll(loot.getRandomItems(params.create(entity ? LootContextParamSets.ENTITY : LootContextParamSets.CHEST)));
        return items;
    }

    private static void luckyFinds(GameTestHelper helper) {
        helper.assertValueEqual(count(roll(helper, "entities/iron_golem", true, 20), Items.IRON_INGOT), 0, "iron from golems");
        helper.assertTrue(count(roll(helper, "chests/simple_dungeon", false, 200), Items.IRON_INGOT) > 0, "a chest should be able to hold iron");
        List<Item> beyondIron = List.of(Items.DIAMOND, Items.OBSIDIAN, Items.IRON_SPEAR);
        for (Item item : beyondIron) helper.assertTrue(count(roll(helper, "chests/village/village_weaponsmith", false, 200), item) > 0, "a smith's chest should be able to hold " + item);
        AeolianConfig.preset().luckyFinds.set(false);
        try {
            helper.assertValueEqual(count(roll(helper, "chests/simple_dungeon", false, 200), Items.IRON_INGOT), 0, "iron from chests without lucky finds");
            List<ItemStack> smith = roll(helper, "chests/village/village_weaponsmith", false, 200);
            for (Item item : beyondIron) helper.assertValueEqual(count(smith, item), 0, item + " from a smith's chest without lucky finds");
            AeolianConfig.toggle(Part.STEEL).set(false);
            helper.assertTrue(count(roll(helper, "chests/village/village_weaponsmith", false, 200), Items.DIAMOND) > 0, "without steel, diamonds skip nothing");
        } finally {
            AeolianConfig.toggle(Part.STEEL).set(true);
            AeolianConfig.preset().luckyFinds.set(true);
        }
        AeolianConfig.toggle(Part.EARLYGAME).set(false);
        try {
            helper.assertTrue(count(roll(helper, "entities/iron_golem", true, 20), Items.IRON_INGOT) > 0, "golems should drop iron with the module off");
        } finally {
            AeolianConfig.toggle(Part.EARLYGAME).set(true);
        }
        helper.succeed();
    }

    private static void villageFinds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(SPOT);
        // Not breakMany: that one breaks what stands there, and here it matters who put it there.
        java.util.function.BiFunction<Block, Boolean, List<ItemStack>> take = (block, own) -> {
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            if (own) PlacedBlocks.markAll(level, pos, pos);
            new TestPlayer(helper).hold(Items.IRON_PICKAXE).gameMode.destroyBlock(pos);
            return dropsNear(helper, pos, 1.5);
        };
        List<Block> skips = List.of(Blocks.OAK_PLANKS, Blocks.CRAFTING_TABLE, Blocks.FURNACE, Blocks.BLAST_FURNACE, Blocks.CAMPFIRE, Blocks.DIAMOND_BLOCK);
        AeolianGameTests.insideStructure(helper, pos, () -> {
            for (Block block : skips) helper.assertFalse(take.apply(block, false).isEmpty(), block + " from a village should drop something by default");
            AeolianConfig.preset().villageFinds.set(false);
            try {
                for (Block block : skips) {
                    helper.assertValueEqual(take.apply(block, false).size(), 0, "drops of a village's " + block);
                    helper.assertFalse(take.apply(block, true).isEmpty(), "a player's own " + block + " in a village should drop");
                }
                helper.assertFalse(take.apply(Blocks.HAY_BLOCK, false).isEmpty(), "hay skips no step");
                for (boolean own : new boolean[] {false, true}) {
                    level.setBlockAndUpdate(pos, Blocks.CRAFTING_TABLE.defaultBlockState());
                    if (own) PlacedBlocks.markAll(level, pos, pos);
                    TestPlayer player = new TestPlayer(helper).hold(Items.AIR);
                    player.click(pos);
                    helper.assertValueEqual(player.messages.contains("aeolian.village.worn"), !own, "worn out message for own=" + own);
                }
            } finally {
                AeolianConfig.preset().villageFinds.set(true);
            }
        });
        level.removeBlock(pos, false);
        helper.succeed();
    }

    private static void deadTreeGrid(GameTestHelper helper) {
        int spacing = AeolianConfig.preset().deadTreeSpacing.get();
        for (long seed = 0; seed < 20; seed++) {
            long s = seed;
            // A ragged desert that covers about a third of the land.
            LongPredicate desert = pos -> Math.floorMod(ChunkPos.getX(pos) * 7L + ChunkPos.getZ(pos) * 13L + s, 3) == 0;
            for (int squareX = -3; squareX < 3; squareX++) for (int squareZ = -3; squareZ < 3; squareZ++) {
                int trees = 0;
                for (int x = 0; x < spacing; x++) for (int z = 0; z < spacing; z++) {
                    if (DeadTreeFeature.isChosen(seed, squareX * spacing + x, squareZ * spacing + z, spacing, desert)) trees++;
                }
                helper.assertValueEqual(trees, 1, "trees in square " + squareX + " " + squareZ);
            }
        }
        helper.assertFalse(DeadTreeFeature.isChosen(1, 0, 0, spacing, pos -> false), "no tree without desert");
        helper.succeed();
    }

    private static void assets(GameTestHelper helper) {
        JsonObject names = readAsset(helper, "lang/en_us");
        Set<String> missing = new java.util.TreeSet<>();
        BuiltInRegistries.ITEM.entrySet().stream().filter(entry -> entry.getKey().identifier().getNamespace().equals(Aeolian.MOD_ID)).forEach(entry -> {
            readAsset(helper, "items/" + entry.getKey().identifier().getPath());
            if (!names.has(entry.getValue().getDescriptionId())) missing.add(entry.getValue().getDescriptionId());
        });
        BuiltInRegistries.BLOCK.entrySet().stream().filter(entry -> entry.getKey().identifier().getNamespace().equals(Aeolian.MOD_ID)).forEach(entry -> {
            readAsset(helper, "blockstates/" + entry.getKey().identifier().getPath());
            if (!names.has(entry.getValue().getDescriptionId())) missing.add(entry.getValue().getDescriptionId());
        });
        helper.assertValueEqual(missing, Set.of(), "names missing in en_us.json");
        helper.succeed();
    }

    private static JsonObject readAsset(GameTestHelper helper, String path) {
        var stream = Aeolian.class.getResourceAsStream("/assets/aeolian/" + path + ".json");
        helper.assertTrue(stream != null, "missing file " + path);
        return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
    }
}
