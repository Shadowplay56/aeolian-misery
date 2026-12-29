package dev.aeolian.misery;

import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.core.AeolianServer;
import dev.aeolian.water.Rain;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LightEngine;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** A torch in the hand lights the way, for as long as it burns. The light is a {@link GlowBlock} that goes with the player. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
final class HandLight {
    private static final int TICKS = 20;
    /** How often a glowing block looks whether somebody still holds the light. */
    private static final int CHECK = 20;
    /** The light only moves when the player is this far from it, or every step would light up the land anew. */
    private static final double TRAILS = 1.6;
    /** A block that isn't a block when held, like a bucket of lava. */
    private static final int OTHER = 14;

    private static final TagKey<Item> SHINES = Misery.itemTag("shines_in_hand");
    static final TagKey<Item> BURNS_DOWN = Misery.itemTag("burns_down");

    private static final Map<UUID, GlobalPos> LIT = new HashMap<>();

    private HandLight() {}

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) tick(player);
    }

    static void tick(ServerPlayer player) {
        ItemStack torch = Misery.isOn(player, Part.DARKNESS) && player.isAlive() ? held(player) : ItemStack.EMPTY;
        if (torch.isEmpty() && !LIT.containsKey(player.getUUID())) return;
        BlockPos eyes = BlockPos.containing(player.getEyePosition());
        boolean burns = torch.is(BURNS_DOWN);
        boolean out = torch.isEmpty() || burns && (player.isUnderWater() || Torches.isRainedOn(player.level(), eyes));
        if (out && burns) Misery.explain(player, "wet_torch");
        if (!out && burns && player.tickCount % TICKS == 0) burnDown(player, torch);
        shine(player, out ? 0 : brightness(torch), eyes);
    }

    private static ItemStack held(ServerPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) if (player.getItemInHand(hand).is(SHINES)) return player.getItemInHand(hand);
        return ItemStack.EMPTY;
    }

    /** One more than on a wall: it is the only light that somebody in a cave has, and the game lets light fade fast. */
    private static int brightness(ItemStack torch) {
        return torch.getItem() instanceof BlockItem block ? Math.min(LightEngine.MAX_LEVEL, block.getBlock().defaultBlockState().getLightEmission() + 1) : OTHER;
    }

    /** One second. */
    private static void burnDown(ServerPlayer player, ItemStack torch) {
        int seconds = player.getData(Misery.TORCH_SECONDS) + 1;
        if (seconds >= Misery.numbers().torchHandMinutes.get() * 60) {
            seconds = 0;
            torch.shrink(1);
            player.level().playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.4F, 1.4F);
            Misery.say(player, "aeolian.torch.burned_down");
        }
        player.setData(Misery.TORCH_SECONDS, seconds);
    }

    private static boolean isFree(BlockState state) {
        return state.is(Blocks.AIR) || state.is(Blocks.CAVE_AIR) || state.is(Misery.GLOW);
    }

    private static void shine(ServerPlayer player, int light, BlockPos eyes) {
        ServerLevel level = player.level();
        GlobalPos old = LIT.get(player.getUUID());
        boolean here = old != null && old.dimension() == level.dimension();
        if (light > 0) {
            BlockState glow = Misery.GLOW.get().defaultBlockState().setValue(GlowBlock.LEVEL, light);
            if (here && old.pos().closerToCenterThan(player.getEyePosition(), TRAILS) && level.getBlockState(old.pos()) == glow) return;
            BlockPos at = isFree(level.getBlockState(eyes)) ? eyes : player.blockPosition();
            if (!isFree(level.getBlockState(at))) return;
            LIT.put(player.getUUID(), GlobalPos.of(level.dimension(), at));
            AeolianServer.setLayer(level, at, glow);
            level.scheduleTick(at, Misery.GLOW.get(), CHECK);
            if (here && old.pos().equals(at)) return;
        } else {
            LIT.remove(player.getUUID());
        }
        if (old == null) return;
        ServerLevel there = level.getServer().getLevel(old.dimension());
        if (there != null && there.isLoaded(old.pos())) check(there, old.pos());
    }

    /** Takes the light away unless somebody still stands there with it. */
    static void check(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).is(Misery.GLOW)) return;
        if (LIT.containsValue(GlobalPos.of(level.dimension(), pos))) level.scheduleTick(pos, Misery.GLOW.get(), CHECK);
        else AeolianServer.setLayer(level, pos, Blocks.AIR.defaultBlockState());
    }

    @SubscribeEvent
    static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        GlobalPos old = LIT.remove(event.getEntity().getUUID());
        if (old != null && event.getEntity().level() instanceof ServerLevel level && level.dimension() == old.dimension()) check(level, old.pos());
    }

    @SubscribeEvent
    static void onStopped(ServerStoppedEvent event) {
        LIT.clear();
    }
}
