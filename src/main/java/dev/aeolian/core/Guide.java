package dev.aeolian.core;

import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig.Part;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** The guidebook: a written book that every player gets once. It leaves out what is switched off, and takes its numbers from the config. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class Guide {
    /**
     * The texts are "aeolian.guide.name" for the title, and "aeolian.guide.name.1" and so on for the pages. A page holds 12 lines, the game cuts
     * off the rest.
     *
     * @param numbers what the texts fill in
     */
    public record Chapter(String name, Part part, int pages, Function<AeolianConfig.Preset, List<Object>> numbers) {
        private Chapter(String name, Part part, int pages) {
            this(name, part, pages, numbers -> List.of());
        }

        public String key() {
            return "aeolian.guide." + name;
        }
    }

    public static final List<Chapter> CHAPTERS = List.of(
            new Chapter("first", Part.EARLYGAME, 4),
            new Chapter("day", Part.DEATH, 2),
            new Chapter("bars", Part.FATIGUE, 2),
            new Chapter("dark", Part.DARKNESS, 2, numbers -> List.of((int) Math.round(numbers.hardship.torchMinutes.get()), (int) Math.round(numbers.hardship.torchHandMinutes.get()))),
            new Chapter("wounds", Part.WOUNDS, 3),
            new Chapter("hunger", Part.HUNGER, 1, numbers -> List.of((int) Math.round(numbers.hardship.scurvyDays.get()))),
            new Chapter("load", Part.BURDEN, 1),
            new Chapter("heat", Part.HEAT, 1),
            new Chapter("monsters", Part.MONSTERS, 2),
            new Chapter("farming", Part.FARMING, 2, numbers -> List.of((int) Math.round(numbers.hardship.soilRestDays.get()))),
            new Chapter("death", Part.DEATH, 1),
            new Chapter("fire", Part.EARLYGAME, 2, numbers -> List.of(Math.max(1, numbers.charSeconds.get() / 60))),
            new Chapter("metal", Part.EARLYGAME, 5),
            new Chapter("water", Part.BODY, 2),
            new Chapter("cold", Part.BODY, 2),
            new Chapter("food", Part.FOOD, 2, numbers -> List.of(numbers.rawDays.get(), numbers.cookedDays.get(), numbers.cropDays.get())),
            new Chapter("animals", Part.ANIMALS, 3),
            new Chapter("seasons", Part.SEASONS, 2, numbers -> List.of(AeolianConfig.DAYS_PER_SEASON.get())),
            new Chapter("snow", Part.SNOW, 3, numbers -> List.of(numbers.roofReach.get())),
            new Chapter("rain", Part.WATER, 2),
            new Chapter("caves", Part.CAVES, 3, numbers -> List.of(numbers.supportReach.get(), numbers.beamSpan.get(), numbers.airBelow.get())),
            new Chapter("wind", Part.WIND, 1));

    private static final int CHAPTERS_PER_PAGE = 12;
    private static final String GIVEN = Aeolian.MOD_ID + ":guide_given";

    private Guide() {}

    public static ItemStack book() {
        List<Chapter> chapters = CHAPTERS.stream().filter(chapter -> AeolianConfig.enabled(chapter.part)).toList();
        int page = Math.ceilDiv(chapters.size(), CHAPTERS_PER_PAGE) + 1;
        List<MutableComponent> contents = new ArrayList<>();
        List<Component> pages = new ArrayList<>();
        for (Chapter chapter : chapters) {
            if (contents.size() * CHAPTERS_PER_PAGE == chapters.indexOf(chapter)) contents.add(Component.translatable("aeolian.guide.contents").withStyle(ChatFormatting.BOLD));
            contents.getLast().append("\n").append(link(Component.translatable(chapter.key()), page).withStyle(style -> style.withBold(false)));
            Object[] numbers = chapter.numbers.apply(AeolianConfig.preset()).toArray();
            for (int i = 1; i <= chapter.pages; i++) {
                Component back = link(Component.translatable(chapter.key()), 1).withStyle(style -> style.withBold(true)
                        .withHoverEvent(new HoverEvent.ShowText(Component.translatable("aeolian.guide.back"))));
                pages.add(Component.empty().append(back).append("\n\n").append(Component.translatable(chapter.key() + "." + i, numbers)));
            }
            page += chapter.pages;
        }
        pages.addAll(0, contents);
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Misery guidebook"), "Aeolian", 0, pages.stream().map(Filterable::passThrough).toList(), true));
        return book;
    }

    private static MutableComponent link(MutableComponent text, int page) {
        return text.withStyle(style -> style.withColor(ChatFormatting.DARK_BLUE).withClickEvent(new ClickEvent.ChangePage(page)));
    }

    public static void give(ServerPlayer player) {
        player.getInventory().placeItemBackInInventory(book());
    }

    /** Once in the life of this player, also if they die. */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CompoundTag data = player.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);
        if (data.getBooleanOr(GIVEN, false)) return;
        data.putBoolean(GIVEN, true);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, data);
        give(player);
        player.sendSystemMessage(Component.translatable("aeolian.guide.given"));
    }
}
