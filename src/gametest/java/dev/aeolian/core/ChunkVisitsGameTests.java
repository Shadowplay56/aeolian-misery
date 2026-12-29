package dev.aeolian.core;

import dev.aeolian.gametest.TestPlayer;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.LongPredicate;
import java.util.stream.IntStream;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.PlayerChunkSender;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;

public final class ChunkVisitsGameTests {
    public static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

    static {
        TESTS.put("land_is_only_shown_when_its_seasons_are_done", ChunkVisitsGameTests::holdBack);
        TESTS.put("snow_waits_until_the_game_knows_who_stands_there", ChunkVisitsGameTests::knowsWhoIsThere);
        TESTS.put("the_nearest_chunk_comes_first", ChunkVisitsGameTests::nearest);
    }

    private ChunkVisitsGameTests() {}

    private static void holdBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Far from the other tests, because a year passes over it.
        ChunkPos pos = new ChunkPos(3000, 3000);
        level.setChunkForced(pos.x(), pos.z(), true);
        TestPlayer player = new TestPlayer(helper);
        PlayerChunkSender sender = new PlayerChunkSender(true);
        // Other tests may move the calendar on at any time.
        double[] today = new double[1];
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(level.getChunkSource().chunkMap.getChunkToSend(pos.pack()) != null, "waiting for the chunk");
        }).thenExecute(() -> {
            LevelChunk chunk = level.getChunk(pos.x(), pos.z());
            today[0] = WorldState.get(level.getServer()).calendarDay();
            chunk.setData(ChunkData.LAST_DAY, today[0] - 0.5);
            AeolianServer.onChunkWatch(new ChunkWatchEvent.Watch(player, chunk, level));
            helper.assertFalse(AeolianServer.isHeldBack(chunk), "after half a day there is nothing to hide");
            chunk.setData(ChunkData.LAST_DAY, today[0] - 30);
            AeolianServer.onChunkWatch(new ChunkWatchEvent.Watch(player, chunk, level));
            sender.markChunkPendingToSend(chunk);
            sender.sendNextChunks(player);
            helper.assertTrue(sender.isPending(pos.pack()), "nobody should see how a month passes over the land");
        }).thenWaitUntil(() -> {
            sender.sendNextChunks(player);
            helper.assertFalse(sender.isPending(pos.pack()), "waiting for the chunk to be sent");
        }).thenExecute(() -> {
            double day = level.getChunk(pos.x(), pos.z()).getData(ChunkData.LAST_DAY);
            helper.assertTrue(day >= today[0], "it should be up to date, not from day " + day);
            level.setChunkForced(pos.x(), pos.z(), false);
        }).thenSucceed();
    }

    /** Otherwise snow comes up around players and animals that the game can't find yet, and nothing lifts them on top of it. */
    private static void knowsWhoIsThere(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> places = IntStream.range(0, 12).mapToObj(i -> new ChunkPos(3200 + 20 * i, 3000)).toList();
        for (ChunkPos pos : places) level.setChunkForced(pos.x(), pos.z(), true);
        Set<ChunkPos> visited = new HashSet<>();
        helper.onEachTick(() -> {
            for (ChunkPos pos : places) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x(), pos.z());
                if (chunk == null || chunk.getExistingDataOrNull(ChunkData.LAST_DAY) == null || !visited.add(pos)) continue;
                helper.assertTrue(level.areEntitiesLoaded(pos.pack()), "the snow should wait until the game knows who stands there, at " + pos);
            }
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertValueEqual(visited.size(), places.size(), "chunks visited"))
                .thenExecute(() -> places.forEach(pos -> level.setChunkForced(pos.x(), pos.z(), false))).thenSucceed();
    }

    private static void nearest(GameTestHelper helper) {
        LongPredicate any = pos -> true;
        LongSet chunks = LongSet.of(ChunkPos.pack(10, 0), ChunkPos.pack(-3, -4), ChunkPos.pack(0, 20));
        helper.assertValueEqual(ChunkVisits.nearest(chunks, any, ChunkPos.pack(0, 0)), ChunkPos.pack(-3, -4), "nearest chunk to one player");
        helper.assertValueEqual(ChunkVisits.nearest(chunks, any, ChunkPos.pack(0, 0), ChunkPos.pack(1, 19)), ChunkPos.pack(0, 20), "nearest chunk to any of two players");
        helper.assertTrue(chunks.contains(ChunkVisits.nearest(chunks, any)), "without players any chunk will do");
        helper.assertValueEqual(ChunkVisits.nearest(chunks, pos -> ChunkPos.getX(pos) >= 0, ChunkPos.pack(0, 0)), ChunkPos.pack(10, 0), "nearest chunk that is ready");
        helper.assertValueEqual(ChunkVisits.nearest(chunks, pos -> false, ChunkPos.pack(0, 0)), ChunkPos.INVALID_CHUNK_POS, "nearest chunk if none is ready");
        helper.succeed();
    }
}
