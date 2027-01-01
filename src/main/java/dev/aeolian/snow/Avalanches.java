package dev.aeolian.snow;

import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.core.AeolianServer;
import dev.aeolian.core.PlacedBlocks;
import dev.aeolian.drift.Avalanche;
import dev.aeolian.drift.DriftField;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/** Deep snow on steep slopes comes loose when someone runs on it, throws a snowball at it or blows something up. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
final class Avalanches {
    private static final int WAVE_TICKS = 2;
    private static final int COLUMNS_PER_STEP = 8;
    private static final int CLOUDS_PER_WAVE = 24;
    /** The powder that can be seen from afar: one puff for this many moving columns, up to a limit for the sake of the frame rate. */
    private static final int COLUMNS_PER_PUFF = 15;
    private static final int MOST_PUFFS = 130;
    /** Blocks between two avalanches at the same time. */
    private static final int APART = 64;
    private static final int EXPLOSION_REACH = 5;
    /** Who is this many blocks above the snow is not in it. When it slides away below someone, they are up to this high for a moment. */
    private static final double ABOVE = 2;
    /** Who is farther below the ground than this is in a cave. */
    private static final double BELOW = 0.5;
    /** As fast as the snow itself, in blocks per tick. */
    private static final double PUSH = 1.0 / WAVE_TICKS;

    /** A restart forgets them. The snow then stays where it is, because it never leaves the world. */
    private static final List<Running> RUNNING = new ArrayList<>();

    private Avalanches() {}

    private static final class Running {
        private final ServerLevel level;
        private final BlockPos start;
        private final Avalanche avalanche;
        private long due;
        private boolean queued;
        private boolean newWave = true;
        private final Map<Long, Sweep> sweeping = new HashMap<>();
        private @Nullable AABB box;

        private Running(ServerLevel level, BlockPos start, Avalanche avalanche, long due) {
            this.level = level;
            this.start = start;
            this.avalanche = avalanche;
            this.due = due;
        }

        private boolean step() {
            SnowField field = new SnowField(level, true);
            if (newWave) {
                newWave = false;
                look(field);
            }
            if (!avalanche.step(field, COLUMNS_PER_STEP)) return false;
            newWave = true;
            queued = false;
            // A wave of a large one takes longer to work out than that, and should not wait on top.
            due = Math.max(level.getGameTime(), due + WAVE_TICKS);
            return true;
        }

        /** Notes where snow is moving, and shows it. */
        private void look(SnowField field) {
            sweeping.clear();
            box = null;
            List<Avalanche.Moving> moving = avalanche.moving().stream().filter(snow -> snow.run() > 0).toList();
            if (moving.isEmpty()) return;
            // Where it is now, and where it just came from: whoever stood there goes along.
            for (int back = 0; back < 2; back++) for (Avalanche.Moving snow : moving) {
                int x = snow.x() - back * (int) Math.round(snow.dx());
                int z = snow.z() - back * (int) Math.round(snow.dz());
                double top = field.surface(x, z) / (double) SnowField.FULL;
                sweeping.putIfAbsent(ChunkPos.pack(x, z), new Sweep(field.column(x, z).y, top, PUSH * snow.dx(), PUSH * snow.dz()));
                AABB column = new AABB(x, top - SnowField.DEEPEST / SnowField.FULL, z, x + 1, top + ABOVE, z + 1);
                box = box == null ? column : box.minmax(column);
            }
            for (int i = 0; i < Math.min(CLOUDS_PER_WAVE, moving.size()); i++) cloud(level, field, moving.get(level.getRandom().nextInt(moving.size())), 6);
            for (int i = 0; i < Math.clamp(moving.size() / COLUMNS_PER_PUFF, 1, MOST_PUFFS); i++) {
                Avalanche.Moving snow = moving.get(level.getRandom().nextInt(moving.size()));
                level.sendParticles(ParticleTypes.CLOUD, true, false, snow.x() + 0.5, field.surface(snow.x(), snow.z()) / (double) SnowField.FULL + 1.6, snow.z() + 0.5, 10, 1.3, 1.1, 1.3, 0.06);
            }
            Avalanche.Moving middle = moving.get(moving.size() / 2);
            level.playSound(null, middle.x(), field.surface(middle.x(), middle.z()) / SnowField.FULL, middle.z(), SoundEvents.POWDER_SNOW_BREAK, SoundSource.BLOCKS, 4, 0.5F);
        }

        /** Takes along whoever stands in the moving snow. */
        private void sweepAway() {
            if (box == null) return;
            for (Entity entity : level.getEntities((Entity) null, box, entity -> !entity.isSpectator() && !(entity instanceof Player player && player.getAbilities().flying))) {
                Sweep snow = sweeping.get(ChunkPos.pack(entity.getBlockX(), entity.getBlockZ()));
                if (snow == null || entity.getY() > snow.top + ABOVE || entity.getY() < snow.ground - BELOW) continue;
                entity.setDeltaMovement(new Vec3(snow.x, Math.min(0, entity.getDeltaMovement().y), snow.z));
                entity.hurtMarked = true;
            }
        }
    }

    /** @param x and z are how far it takes others along per tick */
    private record Sweep(double ground, double top, double x, double z) {}

    private static void cloud(ServerLevel level, SnowField field, Avalanche.Moving snow, int count) {
        double y = field.surface(snow.x(), snow.z()) / (double) SnowField.FULL;
        level.sendParticles(ParticleTypes.CLOUD, snow.x() + 0.5, y + 0.7, snow.z() + 0.5, count, 0.8, 0.8, 0.8, 0.04);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()), snow.x() + 0.5, y + 0.3, snow.z() + 0.5, count, 0.5, 0.3, 0.5, 0.1);
    }

    /** Snow comes loose here if it is deep and steep enough. It cracks, and runs a moment later. */
    static boolean release(ServerLevel level, int x, int z) {
        AeolianConfig.Preset preset = AeolianConfig.preset();
        SnowField field = new SnowField(level, true);
        int start = preset.avalancheLayers.get();
        if (!Avalanche.canStart(field, x, z, start) || PlacedBlocks.isBuilt(level, field.column(x, z).groundPos())) return false;
        BlockPos at = new BlockPos(x, field.surface(x, z) / SnowField.FULL, z);
        if (isNear(level, at)) return false;
        Avalanche avalanche = Avalanche.start(field, x, z, new Avalanche.Limits(start, preset.packedLayers.get(), preset.avalancheRunOut.get(), preset.avalancheSlab.get(), preset.avalancheLargest.get()));
        RUNNING.add(new Running(level, at, avalanche, level.getGameTime() + (long) (preset.avalancheSeconds.get() * 20)));
        level.playSound(null, at, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 4, 0.5F);
        level.playSound(null, at, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 3, 0.5F);
        for (Avalanche.Moving snow : avalanche.moving()) cloud(level, field, snow, 3);
        return true;
    }

    /** Whether snow is moving around here or about to. */
    static boolean isNear(ServerLevel level, BlockPos pos) {
        return RUNNING.stream().anyMatch(running -> running.level == level && running.start.closerThan(pos, APART));
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        RUNNING.removeIf(running -> !running.queued && running.avalanche.isOver());
        for (Running running : RUNNING) {
            running.sweepAway();
            if (running.queued || running.level.getGameTime() < running.due) continue;
            running.queued = true;
            AeolianServer.scheduler().submitUrgent(running, running::step);
        }
    }

    @SubscribeEvent
    static void onStopped(ServerStoppedEvent event) {
        RUNNING.clear();
    }

    private static boolean isOn(Level level) {
        return !level.isClientSide() && AeolianConfig.enabled(Part.SNOW) && AeolianConfig.simulates(level);
    }

    private static void later(ServerLevel level, Runnable job) {
        AeolianServer.scheduler().submitUrgent(new Object(), () -> {
            job.run();
            return true;
        });
    }

    /** Whether this is on the snow or at most this many blocks above or below it, and not in a cave or on a bridge. */
    private static boolean isAtSurface(ServerLevel level, BlockPos pos, int reach) {
        return Math.abs(pos.getY() - new SnowField(level).surface(pos.getX(), pos.getZ()) / SnowField.FULL) <= reach;
    }

    @SubscribeEvent
    static void onRun(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0 || !player.isSprinting() || !player.onGround() || !isOn(player.level())) return;
        if (player.getRandom().nextDouble() >= AeolianConfig.preset().sprintRelease.get()) return;
        later(player.level(), () -> {
            if (isAtSurface(player.level(), player.blockPosition(), 1)) release(player.level(), player.getBlockX(), player.getBlockZ());
        });
    }

    /** A snowball that hits the ground or the snow on it leaves a layer there. */
    @SubscribeEvent
    static void onSnowball(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof Snowball) || !(event.getRayTraceResult() instanceof BlockHitResult hit) || hit.getType() == HitResult.Type.MISS) return;
        if (event.getProjectile().level() instanceof ServerLevel level && isOn(level)) later(level, () -> land(level, hit.getBlockPos()));
    }

    static void land(ServerLevel level, BlockPos hit) {
        SnowField field = new SnowField(level);
        if (field.ground(hit.getX(), hit.getZ()) != DriftField.Ground.OPEN) return;
        SnowField.Column column = field.column(hit.getX(), hit.getZ());
        // Not on the roof of a wall that was hit far below.
        if (Math.abs(hit.getY() - (column.y - 1 + column.layers / SnowField.FULL)) > 1) return;
        field.set(column, column.layers + 1);
        if (level.getRandom().nextDouble() < AeolianConfig.preset().snowballRelease.get()) release(level, hit.getX(), hit.getZ());
    }

    @SubscribeEvent
    static void onExplosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !isOn(level)) return;
        BlockPos middle = BlockPos.containing(event.getExplosion().center());
        later(level, () -> {
            for (BlockPos pos : BlockPos.withinManhattan(middle, EXPLOSION_REACH, 0, EXPLOSION_REACH)) if (isAtSurface(level, pos, EXPLOSION_REACH) && release(level, pos.getX(), pos.getZ())) return;
        });
    }
}
