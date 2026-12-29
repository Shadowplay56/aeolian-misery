package dev.aeolian.misery;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;

/** What is left of a torch: a charred stick without a flame. */
final class BurntTorch {
    private BurntTorch() {}

    static final class Standing extends TorchBlock {
        Standing(SimpleParticleType flame, Properties properties) {
            super(flame, properties);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {}
    }

    static final class OnWall extends WallTorchBlock {
        OnWall(SimpleParticleType flame, Properties properties) {
            super(flame, properties);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {}
    }
}
