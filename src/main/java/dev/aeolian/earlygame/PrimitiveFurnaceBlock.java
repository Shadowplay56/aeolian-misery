package dev.aeolian.earlygame;

import com.mojang.serialization.MapCodec;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.steel.Steel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** Steps 8, 10 and 11: melts copper and softens iron and steel over charcoal. Everything goes in and out by hand, there is no window. */
public final class PrimitiveFurnaceBlock extends BaseEntityBlock {
    /** What you see in the opening on top. */
    enum Content implements StringRepresentable {
        EMPTY("empty"), SOLID("solid"), MOLTEN("molten"), GLOWING("glowing");

        private final String name;

        Content(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    static final BooleanProperty LIT = BlockStateProperties.LIT;
    static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    static final EnumProperty<Content> CONTENT = EnumProperty.create("content", Content.class);

    PrimitiveFurnaceBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false).setValue(CONTENT, Content.EMPTY));
    }

    @Override
    protected MapCodec<PrimitiveFurnaceBlock> codec() {
        return simpleCodec(PrimitiveFurnaceBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT, CONTENT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PrimitiveFurnaceBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() || !state.getValue(LIT) ? null : createTickerHelper(type, EarlyGame.PRIMITIVE_FURNACE_ENTITY.get(), PrimitiveFurnaceBlockEntity::burn);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(EarlyGame.FIRE_DRILL)) return InteractionResult.PASS;
        boolean copper = stack.is(Items.RAW_COPPER) || stack.is(Items.COPPER_INGOT);
        boolean mould = stack.is(EarlyGame.PICKAXE_MOULD);
        HotMetal metal = stack.is(Iron.LUMP) ? HotMetal.IRON : stack.is(Steel.RAW_STEEL) ? HotMetal.STEEL : null;
        boolean fuel = level.fuelValues().isFuel(stack);
        if (!copper && !mould && metal == null && !fuel) return stack.isEmpty() ? InteractionResult.TRY_WITH_EMPTY_HAND : InteractionResult.PASS;
        if (!(level instanceof ServerLevel server) || !(level.getBlockEntity(pos) instanceof PrimitiveFurnaceBlockEntity furnace)) return InteractionResult.SUCCESS;

        if (copper || metal != null) {
            if (furnace.hasOtherMetal(metal)) {
                say(player, Component.translatable("aeolian.furnace.other_metal"));
            } else {
                if (metal != null ? furnace.addLump(metal) : furnace.addCopper()) stack.consume(1, player);
                say(player, furnace.describe());
            }
        } else if (mould) {
            int needed = AeolianConfig.preset().copperPerHead.get();
            if (furnace.pour(needed)) {
                stack.consume(1, player);
                player.getInventory().placeItemBackInInventory(EarlyGame.COPPER_PICKAXE_HEAD.toStack());
                level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.2F);
            } else {
                say(player, Component.translatable("aeolian.furnace.not_enough", needed));
            }
        } else if (!stack.is(EarlyGame.HOT_FUELS)) {
            say(player, Component.translatable("aeolian.furnace.not_hot_enough"));
        } else {
            furnace.hearth.addFuel(server, pos, player, stack);
            furnace.setChanged();
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof PrimitiveFurnaceBlockEntity furnace && player instanceof ServerPlayer) {
            if (state.getValue(CONTENT) == Content.GLOWING) player.getInventory().placeItemBackInInventory(furnace.takeClump());
            else if (state.getValue(LIT)) say(player, furnace.describe());
            else if (state.getValue(CONTENT) == Content.EMPTY) say(player, Component.translatable(furnace.hearth.fuel > 0 ? "aeolian.fire.unlit" : "aeolian.furnace.no_fuel"));
            else furnace.takeOut().forEach(player.getInventory()::placeItemBackInInventory);
        }
        return InteractionResult.SUCCESS;
    }

    private static void say(Player player, Component message) {
        player.sendOverlayMessage(message);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 0, 0.03, 0);
        if (state.getValue(CONTENT) != Content.SOLID && state.getValue(CONTENT) != Content.EMPTY && random.nextInt(4) == 0) level.addParticle(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 0, 0, 0);
        if (random.nextInt(10) == 0) level.playLocalSound(pos, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1, 1, false);
    }
}
