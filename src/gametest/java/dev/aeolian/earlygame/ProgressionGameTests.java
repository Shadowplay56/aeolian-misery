package dev.aeolian.earlygame;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.aeolian.Aeolian;
import dev.aeolian.animals.Animals;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.food.Food;
import dev.aeolian.gametest.TestPlayer;
import dev.aeolian.steel.GraphiteFeature;
import dev.aeolian.steel.Steel;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SingleItemRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;

/**
 * Walks everything a player can do from an empty inventory. The blocks come from the features each biome really generates, drops from
 * really breaking them with each tool, recipes from the recipe manager. The hand work of the steps is a list of rules here,
 * and {@link EarlyGameTests}, {@link IronGameTests}, {@link dev.aeolian.steel.SteelGameTests} and {@link dev.aeolian.animals.AnimalGameTests} prove that each of them works in the world.
 */
public final class ProgressionGameTests {
    public static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

    /** What section 6 of the design hands out in each step. A method, because the items don't exist yet when this class is loaded. */
    private static List<Set<Item>> steps() {
        return List.of(
            items(Items.STICK, Items.FLINT, EarlyGame.FLINT_BLADE),
            items(EarlyGame.FLINT_KNIFE, EarlyGame.PLANT_FIBRE, EarlyGame.ROPE),
            items(EarlyGame.FLINT_AXE),
            items(Items.CRAFTING_TABLE),
            items(EarlyGame.FIRE_DRILL, EarlyGame.PRIMITIVE_CAMPFIRE_ITEM),
            items(EarlyGame.CLAY_POT_ITEM, EarlyGame.CLAY_BUCKET, EarlyGame.CLAY_WATER_BUCKET, EarlyGame.CLAY_CLEAN_WATER_BUCKET, EarlyGame.PICKAXE_MOULD),
            items(EarlyGame.RUBBLE, Items.RAW_COPPER),
            items(EarlyGame.PRIMITIVE_FURNACE_ITEM),
            items(Items.CHARCOAL),
            items(EarlyGame.COPPER_PICKAXE_HEAD, Items.COPPER_PICKAXE),
            items(Iron.CRUMB, Iron.LUMP, Iron.WROUGHT_INGOT),
            items(Items.SHEARS, Iron.CLEAVER),
            items(Iron.BELLOWS_ITEM, Items.FURNACE, Items.IRON_INGOT, Items.IRON_PICKAXE),
            items(Items.ANVIL),
            items(Steel.WIND_FURNACE_ITEM),
            items(Steel.GRAPHITE, Steel.CRUCIBLE),
            items(Steel.FILLED_CRUCIBLE, Steel.RAW_STEEL),
            items(Steel.STEEL_INGOT),
            items(Steel.PICKAXE, Steel.AXE, Steel.SHOVEL, Steel.HOE, Steel.SWORD, Steel.SPEAR),
            items(Items.DIAMOND, Items.DIAMOND_BLOCK),
            items(Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.DIAMOND_SHOVEL, Items.DIAMOND_HOE, Items.DIAMOND_SWORD, Items.DIAMOND_SPEAR));
    }

    /**
     * Ways around a step that are fine: villages can be taken apart, which is the same kind of luck as a loot chest. A furnace from
     * there makes no iron without bellows. Anything else that turns up fails the test.
     */
    private static final Set<String> ALLOWED = Set.of(
            "step 4, crafting_table: breaking the built crafting_table",
            "step 4, acacia_planks: breaking the built acacia_planks",
            "step 4, birch_planks: breaking the built birch_planks",
            "step 4, dark_oak_planks: breaking the built dark_oak_planks",
            "step 4, jungle_planks: breaking the built jungle_planks",
            "step 4, oak_planks: breaking the built oak_planks",
            "step 4, spruce_planks: breaking the built spruce_planks",
            "step 9, charcoal: breaking the built campfire",
            "step 13, furnace: breaking the built furnace with copper_pickaxe",
            "step 20, diamond_block: breaking the built diamond_block with iron_pickaxe");

