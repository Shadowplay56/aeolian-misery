package dev.aeolian.core;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import dev.aeolian.misery.Hardship;
import dev.aeolian.misery.MiseryDefaults;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.ModConfigSpec;

/** The one server config. Every balance number belongs in a {@link Preset}, never in code. */
public final class AeolianConfig {
    /** The independent parts of the mod. Each can be switched off, and the others must cope with that. */
    public enum Part {
        WIND, SEASONS, SNOW, FIRE, WATER, EARLYGAME, STEEL, ANIMALS, CAVES, BODY, FOOD,
        // Only in Misery, see docs/MISERY.md.
        DARKNESS, WOUNDS, BURDEN, FATIGUE, HUNGER, HEAT, MONSTERS, FARMING, DEATH, IMAGINATION
    }

    /** One difficulty. A harsher one is a second instance with other defaults. */
    public static final class Preset {
        /** The numbers of the rules that only Misery has. */
        public final Hardship hardship;
        public final ModConfigSpec.DoubleValue spring;
        public final ModConfigSpec.DoubleValue summer;
        public final ModConfigSpec.DoubleValue autumn;
        public final ModConfigSpec.DoubleValue winter;
        public final ModConfigSpec.DoubleValue dayNight;
        public final ModConfigSpec.DoubleValue coolingPer100Blocks;
        public final ModConfigSpec.DoubleValue leavesTurn;
        public final ModConfigSpec.DoubleValue leavesFall;
        public final ModConfigSpec.DoubleValue leavesGone;
        public final ModConfigSpec.DoubleValue leavesBud;
        public final ModConfigSpec.DoubleValue leavesOut;
        public final ModConfigSpec.DoubleValue pilePerLeaf;
        public final ModConfigSpec.DoubleValue pileHalfLife;
        public final ModConfigSpec.DoubleValue plantsGrow;
        public final ModConfigSpec.IntValue heatReach;
        public final ModConfigSpec.DoubleValue snowPerDay;
        public final ModConfigSpec.DoubleValue snowyShare;
        public final ModConfigSpec.DoubleValue snowSettleDays;
        public final ModConfigSpec.DoubleValue snowMelt;
        public final ModConfigSpec.IntValue snowLight;
        public final ModConfigSpec.IntValue packedLayers;
        public final ModConfigSpec.DoubleValue shadeMelt;
        public final ModConfigSpec.IntValue avalancheLayers;
        public final ModConfigSpec.DoubleValue avalancheSeconds;
        public final ModConfigSpec.DoubleValue snowballRelease;
        public final ModConfigSpec.DoubleValue sprintRelease;
        public final ModConfigSpec.IntValue avalancheRunOut;
        public final ModConfigSpec.IntValue avalancheSlab;
        public final ModConfigSpec.IntValue avalancheLargest;
        public final ModConfigSpec.DoubleValue rainWater;
        public final ModConfigSpec.DoubleValue meltWater;
        public final ModConfigSpec.DoubleValue soak;
        public final ModConfigSpec.DoubleValue evaporation;
        public final ModConfigSpec.DoubleValue deepWater;
        public final ModConfigSpec.DoubleValue drowning;
        public final ModConfigSpec.IntValue roofReach;
        public final ModConfigSpec.IntValue roofCreak;
        public final ModConfigSpec.IntValue roofBreak;
        public final ModConfigSpec.DoubleValue roofSeconds;
        public final ModConfigSpec.IntValue roofShed;
        public final ModConfigSpec.DoubleValue iceFrost;
        public final ModConfigSpec.DoubleValue iceShoreLead;
        public final ModConfigSpec.IntValue iceReach;
        public final ModConfigSpec.DoubleValue iceThaw;
        public final ModConfigSpec.DoubleValue iceBreakSeconds;
        public final ModConfigSpec.DoubleValue blizzardWind;
        public final ModConfigSpec.DoubleValue blizzardHunger;
        public final ModConfigSpec.DoubleValue blizzardCold;
        public final ModConfigSpec.DoubleValue coldStart;
        public final ModConfigSpec.DoubleValue coldMinutes;
        public final ModConfigSpec.DoubleValue warmUpSeconds;
        public final ModConfigSpec.DoubleValue coldDamage;
        public final ModConfigSpec.IntValue coldDamageSeconds;
        public final ModConfigSpec.DoubleValue clothingWarmth;
        public final ModConfigSpec.DoubleValue liningWarmth;
        public final ModConfigSpec.DoubleValue shelterWarmth;
        public final ModConfigSpec.DoubleValue wetCold;
        public final ModConfigSpec.IntValue fireReach;
        public final ModConfigSpec.IntValue rawDays;
        public final ModConfigSpec.IntValue cookedDays;
        public final ModConfigSpec.IntValue cropDays;
        public final ModConfigSpec.DoubleValue coolBelow;
        public final ModConfigSpec.DoubleValue coolFactor;
        public final ModConfigSpec.IntValue cellarSides;
        public final ModConfigSpec.DoubleValue droughtDays;
        public final ModConfigSpec.DoubleValue droughtRain;
        public final ModConfigSpec.DoubleValue droughtHeat;
        public final ModConfigSpec.IntValue pondSize;
        public final ModConfigSpec.IntValue pondLayers;
        public final ModConfigSpec.DoubleValue mudDays;
        public final ModConfigSpec.DoubleValue mudWarns;
        public final ModConfigSpec.DoubleValue mudDries;
        public final ModConfigSpec.DoubleValue woodDryDays;
        public final ModConfigSpec.IntValue woodSoakSeconds;
        public final ModConfigSpec.DoubleValue woodAtFire;
        public final ModConfigSpec.DoubleValue wildfireDryness;
        public final ModConfigSpec.DoubleValue wildfireSpread;
        public final ModConfigSpec.DoubleValue wildfireWind;
        public final ModConfigSpec.DoubleValue wildfireBurnOut;
        public final ModConfigSpec.IntValue wildfireBlocks;
        public final ModConfigSpec.DoubleValue wildfireMinutes;
        public final ModConfigSpec.DoubleValue lightningPerDay;
        public final ModConfigSpec.DoubleValue burntGrowth;
        public final ModConfigSpec.DoubleValue dryDays;
        public final ModConfigSpec.DoubleValue dryAbove;
        public final ModConfigSpec.DoubleValue smokeDays;
        public final ModConfigSpec.IntValue villagerSnowLayers;
        public final ModConfigSpec.IntValue villagerDigSeconds;
        public final ModConfigSpec.DoubleValue bushesPerChunk;
        public final ModConfigSpec.DoubleValue cactiPerChunk;
        public final ModConfigSpec.DoubleValue badlandsBushesPerChunk;
        public final ModConfigSpec.DoubleValue badlandsCactiPerChunk;
        public final ModConfigSpec.IntValue plantStillDays;
        public final ModConfigSpec.IntValue plantRegrowDays;
        public final ModConfigSpec.DoubleValue sticksFromLeaves;
        public final ModConfigSpec.DoubleValue flintFromGravel;
        public final ModConfigSpec.DoubleValue fibreFromPlants;
        public final ModConfigSpec.IntValue bladesPerFlint;
        public final ModConfigSpec.DoubleValue punchDamage;
        public final ModConfigSpec.BooleanValue luckyFinds;
        public final ModConfigSpec.BooleanValue villageFinds;
        public final ModConfigSpec.IntValue deadTreeSpacing;
        public final ModConfigSpec.IntValue maxTreeLogs;
        public final ModConfigSpec.DoubleValue treeDamage;
        public final ModConfigSpec.IntValue drillSeconds;
        public final ModConfigSpec.IntValue campfireStartSeconds;
        public final ModConfigSpec.DoubleValue fuelFactor;
        public final ModConfigSpec.IntValue maxFuelSeconds;
        public final ModConfigSpec.IntValue heatSeconds;
        public final ModConfigSpec.IntValue rubblePerRock;
        public final ModConfigSpec.IntValue copperPerOre;
        public final ModConfigSpec.IntValue meltSeconds;
        public final ModConfigSpec.IntValue copperPerHead;
        public final ModConfigSpec.IntValue charSeconds;
        public final ModConfigSpec.IntValue crumbsPerOre;
        public final ModConfigSpec.IntValue softenSeconds;
        public final ModConfigSpec.IntValue glowSeconds;
        public final ModConfigSpec.IntValue hammerHits;
        public final ModConfigSpec.DoubleValue draughtNeeded;
        public final ModConfigSpec.DoubleValue hillPerBlock;
        public final ModConfigSpec.DoubleValue hillMost;
        public final ModConfigSpec.IntValue draughtOpening;
        public final ModConfigSpec.IntValue draughtClear;
        public final ModConfigSpec.IntValue hillReach;
        public final ModConfigSpec.IntValue firingMinutes;
        public final ModConfigSpec.IntValue lullSeconds;
        public final ModConfigSpec.IntValue fuelSeconds;
        public final ModConfigSpec.IntValue steelPerBatch;
        public final ModConfigSpec.IntValue steelHits;
        public final ModConfigSpec.IntValue steelGlowSeconds;
        public final ModConfigSpec.IntValue quenchFrom;
        public final ModConfigSpec.IntValue quenchTo;
        public final ModConfigSpec.IntValue crackNuggets;
        public final ModConfigSpec.BooleanValue ruinedIsLost;
        public final ModConfigSpec.DoubleValue carcassDays;
        public final ModConfigSpec.IntValue carcassCuts;
        public final ModConfigSpec.IntValue carcassMeat;
        public final ModConfigSpec.IntValue carcassHides;
        public final ModConfigSpec.IntValue carcassBones;
        public final ModConfigSpec.DoubleValue knifeShare;
        public final ModConfigSpec.DoubleValue carrySpeed;
        public final ModConfigSpec.DoubleValue dragSpeed;
        public final ModConfigSpec.DoubleValue hookBreakChance;
        public final ModConfigSpec.IntValue wolfReach;
        public final ModConfigSpec.IntValue wolfMealSeconds;
        public final ModConfigSpec.IntValue waterskinDrinks;
        public final ModConfigSpec.IntValue spinSeconds;
        public final ModConfigSpec.DoubleValue sinkWeight;
        public final ModConfigSpec.DoubleValue sinkPull;
        public final ModConfigSpec.IntValue supportReach;
        public final ModConfigSpec.IntValue supportWall;
        public final ModConfigSpec.IntValue beamSpan;
        public final ModConfigSpec.DoubleValue collapseChance;
        public final ModConfigSpec.DoubleValue collapsePerSpan;
        public final ModConfigSpec.DoubleValue collapsePerDepth;
        public final ModConfigSpec.DoubleValue collapseSeconds;
        public final ModConfigSpec.IntValue collapseLocal;
        public final ModConfigSpec.IntValue collapseLargest;
        public final ModConfigSpec.DoubleValue collapseDamage;
        public final ModConfigSpec.IntValue collapseMostDamage;
        public final ModConfigSpec.IntValue airBelow;
        public final ModConfigSpec.IntValue airSpace;
        public final ModConfigSpec.IntValue airReach;
        public final ModConfigSpec.DoubleValue airMinutes;
        public final ModConfigSpec.DoubleValue airRecoverSeconds;
        public final ModConfigSpec.DoubleValue airBird;
        public final ModConfigSpec.DoubleValue airDims;
        public final ModConfigSpec.DoubleValue airSlows;
        public final ModConfigSpec.DoubleValue airSpeed;
        public final ModConfigSpec.DoubleValue airDamage;
        public final ModConfigSpec.IntValue airDamageSeconds;
        public final ModConfigSpec.IntValue birdSeconds;
        public final ModConfigSpec.IntValue candleSeconds;
        public final ModConfigSpec.IntValue coverSeconds;
        public final ModConfigSpec.IntValue maxCharcoalLogs;
        public final ModConfigSpec.IntValue charcoalPerLog;
        public final ModConfigSpec.DoubleValue daysPerWaterBar;
        public final ModConfigSpec.DoubleValue heatStart;
        public final ModConfigSpec.DoubleValue drainPerDegree;
        public final ModConfigSpec.DoubleValue thirstDamage;
        public final ModConfigSpec.IntValue thirstDamageSeconds;
        public final ModConfigSpec.IntValue waterPerDrink;
        public final ModConfigSpec.IntValue waterFromFood;
        public final ModConfigSpec.DoubleValue illnessChance;
        public final ModConfigSpec.IntValue illnessSeconds;
        public final ModConfigSpec.DoubleValue illnessDrain;
        public final ModConfigSpec.IntValue boilSeconds;

