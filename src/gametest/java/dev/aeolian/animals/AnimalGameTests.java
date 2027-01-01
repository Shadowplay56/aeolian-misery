package dev.aeolian.animals;

import dev.aeolian.body.Thirst;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.core.WorldState;
import dev.aeolian.earlygame.EarlyGame;
import dev.aeolian.earlygame.Iron;
import dev.aeolian.food.Food;
import dev.aeolian.gametest.TestPlayer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** From the animal to the leather, and from the sheep to the bed. */
public final class AnimalGameTests {
    public static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();
    /** The block below the hook, with a floor three blocks further down. */
    private static final BlockPos HOOK = new BlockPos(3, 5, 3);
    private static final BlockPos FLOOR = new BlockPos(3, 1, 3);

    static {
        TESTS.put("large_animals_leave_a_carcass", AnimalGameTests::carcasses);
        TESTS.put("a_carcass_is_carried_on_the_back", AnimalGameTests::carrying);
        TESTS.put("a_carcass_is_dragged_on_a_rope", AnimalGameTests::dragging);
        TESTS.put("a_hook_needs_a_beam_and_one_carcass", AnimalGameTests::hooks);
        TESTS.put("the_knife_gets_less_than_the_cleaver", AnimalGameTests::butchering);
        TESTS.put("a_grate_keeps_the_floor_clean", AnimalGameTests::stains);
        TESTS.put("water_washes_stains_away", AnimalGameTests::washing);
        TESTS.put("a_carcass_spoils_later_in_the_cold", AnimalGameTests::spoiling);
        TESTS.put("a_carcass_survives_saving", AnimalGameTests::saving);
        TESTS.put("wild_wolves_eat_a_carcass", AnimalGameTests::wolves);
        TESTS.put("a_waterskin_holds_several_drinks", AnimalGameTests::waterskin);
        TESTS.put("wool_becomes_yarn_and_a_bed", AnimalGameTests::wool);
        TESTS.put("a_straw_mat_does_not_set_the_spawn_point", AnimalGameTests::strawMat);
    }

    private AnimalGameTests() {}

    private static void floor(GameTestHelper helper, Block block) {
        for (int x = 1; x < 6; x++) for (int z = 1; z < 6; z++) helper.setBlock(new BlockPos(x, FLOOR.getY(), z), block);
    }

    private static AABB plate(GameTestHelper helper) {
        return new AABB(helper.absolutePos(FLOOR)).inflate(2.4, 6, 2.4);
    }

