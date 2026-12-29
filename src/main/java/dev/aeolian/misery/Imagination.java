package dev.aeolian.misery;

import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig.Part;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Whoever stays awake for too long hears and sees things. Only they do: it goes to their client alone, and nothing is in the world. The game
 * never says what it is. Nothing here may sound like a warning that is meant, such as a creaking roof or slipping snow.
 */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class Imagination {
    private static final int TICKS = 20;
    /** How long somebody has to look round, or to walk on. */
    private static final int LASTS = 240;
    /** Ticks of looking until they are sure that nobody is there. */
    private static final int SURE = 12;
    /** Ticks of looking until the figure is gone, and until they wonder about it. */
    private static final int BLINK = 4;
    /** How far the look may miss the place, as a cosine. */
    private static final double TOWARDS = 0.85;
    private static final double STRAIGHT_AT = 0.985;

    private static final double STRIDE = 1.7;
    private static final double STEPS_BEHIND = 3.5;
    private static final int MOST_STEPS = 14;
    private static final double STANDS = 0.03;
    /** Whoever stops hears one more step this many ticks later. */
    private static final int LATE = 7;

    private static final int PLACES = 60;
    private static final double FIGURE_NEAREST = 15;
    private static final double FIGURE_FARTHEST = 27;
    private static final double FIGURE_FLEES = 9;
    private static final double FIGURE_LIGHT = 4;

    enum Kind {
        TWIG(0), STEPS(0.25), NAME(0.25), FIGURE(0.6);

        /** From which part of the way between the first of them and falling asleep. */
        private final double from;

        Kind(double from) {
            this.from = from;
        }

        private String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    static final class Episode {
        final Kind kind;
        private final ServerLevel level;
        /** Where it seems to be. Null until the first step. */
        @Nullable Vec3 at;
        /** Nothing more is to come, they can only look for it. */
        boolean over;
        int steps;
        private int age;
        private int looked;
        private int stood;
        private double walked = STRIDE / 2;
        private final Deque<Vec3> way = new ArrayDeque<>();
        private @Nullable Mannequin figure;

        private Episode(Kind kind, ServerPlayer player) {
            this.kind = kind;
            level = player.level();
        }
    }

    private static final Map<ServerPlayer, Episode> NOW = new WeakHashMap<>();

    private Imagination() {}

    /** How far gone they are, from 0 to 1. */
    private static double depth(ServerPlayer player) {
        double from = Misery.numbers().imagineFrom.get();
        return from >= 1 || !Misery.isOn(player, Part.IMAGINATION) ? 0 : Math.clamp((Fatigue.tiredness(player) - from) / (1 - from), 0, 1);
    }

    static @Nullable Episode now(ServerPlayer player) {
        return NOW.get(player);
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (NOW.containsKey(player)) goOn(player);
        else if (player.tickCount % TICKS == 0 && player.isAlive() && !player.isSleeping()) maybe(player);
    }

    /** One second. */
    static void maybe(ServerPlayer player) {
        double depth = depth(player);
        RandomSource random = player.getRandom();
        if (depth <= 0 || random.nextDouble() >= depth * Misery.numbers().imaginePerMinute.get() / 60) return;
        List<Kind> kinds = Arrays.stream(Kind.values()).filter(kind -> kind.from <= depth).toList();
        begin(player, kinds.get(random.nextInt(kinds.size())));
    }

    /** False if this can't happen here. */
    static boolean begin(ServerPlayer player, Kind kind) {
        stop(player);
        Episode episode = new Episode(kind, player);
        RandomSource random = player.getRandom();
        switch (kind) {
            case TWIG -> {
                episode.at = behind(player, 7 + 5 * random.nextDouble(), 100 * random.nextDouble() - 50);
                play(player, episode.at, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.WOOD_BREAK), 0.8F, 1.7F);
            }
            case NAME -> {
                episode.at = behind(player, 2.5, 0);
                play(player, episode.at, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.PLAYER_BREATH), 0.5F, 0.7F);
                player.sendOverlayMessage(Component.literal(player.getGameProfile().name() + "...").withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
            }
            case FIGURE -> {
                episode.at = betweenTrees(player);
                if (episode.at == null) return false;
                show(player, episode);
            }
            case STEPS -> {}
        }
        episode.over = kind == Kind.TWIG || kind == Kind.NAME;
        NOW.put(player, episode);
        return true;
    }

    /** One tick of what they are imagining. */
    static void goOn(ServerPlayer player) {
        Episode episode = NOW.get(player);
        if (++episode.age > LASTS || !player.isAlive() || player.isSleeping() || player.level() != episode.level) {
            stop(player);
            return;
        }
        if (episode.kind == Kind.STEPS && !episode.over) follow(player, episode);
        if (episode.at == null) return;
        episode.looked = (episode.figure == null ? turnsTo(player, episode.at) : looksAt(player, episode.at)) ? episode.looked + 1 : 0;
        if (episode.figure != null) {
            boolean near = player.position().closerThan(episode.at, FIGURE_FLEES);
            if (episode.looked < BLINK && !near) return;
            hide(player, episode);
            episode.over = true;
            // Whoever ran into the trees to look for them is told nothing, like whoever never turned round.
            if (near) stop(player);
            return;
        }
        if (!episode.over || episode.looked < SURE) return;
        stop(player);
        if (nobodyThere(player, episode.at) && Misery.isFirst(player, "imagined_" + episode.kind.key())) {
            player.sendOverlayMessage(Component.translatable("aeolian.imagined." + episode.kind.key()).withStyle(ChatFormatting.ITALIC));
        }
    }

    private static void stop(ServerPlayer player) {
        Episode episode = NOW.remove(player);
        if (episode != null) hide(player, episode);
    }

    /** Steps on the way they came, between their own. They end when they are looked for, and one step too late when they are listened for. */
    private static void follow(ServerPlayer player, Episode episode) {
        Vec3 here = player.position();
        double moved = episode.way.isEmpty() ? 0 : here.subtract(episode.way.peekFirst()).horizontalDistance();
        episode.way.addFirst(here);
        if (episode.way.size() > LASTS) episode.way.removeLast();
        if (episode.steps > 0 && turnsTo(player, episode.at)) {
            episode.over = true;
        } else if (moved < STANDS) {
            if (++episode.stood == LATE && episode.steps > 0) {
                step(player, episode);
                episode.over = true;
            }
        } else {
            episode.stood = 0;
            episode.walked += moved;
            if (episode.walked < STRIDE || !player.onGround()) return;
            episode.walked -= STRIDE;
            step(player, episode);
            if (episode.steps >= MOST_STEPS) episode.over = true;
        }
    }

    private static void step(ServerPlayer player, Episode episode) {
        Vec3 here = player.position();
        episode.at = episode.way.stream().filter(place -> !place.closerThan(here, STEPS_BEHIND)).findFirst().orElseGet(() -> behind(player, STEPS_BEHIND, 0));
        episode.steps++;
        BlockPos in = BlockPos.containing(episode.at);
        // On snow it is the snow that is heard, not what lies below.
        BlockPos ground = player.level().getBlockState(in).is(BlockTags.INSIDE_STEP_SOUND_BLOCKS) ? in : in.below();
        BlockState state = player.level().getBlockState(ground);
        SoundType sound = (state.isAir() ? player.getBlockStateOn() : state).getSoundType(player.level(), ground, player);
        play(player, episode.at, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound.getStepSound()), 0.3F * sound.getVolume(), 0.95F * sound.getPitch());
    }

    /** Turned by this many degrees from the place right behind them. */
    private static Vec3 behind(ServerPlayer player, double distance, double turned) {
        return player.position().add(player.calculateViewVector(0, player.getYRot() + 180 + (float) turned).scale(distance));
    }

    private static boolean looksAt(ServerPlayer player, Vec3 at) {
        return player.getLookAngle().dot(at.add(0, 1, 0).subtract(player.getEyePosition()).normalize()) > STRAIGHT_AT;
    }

    /** Up or down doesn't matter. On a slope, what is behind them is also far below. */
    private static boolean turnsTo(ServerPlayer player, Vec3 at) {
        return player.calculateViewVector(0, player.getYRot()).dot(at.subtract(player.position()).horizontal().normalize()) > TOWARDS;
    }

    /** Whoever sees a cow there thinks that it was the cow. */
    private static boolean nobodyThere(ServerPlayer player, Vec3 at) {
        return player.level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, 14, 8, 14), other -> other != player && player.hasLineOfSight(other)).isEmpty();
    }

    private static void play(ServerPlayer player, Vec3 at, Holder<SoundEvent> sound, float volume, float pitch) {
        // Hostile, so that the volume sliders don't tell it from what is really there.
        player.connection.send(new ClientboundSoundPacket(sound, SoundSource.HOSTILE, at.x, at.y, at.z, volume, pitch, player.getRandom().nextLong()));
    }

    // --- the figure

    /** A place beside a tree at the edge of their view, light enough to be seen. */
    private static @Nullable Vec3 betweenTrees(ServerPlayer player) {
        ServerLevel level = player.level();
        RandomSource random = player.getRandom();
        for (int i = 0; i < PLACES; i++) {
            float turned = (18 + 22 * random.nextFloat()) * (random.nextBoolean() ? 1 : -1);
            Vec3 place = player.position().add(player.calculateViewVector(0, player.getYRot() + turned).scale(Mth.nextDouble(random, FIGURE_NEAREST, FIGURE_FARTHEST)));
            int x = Mth.floor(place.x);
            int z = Mth.floor(place.z);
            if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
            BlockPos foot = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (!level.getBlockState(foot.below()).isFaceSturdy(level, foot.below(), Direction.UP) || Darkness.seen(level, foot.above()) < FIGURE_LIGHT) continue;
            if (BlockPos.betweenClosedStream(foot.offset(-2, 0, -2), foot.offset(2, 1, 2)).noneMatch(pos -> level.getBlockState(pos).is(BlockTags.LOGS))) continue;
            // On top of the snow.
            Vec3 at = Vec3.atBottomCenterOf(foot).add(0, Math.max(0, level.getBlockState(foot).getCollisionShape(level, foot).max(Direction.Axis.Y)), 0);
            if (level.clip(new ClipContext(player.getEyePosition(), at.add(0, 1.5, 0), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) return at;
        }
        return null;
    }

    /** Looks like another player, if there is one. */
    private static void show(ServerPlayer player, Episode episode) {
        Mannequin figure = EntityType.MANNEQUIN.create(episode.level, EntitySpawnReason.COMMAND);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("hide_description", true);
        tag.putBoolean("immovable", true);
        figure.load(TagValueInput.create(ProblemReporter.DISCARDING, episode.level.registryAccess(), tag));
        List<ServerPlayer> others = episode.level.getServer().getPlayerList().getPlayers().stream().filter(other -> other != player).toList();
        if (!others.isEmpty()) figure.setComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(others.get(player.getRandom().nextInt(others.size())).getGameProfile()));
        Vec3 towards = player.position().subtract(episode.at);
        float yaw = (float) (Mth.atan2(towards.z, towards.x) * Mth.RAD_TO_DEG) - 90;
        player.connection.send(new ClientboundAddEntityPacket(figure.getId(), figure.getUUID(), episode.at.x, episode.at.y, episode.at.z, 0, yaw, EntityType.MANNEQUIN, 0, Vec3.ZERO, yaw));
        var data = figure.getEntityData().getNonDefaultValues();
        if (data != null) player.connection.send(new ClientboundSetEntityDataPacket(figure.getId(), data));
        episode.figure = figure;
    }

    private static void hide(ServerPlayer player, Episode episode) {
        if (episode.figure == null) return;
        player.connection.send(new ClientboundRemoveEntitiesPacket(episode.figure.getId()));
        episode.figure = null;
    }

    // --- for /aeolian debug imagine

    public static List<String> names() {
        return Arrays.stream(Kind.values()).map(Kind::key).toList();
    }

    public static String cause(ServerPlayer player, String name) {
        if (!names().contains(name)) return "Unknown. There are: " + String.join(", ", names());
        Kind kind = Kind.valueOf(name.toUpperCase(Locale.ROOT));
        if (!begin(player, kind)) return "Not here. The figure needs trees in front of you, 15 to 27 blocks away, and light.";
        return kind == Kind.STEPS ? "Walk. Only you will hear it." : "Only you noticed that.";
    }
}