        private Preset(ModConfigSpec.Builder builder, String name) {
            builder.push(name);
            builder.comment("Degrees Celsius added in the middle of each season; in between, the value changes smoothly.").push("temperature");
            spring = builder.defineInRange("spring", 0.0, -100, 100);
            summer = builder.defineInRange("summer", 10.0, -100, 100);
            autumn = builder.defineInRange("autumn", 0.0, -100, 100);
            winter = builder.defineInRange("winter", -24.0, -100, 100);
            dayNight = builder.comment("Noon is this much warmer than the day's average, midnight this much colder.").defineInRange("dayNight", 4.0, 0, 50);
            coolingPer100Blocks = builder.comment("Every 100 blocks above sea level are this much colder.").defineInRange("coolingPer100Blocks", 8.0, 0, 100);
            builder.pop();
            builder.comment("Leaves follow the average temperature of a day, in degrees Celsius. Trees in cold places are used to it and do everything at lower temperatures.").push("leaves");
            leavesTurn = builder.comment("In autumn they change colour below this,").defineInRange("turnBelow", 15.0, -100, 100);
            leavesFall = builder.comment("start to fall below this,").defineInRange("fallBelow", 9.0, -100, 100);
            leavesGone = builder.comment("and are all gone at this.").defineInRange("goneAt", 3.0, -100, 100);
            leavesBud = builder.comment("In spring the first come out above this,").defineInRange("budAbove", 1.0, -100, 100);
            leavesOut = builder.comment("and all are out at this.").defineInRange("outAt", 6.0, -100, 100);
            pilePerLeaf = builder.comment("Chance that a fallen leaf block leaves one layer of leaves on the ground.").defineInRange("pilePerLeaf", 0.5, 0, 1);
            pileHalfLife = builder.comment("Days above freezing until half of the fallen leaves have rotted.").defineInRange("pileHalfLife", 20.0, 0.01, 10000);
            builder.pop();
            builder.push("growth");
            plantsGrow = builder.comment("Crops and saplings don't grow below this many degrees Celsius, except in a greenhouse: below glass and near something warm.").defineInRange("growAbove", 5.0, -100, 100);
            heatReach = builder.comment("Something warm heats the plants this many blocks around it.").defineInRange("heatReach", 5, 0, 16);
            builder.pop();
            builder.comment("Snow comes in layers, eight to a block.").push("snow");
            snowPerDay = builder.comment("Layers that fall during a whole day of snowfall.").defineInRange("layersPerDay", 12.0, 0, 1000);
            snowyShare = builder.comment("While nobody is near, it is taken to snow for this part of the time that it freezes.").defineInRange("awayShare", 0.1, 0, 1);
            snowSettleDays = builder.comment("Snow packs down to about a third within this many days, so it never grows without end.").defineInRange("settleDays", 12.0, 0.1, 10000);
            snowMelt = builder.comment("Layers that melt per day and degree above freezing.").defineInRange("meltPerDegree", 2.0, 0, 1000);
            shadeMelt = builder.comment("This is for snow in full sun. Where neither the morning, the noon nor the evening sun gets to, it melts at this part of the speed.").defineInRange("shadeMelt", 0.25, 0, 1);
            snowLight = builder.comment("Lamps and fires keep snow away where they give at least this much light. A torch has 14, one less with each block.").defineInRange("freeAtLight", 10, 1, 16);
            packedLayers = builder.comment("The lowest layers are packed hard. The wind only takes what lies above them.").defineInRange("packedLayers", 3, 0, 32);
            builder.pop();
            builder.comment("Deep snow on steep slopes can come loose.").push("avalanches");
            avalancheLayers = builder.comment("Layers it takes. An explosion near them always sets them off.").defineInRange("layers", 10, 4, 32);
            snowballRelease = builder.comment("Chance that a snowball sets them off,").defineInRange("snowballChance", 0.5, 0, 1);
            sprintRelease = builder.comment("and somebody sprinting there, per second.").defineInRange("sprintChance", 0.25, 0, 1);
            avalancheSeconds = builder.comment("Seconds from the crack until the snow moves.").defineInRange("warningSeconds", 2.0, 0, 60);
            avalancheRunOut = builder.comment("It runs on over flat ground for this many blocks at most.").defineInRange("runOut", 16, 0, 64);
            avalancheSlab = builder.comment("Columns of snow that come loose at most,").defineInRange("largestSlab", 600, 1, 2000);
            avalancheLargest = builder.comment("and columns it runs over at most. Then it stops wherever it is.").defineInRange("largest", 12000, 1, 20000);
            builder.pop();
            builder.push("roofs");
            roofReach = builder.comment("A flat roof carries any amount of snow up to this many blocks from a wall or post.").defineInRange("reach", 3, 0, 16);
            roofCreak = builder.comment("Farther away it creaks from this many layers on").defineInRange("creakAt", 6, 1, 32);
            roofBreak = builder.comment("and breaks at this many,").defineInRange("breakAt", 8, 1, 32);
            roofSeconds = builder.comment("this many seconds after a loud warning.").defineInRange("warningSeconds", 4.0, 0, 3600);
            roofShed = builder.comment("Stairs and slabs let snow slide off in portions of this many layers.").defineInRange("shedLayers", 3, 1, 32);
            builder.pop();
            builder.comment("Ice has a thickness from 1 to 4. 1 breaks when someone runs or jumps on it, 2 breaks under riders and boats, 3 carries everything.").push("ice");
            iceFrost = builder.comment("One more step of thickness for this many degrees of frost, added up over the days.").defineInRange("frostPerStep", 8.0, 0.1, 1000);
            iceShoreLead = builder.comment("Each block away from the shore needs this much more frost.").defineInRange("frostPerBlock", 2.0, 0, 1000);
            iceReach = builder.comment("Farther from the shore than this, only seas that are cold all year freeze.").defineInRange("reach", 12, 1, 32);
            iceThaw = builder.comment("Warm days undo the frost this many times faster.").defineInRange("thawFactor", 4.0, 0.01, 100);
            iceBreakSeconds = builder.comment("Seconds from the first crack until thin ice gives way.").defineInRange("crackSeconds", 0.5, 0.05, 60);
            builder.pop();
            builder.comment("A snowfall in strong wind is a blizzard.").push("blizzard");
            blizzardWind = builder.comment("From this strength of the wind on, 0 to 1.").defineInRange("wind", 0.75, 0, 1);
            blizzardHunger = builder.comment("Out in a blizzard you get hungry this many times faster,").defineInRange("hunger", 2.0, 1, 100);
            blizzardCold = builder.comment("and cold and its damage come this many times faster.").defineInRange("cold", 2.0, 1, 100);
            builder.pop();
            builder.comment("How players feel the cold, in degrees Celsius.").push("cold");
            coldStart = builder.comment("Without warm clothing you cool down below this.").defineInRange("coldBelow", -5.0, -100, 100);
            coldMinutes = builder.comment("Minutes until you freeze when it is 10 degrees colder than that. Twice the difference, half the time.").defineInRange("minutesAt10Below", 5.0, 0.01, 1000);
            warmUpSeconds = builder.comment("Seconds to warm up again completely beside a fire. It takes three times as long where it is just warm enough.").defineInRange("warmUpSeconds", 20.0, 0.1, 3600);
            coldDamage = builder.comment("Damage each time when you are frozen.").defineInRange("damage", 1.0, 0, 100);
            coldDamageSeconds = builder.defineInRange("damageSeconds", 4, 1, 3600);
            clothingWarmth = builder.comment("Degrees that each piece of warm clothing keeps out,").defineInRange("perClothing", 4.0, 0, 100);
            liningWarmth = builder.comment("and how many more if it is lined with wool.").defineInRange("perLining", 3.0, 0, 100);
            shelterWarmth = builder.comment("Degrees it is warmer where no daylight gets in. Open walls and doors count for less.").defineInRange("shelter", 15.0, 0, 100);
            wetCold = builder.comment("Degrees it feels colder in water or rain.").defineInRange("wet", 10.0, 0, 100);
            fireReach = builder.comment("A fire, lit furnace or lava keeps you warm this many blocks around it.").defineInRange("fireReach", 4, 0, 16);
            builder.pop();
            builder.comment("Rain and melted snow run downhill and stand in hollows. Amounts are in eighths of a block, but nothing of it is ever a water source.").push("puddles");
            rainWater = builder.comment("Rain during a whole day.").defineInRange("rainPerDay", 10.0, 0, 1000);
            meltWater = builder.comment("Water from each layer of snow that melts.").defineInRange("perSnowLayer", 2.0, 0, 8);
            soak = builder.comment("Soil takes in this much per day,").defineInRange("soakPerDay", 7.0, 0, 1000);
            evaporation = builder.comment("and this much more dries up everywhere per degree above freezing, unless it rains.").defineInRange("dryPerDegree", 0.2, 0, 100);
            deepWater = builder.comment("From here on, paths turn to mud and crops drown.").defineInRange("deep", 4.0, 0, 100);
            drowning = builder.comment("Share of the crops in deep water that is lost per hour of the game (50 seconds).").defineInRange("drownPerHour", 0.1, 0, 1);
            builder.pop();
            builder.comment("Warm days without rain dry out the land. Grass turns yellow, ponds shrink, and fires can spread. Where it never rains, only the calendar counts.").push("drought");
            droughtDays = builder.comment("Days of midsummer without rain until everything is dry.").defineInRange("days", 10.0, 0.1, 1000);
            droughtRain = builder.comment("A day of rain makes up for this many dry days.").defineInRange("rain", 3.0, 0, 1000);
            droughtHeat = builder.comment("Places that are colder than this in summer, in degrees Celsius, don't get completely dry.").defineInRange("heat", 25.0, 0.1, 100);
            builder.pop();
            builder.comment("Natural ponds below the open sky dry up from the top and fill up again. Water that somebody poured stays.").push("ponds");
            pondSize = builder.comment("Larger ones than this many blocks of surface never dry up.").defineInRange("largest", 60, 0, 1000);
            pondLayers = builder.comment("Layers of water that are gone when it is completely dry.").defineInRange("layers", 4, 0, 64);
            builder.pop();
            builder.comment("Dirt that a player placed goes soft where rain hits its top or its sides. Natural ground never does.").push("mud");
            mudDays = builder.comment("Days of rain, all showers together, until it slumps.").defineInRange("days", 1.0, 0.01, 1000);
            mudWarns = builder.comment("It looks like mud from this part of that time on.").defineInRange("warnsAt", 0.5, 0, 1);
            mudDries = builder.comment("A dry day makes up for this many days of rain.").defineInRange("driesPerDay", 0.125, 0, 1000);
            builder.pop();
            builder.comment("Wood that is wet from rain doesn't burn.").push("wetWood");
            woodDryDays = builder.comment("Days until it is dry again.").defineInRange("days", 0.5, 0, 1000);
            woodSoakSeconds = builder.comment("Seconds until logs and planks that lie in the rain are wet.").defineInRange("soakSeconds", 30, 0, 3600);
            woodAtFire = builder.comment("How much faster it dries while you carry it near a fire.").defineInRange("fireFactor", 8.0, 1, 1000);
            builder.pop();
            builder.comment("Dry grass burns. The game rule fire_spread_radius_around_player counts for these fires too.").push("wildfire");
            wildfireDryness = builder.comment("How dry it must be, from 0 to 1.").defineInRange("dryness", 0.5, 0, 1);
            wildfireSpread = builder.comment("Chance per look, about every two seconds, that a fire jumps to the next block without wind when it is completely dry.").defineInRange("spread", 0.15, 0, 1);
            wildfireWind = builder.comment("How much the wind drives it. 0 is not at all.").defineInRange("wind", 3.0, 0, 20);
            wildfireBurnOut = builder.comment("Chance per look that the grass below has burned down.").defineInRange("burnOut", 0.33, 0.01, 1);
            wildfireBlocks = builder.comment("A fire goes out when this many blocks of grass have burned,").defineInRange("largest", 1500, 0, 100000);
            wildfireMinutes = builder.comment("or after this many minutes.").defineInRange("minutes", 10.0, 0, 1000);
            lightningPerDay = builder.comment("Lightning without rain, per day and player, when it is completely dry. It strikes dry grass near the player.").defineInRange("lightningPerDay", 0.08, 0, 1000);
            burntGrowth = builder.comment("How much faster crops and saplings grow on burnt ground, for one season.").defineInRange("growth", 3.0, 1, 100);
            builder.pop();
            builder.push("food");
            rawDays = builder.comment("Days until raw meat and fish spoil,").defineInRange("rawDays", 3, 1, 10000);
            cookedDays = builder.comment("cooked food, bread, pie, berries and melons,").defineInRange("cookedDays", 8, 1, 10000);
            cropDays = builder.comment("and roots and apples. Everything else keeps.").defineInRange("cropDays", 24, 1, 10000);
            coolBelow = builder.comment("Containers count as cool below this many degrees Celsius on average of a day, or when packed in snow under a roof.").defineInRange("coolBelow", 5.0, -100, 100);
            coolFactor = builder.comment("Food in cool containers ages at this speed.").defineInRange("coolFactor", 0.2, 0, 1);
            cellarSides = builder.comment("Sides of a container that must touch snow or ice.").defineInRange("cellarSides", 3, 1, 6);
            dryDays = builder.comment("Days food needs on a drying rack in dry weather,").defineInRange("dryDays", 1.5, 0.001, 1000);
            dryAbove = builder.comment("which must be at least this warm,").defineInRange("dryAbove", 5.0, -100, 100);
            smokeDays = builder.comment("and days it needs over a campfire in any weather.").defineInRange("smokeDays", 0.5, 0.001, 1000);
            builder.pop();
            builder.push("villages");
            villagerSnowLayers = builder.comment("Where villagers live, they clear snow from their village once it is this many layers deep.").defineInRange("clearSnowAt", 5, 1, 32);
            villagerDigSeconds = builder.comment("Seconds a villager needs to shovel one block of sand away from a blocked door.").defineInRange("digSeconds", 5, 1, 3600);
            builder.pop();
            builder.comment("Dead bushes and cacti come back on natural desert sand that lies still.").push("desertPlants");
            bushesPerChunk = builder.comment("They stop at about this many dead bushes per desert chunk. The defaults are what new land has.").defineInRange("bushesPerChunk", 1.3, 0, 64);
            cactiPerChunk = builder.defineInRange("cactiPerChunk", 0.2, 0, 64);
            badlandsBushesPerChunk = builder.defineInRange("badlandsBushesPerChunk", 11.7, 0, 64);
            badlandsCactiPerChunk = builder.defineInRange("badlandsCactiPerChunk", 0.06, 0, 64);
            plantStillDays = builder.comment("They only grow where the sand has not moved for this many days.").defineInRange("stillDays", 8, 0, 1000);
            plantRegrowDays = builder.comment("Days an empty chunk needs to regrow all of them.").defineInRange("regrowDays", 12, 1, 10000);
            builder.pop();

            builder.push("gathering");
            sticksFromLeaves = builder.comment("Chance of a stick from leaves broken by hand, on top of what they usually drop.").defineInRange("sticksFromLeaves", 0.2, 0, 1);
            flintFromGravel = builder.comment("Chance of flint from gravel dug without a shovel.").defineInRange("flintFromGravel", 0.3, 0, 1);
            fibreFromPlants = builder.comment("Chance of plant fibre from grass, ferns, vines and dead bushes cut with a knife.").defineInRange("fibreFromPlants", 0.6, 0, 1);
            bladesPerFlint = builder.defineInRange("bladesPerFlint", 2, 1, 64);
            punchDamage = builder.comment("Damage for punching a log without an axe. 1 is half a heart.").defineInRange("punchDamage", 1.0, 0, 100);
            luckyFinds = builder.comment("Loot chests and villagers may hand out things that skip steps, such as iron tools and diamonds.").define("luckyFinds", true);
            villageFinds = builder.comment("Blocks that came with a village or another structure may be taken and used even if they skip steps, such as planks, crafting tables and furnaces.").define("villageFinds", true);
            deadTreeSpacing = builder.comment("Deserts get one dead tree per square of this many chunks. Only for new land.").defineInRange("deadTreeSpacing", 7, 1, 64);
            builder.pop();

            builder.push("felling");
            maxTreeLogs = builder.comment("Trees with more logs than this don't fall. They are cut log by log.").defineInRange("maxTreeLogs", 400, 0, 4000);
            treeDamage = builder.comment("Damage of a falling trunk.").defineInRange("treeDamage", 10.0, 0, 1000);
            builder.pop();

            builder.push("fire");
            drillSeconds = builder.comment("Seconds of drilling to light a fire.").defineInRange("drillSeconds", 3, 1, 60);
            campfireStartSeconds = builder.comment("Seconds a new primitive campfire burns without more fuel.").defineInRange("campfireStartSeconds", 300, 0, 86400);
            fuelFactor = builder.comment("Fuel burns this many times longer than in a vanilla furnace: at 8, a log lasts 2 minutes and charcoal 11.").defineInRange("fuelFactor", 8.0, 0.1, 1000);
            maxFuelSeconds = builder.comment("A fire takes no more fuel once it lasts this long.").defineInRange("maxFuelSeconds", 1200, 1, 86400);
            heatSeconds = builder.comment("Seconds until rock beside a burning campfire is hot enough to crack.").defineInRange("heatSeconds", 60, 1, 86400);
            rubblePerRock = builder.defineInRange("rubblePerRock", 2, 0, 64);
            copperPerOre = builder.comment("Raw copper from one copper ore cracked by fire.").defineInRange("copperPerOre", 3, 0, 64);
            meltSeconds = builder.comment("Seconds to melt one raw copper in the primitive furnace.").defineInRange("meltSeconds", 20, 1, 3600);
            copperPerHead = builder.comment("Molten copper for one pickaxe head.").defineInRange("copperPerHead", 3, 1, 9);
            charSeconds = builder.comment("Average seconds until a covered log has turned into charcoal.").defineInRange("charSeconds", 300, 1, 86400);
            coverSeconds = builder.comment("Average seconds until a smouldering log that is open to the air has burned away.").defineInRange("coverSeconds", 20, 1, 3600);
            maxCharcoalLogs = builder.comment("Bigger stacks can't be lit, so nobody sets a log house on fire by accident.").defineInRange("maxCharcoalLogs", 64, 1, 1000);
            charcoalPerLog = builder.defineInRange("charcoalPerLog", 1, 0, 64);
            builder.pop();

            builder.push("iron");
            crumbsPerOre = builder.comment("Crumbs from iron ore broken with a copper pickaxe. Nine make a lump, a lump makes a wrought iron ingot.").defineInRange("crumbsPerOre", 3, 0, 64);
            softenSeconds = builder.comment("Seconds until a lump glows in the primitive furnace.").defineInRange("softenSeconds", 40, 1, 3600);
            glowSeconds = builder.comment("Seconds until it is cold again outside.").defineInRange("glowSeconds", 30, 1, 3600);
            hammerHits = builder.comment("Hits with the hammer, half a second each.").defineInRange("hammerHits", 6, 1, 100);
            builder.pop();

            builder.comment("The wind furnace turns iron into raw steel while the wind is strong enough.").push("steel");
            draughtNeeded = builder.comment("Strength of the wind, plus the bonus of a hill, that steel takes. Wind goes from 0 to 1.").defineInRange("draughtNeeded", 0.75, 0, 2);
            draughtOpening = builder.comment("Degrees the wind may be off the opening of the furnace.").defineInRange("draughtOpening", 70, 0, 180);
            draughtClear = builder.comment("Blocks in front of the opening that must be free.").defineInRange("draughtClear", 12, 0, 64);
            hillPerBlock = builder.comment("Bonus for each block the furnace stands above the average height of the land around.").defineInRange("hillPerBlock", 0.01, 0, 1);
            hillMost = builder.comment("The highest bonus a hill gives.").defineInRange("hillMost", 0.2, 0, 1);
            hillReach = builder.comment("How far the land around a furnace counts, in blocks to each side.").defineInRange("hillReach", 32, 1, 128);
            firingMinutes = builder.comment("Minutes of enough wind until a batch is done.").defineInRange("firingMinutes", 8, 1, 1440);
            lullSeconds = builder.comment("Seconds without enough wind or fuel, all together, after which a batch is lost.").defineInRange("lullSeconds", 60, 1, 86400);
            fuelSeconds = builder.comment("Seconds a piece of charcoal or coal burns in the wind furnace. A block of coal burns nine times as long.").defineInRange("fuelSeconds", 60, 1, 86400);
            steelPerBatch = builder.comment("Raw steel from one crucible.").defineInRange("steelPerBatch", 4, 1, 64);
            steelHits = builder.comment("Hits with the hammer for one piece, half a second each.").defineInRange("steelHits", 8, 1, 100);
            steelGlowSeconds = builder.comment("Seconds until hot steel is cold.").defineInRange("steelGlowSeconds", 30, 1, 3600);
            quenchFrom = builder.comment("Forged steel that gets into water before this many seconds cracks.").defineInRange("quenchFrom", 10, 0, 3600);
            quenchTo = builder.comment("From this many seconds on it stays soft. In between it becomes steel.").defineInRange("quenchTo", 20, 0, 3600);
            crackNuggets = builder.comment("Iron nuggets left of a cracked piece.").defineInRange("crackNuggets", 3, 0, 64);
            ruinedIsLost = builder.comment("Whether steel that goes cold or is quenched too late is gone, and the iron of a lost batch with it. Otherwise the raw steel and the iron come back.").define("ruinedIsLost", false);
            builder.pop();

            builder.comment("Large animals leave a carcass. A knife gets some of the meat, a cleaver everything.").push("animals");
            carcassDays = builder.comment("Days until a carcass is spoilt. After twice that, only bones are left. It keeps longer in the cool, like food.").defineInRange("carcassDays", 2.0, 0.1, 100);
            carcassCuts = builder.comment("Cuts until nothing is left, half a second each.").defineInRange("cuts", 5, 1, 50);
            carcassMeat = builder.defineInRange("meat", 5, 0, 64);
            carcassHides = builder.defineInRange("hides", 2, 0, 64);
            carcassBones = builder.defineInRange("bones", 2, 0, 64);
            knifeShare = builder.comment("Part of the meat a flint knife gets.").defineInRange("knifeShare", 0.4, 0, 1);
            carrySpeed = builder.comment("Walking speed with a carcass on the back. 1 is normal.").defineInRange("carrySpeed", 0.6, 0.1, 1);
            dragSpeed = builder.comment("Walking speed while dragging one on a rope.").defineInRange("dragSpeed", 0.8, 0.1, 1);
            hookBreakChance = builder.comment("Chance that a rope hook breaks when its carcass is used up. Iron hooks last.").defineInRange("hookBreakChance", 0.25, 0, 1);
            wolfReach = builder.comment("Blocks from which wild wolves smell a carcass on the ground.").defineInRange("wolfReach", 32, 0, 128);
            wolfMealSeconds = builder.comment("Seconds one wolf needs for a whole carcass.").defineInRange("wolfMealSeconds", 30, 1, 3600);
            waterskinDrinks = builder.defineInRange("waterskinDrinks", 5, 1, 64);
            spinSeconds = builder.comment("Seconds to spin one yarn.").defineInRange("spinSeconds", 2, 1, 60);
            builder.pop();

            builder.comment("Every piece of armour has a weight, see the data map aeolian:weight. Iron: chestplate 5, leggings 3, helmet and boots 1.").push("armour");
            sinkWeight = builder.comment("Whoever wears more than this can't swim up.").defineInRange("sinkWeight", 6.0, 0, 1000);
            sinkPull = builder.comment("Pull per tick. Swimming up pushes with 0.04.").defineInRange("sinkPull", 0.05, 0, 1);
            builder.pop();

            builder.comment("Rock ceilings need a wall, a pillar or a support beam near them. They are only checked where rock is broken.").push("caves");
            supportReach = builder.comment("A support carries the ceiling this many blocks around it.").defineInRange("reach", 4, 1, 16);
            supportWall = builder.comment("A wall or pillar must reach the floor, or go down from the ceiling at least this many blocks.").defineInRange("wallHeight", 3, 1, 16);
            beamSpan = builder.comment("A support beam may be this long from one post or wall to the next.").defineInRange("beamLength", 8, 1, 32);
            collapseChance = builder.comment("Chance that a ceiling comes down when it loses its support,").defineInRange("chance", 0.25, 0, 1);
            collapsePerSpan = builder.comment("more for each block that the nearest support is out of reach,").defineInRange("chancePerBlock", 0.1, 0, 1);
            collapsePerDepth = builder.comment("and for each block below the surface.").defineInRange("chancePerDepth", 0.005, 0, 1);
            collapseSeconds = builder.comment("Seconds of dust and cracking before it falls.").defineInRange("warningSeconds", 1.5, 0, 60);
            collapseLocal = builder.comment("At least about this much loose ceiling comes down together, if there is that much.").defineInRange("smallest", 25, 1, 1000);
            collapseLargest = builder.comment("Never more than this many blocks at once.").defineInRange("largest", 200, 1, 2000);
            collapseDamage = builder.comment("Damage of a falling rock per block of its fall after the first,").defineInRange("damagePerBlock", 3.0, 0, 100);
            collapseMostDamage = builder.comment("and at most.").defineInRange("mostDamage", 12, 0, 1000);
            builder.pop();

            builder.comment("Air in dead ends and closed rooms deep down.").push("badAir");
            airBelow = builder.comment("It is only bad below this height.").defineInRange("below", 0, -2048, 2048);
            airSpace = builder.comment("A place has fresh air if it is part of an open space of this many blocks").defineInRange("freshSpace", 600, 1, 20000);
            airReach = builder.comment("that is no farther away than this many blocks, counted from its far end.").defineInRange("reach", 40, 1, 256);
            airMinutes = builder.comment("Minutes in bad air until it does damage.").defineInRange("minutes", 2.0, 0.01, 1000);
            airRecoverSeconds = builder.comment("Seconds of fresh air to recover completely.").defineInRange("recoverSeconds", 20.0, 0.1, 3600);
            airBird = builder.comment("A loose bird, or one on the shoulder or in a cage in the hand, passes out after this part of the time,").defineInRange("birdAt", 0.1, 0, 1);
            airDims = builder.comment("the view gets dimmer after this part,").defineInRange("dimAt", 0.3, 0, 1);
            airSlows = builder.comment("and you get slower and other animals pass out after this part").defineInRange("slowAt", 0.6, 0, 1);
            airSpeed = builder.comment("and walk at this speed. 1 is normal.").defineInRange("speed", 0.6, 0.1, 1);
            airDamage = builder.comment("Damage each time when the time is up.").defineInRange("damage", 1.0, 0, 100);
            airDamageSeconds = builder.defineInRange("damageSeconds", 4, 1, 3600);
            birdSeconds = builder.comment("A bird in a cage that stands somewhere passes out or wakes up within this many seconds.").defineInRange("birdSeconds", 10, 1, 3600);
            candleSeconds = builder.comment("Average seconds until a candle goes out.").defineInRange("candleSeconds", 5, 1, 3600);
            builder.pop();

            builder.comment("The water bar has 20 points, like the food bar.").push("thirst");
            daysPerWaterBar = builder.comment("Days until a full bar is empty in mild weather.").defineInRange("daysPerWaterBar", 1.5, 0.01, 1000);
            heatStart = builder.comment("Above this many degrees Celsius it empties faster.").defineInRange("heatStart", 25.0, -100, 200);
            drainPerDegree = builder.comment("How much faster per degree above that: at 0.04, twice as fast at 25 degrees more.").defineInRange("drainPerDegree", 0.04, 0, 10);
            thirstDamage = builder.comment("Damage each time when the bar is empty.").defineInRange("damage", 1.0, 0, 100);
            thirstDamageSeconds = builder.defineInRange("damageSeconds", 4, 1, 3600);
            waterPerDrink = builder.comment("Points for one drink. A clay pot and a clay bucket hold three.").defineInRange("waterPerDrink", 6, 1, 20);
            waterFromFood = builder.comment("Points for juicy food, soup and milk.").defineInRange("waterFromFood", 2, 0, 20);
            illnessChance = builder.comment("Chance that untreated water makes you ill.").defineInRange("illnessChance", 0.4, 0, 1);
            illnessSeconds = builder.defineInRange("illnessSeconds", 60, 1, 3600);
            illnessDrain = builder.comment("While you are ill, the bar empties this many times faster.").defineInRange("illnessDrain", 5.0, 1, 100);
            boilSeconds = builder.comment("Seconds until water in a clay pot over a fire is safe.").defineInRange("boilSeconds", 30, 1, 3600);
            builder.pop();
            hardship = new Hardship(builder);
            builder.pop();
        }
    }

