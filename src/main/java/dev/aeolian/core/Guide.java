package dev.aeolian.core;

import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig.Part;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The guidebook, which every player gets once. Here is what it holds, dev.aeolian.client.GuideScreen draws it. It leaves out what is switched
 * off, and takes its numbers from the config.
 */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class Guide {
    /** A page with a picture instead of recipes. */
    private static final String PICTURE = "";

    /**
     * The texts are "aeolian.guide.name" for the title, and "aeolian.guide.name.1" and so on for the pages. There is room for 9 lines below the
     * picture.
     *
     * @param icon    an item
     * @param numbers what the texts fill in
     * @param pages   the recipes on each page, up to three. A page without recipes shows the picture textures/gui/guide/name_1.png.
     */
    public record Chapter(String name, Part part, Identifier icon, Function<AeolianConfig.Preset, List<Object>> numbers, List<List<String>> pages) {
        private Chapter(String name, Part part, String icon, Function<AeolianConfig.Preset, List<Object>> numbers, String... pages) {
            this(name, part, Identifier.parse(icon), numbers, Arrays.stream(pages).map(page -> page.equals(PICTURE) ? List.<String>of() : List.of(page.split(" "))).toList());
        }

        private Chapter(String name, Part part, String icon, String... pages) {
            this(name, part, icon, numbers -> List.of(), pages);
        }

        public String key() {
            return "aeolian.guide." + name;
        }

        public Component title() {
            return Component.translatable(key());
        }

        /** Pages count from 0, their texts and pictures from 1. */
        public Component text(int page) {
            return Component.translatable(key() + "." + (page + 1), numbers.apply(AeolianConfig.preset()).toArray());
        }

        public Identifier picture(int page) {
            return Aeolian.id("textures/gui/guide/" + name + "_" + (page + 1) + ".png");
        }

        public ItemStack iconStack() {
            return new ItemStack(BuiltInRegistries.ITEM.getValue(icon));
        }
    }

    public static final List<Chapter> CHAPTERS = List.of(
            new Chapter("first", Part.EARLYGAME, "aeolian:flint_axe", PICTURE, "flint_knife rope flint_axe", PICTURE, PICTURE),
            new Chapter("day", Part.DEATH, "minecraft:oak_door", PICTURE, PICTURE),
            new Chapter("bars", Part.FATIGUE, "aeolian:waterskin", PICTURE, PICTURE),
            new Chapter("dark", Part.DARKNESS, "minecraft:torch",
                    numbers -> List.of((int) Math.round(numbers.hardship.torchMinutes.get()), (int) Math.round(numbers.hardship.torchHandMinutes.get())), PICTURE, PICTURE),
            new Chapter("wounds", Part.WOUNDS, "aeolian:bandage", "bandage", "herb_dressing splint", PICTURE),
            new Chapter("hunger", Part.HUNGER, "minecraft:bread", numbers -> List.of((int) Math.round(numbers.hardship.scurvyDays.get())), PICTURE),
            new Chapter("load", Part.BURDEN, "minecraft:chest", PICTURE),
            new Chapter("heat", Part.HEAT, "minecraft:cactus", PICTURE),
            new Chapter("monsters", Part.MONSTERS, "minecraft:zombie_head", PICTURE, PICTURE),
            new Chapter("farming", Part.FARMING, "minecraft:wheat", numbers -> List.of((int) Math.round(numbers.hardship.soilRestDays.get())), PICTURE, PICTURE),
            new Chapter("death", Part.DEATH, "minecraft:skeleton_skull", PICTURE),
            new Chapter("fire", Part.EARLYGAME, "aeolian:primitive_campfire", numbers -> List.of(Math.max(1, numbers.charSeconds.get() / 60)),
                    "primitive_campfire fire_drill", PICTURE),
            new Chapter("metal", Part.EARLYGAME, "aeolian:copper_pickaxe_head", PICTURE, "unfired_pickaxe_mould primitive_furnace", PICTURE,
                    "copper_pickaxe rubble_hammer iron_lump", "bellows brick_furnace"),
            new Chapter("steel", Part.STEEL, "aeolian:steel_ingot", "unfired_crucible filled_crucible", "wind_furnace", "steel_pickaxe diamond_pickaxe"),
            new Chapter("water", Part.BODY, "aeolian:clay_pot", PICTURE, "unfired_clay_pot unfired_clay_bucket waterskin"),
            new Chapter("cold", Part.BODY, "minecraft:leather_chestplate", PICTURE, "lined_leather_chestplate"),
            new Chapter("food", Part.FOOD, "aeolian:dried_meat", numbers -> List.of(numbers.rawDays.get(), numbers.cookedDays.get(), numbers.cropDays.get()),
                    PICTURE, "drying_rack", PICTURE),
            new Chapter("animals", Part.ANIMALS, "aeolian:raw_hide", PICTURE, "rope_hook iron_hook cleaver", "straw_mat bedding white_bed"),
            new Chapter("seasons", Part.SEASONS, "minecraft:oak_sapling", numbers -> List.of(AeolianConfig.DAYS_PER_SEASON.get()), PICTURE, PICTURE),
            new Chapter("snow", Part.SNOW, "minecraft:snow_block", numbers -> List.of(numbers.roofReach.get()), PICTURE, PICTURE, PICTURE),
            new Chapter("rain", Part.WATER, "minecraft:water_bucket", PICTURE, PICTURE),
            new Chapter("caves", Part.CAVES, "aeolian:support_beam", numbers -> List.of(numbers.supportReach.get(), numbers.beamSpan.get(), numbers.airBelow.get()),
                    PICTURE, PICTURE, "support_beam cage tallow_candle"),
            new Chapter("wind", Part.WIND, "minecraft:sand", PICTURE));

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Aeolian.MOD_ID);
    public static final DeferredItem<Book> BOOK = ITEMS.registerItem("guidebook", Book::new, properties -> properties.stacksTo(1));
    private static final String GIVEN = Aeolian.MOD_ID + ":guidebook_given";

    private Guide() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1").playToClient(Open.TYPE, Open.CODEC));
    }

    /** Shows the book. Clients don't know any recipes, so they come along. */
    public record Open(Map<String, RecipeDisplay> recipes) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(Aeolian.id("open_guidebook"));
        static final StreamCodec<RegistryFriendlyByteBuf, Open> CODEC = StreamCodec.composite(
                ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, RecipeDisplay.STREAM_CODEC), Open::recipes, Open::new);

        @Override
        public Type<Open> type() {
            return TYPE;
        }
    }

    public static final class Book extends Item {
        private Book(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer reader) PacketDistributor.sendToPlayer(reader, new Open(recipes(reader.level().getServer().getRecipeManager())));
            return InteractionResult.SUCCESS;
        }
    }

    /** Leaves out what a data pack has removed. */
    static Map<String, RecipeDisplay> recipes(RecipeManager known) {
        Map<String, RecipeDisplay> recipes = new HashMap<>();
        for (Chapter chapter : CHAPTERS) for (List<String> page : chapter.pages) for (String name : page) {
            known.byKey(ResourceKey.create(Registries.RECIPE, Aeolian.id(name))).flatMap(recipe -> recipe.value().display().stream().findFirst())
                    .ifPresent(display -> recipes.put(name, display));
        }
        return recipes;
    }

    public static void give(ServerPlayer player) {
        player.getInventory().placeItemBackInInventory(BOOK.toStack());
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