    private static List<ItemStack> drops(GameTestHelper helper) {
        List<ItemStack> stacks = new ArrayList<>();
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, plate(helper))) {
            stacks.add(entity.getItem());
            entity.discard();
        }
        return stacks;
    }

    private static int count(List<ItemStack> stacks, ItemLike item) {
        return stacks.stream().filter(stack -> stack.is(item.asItem())).mapToInt(ItemStack::getCount).sum();
    }

    private static List<Carcass> found(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(Carcass.class, plate(helper));
    }

    private static <T extends Mob> T spawn(GameTestHelper helper, EntityType<T> type, double x, double z) {
        T mob = type.create(helper.getLevel(), EntitySpawnReason.COMMAND);
        Vec3 at = helper.absolutePos(FLOOR.above()).getBottomCenter().add(x, 0, z);
        mob.snapTo(at.x, at.y, at.z, 0, 0);
        mob.setNoAi(true);
        helper.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static void kill(GameTestHelper helper, LivingEntity animal) {
        animal.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1000);
    }

    private static Carcass carcass(GameTestHelper helper, EntityType<? extends Mob> type) {
        kill(helper, spawn(helper, type, 0, 0));
        List<Carcass> found = found(helper);
        helper.assertValueEqual(found.size(), 1, "carcasses of " + type);
        return found.getFirst();
    }

    /** A carcass on a hook. */
    private static Carcass hang(GameTestHelper helper, TestPlayer player, EntityType<? extends Mob> type, Block hook) {
        helper.setBlock(HOOK.above(), Blocks.OAK_LOG);
        helper.setBlock(HOOK, hook);
        Carcass carcass = carcass(helper, type);
        player.hold(Items.AIR);
        carcass.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        player.click(helper.absolutePos(HOOK));
        helper.assertTrue(carcass.isHanging() && carcass.carrier() == null, "the carcass should hang");
        return carcass;
    }

    private static void cut(TestPlayer player, Carcass carcass) {
        carcass.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        for (int tick = 0; tick < 10; tick++) player.getCooldowns().tick();
    }

    private static void carcasses(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        for (EntityType<? extends Mob> type : List.of(EntityType.COW, EntityType.PIG, EntityType.GOAT, EntityType.HORSE)) {
            Carcass carcass = carcass(helper, type);
            helper.assertValueEqual(carcass.animal(), type, "animal of the carcass");
            helper.assertTrue(drops(helper).isEmpty(), type + " should drop nothing else");
            carcass.discard();
        }
        Sheep sheep = spawn(helper, EntityType.SHEEP, 0, 0);
        sheep.setColor(DyeColor.BLACK);
        kill(helper, sheep);
        List<ItemStack> wool = drops(helper);
        helper.assertValueEqual(count(wool, Animals.DIRTY_WOOL), 1, "dirty wool of a sheep that was not shorn");
        helper.assertValueEqual(wool.size(), 1, "stacks from a sheep");
        helper.assertTrue(((Sheep) found(helper).getFirst().body()).getColor() == DyeColor.BLACK, "the carcass should be a black sheep");
        found(helper).getFirst().discard();

        Mob calf = spawn(helper, EntityType.COW, 0, 0);
        calf.setBaby(true);
        kill(helper, calf);
        kill(helper, spawn(helper, EntityType.CHICKEN, 0, 0));
        helper.assertTrue(found(helper).isEmpty(), "calves and chickens should leave no carcass");
        helper.assertValueEqual(count(drops(helper), Items.CHICKEN), 1, "chicken meat");
        AeolianConfig.toggle(Part.ANIMALS).set(false);
        try {
            kill(helper, spawn(helper, EntityType.COW, 0, 0));
        } finally {
            AeolianConfig.toggle(Part.ANIMALS).set(true);
        }
        helper.assertTrue(found(helper).isEmpty() && count(drops(helper), Items.BEEF) > 0, "with the module off, a cow should drop beef");
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(LivingEntity.class, plate(helper), entity -> entity.getType() == EntityType.SHEEP).isEmpty(), "the dead sheep should not lie beside its carcass");
            helper.succeed();
        });
    }

    private static void carrying(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        TestPlayer player = new TestPlayer(helper);
        // A carcass looks for its carrier in the world.
        helper.getLevel().addNewPlayer(player);
        Carcass carcass = carcass(helper, EntityType.COW);
        player.hold(Items.STICK);
        carcass.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertValueEqual(player.messages.getLast(), "aeolian.carcass.how", "hint for a stick");
        player.hold(Items.AIR);
        carcass.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(carcass.carrier() == player && Carcass.isCarrying(player), "the player should carry it");
        helper.assertFalse(carcass.isPickable(), "nobody should take it off the back by clicking");
        helper.assertTrue(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) < 0.1 * 0.7, "the player should be slower");

        Vec3 there = player.position().add(2, 0, 1);
        player.setPos(there);
        carcass.tick();
        helper.assertTrue(carcass.position().closerThan(there, 2.1), "the carcass should come along");
        kill(helper, spawn(helper, EntityType.PIG, 1, 1));
        Carcass pig = found(helper).stream().filter(other -> other != carcass).findFirst().orElseThrow();
        pig.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(pig.carrier() == null, "one is enough");

        BlockPos ground = helper.absolutePos(FLOOR);
        BlockHitResult hit = new BlockHitResult(ground.getCenter().add(0, 0.5, 0), Direction.UP, ground, false);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(carcass.carrier() == player, "a normal click should not put it down");
        player.setShiftKeyDown(true);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        player.setShiftKeyDown(false);
        helper.assertTrue(carcass.carrier() == null && carcass.position().closerThan(ground.getCenter(), 1) && !Carcass.isCarrying(player), "a click while sneaking should");

        carcass.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.getLevel().removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_WITH_PLAYER);
        carcass.tick();
        helper.assertTrue(Carcass.carriedBy(player) == null && !carcass.isRemoved(), "it should stay behind when the carrier is gone");
        helper.succeed();
    }

    private static void dragging(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        TestPlayer player = new TestPlayer(helper);
        Carcass carcass = carcass(helper, EntityType.COW);
        carcass.setPos(carcass.position().add(-1.5, 0, -1.5));
        player.hold(EarlyGame.ROPE);
        carcass.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        helper.assertTrue(carcass.getLeashHolder() == player && !player.has(EarlyGame.ROPE.get()), "the rope should be tied");
        Carcass.updateBurden(player);
        helper.assertTrue(player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) < 0.1 * 0.85 && !Carcass.isCarrying(player), "dragging should be slower, but not carrying");
        player.snapTo(helper.absolutePos(FLOOR.above()).getBottomCenter().add(2, 0, 2));
        double before = carcass.distanceTo(player);
        // Nothing moves in a chunk that isn't awake yet, and with many tests at once that can take a while.
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(helper.getLevel().isPositionEntityTicking(carcass.blockPosition()), "waiting for the chunk")).thenIdle(60).thenExecute(() -> {
            helper.assertTrue(before > 4.5 && carcass.distanceTo(player) < before - 1, "the rope should pull it closer: " + before + " to " + carcass.distanceTo(player));
            drops(helper);
            carcass.dropLeash();
            List<ItemStack> dropped = drops(helper);
            helper.assertTrue(count(dropped, EarlyGame.ROPE) == 1 && count(dropped, Items.LEAD) == 0, "a rope should come back, not a lead");
            helper.succeed();
        });
    }

    private static void hooks(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        TestPlayer player = new TestPlayer(helper);
        BlockPos hook = helper.absolutePos(HOOK);
        helper.assertFalse(Animals.ROPE_HOOK.get().defaultBlockState().canSurvive(helper.getLevel(), hook), "a hook needs something above");
        Carcass carcass = hang(helper, player, EntityType.COW, Animals.ROPE_HOOK.get());
        player.click(hook);
        helper.assertValueEqual(player.messages.getLast(), "aeolian.hook.bring_one", "message for empty hands");
        kill(helper, spawn(helper, EntityType.PIG, 0, 0));
        Carcass pig = found(helper).stream().filter(other -> other != carcass).findFirst().orElseThrow();
        pig.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        player.click(hook);
        helper.assertTrue(Carcass.carriedBy(player) == pig && player.messages.getLast().equals("aeolian.hook.taken"), "the hook should be taken");
        pig.discard();
        carcass.tick();
        helper.assertTrue(carcass.isHanging(), "it should go on hanging");
        helper.setBlock(HOOK.above(), Blocks.AIR);
        carcass.tick();
        helper.assertFalse(carcass.isHanging(), "it should fall when the beam is gone");
        helper.setBlock(HOOK.above(), Blocks.OAK_LOG);
        helper.setBlock(HOOK, Animals.IRON_HOOK.get());
        helper.setBlock(HOOK.below(), Blocks.STONE);
        carcass.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        player.click(hook);
        helper.assertTrue(!carcass.isHanging() && player.messages.getLast().equals("aeolian.hook.no_room"), "there should be no room");
        helper.succeed();
    }

    private static void butchering(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        AeolianConfig.Preset preset = AeolianConfig.preset();
        TestPlayer player = new TestPlayer(helper);
        Carcass lying = carcass(helper, EntityType.COW);
        player.hold(EarlyGame.FLINT_KNIFE);
        cut(player, lying);
        helper.assertTrue(lying.cuts() == 0 && player.messages.getLast().equals("aeolian.carcass.needs_hook"), "it has to hang first");
        lying.discard();

        int meat = preset.carcassMeat.get();
        for (Item blade : List.of(EarlyGame.FLINT_KNIFE.get(), Iron.CLEAVER.get())) {
            boolean cleaver = blade == Iron.CLEAVER.get();
            for (EntityType<? extends Mob> type : List.of(EntityType.COW, EntityType.PIG, EntityType.SHEEP)) {
                Carcass carcass = hang(helper, player, type, Animals.IRON_HOOK.get());
                drops(helper);
                player.hold(blade);
                for (int i = 0; i < preset.carcassCuts.get(); i++) {
                    helper.assertFalse(carcass.isRemoved(), "the carcass should last for " + preset.carcassCuts.get() + " cuts");
                    cut(player, carcass);
                }
                helper.assertTrue(carcass.isRemoved(), "nothing should be left of " + type);
                List<ItemStack> yield = drops(helper);
                Item kind = type == EntityType.COW ? Items.BEEF : type == EntityType.PIG ? Items.PORKCHOP : Items.MUTTON;
                helper.assertValueEqual(count(yield, kind), cleaver ? meat : (int) Math.round(meat * preset.knifeShare.get()), "meat from " + type + " with " + blade);
                helper.assertValueEqual(count(yield, Animals.RAW_HIDE), cleaver && type != EntityType.PIG ? preset.carcassHides.get() : 0, "hides from " + type + " with " + blade);
                helper.assertValueEqual(count(yield, Items.BONE), cleaver ? preset.carcassBones.get() : 0, "bones from " + type + " with " + blade);
                helper.assertValueEqual(player.getMainHandItem().getDamageValue(), preset.carcassCuts.get(), "wear of " + blade);
                helper.assertTrue(helper.getBlockState(HOOK).is(Animals.IRON_HOOK), "an iron hook should last");
            }
        }
        int broken = 0;
        int times = 60;
        for (int i = 0; i < times; i++) {
            Carcass carcass = hang(helper, player, EntityType.PIG, Animals.ROPE_HOOK.get());
            player.hold(Iron.CLEAVER);
            while (!carcass.isRemoved()) cut(player, carcass);
            if (helper.getBlockState(HOOK).isAir()) broken++;
            helper.setBlock(HOOK, Blocks.AIR);
        }
        double expected = times * preset.hookBreakChance.get();
        helper.assertTrue(Math.abs(broken - expected) < 5 * Math.sqrt(expected), "broken rope hooks: " + broken + " of " + times);
        drops(helper);
        helper.succeed();
    }

    private static long stainCount(GameTestHelper helper) {
        return BlockPos.betweenClosedStream(plate(helper)).filter(pos -> helper.getLevel().getBlockState(pos).is(Animals.STAIN)).count();
    }

    private static void stains(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        TestPlayer player = new TestPlayer(helper);
        helper.setBlock(FLOOR.above(), Blocks.OAK_TRAPDOOR);
        Carcass clean = hang(helper, player, EntityType.PIG, Animals.IRON_HOOK.get());
        player.hold(Iron.CLEAVER);
        while (!clean.isRemoved()) cut(player, clean);
        helper.assertValueEqual(stainCount(helper), 0L, "stains with a trapdoor below");
        helper.setBlock(FLOOR.above(), Blocks.AIR);
        Carcass messy = hang(helper, player, EntityType.PIG, Animals.IRON_HOOK.get());
        player.hold(Iron.CLEAVER);
        cut(player, messy);
        helper.assertTrue(helper.getBlockState(FLOOR.above()).is(Animals.STAIN), "the first cut should stain the floor below");
        helper.setBlock(FLOOR, Blocks.AIR);
        helper.assertTrue(helper.getBlockState(FLOOR.above()).isAir(), "without a floor there is no stain");
        drops(helper);
        helper.succeed();
    }

    private static void washing(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        for (Direction side : Direction.Plane.HORIZONTAL) helper.setBlock(FLOOR.above().relative(side), Animals.STAIN.get());
        for (int x = 1; x < 6; x++) for (int z = 1; z < 6; z++) if (x == 1 || x == 5 || z == 1 || z == 5) helper.setBlock(new BlockPos(x, 2, z), Blocks.GLASS);
        helper.setBlock(FLOOR.above(), Blocks.WATER);
        helper.succeedWhen(() -> helper.assertValueEqual(stainCount(helper), 0L, "stains in the water"));
    }

    private static void spoiling(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        ServerLevel level = helper.getLevel();
        AeolianConfig.Preset preset = AeolianConfig.preset();
        double keeps = preset.carcassDays.get();
        double coolBelow = preset.coolBelow.get();
        TestPlayer player = new TestPlayer(helper);
        try {
            for (boolean cool : new boolean[] {false, true}) {
                preset.coolBelow.set(cool ? 60.0 : -60.0);
                double factor = cool ? preset.coolFactor.get() : 1;
                Carcass carcass = hang(helper, player, EntityType.COW, Animals.IRON_HOOK.get());
                double start = 100;
                carcass.getOlder(level, start);
                carcass.getOlder(level, start + keeps / factor - 0.1);
                helper.assertFalse(carcass.isSpoilt(), "it should still be good, cool " + cool);
                carcass.getOlder(level, start + keeps / factor + 0.1);
                helper.assertTrue(carcass.isSpoilt(), "it should be spoilt, cool " + cool);
                player.hold(Iron.CLEAVER);
                drops(helper);
                for (int i = 0; i < 4; i++) cut(player, carcass);
                List<ItemStack> yield = drops(helper);
                helper.assertTrue(count(yield, Food.SPOILED_FOOD) > 0 && count(yield, Items.BEEF) == 0 && count(yield, Animals.RAW_HIDE) == 0, "a spoilt carcass gives " + yield);
                carcass.getOlder(level, start + 2 * keeps / factor + 0.1);
                helper.assertTrue(carcass.isRemoved() && count(drops(helper), Items.BONE) == preset.carcassBones.get(), "only bones should be left");
            }
        } finally {
            preset.coolBelow.set(coolBelow);
        }
        // Meat is as old as the carcass it comes from.
        double today = WorldState.get(level.getServer()).calendarDay();
        ItemStack fresh = Food.aged(new ItemStack(Items.BEEF), today, 0);
        helper.assertValueEqual(Food.daysLeft(fresh, today) - Food.daysLeft(Food.aged(new ItemStack(Items.BEEF), today, 1), today), 1, "days that meat of an old carcass keeps less");
        helper.succeed();
    }

    private static void saving(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        Carcass carcass = hang(helper, player, EntityType.PIG, Animals.IRON_HOOK.get());
        player.hold(Iron.CLEAVER);
        cut(player, carcass);
        carcass.age = 1.5;
        TagValueOutput saved = TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess());
        carcass.saveWithoutId(saved);
        Carcass loaded = new Carcass(Animals.CARCASS.get(), level);
        loaded.load(TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), saved.buildResult()));
        helper.assertTrue(loaded.animal() == EntityType.PIG && loaded.cuts() == 1 && loaded.isHanging() && loaded.hangsOn(helper.absolutePos(HOOK)) && loaded.age == 1.5, "a carcass should be the same after loading");
        helper.assertValueEqual(loaded.getBbHeight(), carcass.getBbHeight(), "height after loading");
        carcass.discard();
        drops(helper);
        helper.succeed();
    }

    private static void wolves(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        ServerLevel level = helper.getLevel();
        AeolianConfig.Preset preset = AeolianConfig.preset();
        Carcass eaten = carcass(helper, EntityType.PIG);
        for (int i = 0; i < preset.wolfMealSeconds.get(); i++) {
            helper.assertFalse(eaten.isRemoved(), "a meal should last " + preset.wolfMealSeconds.get() + " seconds, not " + i);
            eaten.chew(level);
        }
        helper.assertTrue(eaten.isRemoved(), "the wolf should be done");

        Carcass carcass = carcass(helper, EntityType.SHEEP);
        Wolf tame = spawn(helper, EntityType.WOLF, -2, -2);
        tame.setTame(true, false);
        EatCarcassGoal goal = new EatCarcassGoal(tame);
        for (int i = 0; i < 80; i++) helper.assertFalse(goal.canUse(), "a tame wolf should wait for its bowl");
        Wolf wild = spawn(helper, EntityType.WOLF, 2, 2);
        wild.setNoAi(false);
        helper.succeedWhen(() -> helper.assertTrue(carcass.cuts() > 0, "the wild wolf should eat"));
    }

    /** Above a hole with water, looking down. */
    private static TestPlayer atWater(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        helper.setBlock(FLOOR, Blocks.WATER);
        helper.setBlock(FLOOR.below(), Blocks.STONE);
        TestPlayer player = new TestPlayer(helper);
        Vec3 at = helper.absolutePos(FLOOR.above()).getBottomCenter();
        player.snapTo(at.x, at.y + 0.5, at.z, 0, 90);
        helper.assertTrue(Thirst.lookedAt(player) != null, "the player should see the water");
        return player;
    }

    private static void use(TestPlayer player) {
        player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
    }

    private static void waterskin(GameTestHelper helper) {
        int full = AeolianConfig.preset().waterskinDrinks.get();
        TestPlayer player = atWater(helper);
        player.hold(Animals.WATERSKIN);
        use(player);
        ItemStack skin = player.getMainHandItem();
        helper.assertTrue(WaterskinItem.drinks(skin) == full && !skin.has(EarlyGame.CLEAN_WATER.get()), "a river should fill it with untreated water");
        Thirst.setWater(player, 10);
        player.setXRot(0);
        use(player);
        helper.assertTrue(player.isUsingItem(), "the player should drink");
        player.stopUsingItem();
        for (ItemStack drink : List.of(skin, EarlyGame.CLAY_WATER_BUCKET.toStack(), EarlyGame.CLAY_CLEAN_WATER_BUCKET.toStack())) {
            player.gulps = 0;
            for (int left = drink.getUseDuration(player); left > 0; left--) drink.onUseTick(player.level(), player, left);
            helper.assertTrue(player.gulps > 3, "drinking from " + drink + " should be heard: " + player.gulps);
        }
        skin.getItem().finishUsingItem(skin, player.level(), player);
        helper.assertTrue(WaterskinItem.drinks(skin) == full - 1 && Thirst.water(player) == 10 + AeolianConfig.preset().waterPerDrink.get(), "one drink should be gone");

        BlockPos pot = helper.absolutePos(FLOOR.offset(2, 1, 2));
        player.level().setBlockAndUpdate(pot, EarlyGame.CLAY_POT.get().defaultBlockState());
        player.hold(EarlyGame.CLAY_CLEAN_WATER_BUCKET).click(pot);
        player.hold(Animals.WATERSKIN).click(pot);
        skin = player.getMainHandItem();
        int poured = WaterskinItem.drinks(skin);
        helper.assertTrue(poured > 0 && poured < full && skin.has(EarlyGame.CLEAN_WATER.get()), "the pot should fill it with clean water: " + poured);
        WaterskinItem.fill(skin, 1, false);
        helper.assertFalse(skin.has(EarlyGame.CLEAN_WATER.get()), "one dirty drink should spoil it");
        helper.succeed();
    }

    private static ItemStack craft(GameTestHelper helper, List<ItemStack> left, ItemStack... grid) {
        CraftingInput input = CraftingInput.of(3, 3, List.of(grid));
        return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).map(recipe -> {
            left.addAll(recipe.value().getRemainingItems(input));
            return recipe.value().assemble(input);
        }).orElse(ItemStack.EMPTY);
    }

    private static void wool(GameTestHelper helper) {
        TestPlayer player = atWater(helper);
        Sheep sheep = spawn(helper, EntityType.SHEEP, 2, 2);
        sheep.setColor(DyeColor.RED);
        sheep.shear(helper.getLevel(), SoundSource.PLAYERS, new ItemStack(Items.SHEARS));
        List<ItemStack> shorn = drops(helper);
        helper.assertTrue(!shorn.isEmpty() && shorn.stream().allMatch(stack -> stack.is(Animals.DIRTY_WOOL) && stack.get(DataComponents.BASE_COLOR) == DyeColor.RED), "shearing gives " + shorn);
        sheep.discard();

        player.hold(Items.AIR).setItemInHand(InteractionHand.MAIN_HAND, shorn.getFirst().copyWithCount(2));
        player.setXRot(0);
        use(player);
        helper.assertValueEqual(player.messages.getLast(), "aeolian.wool.wash", "message without water");
        player.setXRot(90);
        use(player);
        helper.assertTrue(player.count(Items.RED_WOOL) == 1 && player.count(Animals.DIRTY_WOOL) == 1, "one click should wash one piece in its colour");

        ItemStack no = ItemStack.EMPTY;
        List<ItemStack> left = new ArrayList<>();
        ItemStack combed = craft(helper, left, Animals.COMB.toStack(), new ItemStack(Items.RED_WOOL), no, no, no, no, no, no, no);
        helper.assertTrue(combed.is(Animals.COMBED_WOOL) && left.stream().anyMatch(stack -> stack.is(Animals.COMB) && stack.getDamageValue() == 1), "the comb should stay and wear: " + left);
        ItemStack last = Animals.COMB.toStack();
        last.setDamageValue(last.getMaxDamage() - 1);
        left.clear();
        craft(helper, left, last, new ItemStack(Items.WHITE_WOOL), no, no, no, no, no, no, no);
        helper.assertTrue(left.stream().allMatch(ItemStack::isEmpty), "the comb should break in the end");

        player.hold(Animals.SPINDLE);
        use(player);
        helper.assertTrue(!player.isUsingItem() && player.messages.getLast().equals("aeolian.wool.comb"), "nothing to spin");
        player.getInventory().add(Animals.COMBED_WOOL.toStack(2));
        use(player);
        helper.assertTrue(player.isUsingItem(), "the player should spin");
        player.stopUsingItem();
        ItemStack spindle = player.getMainHandItem();
        spindle.getItem().finishUsingItem(spindle, player.level(), player);
        helper.assertTrue(player.count(Animals.YARN) == 1 && player.count(Animals.COMBED_WOOL) == 1 && spindle.getDamageValue() == 1, "one yarn from one combed wool");

        ItemStack planks = new ItemStack(Items.OAK_PLANKS);
        ItemStack white = new ItemStack(Items.WHITE_WOOL);
        ItemStack bed = craft(helper, left, no, Animals.BEDDING.toStack(), no, planks, planks, planks, no, no, no);
        helper.assertTrue(bed.is(Items.WHITE_BED), "bedding and planks should make a bed");
        for (boolean on : new boolean[] {true, false}) {
            AeolianConfig.toggle(Part.ANIMALS).set(on);
            try {
                helper.assertValueEqual(craft(helper, left, white, white, white, planks, planks, planks, no, no, no).is(Items.WHITE_BED), !on, "bed from wool with the module " + on);
            } finally {
                AeolianConfig.toggle(Part.ANIMALS).set(true);
            }
        }
        helper.succeed();
    }

    private static void strawMat(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(helper);
        BlockPos foot = helper.absolutePos(FLOOR.above());
        for (ItemLike bed : List.of(Animals.STRAW_MAT_ITEM, Items.WHITE_BED)) {
            boolean mat = bed != Items.WHITE_BED;
            player.setYRot(180);
            player.hold(bed).click(foot.below());
            helper.assertTrue(level.getBlockState(foot).isBed(level, foot, player), bed + " should be a bed for the game");
            player.setRespawnPosition(null, false);
            player.setRespawnPosition(new ServerPlayer.RespawnConfig(LevelData.RespawnData.of(level.dimension(), foot, 0, 0), false), false);
            helper.assertValueEqual(player.getRespawnConfig() == null, mat, "spawn point not set by " + bed);
            if (mat) {
                player.startSleeping(foot);
                StrawMatBlock.lieDown(player);
                helper.assertTrue(player.getY() < foot.getY() + 0.2, "the sleeper should lie on the mat, not above it");
                player.stopSleeping();
            }
            for (Direction side : Direction.values()) level.setBlockAndUpdate(foot.relative(side).getY() == foot.getY() ? foot.relative(side) : foot, Blocks.AIR.defaultBlockState());
        }
        drops(helper);
        helper.succeed();
    }
}
