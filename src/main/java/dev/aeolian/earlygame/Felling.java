package dev.aeolian.earlygame;

import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianServer;
import dev.aeolian.core.PlacedBlocks;
import dev.aeolian.misery.Monsters;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/** Step 4: a natural tree that is cut through falls over, away from the player. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
final class Felling {
    private record Cut(ResourceKey<Level> dimension, BlockPos pos) {}

    /** Fewer leaves than this are not a tree. */
    private static final int LEAST_LEAVES = 4;
    private static final int LEAF_REACH = 6;
    /** Two cuts in one tree are never farther apart. */
    private static final int TREE_REACH = 48;
    private static final int STRAIGHT = 2;
    private static final int DIAGONAL = 3;

    /** The mod Dynamic Trees fells its trees itself. Without it, this is empty. */
    private static final TagKey<Block> FELLED_BY_OTHERS = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("dynamictrees", "branches"));

    private Felling() {}

    @SubscribeEvent
    static void onBreak(BreakBlockEvent event) {
        Player player = event.getPlayer();
        BlockState log = event.getState();
        if (!EarlyGame.enabled() || event.isCanceled() || !(event.getLevel() instanceof ServerLevel level) || player.hasInfiniteMaterials()
                || !log.is(BlockTags.LOGS) || log.is(FELLED_BY_OTHERS) || !player.getMainHandItem().is(ItemTags.AXES) || PlacedBlocks.isBuilt(level, event.getPos())) return;
        BlockPos pos = event.getPos().immutable();
        // The log is still there now. The queue runs at the end of this tick, when it is gone.
        AeolianServer.scheduler().submitUrgent(new Cut(level.dimension(), pos), () -> {
            if (!level.getBlockState(pos).is(log.getBlock())) fell(level, pos, log.getBlock(), player);
            return true;
        });
    }

    /** Lets everything fall that only the log at this position held up. */
    private static void fell(ServerLevel level, BlockPos cut, Block wood, Player player) {
        List<BlockPos> logs = findLogs(level, cut, wood);
        if (logs.isEmpty() || logs.size() > AeolianConfig.preset().maxTreeLogs.get()) return;
        List<BlockPos> leaves = findLeaves(level, logs);
        if (leaves.size() < LEAST_LEAVES) return;
        // When several cuts have waited in the queue, the first of them brings it down.
        if (!level.getEntitiesOfClass(FallingTree.class, new AABB(cut).inflate(TREE_REACH), tree -> tree.willTake(logs.getFirst())).isEmpty()) return;

        ItemStack axe = player.getMainHandItem();
        if (axe.is(ItemTags.AXES)) axe.hurtAndBreak(logs.size(), player, InteractionHand.MAIN_HAND);
        double x = cut.getX() + 0.5 - player.getX();
        double z = cut.getZ() + 0.5 - player.getZ();
        List<BlockPos> blocks = new ArrayList<>(logs);
        blocks.addAll(leaves);
        blocks.sort(Comparator.comparingInt((BlockPos pos) -> pos.getY()).reversed());
        Monsters.treeFalls(level, cut);
        level.addFreshEntity(FallingTree.of(level, cut, blocks, x * x + z * z < 0.01 ? 0 : Math.atan2(z, x)));
    }

    /** The logs that only the cut one held up. Trees may touch, so a log stays if its way to the ground is shorter elsewhere. */
    private static List<BlockPos> findLogs(ServerLevel level, BlockPos cut, Block wood) {
        int most = 4 * AeolianConfig.preset().maxTreeLogs.get() + 4;
        Map<BlockPos, Integer> fromCut = spread(List.of(cut), pos -> level.getBlockState(pos).is(wood) && !PlacedBlocks.isBuilt(level, pos), most);
        List<BlockPos> grounded = fromCut.keySet().stream().filter(pos -> isGround(level, pos.below())).toList();
        int cutHeight = spread(grounded, fromCut::containsKey, most).getOrDefault(cut, 0);
        fromCut.remove(cut);
        Map<BlockPos, Integer> fromGround = spread(grounded.stream().filter(fromCut::containsKey).toList(), fromCut::containsKey, most);

        // A trunk two logs thick stands until all of it is cut.
        BlockPos above = cut.above();
        boolean thick = Direction.Plane.HORIZONTAL.stream().anyMatch(side -> fromCut.containsKey(above.relative(side)));
        if (thick && fromGround.getOrDefault(above, Integer.MAX_VALUE) <= cutHeight + STRAIGHT + DIAGONAL) return List.of();
        return fromCut.keySet().stream().filter(pos -> cutHeight + fromCut.get(pos) < fromGround.getOrDefault(pos, Integer.MAX_VALUE)).toList();
    }

    private static boolean isGround(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES) && state.isFaceSturdy(level, pos, Direction.UP);
    }

    /**
     * The length of the shortest way from the starts to every block that can be reached. Diagonal steps count for more, so a trunk
     * belongs to its own foot and not to the tree that stands corner to corner with it.
     */
    private static Map<BlockPos, Integer> spread(Collection<BlockPos> starts, Predicate<BlockPos> goesOn, int most) {
        record Way(BlockPos pos, int length) {}
        Map<BlockPos, Integer> lengths = new HashMap<>();
        PriorityQueue<Way> open = new PriorityQueue<>(Comparator.comparingInt(Way::length));
        starts.forEach(pos -> open.add(new Way(pos, 0)));
        while (!open.isEmpty() && lengths.size() <= most) {
            Way way = open.poll();
            if (lengths.putIfAbsent(way.pos, way.length) != null) continue;
            for (BlockPos next : BlockPos.betweenClosed(way.pos.offset(-1, -1, -1), way.pos.offset(1, 1, 1))) {
                if (lengths.containsKey(next) || !goesOn.test(next)) continue;
                open.add(new Way(next.immutable(), way.length + (next.distManhattan(way.pos) == 1 ? STRAIGHT : DIAGONAL)));
            }
        }
        return lengths;
    }

    /** Natural leaves around these logs, except those that are closer to another tree. */
    private static List<BlockPos> findLeaves(ServerLevel level, List<BlockPos> logs) {
        Map<BlockPos, Integer> steps = new HashMap<>();
        logs.forEach(pos -> steps.put(pos, 0));
        ArrayDeque<BlockPos> open = new ArrayDeque<>(logs);
        List<BlockPos> leaves = new ArrayList<>();
        while (!open.isEmpty()) {
            BlockPos pos = open.poll();
            int step = steps.get(pos) + 1;
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                BlockState state = level.getBlockState(next);
                if (steps.containsKey(next) || !state.hasProperty(LeavesBlock.DISTANCE) || state.getValue(LeavesBlock.PERSISTENT) || state.getValue(LeavesBlock.DISTANCE) < step) continue;
                steps.put(next, step);
                leaves.add(next);
                if (step < LEAF_REACH) open.add(next);
            }
        }
        return leaves;
    }
}
