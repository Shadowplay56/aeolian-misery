package dev.aeolian.earlygame;

import dev.aeolian.body.Thirst;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** A clay bucket full of water. Pours like an iron one. Look into the air to drink from it. */
public final class ClayBucketItem extends BucketItem {
    private final boolean clean;

    ClayBucketItem(Properties properties, boolean clean) {
        super(Fluids.WATER, properties);
        this.clean = clean;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE).getType() == HitResult.Type.MISS) {
            return Thirst.isThirsty(player) ? ItemUtils.startUsingInstantly(level, player, hand) : InteractionResult.PASS;
        }
        InteractionResult result = super.use(level, player, hand);
        // Vanilla hands back an iron bucket.
        return result instanceof InteractionResult.Success success && success.heldItemTransformedTo() != null && success.heldItemTransformedTo().is(Items.BUCKET)
                ? InteractionResult.SUCCESS.heldItemTransformedTo(EarlyGame.CLAY_BUCKET.toStack()) : result;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 32;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.DRINK;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int ticksRemaining) {
        Thirst.gulp(user, stack, ticksRemaining);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (!(user instanceof ServerPlayer player) || !Thirst.drink(player, ClayPotBlock.FULL, clean)) return stack;
        return ItemUtils.createFilledResult(stack, player, EarlyGame.CLAY_BUCKET.toStack());
    }

    /** Only takes water. Lava would be too hot for it. */
    static final class Empty extends Item {
        Empty(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
            ItemStack stack = player.getItemInHand(hand);
            if (hit.getType() != HitResult.Type.BLOCK || !level.mayInteract(player, hit.getBlockPos()) || !player.mayUseItemAt(hit.getBlockPos(), hit.getDirection(), stack)) return InteractionResult.PASS;
            BlockState state = level.getBlockState(hit.getBlockPos());
            if (!state.getFluidState().is(FluidTags.WATER) || !(state.getBlock() instanceof BucketPickup water) || water.pickupBlock(player, level, hit.getBlockPos(), state).isEmpty()) return InteractionResult.PASS;
            level.playSound(player, hit.getBlockPos(), SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1, 1);
            return InteractionResult.SUCCESS.heldItemTransformedTo(ItemUtils.createFilledResult(stack, player, EarlyGame.CLAY_WATER_BUCKET.toStack()));
        }
    }
}
