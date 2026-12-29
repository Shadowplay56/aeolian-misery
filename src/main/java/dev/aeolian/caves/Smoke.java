package dev.aeolian.caves;

import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.seasons.Seasons;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A fire in a closed room uses up the air, at any height. A hole or a door is enough to let some in. */
final class Smoke {
    /** Fires that need air. */
    private static final TagKey<Block> SMOKES = TagKey.create(Registries.BLOCK, Aeolian.id("uses_up_air"));

    private Smoke() {}

    /** Whether this place is in a small closed room together with a fire. */
    static boolean fills(ServerLevel level, BlockPos from) {
        int most = AeolianConfig.preset().hardship.smokeSpace.get();
        if (most == 0 || level.canSeeSky(from) || !Air.isAir(level, from, level.getBlockState(from))) return false;
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue open = new LongArrayFIFOQueue();
        seen.add(from.asLong());
        open.enqueue(from.asLong());
        BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
        boolean fire = false;
        int space = 1;
        while (!open.isEmpty()) {
            long pos = open.dequeueLong();
            for (Direction side : Direction.values()) {
                long beside = BlockPos.offset(pos, side);
                if (!seen.add(beside)) continue;
                next.set(beside);
                if (!level.isLoaded(next)) return false;
                BlockState state = level.getBlockState(next);
                fire |= Seasons.isBurning(state, SMOKES);
                if (!Air.isAir(level, next, state)) continue;
                if (++space > most || level.canSeeSky(next)) return false;
                open.enqueue(beside);
            }
        }
        return fire;
    }
}
