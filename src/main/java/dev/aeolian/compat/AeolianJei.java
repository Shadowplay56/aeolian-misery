package dev.aeolian.compat;

import dev.aeolian.Aeolian;
import dev.aeolian.animals.Animals;
import dev.aeolian.caves.Caves;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.earlygame.EarlyGame;
import dev.aeolian.earlygame.Iron;
import dev.aeolian.food.Food;
import dev.aeolian.steel.Steel;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/** Pages for everything that isn't a recipe but done by hand in the world. JEI shows the recipes by itself. */
@JeiPlugin
public final class AeolianJei implements IModPlugin {
    @Override
    public Identifier getPluginUid() {
        return Aeolian.id("early_game");
    }

    @Override
    public void registerRecipes(IRecipeRegistration jei) {
        if (AeolianConfig.enabled(Part.FOOD)) {
            page(jei, "drying", Food.DRYING_RACK_ITEM, Food.DRIED_MEAT, Food.DRIED_FISH, Food.DRIED_FRUIT, Food.SMOKED_MEAT, Food.SMOKED_FISH);
            page(jei, "spoiling", Food.SPOILED_FOOD, Items.CHEST, Items.BARREL);
        }
        if (Animals.enabled()) {
            page(jei, "carcass", Items.BEEF, Items.PORKCHOP, Items.MUTTON, Animals.ROPE_HOOK_ITEM, Animals.IRON_HOOK_ITEM, Iron.CLEAVER, EarlyGame.FLINT_KNIFE);
            page(jei, "hide", Animals.RAW_HIDE, Items.LEATHER);
            page(jei, "waterskin", Animals.WATERSKIN);
            page(jei, "wool", Animals.DIRTY_WOOL, Animals.COMBED_WOOL, Animals.COMB, Animals.SPINDLE, Animals.YARN, Animals.BEDDING, Items.WHITE_BED);
            page(jei, "straw_mat", Animals.STRAW_MAT_ITEM);
        }
        if (AeolianConfig.enabled(Part.CAVES)) {
            page(jei, "support_beam", Caves.SUPPORT_BEAM_ITEM);
            page(jei, "bad_air", Caves.CAGE_ITEM, Items.CANDLE);
        }
        if (AeolianConfig.enabled(Part.BODY)) page(jei, "clothing", Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS);
        if (Steel.enabled()) {
            page(jei, "graphite", Steel.GRAPHITE, Steel.GRAPHITE_ORE, Steel.DEEPSLATE_GRAPHITE_ORE);
            page(jei, "wind_furnace", Steel.WIND_FURNACE_ITEM, Steel.FILLED_CRUCIBLE, Steel.RAW_STEEL);
            page(jei, "forging", Steel.RAW_STEEL, Iron.GLOWING_STEEL, Steel.HOT_STEEL);
            page(jei, "quenching", Steel.HOT_STEEL, Steel.STEEL_INGOT);
            page(jei, "diamond_ore", Items.DIAMOND_ORE, Items.DEEPSLATE_DIAMOND_ORE, Items.DIAMOND);
        }
        if (!AeolianConfig.enabled(Part.EARLYGAME)) return;
        page(jei, "sticks", Items.STICK);
        page(jei, "flint", Items.FLINT);
        page(jei, "knapping", EarlyGame.FLINT_BLADE, EarlyGame.LOOSE_ROCK_ITEM);
        page(jei, "fibre", EarlyGame.PLANT_FIBRE);
        page(jei, "fire", EarlyGame.FIRE_DRILL, EarlyGame.PRIMITIVE_CAMPFIRE_ITEM);
        page(jei, "fire_setting", EarlyGame.RUBBLE, Items.RAW_COPPER);
        page(jei, "water", EarlyGame.CLAY_POT_ITEM, EarlyGame.CLAY_BUCKET, EarlyGame.CLAY_WATER_BUCKET, EarlyGame.CLAY_CLEAN_WATER_BUCKET);
        page(jei, "charcoal", Items.CHARCOAL);
        page(jei, "crumbs", Iron.CRUMB, Iron.LUMP);
        page(jei, "wrought", Iron.GLOWING_CLUMP, Iron.WROUGHT_INGOT, Iron.HAMMER);
        page(jei, "bellows", Iron.BELLOWS_ITEM, Items.FURNACE, Items.IRON_INGOT);
        page(jei, "melting", EarlyGame.PRIMITIVE_FURNACE_ITEM, EarlyGame.PICKAXE_MOULD, EarlyGame.COPPER_PICKAXE_HEAD);
    }

    private static void page(IRecipeRegistration jei, String name, ItemLike... items) {
        for (ItemLike item : items) jei.addIngredientInfo(item, Component.translatable("aeolian.jei." + name));
    }
}
