package dev.aeolian.steel;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import org.jspecify.annotations.Nullable;

/** Puts a few blocks of graphite against one of the deep coal seams of a chunk, so it must run after the ores. */
public final class GraphiteFeature extends Feature<NoneFeatureConfiguration> {
    private static final int LOWEST = 0;
    private static final int HIGHEST = 40;

    GraphiteFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        List<BlockPos> beside = new ArrayList<>();
        for (BlockPos coal : coal(level, context.origin())) addRock(level, coal, beside);
        if (beside.isEmpty()) return false;

        List<BlockPos> vein = new ArrayList<>(List.of(beside.get(random.nextInt(beside.size()))));
        for (int size = 2 + random.nextInt(4); vein.size() < size; ) {
            List<BlockPos> next = new ArrayList<>();
            for (BlockPos pos : vein) addRock(level, pos, next);
            next.removeAll(vein);
            if (next.isEmpty()) break;
            vein.add(next.get(random.nextInt(next.size())));
        }
        if (vein.size() < 2) return false;
        for (BlockPos pos : vein) setBlock(level, pos, ore(level.getBlockState(pos)));
        return true;
    }

    private static List<BlockPos> coal(WorldGenLevel level, BlockPos origin) {
        ChunkAccess chunk = level.getChunk(origin);
        List<BlockPos> found = new ArrayList<>();
        for (int bottom = LOWEST; bottom <= HIGHEST; bottom += 16) {
            if (!chunk.getSection(chunk.getSectionIndex(bottom)).maybeHas(state -> state.is(BlockTags.COAL_ORES))) continue;
            for (BlockPos pos : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), bottom, chunk.getPos().getMinBlockZ(), chunk.getPos().getMaxBlockX(), Math.min(bottom + 15, HIGHEST), chunk.getPos().getMaxBlockZ())) {
                if (chunk.getBlockState(pos).is(BlockTags.COAL_ORES)) found.add(pos.immutable());
            }
        }
        return found;
    }

    /** Adds the rock around this block that ore can take the place of. */
    private static void addRock(WorldGenLevel level, BlockPos pos, List<BlockPos> to) {
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (next.getY() >= LOWEST && next.getY() <= HIGHEST && ore(level.getBlockState(next)) != null) to.add(next);
        }
    }

    private static @Nullable BlockState ore(BlockState rock) {
        if (rock.is(BlockTags.STONE_ORE_REPLACEABLES)) return Steel.GRAPHITE_ORE.get().defaultBlockState();
        return rock.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES) ? Steel.DEEPSLATE_GRAPHITE_ORE.get().defaultBlockState() : null;
    }
}
