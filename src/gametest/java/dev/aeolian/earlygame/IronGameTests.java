package dev.aeolian.earlygame;

import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.gametest.TestPlayer;
import dev.aeolian.steel.Steel;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Steps 11 to 13: the player really clicks, the time is only counted faster. */
public final class IronGameTests {
    public static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();
    private static final BlockPos SPOT = new BlockPos(3, 2, 3);

    static {
        TESTS.put("iron_ore_crumbles_under_soft_pickaxes", IronGameTests::crumbs);
        TESTS.put("a_lump_softens_in_the_primitive_furnace", IronGameTests::softening);
        TESTS.put("hammering_makes_wrought_iron_while_it_is_hot", IronGameTests::hammering);
        TESTS.put("a_glowing_clump_goes_cold", IronGameTests::cooling);
        TESTS.put("no_furnace_makes_iron_without_bellows", IronGameTests::bellows);
        TESTS.put("raw_steel_glows_in_the_primitive_furnace", IronGameTests::heatingSteel);
        TESTS.put("steel_is_forged_on_an_anvil", IronGameTests::forging);
        TESTS.put("an_anvil_still_opens", IronGameTests::anvilScreen);
        TESTS.put("hammering_with_the_button_held_opens_no_screen", IronGameTests::holdingTheButton);
        TESTS.put("steel_in_the_off_hand_goes_on_the_anvil", IronGameTests::offHand);
        TESTS.put("a_full_anvil_says_so", IronGameTests::noRoom);
        TESTS.put("two_players_share_one_piece_of_steel", IronGameTests::sharing);
    }

    private IronGameTests() {}

    private static void crumbs(GameTestHelper helper) {
        TestPlayer player = new TestPlayer(helper);
        int each = AeolianConfig.preset().crumbsPerOre.get();
        for (Block ore : List.of(Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE)) {
            for (Item soft : List.of(Items.STONE_PICKAXE, Items.COPPER_PICKAXE)) {
                List<ItemStack> drops = EarlyGameTests.breakMany(helper, player.hold(soft), ore.defaultBlockState(), 10);
                helper.assertValueEqual(EarlyGameTests.count(drops, Iron.CRUMB), 10 * each, "crumbs from 10 " + ore + " with " + soft);
                helper.assertValueEqual(EarlyGameTests.count(drops, Items.RAW_IRON), 0, "raw iron with " + soft);
            }
            helper.assertValueEqual(EarlyGameTests.count(EarlyGameTests.breakMany(helper, player.hold(Items.IRON_PICKAXE), ore.defaultBlockState(), 10), Items.RAW_IRON), 10, "raw iron with an iron pickaxe");
        }
        helper.succeed();
    }

    private static void softening(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(SPOT);
        level.setBlockAndUpdate(pos, EarlyGame.PRIMITIVE_FURNACE.get().defaultBlockState());
        PrimitiveFurnaceBlockEntity furnace = (PrimitiveFurnaceBlockEntity) level.getBlockEntity(pos);
        TestPlayer player = new TestPlayer(helper);
        player.hold(Items.CHARCOAL, 2).click(pos);
        player.click(pos);
        player.hold(Iron.LUMP, 5);
        for (int i = 0; i < 5; i++) player.click(pos);
        helper.assertValueEqual(player.count(Iron.LUMP), 2, "lumps left, because three fill the furnace");
        player.hold(Items.RAW_COPPER).click(pos);
        helper.assertTrue(player.has(Items.RAW_COPPER) && player.messages.getLast().equals("aeolian.furnace.other_metal"), "copper should not mix with iron");
        player.hold(EarlyGame.FIRE_DRILL).getInventory().add(EarlyGame.PLANT_FIBRE.toStack());
        helper.assertTrue(FireDrillItem.light(level, pos, player), "the drill should light the furnace");

        int soften = AeolianConfig.preset().softenSeconds.get() * 20;
        for (int i = 0; i < soften - 1; i++) PrimitiveFurnaceBlockEntity.burn(level, pos, level.getBlockState(pos), furnace);
        player.hold(Items.AIR).click(pos);
        helper.assertFalse(player.has(Iron.GLOWING_CLUMP.get()), "the lump is not soft yet");
        PrimitiveFurnaceBlockEntity.burn(level, pos, level.getBlockState(pos), furnace);
        player.hold(Items.AIR).click(pos);
        helper.assertTrue(player.has(Iron.GLOWING_CLUMP.get()), "an empty hand should take the glowing clump out of the burning furnace");
        helper.assertTrue(level.getBlockState(pos).getValue(PrimitiveFurnaceBlock.LIT), "the furnace should go on burning");

        for (int i = 0; i < soften; i++) PrimitiveFurnaceBlockEntity.burn(level, pos, level.getBlockState(pos), furnace);
        furnace.hearth.fuel = 1;
        PrimitiveFurnaceBlockEntity.burn(level, pos, level.getBlockState(pos), furnace);
        player.hold(Items.AIR).click(pos);
        helper.assertValueEqual(player.count(Iron.LUMP), 2, "cold lumps once the fire is out");
        helper.succeed();
    }

