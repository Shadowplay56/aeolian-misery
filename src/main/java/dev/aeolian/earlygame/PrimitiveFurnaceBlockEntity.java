package dev.aeolian.earlygame;

import dev.aeolian.core.AeolianConfig;
import dev.aeolian.earlygame.PrimitiveFurnaceBlock.Content;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

final class PrimitiveFurnaceBlockEntity extends BlockEntity {
    private static final int MOST_COPPER = 9;

    Hearth hearth = new Hearth();
    private int solid;
    private int molten;
    /** Cold lumps and glowing ones, all of one metal. Never together with copper. */
    private HotMetal metal = HotMetal.IRON;
    private int lumps;
    private int glowing;
    private int progress;

    PrimitiveFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(EarlyGame.PRIMITIVE_FURNACE_ENTITY.get(), pos, state);
    }

    static void burn(Level level, BlockPos pos, BlockState state, PrimitiveFurnaceBlockEntity furnace) {
        if (furnace.solid > 0 && ++furnace.progress >= AeolianConfig.preset().meltSeconds.get() * 20) {
            furnace.progress = 0;
            furnace.solid--;
            furnace.molten++;
        }
        if (furnace.lumps > 0 && ++furnace.progress >= AeolianConfig.preset().softenSeconds.get() * 20) {
            furnace.progress = 0;
            furnace.lumps--;
            furnace.glowing++;
        }
        if (!furnace.hearth.burn()) {
            furnace.progress = 0;
            furnace.lumps += furnace.glowing;
            furnace.glowing = 0;
            level.setBlock(pos, state.setValue(PrimitiveFurnaceBlock.LIT, false), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.BLOCKS, 0.6F, 1);
        }
        furnace.update();
    }

    boolean addCopper() {
        if (solid + molten >= MOST_COPPER) return false;
        solid++;
        update();
        return true;
    }

    /** Whether there is anything else in it than this. Null is copper. */
    boolean hasOtherMetal(@Nullable HotMetal than) {
        return than != null && solid + molten > 0 || than != metal && lumps + glowing > 0;
    }

    boolean addLump(HotMetal of) {
        if (lumps + glowing >= of.fits()) return false;
        metal = of;
        lumps++;
        update();
        return true;
    }

    /** It starts to cool as soon as it is out. */
    ItemStack takeClump() {
        glowing--;
        update();
        return GlowingClumpItem.fresh(level, metal);
    }

    /** Takes this much molten copper out, or nothing if there isn't enough or the fire is out. */
    boolean pour(int amount) {
        if (molten < amount || !getBlockState().getValue(PrimitiveFurnaceBlock.LIT)) return false;
        molten -= amount;
        update();
        return true;
    }

    /** Empties the furnace. What had melted comes out as ingots. */
    List<ItemStack> takeOut() {
        List<ItemStack> items = new ArrayList<>();
        if (solid > 0) items.add(new ItemStack(Items.RAW_COPPER, solid));
        if (molten > 0) items.add(new ItemStack(Items.COPPER_INGOT, molten));
        if (lumps + glowing > 0) items.add(new ItemStack(metal.cold(), lumps + glowing));
        solid = 0;
        molten = 0;
        lumps = 0;
        glowing = 0;
        progress = 0;
        update();
        return items;
    }

    Component describe() {
        return lumps + glowing > 0 ? Component.translatable(metal == HotMetal.IRON ? "aeolian.furnace.iron" : "aeolian.furnace.steel", lumps, glowing, hearth.burnsFor())
                : Component.translatable("aeolian.furnace.status", solid, molten, hearth.burnsFor());
    }

    private void update() {
        setChanged();
        Content content = glowing > 0 ? Content.GLOWING : molten > 0 ? Content.MOLTEN : solid + lumps > 0 ? Content.SOLID : Content.EMPTY;
        BlockState state = level.getBlockState(worldPosition);
        if (state.hasProperty(PrimitiveFurnaceBlock.CONTENT) && state.getValue(PrimitiveFurnaceBlock.CONTENT) != content) {
            level.setBlock(worldPosition, state.setValue(PrimitiveFurnaceBlock.CONTENT, content), Block.UPDATE_ALL);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) takeOut().forEach(stack -> Block.popResource(level, pos, stack));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        hearth = input.read("Hearth", Hearth.CODEC.codec()).orElseGet(Hearth::new);
        solid = input.getIntOr("Solid", 0);
        molten = input.getIntOr("Molten", 0);
        metal = input.getBooleanOr("Steel", false) ? HotMetal.STEEL : HotMetal.IRON;
        lumps = input.getIntOr("Lumps", 0);
        glowing = input.getIntOr("Glowing", 0);
        progress = input.getIntOr("Progress", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("Hearth", Hearth.CODEC.codec(), hearth);
        output.putInt("Solid", solid);
        output.putInt("Molten", molten);
        output.putBoolean("Steel", metal == HotMetal.STEEL);
        output.putInt("Lumps", lumps);
        output.putInt("Glowing", glowing);
        output.putInt("Progress", progress);
    }
}
