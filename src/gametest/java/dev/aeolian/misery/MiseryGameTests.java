package dev.aeolian.misery;

import dev.aeolian.body.Thirst;
import dev.aeolian.caves.AirProbe;
import dev.aeolian.caves.CaveGameTests;
import dev.aeolian.caves.Caves;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.Season;
import dev.aeolian.core.WorldState;
import dev.aeolian.earlygame.EarlyGame;
import dev.aeolian.earlygame.FellingGameTests;
import dev.aeolian.gametest.TestPlayer;
import dev.aeolian.mixin.FoodDataAccessor;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.ModConfigSpec;

/** The rules of docs/MISERY.md. Those about players are asked directly, because a player of the tests has no ticks of its own. */
public final class MiseryGameTests {
    public static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

    static {
        TESTS.put("misery_has_its_own_numbers", MiseryGameTests::numbers);
        TESTS.put("misery_cuts_bleed_until_bandaged", MiseryGameTests::bleeding);
        TESTS.put("misery_falls_break_legs", MiseryGameTests::legs);
        TESTS.put("misery_infections_kill_without_rest", helper -> FellingGameTests.onPlate(helper, MiseryGameTests::infection));
        TESTS.put("misery_health_comes_back_slowly", helper -> FellingGameTests.onPlate(helper, MiseryGameTests::healing));
        TESTS.put("misery_loads_slow_down", MiseryGameTests::load);
        TESTS.put("misery_nobody_stays_awake", MiseryGameTests::fatigue);
        TESTS.put("misery_the_tired_hear_things", helper -> FellingGameTests.onPlate(helper, MiseryGameTests::imagination));
        TESTS.put("misery_food_and_scurvy", MiseryGameTests::diet);
        TESTS.put("misery_the_sun_burns", helper -> FellingGameTests.onPlate(helper, MiseryGameTests::heat));
        TESTS.put("misery_fires_use_up_the_air", helper -> FellingGameTests.onPlate(helper, MiseryGameTests::smoke));
        TESTS.put("misery_a_torch_lights_the_way", helper -> FellingGameTests.onPlate(helper, MiseryGameTests::handLight));
        TESTS.put("misery_torches_burn_down", helper -> FellingGameTests.onPlate(helper, MiseryGameTests::torches));
        TESTS.put("misery_the_dark_is_dangerous", helper -> FellingGameTests.onPlate(helper, MiseryGameTests::darkness));
        TESTS.put("misery_monsters_are_stronger_and_listen", helper -> FellingGameTests.onPlate(helper, MiseryGameTests::monsters));
        TESTS.put("misery_zombies_dig_through_wood", helper -> FellingGameTests.onPlate(helper, (h, foot) -> digging(h, foot, Blocks.OAK_PLANKS, true)));
        TESTS.put("misery_zombies_dont_dig_through_stone", helper -> FellingGameTests.onPlate(helper, (h, foot) -> digging(h, foot, Blocks.COBBLESTONE, false)));
        TESTS.put("misery_zombies_bring_down_ceilings", helper -> CaveGameTests.withPillar(helper, MiseryGameTests::undermining));
        TESTS.put("misery_wolves_hunt_in_winter", helper -> FellingGameTests.onPlate(helper, MiseryGameTests::wolves));
        TESTS.put("misery_animals_are_shy", helper -> FellingGameTests.onPlate(helper, MiseryGameTests::shy));
        TESTS.put("misery_animals_take_time", helper -> FellingGameTests.onPlate(helper, MiseryGameTests::livestock));
        TESTS.put("misery_harvests_use_up_the_soil", helper -> FellingGameTests.onPlate(helper, MiseryGameTests::soil));
        TESTS.put("misery_fields_grow_slowly", helper -> FellingGameTests.onPlate(helper, MiseryGameTests::growth));
        TESTS.put("misery_warns_of_a_start_in_the_ice", MiseryGameTests::start);
        TESTS.put("misery_the_dead_wake_up_far_away", MiseryGameTests::death);
        TESTS.put("misery_remedies_can_be_made", MiseryGameTests::remedies);
    }

    private MiseryGameTests() {}

    private static <T> void with(ModConfigSpec.ConfigValue<T> setting, T value, Runnable test) {
        T usual = setting.get();
        setting.set(value);
        try {
            test.run();
        } finally {
            setting.set(usual);
        }
    }

