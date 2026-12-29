package dev.aeolian.misery;

import dev.aeolian.Aeolian;
import dev.aeolian.body.Thirst;
import dev.aeolian.core.AeolianConfig.Part;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.PlayerSpawnFinder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Whoever dies wakes up weak and somewhere else. No bed changes that, and nobody knows where they are. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
final class Death {
    /** Places to look at until one isn't in the sea. */
    private static final int TRIES = 24;
    private static final int TICKS = 20;

    /** Where each dead player will wake up. Looked for while they read how they died. */
    private static final Map<UUID, CompletableFuture<Vec3>> WAKES = new HashMap<>();

    private Death() {}

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && Misery.isOn(player, Part.DEATH)) WAKES.put(player.getUUID(), find(player.level().getServer()));
    }

    private static CompletableFuture<Vec3> find(MinecraftServer server) {
        ServerLevel level = server.overworld();
        return PlayerSpawnFinder.findSpawn(level, choose(level, level.getRandom()));
    }

    /** Somewhere on land, far from where the world begins. */
    static BlockPos choose(ServerLevel level, RandomSource random) {
        Hardship numbers = Misery.numbers();
        BlockPos start = level.getRespawnData().pos();
        int nearest = numbers.wakeNearest.get();
        int farthest = Math.max(nearest + 1, numbers.wakeFarthest.get());
        BlockPos place = start;
        for (int i = 0; i < TRIES; i++) {
            double angle = random.nextDouble() * 2 * Math.PI;
            double distance = nearest + random.nextDouble() * (farthest - nearest);
            BlockPos next = new BlockPos((int) (start.getX() + distance * Math.cos(angle)), level.getSeaLevel(), (int) (start.getZ() + distance * Math.sin(angle)));
            if (!level.getWorldBorder().isWithinBounds(next)) continue;
            place = next;
            // The biome alone, without waiting for the land.
            Holder<Biome> biome = level.getUncachedNoiseBiome(QuartPos.fromBlock(next.getX()), QuartPos.fromBlock(next.getY()), QuartPos.fromBlock(next.getZ()));
            if (!biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_RIVER)) break;
        }
        return place;
    }

    @SubscribeEvent
    static void onWake(PlayerRespawnPositionEvent event) {
        if (event.isFromEndFight() || !(event.getEntity() instanceof ServerPlayer player)) return;
        CompletableFuture<Vec3> wakes = WAKES.remove(player.getUUID());
        if (wakes == null) return;
        MinecraftServer server = player.level().getServer();
        // Only somebody who clicks at once has to wait here.
        server.managedBlock(wakes::isDone);
        if (wakes.isCompletedExceptionally()) return;
        event.setTeleportTransition(new TeleportTransition(server.overworld(), wakes.join(), Vec3.ZERO, player.getRandom().nextFloat() * 360, 0, TeleportTransition.DO_NOTHING));
    }

    @SubscribeEvent
    static void onWoke(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (Misery.isOn(player, Part.DEATH)) weaken(player);
    }

    static void weaken(ServerPlayer player) {
        Hardship numbers = Misery.numbers();
        player.setHealth(numbers.wakeHealth.get().floatValue());
        player.getFoodData().setFoodLevel(numbers.wakeFood.get());
        player.getFoodData().setSaturation(0);
        if (Thirst.isOn(player)) Thirst.setWater(player, numbers.wakeFood.get());
        Misery.explain(player, "death");
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && Misery.isOn(player, Part.DEATH)) Misery.explain(player, "welcome");
    }

    /** Also for somebody who comes back from creative mode. */
    @SubscribeEvent
    static void hideCoordinates(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % TICKS != 0) return;
        boolean hide = Misery.isOn(player, Part.DEATH) || player.level().getGameRules().get(GameRules.REDUCED_DEBUG_INFO);
        if (player.isReducedDebugInfo() == hide) return;
        player.setReducedDebugInfo(hide);
        player.connection.send(new ClientboundEntityEventPacket(player, hide ? EntityEvent.REDUCED_DEBUG_INFO : EntityEvent.FULL_DEBUG_INFO));
    }

    /** A bed is for sleeping. */
    @SubscribeEvent
    static void onSetSpawn(PlayerSetSpawnEvent event) {
        Player player = event.getEntity();
        if (event.isForced() || event.getNewSpawn() == null || event.getSpawnLevel() != Level.OVERWORLD || !Misery.isOn(player, Part.DEATH)) return;
        event.setCanceled(true);
        Misery.say(player, "aeolian.mat.no_spawn");
    }

    @SubscribeEvent
    static void onStopped(ServerStoppedEvent event) {
        WAKES.clear();
    }
}
