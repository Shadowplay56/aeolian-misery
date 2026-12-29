package dev.aeolian.misery;

import dev.aeolian.caves.Collapse;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import org.jspecify.annotations.Nullable;

/** A zombie that can't get to somebody digs its way through anything softer than stone. */
final class DigGoal extends Goal {
    private static final double SEES = 24;
    private static final double REACH = 3;
    private static final int THINKS_EVERY = 10;
    private static final int HITS_EVERY = 10;
    private static final int CRACKS = 10;

    private final Zombie zombie;
    private @Nullable BlockPos block;
    private int ticks;

    DigGoal(Zombie zombie) {
        this.zombie = zombie;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = zombie.getTarget();
        if (zombie.tickCount % THINKS_EVERY > 1 || target == null || !Monsters.enabled() || !target.closerThan(zombie, SEES) || !(zombie.level() instanceof ServerLevel level)) return false;
        Path path = zombie.getNavigation().getPath();
        if (path != null && path.canReach() || zombie.isWithinMeleeAttackRange(target) && zombie.hasLineOfSight(target) || !EventHooks.canEntityGrief(level, zombie)) return false;
        block = inTheWay(level, target);
        return block != null;
    }

    /** The next block between this zombie and its target. */
    private @Nullable BlockPos inTheWay(ServerLevel level, LivingEntity target) {
        BlockPos feet = zombie.blockPosition();
        double x = target.getX() - zombie.getX();
        double z = target.getZ() - zombie.getZ();
        double up = target.getY() - zombie.getY();
        List<BlockPos> ways = new ArrayList<>();
        if (Math.max(Math.abs(x), Math.abs(z)) < 1 && up < -1) ways.add(feet.below());
        Direction alongX = x > 0 ? Direction.EAST : Direction.WEST;
        Direction alongZ = z > 0 ? Direction.SOUTH : Direction.NORTH;
        for (Direction side : Math.abs(x) > Math.abs(z) ? List.of(alongX, alongZ) : List.of(alongZ, alongX)) {
            BlockPos front = feet.relative(side);
            ways.add(front.above());
            // Up a step, straight on, or down a step.
            if (up > 1) ways.addAll(List.of(feet.above(2), front.above(2)));
            else ways.add(front);
            if (up < -1) ways.add(front.below());
        }
        for (BlockPos way : ways) if (canDig(level, way)) return way;
        return null;
    }

    private boolean canDig(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        float hardness = state.getDestroySpeed(level, pos);
        // Nobody should lose what is in their chests to this.
        return hardness >= 0 && hardness <= Misery.numbers().digHardest.get() && !state.requiresCorrectToolForDrops() && !state.hasBlockEntity()
                && !state.getCollisionShape(level, pos).isEmpty() && CommonHooks.canEntityDestroy(level, pos, zombie);
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity target = zombie.getTarget();
        return block != null && target != null && target.isAlive() && Monsters.enabled() && block.closerToCenterThan(zombie.position(), REACH) && zombie.level() instanceof ServerLevel level && canDig(level, block);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        ticks = 0;
        zombie.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (block == null || !(zombie.level() instanceof ServerLevel level)) return;
        BlockState state = level.getBlockState(block);
        zombie.getLookControl().setLookAt(block.getCenter());
        int needed = Math.max(1, (int) (state.getDestroySpeed(level, block) * Misery.numbers().digSeconds.get() * 20));
        ticks++;
        if (ticks % HITS_EVERY == 0) {
            zombie.swing(InteractionHand.MAIN_HAND);
            level.playSound(null, block, state.getSoundType(level, block, zombie).getHitSound(), SoundSource.HOSTILE, 1, 0.8F);
            level.destroyBlockProgress(zombie.getId(), block, Math.min(CRACKS - 1, CRACKS * ticks / needed));
        }
        if (ticks < needed) return;
        // It may have held up a ceiling.
        Collapse.disturb(level, Map.of(block, state), null);
        level.destroyBlock(block, true, zombie);
        block = null;
    }

    @Override
    public void stop() {
        if (block != null) zombie.level().destroyBlockProgress(zombie.getId(), block, -1);
        block = null;
    }
}