    /** Puts a fresh clump on a stone. */
    private static BlockPos placeClump(GameTestHelper helper, TestPlayer player) {
        ServerLevel level = helper.getLevel();
        BlockPos rock = helper.absolutePos(SPOT);
        level.setBlockAndUpdate(rock.above(), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(rock, Blocks.COBBLESTONE.defaultBlockState());
        player.hold(Items.AIR).setItemInHand(InteractionHand.MAIN_HAND, GlowingClumpItem.fresh(level));
        player.click(rock);
        helper.assertTrue(level.getBlockState(rock.above()).is(Iron.CLUMP) && !player.has(Iron.GLOWING_CLUMP.get()), "the clump should lie on the rock");
        return rock.above();
    }

    private static void hammering(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        BlockPos rock = helper.absolutePos(SPOT);
        level.setBlockAndUpdate(rock, Blocks.OAK_PLANKS.defaultBlockState());
        player.hold(Items.AIR).setItemInHand(InteractionHand.MAIN_HAND, GlowingClumpItem.fresh(level));
        player.click(rock);
        helper.assertTrue(level.isEmptyBlock(rock.above()) && player.messages.getLast().equals("aeolian.iron.on_rock"), "it takes a rock, not wood");
        level.setBlockAndUpdate(rock, Blocks.STONE.defaultBlockState());
        player.click(rock, Direction.NORTH);
        helper.assertTrue(player.has(Iron.GLOWING_CLUMP.get()), "it only lies on top");

        BlockPos pos = placeClump(helper, player);
        player.hold(Items.STICK).click(pos);
        helper.assertValueEqual(player.messages.getLast(), "aeolian.iron.needs_hammer", "message for the wrong tool");
        player.hold(Items.AIR).click(pos);
        helper.assertTrue(player.has(Iron.GLOWING_CLUMP.get()) && level.isEmptyBlock(pos), "an empty hand should pick the clump up again");

        placeClump(helper, player);
        player.hold(Iron.HAMMER);
        int hits = AeolianConfig.preset().hammerHits.get();
        for (int hit = 1; hit <= hits; hit++) {
            helper.assertTrue(level.getBlockState(pos).is(Iron.CLUMP), "the clump should still be there before hit " + hit);
            player.click(pos);
            player.click(pos); // too soon, must not count
            for (int tick = 0; tick < 10; tick++) player.getCooldowns().tick();
        }
        helper.assertTrue(level.isEmptyBlock(pos), "the clump should be done after " + hits + " hits");
        helper.assertValueEqual(player.getMainHandItem().getDamageValue(), hits, "wear of the hammer");
        List<ItemStack> drops = EarlyGameTests.dropsNear(helper, pos, 2);
        helper.assertValueEqual(EarlyGameTests.count(drops, Iron.WROUGHT_INGOT), 1, "wrought iron");
        helper.assertValueEqual(drops.size(), 1, "stacks on the ground");
        helper.succeed();
    }

    private static void cooling(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        BlockPos pos = placeClump(helper, player);
        IronClumpBlockEntity clump = (IronClumpBlockEntity) level.getBlockEntity(pos);
        IronClumpBlockEntity.cool(level, pos, level.getBlockState(pos), clump);
        helper.assertTrue(level.getBlockState(pos).is(Iron.CLUMP), "it should still glow");
        level.removeBlock(pos.below(), false);
        helper.assertValueEqual(EarlyGameTests.count(EarlyGameTests.dropsNear(helper, pos, 2), Iron.GLOWING_CLUMP), 1, "hot clumps that fell off the rock");

        pos = placeClump(helper, player);
        clump = (IronClumpBlockEntity) level.getBlockEntity(pos);
        clump.coolsAt = level.getGameTime();
        IronClumpBlockEntity.cool(level, pos, level.getBlockState(pos), clump);
        helper.assertTrue(level.isEmptyBlock(pos), "a cold clump should come off the rock");
        helper.assertValueEqual(EarlyGameTests.count(EarlyGameTests.dropsNear(helper, pos, 2), Iron.LUMP), 1, "lumps on the ground");

        ItemStack cold = GlowingClumpItem.until(level.getGameTime());
        player.hold(Items.AIR).setItemInHand(InteractionHand.MAIN_HAND, cold);
        cold.getItem().inventoryTick(cold, level, player, null);
        helper.assertTrue(player.has(Iron.LUMP.get()) && !player.has(Iron.GLOWING_CLUMP.get()), "it should go cold in the hand");
        ItemEntity dropped = new ItemEntity(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, GlowingClumpItem.until(level.getGameTime()));
        dropped.getItem().onEntityItemUpdate(dropped);
        helper.assertTrue(dropped.getItem().is(Iron.LUMP), "it should go cold on the ground");
        helper.succeed();
    }

    private static int smelt(GameTestHelper helper, BlockPos pos, Item what, Item result) {
        ServerLevel level = helper.getLevel();
        AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) level.getBlockEntity(pos);
        furnace.clearContent();
        furnace.setItem(0, new ItemStack(what));
        furnace.setItem(1, new ItemStack(Items.CHARCOAL));
        for (int i = 0; i < 205; i++) AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
        if (furnace.getItem(2).is(result)) return furnace.getItem(2).getCount();
        helper.assertValueEqual(furnace.getItem(1).getCount(), 1, "charcoal that must not burn for nothing");
        return 0;
    }

