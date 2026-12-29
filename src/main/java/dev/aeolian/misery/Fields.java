package dev.aeolian.misery;

import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.BonemealEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockGrowFeatureEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;

/** Fields take their time, and every harvest takes something out of the soil. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
final class Fields {
    static final TagKey<Item> MANURE = Misery.itemTag("manure");

    private Fields() {}

    static boolean enabled() {
        return AeolianConfig.enabled(Part.FARMING);
    }

    private static boolean waits(ServerLevel level) {
        return enabled() && level.getRandom().nextDouble() >= Misery.numbers().growth.get();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onGrow(CropGrowEvent.Pre event) {
        if (event.getLevel() instanceof ServerLevel level && event.getResult() == CropGrowEvent.Pre.Result.DEFAULT && waits(level)) event.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
    }

    @SubscribeEvent
    static void onTree(BlockGrowFeatureEvent event) {
        if (event.getLevel() instanceof ServerLevel level && waits(level)) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onBonemeal(BonemealEvent event) {
        BlockState state = event.getState();
        if (!enabled() || !event.isValidBonemealTarget() || !state.is(BlockTags.CROPS) && !state.is(BlockTags.SAPLINGS)) return;
        event.setCanceled(true);
        if (event.getPlayer() instanceof ServerPlayer player) Misery.say(player, "aeolian.farming.bone_meal");
    }

    @SubscribeEvent
    static void onDrops(BlockDropsEvent event) {
        if (!enabled()) return;
        BlockState state = event.getState();
        ServerLevel level = event.getLevel();
        if (state.is(BlockTags.CROPS)) {
            BlockPos soil = event.getPos().below();
            boolean ripe = state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
            if (!ripe || !level.getBlockState(soil).is(Blocks.FARMLAND) || level.getRandom().nextDouble() >= Misery.numbers().soilUsedUp.get()) return;
            level.setBlockAndUpdate(soil, Misery.USED_UP_SOIL.get().defaultBlockState());
            if (event.getBreaker() instanceof ServerPlayer player) Misery.explain(player, "soil");
        } else if (state.canBeReplaced() && level.getRandom().nextDouble() >= Misery.numbers().seeds.get()) {
            event.getDrops().removeIf(drop -> drop.getItem().is(Items.WHEAT_SEEDS));
        }
    }
}
