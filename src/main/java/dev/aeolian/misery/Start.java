package dev.aeolian.misery;

import com.mojang.logging.LogUtils;
import dev.aeolian.Aeolian;
import dev.aeolian.body.Thirst;
import dev.aeolian.body.Warmth;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.core.Climate;
import dev.aeolian.core.WorldState;
import java.util.Locale;
import java.util.Objects;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.MiscOverworldFeatures;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.PlayerSpawnFinder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.storage.LevelData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

/**
 * Some worlds would begin in the middle of an ice desert, where nobody lives long enough to make a fire. They begin somewhere else, if there
 * is a better place near enough. If not, whoever is new there is told, and chooses between another world and trying anyway.
 */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class Start {
    private static final int TICKS = 20;
    private static final int DIRECTIONS = 32;
    /** Blocks between two looks at the land on the way. */
    private static final int STEP = 16;
    /** The cold doesn't kill whoever gets this far. */
    private static final int FARTHEST = 3000;
    private static final int LONGEST = 1200;
    private static final double SECONDS_PER_DAY = 1200;
    /** Blocks between two places where a new world might begin, and chunks around one that are searched for a place to stand. */
    private static final int SEARCH_STEP = 256;
    private static final int SEARCH_CHUNKS = 5;
    /** Players appear up to some 14 blocks away from the start, and ten trees in the middle of the ice are no help. */
    private static final int[] AROUND = {16, 48};

    /** Asks the player's client to let them choose. */
    public record Doomed(int minutes) implements CustomPacketPayload {
        public static final Type<Doomed> TYPE = new Type<>(Aeolian.id("doomed"));
        static final StreamCodec<RegistryFriendlyByteBuf, Doomed> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Doomed::minutes, Doomed::new);

        @Override
        public Type<Doomed> type() {
            return TYPE;
        }
    }

    /** Its degrees without season and hour, and whether it is land. */
    record Place(double degrees, boolean land) {}

    /** Somebody without clothes, fire or roof. */
    static final class Body {
        private double day;
        private double chill;
        private double health;

        Body(double day, double chill, double health) {
            this.day = day;
            this.chill = chill;
            this.health = health;
        }

        private Body copy() {
            return new Body(day, chill, health);
        }

        private void live(double seconds, double degrees) {
            chill = Math.clamp(chill + seconds * Warmth.chillPerSecond(degrees + Climate.season(day) + Climate.timeOfDay(day)), 0, 1);
            if (chill >= 1) health -= seconds * Warmth.damagePerSecond();
            day += seconds / SECONDS_PER_DAY;
        }

        /** Seconds until they are dead if they stay in this place, at most this many. */
        private int lives(double degrees, int most) {
            Body body = copy();
            for (int second = 0; second < most; second++) {
                if (body.health <= 0) return second;
                body.live(1, degrees);
            }
            return most;
        }
    }

    private Start() {}

    static void register(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1").playToClient(Doomed.TYPE, Doomed.CODEC));
    }

    /** Whether somebody who walks this way comes to land where they live long enough to make a fire. */
    // shortcut: only asks about the cold, not whether trees and grass grow there. Look at the biome's features when a start without them comes up
    static boolean leadsOut(IntFunction<Place> way, Body who) {
        Hardship numbers = Misery.numbers();
        int fire = (int) (numbers.fireMinutes.get() * 60);
        Body body = who.copy();
        for (int distance = 0; distance < FARTHEST; distance += STEP) {
            Place place = way.apply(distance);
            if (place.land && body.lives(place.degrees, fire) >= fire) return true;
            body.live(STEP / numbers.pace.get(), place.degrees);
            if (body.health <= 0) return false;
        }
        return true;
    }

    /** Asks the biomes alone, without waiting for the land. From high above, because at the height of the sea there may be a cave. */
    private static Holder<Biome> biome(ServerLevel level, int x, int z) {
        return level.getUncachedNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(level.getMaxY()), QuartPos.fromBlock(z));
    }

    private static Place look(ServerLevel level, int x, int y, int z) {
        Holder<Biome> biome = biome(level, x, z);
        return new Place(Climate.place(level, biome.value(), y), !biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_RIVER));
    }

    /** How many of the directions lead out. */
    static int waysOut(ServerLevel level, BlockPos from, Body who) {
        int ways = 0;
        for (int i = 0; i < DIRECTIONS; i++) {
            double angle = i * 2 * Math.PI / DIRECTIONS;
            // Nobody knows how high the land is there. At the height of the sea it is warmest.
            if (leadsOut(distance -> look(level, Mth.floor(from.getX() + distance * Math.cos(angle)), distance == 0 ? from.getY() : level.getSeaLevel(), Mth.floor(from.getZ() + distance * Math.sin(angle))), who)) ways++;
        }
        return ways;
    }

    static boolean canBeSurvived(ServerLevel level, BlockPos from, Body who) {
        // Nobody tells them which way is the right one.
        return waysOut(level, from, who) >= Misery.numbers().waysOut.get() * DIRECTIONS;
    }

    // --- where a new world begins

    /** Loads land, as the game itself does at this moment. Nobody is waiting for the server yet. */
    @SubscribeEvent
    static void onChooseStart(LevelEvent.CreateSpawnPosition event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !AeolianConfig.enabled(Part.DEATH) || !AeolianConfig.enabled(Part.BODY) || !AeolianConfig.simulates(level)) return;
        Body newcomer = new Body(WorldState.get(level.getServer()).calendarDay(), 0, 20);
        BlockPos usual = level.getChunkSource().randomState().sampler().findSpawnPosition().atY(level.getSeaLevel());
        if (isGood(level, Objects.requireNonNullElse(standNear(level, usual), usual), newcomer)) return;
        BlockPos better = findStart(level, usual, newcomer);
        LogUtils.getLogger().info("Nobody would survive a start at {}. {}", usual, better == null ? "There is no better place near enough." : "The world begins at " + better + " instead.");
        if (better == null) return;
        event.getSettings().setSpawn(LevelData.RespawnData.of(level.dimension(), better, 0, 0));
        event.setCanceled(true);
        if (level.getServer().getWorldGenSettings().options().generateBonusChest()) {
            level.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE).get(MiscOverworldFeatures.BONUS_CHEST)
                    .ifPresent(chest -> chest.value().place(level, level.getChunkSource().getGenerator(), level.getRandom(), better));
        }
    }

    /** The nearest forest that a newcomer survives, or null. */
    static @Nullable BlockPos findStart(ServerLevel level, BlockPos from, Body newcomer) {
        for (int distance = SEARCH_STEP; distance <= Misery.numbers().startSearch.get(); distance += SEARCH_STEP) {
            for (int i = 0; i < DIRECTIONS; i++) {
                double angle = i * 2 * Math.PI / DIRECTIONS;
                BlockPos at = from.offset(Mth.floor(distance * Math.cos(angle)), 0, Mth.floor(distance * Math.sin(angle)));
                if (!biome(level, at.getX(), at.getZ()).is(BiomeTags.IS_FOREST) || !isGood(level, at, newcomer)) continue;
                BlockPos start = standNear(level, at);
                if (start != null && isGood(level, start, newcomer)) return start;
            }
        }
        return null;
    }

    /** Whether they survive a start here and around here. */
    static boolean isGood(ServerLevel level, BlockPos start, Body newcomer) {
        for (int distance : AROUND) {
            for (int i = 0; i < 8; i++) {
                double angle = i * 2 * Math.PI / 8;
                if (!canBeSurvived(level, start.offset(Mth.floor(distance * Math.cos(angle)), 0, Mth.floor(distance * Math.sin(angle))), newcomer)) return false;
            }
        }
        return canBeSurvived(level, start, newcomer);
    }

    private static @Nullable BlockPos standNear(ServerLevel level, BlockPos around) {
        ChunkPos center = ChunkPos.containing(around);
        for (BlockPos offset : BlockPos.spiralAround(BlockPos.ZERO, SEARCH_CHUNKS, Direction.EAST, Direction.SOUTH)) {
            BlockPos place = PlayerSpawnFinder.getSpawnPosInChunk(level, new ChunkPos(center.x() + offset.getX(), center.z() + offset.getZ()));
            if (place != null) return place;
        }
        return null;
    }

    // --- the warning

    private static Body body(ServerPlayer player) {
        return new Body(WorldState.get(player.level().getServer()).calendarDay(), Warmth.chill(player), player.getHealth());
    }

    private static int secondsHere(ServerPlayer player) {
        BlockPos pos = player.blockPosition();
        return body(player).lives(look(player.level(), pos.getX(), pos.getY(), pos.getZ()).degrees, LONGEST);
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        // Later, clothes and friends change everything, and nobody wants another world.
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % TICKS != 0 || !player.isAlive() || !player.connection.hasClientLoaded()
                || WorldState.get(player.level().getServer()).elapsed() >= 1 || !isOn(player) || !Misery.isFirst(player, "start")) return;
        if (!canBeSurvived(player.level(), player.blockPosition(), body(player))) ask(player);
    }

    private static boolean isOn(ServerPlayer player) {
        return Misery.isOn(player, Part.DEATH) && Thirst.isOn(player) && AeolianConfig.simulates(player.level());
    }

    private static void ask(ServerPlayer player) {
        Body body = body(player);
        LogUtils.getLogger().info("Nobody survives a start at {}, day {}, chill {}, health {}: only {} of {} directions lead out",
                player.blockPosition(), body.day, body.chill, body.health, waysOut(player.level(), player.blockPosition(), body), DIRECTIONS);
        PacketDistributor.sendToPlayer(player, new Doomed(Math.max(1, Math.round(secondsHere(player) / 60F))));
    }

    /** For /aeolian debug start. Asks again if it looks bad. */
    public static String describe(ServerPlayer player) {
        if (!isOn(player)) return "Nobody freezes here, or not in this game mode.";
        int seconds = secondsHere(player);
        String here = seconds >= LONGEST ? "You could stay here for a day" : String.format(Locale.ROOT, "Without fire and clothes you would live for %d seconds here", seconds);
        String ways = String.format(Locale.ROOT, "%s. %d of %d directions lead to land where you have time to make a fire.", here, waysOut(player.level(), player.blockPosition(), body(player)), DIRECTIONS);
        if (!canBeSurvived(player.level(), player.blockPosition(), body(player))) ask(player);
        return ways;
    }
}