    private static void bellows(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(SPOT);
        for (Block block : List.of(Blocks.FURNACE, Blocks.BLAST_FURNACE)) {
            level.setBlockAndUpdate(pos.east(), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            helper.assertValueEqual(smelt(helper, pos, Items.RAW_COPPER, Items.COPPER_INGOT), 1, "copper from " + block + " without bellows");
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            for (Item iron : List.of(Items.RAW_IRON, Iron.LUMP.get(), Iron.WROUGHT_INGOT.get(), Items.IRON_ORE)) helper.assertValueEqual(smelt(helper, pos, iron, Items.IRON_INGOT), 0, "iron from " + iron + " without bellows");
            helper.assertValueEqual(smelt(helper, pos, Items.IRON_SWORD, Items.IRON_NUGGET), 0, "nuggets without bellows");

            TestPlayer player = new TestPlayer(helper);
            level.setBlockAndUpdate(pos.east().below(), Blocks.STONE.defaultBlockState());
            player.hold(Iron.BELLOWS_ITEM).click(pos.east().below());
            helper.assertTrue(level.getBlockState(pos.east()).is(Iron.BELLOWS), "the bellows should stand beside the furnace");
            helper.assertValueEqual(level.getBlockState(pos.east()).getValue(BellowsBlock.FACING), Direction.WEST, "the nozzle should point at the furnace");
            for (Item iron : List.of(Items.RAW_IRON, Iron.LUMP.get(), Iron.WROUGHT_INGOT.get())) helper.assertValueEqual(smelt(helper, pos, iron, Items.IRON_INGOT), 1, "iron from " + iron + " with bellows");
        }
        level.setBlockAndUpdate(pos.east(), Blocks.AIR.defaultBlockState());
        AeolianConfig.toggle(Part.EARLYGAME).set(false);
        try {
            helper.assertValueEqual(smelt(helper, pos, Items.RAW_IRON, Items.IRON_INGOT), 1, "iron without bellows while the early game is off");
        } finally {
            AeolianConfig.toggle(Part.EARLYGAME).set(true);
        }
        helper.succeed();
    }

    // --- steel, which is heated and hammered like iron, but on an anvil

    private static void heatingSteel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(SPOT);
        level.setBlockAndUpdate(pos, EarlyGame.PRIMITIVE_FURNACE.get().defaultBlockState());
        PrimitiveFurnaceBlockEntity furnace = (PrimitiveFurnaceBlockEntity) level.getBlockEntity(pos);
        TestPlayer player = new TestPlayer(helper);
        player.hold(Items.CHARCOAL).click(pos);
        player.hold(Steel.RAW_STEEL, 3);
        for (int i = 0; i < 3; i++) player.click(pos);
        helper.assertValueEqual(player.count(Steel.RAW_STEEL), 2, "raw steel left, because it takes one at a time");
        for (ItemLike other : List.of(Iron.LUMP, Items.RAW_COPPER)) {
            player.hold(other).click(pos);
            helper.assertTrue(player.has(other.asItem()) && player.messages.getLast().equals("aeolian.furnace.other_metal"), other + " should not mix with steel");
        }
        player.hold(EarlyGame.FIRE_DRILL).getInventory().add(EarlyGame.PLANT_FIBRE.toStack());
        FireDrillItem.light(level, pos, player);
        int soften = AeolianConfig.preset().softenSeconds.get() * 20;
        for (int i = 0; i < soften - 1; i++) PrimitiveFurnaceBlockEntity.burn(level, pos, level.getBlockState(pos), furnace);
        player.hold(Items.AIR).click(pos);
        helper.assertTrue(player.getInventory().isEmpty() && player.messages.getLast().equals("aeolian.furnace.steel"), "it is not soft yet: " + player.messages);
        PrimitiveFurnaceBlockEntity.burn(level, pos, level.getBlockState(pos), furnace);
        player.hold(Items.AIR).click(pos);
        helper.assertTrue(player.has(Iron.GLOWING_STEEL.get()) && !player.has(Iron.GLOWING_CLUMP.get()), "an empty hand should take the glowing steel out");

        player.hold(Steel.RAW_STEEL).click(pos);
        var saved = furnace.saveWithFullMetadata(level.registryAccess());
        furnace = (PrimitiveFurnaceBlockEntity) BlockEntity.loadStatic(pos, level.getBlockState(pos), saved, level.registryAccess());
        furnace.setLevel(level);
        helper.assertTrue(furnace.takeOut().getFirst().is(Steel.RAW_STEEL), "it should still be steel after a restart");
        helper.succeed();
    }

