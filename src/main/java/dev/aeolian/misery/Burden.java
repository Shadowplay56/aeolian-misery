package dev.aeolian.misery;

import com.mojang.serialization.Codec;
import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig.Part;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/** What everything weighs that somebody carries. A block of stone is 1. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class Burden {
    private static final DataMapType<Item, Double> LOAD = DataMapType.builder(Aeolian.id("load"), Registries.ITEM, Codec.DOUBLE).synced(Codec.DOUBLE, false).build();
    // For everything the data map doesn't name.
    private static final double HARD_BLOCK = 1;
    private static final double SOFT_BLOCK = 0.6;
    private static final double SMALL_BLOCK = 0.25;
    private static final double TOOL = 2;
    private static final double SMALL_THING = 0.15;

    private static final Map<Item, Double> GUESSES = new IdentityHashMap<>();

    private Burden() {}

    @SubscribeEvent
    static void onDataMaps(RegisterDataMapTypesEvent event) {
        event.register(LOAD);
    }

    /** One of these items, without what is in it. */
    private static double of(Item item) {
        Double weight = item.builtInRegistryHolder().getData(LOAD);
        if (weight != null) return weight;
        // The server and a client in the same game may ask at the same time.
        synchronized (GUESSES) {
            return GUESSES.computeIfAbsent(item, Burden::guess);
        }
    }

    private static double guess(Item item) {
        if (!(item instanceof BlockItem block)) return item.getDefaultInstance().isDamageableItem() ? TOOL : SMALL_THING;
        BlockState state = block.getBlock().defaultBlockState();
        if (!Block.isShapeFullBlock(state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO))) return SMALL_BLOCK;
        return state.requiresCorrectToolForDrops() ? HARD_BLOCK : SOFT_BLOCK;
    }

    /** The whole stack with everything in it. */
    public static double of(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        double weight = of(stack.getItem());
        weight += stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItemCopyStream().mapToDouble(Burden::of).sum();
        weight += stack.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).itemCopyStream().mapToDouble(Burden::of).sum();
        return weight * stack.getCount();
    }

    /** Works on both sides. */
    public static double load(Player player) {
        double sum = 0;
        for (ItemStack stack : player.getInventory()) sum += of(stack);
        return sum;
    }

    /** The walking speed that this load leaves, 1 is normal. */
    static double speed(double load) {
        Hardship numbers = Misery.numbers();
        double free = numbers.loadFree.get();
        double part = Math.clamp((load - free) / Math.max(1, numbers.loadMost.get() - free), 0, 1);
        return 1 - part * (1 - numbers.loadSlowest.get());
    }

    public static boolean isOn(Player player) {
        return Misery.isOn(player, Part.BURDEN);
    }

    /** Too much to swim with. */
    public static boolean sinks(Player player) {
        return isOn(player) && load(player) > Misery.numbers().loadSinks.get();
    }
}
