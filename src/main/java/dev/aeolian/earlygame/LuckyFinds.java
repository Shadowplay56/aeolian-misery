package dev.aeolian.earlygame;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.PlacedBlocks;
import dev.aeolian.steel.Steel;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import org.jspecify.annotations.Nullable;

/** Mobs never drop iron. Chests, villagers and the villages themselves may hand out things that skip steps, unless that is switched off. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
final class LuckyFinds extends LootModifier {
    static final MapCodec<LuckyFinds> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, LuckyFinds::new));
    static final TagKey<Item> SKIPS_STEPS = TagKey.create(Registries.ITEM, Aeolian.id("skips_steps"));
    /** What skips steel. Only for chests and villagers: natural ore can lie between the walls of a mine, and that has to drop. */
    private static final TagKey<Item> SKIPS_STEEL = TagKey.create(Registries.ITEM, Aeolian.id("skips_steel"));
    /** What the blocks of a village may drop only if village finds are on. */
    private static final TagKey<Item> VILLAGE_SKIPS = TagKey.create(Registries.ITEM, Aeolian.id("village_skips"));
    /** Blocks of a village that can be used only if village finds are on. */
    private static final TagKey<Block> VILLAGE_STATIONS = TagKey.create(Registries.BLOCK, Aeolian.id("village_stations"));

    /** The last block somebody broke that a player had placed. Its mark is already gone when it drops. */
    private static @Nullable BlockPos ownBlock;

    private LuckyFinds(LootItemCondition[] conditions, int priority) {
        super(conditions, priority);
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }

    private static boolean isLucky(ItemStack stack) {
        return stack.is(SKIPS_STEPS) || stack.is(SKIPS_STEEL) && Steel.enabled();
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (!EarlyGame.enabled()) return loot;
        String table = context.getQueriedLootTableId().getPath();
        if (table.startsWith("blocks/")) {
            Vec3 origin = context.getOptionalParameter(LootContextParams.ORIGIN);
            if (AeolianConfig.preset().villageFinds.get() || origin == null) return loot;
            BlockPos pos = BlockPos.containing(origin);
            if (!pos.equals(ownBlock) && PlacedBlocks.isGenerated(context.getLevel(), pos)) loot.removeIf(stack -> stack.is(VILLAGE_SKIPS));
        } else if (table.startsWith("entities/")) {
            loot.removeIf(stack -> stack.is(SKIPS_STEPS));
        } else if (!AeolianConfig.preset().luckyFinds.get()) {
            loot.removeIf(LuckyFinds::isLucky);
        }
        return loot;
    }

    @SubscribeEvent
    static void onBreak(BreakBlockEvent event) {
        ownBlock = event.getLevel() instanceof ServerLevel level && PlacedBlocks.isPlaced(level, event.getPos()) ? event.getPos().immutable() : null;
    }

    @SubscribeEvent
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !EarlyGame.enabled() || AeolianConfig.preset().villageFinds.get()
                || !level.getBlockState(event.getPos()).is(VILLAGE_STATIONS) || !PlacedBlocks.isGenerated(level, event.getPos())) return;
        event.getEntity().sendOverlayMessage(Component.translatable("aeolian.village.worn"));
        event.setCancellationResult(InteractionResult.FAIL);
        event.setCanceled(true);
    }

    @SubscribeEvent
    static void onTrade(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide() || !EarlyGame.enabled() || AeolianConfig.preset().luckyFinds.get() || !(event.getTarget() instanceof AbstractVillager villager)) return;
        villager.getOffers().removeIf(offer -> isLucky(offer.getResult()));
    }
}