    static {
        for (ResourceKey<Biome> biome : List.of(Biomes.FOREST, Biomes.DESERT, Biomes.SNOWY_PLAINS, Biomes.SAVANNA)) {
            TESTS.put("steps_1_to_21_can_be_reached_in_" + biome.identifier().getPath(), helper -> reachable(helper, biome));
        }
        TESTS.put("no_vanilla_recipe_or_drop_skips_a_step", ProgressionGameTests::skips);
    }

    private ProgressionGameTests() {}

    private static Set<Item> items(ItemLike... items) {
        return Stream.of(items).map(ItemLike::asItem).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** One way to get something: the items it takes, or nothing for what lies around. */
    private record Source(String name, Predicate<Set<Item>> needs, Set<Item> gives) {}

    private static Predicate<Set<Item>> has(ItemLike item) {
        return have -> have.contains(item.asItem());
    }

    private static Predicate<Set<Item>> hasAny(TagKey<Item> tag) {
        return have -> have.stream().anyMatch(item -> new ItemStack(item).is(tag));
    }

    // --- what a place is made of

    /** Everything the features of a biome put into the world. */
    private static Set<Block> featureBlocks(ServerLevel level, ResourceKey<Biome> biome) {
        RegistryOps<JsonElement> ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        Set<Block> blocks = new HashSet<>();
        for (HolderSet<PlacedFeature> step : level.registryAccess().lookupOrThrow(Registries.BIOME).getValueOrThrow(biome).getGenerationSettings().features()) {
            for (var placed : step) placed.value().getFeatures().forEach(holder -> {
                ConfiguredFeature<?, ?> feature = holder.value();
                if (feature.feature() instanceof DeadTreeFeature) blocks.add(Blocks.STRIPPED_OAK_WOOD);
                if (feature.feature() instanceof GraphiteFeature) blocks.addAll(List.of(Steel.GRAPHITE_ORE.get(), Steel.DEEPSLATE_GRAPHITE_ORE.get()));
                collectStates(ConfiguredFeature.DIRECT_CODEC.encodeStart(ops, feature).getOrThrow(), blocks);
            });
        }
        return blocks;
    }

    private static void collectStates(JsonElement json, Set<Block> into) {
        if (json instanceof JsonArray array) array.forEach(element -> collectStates(element, into));
        if (!(json instanceof JsonObject object)) return;
        object.asMap().forEach((key, value) -> {
            // Those say what a feature looks for, not what it places.
            if (key.equals("target") || key.equals("predicate") || key.equals("if_true")) return;
            if (key.equals("Name")) into.add(BuiltInRegistries.BLOCK.getValue(Identifier.parse(value.getAsString())));
            else collectStates(value, into);
        });
    }

    /** Every item name in a loot table. */
    private static void collectLoot(JsonElement json, Set<Item> into) {
        if (json instanceof JsonArray array) array.forEach(element -> collectLoot(element, into));
        if (!(json instanceof JsonObject object)) return;
        if (object.has("type") && object.has("name") && object.get("type").getAsString().equals("minecraft:item")) into.add(BuiltInRegistries.ITEM.getValue(Identifier.parse(object.get("name").getAsString())));
        object.asMap().values().forEach(value -> collectLoot(value, into));
    }

    // --- breaking

    private static final Map<List<Object>, Set<Item>> BROKEN = new HashMap<>();

    /** What this block gives when it is broken with this tool, tried many times. */
    private static Set<Item> breaking(GameTestHelper helper, TestPlayer player, Block block, Item tool, int times) {
        return BROKEN.computeIfAbsent(List.of(block, tool, times), key -> {
            ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
            Set<Item> found = new HashSet<>();
            for (int i = 0; i < times; i++) {
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tool));
                if (level.getBlockState(pos).getDestroyProgress(player, level, pos) <= 0) break;
                player.gameMode.destroyBlock(pos);
                for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2))) {
                    found.add(drop.getItem().getItem());
                    drop.discard();
                }
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            return found;
        });
    }

    private static List<Source> blockSources(GameTestHelper helper, Collection<Block> blocks, Collection<Item> tools, int times, String kind) {
        TestPlayer player = new TestPlayer(helper);
        List<Source> sources = new ArrayList<>();
        for (Block block : blocks) {
            if (block.defaultBlockState().isAir() || block.defaultBlockState().liquid()) continue;
            Set<Item> byHand = breaking(helper, player, block, Items.AIR, times);
            sources.add(new Source(kind + name(block.asItem() == Items.AIR ? block.getLootTable().map(key -> key.identifier().getPath()).orElse("?") : id(block)), have -> true, byHand));
            for (Item tool : tools) {
                Set<Item> found = new HashSet<>(breaking(helper, player, block, tool, times));
                found.removeAll(byHand);
                if (!found.isEmpty()) sources.add(new Source(kind + name(id(block)) + " with " + id(tool), has(tool), found));
            }
        }
        return sources;
    }

    private static String name(String id) {
        return id.replace("minecraft:", "");
    }

    private static String id(Block block) {
        return name(BuiltInRegistries.BLOCK.getKey(block).toString());
    }

    private static String id(Item item) {
        return name(BuiltInRegistries.ITEM.getKey(item).toString());
    }

    // --- recipes

    private static boolean canFill(List<Ingredient> ingredients, Set<Item> have) {
        return ingredients.stream().allMatch(ingredient -> have.stream().anyMatch(item -> ingredient.test(new ItemStack(item))));
    }

    private static List<Source> recipeSources(ServerLevel level) {
        List<Source> sources = new ArrayList<>();
        for (RecipeHolder<?> holder : level.recipeAccess().getRecipes()) {
            Recipe<?> recipe = holder.value();
            // The replaced recipes match nothing, EarlyGameTests checks that.
            if (recipe instanceof VanillaOnlyRecipe || recipe.placementInfo().isImpossibleToPlace()) continue;
            List<Ingredient> ingredients = recipe.placementInfo().ingredients();
            Predicate<Set<Item>> station;
            ItemStack result;
            if (recipe instanceof CraftingRecipe crafting && (recipe instanceof ShapedRecipe || recipe instanceof ShapelessRecipe)) {
                boolean small = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() <= 2 && shaped.getHeight() <= 2 : ingredients.size() <= 4;
                station = small ? have -> true : has(Items.CRAFTING_TABLE);
                result = crafting.assemble(CraftingInput.EMPTY);
            } else if (recipe instanceof SingleItemRecipe single) {
                station = station(recipe);
                result = single.assemble(new SingleRecipeInput(ItemStack.EMPTY));
                if (result.is(Iron.NEEDS_BELLOWS)) station = station.and(has(Iron.BELLOWS_ITEM));
            } else {
                continue; // dyeing, copying, smithing: none of them makes a new kind of item for these steps
            }
            Predicate<Set<Item>> place = station;
            sources.add(new Source("recipe " + name(holder.id().identifier().toString()), have -> place.test(have) && canFill(ingredients, have), Set.of(result.getItem())));
        }
        return sources;
    }

    private static final Predicate<Set<Item>> TINDER_AND_DRILL = has(EarlyGame.FIRE_DRILL).and(hasAny(EarlyGame.TINDER));

    private static Predicate<Set<Item>> station(Recipe<?> recipe) {
        RecipeType<?> type = recipe.getType();
        if (type == RecipeType.CAMPFIRE_COOKING) return TINDER_AND_DRILL.and(has(EarlyGame.PRIMITIVE_CAMPFIRE_ITEM));
        if (type == RecipeType.SMELTING) return has(Items.FURNACE);
        if (type == RecipeType.BLASTING) return has(Items.BLAST_FURNACE);
        if (type == RecipeType.SMOKING) return has(Items.SMOKER);
        if (type == RecipeType.STONECUTTING) return has(Items.STONECUTTER);
        throw new IllegalStateException("Unknown kind of recipe " + type + " " + (recipe instanceof AbstractCookingRecipe));
    }

    // --- hand work

    private static List<Source> handWork(Set<Block> blocks) {
        Predicate<Set<Item>> fire = TINDER_AND_DRILL.and(has(EarlyGame.PRIMITIVE_CAMPFIRE_ITEM));
        boolean water = blocks.contains(Blocks.WATER);
        boolean naturalRock = blocks.stream().anyMatch(block -> block.defaultBlockState().is(EarlyGame.KNAPPING_STONES));
        boolean rock = blocks.stream().anyMatch(block -> block.defaultBlockState().is(EarlyGame.CRACKS_WHEN_HOT) && !block.defaultBlockState().is(BlockTags.COPPER_ORES));
        boolean copper = blocks.stream().anyMatch(block -> block.defaultBlockState().is(BlockTags.COPPER_ORES));
        boolean cover = blocks.contains(Blocks.DIRT) || blocks.contains(Blocks.SAND);
        return List.of(
                new Source("knapping", has(Items.FLINT).and(have -> naturalRock || have.contains(EarlyGame.LOOSE_ROCK_ITEM.get())), items(EarlyGame.FLINT_BLADE)),
                new Source("filling a clay bucket", has(EarlyGame.CLAY_BUCKET).and(have -> water), items(EarlyGame.CLAY_WATER_BUCKET)),
                new Source("boiling water", fire.and(has(EarlyGame.CLAY_POT_ITEM)).and(has(EarlyGame.CLAY_WATER_BUCKET)), items(EarlyGame.CLAY_CLEAN_WATER_BUCKET)),
                new Source("fire-setting", fire.and(has(EarlyGame.CLAY_WATER_BUCKET)).and(have -> rock), items(EarlyGame.RUBBLE)),
                new Source("fire-setting on copper", fire.and(has(EarlyGame.CLAY_WATER_BUCKET)).and(have -> copper), items(Items.RAW_COPPER)),
                new Source("a covered stack of logs", TINDER_AND_DRILL.and(hasAny(ItemTags.LOGS_THAT_BURN)).and(have -> cover), items(Items.CHARCOAL)),
                new Source("hammering", TINDER_AND_DRILL.and(has(EarlyGame.PRIMITIVE_FURNACE_ITEM)).and(hasAny(EarlyGame.HOT_FUELS)).and(has(Iron.LUMP)).and(has(Iron.HAMMER)).and(have -> naturalRock), items(Iron.WROUGHT_INGOT)),
                new Source("a batch in the wind furnace", TINDER_AND_DRILL.and(has(Steel.WIND_FURNACE_ITEM)).and(hasAny(EarlyGame.HOT_FUELS)).and(has(Steel.FILLED_CRUCIBLE)), items(Steel.RAW_STEEL)),
                new Source("forging and quenching", TINDER_AND_DRILL.and(has(EarlyGame.PRIMITIVE_FURNACE_ITEM)).and(hasAny(EarlyGame.HOT_FUELS)).and(has(Steel.RAW_STEEL)).and(has(Iron.HAMMER)).and(has(Items.ANVIL)).and(has(EarlyGame.CLAY_WATER_BUCKET)), items(Steel.STEEL_INGOT)),
                new Source("the primitive furnace", TINDER_AND_DRILL.and(has(EarlyGame.PRIMITIVE_FURNACE_ITEM)).and(hasAny(EarlyGame.HOT_FUELS)).and(has(Items.RAW_COPPER).or(has(Items.COPPER_INGOT))), items(Items.COPPER_INGOT)),
                new Source("casting", TINDER_AND_DRILL.and(has(EarlyGame.PRIMITIVE_FURNACE_ITEM)).and(hasAny(EarlyGame.HOT_FUELS)).and(has(Items.RAW_COPPER).or(has(Items.COPPER_INGOT))).and(has(EarlyGame.PICKAXE_MOULD)), items(EarlyGame.COPPER_PICKAXE_HEAD)));
    }

    // --- walking

    /** Everything that can be had from these sources without ever touching a forbidden item, and where each thing first came from. */
    private static Map<Item, String> walk(List<Source> sources, Set<Item> forbidden) {
        Map<Item, String> found = new LinkedHashMap<>();
        for (boolean more = true; more; ) {
            more = false;
            Set<Item> have = new HashSet<>(found.keySet());
            for (Source source : sources) {
                if (found.keySet().containsAll(source.gives) || !source.needs.test(have)) continue;
                for (Item item : source.gives) if (!forbidden.contains(item) && found.putIfAbsent(item, source.name) == null) more = true;
            }
        }
        return found;
    }

    private static Set<Item> stepsFrom(int first) {
        return steps().stream().skip(first).flatMap(Set::stream).collect(Collectors.toSet());
    }

    /** What is under the grass everywhere, whatever the biome. Its features add ores, gravel, clay, plants and springs. */
    private static Set<Block> withGround(Set<Block> features, ResourceKey<Biome> biome) {
        Set<Block> blocks = new LinkedHashSet<>(features);
        blocks.addAll(List.of(Blocks.STONE, Blocks.DEEPSLATE));
        blocks.addAll(biome == Biomes.DESERT ? List.of(Blocks.SAND, Blocks.SANDSTONE) : List.of(Blocks.GRASS_BLOCK, Blocks.DIRT));
        return blocks;
    }

    private static void reachable(GameTestHelper helper, ResourceKey<Biome> biome) {
        ServerLevel level = helper.getLevel();
        Set<Block> blocks = withGround(featureBlocks(level, biome), biome);
        List<Source> sources = blockSources(helper, blocks, List.of(EarlyGame.FLINT_KNIFE.get(), EarlyGame.FLINT_AXE.get(), Items.WOODEN_PICKAXE, Items.COPPER_PICKAXE, Items.IRON_PICKAXE, Steel.PICKAXE.get()), 60, "breaking ");
        sources.addAll(recipeSources(level));
        sources.addAll(handWork(blocks));
        sources.addAll(animalSources(level, biome));
        for (int step = 1; step <= steps().size(); step++) {
            // Later steps are out of reach on purpose: nothing may need them.
            Map<Item, String> found = walk(sources, stepsFrom(step));
            for (Item item : steps().get(step - 1)) {
                helper.assertTrue(found.containsKey(item), id(item) + " of step " + step + " can't be reached in " + biome.identifier());
                Aeolian.LOGGER.info("{} step {}: {} from {}", biome.identifier().getPath(), step, id(item), found.get(item));
            }
        }
        helper.succeed();
    }

    /** What the animals of a biome give, large ones as a carcass. A hide takes a cleaver, a hook and a drying rack. */
    private static List<Source> animalSources(ServerLevel level, ResourceKey<Biome> biome) {
        RegistryOps<JsonElement> ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        List<Source> sources = new ArrayList<>();
        for (var spawner : level.registryAccess().lookupOrThrow(Registries.BIOME).getValueOrThrow(biome).getMobSettings().getMobs(MobCategory.CREATURE).unwrap()) {
            EntityType<?> type = spawner.value().type();
            String name = name(EntityType.getKey(type).toString());
            Set<Item> loot = new HashSet<>();
            if (type.getDefaultLootTable().isPresent()) collectLoot(LootTable.DIRECT_CODEC.encodeStart(ops, level.getServer().reloadableRegistries().getLootTable(type.getDefaultLootTable().get())).getOrThrow(), loot);
            if (Animals.leavesHide(type)) {
                loot.removeIf(item -> new ItemStack(item).is(Animals.IN_CARCASS));
                sources.add(new Source("the hide of a " + name, has(Iron.CLEAVER).and(has(Animals.ROPE_HOOK_ITEM)), items(Animals.RAW_HIDE)));
            }
            if (!loot.isEmpty()) sources.add(new Source("killing a " + name, have -> true, loot));
        }
        sources.add(new Source("drying", has(Animals.RAW_HIDE).and(has(Food.DRYING_RACK_ITEM)), items(Items.LEATHER)));
        return sources;
    }

    /** Blocks of every village, ruin and mine, by template. */
    private static Set<Block> structureBlocks(ServerLevel level) {
        Set<Block> blocks = new HashSet<>();
        level.getStructureManager().listTemplates().filter(id -> id.getNamespace().equals("minecraft")).forEach(id -> {
            StructureTemplate template = level.getStructureManager().get(id).orElseThrow();
            CompoundTag saved = template.save(new CompoundTag());
            Stream.concat(saved.getListOrEmpty("palette").stream(), saved.getListOrEmpty("palettes").stream().flatMap(palette -> palette.asList().orElseThrow().stream()))
                    .forEach(state -> state.asCompound().flatMap(tag -> tag.getString("Name")).ifPresent(name -> blocks.add(BuiltInRegistries.BLOCK.getValue(Identifier.parse(name)))));
        });
        return blocks;
    }

    private static List<Source> mobSources(ServerLevel level) {
        RegistryOps<JsonElement> ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        List<Source> sources = new ArrayList<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            if (type.getDefaultLootTable().isEmpty()) continue;
            Set<Item> loot = new HashSet<>();
            collectLoot(LootTable.DIRECT_CODEC.encodeStart(ops, level.getServer().reloadableRegistries().getLootTable(type.getDefaultLootTable().get())).getOrThrow(), loot);
            loot.removeIf(item -> new ItemStack(item).is(LuckyFinds.SKIPS_STEPS)); // EarlyGameTests rolls a table to check that
            if (!loot.isEmpty()) sources.add(new Source("killing a " + name(EntityType.getKey(type).toString()), have -> true, loot));
        }
        return sources;
    }

    private static void skips(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Set<Block> natural = new LinkedHashSet<>();
        level.registryAccess().lookupOrThrow(Registries.BIOME).listElements().filter(biome -> biome.is(net.minecraft.tags.BiomeTags.IS_OVERWORLD))
                .forEach(biome -> natural.addAll(withGround(featureBlocks(level, biome.key()), biome.key())));
        natural.addAll(withGround(Set.of(), Biomes.DESERT));
        Set<Block> built = structureBlocks(level);
        built.removeAll(natural);
        List<Item> tools = List.of(EarlyGame.FLINT_KNIFE.get(), EarlyGame.FLINT_AXE.get(), Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.COPPER_PICKAXE, Items.IRON_PICKAXE, Items.WOODEN_SHOVEL, Items.WOODEN_HOE, Items.SHEARS);
        List<Source> sources = blockSources(helper, natural, tools, 12, "breaking ");
        sources.addAll(blockSources(helper, built, tools, 2, "breaking the built "));
        sources.addAll(mobSources(level));
        sources.addAll(recipeSources(level));
        List<Source> own = new ArrayList<>(handWork(natural));
        sources.stream().filter(source -> source.name.startsWith("recipe aeolian:") || source.name.endsWith(" with aeolian:flint_axe") || source.gives.contains(Iron.CRUMB.get())
                || source.gives.contains(Steel.GRAPHITE.get()) || source.name.equals("recipe anvil")).forEach(own::add);
        sources.removeAll(own);

        // For each step: can one of its things be had with only what earlier steps give, and without the mod's own way to it?
        Set<String> skips = new TreeSet<>();
        for (int step = 2; step <= steps().size(); step++) {
            Set<Item> goals = new LinkedHashSet<>(steps().get(step - 1));
            Set<Item> later = stepsFrom(step - 1);
            if (step == 4) {
                BuiltInRegistries.ITEM.stream().filter(item -> new ItemStack(item).is(ItemTags.LOGS) || new ItemStack(item).is(ItemTags.PLANKS)).forEach(goals::add);
                later.addAll(goals);
            }
            Map<Item, String> earlier = walk(Stream.concat(sources.stream(), own.stream()).toList(), later);
            for (Item item : goals) {
                for (Source source : sources) {
                    if (source.gives.contains(item) && source.needs.test(earlier.keySet())) skips.add("step " + step + ", " + id(item) + ": " + source.name);
                }
            }
        }
        skips.forEach(skip -> Aeolian.LOGGER.info("Skips a step: {}", skip));
        Set<String> unexpected = new TreeSet<>(skips);
        unexpected.removeAll(ALLOWED);
        helper.assertTrue(unexpected.isEmpty(), unexpected.size() + " ways around a step are not on the list: " + unexpected);
        helper.succeed();
    }
}