    /** Puts a glowing piece of steel on this anvil. */
    private static BlockPos placeSteel(GameTestHelper helper, TestPlayer player, Block anvil) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(SPOT);
        level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pos, anvil.defaultBlockState());
        player.hold(Items.AIR).setItemInHand(InteractionHand.MAIN_HAND, GlowingClumpItem.fresh(level, HotMetal.STEEL));
        player.click(pos);
        helper.assertTrue(level.getBlockState(pos.above()).is(Iron.STEEL_CLUMP) && !player.has(Iron.GLOWING_STEEL.get()), "the steel should lie on the " + anvil);
        return pos.above();
    }

    private static void hammer(TestPlayer player, BlockPos pos, int hits) {
        for (int hit = 0; hit < hits; hit++) {
            player.click(pos);
            for (int tick = 0; tick < 10; tick++) player.getCooldowns().tick();
        }
    }

    private static void forging(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        BlockPos rock = helper.absolutePos(SPOT);
        level.setBlockAndUpdate(rock, Blocks.STONE.defaultBlockState());
        player.hold(Items.AIR).setItemInHand(InteractionHand.MAIN_HAND, GlowingClumpItem.fresh(level, HotMetal.STEEL));
        player.click(rock);
        helper.assertTrue(player.has(Iron.GLOWING_STEEL.get()) && player.messages.getLast().equals("aeolian.steel.on_anvil"), "stone is too soft for steel: " + player.messages);

        int hits = AeolianConfig.preset().steelHits.get();
        for (Block anvil : List.of(Blocks.ANVIL, Blocks.CHIPPED_ANVIL, Blocks.DAMAGED_ANVIL)) {
            BlockPos pos = placeSteel(helper, player, anvil);
            player.hold(Iron.HAMMER);
            hammer(player, pos, hits - 1);
            helper.assertTrue(level.getBlockState(pos).is(Iron.STEEL_CLUMP), "it should take " + hits + " hits");
            hammer(player, pos, 1);
            helper.assertTrue(level.isEmptyBlock(pos), "the piece should be done after " + hits + " hits");
            helper.assertValueEqual(player.count(Steel.HOT_STEEL), 1, "hot steel from one piece");
            helper.assertValueEqual(player.getMainHandItem().getDamageValue(), hits, "wear of the hammer");
            helper.assertTrue(level.getBlockState(pos.below()).is(anvil), "the anvil should not wear");
            // The hammer rests a moment after the last hit.
            for (int tick = 0; tick < 20; tick++) player.getCooldowns().tick();
        }

        BlockPos pos = placeSteel(helper, player, Blocks.ANVIL);
        player.hold(Iron.HAMMER);
        hammer(player, pos, 3);
        IronClumpBlockEntity piece = (IronClumpBlockEntity) level.getBlockEntity(pos);
        piece.coolsAt = level.getGameTime();
        IronClumpBlockEntity.cool(level, pos, level.getBlockState(pos), piece);
        helper.assertValueEqual(EarlyGameTests.count(EarlyGameTests.dropsNear(helper, pos, 2), Steel.RAW_STEEL), 1, "raw steel when it was too slow");
        ItemStack cold = GlowingClumpItem.until(level.getGameTime(), HotMetal.STEEL);
        player.hold(Items.AIR).setItemInHand(InteractionHand.MAIN_HAND, cold);
        cold.getItem().inventoryTick(cold, level, player, null);
        helper.assertTrue(player.has(Steel.RAW_STEEL.get()), "it should go cold in the hand");
        helper.succeed();
    }

    private static void anvilScreen(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        BlockPos pos = helper.absolutePos(SPOT);
        level.setBlockAndUpdate(pos, Blocks.ANVIL.defaultBlockState());
        int screens = 0;
        for (ItemLike held : List.of(Items.AIR, Items.STICK, Steel.RAW_STEEL, Iron.HAMMER, Items.IRON_PICKAXE)) {
            player.hold(held).click(pos);
            helper.assertValueEqual(player.screens, ++screens, "screens opened, now with " + held);
        }
        for (Direction side : List.of(Direction.UP, Direction.NORTH)) {
            level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
            player.hold(Items.AIR).setItemInHand(InteractionHand.MAIN_HAND, GlowingClumpItem.fresh(level, HotMetal.STEEL));
            player.click(pos, side);
            helper.assertTrue(level.getBlockState(pos.above()).is(Iron.STEEL_CLUMP) && player.screens == screens, "glowing steel goes on the anvil, whatever side is clicked");
        }
        helper.succeed();
    }

    /** The game repeats a held click every 4 ticks. */
    private static void holdingTheButton(GameTestHelper helper) {
        TestPlayer player = new TestPlayer(helper);
        BlockPos pos = placeSteel(helper, player, Blocks.ANVIL);
        ServerLevel level = helper.getLevel();
        player.hold(Iron.HAMMER);
        int after = 0;
        for (int tick = 0; after < 20; tick++) {
            if (tick % 4 == 0) player.click(level.isEmptyBlock(pos) ? pos.below() : pos);
            if (level.isEmptyBlock(pos)) after++;
            player.getCooldowns().tick();
            helper.assertTrue(tick < 1000, "the steel should be done by now");
        }
        helper.assertValueEqual(player.count(Steel.HOT_STEEL), 1, "hot steel");
        helper.assertValueEqual(player.screens, 0, "screens opened within a second after the last hit");
        for (int tick = 0; tick < 40; tick++) player.getCooldowns().tick();
        player.click(pos.below());
        helper.assertValueEqual(player.screens, 1, "screens opened by a new click with the hammer");
        helper.succeed();
    }

    private static void offHand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        BlockPos pos = helper.absolutePos(SPOT);
        for (ItemLike held : List.of(Iron.HAMMER, Items.AIR, Items.COBBLESTONE)) {
            level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(pos, Blocks.ANVIL.defaultBlockState());
            player.hold(held).setItemInHand(InteractionHand.OFF_HAND, GlowingClumpItem.fresh(level, HotMetal.STEEL));
            player.clickWithBothHands(pos);
            helper.assertTrue(level.getBlockState(pos.above()).is(Iron.STEEL_CLUMP) && player.getOffhandItem().isEmpty(), "the steel should lie on the anvil, with " + held + " in the main hand");
            helper.assertValueEqual(player.screens, 0, "screens opened with " + held);
        }
        helper.succeed();
    }

    private static void noRoom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        BlockPos pos = placeSteel(helper, player, Blocks.ANVIL).below();
        player.setItemInHand(InteractionHand.MAIN_HAND, GlowingClumpItem.fresh(level, HotMetal.STEEL));
        player.click(pos, Direction.NORTH);
        helper.assertTrue(player.has(Iron.GLOWING_STEEL.get()) && player.messages.getLast().equals("aeolian.steel.no_room"), "only one piece fits on an anvil: " + player.messages);
        helper.succeed();
    }

    private static void sharing(GameTestHelper helper) {
        TestPlayer one = new TestPlayer(helper);
        TestPlayer two = new TestPlayer(helper);
        BlockPos pos = placeSteel(helper, one, Blocks.ANVIL);
        one.hold(Iron.HAMMER);
        two.hold(Iron.HAMMER);
        for (int hit = 0; hit < AeolianConfig.preset().steelHits.get() / 2; hit++) {
            hammer(one, pos, 1);
            hammer(two, pos, 1);
        }
        helper.assertTrue(helper.getLevel().isEmptyBlock(pos), "the hits of both should count");
        helper.assertValueEqual(one.count(Steel.HOT_STEEL) + two.count(Steel.HOT_STEEL), 1, "pieces that come out");
        helper.succeed();
    }
}
