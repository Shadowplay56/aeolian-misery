package dev.aeolian.earlygame;

import dev.aeolian.animals.Animals;
import dev.aeolian.animals.WaterskinItem;
import dev.aeolian.body.Thirst;
import dev.aeolian.core.AeolianConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Holds three drinks. Water from a river is made safe by boiling it over a campfire or by charcoal. Rain and melted snow are safe. */
public final class ClayPotBlock extends Block {
    enum Water implements StringRepresentable {
        DIRTY("dirty"), CLEAN("clean");

        private final String name;

        Water(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    static final int FULL = 3;
    static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, FULL);
    static final EnumProperty<Water> WATER = EnumProperty.create("water", Water.class);
    /** Stands on a tripod above a campfire. */
    static final BooleanProperty OVER_FIRE = BooleanProperty.create("over_fire");
    private static final VoxelShape SHAPE = Block.column(12, 0, 11);

    ClayPotBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LEVEL, 0).setValue(WATER, Water.CLEAN).setValue(OVER_FIRE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL, WATER, OVER_FIRE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(OVER_FIRE, context.getLevel().getBlockState(context.getClickedPos().below()).getBlock() instanceof CampfireBlock);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        if (side != Direction.DOWN) return state;
        if (boils(state, level, pos)) ticks.scheduleTick(pos, this, boilTicks());
        return state.setValue(OVER_FIRE, neighbour.getBlock() instanceof CampfireBlock);
    }

    public static boolean isFull(BlockState state) {
        return state.is(EarlyGame.CLAY_POT) && state.getValue(LEVEL) == FULL;
    }

    private static int boilTicks() {
        return AeolianConfig.preset().boilSeconds.get() * 20;
    }

    private static boolean isOverFire(LevelReader level, BlockPos pos) {
        return CampfireBlock.isLitCampfire(level.getBlockState(pos.below()));
    }

    private static boolean boils(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(LEVEL) > 0 && state.getValue(WATER) == Water.DIRTY && isOverFire(level, pos);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!boils(state, level, pos)) return;
        level.setBlock(pos, state.setValue(WATER, Water.CLEAN), UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.8F, 1.2F);
    }

    private void fill(Level level, BlockPos pos, BlockState state, int drinks, Water water) {
        if (state.getValue(LEVEL) > 0 && state.getValue(WATER) == Water.DIRTY) water = Water.DIRTY;
        BlockState filled = state.setValue(LEVEL, Math.min(FULL, state.getValue(LEVEL) + drinks)).setValue(WATER, water);
        level.setBlock(pos, filled, UPDATE_ALL);
        if (boils(filled, level, pos)) level.scheduleTick(pos, this, boilTicks());
    }

    private static void take(Level level, BlockPos pos, BlockState state, int drinks) {
        level.setBlock(pos, state.setValue(LEVEL, state.getValue(LEVEL) - drinks), UPDATE_ALL);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        int drinks = state.getValue(LEVEL);
        boolean clean = state.getValue(WATER) == Water.CLEAN;
        ItemStack result;
        SoundEvent sound;
        if (stack.is(EarlyGame.WATER_BUCKETS) && drinks < FULL) {
            result = stack.getCraftingRemainder().create();
            sound = SoundEvents.BUCKET_EMPTY;
            if (!level.isClientSide()) fill(level, pos, state, FULL, stack.is(EarlyGame.CLAY_CLEAN_WATER_BUCKET) ? Water.CLEAN : Water.DIRTY);
        } else if (stack.is(EarlyGame.CLAY_BUCKET) && drinks == FULL) {
            result = (clean ? EarlyGame.CLAY_CLEAN_WATER_BUCKET : EarlyGame.CLAY_WATER_BUCKET).toStack();
            sound = SoundEvents.BUCKET_FILL;
            if (!level.isClientSide()) take(level, pos, state, FULL);
        } else if (stack.is(Items.GLASS_BOTTLE) && drinks > 0) {
            result = PotionContents.createItemStack(Items.POTION, Potions.WATER);
            if (clean) result.set(EarlyGame.CLEAN_WATER.get(), Unit.INSTANCE);
            sound = SoundEvents.BOTTLE_FILL;
            if (!level.isClientSide()) take(level, pos, state, 1);
        } else if (stack.is(Animals.WATERSKIN) && drinks > 0 && WaterskinItem.room(stack) > 0) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            int poured = Math.min(drinks, WaterskinItem.room(stack));
            WaterskinItem.fill(stack, poured, clean);
            take(level, pos, state, poured);
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1, 0.8F);
            return InteractionResult.SUCCESS_SERVER;
        } else if (stack.is(Items.CHARCOAL) && drinks > 0 && !clean) {
            result = ItemStack.EMPTY;
            sound = SoundEvents.BREWING_STAND_BREW;
            if (!level.isClientSide()) level.setBlock(pos, state.setValue(WATER, Water.CLEAN), UPDATE_ALL);
        } else if (stack.is(Items.SNOW_BLOCK) && drinks < FULL && isOverFire(level, pos)) {
            result = ItemStack.EMPTY;
            sound = SoundEvents.SNOW_PLACE;
            if (!level.isClientSide()) fill(level, pos, state, 1, Water.CLEAN);
        } else {
            return stack.isEmpty() ? InteractionResult.TRY_WITH_EMPTY_HAND : InteractionResult.PASS;
        }
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1, 1);
        if (result.isEmpty()) stack.consume(1, player);
        else player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, result));
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(LEVEL) == 0) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server && Thirst.drink(server, 1, state.getValue(WATER) == Water.CLEAN)) take(level, pos, state, 1);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void handlePrecipitation(BlockState state, Level level, BlockPos pos, Biome.Precipitation precipitation) {
        if (precipitation == Biome.Precipitation.RAIN && state.getValue(LEVEL) < FULL) fill(level, pos, state, 1, Water.CLEAN);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(LEVEL) == 0 || !isOverFire(level, pos)) return;
        double x = pos.getX() + 0.35 + random.nextDouble() * 0.3;
        double z = pos.getZ() + 0.35 + random.nextDouble() * 0.3;
        level.addParticle(ParticleTypes.BUBBLE_POP, x, pos.getY() + 0.65, z, 0, 0.01, 0);
        if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.WHITE_SMOKE, x, pos.getY() + 0.8, z, 0, 0.03, 0);
    }
}
