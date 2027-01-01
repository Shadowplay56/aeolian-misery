package dev.aeolian.steel;

import dev.aeolian.core.AeolianConfig;
import dev.aeolian.earlygame.ClayPotBlock;
import dev.aeolian.earlygame.EarlyGame;
import dev.aeolian.earlygame.Iron;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * A piece fresh from the anvil. Its colour says when to put it into water: too early and it cracks, too late and it stays soft.
 * Only the time counts. The colour follows it wherever the item ticks, so in a chest it stands still.
 */
public final class HotSteelItem extends Item {
    HotSteelItem(Properties properties) {
        super(properties);
    }

    public static ItemStack fresh(Level level) {
        ItemStack stack = Steel.HOT_STEEL.toStack();
        stack.set(Iron.COOLS_AT.get(), level.getGameTime() + AeolianConfig.preset().steelGlowSeconds.get() * 20L);
        stack.set(Steel.HEAT.get(), Heat.YELLOW.ordinal());
        return stack;
    }

    private static Heat heat(ItemStack stack, Level level) {
        AeolianConfig.Preset preset = AeolianConfig.preset();
        int whole = preset.steelGlowSeconds.get();
        double left = (stack.getOrDefault(Iron.COOLS_AT.get(), Long.MAX_VALUE / 2) - level.getGameTime()) / 20.0;
        return Heat.after(whole - left, preset.quenchFrom.get(), preset.quenchTo.get(), whole);
    }

    /** What a piece this hot becomes in water. */
    static ItemStack quenched(Heat heat) {
        return switch (heat) {
            case YELLOW -> new ItemStack(Items.IRON_NUGGET, AeolianConfig.preset().crackNuggets.get());
            case CHERRY -> Steel.STEEL_INGOT.toStack();
            case DULL, COLD -> Steel.remains();
        };
    }

    private static ItemStack quench(ServerLevel level, BlockPos pos, ItemStack stack, @Nullable ServerPlayer player) {
        Heat heat = heat(stack, level);
        level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 1.2F);
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 12, 0.2, 0.1, 0.2, 0.03);
        if (heat == Heat.YELLOW) level.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.8F, 0.7F);
        if (player != null) {
            player.sendOverlayMessage(heat == Heat.YELLOW ? Component.translatable("aeolian.steel.cracked") : heat == Heat.CHERRY ? Component.translatable("aeolian.steel.hard") : Steel.ruined("soft"));
            if (heat == Heat.YELLOW) EarlyGame.award(player, "cracked");
        }
        return quenched(heat);
    }

    private static void quenchInHand(ServerLevel level, BlockPos pos, ItemStack stack, ServerPlayer player, InteractionHand hand) {
        ItemStack result = quench(level, pos, stack, player);
        stack.consume(1, player);
        if (player.getItemInHand(hand).isEmpty()) player.setItemInHand(hand, result);
        else player.getInventory().placeItemBackInInventory(result);
    }

    private static boolean holdsWater(BlockState state) {
        return state.is(Blocks.WATER_CAULDRON) || ClayPotBlock.isFull(state);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockState state = context.getLevel().getBlockState(context.getClickedPos());
        if (!holdsWater(state)) {
            if ((state.is(Blocks.CAULDRON) || state.is(EarlyGame.CLAY_POT)) && context.getPlayer() instanceof ServerPlayer player) player.sendOverlayMessage(Component.translatable("aeolian.steel.too_little_water"));
            return InteractionResult.PASS;
        }
        if (context.getPlayer() instanceof ServerPlayer player) quenchInHand(player.level(), context.getClickedPos(), context.getItemInHand(), player, context.getHand());
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
        if (!level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) quenchInHand(server.level(), hit.getBlockPos(), player.getItemInHand(hand), server, hand);
        // Otherwise the game puts the used up stack back into the hand, over the result.
        return InteractionResult.SUCCESS.heldItemTransformedTo(player.getItemInHand(hand));
    }

    private static void show(ItemStack stack, Heat heat) {
        if (stack.getOrDefault(Steel.HEAT.get(), -1) != heat.ordinal()) stack.set(Steel.HEAT.get(), heat.ordinal());
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (!(owner instanceof Player player)) return;
        // One from the creative inventory has no time yet.
        if (!stack.has(Iron.COOLS_AT.get())) stack.set(Iron.COOLS_AT.get(), level.getGameTime() + AeolianConfig.preset().steelGlowSeconds.get() * 20L);
        Heat heat = heat(stack, level);
        show(stack, heat);
        if (heat != Heat.COLD) return;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) if (inventory.getItem(i) == stack) inventory.setItem(i, Steel.remains());
        player.sendOverlayMessage(Steel.ruined("cold"));
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) return false;
        Heat heat = heat(stack, level);
        if (entity.isInWater() || holdsWater(level.getBlockState(entity.blockPosition()))) {
            entity.setItem(quench(level, entity.blockPosition(), stack, entity.getOwner() instanceof ServerPlayer player ? player : null));
        } else if (heat == Heat.COLD) {
            entity.setItem(Steel.remains());
            Steel.showLoss(level, entity.blockPosition());
        } else if (stack.getOrDefault(Steel.HEAT.get(), -1) != heat.ordinal()) {
            // A new stack, because the game only sends the item of an entity when it is another one.
            ItemStack now = stack.copy();
            show(now, heat);
            entity.setItem(now);
        }
        return false;
    }

    @Override
    public Component getName(ItemStack stack) {
        int heat = stack.getOrDefault(Steel.HEAT.get(), Heat.YELLOW.ordinal());
        return Component.translatable(getDescriptionId() + "." + Heat.values()[heat].name().toLowerCase(Locale.ROOT));
    }
}
