package dev.aeolian.misery;

import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.water.Rain;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Torches that somebody puts up burn down, and rain puts them out. The chunk remembers until when each one lasts. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class Torches {
    private static final int TICKS_PER_MINUTE = 1200;
    /** How often each torch looks after itself. */
    private static final int CHECK = 100;

    private static final TagKey<Block> BURNS_DOWN = Misery.blockTag("burns_down");

    private Torches() {}

    static boolean isRainedOn(ServerLevel level, BlockPos pos) {
        return level.isRaining() && Rain.fallsThrough(level, pos);
    }

    @SubscribeEvent
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof Player && AeolianConfig.enabled(Part.DARKNESS)) light(level, event.getPos(), event.getPlacedBlock());
    }

    static void light(ServerLevel level, BlockPos pos, BlockState torch) {
        if (!torch.is(BURNS_DOWN)) return;
        LevelChunk chunk = level.getChunkAt(pos);
        chunk.getData(Misery.TORCHES).put(pos.asLong(), level.getGameTime() + (long) (Misery.numbers().torchMinutes.get() * TICKS_PER_MINUTE));
        chunk.markUnsaved();
        level.scheduleTick(pos, torch.getBlock(), CHECK);
    }

    /** Called by the torch itself, see BaseTorchBlockMixin. */
    public static void tick(BlockState torch, ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkAt(pos);
        Map<Long, Long> torches = chunk.getExistingDataOrNull(Misery.TORCHES);
        Long until = torches == null ? null : torches.get(pos.asLong());
        if (until == null || !AeolianConfig.enabled(Part.DARKNESS)) return;
        long left = until - level.getGameTime();
        if (left > 0 && !isRainedOn(level, pos)) {
            level.scheduleTick(pos, torch.getBlock(), CHECK);
            if (left > Misery.numbers().torchFlickerMinutes.get() * TICKS_PER_MINUTE) return;
            level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 3, 0.05, 0.1, 0.05, 0.005);
            level.playSound(null, pos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.7F, 1.4F);
            return;
        }
        torches.remove(pos.asLong());
        chunk.markUnsaved();
        level.setBlockAndUpdate(pos, torch.hasProperty(WallTorchBlock.FACING)
                ? Misery.BURNT_WALL_TORCH.get().defaultBlockState().setValue(WallTorchBlock.FACING, torch.getValue(WallTorchBlock.FACING)) : Misery.BURNT_TORCH.get().defaultBlockState());
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 6, 0.05, 0.1, 0.05, 0.01);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4F, 1.4F);
    }

    /** Nobody gets a new torch by taking down an old one. */
    @SubscribeEvent
    static void onDrops(BlockDropsEvent event) {
        if (!event.getState().is(BURNS_DOWN)) return;
        Map<Long, Long> torches = event.getLevel().getChunkAt(event.getPos()).getExistingDataOrNull(Misery.TORCHES);
        Long until = torches == null ? null : torches.remove(event.getPos().asLong());
        if (until == null || !AeolianConfig.enabled(Part.DARKNESS)) return;
        double left = (until - event.getLevel().getGameTime()) / (Misery.numbers().torchMinutes.get() * TICKS_PER_MINUTE);
        if (left < 1 - Misery.numbers().torchStub.get()) event.getDrops().forEach(drop -> drop.setItem(new ItemStack(Items.STICK, drop.getItem().getCount())));
    }
}
