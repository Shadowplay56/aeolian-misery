package dev.aeolian.earlygame;

import dev.aeolian.core.AeolianConfig;
import dev.aeolian.steel.Steel;
import dev.aeolian.steel.WindFurnaceBlock;
import dev.aeolian.water.Rain;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Step 5: hold it on a campfire, a candle, a primitive furnace or a stack of logs for a few seconds. Needs dry tinder and dry weather. */
public final class FireDrillItem extends Item {
    FireDrillItem(Properties properties) {
        super(properties);
    }

    private static boolean canLight(BlockState state) {
        return CampfireBlock.canLight(state) || CandleBlock.canLight(state) || (state.getBlock() instanceof PrimitiveFurnaceBlock || state.is(Steel.WIND_FURNACE)) && !state.getValue(BlockStateProperties.LIT) || state.is(BlockTags.LOGS_THAT_BURN);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !canLight(context.getLevel().getBlockState(context.getClickedPos()))) return InteractionResult.PASS;
        player.startUsingItem(context.getHand());
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return AeolianConfig.preset().drillSeconds.get() * 20;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BRUSH;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int ticksLeft) {
        if (!(user instanceof Player player) || !(level instanceof ServerLevel server)) return;
        BlockHitResult hit = target(player);
        if (!canLight(level.getBlockState(hit.getBlockPos()))) {
            player.stopUsingItem();
        } else if (ticksLeft % 5 == 0) {
            Vec3 at = hit.getLocation();
            server.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 2, 0.05, 0.05, 0.05, 0.01);
            level.playSound(null, hit.getBlockPos(), SoundEvents.WOOD_HIT, SoundSource.PLAYERS, 0.5F, 1.5F);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (level instanceof ServerLevel server && user instanceof ServerPlayer player) {
            BlockPos pos = target(player).getBlockPos();
            if (canLight(level.getBlockState(pos)) && light(server, pos, player)) stack.hurtAndBreak(1, player, player.getUsedItemHand());
        }
        return stack;
    }

    private static BlockHitResult target(Player player) {
        return (BlockHitResult) player.pick(player.blockInteractionRange(), 1, false);
    }

    /** Returns false, and says why, if it doesn't catch fire. */
    public static boolean light(ServerLevel level, BlockPos pos, ServerPlayer player) {
        if (level.isRainingAt(pos.above())) return fail(player, "aeolian.fire.too_wet");
        BlockState state = level.getBlockState(pos);
        if (state.is(BlockTags.LOGS_THAT_BURN) && Rain.isWet(level, pos)) return fail(player, "aeolian.fire.wet_logs");
        Hearth hearth = Hearth.of(level, pos);
        if (hearth != null && hearth.fuel <= 0) return fail(player, "aeolian.fire.no_fuel");
        String problem = WindFurnaceBlock.whyNotLit(level, pos);
        if (problem != null) return fail(player, problem);
        ItemStack tinder = findTinder(player);
        if (tinder.isEmpty() && !player.hasInfiniteMaterials()) return fail(player, "aeolian.fire.no_tinder");
        if (state.is(BlockTags.LOGS_THAT_BURN)) {
            problem = SmoulderingLogBlock.light(level, pos);
            if (problem != null) return fail(player, problem);
            // To light a log you must reach it, so there is always a gap to close.
            player.sendSystemMessage(Component.translatable("aeolian.fire.cover_logs"));
        } else {
            level.setBlock(pos, state.setValue(BlockStateProperties.LIT, true), Block.UPDATE_ALL_IMMEDIATE);
        }
        tinder.consume(1, player);
        level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.4F, 1.4F);
        EarlyGame.award(player, "fire");
        return true;
    }

    private static boolean fail(ServerPlayer player, String message) {
        player.sendOverlayMessage(Component.translatable(message));
        return false;
    }

    private static ItemStack findTinder(Player player) {
        for (ItemStack stack : player.getInventory()) if (stack.is(EarlyGame.TINDER)) return stack;
        return ItemStack.EMPTY;
    }
}