    public static final ModConfigSpec SPEC;

    private static final Map<Part, ModConfigSpec.BooleanValue> PARTS = new EnumMap<>(Part.class);
    public static final ModConfigSpec.ConfigValue<List<? extends String>> DIMENSIONS;
    private static final ModConfigSpec.ConfigValue<String> PRESET;
    private static final Map<String, Preset> PRESETS = new HashMap<>();

    public static final ModConfigSpec.DoubleValue TICK_BUDGET_MS;
    public static final ModConfigSpec.IntValue DAYS_PER_SEASON;
    public static final ModConfigSpec.DoubleValue WIND_DRIFT;
    public static final ModConfigSpec.DoubleValue WIND_WOBBLE;
    public static final ModConfigSpec.DoubleValue WIND_STRENGTH;
    public static final ModConfigSpec.DoubleValue WIND_STRENGTH_VARIATION;
    public static final ModConfigSpec.DoubleValue DUNE_SWEEPS_PER_DAY;
    public static final ModConfigSpec.DoubleValue LEAF_SWEEPS_PER_DAY;
    public static final ModConfigSpec.DoubleValue SNOW_SWEEPS_PER_DAY;

    static {
        MiseryDefaults builder = new MiseryDefaults();
        DIMENSIONS = builder.comment("Dimensions with wind, seasons and moving sand.")
                .defineListAllowEmpty("dimensions", List.of("minecraft:overworld"), () -> "minecraft:overworld",
                        entry -> entry instanceof String name && Identifier.tryParse(name) != null);
        TICK_BUDGET_MS = builder.comment("Most milliseconds per tick for all of Aeolian's world changes together. Work that doesn't fit waits.")
                .defineInRange("tickBudgetMs", 3.0, 0.1, 50);
        DAYS_PER_SEASON = builder.defineInRange("daysPerSeason", 24, 1, 1000);

        builder.comment("Switch whole parts of the mod on or off.").push("modules");
        for (Part part : Part.values()) {
            PARTS.put(part, builder.define(part.name().toLowerCase(Locale.ROOT), true));
        }
        builder.pop();

        builder.push("wind");
        WIND_DRIFT = builder.comment("Degrees the prevailing wind drifts to either side over a year.").defineInRange("driftDegrees", 30.0, 0, 180);
        WIND_WOBBLE = builder.comment("Degrees it wobbles to either side within a few days.").defineInRange("wobbleDegrees", 20.0, 0, 90);
        WIND_STRENGTH = builder.comment("Average strength, 0 (calm) to 1 (storm).").defineInRange("strength", 0.6, 0, 1);
        WIND_STRENGTH_VARIATION = builder.defineInRange("strengthVariation", 0.3, 0, 1);
        DUNE_SWEEPS_PER_DAY = builder.comment("How fast dunes move: the chances per day each column of sand gets to move in average wind. Stronger wind moves more.")
                .defineInRange("duneSweepsPerDay", 0.5, 0, 100);
        LEAF_SWEEPS_PER_DAY = builder.comment("The same for fallen leaves.").defineInRange("leafSweepsPerDay", 3.0, 0, 100);
        SNOW_SWEEPS_PER_DAY = builder.comment("The same for snow while it freezes.").defineInRange("snowSweepsPerDay", 3.0, 0, 100);
        builder.pop();

        PRESET = builder.comment("Which set of balance numbers below is used.")
                .define("preset", MiseryDefaults.NAME, name -> name instanceof String && PRESETS.containsKey(name));
        builder.push("presets");
        PRESETS.put("normal", new Preset(builder, "normal"));
        PRESETS.put(MiseryDefaults.NAME, new Preset(builder, MiseryDefaults.NAME));
        builder.checkAllUsed();
        builder.pop();
        SPEC = builder.build();
    }

