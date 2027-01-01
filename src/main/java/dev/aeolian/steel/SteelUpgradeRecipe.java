package dev.aeolian.steel;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;

/** Diamonds on a finished steel tool. A shaped recipe, but enchantments, the name and the like stay on the tool. Wear doesn't. */
final class SteelUpgradeRecipe extends ShapedRecipe {
    private static final MapCodec<SteelUpgradeRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            CommonInfo.MAP_CODEC.forGetter(o -> o.commonInfo),
            CraftingBookInfo.MAP_CODEC.forGetter(o -> o.bookInfo),
            ShapedRecipePattern.MAP_CODEC.forGetter(o -> o.pattern),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(o -> o.made)
    ).apply(i, SteelUpgradeRecipe::new));
    private static final StreamCodec<RegistryFriendlyByteBuf, SteelUpgradeRecipe> STREAM_CODEC = StreamCodec.composite(
            CommonInfo.STREAM_CODEC, o -> o.commonInfo, CraftingBookInfo.STREAM_CODEC, o -> o.bookInfo,
            ShapedRecipePattern.STREAM_CODEC, o -> o.pattern, ItemStackTemplate.STREAM_CODEC, o -> o.made, SteelUpgradeRecipe::new);
    /** Typed as a shaped recipe, because {@link ShapedRecipe#getSerializer} asks for that. */
    static final RecipeSerializer<ShapedRecipe> SERIALIZER = new RecipeSerializer<>(
            CODEC.xmap(o -> o, o -> (SteelUpgradeRecipe) o), STREAM_CODEC.map(o -> o, o -> (SteelUpgradeRecipe) o));

    /** The one in the shaped recipe is private. */
    private final ItemStackTemplate made;

    private SteelUpgradeRecipe(CommonInfo commonInfo, CraftingBookInfo bookInfo, ShapedRecipePattern pattern, ItemStackTemplate made) {
        super(commonInfo, bookInfo, pattern, made);
        this.made = made;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack result = super.assemble(input);
        for (ItemStack stack : input.items()) {
            if (stack.has(DataComponents.MAX_DAMAGE)) result.applyComponents(stack.getComponentsPatch().forget(type -> type == DataComponents.DAMAGE));
        }
        return result;
    }

    @Override
    public RecipeSerializer<ShapedRecipe> getSerializer() {
        return SERIALIZER;
    }
}
