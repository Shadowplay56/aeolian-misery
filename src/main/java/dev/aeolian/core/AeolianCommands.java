package dev.aeolian.core;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.aeolian.Aeolian;
import dev.aeolian.body.Thirst;
import dev.aeolian.body.Warmth;
import dev.aeolian.caves.Air;
import dev.aeolian.caves.Collapse;
import dev.aeolian.drift.DriftField;
import dev.aeolian.misery.Imagination;
import dev.aeolian.misery.Start;
import dev.aeolian.misery.Trouble;
import dev.aeolian.misery.Vigour;
import dev.aeolian.seasons.LeafYear;
import dev.aeolian.seasons.Leaves;
import dev.aeolian.seasons.Seasons;
import dev.aeolian.snow.Snow;
import dev.aeolian.water.Puddles;
import dev.aeolian.wind.Dunes;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import javax.imageio.ImageIO;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class AeolianCommands {
    private static final int HEIGHTMAP_CHUNKS = 10;
    private static final int SIMULATE_CHUNKS = 16;
    private static final int SIMULATE_LEAF_CHUNKS = 6;
    private static final double LOOK_DISTANCE = 64;
    private static final SimpleCommandExceptionType NOT_LOOKING = new SimpleCommandExceptionType(Component.literal("Look at a block, or give a position."));

    private AeolianCommands() {}

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> seasonSet = literal("set");
        for (Season season : Season.values()) {
            seasonSet.then(literal(season.name().toLowerCase(Locale.ROOT))
                    .executes(c -> setSeason(c.getSource(), season, 1))
                    .then(argument("day", IntegerArgumentType.integer(1))
                            .executes(c -> setSeason(c.getSource(), season, IntegerArgumentType.getInteger(c, "day")))));
        }

        // Everybody may ask for a book, only operators may do the rest.
        var operator = Commands.<CommandSourceStack>hasPermission(Commands.LEVEL_GAMEMASTERS);
        event.getDispatcher().register(literal(Aeolian.MOD_ID)
                .then(literal("guide").executes(c -> giveGuide(c.getSource())))
                .then(literal("wind").requires(operator)
                        .then(literal("get").executes(c -> showWind(c.getSource())))
                        .then(literal("set")
                                .then(literal("natural").executes(c -> setWind(c.getSource(), null)))
                                .then(argument("degrees", DoubleArgumentType.doubleArg(-360, 360))
                                        .then(argument("strength", DoubleArgumentType.doubleArg(0, 1))
                                                .executes(c -> setWind(c.getSource(), new Wind(DoubleArgumentType.getDouble(c, "degrees"),
                                                        DoubleArgumentType.getDouble(c, "strength"))))))))
                .then(literal("season").requires(operator)
                        .then(literal("get").executes(c -> showSeason(c.getSource())))
                        .then(seasonSet))
                .then(literal("simulate").requires(operator).then(argument("sweeps", IntegerArgumentType.integer(1)).executes(c -> simulate(c.getSource(), IntegerArgumentType.getInteger(c, "sweeps")))))
                .then(literal("debug").requires(operator)
                        .then(literal("heightmap").executes(c -> heightmap(c.getSource())))
                        .then(literal("temperature")
                                .executes(c -> showTemperature(c.getSource(), BlockPos.containing(c.getSource().getPosition())))
                                .then(argument("pos", BlockPosArgument.blockPos())
                                        .executes(c -> showTemperature(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos")))))
                        .then(literal("built")
                                .executes(c -> showBuilt(c.getSource(), lookedAt(c.getSource())))
                                .then(argument("pos", BlockPosArgument.blockPos())
                                        .executes(c -> showBuilt(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos")))))
                        .then(literal("markbuilt").then(argument("from", BlockPosArgument.blockPos()).then(argument("to", BlockPosArgument.blockPos())
                                .executes(c -> markBuilt(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "from"), BlockPosArgument.getLoadedBlockPos(c, "to"))))))
                        .then(literal("body")
                                .executes(c -> say(c.getSource(), "%s", Vigour.describe(c.getSource().getPlayerOrException())))
                                .then(argument("trouble", StringArgumentType.word()).suggests((c, builder) -> SharedSuggestionProvider.suggest(Trouble.names(), builder))
                                        .executes(c -> say(c.getSource(), "%s", Trouble.cause(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "trouble"))))))
                        .then(literal("imagine").then(argument("what", StringArgumentType.word()).suggests((c, builder) -> SharedSuggestionProvider.suggest(Imagination.names(), builder))
                                .executes(c -> say(c.getSource(), "%s", Imagination.cause(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "what"))))))
                        .then(literal("start").executes(c -> say(c.getSource(), "%s", Start.describe(c.getSource().getPlayerOrException()))))
                        .then(literal("thirst").then(argument("points", IntegerArgumentType.integer(0, Thirst.FULL))
                                .executes(c -> setThirst(c.getSource(), IntegerArgumentType.getInteger(c, "points")))))
                        .then(literal("stability")
                                .executes(c -> showStability(c.getSource(), BlockPos.containing(c.getSource().getPosition())))
                                .then(argument("pos", BlockPosArgument.blockPos())
                                        .executes(c -> showStability(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos")))))
                        .then(literal("air")
                                .executes(c -> showAir(c.getSource(), eyes(c.getSource())))
                                .then(argument("pos", BlockPosArgument.blockPos())
                                        .executes(c -> showAir(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos"))))))
                .then(literal("perf").requires(operator).executes(c -> showPerf(c.getSource()))));
    }

    private static int showStability(CommandSourceStack source, BlockPos pos) {
        return say(source, "%s", Collapse.describe(source.getLevel(), pos));
    }

    private static BlockPos eyes(CommandSourceStack source) {
        return BlockPos.containing(source.getEntity() == null ? source.getPosition() : source.getEntity().getEyePosition());
    }

    private static int showAir(CommandSourceStack source, BlockPos pos) {
        String you = source.getEntity() instanceof ServerPlayer player ? String.format(Locale.ROOT, " It has done %.0f%% of its work on you.", 100 * Air.exposure(player)) : "";
        return say(source, "%s%s", Air.describe(source.getLevel(), pos), you);
    }

    private static int setThirst(CommandSourceStack source, int points) throws CommandSyntaxException {
        Thirst.setWater(source.getPlayerOrException(), points);
        return say(source, "The water bar is at %d of %d.", points, Thirst.FULL);
    }

    private static int say(CommandSourceStack source, String format, Object... args) {
        String text = String.format(Locale.ROOT, format, args);
        source.sendSuccess(() -> Component.literal(text), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int giveGuide(CommandSourceStack source) throws CommandSyntaxException {
        Guide.give(source.getPlayerOrException());
        return Command.SINGLE_SUCCESS;
    }

    private static int showWind(CommandSourceStack source) {
        WorldState state = WorldState.get(source.getServer());
        Wind wind = state.wind(source.getLevel());
        if (wind.strength() == 0) return say(source, "No wind here.");
        return say(source, "Wind blows to the %s (%.0f degrees), strength %.2f%s", wind.compass(), wind.degrees(), wind.strength(),
                state.isWindFixed(source.getLevel()) ? ", fixed by command" : "");
    }

    private static int setWind(CommandSourceStack source, Wind wind) {
        WorldState.get(source.getServer()).fixWind(source.getLevel(), wind);
        return showWind(source);
    }

    private static int showSeason(CommandSourceStack source) {
        WorldState state = WorldState.get(source.getServer());
        int length = AeolianConfig.DAYS_PER_SEASON.get();
        return say(source, "%s, day %d of %d", state.season().name().toLowerCase(Locale.ROOT), Season.dayOfSeason(state.calendarDay(), length), length);
    }

    private static int setSeason(CommandSourceStack source, Season season, int day) {
        WorldState.get(source.getServer()).setSeason(season, day);
        return showSeason(source);
    }

    private static int showTemperature(CommandSourceStack source, BlockPos pos) {
        Climate.Temperature t = Climate.temperature(source.getLevel(), pos);
        String sum = String.format(Locale.ROOT, "%.1f degrees C = biome %.1f, season %+.1f, altitude %+.1f, time of day %+.1f",
                t.total(), t.biome(), t.season(), t.altitude(), t.timeOfDay());
        if (!AeolianConfig.simulates(source.getLevel())) return say(source, "%s", sum);
        LeafYear leaves = Seasons.leafYear(WorldState.get(source.getServer()).calendarDay());
        double place = t.biome() + t.altitude();
        if (source.getEntity() instanceof ServerPlayer player) sum += String.format(Locale.ROOT, ", feels like %.1f to you", Warmth.felt(player));
        return say(source, "%s. Leaves of oaks and birches: %.0f%% coloured, %.0f%% fallen. Snow here: %d layers, water: %.1f eighths of a block. Dryness: %.0f%%", sum, 100 * leaves.turned(place), 100 * leaves.bare(place),
                Snow.depth(source.getLevel(), pos), Puddles.water(source.getLevel(), pos), 100 * Climate.dryness(source.getLevel(), pos));
    }

    private static int showBuilt(CommandSourceStack source, BlockPos pos) {
        ServerLevel level = source.getLevel();
        String verdict = PlacedBlocks.isPlaced(level, pos) ? "built (placed by a player)"
                : PlacedBlocks.isBuilt(level, pos) ? "built (part of a structure)" : "natural";
        return say(source, "%s is %s", level.getBlockState(pos).getBlock().getName().getString(), verdict);
    }

    private static BlockPos lookedAt(CommandSourceStack source) throws CommandSyntaxException {
        if (source.getPlayerOrException().pick(LOOK_DISTANCE, 1, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            return hit.getBlockPos();
        }
        throw NOT_LOOKING.create();
    }

    private static int markBuilt(CommandSourceStack source, BlockPos from, BlockPos to) {
        BoundingBox box = BoundingBox.fromCorners(from, to);
        long volume = (long) box.getXSpan() * box.getYSpan() * box.getZSpan();
        int limit = source.getLevel().getGameRules().get(GameRules.MAX_BLOCK_MODIFICATIONS);
        if (volume > limit) {
            source.sendFailure(Component.literal("That box has " + volume + " blocks, the limit is " + limit + " (game rule max_block_modifications)."));
            return 0;
        }
        return say(source, "Marked %d blocks as built", PlacedBlocks.markAll(source.getLevel(), from, to));
    }

    private static int simulate(CommandSourceStack source, int sweeps) {
        ServerLevel level = source.getLevel();
        if (WorldState.get(source.getServer()).wind(level).strength() == 0) {
            source.sendFailure(Component.literal("There is no wind here."));
            return 0;
        }
        ChunkPos center = ChunkPos.containing(BlockPos.containing(source.getPosition()));
        int leaves = Leaves.simulate(level, center, SIMULATE_LEAF_CHUNKS, sweeps);
        if (leaves > 0) say(source, "Fallen leaves moved %d times within %d chunks", leaves, SIMULATE_LEAF_CHUNKS);
        int snow = Snow.simulate(level, center, SIMULATE_LEAF_CHUNKS, sweeps);
        if (snow > 0) say(source, "Snow moved %d times within %d chunks", snow, SIMULATE_LEAF_CHUNKS);
        if (AeolianConfig.DUNE_SWEEPS_PER_DAY.get() == 0) {
            source.sendFailure(Component.literal("Dunes stand still: duneSweepsPerDay is 0."));
            return 0;
        }
        Dunes.Result result = Dunes.of(level).simulate(center, SIMULATE_CHUNKS, sweeps);
        return say(source, "%d of %d sweeps (%.0f days of wind) over %d dune chunks in %.1f s, sand moved %d times%s", result.sweeps(), sweeps, result.days(),
                result.chunks(), result.seconds(), result.blocks(), result.sweeps() < sweeps ? ". Stopped to keep the server alive; run it again for more" : "");
    }

    private static int showPerf(CommandSourceStack source) {
        WorkScheduler.Stats stats = AeolianServer.scheduler().stats();
        return say(source, "Aeolian: average %.3f ms, longest %.3f ms per tick over the last %d ticks; %d blocks changed; %d chunks and %d other jobs waiting",
                stats.averageMs(), stats.maxMs(), stats.ticks(), stats.blocksChanged(), AeolianServer.waitingChunks(), stats.pending());
    }

    /**
     * Writes a picture of the surface around the source, lit from the west so dunes stand out. Yellow is sand the wind can move,
     * blue is water, green is ground that ends a dune field, grey is anything else, black is not loaded. Brighter is higher.
     */
    private static int heightmap(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        DriftField field = Dunes.of(level).view();
        int size = (2 * HEIGHTMAP_CHUNKS + 1) * 16;
        int fromX = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(source.getPosition().x) - HEIGHTMAP_CHUNKS);
        int fromZ = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(source.getPosition().z) - HEIGHTMAP_CHUNKS);
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int i = 0; i < size * size; i++) {
            int y = field.surface(fromX + i % size, fromZ + i / size);
            if (y == DriftField.UNKNOWN) continue;
            low = Math.min(low, y);
            high = Math.max(high, y);
        }
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < size * size; i++) {
            int x = fromX + i % size;
            int z = fromZ + i / size;
            int y = field.surface(x, z);
            if (y == DriftField.UNKNOWN) continue;
            int west = field.surface(x - 1, z);
            double slope = west == DriftField.UNKNOWN ? 0 : Math.clamp(y - west, -2, 2);
            double light = (0.45 + 0.4 * (y - low) / Math.max(1, high - low)) * (1 + 0.15 * slope);
            int color = field.isLoose(x, z) ? 0xFFDC82 : !level.getFluidState(new BlockPos(x, y - 1, z)).isEmpty() ? 0x4678FF
                    : field.ground(x, z) == DriftField.Ground.EDGE ? 0x78BE5A : 0xBEB4AA;
            image.setRGB(i % size, i / size, shade(color >> 16, light) << 16 | shade(color >> 8, light) << 8 | shade(color, light));
        }
        Path file = source.getServer().getWorldPath(LevelResource.ROOT).resolve(Aeolian.MOD_ID)
                .resolve("heightmap_" + level.getGameTime() + ".png").toAbsolutePath().normalize();
        try {
            Files.createDirectories(file.getParent());
            ImageIO.write(image, "png", file.toFile());
        } catch (IOException e) {
            source.sendFailure(Component.literal("Could not write " + file + ": " + e.getMessage()));
            return 0;
        }
        return say(source, "Surface from y %d to %d, saved to %s", low - 1, high - 1, file);
    }

    private static int shade(int channel, double light) {
        return Math.clamp((int) ((channel & 255) * light), 0, 255);
    }
}
