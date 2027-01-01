package dev.aeolian.steel;

import dev.aeolian.Aeolian;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/** Diamond ore takes a steel pickaxe. With anything softer it stays whole, so no diamond is ever lost. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
final class DiamondOre {
    private static final TagKey<Block> NEEDS_STEEL = TagKey.create(Registries.BLOCK, Aeolian.id("needs_steel_tool"));

    private DiamondOre() {}

    /** Steel, or any pickaxe that could mine obsidian, which covers diamond and those of other mods. */
    static boolean canBreak(ItemStack tool) {
        return tool.is(Steel.PICKAXE) || tool.is(ItemTags.PICKAXES) && tool.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState());
    }

    private static boolean resists(Player player, BlockState state) {
        return Steel.enabled() && state.is(NEEDS_STEEL) && !player.hasInfiniteMaterials() && !canBreak(player.getMainHandItem());
    }

    @SubscribeEvent
    static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (resists(event.getEntity(), event.getState())) event.setNewSpeed(0);
    }

    @SubscribeEvent
    static void onHit(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        if (event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START && event.getLevel() instanceof ServerLevel level && resists(player, level.getBlockState(event.getPos()))) {
            player.sendOverlayMessage(Component.translatable("aeolian.steel.needs_steel"));
        }
    }

    @SubscribeEvent
    static void onBreak(BreakBlockEvent event) {
        if (resists(event.getPlayer(), event.getState())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onExplosion(ExplosionEvent.Detonate event) {
        if (Steel.enabled()) event.getAffectedBlocks().removeIf(pos -> event.getLevel().getBlockState(pos).is(NEEDS_STEEL));
    }
}
