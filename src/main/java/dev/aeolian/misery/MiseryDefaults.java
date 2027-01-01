package dev.aeolian.misery;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Defines the settings like any builder, but gives those of the preset "misery" the harsher defaults below. */
public final class MiseryDefaults extends ModConfigSpec.Builder {
    public static final String NAME = "misery";

    private static final Map<String, Object> HARSHER = Map.ofEntries(
            // Colder winters, hotter summers, and nights that need a fire.
            Map.entry("temperature.spring", -2.0),
            Map.entry("temperature.summer", 14.0),
            Map.entry("temperature.autumn", -3.0),
            Map.entry("temperature.winter", -28.0),
            Map.entry("temperature.dayNight", 7.0),
            Map.entry("temperature.coolingPer100Blocks", 10.0),
            Map.entry("cold.coldBelow", 5.0),
            Map.entry("cold.minutesAt10Below", 3.0),
            Map.entry("cold.warmUpSeconds", 40.0),
            Map.entry("cold.damageSeconds", 3),
            Map.entry("cold.perClothing", 3.0),
            Map.entry("cold.shelter", 10.0),
            Map.entry("cold.wet", 14.0),
            Map.entry("cold.fireReach", 3),
            Map.entry("blizzard.wind", 0.6),
            Map.entry("blizzard.hunger", 2.5),
            Map.entry("blizzard.cold", 2.5),
            // Snow, ice and water
            Map.entry("snow.layersPerDay", 18.0),
            Map.entry("avalanches.layers", 8),
            Map.entry("avalanches.snowballChance", 0.8),
            Map.entry("avalanches.sprintChance", 0.5),
            Map.entry("avalanches.warningSeconds", 1.2),
            Map.entry("roofs.reach", 2),
            Map.entry("roofs.creakAt", 4),
            Map.entry("roofs.breakAt", 6),
            Map.entry("roofs.warningSeconds", 3.0),
            Map.entry("ice.frostPerStep", 12.0),
            Map.entry("ice.crackSeconds", 0.35),
            Map.entry("puddles.drownPerHour", 0.2),
            Map.entry("mud.days", 0.5),
            Map.entry("wetWood.days", 1.0),
            Map.entry("wetWood.soakSeconds", 15),
            // Fire and drought
            Map.entry("drought.days", 7.0),
            Map.entry("wildfire.dryness", 0.35),
            Map.entry("wildfire.spread", 0.2),
            Map.entry("wildfire.largest", 4000),
            Map.entry("wildfire.minutes", 20.0),
            Map.entry("wildfire.lightningPerDay", 0.25),
            Map.entry("fire.drillSeconds", 8),
            Map.entry("fire.campfireStartSeconds", 120),
            Map.entry("fire.fuelFactor", 5.0),
            Map.entry("fire.maxFuelSeconds", 900),
            Map.entry("fire.heatSeconds", 120),
            Map.entry("fire.rubblePerRock", 1),
            Map.entry("fire.copperPerOre", 1),
            Map.entry("fire.meltSeconds", 40),
            Map.entry("fire.charSeconds", 600),
            // Less from everything
            Map.entry("gathering.sticksFromLeaves", 0.1),
            Map.entry("gathering.flintFromGravel", 0.12),
            Map.entry("gathering.fibreFromPlants", 0.35),
            Map.entry("gathering.bladesPerFlint", 1),
            Map.entry("gathering.punchDamage", 2.0),
            Map.entry("gathering.luckyFinds", false),
            Map.entry("gathering.villageFinds", false),
            Map.entry("felling.treeDamage", 20.0),
            Map.entry("iron.crumbsPerOre", 1),
            Map.entry("iron.softenSeconds", 80),
            Map.entry("iron.glowSeconds", 20),
            Map.entry("iron.hammerHits", 10),
            // Steel: more wind, for longer, half the time for quenching, and nothing is left of a mistake.
            Map.entry("steel.draughtNeeded", 0.8),
            Map.entry("steel.firingMinutes", 12),
            Map.entry("steel.quenchTo", 15),
            Map.entry("steel.crackNuggets", 0),
            Map.entry("steel.ruinedIsLost", true),
            Map.entry("food.rawDays", 1),
            Map.entry("food.cookedDays", 4),
            Map.entry("food.cropDays", 12),
            Map.entry("food.coolFactor", 0.35),
            Map.entry("food.dryDays", 3.0),
            Map.entry("food.smokeDays", 1.0),
            Map.entry("animals.carcassDays", 1.0),
            Map.entry("animals.cuts", 8),
            Map.entry("animals.meat", 4),
            Map.entry("animals.hides", 1),
            Map.entry("animals.knifeShare", 0.3),
            Map.entry("animals.hookBreakChance", 0.5),
            Map.entry("animals.wolfReach", 64),
            Map.entry("animals.wolfMealSeconds", 20),
            Map.entry("armour.sinkWeight", 2.0),
            // Below ground
            Map.entry("caves.reach", 3),
            Map.entry("caves.beamLength", 6),
            Map.entry("caves.chance", 0.5),
            Map.entry("caves.chancePerBlock", 0.15),
            Map.entry("caves.chancePerDepth", 0.008),
            Map.entry("caves.warningSeconds", 1.0),
            Map.entry("caves.smallest", 40),
            Map.entry("caves.largest", 400),
            Map.entry("caves.damagePerBlock", 5.0),
            Map.entry("caves.mostDamage", 40),
            Map.entry("badAir.below", 30),
            Map.entry("badAir.freshSpace", 900),
            Map.entry("badAir.reach", 28),
            Map.entry("badAir.minutes", 1.0),
            Map.entry("badAir.recoverSeconds", 40.0),
            Map.entry("badAir.damageSeconds", 2),
            // Water
            Map.entry("thirst.daysPerWaterBar", 1.0),
            Map.entry("thirst.damageSeconds", 3),
            Map.entry("thirst.waterPerDrink", 5),
            Map.entry("thirst.waterFromFood", 1),
            Map.entry("thirst.illnessChance", 0.75),
            Map.entry("thirst.illnessSeconds", 180),
            Map.entry("thirst.illnessDrain", 6.0),
            Map.entry("thirst.boilSeconds", 60),
            Map.entry("hardship.smoke.space", 400));

