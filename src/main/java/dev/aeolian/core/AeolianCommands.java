package dev.aeolian.core;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.aeolian.Aeolian;
import dev.aeolian.seasons.Leaves;
import dev.aeolian.snow.Snow;
import dev.aeolian.wind.Dunes;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class AeolianCommands {
    private static final int SIMULATE_CHUNKS = 16;
    private static final int SIMULATE_LEAF_CHUNKS = 6;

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
                .then(literal("markbuilt").requires(operator).then(argument("from", BlockPosArgument.blockPos()).then(argument("to", BlockPosArgument.blockPos())
                        .executes(c -> markBuilt(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "from"), BlockPosArgument.getLoadedBlockPos(c, "to"))))))
                .then(literal("perf").requires(operator).executes(c -> showPerf(c.getSource()))));
    }

    static int say(CommandSourceStack source, String format, Object... args) {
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
}
