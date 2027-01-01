package dev.aeolian.earlygame;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.NonNullList;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ModifyRecipeJsonsEvent;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;

/**
 * A vanilla recipe that would skip a step. It only works while the module that replaces it is switched off. The settings are not loaded yet
 * when recipes are, so it can't be left out then; for the same reason the recipe book never shows it.
 */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
record VanillaOnlyRecipe(Part module, CraftingRecipe recipe) implements CraftingRecipe {
    /** Stone and copper pickaxe skip the mould, the furnace skips wrought iron and the brick furnace, a bed from wool skips the yarn, a diamond tool on a stick skips the steel one. */
    static final Map<Identifier, Part> REPLACED = replaced();

    private static Map<Identifier, Part> replaced() {
        Map<Identifier, Part> all = new HashMap<>();
        for (String name : List.of("stone_pickaxe", "copper_pickaxe", "furnace")) all.put(Identifier.withDefaultNamespace(name), Part.EARLYGAME);
        for (String tool : List.of("pickaxe", "axe", "shovel", "hoe", "sword", "spear")) all.put(Identifier.withDefaultNamespace("diamond_" + tool), Part.STEEL);
        for (DyeColor color : DyeColor.values()) all.put(Identifier.withDefaultNamespace(color.getName() + "_bed"), Part.ANIMALS);
        return Map.copyOf(all);
    }

    private static final MapCodec<VanillaOnlyRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.xmap(Part::valueOf, Part::name).fieldOf("module").forGetter(VanillaOnlyRecipe::module),
            Recipe.CODEC.comapFlatMap(recipe -> recipe instanceof CraftingRecipe crafting ? DataResult.success(crafting) : DataResult.<CraftingRecipe>error(() -> "Not a crafting recipe"), crafting -> crafting)
                    .fieldOf("recipe").forGetter(VanillaOnlyRecipe::recipe)
    ).apply(i, VanillaOnlyRecipe::new));
    static final RecipeSerializer<VanillaOnlyRecipe> SERIALIZER = new RecipeSerializer<>(CODEC, StreamCodec.composite(
            NeoForgeStreamCodecs.enumCodec(Part.class), VanillaOnlyRecipe::module,
            Recipe.STREAM_CODEC.map(recipe -> (CraftingRecipe) recipe, crafting -> crafting), VanillaOnlyRecipe::recipe, VanillaOnlyRecipe::new));

    @SubscribeEvent
    static void onLoad(ModifyRecipeJsonsEvent event) {
        Map<Identifier, JsonElement> recipes = event.getRecipeJsons();
        REPLACED.forEach((id, module) -> {
            JsonElement original = recipes.get(id);
            if (original == null) return;
            JsonObject gated = new JsonObject();
            gated.addProperty("type", Aeolian.id("vanilla_only").toString());
            gated.addProperty("module", module.name());
            gated.add("recipe", original);
            recipes.put(id, gated);
        });
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !AeolianConfig.enabled(module) && recipe.matches(input, level);
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        return recipe.assemble(input);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        return recipe.getRemainingItems(input);
    }

    @Override
    public RecipeSerializer<VanillaOnlyRecipe> getSerializer() {
        return SERIALIZER;
    }

    @Override
    public CraftingBookCategory category() {
        return recipe.category();
    }

    /** Special recipes are the ones that don't belong in the recipe book. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return "";
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }
}
