package dev.aeolian.steel;

import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.core.Wind;
import dev.aeolian.core.WorldState;
import dev.aeolian.steel.Draught.Fault;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Works once a second. All its times are in seconds, and only pass while the land around is loaded. */
final class WindFurnaceBlockEntity extends BlockEntity {
    /** What recipe filled_crucible.json puts in. */
    private static final int IRON = 4;
    private static final int CHIMNEY = 3;
    private static final int HEIGHT_KEEPS = 60 * 20;

    enum Content implements StringRepresentable {
        NOTHING, BATCH, STEEL, SPOILT;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private Content content = Content.NOTHING;
    private int fuel;
    /** Time with enough draught, and time without after the batch got hot. */
    private int fired;
    private int lull;

    private double height;
    private long heightFrom = Long.MIN_VALUE;

    WindFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(Steel.WIND_FURNACE_ENTITY.get(), pos, state);
    }

    /** One second of burning, or of cooling without a fire. */
    void second() {
        boolean lit = getBlockState().getValue(WindFurnaceBlock.LIT);
        boolean hot = isHot();
        if (!lit && !hot) return;
        AeolianConfig.Preset preset = AeolianConfig.preset();
        Draught draught = lit ? draught() : null;
        boolean enough = lit && draught.fault() == Fault.NONE;
        if (lit) {
            fuel--;
            // Four fifths of what it takes is when the fire turns orange.
            show(fuel > 0, enough ? 2 : draught.value() >= preset.draughtNeeded.get() * 0.8 ? 1 : 0);
        }
        if (content == Content.BATCH && enough && ++fired >= preset.firingMinutes.get() * 60) finish(Content.STEEL);
        else if (hot && !enough && ++lull >= preset.lullSeconds.get()) finish(Content.SPOILT);
        setChanged();
    }

    private void show(boolean lit, int glow) {
        BlockState state = getBlockState();
        BlockState now = state.setValue(WindFurnaceBlock.LIT, lit).setValue(WindFurnaceBlock.GLOW, lit ? glow : 0);
        if (now == state) return;
        level.setBlock(worldPosition, now, Block.UPDATE_ALL);
        if (!lit) level.playSound(null, worldPosition, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.BLOCKS, 0.6F, 1);
    }

    private void finish(Content result) {
        content = result;
        fired = 0;
        lull = 0;
        level.playSound(null, worldPosition, result == Content.STEEL ? SoundEvents.LAVA_POP : SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1, 0.7F);
    }

    // --- hands. Each returns what is in the way, or null.

    @Nullable String fill() {
        if (content != Content.NOTHING) return "aeolian.wind_furnace.full";
        content = Content.BATCH;
        setChanged();
        return null;
    }

    @Nullable String addFuel(ItemStack stack) {
        if (fuel >= AeolianConfig.preset().maxFuelSeconds.get()) return "aeolian.fire.full";
        fuel += AeolianConfig.preset().fuelSeconds.get() * (stack.is(Items.COAL_BLOCK) ? 9 : 1);
        level.playSound(null, worldPosition, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.7F, 0.8F);
        setChanged();
        return null;
    }

    @Nullable String whyNotLit() {
        if (content != Content.BATCH) return "aeolian.wind_furnace.no_crucible";
        return fuel > 0 ? null : "aeolian.furnace.no_fuel";
    }

    boolean isFinished() {
        return content == Content.STEEL || content == Content.SPOILT;
    }

    /** A batch that is under way. Taken out now, only its iron would be left. */
    boolean isHot() {
        return content == Content.BATCH && fired > 0;
    }

    /** Empties the furnace. A batch that hasn't got hot yet comes out as it went in. */
    ItemStack takeOut() {
        ItemStack result = switch (content) {
            case NOTHING -> ItemStack.EMPTY;
            case STEEL -> Steel.RAW_STEEL.toStack(AeolianConfig.preset().steelPerBatch.get());
            case SPOILT -> iron();
            case BATCH -> fired == 0 ? Steel.FILLED_CRUCIBLE.toStack() : iron();
        };
        content = Content.NOTHING;
        fired = 0;
        lull = 0;
        setChanged();
        return result;
    }

