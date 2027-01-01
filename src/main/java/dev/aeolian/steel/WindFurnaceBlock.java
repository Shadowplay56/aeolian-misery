package dev.aeolian.steel;

import com.mojang.serialization.MapCodec;
import dev.aeolian.earlygame.EarlyGame;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.ItemAbilities;
import org.jspecify.annotations.Nullable;

/** Makes raw steel while the wind blows into it. Its fire shows how well it draws. */
public final class WindFurnaceBlock extends BaseEntityBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** Where the opening looks to. */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Dull red, orange, and white for enough draught. */
    public static final IntegerProperty GLOW = IntegerProperty.create("glow", 0, 2);

    WindFurnaceBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false).setValue(GLOW, 0));
    }

    @Override
    protected MapCodec<WindFurnaceBlock> codec() {
        return simpleCodec(WindFurnaceBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT, GLOW);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WindFurnaceBlockEntity(pos, state);
    }

    /** A batch whose fire is out goes on cooling, so this doesn't stop with the fire. */
    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, Steel.WIND_FURNACE_ENTITY.get(), (at, pos, now, furnace) -> {
            if (Math.floorMod(at.getGameTime() + pos.hashCode(), 20) == 0) furnace.second();
        });
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        boolean crucible = stack.is(Steel.FILLED_CRUCIBLE);
        boolean lighter = stack.canPerformAction(ItemAbilities.FIRESTARTER_LIGHT);
        boolean fuel = level.fuelValues().isFuel(stack);
        if (stack.is(EarlyGame.FIRE_DRILL) || !crucible && !lighter && !fuel) return stack.isEmpty() ? InteractionResult.TRY_WITH_EMPTY_HAND : InteractionResult.PASS;
        if (level.isClientSide() || !(level.getBlockEntity(pos) instanceof WindFurnaceBlockEntity furnace)) return InteractionResult.SUCCESS;
        String problem;
        if (crucible) {
            problem = furnace.fill();
            if (problem == null) stack.consume(1, player);
        } else if (lighter && state.getValue(LIT)) {
            // The game repeats a held click, and the next one would set fire to what is beside the furnace.
            problem = null;
        } else if (lighter) {
            problem = furnace.whyNotLit();
            if (problem == null) {
                level.setBlock(pos, state.setValue(LIT, true), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1, 1);
                stack.hurtAndBreak(1, player, hand);
            }
        } else {
            problem = stack.is(EarlyGame.HOT_FUELS) ? furnace.addFuel(stack) : "aeolian.furnace.not_hot_enough";
            if (problem == null) stack.consume(1, player);
        }
        player.sendOverlayMessage(problem == null ? furnace.describe() : Component.translatable(problem));
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof WindFurnaceBlockEntity furnace && player instanceof ServerPlayer) {
            player.sendOverlayMessage(furnace.describe());
            if (furnace.isFinished() || player.isSecondaryUseActive() && !furnace.isHot()) player.getInventory().placeItemBackInInventory(furnace.takeOut());
        }
        return InteractionResult.SUCCESS;
    }

    /** What keeps the wind furnace here from being lit, or null if nothing does or there is none. */
    public static @Nullable String whyNotLit(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof WindFurnaceBlockEntity furnace ? furnace.whyNotLit() : null;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        int top = level.getBlockState(pos.above(3)).is(Blocks.BRICKS) ? 4 : 1;
        level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, pos.getX() + 0.5, pos.getY() + top + 0.1, pos.getZ() + 0.5, 0, 0.07, 0);
        if (random.nextInt(8) == 0) level.playLocalSound(pos, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1, 1, false);
        if (state.getValue(GLOW) < 2) return;
        // Air on its way into the opening.
        Direction out = state.getValue(FACING);
        for (int i = 0; i < 3; i++) {
            double away = 1 + random.nextDouble() * 1.6;
            double side = random.nextDouble() * 0.8 - 0.4;
            // They fly through blocks and lose 4% of their speed per tick, so this lets them come to rest inside the furnace.
            double speed = away * 0.04;
            double inwards = side * 0.04;
            level.addParticle(ParticleTypes.CLOUD, pos.getX() + 0.5 + out.getStepX() * away + out.getStepZ() * side, pos.getY() + 0.2 + random.nextDouble() * 0.6,
                    pos.getZ() + 0.5 + out.getStepZ() * away + out.getStepX() * side, -out.getStepX() * speed - out.getStepZ() * inwards, 0, -out.getStepZ() * speed - out.getStepX() * inwards);
        }
        if (random.nextInt(4) == 0) level.playLocalSound(pos, SoundEvents.BREEZE_IDLE_GROUND, SoundSource.BLOCKS, 0.3F, 0.6F, false);
    }
}
