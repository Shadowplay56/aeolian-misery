package dev.aeolian.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.Guide;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

/** The guidebook, open: the chapters on the left page, a picture or recipes and a text on the right one. See tools/textures.py for the paper. */
final class GuideScreen extends Screen {
    private static final Identifier BOOK = Aeolian.id("textures/gui/guide.png");
    private static final int INK = 0xFF261F1F;
    private static final int ACCENT = 0xFF782C24;
    private static final int MARKED = 0x50782C24;
    private static final int POINTED_AT = 0x20782C24;

    static final int WIDTH = 320;
    static final int HEIGHT = 230;
    private static final int LIST_X = 15;
    private static final int LIST_Y = 18;
    private static final int LIST_WIDTH = 106;
    private static final int ROW = 16;
    private static final int ROWS = 12;
    static final int TEXT_X = 138;
    static final int TEXT_WIDTH = 166;
    static final int TEXT_Y = 123;
    /** Below this are the page number and the arrows. */
    static final int TEXT_END = 203;
    private static final int LINE = 9;
    private static final int GAP = 4;
    private static final int PICTURE_WIDTH = 144;
    private static final int PICTURE_HEIGHT = 81;
    private static final int PICTURE_X = TEXT_X + (TEXT_WIDTH - PICTURE_WIDTH) / 2;
    private static final int PICTURE_Y = 37;
    private static final int ARROW_Y = 206;
    private static final int GRID = 54;
    private static final int SLOT = 18;

    /** Where the reader was. */
    private static String lastChapter = "";
    private static int lastPage;

    private final List<Guide.Chapter> chapters = Guide.CHAPTERS.stream().filter(chapter -> AeolianConfig.enabled(chapter.part())).toList();
    private final Map<String, RecipeDisplay> recipes;
    private int chapter;
    private int page;
    /** The first chapter to be seen on the left. */
    private int scrolled;
    private int left;
    private int top;

    GuideScreen(Map<String, RecipeDisplay> recipes) {
        super(Component.translatable("item.aeolian.guidebook"));
        this.recipes = recipes;
        for (int i = 0; i < chapters.size(); i++) {
            if (!chapters.get(i).name().equals(lastChapter)) continue;
            chapter = i;
            page = Math.min(lastPage, chapters.get(i).pages().size() - 1);
        }
        showChapter();
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
    }

    private void showChapter() {
        scrolled = Mth.clamp(scrolled, chapter - ROWS + 1, chapter);
        scroll(0);
    }

    private void scroll(int rows) {
        scrolled = Mth.clamp(scrolled + rows, 0, Math.max(0, chapters.size() - ROWS));
    }

    /** Opens a page, if there is one. */
    void open(int newChapter, int newPage) {
        if (newChapter < 0 || newChapter >= chapters.size() || newChapter == chapter && newPage == page) return;
        chapter = newChapter;
        page = newPage;
        lastChapter = chapters.get(chapter).name();
        lastPage = page;
        showChapter();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
        triggerImmediateNarration(true);
    }

    /** Reads on into the next chapter, or back into the one before. */
    private void turn(int by) {
        if (!canTurn(by)) return;
        int to = page + by;
        if (to < 0) open(chapter - 1, chapters.get(chapter - 1).pages().size() - 1);
        else if (to >= chapters.get(chapter).pages().size()) open(chapter + 1, 0);
        else open(chapter, to);
    }

    private boolean canTurn(int by) {
        if (chapters.isEmpty()) return false;
        return by < 0 ? page > 0 || chapter > 0 : page < chapters.get(chapter).pages().size() - 1 || chapter < chapters.size() - 1;
    }

    @Override
    public Component getNarrationMessage() {
        if (chapters.isEmpty()) return title;
        return CommonComponents.joinForNarration(title, chapters.get(chapter).title(), chapters.get(chapter).text(page));
    }