    private AeolianConfig() {}

    public static boolean enabled(Part part) {
        return PARTS.get(part).get() && !OtherMods.replace(part) && (part != Part.STEEL || enabled(Part.EARLYGAME));
    }

    public static ModConfigSpec.BooleanValue toggle(Part part) {
        return PARTS.get(part);
    }

    public static boolean simulates(Level level) {
        return DIMENSIONS.get().contains(level.dimension().identifier().toString());
    }

    /** Every setting that is not at its default, as "wind.strength = 0.5 (default 0.6)". */
    public static List<String> changedSettings() {
        List<String> changed = new ArrayList<>();
        collectChanges(SPEC.getValues(), changed);
        return changed;
    }

    private static void collectChanges(UnmodifiableConfig section, List<String> changed) {
        for (Object entry : section.valueMap().values()) {
            if (entry instanceof UnmodifiableConfig inner) {
                collectChanges(inner, changed);
            } else if (entry instanceof ModConfigSpec.ConfigValue<?> value && !value.get().equals(value.getDefault())) {
                changed.add(String.join(".", value.getPath()) + " = " + value.get() + " (default " + value.getDefault() + ")");
            }
        }
    }

    /** For tests: plays with these numbers from now on. */
    public static void usePreset(String name) {
        PRESET.set(name);
    }

    public static Preset preset() {
        return PRESETS.get(PRESET.get());
    }
}
