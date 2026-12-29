package dev.aeolian.mixin;

import dev.aeolian.misery.Torches;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/** Torches do nothing when the time comes that was scheduled for them. In Misery they burn down. */
@Mixin(BaseTorchBlock.class)
abstract class BaseTorchBlockMixin extends Block {
    private BaseTorchBlockMixin(Properties properties) {
        super(properties);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Torches.tick(state, level, pos);
    }
}
