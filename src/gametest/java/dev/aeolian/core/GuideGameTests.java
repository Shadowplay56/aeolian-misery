package dev.aeolian.core;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.aeolian.gametest.TestPlayer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;

public final class GuideGameTests {
    public static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

    static {
        TESTS.put("the_guidebook_is_complete", GuideGameTests::complete);
        TESTS.put("everybody_can_ask_for_a_guidebook", GuideGameTests::command);
    }

    private GuideGameTests() {}

    /** Every page has a text, and either a picture or recipes that exist. Whether the texts fit can only be seen in a client. */
    private static void complete(GameTestHelper helper) {
        Language texts = Language.getInstance();
        Map<String, RecipeDisplay> recipes = Guide.recipes(helper.getLevel().getServer().getRecipeManager());
        for (Guide.Chapter chapter : Guide.CHAPTERS) {
            helper.assertTrue(texts.has(chapter.key()), "no title for " + chapter.name());
            helper.assertFalse(chapter.iconStack().isEmpty(), "no icon for " + chapter.name());
            helper.assertFalse(texts.has(chapter.key() + "." + (chapter.pages().size() + 1)), "a text without a page in " + chapter.name());
            for (int page = 0; page < chapter.pages().size(); page++) {
                String where = "page " + (page + 1) + " of " + chapter.name();
                helper.assertTrue(texts.has(chapter.key() + "." + (page + 1)), "no text for " + where);
                helper.assertFalse(chapter.text(page).getString().contains("%"), "a number is missing on " + where);
                List<String> shown = chapter.pages().get(page);
                String picture = "/assets/aeolian/" + chapter.picture(page).getPath();
                helper.assertValueEqual(Guide.class.getResource(picture) != null, shown.isEmpty(), "picture " + picture + " on " + where);
                helper.assertTrue(shown.size() <= 3, "too many recipes on " + where);
                for (String recipe : shown) {
                    helper.assertTrue(recipes.get(recipe) instanceof ShapedCraftingRecipeDisplay || recipes.get(recipe) instanceof ShapelessCraftingRecipeDisplay, "the book can't draw " + recipe);
                }
            }
        }
        helper.succeed();
    }

    private static void command(GameTestHelper helper) {
        TestPlayer player = new TestPlayer(helper);
        var commands = helper.getLevel().getServer().getCommands().getDispatcher();
        CommandSourceStack anybody = player.createCommandSourceStack();
        try {
            commands.execute("aeolian guide", anybody);
        } catch (CommandSyntaxException e) {
            helper.fail("everybody should get a guidebook: " + e.getMessage());
        }
        helper.assertTrue(player.has(Guide.BOOK.get()), "the guidebook should be in the inventory");
        for (String other : List.of("season set winter", "wind get", "simulate 1", "perf", "markbuilt ~ ~ ~ ~ ~ ~", "debug body")) {
            try {
                commands.execute("aeolian " + other, anybody);
            } catch (CommandSyntaxException e) {
                continue;
            }
            helper.fail("only operators may use " + other);
        }
        helper.succeed();
    }
}
