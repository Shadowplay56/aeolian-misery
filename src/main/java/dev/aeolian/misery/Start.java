package dev.aeolian.misery;

import dev.aeolian.Aeolian;
import dev.aeolian.body.Thirst;
import dev.aeolian.body.Warmth;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.core.Climate;
import dev.aeolian.core.WorldState;
import java.util.Locale;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Some worlds begin in the middle of an ice desert, where nobody lives long enough to make a fire. Whoever is new there is told, and
 * chooses between another world and trying anyway.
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
    private static Place look(ServerLevel level, int x, int y, int z) {
        Holder<Biome> biome = level.getUncachedNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(level.getMaxY()), QuartPos.fromBlock(z));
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