    @Override
    public boolean keyPressed(KeyEvent key) {
        if (key.isLeft() || key.key() == InputConstants.KEY_PAGEUP) turn(-1);
        else if (key.isRight() || key.key() == InputConstants.KEY_PAGEDOWN) turn(1);
        else if (key.isUp()) open(chapter - 1, 0);
        else if (key.isDown()) open(chapter + 1, 0);
        else if (minecraft.options.keyInventory.isActiveAndMatches(InputConstants.getKey(key))) onClose();
        else return super.keyPressed(key);
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sideways, double by) {
        if (by == 0) return false;
        if (x < left + TEXT_X - LIST_X) scroll(by > 0 ? -1 : 1);
        else turn(by > 0 ? -1 : 1);
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        int row = row(event.x(), event.y());
        if (row >= 0) open(row, 0);
        else if (overArrow(-1, event.x(), event.y())) turn(-1);
        else if (overArrow(1, event.x(), event.y())) turn(1);
        else if (!overScrollbar(event.x(), event.y())) return super.mouseClicked(event, twice);
        else dragTo(event.y());
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!overScrollbar(event.x(), event.y())) return super.mouseDragged(event, dx, dy);
        dragTo(event.y());
        return true;
    }

    private void dragTo(double y) {
        scrolled = 0;
        scroll((int) Math.round((y - top - LIST_Y) / (ROWS * ROW) * chapters.size() - ROWS / 2.0));
    }

    /** The chapter at this point of the list, or -1. */
    private int row(double x, double y) {
        if (x < left + LIST_X || x >= left + LIST_X + LIST_WIDTH || y < top + LIST_Y || y >= top + LIST_Y + ROWS * ROW) return -1;
        int row = scrolled + (int) (y - top - LIST_Y) / ROW;
        return row < chapters.size() ? row : -1;
    }

    private boolean overScrollbar(double x, double y) {
        return chapters.size() > ROWS && x >= left + LIST_X + LIST_WIDTH && x < left + LIST_X + LIST_WIDTH + 6 && y >= top + LIST_Y && y < top + LIST_Y + ROWS * ROW;
    }

    private boolean overArrow(int side, double x, double y) {
        int from = arrowX(side) - 3;
        return x >= from && x < from + 22 && y >= top + ARROW_Y - 3 && y < top + ARROW_Y + 12;
    }

    private int arrowX(int side) {
        return left + (side < 0 ? TEXT_X : TEXT_X + TEXT_WIDTH - 16);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
        super.extractBackground(graphics, mouseX, mouseY, partial);
        part(graphics, left, top, 0, 0, WIDTH, HEIGHT);
    }

    /** Draws a part of the texture. */
    private static void part(GuiGraphicsExtractor graphics, int x, int y, int u, int v, int width, int height) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, BOOK, x, y, u, v, width, height, 512, 256);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
        super.extractRenderState(graphics, mouseX, mouseY, partial);
        if (chapters.isEmpty()) return;
        drawChapters(graphics, row(mouseX, mouseY));
        Guide.Chapter open = chapters.get(chapter);
        graphics.text(font, open.title().copy().withStyle(style -> style.withBold(true)), left + TEXT_X, top + 22, INK, false);
        List<RecipeDisplay> shown = open.pages().get(page).stream().map(recipes::get).filter(Objects::nonNull).toList();
        if (open.pages().get(page).isEmpty()) {
            part(graphics, left + PICTURE_X - 4, top + PICTURE_Y - 3, 324, 40, PICTURE_WIDTH + 8, PICTURE_HEIGHT + 7);
            // Smooth, unlike everything else in the game: these are photos.
            graphics.blit(minecraft.getTextureManager().getTexture(open.picture(page)).getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR),
                    left + PICTURE_X, top + PICTURE_Y, left + PICTURE_X + PICTURE_WIDTH, top + PICTURE_Y + PICTURE_HEIGHT, 0, 1, 0, 1);
        }
        int gap = shown.size() > 2 ? 2 : 24;
        int x = left + TEXT_X + (TEXT_WIDTH - shown.size() * GRID - (shown.size() - 1) * gap) / 2;
        for (RecipeDisplay recipe : shown) {
            drawRecipe(graphics, recipe, x, top + PICTURE_Y - 2, mouseX, mouseY);
            x += GRID + gap;
        }
        int y = top + TEXT_Y;
        for (FormattedCharSequence line : font.split(open.text(page), TEXT_WIDTH)) {
            boolean empty = font.width(line) == 0;
            if (!empty) graphics.text(font, line, left + TEXT_X, y, INK, false);
            y += empty ? GAP : LINE;
        }
        for (int side : new int[] {-1, 1}) {
            if (canTurn(side)) part(graphics, arrowX(side), top + ARROW_Y, side < 0 ? 324 : 344, overArrow(side, mouseX, mouseY) ? 18 : 4, 16, 9);
        }
        String number = page + 1 + " / " + open.pages().size();
        graphics.text(font, number, left + TEXT_X + (TEXT_WIDTH - font.width(number)) / 2, top + ARROW_Y, ACCENT, false);
    }

    private void drawChapters(GuiGraphicsExtractor graphics, int pointedAt) {
        int x = left + LIST_X;
        for (int i = scrolled; i < Math.min(chapters.size(), scrolled + ROWS); i++) {
            int y = top + LIST_Y + (i - scrolled) * ROW;
            if (i == chapter || i == pointedAt) graphics.fill(x, y, x + LIST_WIDTH, y + ROW, i == chapter ? MARKED : POINTED_AT);
            graphics.item(chapters.get(i).iconStack(), x + 1, y);
            graphics.text(font, chapters.get(i).title(), x + 20, y + 4, INK, false);
        }
        if (chapters.size() <= ROWS) return;
        int track = ROWS * ROW, bar = x + LIST_WIDTH + 1;
        graphics.fill(bar, top + LIST_Y, bar + 3, top + LIST_Y + track, POINTED_AT);
        int from = track * scrolled / chapters.size();
        graphics.fill(bar, top + LIST_Y + from, bar + 3, top + LIST_Y + from + track * ROWS / chapters.size(), ACCENT);
    }

    /** The grid, and the result below it. Narrow recipes stand in the middle. */
    private void drawRecipe(GuiGraphicsExtractor graphics, RecipeDisplay recipe, int x, int y, int mouseX, int mouseY) {
        for (int i = 0; i < 9; i++) part(graphics, x + i % 3 * SLOT, y + i / 3 * SLOT, 364, 4, SLOT, SLOT);
        if (recipe instanceof ShapedCraftingRecipeDisplay shaped) {
            int right = (3 - shaped.width()) / 2, down = (3 - shaped.height()) / 2;
            for (int i = 0; i < shaped.ingredients().size(); i++) {
                drawSlot(graphics, shaped.ingredients().get(i), x + (right + i % shaped.width()) * SLOT, y + (down + i / shaped.width()) * SLOT, mouseX, mouseY);
            }
        } else if (recipe instanceof ShapelessCraftingRecipeDisplay shapeless) {
            for (int i = 0; i < shapeless.ingredients().size(); i++) drawSlot(graphics, shapeless.ingredients().get(i), x + i % 3 * SLOT, y + i / 3 * SLOT, mouseX, mouseY);
        }
        part(graphics, x + 21, y + GRID + 1, 386, 4, 11, 6);
        part(graphics, x + 16, y + GRID + 8, 400, 4, 22, 22);
        drawSlot(graphics, recipe.result(), x + SLOT, y + GRID + 10, mouseX, mouseY);
    }

    /** Where several items fit, they take turns. */
    private void drawSlot(GuiGraphicsExtractor graphics, SlotDisplay slot, int x, int y, int mouseX, int mouseY) {
        ContextMap context = SlotDisplayContext.fromLevel(minecraft.level);
        List<ItemStack> fitting = slot.resolveForStacks(context);
        if (fitting.isEmpty()) return;
        ItemStack stack = fitting.get((int) (Util.getMillis() / 1000 % fitting.size()));
        graphics.item(stack, x + 1, y + 1);
        graphics.itemDecorations(font, stack, x + 1, y + 1);
        if (mouseX >= x && mouseX < x + SLOT && mouseY >= y && mouseY < y + SLOT) graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
    }
}
