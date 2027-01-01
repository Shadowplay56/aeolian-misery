package dev.aeolian.steel;

import com.mojang.serialization.Codec;
import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The blocks and items of the way from iron to diamonds. */
public final class Steel {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Aeolian.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Aeolian.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Aeolian.MOD_ID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Aeolian.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPES = DeferredRegister.create(Registries.RECIPE_SERIALIZER, Aeolian.MOD_ID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Aeolian.MOD_ID);

    public static final DeferredBlock<DropExperienceBlock> GRAPHITE_ORE = BLOCKS.registerBlock("graphite_ore", p -> new DropExperienceBlock(UniformInt.of(0, 2), p),
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.STONE).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(3.0F, 3.0F));
    public static final DeferredBlock<DropExperienceBlock> DEEPSLATE_GRAPHITE_ORE = BLOCKS.registerBlock("deepslate_graphite_ore", p -> new DropExperienceBlock(UniformInt.of(0, 2), p),
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(4.5F, 3.0F).sound(SoundType.DEEPSLATE));

    public static final DeferredBlock<WindFurnaceBlock> WIND_FURNACE = BLOCKS.registerBlock("wind_furnace", WindFurnaceBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).requiresCorrectToolForDrops().strength(2.0F, 6.0F)
                    .lightLevel(state -> state.getValue(WindFurnaceBlock.LIT) ? 9 + 3 * state.getValue(WindFurnaceBlock.GLOW) : 0));

    public static final DeferredItem<BlockItem> WIND_FURNACE_ITEM = ITEMS.registerSimpleBlockItem(WIND_FURNACE);
    public static final DeferredItem<BlockItem> GRAPHITE_ORE_ITEM = ITEMS.registerSimpleBlockItem(GRAPHITE_ORE);
    public static final DeferredItem<BlockItem> DEEPSLATE_GRAPHITE_ORE_ITEM = ITEMS.registerSimpleBlockItem(DEEPSLATE_GRAPHITE_ORE);
    public static final DeferredItem<Item> GRAPHITE = ITEMS.registerSimpleItem("graphite");
    public static final DeferredItem<Item> UNFIRED_CRUCIBLE = ITEMS.registerSimpleItem("unfired_crucible", p -> p.stacksTo(16));
    public static final DeferredItem<Item> CRUCIBLE = ITEMS.registerSimpleItem("crucible", p -> p.stacksTo(16));

    /** Iron and charcoal for one batch in the wind furnace. */
    public static final DeferredItem<Item> FILLED_CRUCIBLE = ITEMS.registerSimpleItem("filled_crucible", p -> p.stacksTo(1));
    /** Steel that is still soft. It takes a hammer, an anvil and water. */
    public static final DeferredItem<Item> RAW_STEEL = ITEMS.registerSimpleItem("raw_steel");
    public static final DeferredItem<Item> STEEL_INGOT = ITEMS.registerSimpleItem("steel_ingot");

    /** Fresh from the anvil and waiting for water. */
    public static final DeferredItem<HotSteelItem> HOT_STEEL = ITEMS.registerItem("hot_steel", HotSteelItem::new, p -> p.stacksTo(1));

    /** Between iron and diamond. */
    private static final ToolMaterial STEEL = new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 750, 7.0F, 2.5F, 12, TagKey.create(Registries.ITEM, Aeolian.id("steel_tool_materials")));
    public static final DeferredItem<Item> PICKAXE = ITEMS.registerSimpleItem("steel_pickaxe", p -> p.pickaxe(STEEL, 1.0F, -2.8F));
    public static final DeferredItem<AxeItem> AXE = ITEMS.registerItem("steel_axe", p -> new AxeItem(STEEL, 5.5F, -3.05F, p));
    public static final DeferredItem<ShovelItem> SHOVEL = ITEMS.registerItem("steel_shovel", p -> new ShovelItem(STEEL, 1.5F, -3.0F, p));
    public static final DeferredItem<HoeItem> HOE = ITEMS.registerItem("steel_hoe", p -> new HoeItem(STEEL, -2.5F, -0.5F, p));
    public static final DeferredItem<Item> SWORD = ITEMS.registerSimpleItem("steel_sword", p -> p.sword(STEEL, 3.0F, -2.4F));
    public static final DeferredItem<Item> SPEAR = ITEMS.registerSimpleItem("steel_spear", p -> p.spear(STEEL, 1.0F, 1.0125F, 0.55F, 2.75F, 10.5F, 6.625F, 5.1F, 10.625F, 4.6F));

    /** The colour of hot steel, as the place of its {@link Heat}. The client needs it for the name and the picture. */
    public static final Supplier<DataComponentType<Integer>> HEAT = COMPONENTS.register("heat",
            () -> DataComponentType.<Integer>builder().persistent(Codec.intRange(0, Heat.values().length - 1)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    static final Supplier<BlockEntityType<WindFurnaceBlockEntity>> WIND_FURNACE_ENTITY = BLOCK_ENTITIES.register("wind_furnace",
            () -> new BlockEntityType<>(WindFurnaceBlockEntity::new, WIND_FURNACE.get()));

    static {
        FEATURES.register("graphite", GraphiteFeature::new);
        RECIPES.register("steel_upgrade", () -> SteelUpgradeRecipe.SERIALIZER);
    }

    private Steel() {}

    public static void register(IEventBus modBus) {
        for (DeferredRegister<?> register : new DeferredRegister<?>[] {BLOCKS, ITEMS, BLOCK_ENTITIES, COMPONENTS, RECIPES, FEATURES}) register.register(modBus);
    }

    public static boolean enabled() {
        return AeolianConfig.enabled(Part.STEEL);
    }

    /** What is left of a hot piece that went cold or was quenched too late, maybe nothing. */
    public static ItemStack remains() {
        return AeolianConfig.preset().ruinedIsLost.get() ? ItemStack.EMPTY : RAW_STEEL.toStack();
    }

    /** Away from anybody's hands a lost piece would just disappear, so those beside it get to know. */
    public static void showLoss(ServerLevel level, BlockPos pos) {
        if (!AeolianConfig.preset().ruinedIsLost.get()) return;
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 8, 0.15, 0.1, 0.15, 0.01);
        for (ServerPlayer player : level.players()) if (player.blockPosition().closerThan(pos, 8)) player.sendOverlayMessage(ruined("cold"));
    }

    /** What the player reads about it. */
    public static Component ruined(String how) {
        return Component.translatable("aeolian.steel." + how + (AeolianConfig.preset().ruinedIsLost.get() ? "_lost" : ""));
    }
}
