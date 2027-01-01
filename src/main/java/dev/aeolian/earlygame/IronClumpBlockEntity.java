package dev.aeolian.earlygame;

import dev.aeolian.steel.HotSteelItem;
import dev.aeolian.steel.Steel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Counts the hits, and the time until the clump is cold. */
final class IronClumpBlockEntity extends BlockEntity {
    private static final int SWING_TICKS = 10;
    /** Time to let go of the button after the last hit on an anvil. */
    private static final int LET_GO_TICKS = 30;

    long coolsAt;
    private int hits;
    /** Somebody has it, so breaking the block gives nothing. */
    private boolean gone;

    private HotMetal metal() {
        return ((IronClumpBlock) getBlockState().getBlock()).metal;
    }

    IronClumpBlockEntity(BlockPos pos, BlockState state) {
        super(Iron.CLUMP_ENTITY.get(), pos, state);
    }

    static void cool(Level level, BlockPos pos, BlockState state, IronClumpBlockEntity clump) {
        if (!(level instanceof ServerLevel server) || level.getGameTime() < clump.coolsAt) return;
        GlowingClumpItem.hiss(server, pos);
        if (clump.metal() == HotMetal.STEEL) Steel.showLoss(server, pos);
        level.removeBlock(pos, false);
    }

    void hit(ServerPlayer player, ItemStack hammer, InteractionHand hand) {
        if (player.getCooldowns().isOnCooldown(hammer)) return;
        ServerLevel level = player.level();
        player.getCooldowns().addCooldown(hammer, SWING_TICKS);
        hammer.hurtAndBreak(1, player, hand);
        hits++;
        setChanged();
        int needed = metal().hits();
        level.playSound(null, worldPosition, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.35F, 1.5F + 0.4F * hits / needed);
        level.sendParticles(ParticleTypes.LAVA, worldPosition.getX() + 0.5, worldPosition.getY() + 0.3, worldPosition.getZ() + 0.5, 3, 0.1, 0.05, 0.1, 0);
        if (hits < needed) {
            level.setBlock(worldPosition, getBlockState().setValue(IronClumpBlock.STAGE, hits * IronClumpBlock.STAGES / needed), Block.UPDATE_CLIENTS);
            return;
        }
        takeAway();
        if (metal() == HotMetal.STEEL) {
            player.getCooldowns().addCooldown(hammer, LET_GO_TICKS);
            // Straight into the hands, because the time until it has to be in water is short.
            player.getInventory().placeItemBackInInventory(HotSteelItem.fresh(level));
            player.sendOverlayMessage(Component.translatable("aeolian.steel.forged"));
            return;
        }
        Block.popResource(level, worldPosition, Iron.WROUGHT_INGOT.toStack());
        player.sendOverlayMessage(Component.translatable("aeolian.iron.done"));
    }

    /** The clump as an item, as hot as it still is. The hits so far are lost. */
    ItemStack takeAway() {
        gone = true;
        level.removeBlock(worldPosition, false);
        return GlowingClumpItem.until(coolsAt, metal());
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level == null || gone) return;
        gone = true;
        Block.popResource(level, pos, level.getGameTime() < coolsAt ? GlowingClumpItem.until(coolsAt, metal()) : metal().remains());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        coolsAt = input.getLongOr("CoolsAt", 0);
        hits = input.getIntOr("Hits", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("CoolsAt", coolsAt);
        output.putInt("Hits", hits);
    }
}
