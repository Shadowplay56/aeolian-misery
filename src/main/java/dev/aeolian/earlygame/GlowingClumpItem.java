package dev.aeolian.earlygame;

import dev.aeolian.steel.Steel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Soft metal fresh from the primitive furnace. Put iron on rock and steel on an anvil, and hammer it before it is cold and has to be heated again. */
public final class GlowingClumpItem extends Item {
    private final HotMetal metal;

    GlowingClumpItem(Properties properties, HotMetal metal) {
        super(properties);
        this.metal = metal;
    }

    static ItemStack fresh(Level level) {
        return fresh(level, HotMetal.IRON);
    }

    static ItemStack fresh(Level level, HotMetal metal) {
        return until(level.getGameTime() + metal.glowSeconds() * 20L, metal);
    }

    static ItemStack until(long coolsAt) {
        return until(coolsAt, HotMetal.IRON);
    }

    static ItemStack until(long coolsAt, HotMetal metal) {
        ItemStack stack = new ItemStack(metal.glowing());
        stack.set(Iron.COOLS_AT.get(), coolsAt);
        return stack;
    }

    private static boolean isCold(ItemStack stack, Level level) {
        return level.getGameTime() >= stack.getOrDefault(Iron.COOLS_AT.get(), Long.MAX_VALUE);
    }

    static void hiss(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.4F, 1.4F);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (!(owner instanceof Player player)) return;
        // One from the creative inventory has no time yet.
        if (!stack.has(Iron.COOLS_AT.get())) stack.set(Iron.COOLS_AT.get(), level.getGameTime() + metal.glowSeconds() * 20L);
        if (!isCold(stack, level)) return;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) if (inventory.getItem(i) == stack) inventory.setItem(i, metal.remains());
        hiss(level, player.blockPosition());
        player.sendOverlayMessage(metal.goneCold());
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (entity.level() instanceof ServerLevel level && isCold(stack, level)) {
            entity.setItem(metal.remains());
            hiss(level, entity.blockPosition());
            if (metal == HotMetal.STEEL) Steel.showLoss(level, entity.blockPosition());
        }
        return false;
    }

    /** An anvil opens its screen before an item is asked, so steel has to come first. Any side of the anvil will do. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return metal == HotMetal.STEEL && context.getLevel().getBlockState(context.getClickedPos()).is(metal.rests()) ? put(context) : InteractionResult.PASS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return put(context);
    }

    private InteractionResult put(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos().above();
        Player player = context.getPlayer();
        BlockState clumpState = metal.clump().defaultBlockState();
        if (metal == HotMetal.IRON && context.getClickedFace() != Direction.UP || !level.getBlockState(context.getClickedPos()).is(metal.rests()) || !clumpState.canSurvive(level, pos)) {
            if (player != null && !level.isClientSide()) player.sendOverlayMessage(Component.translatable(metal.wrongPlace()));
            return InteractionResult.FAIL;
        }
        if (!level.getBlockState(pos).canBeReplaced()) {
            if (player != null && !level.isClientSide()) player.sendOverlayMessage(Component.translatable("aeolian.steel.no_room"));
            return InteractionResult.FAIL;
        }
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        level.setBlock(pos, clumpState, Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof IronClumpBlockEntity clump) {
            clump.coolsAt = context.getItemInHand().getOrDefault(Iron.COOLS_AT.get(), level.getGameTime());
            clump.setChanged();
        }
        level.playSound(null, pos, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 1, 1.2F);
        context.getItemInHand().consume(1, player);
        return InteractionResult.SUCCESS_SERVER;
    }
}