    /** What is left of a lost batch. */
    private static ItemStack iron() {
        return AeolianConfig.preset().ruinedIsLost.get() ? ItemStack.EMPTY : new ItemStack(Items.IRON_INGOT, IRON);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) Block.popResource(level, pos, takeOut());
    }

    /** How it is doing: the one thing that is wrong, where the wind is going, and what comes next or how long it still takes. */
    Component describe() {
        AeolianConfig.Preset preset = AeolianConfig.preset();
        if (isFinished()) return say(content == Content.SPOILT && preset.ruinedIsLost.get() ? "spoilt_lost" : content.getSerializedName());
        boolean lit = getBlockState().getValue(WindFurnaceBlock.LIT);
        Component lost = say("lost", clock(preset.lullSeconds.get() - lull));
        if (isHot() && !lit) return say("unlit").append(" ").append(lost);
        Draught draught = draught();
        MutableComponent text = say(draught.fault().name().toLowerCase(Locale.ROOT));
        if (draught.value() > 0 && AeolianConfig.enabled(Part.WIND)) {
            WorldState state = WorldState.get(level.getServer());
            double change = state.wind((ServerLevel) level, state.windDay() + 0.1).strength() - state.wind((ServerLevel) level).strength();
            if (change != 0) text.append(" ").append(say(change > 0 ? "rising" : "falling"));
        }
        // One line on the screen holds no more than this.
        if (isHot() && draught.fault() != Fault.NONE) return text.append(" ").append(lost);
        if (isHot()) text.append(" ").append(say("left", clock(preset.firingMinutes.get() * 60 - fired)));
        String problem = lit ? null : whyNotLit();
        if (problem != null) return text.append(" ").append(Component.translatable(problem));
        if (!lit) text.append(" ").append(say("not_lit"));
        return text.append(" ").append(say("fuel", clock(fuel)));
    }

    private static MutableComponent say(String what, Object... numbers) {
        return Component.translatable("aeolian.wind_furnace." + what, numbers);
    }

    private static String clock(int seconds) {
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    // --- draught

    private Wind wind() {
        return WorldState.get(level.getServer()).wind((ServerLevel) level);
    }

    Draught draught() {
        AeolianConfig.Preset preset = AeolianConfig.preset();
        Draught.Limits limits = new Draught.Limits(preset.draughtNeeded.get(), preset.draughtOpening.get(), preset.hillPerBlock.get(), preset.hillMost.get());
        if (!AeolianConfig.enabled(Part.WIND)) return new Draught(limits.needed(), Fault.NONE);
        double yaw = getBlockState().getValue(WindFurnaceBlock.FACING).toYRot();
        // Without wind there is no side to turn the furnace to.
        Wind wind = AeolianConfig.simulates(level) ? wind() : new Wind(yaw + 180, 0);
        return Draught.of(wind, yaw, hasChimney(), isOpen(), height(), limits);
    }

    private boolean hasChimney() {
        for (int i = 1; i <= CHIMNEY; i++) if (!level.getBlockState(worldPosition.above(i)).is(Blocks.BRICKS)) return false;
        BlockPos top = worldPosition.above(CHIMNEY + 1);
        return level.getBlockState(top).getCollisionShape(level, top).isEmpty();
    }

    /** Whether the wind gets to the opening: nothing half a block high or more in front of it, and open sky where that ends. */
    private boolean isOpen() {
        Direction out = getBlockState().getValue(WindFurnaceBlock.FACING);
        int clear = AeolianConfig.preset().draughtClear.get();
        for (int i = 1; i <= clear; i++) {
            BlockPos pos = worldPosition.relative(out, i);
            if (!level.isLoaded(pos)) return true;
            VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (!shape.isEmpty() && shape.max(Direction.Axis.Y) >= 0.5) return false;
        }
        BlockPos end = worldPosition.relative(out, Math.max(clear, 1));
        return !level.isLoaded(end) || level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, end.getX(), end.getZ()) <= end.getY() + 1;
    }

    /** Blocks above the average height of the land around. The land doesn't change fast, so this is kept for a minute. */
    private double height() {
        long now = level.getGameTime();
        if (heightFrom != Long.MIN_VALUE && now - heightFrom < HEIGHT_KEEPS) return height;
        int reach = AeolianConfig.preset().hillReach.get();
        long sum = 0;
        int spots = 0;
        for (int x = -reach; x <= reach; x += 8) {
            for (int z = -reach; z <= reach; z += 8) {
                if (x == 0 && z == 0) continue; // the chimney
                int atX = worldPosition.getX() + x;
                int atZ = worldPosition.getZ() + z;
                LevelChunk chunk = ((ServerLevel) level).getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(atX), SectionPos.blockToSectionCoord(atZ));
                if (chunk == null) continue;
                sum += chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, atX & 15, atZ & 15) + 1;
                spots++;
            }
        }
        heightFrom = now;
        height = spots == 0 ? 0 : worldPosition.getY() - (double) sum / spots;
        return height;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        content = input.read("Content", StringRepresentable.fromEnum(Content::values)).orElse(Content.NOTHING);
        fuel = input.getIntOr("Fuel", 0);
        fired = input.getIntOr("Fired", 0);
        lull = input.getIntOr("Lull", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("Content", StringRepresentable.fromEnum(Content::values), content);
        output.putInt("Fuel", fuel);
        output.putInt("Fired", fired);
        output.putInt("Lull", lull);
    }
}
