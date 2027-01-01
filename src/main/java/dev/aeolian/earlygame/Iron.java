package dev.aeolian.earlygame;

import com.mojang.serialization.Codec;
import dev.aeolian.Aeolian;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The blocks and items of steps 11 to 13: from crumbs of ore to bellows. After that, vanilla recipes take over. */
public final class Iron {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Aeolian.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Aeolian.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Aeolian.MOD_ID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Aeolian.MOD_ID);

    /** Pickaxes too soft to break iron ore out in one piece. */
    static final TagKey<Item> CRUMBLES_IRON = tag("crumbles_iron");
    /** What no furnace makes unless bellows stand beside it. */
    public static final TagKey<Item> NEEDS_BELLOWS = tag("needs_bellows");
    public static final TagKey<Item> CLEAVERS = tag("cleavers");

    private static final ToolMaterial WROUGHT = new ToolMaterial(BlockTags.INCORRECT_FOR_STONE_TOOL, 250, 5.0F, 1.5F, 8, tag("wrought_tool_materials"));

    public static final DeferredBlock<IronClumpBlock> CLUMP = BLOCKS.registerBlock("glowing_iron_clump", p -> new IronClumpBlock(p, HotMetal.IRON), Iron::glowing);
    /** Raw steel on an anvil. */
    public static final DeferredBlock<IronClumpBlock> STEEL_CLUMP = BLOCKS.registerBlock("glowing_steel", p -> new IronClumpBlock(p, HotMetal.STEEL), Iron::glowing);
    public static final DeferredBlock<BellowsBlock> BELLOWS = BLOCKS.registerBlock("bellows", BellowsBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).noOcclusion().ignitedByLava());

    public static final DeferredItem<Item> CRUMB = ITEMS.registerSimpleItem("iron_crumb");
    public static final DeferredItem<Item> LUMP = ITEMS.registerSimpleItem("iron_lump");
    public static final DeferredItem<GlowingClumpItem> GLOWING_CLUMP = ITEMS.registerItem("glowing_iron_clump", p -> new GlowingClumpItem(p, HotMetal.IRON), p -> p.stacksTo(1));
    public static final DeferredItem<GlowingClumpItem> GLOWING_STEEL = ITEMS.registerItem("glowing_steel", p -> new GlowingClumpItem(p, HotMetal.STEEL), p -> p.stacksTo(1));
    public static final DeferredItem<Item> HAMMER = ITEMS.registerSimpleItem("rubble_hammer", p -> p.durability(96));
    public static final DeferredItem<Item> WROUGHT_INGOT = ITEMS.registerSimpleItem("wrought_iron_ingot");
    public static final DeferredItem<Item> CLEAVER = ITEMS.registerSimpleItem("cleaver", p -> p.sword(WROUGHT, 3, -2.8F));
    public static final DeferredItem<BlockItem> BELLOWS_ITEM = ITEMS.registerSimpleBlockItem(BELLOWS);

    static final Supplier<BlockEntityType<IronClumpBlockEntity>> CLUMP_ENTITY = BLOCK_ENTITIES.register("glowing_iron_clump",
            () -> new BlockEntityType<>(IronClumpBlockEntity::new, CLUMP.get(), STEEL_CLUMP.get()));
    /** The game time at which glowing metal is cold again. */
    public static final Supplier<DataComponentType<Long>> COOLS_AT = COMPONENTS.register("cools_at",
            () -> DataComponentType.<Long>builder().persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());

    private Iron() {}

    public static void register(IEventBus modBus) {
        for (DeferredRegister<?> register : new DeferredRegister<?>[] {BLOCKS, ITEMS, BLOCK_ENTITIES, COMPONENTS}) register.register(modBus);
    }

    private static BlockBehaviour.Properties glowing() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(0.5F).sound(SoundType.NETHERITE_BLOCK).lightLevel(state -> 9).noOcclusion().noLootTable().pushReaction(PushReaction.DESTROY);
    }

    private static TagKey<Item> tag(String name) {
        return TagKey.create(Registries.ITEM, Aeolian.id(name));
    }
}