    private final List<String> path = new ArrayList<>();
    private final Set<String> used = new HashSet<>();

    @SuppressWarnings("unchecked")
    private <T> T harsher(String name, T usual) {
        if (path.size() < 2 || !path.get(1).equals(NAME)) return usual;
        String key = String.join(".", path.subList(2, path.size())) + "." + name;
        Object value = HARSHER.get(key);
        if (value == null) return usual;
        used.add(key);
        return (T) value;
    }

    /** Nobody would notice a typo in the list above. */
    public void checkAllUsed() {
        Set<String> unknown = new HashSet<>(HARSHER.keySet());
        unknown.removeAll(used);
        if (!unknown.isEmpty()) throw new IllegalStateException("No such settings: " + unknown);
    }

    @Override
    public ModConfigSpec.DoubleValue defineInRange(String name, double usual, double min, double max) {
        return super.defineInRange(name, (double) harsher(name, usual), min, max);
    }

    @Override
    public ModConfigSpec.IntValue defineInRange(String name, int usual, int min, int max) {
        return super.defineInRange(name, (int) harsher(name, usual), min, max);
    }

    @Override
    public ModConfigSpec.BooleanValue define(String name, boolean usual) {
        return super.define(name, (boolean) harsher(name, usual));
    }

    // push(String) and pop() go through these two.
    @Override
    public MiseryDefaults push(List<String> names) {
        path.addAll(names);
        super.push(names);
        return this;
    }

    @Override
    public MiseryDefaults pop(int count) {
        for (int i = 0; i < count; i++) path.removeLast();
        super.pop(count);
        return this;
    }
}