    private static void near(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) <= 0.03 * Math.abs(expected) + 1e-6, what + " should be about " + expected + ", not " + actual);
    }

    /** Healthy, fed and watered. */
    private static TestPlayer player(GameTestHelper helper) {
        TestPlayer player = new TestPlayer(helper);
        player.getFoodData().setFoodLevel(20);
        return player;
    }

    private static TestPlayer player(GameTestHelper helper, BlockPos foot) {
        TestPlayer player = player(helper);
        player.snapTo(foot.getX() + 0.5, foot.getY(), foot.getZ() + 0.5);
        return player;
    }

    private static void seconds(TestPlayer player, int count, Consumer<TestPlayer> tick) {
        for (int i = 0; i < count; i++) {
            player.tickCount += 20;
            tick.accept(player);
        }
    }

    private static void use(TestPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack.getItem().finishUsingItem(stack, player.level(), player));
    }

    private static <T extends Mob> T spawn(ServerLevel level, EntityType<T> type, double x, double y, double z) {
        T mob = type.create(level, EntitySpawnReason.COMMAND);
        mob.snapTo(x, y, z);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return mob;
    }

    private static void numbers(GameTestHelper helper) {
        double winter = AeolianConfig.preset().winter.get();
        int smoke = AeolianConfig.preset().hardship.smokeSpace.get();
        AeolianConfig.usePreset("normal");
        double usual = AeolianConfig.preset().winter.get();
        int none = AeolianConfig.preset().hardship.smokeSpace.get();
        AeolianConfig.usePreset(MiseryDefaults.NAME);
        helper.assertValueEqual(List.of(winter, usual), List.of(-28.0, -24.0), "winter in Misery and in the normal game");
        helper.assertValueEqual(List.of(smoke, none), List.of(400, 0), "the largest room that a fire fills with smoke");
        helper.succeed();
    }

    // --- the body

    private static void bleeding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Hardship numbers = Misery.numbers();
        TestPlayer player = player(helper);
        DamageSource arrow = level.damageSources().arrow(null, null);
        with(numbers.bleedPerDamage, 1.0, () -> {
            Wounds.hit(player, level.damageSources().inFire(), 5);
            helper.assertFalse(Wounds.bleeds(player), "fire must not cut");
            Wounds.hit(player, arrow, 2);
        });
        helper.assertTrue(Wounds.bleeds(player), "an arrow should cut");
        seconds(player, 100, Wounds::tick);
        near(helper, player.damage, 10, "damage from 100 seconds of bleeding");
        Wounds.bleed(player);
        helper.assertValueEqual(player.getEffect(Misery.BLEEDING).getAmplifier(), 1, "how bad a second wound is");
        helper.assertValueEqual(Fatigue.keepsAwake(player), "aeolian.sleep.bleeding", "what keeps a bleeding player awake");
        helper.assertTrue(Wounds.needs(player, RemedyItem.Kind.BANDAGE), "somebody who bleeds needs a bandage");
        with(numbers.dirtyBandage, 0.0, () -> use(player, Misery.BANDAGE.toStack()));
        helper.assertTrue(!Wounds.bleeds(player) && Wounds.infection(player) == 0 && player.getMainHandItem().isEmpty(), "a clean bandage should end it and be used up");
        use(player, Misery.BANDAGE.toStack());
        helper.assertTrue(player.has(Misery.BANDAGE.get()), "nobody should waste a bandage");
        helper.assertTrue(player.messages.contains("aeolian.misery.bleeding"), "the first wound should explain itself");
        helper.succeed();
    }

    private static void legs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Hardship numbers = Misery.numbers();
        TestPlayer player = player(helper);
        double well = Vigour.speed(player);
        helper.assertTrue(Vigour.canRun(player), "a healthy player should be able to run");
        with(numbers.legPerDamage, 0.5, () -> Wounds.hit(player, level.damageSources().fall(), 2));
        helper.assertTrue(player.hasEffect(Misery.BROKEN_LEG), "a long fall should break a leg");
        near(helper, Vigour.speed(player), well * numbers.legSpeed.get(), "speed with a broken leg");
        helper.assertFalse(Vigour.canRun(player), "nobody runs on a broken leg");
        player.jumpFromGround();
        near(helper, player.damage, numbers.legJumpDamage.get(), "damage from a jump");
        helper.assertValueEqual(player.getEffect(Misery.BROKEN_LEG).getDuration(), 72000, "ticks until it heals on its own");
        use(player, Misery.SPLINT.toStack());
        helper.assertTrue(!player.hasEffect(Misery.BROKEN_LEG) && player.getEffect(Misery.SPLINTED_LEG).getDuration() == 24000, "a splint should make it one day");
        near(helper, Vigour.speed(player), well * numbers.splintSpeed.get(), "speed with a splint");

        // Milk cures everything in the normal game.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MILK_BUCKET));
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
        player.startUsingItem(InteractionHand.MAIN_HAND);
        player.getUseItem().finishUsingItem(level, player);
        helper.assertTrue(player.hasEffect(Misery.SPLINTED_LEG) && !player.hasEffect(MobEffects.POISON), "milk should cure poison, but no legs");
        helper.succeed();
    }

    private static void infection(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        Hardship numbers = Misery.numbers();
        TestPlayer player = player(helper, foot);
        Husk husk = EntityType.HUSK.create(level, EntitySpawnReason.COMMAND);
        with(numbers.bleedPerDamage, 0.0, () -> with(numbers.biteChance, 1.0, () -> Wounds.hit(player, level.damageSources().mobAttack(husk), 1)));
        double first = Wounds.infection(player);
        helper.assertTrue(first > 0, "a bite should get infected");
        int minutes = (int) ((1 - first) * numbers.feverMinutes.get());
        seconds(player, minutes * 60 - 60, Wounds::tick);
        helper.assertTrue(player.damage == 0 && Wounds.infection(player) > Wounds.HIGH_FEVER, "a high fever, but no damage before the time is up");
        helper.assertValueEqual(player.getEffect(Misery.FEVER).getAmplifier(), 2, "the last stage");
        seconds(player, 180, Wounds::tick);
        helper.assertTrue(player.damage >= 20, "it should kill in the end, damage was " + player.damage);

        level.setBlockAndUpdate(foot.east(2), Blocks.CAMPFIRE.defaultBlockState());
        double worst = Wounds.infection(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, Misery.HERB_DRESSING.toStack());
        use(player, player.getMainHandItem());
        near(helper, Wounds.infection(player), worst - numbers.dressingCures.get(), "the infection after a dressing with herbs");
        player.getFoodData().setFoodLevel(2);
        double hungry = Wounds.infection(player);
        seconds(player, 30, Wounds::tick);
        helper.assertTrue(Wounds.infection(player) > hungry, "a hungry body can't fight it");
        player.getFoodData().setFoodLevel(20);
        seconds(player, (int) (numbers.restMinutes.get() * 60), Wounds::tick);
        helper.assertTrue(Wounds.infection(player) == 0 && !player.hasEffect(Misery.FEVER), "rest beside a fire should cure it");
        helper.succeed();
    }

    private static void healing(GameTestHelper helper, BlockPos foot) {
        TestPlayer player = player(helper, foot);
        helper.assertValueEqual(player.heals(), 0F, "what the game itself heals");
        Hardship numbers = Misery.numbers();
        with(numbers.healSeconds, 1.0, () -> {
            player.setHealth(5);
            seconds(player, 5, Wounds::tick);
            helper.assertValueEqual(player.getHealth(), 10F, "health after five times of healing");
            player.getFoodData().setFoodLevel(numbers.healFood.get() - 1);
            seconds(player, 5, Wounds::tick);
            helper.assertValueEqual(player.getHealth(), 10F, "health of a hungry player");
            player.getFoodData().setFoodLevel(20);
            Thirst.setWater(player, 0);
            seconds(player, 5, Wounds::tick);
            helper.assertValueEqual(player.getHealth(), 10F, "health of a thirsty player");
        });
        helper.succeed();
    }

    private static void load(GameTestHelper helper) {
        Hardship numbers = Misery.numbers();
        TestPlayer player = player(helper);
        near(helper, Vigour.speed(player), 1, "speed with nothing");
        player.getInventory().add(new ItemStack(Items.COBBLESTONE, 40));
        near(helper, Burden.load(player), 40, "load of 40 stones");
        near(helper, Vigour.speed(player), 1, "speed with 40 stones");
        for (int i = 0; i < 3; i++) player.getInventory().add(new ItemStack(Items.COBBLESTONE, 64));
        near(helper, Burden.load(player), 232, "load of four stacks");
        helper.assertTrue(Vigour.speed(player) < 0.35, "four stacks of stone should nearly stop you, but the speed is " + Vigour.speed(player));
        helper.assertTrue(Burden.sinks(player) && !Vigour.canRun(player), "nobody runs or swims with that");
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        double empty = Burden.of(box);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.COBBLESTONE, 64))));
        near(helper, Burden.of(box), empty + 64, "a box with a stack of stone");
        helper.assertTrue(Burden.of(new ItemStack(Items.IRON_CHESTPLATE)) > 5 && Burden.of(new ItemStack(Items.WHEAT_SEEDS, 64)) < 1, "iron is heavy, seeds are not");
        player.getInventory().clearContent();
        near(helper, Vigour.speed(player), 1, "speed after dropping everything");
        helper.assertTrue(numbers.loadFree.get() < numbers.loadRun.get(), "it should slow you before it stops you");
        helper.succeed();
    }

    private static void fatigue(GameTestHelper helper) {
        Hardship numbers = Misery.numbers();
        TestPlayer player = player(helper);
        int awake = (int) (numbers.awakeDays.get() * 1200);
        seconds(player, awake / 2, Fatigue::tick);
        near(helper, Fatigue.tiredness(player), 0.5, "tiredness half way");
        helper.assertTrue(Vigour.canRun(player) && Vigour.work(player) == 1, "nobody is tired yet");
        seconds(player, awake / 2 + 60, Fatigue::tick);
        helper.assertTrue(player.hasEffect(MobEffects.BLINDNESS) && player.messages.contains("aeolian.tired.nodded_off"), "they should nod off now");
        helper.assertFalse(Vigour.canRun(player), "too tired to run");
        near(helper, Vigour.work(player), numbers.tiredWork.get(), "working speed when tired");
        player.tickCount = 15;
        helper.assertTrue(Fatigue.eyelids(player, 0) > 0.9, "the eyes should fall shut");

        player.setHealth(10);
        Fatigue.slept(player, true);
        near(helper, Fatigue.tiredness(player), numbers.matRest.get(), "tiredness after a night on straw");
        helper.assertValueEqual(player.getFoodData().getFoodLevel(), 20 - numbers.sleepFood.get(), "food in the morning");
        helper.assertValueEqual(Thirst.water(player), Thirst.FULL - numbers.sleepWater.get(), "water in the morning");
        helper.assertValueEqual(player.getHealth(), 14F, "health in the morning");
        Fatigue.slept(player, false);
        helper.assertValueEqual(Fatigue.tiredness(player), 0.0, "tiredness after a night in bed");
        player.getFoodData().setFoodLevel(numbers.sleepFood.get());
        Thirst.setWater(player, Thirst.FULL);
        helper.assertValueEqual(Fatigue.keepsAwake(player), "aeolian.sleep.hungry", "what keeps somebody awake who would starve in the morning");
        player.getFoodData().setFoodLevel(numbers.sleepFood.get() + 1);
        helper.assertTrue(Fatigue.keepsAwake(player) == null, "with a little more they can sleep");
        Thirst.setWater(player, numbers.sleepWater.get());
        helper.assertValueEqual(Fatigue.keepsAwake(player), "aeolian.sleep.thirsty", "what keeps somebody awake who would have no water left");
        helper.succeed();
    }

    private static void turn(TestPlayer player, float yaw, int ticks) {
        player.setYRot(yaw);
        for (int i = 0; i < ticks; i++) if (Imagination.now(player) != null) Imagination.goOn(player);
    }

    /** They hear something behind them, and turn round. */
    private static List<String> turnsRound(TestPlayer player, Imagination.Kind kind) {
        player.messages.clear();
        player.setYRot(0);
        Imagination.begin(player, kind);
        player.messages.clear();
        turn(player, 0, 40);
        if (!player.messages.isEmpty()) throw new IllegalStateException("wondered without looking");
        turn(player, 180, 40);
        return List.copyOf(player.messages);
    }

    private static void imagination(GameTestHelper helper, BlockPos foot) {
        TestPlayer player = player(helper, foot);
        with(Misery.numbers().imaginePerMinute, 60.0, () -> {
            Misery.set(player, Misery.TIREDNESS, Misery.numbers().imagineFrom.get());
            seconds(player, 200, Imagination::maybe);
            helper.assertTrue(Imagination.now(player) == null, "nobody imagines things before they are really tired");
            Misery.set(player, Misery.TIREDNESS, 1);
            // There are no trees here, so the figure can't come and it takes another second.
            seconds(player, 20, who -> {
                if (Imagination.now(who) == null) Imagination.maybe(who);
            });
            helper.assertTrue(Imagination.now(player) != null, "who can't stay awake should imagine something");
        });

        // With a cow standing there, it was the cow.
        Cow cow = spawn(helper.getLevel(), EntityType.COW, player.getX(), player.getY(), player.getZ() - 1.5);
        cow.setNoAi(true);
        helper.assertValueEqual(turnsRound(player, Imagination.Kind.NAME), List.of(), "thoughts of somebody who finds a cow behind them");
        cow.discard();
        helper.assertValueEqual(turnsRound(player, Imagination.Kind.NAME), List.of("aeolian.imagined.name"), "thoughts of somebody who finds nobody behind them");
        helper.assertValueEqual(turnsRound(player, Imagination.Kind.NAME), List.of(), "thoughts the second time");

        // Steps come between their own, and one more after they have stopped.
        player.setYRot(0);
        player.setOnGround(true);
        Imagination.begin(player, Imagination.Kind.STEPS);
        Imagination.Episode episode = Imagination.now(player);
        turn(player, 0, 20);
        helper.assertValueEqual(episode.steps, 0, "steps behind somebody who stands still");
        for (int tick = 0; tick < 40; tick++) {
            player.setPos(player.getX(), player.getY(), player.getZ() + 0.2);
            Imagination.goOn(player);
        }
        int walking = episode.steps;
        helper.assertTrue(walking >= 4 && walking <= 6, "8 blocks should be about 5 steps, not " + walking);
        helper.assertTrue(episode.at.z < player.getZ() - 3, "they should come from behind");
        turn(player, 0, 20);
        helper.assertValueEqual(episode.steps, walking + 1, "steps after stopping");
        helper.assertTrue(episode.over, "then it should be quiet");
        helper.assertTrue(player.getPersistentData().toString().contains("told_imagined_name") && !player.getPersistentData().toString().contains("told_imagined_steps"), "who never looked round has nothing to wonder about");
        helper.succeed();
    }

    private static void diet(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Hardship numbers = Misery.numbers();
        TestPlayer player = player(helper);
        player.getFoodData().setFoodLevel(5);
        player.getFoodData().setSaturation(0);
        player.getFoodData().eat(new ItemStack(Items.BREAD).get(DataComponents.FOOD));
        helper.assertValueEqual(player.getFoodData().getFoodLevel(), 8, "food after a loaf of bread, 5 in the normal game");
        helper.assertTrue(player.getFoodData().getSaturationLevel() <= numbers.mostSaturation.get(), "nothing keeps you full for long");

        float before = ((FoodDataAccessor) player.getFoodData()).aeolian$exhaustion();
        seconds(player, 60, Diet::tick);
        near(helper, ((FoodDataAccessor) player.getFoodData()).aeolian$exhaustion() - before, 60 * 80 / (numbers.foodDays.get() * 1200), "what a minute at rest costs");

        with(numbers.rawIllness, 1.0, () -> Diet.eat(player, new ItemStack(Items.COOKED_BEEF)));
        helper.assertFalse(player.hasEffect(Thirst.STOMACH_ILLNESS), "cooked meat is fine");
        with(numbers.rawIllness, 1.0, () -> Diet.eat(player, new ItemStack(Items.BEEF)));
        helper.assertTrue(player.hasEffect(Thirst.STOMACH_ILLNESS), "raw meat should make ill");

        double today = WorldState.get(level.getServer()).elapsed();
        player.setData(Misery.LAST_GREENS, today - numbers.scurvyDays.get() * 0.8);
        Diet.tick(player);
        helper.assertTrue(player.messages.contains("aeolian.misery.scurvy") && !player.hasEffect(Misery.SCURVY), "a warning comes first");
        player.setData(Misery.LAST_GREENS, today - numbers.scurvyDays.get() - 0.1);
        Diet.tick(player);
        helper.assertTrue(player.hasEffect(Misery.SCURVY) && !Wounds.isWell(player), "then scurvy, and nothing heals");
        Diet.eat(player, new ItemStack(Items.CARROT));
        helper.assertTrue(!player.hasEffect(Misery.SCURVY) && Wounds.isWell(player), "a carrot should cure it");

        player.getFoodData().setFoodLevel(numbers.hungryAt.get());
        near(helper, Vigour.work(player), numbers.hungryWork.get(), "working speed when hungry");
        helper.succeed();
    }

    private static void heat(GameTestHelper helper, BlockPos foot) {
        Hardship numbers = Misery.numbers();
        TestPlayer player = player(helper, foot);
        helper.assertValueEqual(List.of(Heat.tooMuch(16.25), Heat.tooMuch(46)), List.of(0.0, 19.5), "degrees that don't count in plains and in a desert");
        with(numbers.hotAbove, Math.clamp(Heat.felt(player) - 10, -100.0, 200.0), () -> {
            seconds(player, (int) (numbers.hotMinutes.get() * 30) + 2, Heat::tick);
            near(helper, Heat.overheating(player), 0.5, "half way to a heat stroke");
            helper.assertTrue(player.messages.contains("aeolian.heat.starts") && !Vigour.canRun(player) && player.damage == 0, "a warning, no running, no damage yet");
            seconds(player, (int) (numbers.hotMinutes.get() * 30) + 30, Heat::tick);
            near(helper, player.damage, 30.0 / numbers.hotDamageSeconds.get(), "damage from 30 seconds of heat stroke");
        });
        with(numbers.hotAbove, 200.0, () -> seconds(player, numbers.coolSeconds.get().intValue() + 1, Heat::tick));
        helper.assertValueEqual(Heat.overheating(player), 0.0, "after cooling down");
        helper.succeed();
    }

    /** A closed room of 3x3x2 around this place. */
    private static void room(ServerLevel level, BlockPos foot, Block wall) {
        for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-2, -1, -2), foot.offset(2, 2, 2))) {
            boolean inside = Math.abs(pos.getX() - foot.getX()) < 2 && Math.abs(pos.getZ() - foot.getZ()) < 2 && pos.getY() >= foot.getY() && pos.getY() < foot.getY() + 2;
            level.setBlock(pos, (inside ? Blocks.AIR : wall).defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static void smoke(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        room(level, foot, Blocks.STONE);
        helper.startSequence().thenWaitUntil(() -> helper.assertValueEqual(level.getBrightness(LightLayer.SKY, foot.above()), 0, "daylight in the room")).thenExecute(() -> smokeInTheDark(helper, foot)).thenSucceed();
    }

    private static void smokeInTheDark(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        helper.assertFalse(AirProbe.isSmoky(level, foot.above()), "a closed room without a fire is fine");
        level.setBlockAndUpdate(foot.east(), Blocks.CAMPFIRE.defaultBlockState());
        helper.assertTrue(AirProbe.isSmoky(level, foot.above()), "a fire should fill it with smoke");
        level.setBlockAndUpdate(foot.west(2), Blocks.OAK_DOOR.defaultBlockState());
        helper.assertFalse(AirProbe.isSmoky(level, foot.above()), "a door lets air in");
        level.setBlockAndUpdate(foot.west(2), Blocks.FURNACE.defaultBlockState());
        helper.assertTrue(AirProbe.isSmoky(level, foot.above()), "closed again");
        level.setBlockAndUpdate(foot.above(2), Blocks.AIR.defaultBlockState());
        helper.assertFalse(AirProbe.isSmoky(level, foot.above()), "a hole in the roof is a chimney");
    }

    // --- the dark

    private static List<BlockPos> glows(ServerLevel level, BlockPos foot) {
        return BlockPos.betweenClosedStream(foot.offset(-8, -1, -8), foot.offset(8, 4, 8)).filter(pos -> level.getBlockState(pos).is(Misery.GLOW)).map(BlockPos::immutable).toList();
    }

    private static void handLight(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = player(helper, foot);
        HandLight.tick(player);
        helper.assertValueEqual(glows(level, foot), List.of(), "lights around empty hands");
        player.hold(Items.TORCH, 2);
        HandLight.tick(player);
        helper.assertValueEqual(glows(level, foot), List.of(foot.above()), "the light of a torch in the hand");
        helper.assertValueEqual(level.getBlockState(foot.above()).getLightEmission(), 15, "its brightness");
        helper.assertTrue(level.getBlockState(foot.above()).isAir(), "it should be nothing but air");
        player.snapTo(foot.getX() + 4.5, foot.getY(), foot.getZ() + 0.5);
        HandLight.tick(player);
        helper.assertValueEqual(glows(level, foot), List.of(foot.offset(4, 1, 0)), "the light after walking four blocks");
        with(Misery.numbers().torchHandMinutes, 0.5, () -> seconds(player, 30, HandLight::tick));
        helper.assertValueEqual(player.count(Items.TORCH), 1, "torches left when the first has burned down");
        player.hold(Items.AIR);
        HandLight.tick(player);
        helper.assertValueEqual(glows(level, foot), List.of(), "lights after putting it away");
        // Left behind by a crash.
        level.setBlockAndUpdate(foot.above(2), Misery.GLOW.get().defaultBlockState());
        level.scheduleTick(foot.above(2), Misery.GLOW.get(), 1);
        helper.startSequence().thenWaitUntil(() -> helper.assertValueEqual(glows(level, foot), List.of(), "forgotten lights")).thenSucceed();
    }

    private static void torches(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = player(helper, foot.west(2));
        BlockPos standing = foot;
        BlockPos hanging = foot.offset(3, 1, 0);
        BlockPos stub = foot.south(4);
        BlockPos old = foot.north(4);
        level.setBlockAndUpdate(foot.offset(4, 1, 0), Blocks.STONE.defaultBlockState());
        double minutes = Misery.numbers().torchMinutes.get();
        with(Misery.numbers().torchMinutes, 0.1, () -> {
            player.hold(Items.TORCH, 8);
            player.click(standing.below());
            helper.assertTrue(level.getBlockState(standing).is(Blocks.TORCH), "the torch should stand");
            player.click(foot.offset(4, 1, 0), Direction.WEST);
            player.click(stub.below());
        });
        level.setBlockAndUpdate(old, Blocks.TORCH.defaultBlockState()); // came with the land
        // For the others, a tenth of a minute is over soon. This one looks as if it had burned for long.
        player.gameMode.destroyBlock(stub);
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(stub).inflate(2));
        helper.assertValueEqual(drops.stream().map(drop -> drop.getItem().getItem()).toList(), List.of(Items.STICK), "what an old torch leaves");
        helper.assertTrue(minutes > 1, "a torch should last");
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(level.getBlockState(standing).is(Misery.BURNT_TORCH), "the torch on the ground should burn down");
            helper.assertTrue(level.getBlockState(hanging).is(Misery.BURNT_WALL_TORCH), "the torch on the wall should burn down");
        }).thenExecute(() -> helper.assertTrue(level.getBlockState(old).is(Blocks.TORCH), "a torch that nobody put up stays")).thenSucceed();
    }

    private static void darkness(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        room(level, foot, Blocks.STONE);
        TestPlayer player = player(helper, foot);
        helper.startSequence().thenWaitUntil(() -> helper.assertValueEqual(level.getBrightness(LightLayer.SKY, foot.above()), 0, "daylight in the room")).thenExecute(() -> with(Misery.numbers().stumbleChance, 1.0, () -> {
            helper.assertValueEqual(Darkness.seen(level, foot.above()), 0.0, "light to see by");
            player.setShiftKeyDown(true);
            Darkness.step(player);
            helper.assertValueEqual(player.damage, 0F, "damage while sneaking");
            player.setShiftKeyDown(false);
            Darkness.step(player);
            helper.assertValueEqual(player.damage, 1F, "damage from a stumble");
            helper.assertTrue(player.messages.contains("aeolian.misery.dark"), "it should explain itself");
            level.setBlockAndUpdate(foot.east(), Blocks.TORCH.defaultBlockState());
        })).thenWaitUntil(() -> helper.assertTrue(level.getBrightness(LightLayer.BLOCK, foot.above()) > 0, "waiting for the torch to shine")).thenExecute(() -> with(Misery.numbers().stumbleChance, 1.0, () -> {
            Darkness.step(player);
            helper.assertValueEqual(player.damage, 1F, "damage with a torch near");
        })).thenSucceed();
        helper.assertValueEqual(Darkness.daylight(level, foot, 1), 1F, "daylight at noon");
    }

    // --- monsters

    private static void monsters(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        Husk husk = spawn(level, EntityType.HUSK, foot.getX() + 6, foot.getY(), foot.getZ() + 0.5);
        near(helper, husk.getMaxHealth(), 26, "health of a husk");
        helper.assertValueEqual(husk.getHealth(), husk.getMaxHealth(), "a new one is unhurt");
        helper.assertTrue(husk.canBreakDoors(), "it should break doors");
        double speed = husk.getAttributeValue(Attributes.MOVEMENT_SPEED);
        Monsters.arm(husk, false);
        near(helper, husk.getAttributeValue(Attributes.MOVEMENT_SPEED), speed, "speed after loading it again");
        husk.setTarget(null);
        helper.assertTrue(Monsters.noise(level, foot, 16) >= 1, "it should hear that");
        husk.discard();
        helper.succeed();
    }

    private static void digging(GameTestHelper helper, BlockPos foot, Block wall, boolean through) {
        ServerLevel level = helper.getLevel();
        room(level, foot, wall);
        Mob prey = spawn(level, EntityType.VILLAGER, foot.getX() + 0.5, foot.getY(), foot.getZ() + 0.5);
        prey.setNoAi(true);
        Husk husk = spawn(level, EntityType.HUSK, foot.getX() + 5.5, foot.getY(), foot.getZ() + 0.5);
        Runnable hunt = () -> {
            husk.setTarget(prey);
            helper.assertTrue(husk.isAlive() && husk.getTarget() == prey, "the husk should hunt");
        };
        Runnable isOpen = () -> {
            hunt.run();
            long gaps = BlockPos.betweenClosedStream(foot.offset(-2, 0, -2), foot.offset(2, 1, 2)).filter(pos -> Math.max(Math.abs(pos.getX() - foot.getX()), Math.abs(pos.getZ() - foot.getZ())) == 2 && level.getBlockState(pos).isAir()).count();
            helper.assertTrue(gaps > 0, "nothing dug yet");
        };
        if (through) {
            helper.startSequence().thenWaitUntil(isOpen).thenExecute(() -> {
                husk.discard();
                prey.discard();
            }).thenSucceed();
            return;
        }
        for (int i = 0; i < 1200; i += 20) helper.runAfterDelay(i, hunt);
        helper.runAfterDelay(1200, () -> {
            for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-2, 0, -2), foot.offset(2, 2, 2))) {
                if (Math.max(Math.abs(pos.getX() - foot.getX()), Math.abs(pos.getZ() - foot.getZ())) == 2) helper.assertTrue(level.getBlockState(pos).is(wall), "stone should hold");
            }
            husk.discard();
            prey.discard();
            helper.succeed();
        });
    }

    /** A zombie digs through the post that holds the ceiling of a hall. */
    private static void undermining(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        for (int y = 1; y < 3; y++) for (int x = -3; x <= 3; x++) for (int z = -1; z <= 1; z++) {
            if (z != 0 || Math.abs(x) == 3) level.setBlockAndUpdate(foot.offset(x, y, z), Blocks.IRON_BARS.defaultBlockState());
        }
        for (int y = 1; level.getBlockState(foot.above(y)).is(Blocks.STONE) && y < 3; y++) level.setBlockAndUpdate(foot.above(y), Caves.SUPPORT_BEAM.get().defaultBlockState());
        Mob prey = spawn(level, EntityType.VILLAGER, foot.getX() + 2.5, foot.getY() + 1, foot.getZ() + 0.5);
        prey.setNoAi(true);
        Husk husk = spawn(level, EntityType.HUSK, foot.getX() - 0.5, foot.getY() + 1, foot.getZ() + 0.5);
        helper.startSequence().thenWaitUntil(() -> {
            husk.setTarget(prey);
            helper.assertTrue(level.getBlockState(foot.above(2)).isAir() || level.getBlockState(foot.above()).isAir(), "the post should be dug through");
        }).thenExecute(() -> CaveGameTests.assertCollapsed(helper, foot));
    }

    private static void wolves(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        Wolf wolf = spawn(level, EntityType.WOLF, foot.getX() + 3.5, foot.getY(), foot.getZ() + 0.5);
        TestPlayer player = player(helper, foot);
        WorldState state = WorldState.get(level.getServer());
        Season season = state.season();
        int day = Season.dayOfSeason(state.calendarDay(), AeolianConfig.DAYS_PER_SEASON.get());
        // All within one tick, because every test shares the calendar.
        state.setSeason(Season.SUMMER, 5);
        boolean summer = Monsters.hunts(wolf, player, level);
        state.setSeason(Season.WINTER, 5);
        boolean winter = Monsters.hunts(wolf, player, level);
        wolf.setTame(true, false);
        boolean tame = Monsters.hunts(wolf, player, level);
        state.setSeason(season, day);
        wolf.discard();
        helper.assertValueEqual(List.of(summer, winter, tame), List.of(false, true, false), "whether a wolf hunts in summer, in winter, and when it is tame");
        helper.succeed();
    }

    // --- farming

    private static void shy(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = player(helper, foot);
        level.addFreshEntity(player);
        Cow cow = spawn(level, EntityType.COW, foot.getX() + 3.5, foot.getY(), foot.getZ() + 0.5);
        helper.assertTrue(Livestock.fears(cow, player), "a wild cow should be afraid");
        player.hold(Items.WHEAT);
        helper.assertFalse(Livestock.fears(cow, player), "but not of somebody with wheat");
        player.hold(Items.AIR);
        player.setShiftKeyDown(true);
        helper.assertFalse(Livestock.fears(cow, player), "or of somebody who sneaks");
        player.setShiftKeyDown(false);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(cow.distanceTo(player) > 7, "it should run")).thenExecute(() -> {
            player.hold(Items.WHEAT);
            player.interactOn(cow, InteractionHand.MAIN_HAND, cow.position());
            player.hold(Items.AIR);
            helper.assertFalse(Livestock.fears(cow, player), "once fed, it trusts people");
            cow.discard();
            player.discard();
        }).thenSucceed();
    }

    private static void livestock(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = player(helper, foot);
        Cow cow = spawn(level, EntityType.COW, foot.getX() + 2.5, foot.getY(), foot.getZ() + 0.5);
        Cow other = spawn(level, EntityType.COW, foot.getX() + 3.5, foot.getY(), foot.getZ() + 0.5);
        cow.removeFreeWill();
        other.removeFreeWill();
        player.hold(Items.BUCKET);
        player.interactOn(cow, InteractionHand.MAIN_HAND, cow.position());
        helper.assertTrue(player.has(Items.MILK_BUCKET), "the first bucket of milk");
        player.hold(Items.BUCKET);
        player.interactOn(cow, InteractionHand.MAIN_HAND, cow.position());
        helper.assertTrue(player.has(Items.BUCKET) && player.messages.contains("aeolian.farming.no_milk"), "no second one on the same day");

        cow.spawnChildFromBreeding(level, other);
        List<Cow> calves = level.getEntitiesOfClass(Cow.class, new AABB(foot).inflate(6), Cow::isBaby);
        helper.assertValueEqual(calves.size(), 1, "calves");
        near(helper, calves.getFirst().getAge(), -Misery.numbers().growUpDays.get() * 24000, "its age in ticks");
        helper.assertTrue(Livestock.trusts(calves.getFirst()), "it knows people");
        cow.setAge(0);
        player.hold(Items.WHEAT);
        player.interactOn(cow, InteractionHand.MAIN_HAND, cow.position());
        helper.assertTrue(player.has(Items.WHEAT) && !cow.isInLove() && player.messages.contains("aeolian.farming.had_young"), "no young again so soon");
        calves.forEach(Entity::discard);
        cow.discard();
        other.discard();
        helper.succeed();
    }

    private static BlockState ripeWheat() {
        return ((CropBlock) Blocks.WHEAT).getStateForAge(CropBlock.MAX_AGE);
    }

    private static void soil(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = player(helper, foot);
        BlockPos crop = foot.east(2);
        BlockPos soil = crop.below();
        with(Misery.numbers().soilUsedUp, 1.0, () -> {
            level.setBlockAndUpdate(soil, Blocks.FARMLAND.defaultBlockState());
            level.setBlockAndUpdate(crop, Blocks.WHEAT.defaultBlockState());
            player.hold(Items.AIR);
            player.gameMode.destroyBlock(crop);
            helper.assertTrue(level.getBlockState(soil).is(Blocks.FARMLAND), "young wheat takes nothing");
            level.setBlockAndUpdate(crop, ripeWheat());
            player.hold(Items.BONE_MEAL, 2);
            level.setBlockAndUpdate(crop, Blocks.WHEAT.defaultBlockState());
            player.click(crop);
            helper.assertTrue(player.count(Items.BONE_MEAL) == 2 && level.getBlockState(crop) == Blocks.WHEAT.defaultBlockState(), "bone meal doesn't make wheat grow");
            level.setBlockAndUpdate(crop, ripeWheat());
            player.gameMode.destroyBlock(crop);
        });
        helper.assertTrue(level.getBlockState(soil).is(Misery.USED_UP_SOIL), "a harvest should use up the soil");
        player.click(soil);
        helper.assertTrue(level.getBlockState(soil).is(Blocks.DIRT) && player.count(Items.BONE_MEAL) == 1, "bone meal should restore it");
        level.setBlockAndUpdate(soil, Misery.USED_UP_SOIL.get().defaultBlockState());
        with(Misery.numbers().soilRestDays, 0.01, () -> level.getBlockState(soil).randomTick(level, soil, level.getRandom()));
        helper.assertTrue(level.getBlockState(soil).is(Blocks.DIRT), "a long rest should restore it too");
        helper.succeed();
    }

    /** Random ticks until this wheat is ripe. */
    private static int ticksUntilRipe(ServerLevel level, BlockPos crop) {
        level.setBlockAndUpdate(crop, Blocks.WHEAT.defaultBlockState());
        for (int i = 0; i < 20000; i++) {
            if (level.getBlockState(crop) == ripeWheat()) return i;
            level.getBlockState(crop).randomTick(level, crop, level.getRandom());
        }
        return -1;
    }

    private static void growth(GameTestHelper helper, BlockPos foot) {
        ServerLevel level = helper.getLevel();
        level.setBlockAndUpdate(foot.below(), Blocks.FARMLAND.defaultBlockState());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(level.getRawBrightness(foot, 0) >= 9, "waiting for light")).thenExecute(() -> with(AeolianConfig.preset().plantsGrow, -100.0, () -> {
            int[] normal = {0};
            with(Misery.numbers().growth, 1.0, () -> {
                for (int i = 0; i < 60; i++) normal[0] += ticksUntilRipe(level, foot);
            });
            int slow = 0;
            for (int i = 0; i < 60; i++) slow += ticksUntilRipe(level, foot);
            double factor = slow / (double) normal[0];
            helper.assertTrue(factor > 2.8 && factor < 5.6, "wheat should take about four times as long, not " + factor);
        })).thenSucceed();
    }

    // --- the rest

    /** Snowy plains at the dawn of the first day, with a forest this far away. */
    private static boolean leadsOut(int forest) {
        return Start.leadsOut(distance -> new Start.Place(distance < forest ? -3.75 : 13.75, true), new Start.Body(0, 0, 20));
    }

    private static boolean strip(boolean land) {
        return Start.leadsOut(distance -> distance >= 100 && distance < 200 ? new Start.Place(13.75, land) : new Start.Place(-3.75, true), new Start.Body(0, 0, 20));
    }

    private static void start(GameTestHelper helper) {
        helper.assertTrue(leadsOut(0) && leadsOut(100), "a start in a forest, or near one, can be survived");
        helper.assertFalse(leadsOut(700), "nobody comes through 700 blocks of ice");
        // A mild strip between ice and ice helps only if you can stand on it.
        helper.assertTrue(strip(true), "a strip of forest is enough");
        helper.assertFalse(strip(false), "nobody makes a fire on the sea");
        with(Misery.numbers().fireMinutes, 0.0, () -> helper.assertTrue(leadsOut(700), "0 minutes should switch it off"));
        helper.succeed();
    }

    private static void death(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Hardship numbers = Misery.numbers();
        BlockPos start = level.getRespawnData().pos();
        RandomSource random = RandomSource.create(7);
        for (int i = 0; i < 50; i++) {
            BlockPos place = Death.choose(level, random);
            double distance = Math.sqrt(Math.pow(place.getX() - start.getX(), 2) + Math.pow(place.getZ() - start.getZ(), 2));
            helper.assertTrue(distance > numbers.wakeNearest.get() - 2 && distance < numbers.wakeFarthest.get() + 2, "a player would wake up " + distance + " blocks away");
            helper.assertFalse(level.getUncachedNoiseBiome(place.getX() >> 2, place.getY() >> 2, place.getZ() >> 2).is(BiomeTags.IS_OCEAN), "nobody should wake up in the sea");
        }
        TestPlayer player = player(helper);
        Death.weaken(player);
        helper.assertValueEqual(List.of(player.getHealth(), player.getFoodData().getFoodLevel(), Thirst.water(player)), List.of(10F, 11, 11), "health, food and water after death");
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        helper.succeed();
    }

    private static void remedies(GameTestHelper helper) {
        ItemStack fibre = EarlyGame.PLANT_FIBRE.toStack();
        craft(helper, Misery.BANDAGE.toStack(), 2, 2, fibre, fibre, fibre, fibre);
        craft(helper, Misery.HERB_DRESSING.toStack(), 3, 1, Misery.BANDAGE.toStack(), new ItemStack(Items.DANDELION), new ItemStack(Items.ALLIUM));
        craft(helper, Misery.SPLINT.toStack(), 3, 1, new ItemStack(Items.STICK), new ItemStack(Items.STICK), Misery.BANDAGE.toStack());
        helper.succeed();
    }

    private static void craft(GameTestHelper helper, ItemStack result, int width, int height, ItemStack... grid) {
        CraftingInput input = CraftingInput.of(width, height, List.of(grid));
        ItemStack made = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
        helper.assertTrue(ItemStack.isSameItem(made, result), result + " should be made, not " + made);
    }
}
