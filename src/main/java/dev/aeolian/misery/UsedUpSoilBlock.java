package dev.aeolian.misery;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Too many harvests. It takes manure or a long rest until something grows here again. */
final class UsedUpSoilBlock extends Block {
    /** A block gets a random tick about this often per day of the game. */
    private static final double TICKS_PER_DAY = 24000 * 3 / 4096.0;

    UsedUpSoilBlock(Properties properties) {
        super(properties);
    }

    // shortcut: rests only while somebody is near enough for random ticks, a visit of the chunk after a long time could catch up
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextDouble() < 1 / (TICKS_PER_DAY * Misery.numbers().soilRestDays.get())) level.setBlockAndUpdate(pos, Blocks.DIRT.defaultBlockState());
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Fields.MANURE)) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (level instanceof ServerLevel server) {
            stack.consume(1, player);
            server.setBlockAndUpdate(pos, Blocks.DIRT.defaultBlockState());
            server.playSound(null, pos, SoundEvents.BONE_MEAL_USE, SoundSource.BLOCKS, 1, 1);
            server.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 8, 0.3, 0.1, 0.3, 0);
        }
        return InteractionResult.SUCCESS;
    }
}
