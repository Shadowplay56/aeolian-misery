package dev.aeolian.core;

import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.fire.BurntLand;
import dev.aeolian.food.FoodStorage;
import dev.aeolian.seasons.Leaves;
import dev.aeolian.snow.Snow;
import dev.aeolian.water.Mud;
import dev.aeolian.water.Ponds;
import dev.aeolian.water.Puddles;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.LongPredicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

/** Brings the chunks of one dimension up to date, one after the other: first those that a player waits for, and always the nearest one. */
final class ChunkVisits implements WorkScheduler.Work {
    /** After more days than this, whoever comes back would see the land change. */
    private static final double LONG_AWAY = 1;

    private final ServerLevel level;
    private final LongSet loaded = new LongOpenHashSet();
    /** Players get these when they are up to date. Otherwise they would watch the snow of a whole winter appear at once. */
    private final LongSet wanted = new LongOpenHashSet();
    private final LongSet waiting = new LongOpenHashSet();
    /** Just loaded, but which buildings stand there is not known yet. */
    private final LongSet arriving = new LongOpenHashSet();
    /** Wanted too, but there is still something missing beside them. */
    private final LongSet incomplete = new LongOpenHashSet();
    /** What is left to do in the chunk at {@link #at}. */
    private final Deque<WorkScheduler.Work> parts = new ArrayDeque<>();
    private long at;

    ChunkVisits(ServerLevel level) {
        this.level = level;
    }

    void load(LevelChunk chunk) {
        long pos = chunk.getPos().pack();
        arriving.add(pos);
        Structures.fetch(level, chunk, () -> {
            if (arriving.remove(pos)) settle(pos);
        });
    }

    private void settle(long pos) {
        loaded.add(pos);
        for (int i = 0; i < 9; i++) {
            long near = beside(pos, i);
            if (!isSurrounded(near)) continue;
            waiting.add(near);
            if (incomplete.remove(near)) wanted.add(near);
        }
        AeolianServer.scheduler().submit(this, this);
    }

    void unload(long pos) {
        for (LongSet chunks : List.of(loaded, wanted, waiting, arriving, incomplete)) chunks.remove(pos);
        if (pos == at) parts.clear();
    }

    /** The game is about to send this chunk to a player. */
    void want(LevelChunk chunk) {
        Double last = chunk.getExistingDataOrNull(ChunkData.LAST_DAY);
        long pos = chunk.getPos().pack();
        if (last == null || WorldState.get(level.getServer()).calendarDay() - last > LONG_AWAY) (isSurrounded(pos) ? wanted : incomplete).add(pos);
    }

    /** It is time to look at this chunk again. */
    void add(long pos) {
        waiting.add(pos);
    }

    /** All chunks that are loaded, not all of them ticking. */
    LongSet loaded() {
        return loaded;
    }

    boolean isWanted(long pos) {
        return wanted.contains(pos) || incomplete.contains(pos);
    }

    int size() {
        return wanted.size() + waiting.size();
    }

    /** A visit looks over the edge, for shade and drifting snow. Were nothing there, the game would stop to create it. */
    private boolean isSurrounded(long pos) {
        for (int i = 0; i < 9; i++) if (!loaded.contains(beside(pos, i))) return false;
        return true;
    }

    private static long beside(long pos, int i) {
        return ChunkPos.pack(ChunkPos.getX(pos) + i % 3 - 1, ChunkPos.getZ(pos) + i / 3 - 1);
    }

    @Override
    public boolean step() {
        if (parts.isEmpty()) {
            long[] players = level.players().stream().mapToLong(player -> player.chunkPosition().pack()).toArray();
            LongSet next = wanted;
            at = nearest(next, this::isKnown, players);
            if (at == ChunkPos.INVALID_CHUNK_POS) at = nearest(next = waiting, this::isKnown, players);
            // Asked again in the next tick.
            if (at == ChunkPos.INVALID_CHUNK_POS) return true;
            waiting.remove(at);
            LevelChunk chunk = chunk();
            // The game only sends what has all its neighbours.
            if (chunk != null && (next == wanted || isSurrounded(at))) visit(chunk);
        } else if (chunk() == null) {
            parts.clear();
        } else if (parts.peek().step()) {
            parts.poll();
        }
        if (parts.isEmpty()) wanted.remove(at);
        return false;
    }

    /** The day is noted when a visit begins, so what is left undone when the server stops would never be done. */
    void finish() {
        while (!parts.isEmpty()) step();
    }

    /**
     * Whether the game can find the players and animals in this chunk. That takes longer than loading the land. Until then snow would come up
     * around them, and nothing would lift them on top of it.
     */
    // shortcut: a chunk whose animals can't be read from a broken file is never sent. Give up waiting after a while if that ever comes up
    private boolean isKnown(long pos) {
        return level.areEntitiesLoaded(pos);
    }

    /** The one of these with the shortest way to any of the players, or {@link ChunkPos#INVALID_CHUNK_POS}. */
    static long nearest(LongSet chunks, LongPredicate which, long... players) {
        long best = ChunkPos.INVALID_CHUNK_POS;
        long least = Long.MAX_VALUE;
        for (LongIterator all = chunks.iterator(); all.hasNext(); ) {
            long pos = all.nextLong();
            long distance = Long.MAX_VALUE - 1;
            for (long player : players) {
                long dx = ChunkPos.getX(pos) - ChunkPos.getX(player);
                long dz = ChunkPos.getZ(pos) - ChunkPos.getZ(player);
                distance = Math.min(distance, dx * dx + dz * dz);
            }
            if (distance < least && which.test(pos)) {
                least = distance;
                best = pos;
            }
        }
        return best;
    }

    private @Nullable LevelChunk chunk() {
        return level.getChunkSource().getChunkNow(ChunkPos.getX(at), ChunkPos.getZ(at));
    }

    /** What has to be done in a chunk since it was last looked at. */
    private void visit(LevelChunk chunk) {
        double day = WorldState.get(level.getServer()).calendarDay();
        // New land looks as if the last year had passed over it.
        Double last = chunk.getExistingDataOrNull(ChunkData.LAST_DAY);
        double from = last == null ? day - 4 * AeolianConfig.DAYS_PER_SEASON.get() : Math.min(last, day);
        chunk.setData(ChunkData.LAST_DAY, day);
        parts.add(new Leaves.Visit(level, chunk, from, day));
        if (AeolianConfig.enabled(Part.SNOW)) parts.add(new Snow.Visit(level, chunk, from, day));
        parts.add(new Puddles.Visit(level, chunk, from, day));
        parts.add(new Ponds(level, chunk));
        parts.add(new Mud(level, chunk, from, day));
        parts.add(new BurntLand(level, chunk, from, day));
        if (AeolianConfig.enabled(Part.FOOD)) parts.add(new FoodStorage(level, chunk, from, day));
    }
}
