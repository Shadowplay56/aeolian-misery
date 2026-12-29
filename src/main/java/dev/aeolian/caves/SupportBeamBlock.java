package dev.aeolian.caves;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Upright it is a post, lying it is a beam that carries the ceiling from one post or wall to the next. {@link Stability} has the rules. */
public final class SupportBeamBlock extends RotatedPillarBlock {
    private static final VoxelShape POST = Block.column(8, 0, 16);
    private static final VoxelShape ALONG_X = Block.box(0, 0, 4, 16, 16, 12);
    private static final VoxelShape ALONG_Z = Block.box(4, 0, 0, 12, 16, 16);

    SupportBeamBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(AXIS)) {
            case X -> ALONG_X;
            case Y -> POST;
            case Z -> ALONG_Z;
        };
    }

    /** Or animals and monsters would try to walk through it for ever. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
