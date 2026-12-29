package dev.aeolian.core;

import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.seasons.Seasons;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/** The only source of temperature. Snow, ice, leaves, crops and players all read this. Water freezes at 0. */
public final class Climate {
    /** Degrees Celsius, split by cause so /aeolian debug temperature can explain itself. */
    public record Temperature(double biome, double season, double altitude, double timeOfDay) {
        public double total() {
            return biome + season + altitude + timeOfDay;
        }
    }

    private static final int HIGHEST = 257;

    private Climate() {}

    public static Temperature temperature(ServerLevel level, BlockPos pos) {
        return temperature(level, pos, WorldState.get(level.getServer()).calendarDay());
    }

    /** @param calendarDay see {@link WorldState#calendarDay()} */
    public static Temperature temperature(Level level, BlockPos pos, double calendarDay) {
        double biome = biome(level.getBiome(pos).value().getBaseTemperature());
        if (!AeolianConfig.simulates(level)) return new Temperature(biome, 0, 0, 0);
        return new Temperature(biome, season(calendarDay), altitude(pos.getY(), level.getSeaLevel()), timeOfDay(calendarDay));
    }

    /** What the hour adds: warm at noon, cold at midnight. */
    public static double timeOfDay(double calendarDay) {
        return AeolianConfig.preset().dayNight.get() * Math.sin(2 * Math.PI * calendarDay);
    }

    /** Turns the game's rain into snow and back, by the temperature right now. Works for clients too. Deserts stay dry. */
    public static Biome.Precipitation precipitation(Level level, BlockPos pos, Biome.Precipitation usual) {
        if (usual == Biome.Precipitation.NONE || !AeolianConfig.enabled(Part.SNOW) || !AeolianConfig.simulates(level)) return usual;
        Double day = level instanceof ServerLevel server ? (Double) WorldState.get(server.getServer()).calendarDay() : Seasons.calendarDay(level);
        if (day == null) return usual;
        return temperature(level, pos, day).total() < 0 ? Biome.Precipitation.SNOW : Biome.Precipitation.RAIN;
    }

    /** What the season adds, the same everywhere. */
    public static double season(double calendarDay) {
        if (!AeolianConfig.enabled(Part.SEASONS)) return 0;
        AeolianConfig.Preset preset = AeolianConfig.preset();
        return Season.blend(calendarDay, AeolianConfig.DAYS_PER_SEASON.get(), preset.spring.get(), preset.summer.get(), preset.autumn.get(), preset.winter.get());
    }

    /** How much of this time is warmer than this, by season and place alone. For what goes on while nobody is there. */
    public static double daysAbove(ServerLevel level, BlockPos pos, double from, double to, double degrees) {
        double place = place(level, level.getBiome(pos).value(), pos.getY());
        int steps = (int) Math.ceil(to - from);
        double days = 0;
        for (int i = 0; i < steps; i++) if (place + season(from + (to - from) * i / steps) >= degrees) days += (to - from) / steps;
        return days;
    }

    /** How dry the ground is here, from 0 to 1. */
    public static double dryness(ServerLevel level, BlockPos pos) {
        if (!AeolianConfig.simulates(level)) return 0;
        WorldState state = WorldState.get(level.getServer());
        Biome biome = level.getBiome(pos).value();
        return dryness(state.drought(), state.calendarDay(), place(level, biome, pos.getY()), biome.hasPrecipitation() ? 1 : 0);
    }

    /**
     * The same for clients.
     *
     * @param drought see {@link WorldState#drought()}
     * @param rainy   0 in a biome where it never rains, 1 elsewhere, in between at a border
     */
    public static double dryness(double drought, double calendarDay, double place, double rainy) {
        if (!AeolianConfig.enabled(Part.SEASONS)) return 0;
        AeolianConfig.Preset preset = AeolianConfig.preset();
        double heat = Math.clamp((place + preset.summer.get()) / preset.droughtHeat.get(), 0, 1);
        return heat * (rainy * drought + (1 - rainy) * Drought.withoutRain(calendarDay, AeolianConfig.DAYS_PER_SEASON.get()));
    }

    /** The part that never changes: biome and altitude. With {@link #season} it gives the average of a day. */
    public static double place(ServerLevel level, Biome biome, int y) {
        return place(biome.getBaseTemperature(), y, level.getSeaLevel());
    }

    /** The same for clients, which only know a blend of the biomes around. */
    public static double place(double biomeTemperature, int y, int seaLevel) {
        return biome(biomeTemperature) + altitude(y, seaLevel);
    }

    /** Vanilla biomes run from about -0.7 to 2 and switch from rain to snow at 0.15. This puts that point at 0 degrees and plains at 16. */
    private static double biome(double vanilla) {
        return (vanilla - 0.15) * 25;
    }

    /** Up to the height of the game's own worlds. Mods with higher mountains give them cold enough biomes. */
    private static double altitude(int y, int seaLevel) {
        return -Math.clamp(y - seaLevel, 0, HIGHEST) * AeolianConfig.preset().coolingPer100Blocks.get() / 100;
    }
}
