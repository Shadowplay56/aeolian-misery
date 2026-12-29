package dev.aeolian.core;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.gametest.TestPlayer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;

public final class GuideGameTests {
    public static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

    static {
        TESTS.put("the_guidebook_is_complete", GuideGameTests::complete);
        TESTS.put("everybody_can_ask_for_a_guidebook", GuideGameTests::command);
    }

    private GuideGameTests() {}

    private static List<Component> pages() {
        return Guide.book().get(DataComponents.WRITTEN_BOOK_CONTENT).getPages(false);
    }

    private static int links(GameTestHelper helper, List<Component> pages) {
        int links = 0;
        for (Component page : pages) for (Component text : page.toFlatList()) {
            if (!(text.getStyle().getClickEvent() instanceof ClickEvent.ChangePage(int to)) || to == 1) continue;
            helper.assertTrue(pages.get(to - 1).getString().startsWith(text.getString() + "\n"), text.getString() + " should be on page " + to);
            links++;
        }
        return links;
    }

    /** Other tests may switch parts off at any time. */
    private static int switchedOn() {
        return (int) Guide.CHAPTERS.stream().filter(chapter -> AeolianConfig.enabled(chapter.part())).count();
    }

    private static void complete(GameTestHelper helper) {
        for (Guide.Chapter chapter : Guide.CHAPTERS) {
            helper.assertTrue(Language.getInstance().has(chapter.key()), "no title for " + chapter.name());
            for (int i = 1; i <= chapter.pages() + 1; i++) helper.assertValueEqual(Language.getInstance().has(chapter.key() + "." + i), i <= chapter.pages(), "a text for page " + i + " of " + chapter.name());
        }
        List<Component> all = pages();
        helper.assertValueEqual(links(helper, all), switchedOn(), "chapters in the contents");
        for (Component page : all) helper.assertFalse(page.getString().contains("%"), "a number is missing: " + page.getString());
        int before = switchedOn();
        AeolianConfig.toggle(Part.CAVES).set(false);
        try {
            helper.assertValueEqual(links(helper, pages()), switchedOn(), "chapters without the caves");
            helper.assertTrue(switchedOn() < before, "the caves should be gone");
        } finally {
            AeolianConfig.toggle(Part.CAVES).set(true);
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
        helper.assertTrue(player.has(Items.WRITTEN_BOOK), "the guidebook should be in the inventory");
        for (String other : List.of("season set winter", "wind get", "simulate 1", "perf", "debug body")) {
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
