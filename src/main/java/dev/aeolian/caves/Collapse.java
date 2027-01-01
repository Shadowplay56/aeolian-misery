package dev.aeolian.caves;

import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianServer;
import dev.aeolian.core.PlacedBlocks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/** Rock comes down where digging or an explosion took away what held it. Nothing is ever checked anywhere else, so natural caves stay as they are. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class Collapse {
    private static final int DUST_TICKS = 10;
    private static final int FALLS_PER_STEP = 20;
    /** A wider span than this many blocks beyond the reach of the supports makes no difference. */
    private static final int WIDEST = 8;

    private static final int OVERHEAD = 64;

    private record Site(ServerLevel level, SectionPos section) {}

    /** What was broken since the last look. Whoever breaks a lot at once causes one check and not thousands. */
    private static final Map<Site, Map<BlockPos, BlockState>> BROKEN = new HashMap<>();

    /** Ceilings that are cracking. A restart forgets them, and they stay up. */
    private static final List<Cracking> CRACKING = new ArrayList<>();

    private record Cracking(ServerLevel level, List<BlockPos> ceiling, long due) {}

    private Collapse() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onBreak(BreakBlockEvent event) {
        // Creative players take out single blocks, as with trees.
        if (event.getLevel() instanceof ServerLevel level && event.getPlayer() instanceof ServerPlayer player && !player.hasInfiniteMaterials()) disturb(level, Map.of(event.getPos().immutable(), event.getState()), player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onExplosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Map<BlockPos, BlockState> hit = new HashMap<>();
        for (BlockPos pos : event.getAffectedBlocks()) if (!level.getBlockState(pos).isAir()) hit.put(pos.immutable(), level.getBlockState(pos));
        disturb(level, hit, null);
    }

    /** Call this with the blocks that are about to be removed, or have just been. */
    public static void disturb(ServerLevel level, Map<BlockPos, BlockState> removed, @Nullable ServerPlayer player) {
        if (!Caves.isOn(level) || removed.isEmpty()) return;
        Site site = new Site(level, SectionPos.of(removed.keySet().iterator().next()));
        Map<BlockPos, BlockState> broken = BROKEN.computeIfAbsent(site, key -> new HashMap<>());
        removed.forEach(broken::putIfAbsent);
        AeolianServer.scheduler().submitUrgent(site, () -> {
            check(level, BROKEN.remove(site), player, level.getRandom().nextDouble());
            return true;
        });
    }

    /** Whether something starts to crack. It does if the roll, from 0 to 1, is below the chance. */
    static boolean check(ServerLevel level, Map<BlockPos, BlockState> removed, @Nullable ServerPlayer player, double roll) {
        Map<BlockPos, BlockState> gone = new HashMap<>(removed);
        gone.entrySet().removeIf(block -> level.getBlockState(block.getKey()) == block.getValue());
        if (gone.isEmpty()) return false;
        AeolianConfig.Preset preset = AeolianConfig.preset();
        BoundingBox hole = BoundingBox.encapsulatingPositions(gone.keySet()).orElseThrow();
        Stability now = new Stability(level, hole);
        List<BlockPos> lost = lost(level, now, new Stability(level, hole, gone), hole);
        if (lost.isEmpty()) return false;

        BlockPos first = lost.getFirst();
        boolean falls = roll < chance(level, now, first);
        List<BlockPos> ceiling = falls ? spread(level, now, lost) : lost;
        shake(level, ceiling, falls);
        if (!falls) return false;
        CRACKING.add(new Cracking(level, ceiling, level.getGameTime() + (long) (preset.collapseSeconds.get() * 20)));
        if (player != null) player.sendOverlayMessage(Component.translatable("aeolian.cave.cracking"));
        return true;
    }

    /** The natural ceilings that nothing holds any more since these blocks are gone, nearest first. */
    private static List<BlockPos> lost(ServerLevel level, Stability now, Stability before, BoundingBox hole) {
        AeolianConfig.Preset preset = AeolianConfig.preset();
        int reach = preset.supportReach.get();
        Set<BlockPos> near = new LinkedHashSet<>();
        BlockPos.betweenClosedStream(hole.minX() - reach, hole.minY() + 1, hole.minZ() - reach, hole.maxX() + reach, hole.maxY() + preset.supportWall.get(), hole.maxZ() + reach)
                .filter(now::isCeiling).map(BlockPos::immutable).forEach(near::add);
        for (BlockPos beam : before.beams()) {
            if (now.beams().contains(beam)) continue;
            BlockPos.betweenClosedStream(beam.offset(-reach, -1, -reach), beam.offset(reach, 3, reach)).filter(now::isCeiling).map(BlockPos::immutable).forEach(near::add);
        }
        return near.stream().filter(pos -> !now.holds(pos) && (!before.isCeiling(pos) || before.holds(pos)) && !PlacedBlocks.isBuilt(level, pos))
                .sorted(Comparator.comparingDouble(pos -> pos.distSqr(hole.getCenter()))).toList();
    }

    /** For /aeolian debug stability: the ceiling above this place. */
    public static String describe(ServerLevel level, BlockPos pos) {
        if (!Caves.isOn(level)) return "Ceilings always hold here.";
        AeolianConfig.Preset preset = AeolianConfig.preset();
        Stability stability = new Stability(level, new BoundingBox(pos));
        BlockPos ceiling = stability.overhead(pos, OVERHEAD);
        if (ceiling == null) return "There is no ceiling here.";
        String name = level.getBlockState(ceiling).getBlock().getName().getString();
        stability = new Stability(level, new BoundingBox(ceiling));
        if (!stability.isCeiling(ceiling)) return name + " at height " + ceiling.getY() + " never falls.";
        if (PlacedBlocks.isBuilt(level, ceiling)) return name + " at height " + ceiling.getY() + " was built and never falls.";
        int reach = preset.supportReach.get();
        int span = stability.span(ceiling, reach + WIDEST);
        if (span <= reach) return String.format(Locale.ROOT, "%s at height %d holds. Its support is %d blocks away, up to %d are fine.", name, ceiling.getY(), span, reach);
        return String.format(Locale.ROOT, "%s at height %d is loose. The nearest support is %s blocks away, up to %d are fine. When it is disturbed, it falls with a chance of %.0f%%.",
                name, ceiling.getY(), span > reach + WIDEST ? "more than " + (span - 1) : span, reach, 100 * chance(level, stability, ceiling));
    }

    static double chance(ServerLevel level, Stability stability, BlockPos ceiling) {
        AeolianConfig.Preset preset = AeolianConfig.preset();
        int reach = preset.supportReach.get();
        int beyond = stability.span(ceiling, reach + WIDEST) - reach;
        int depth = Math.max(0, level.getHeight(Heightmap.Types.MOTION_BLOCKING, ceiling.getX(), ceiling.getZ()) - ceiling.getY());
        return Math.clamp(preset.collapseChance.get() + beyond * preset.collapsePerSpan.get() + depth * preset.collapsePerDepth.get(), 0, 1);
    }

    /** All that lost its support comes down, and if that is only a little, some of the loose ceiling around it too. */
    private static List<BlockPos> spread(ServerLevel level, Stability stability, List<BlockPos> lost) {
        AeolianConfig.Preset preset = AeolianConfig.preset();
        List<BlockPos> ceiling = new ArrayList<>(lost.subList(0, Math.min(lost.size(), preset.collapseLargest.get())));
        Set<BlockPos> seen = new LinkedHashSet<>(lost);
        int enough = Math.min(preset.collapseLocal.get(), preset.collapseLargest.get());
        for (int i = 0; i < ceiling.size() && ceiling.size() < enough; i++) {
            for (BlockPos next : BlockPos.betweenClosed(ceiling.get(i).offset(-1, -1, -1), ceiling.get(i).offset(1, 1, 1))) {
                if (ceiling.size() >= enough || !stability.isCeiling(next) || !seen.add(next.immutable())) continue;
                if (!stability.holds(next) && !PlacedBlocks.isBuilt(level, next)) ceiling.add(next.immutable());
            }
        }
        return ceiling;
    }

    /** Dust and pebbles below the ceiling. */
    private static void shake(ServerLevel level, List<BlockPos> ceiling, boolean falls) {
        for (BlockPos pos : ceiling) {
            BlockState rock = level.getBlockState(pos);
            if (rock.isAir()) continue;
            level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, rock), pos.getX() + 0.5, pos.getY() - 0.1, pos.getZ() + 0.5, falls ? 3 : 1, 0.4, 0, 0.4, 0);
            if (falls) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, rock), pos.getX() + 0.5, pos.getY() - 0.2, pos.getZ() + 0.5, 3, 0.4, 0, 0.4, 0);
        }
        level.playSound(null, ceiling.getFirst(), SoundEvents.DRIPSTONE_BLOCK_BREAK, SoundSource.BLOCKS, falls ? 2 : 0.6F, falls ? 0.5F : 0.8F);
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        CRACKING.removeIf(cracking -> {
            long left = cracking.due - cracking.level.getGameTime();
            if (left > 0) {
                if (left % DUST_TICKS == 0) shake(cracking.level, cracking.ceiling, true);
                return false;
            }
            AeolianServer.scheduler().submitUrgent(cracking, new Fall(cracking.level, cracking.ceiling)::step);
            return true;
        });
    }

    @SubscribeEvent
    static void onStopped(ServerStoppedEvent event) {
        CRACKING.clear();
        BROKEN.clear();
    }

    /** Lets the ceiling come down piece by piece, unless somebody put up a support in the meantime. */
    private static final class Fall {
        private final ServerLevel level;
        private final List<BlockPos> ceiling;
        private int next;

        private Fall(ServerLevel level, List<BlockPos> cracked) {
            this.level = level;
            Stability now = new Stability(level, BoundingBox.encapsulatingPositions(cracked).orElseThrow());
            ceiling = cracked.stream().filter(pos -> now.isCeiling(pos) && !now.holds(pos) && !PlacedBlocks.isBuilt(level, pos)).toList();
            if (!ceiling.isEmpty()) level.playSound(null, ceiling.getFirst(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.5F, 0.5F);
        }

        private boolean step() {
            AeolianConfig.Preset preset = AeolianConfig.preset();
            int until = Math.min(ceiling.size(), next + FALLS_PER_STEP);
            AeolianServer.scheduler().countChanges(until - next);
            for (; next < until; next++) {
                BlockPos pos = ceiling.get(next);
                BlockState rock = level.getBlockState(pos);
                if (!rock.is(Caves.CAVES_IN)) continue;
                FallingBlockEntity falling = FallingBlockEntity.fall(level, pos, rubble(rock));
                falling.setHurtsEntities(preset.collapseDamage.get().floatValue(), preset.collapseMostDamage.get());
                // A whole block of ore or stone would be more than anybody gets out of the wall.
                falling.dropItem = false;
            }
            return next == ceiling.size();
        }
    }

    /** Broken rock looks broken, so everybody sees where the roof came down. */
    private static BlockState rubble(BlockState rock) {
        return rock.is(Blocks.STONE) ? Blocks.COBBLESTONE.defaultBlockState() : rock.is(Blocks.DEEPSLATE) ? Blocks.COBBLED_DEEPSLATE.defaultBlockState() : rock;
    }
}
