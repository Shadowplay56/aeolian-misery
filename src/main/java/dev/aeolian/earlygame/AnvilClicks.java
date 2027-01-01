package dev.aeolian.earlygame;

import dev.aeolian.Aeolian;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Keeps the screen of an anvil closed while somebody forges on it. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
final class AnvilClicks {
    private AnvilClicks() {}

    @SubscribeEvent
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getLevel().getBlockState(event.getPos()).is(BlockTags.ANVIL)) return;
        if (player.getOffhandItem().is(Iron.GLOWING_STEEL)) {
            // The main hand does nothing, so that the off hand has its turn.
            event.setCancellationResult(InteractionResult.PASS);
            event.setCanceled(true);
        } else if (event.getItemStack().is(Iron.HAMMER) && player.getCooldowns().isOnCooldown(event.getItemStack())) {
            // The button is still held after the last hit.
            event.setCancellationResult(InteractionResult.CONSUME);
            event.setCanceled(true);
        }
    }
}
