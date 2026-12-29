package dev.aeolian.misery;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

/** The numbers of the rules that only Misery has, see docs/MISERY.md. Part of a preset. */
public final class Hardship {
    public final DoubleValue moonless;
    public final DoubleValue stumbleChance;
    public final DoubleValue stumbleRunning;
    public final DoubleValue stumbleDamage;
    public final DoubleValue torchMinutes;
    public final DoubleValue torchHandMinutes;
    public final DoubleValue torchStub;
    public final DoubleValue torchFlickerMinutes;

    public final DoubleValue healSeconds;
    public final DoubleValue healAtFire;
    public final IntValue healFood;
    public final IntValue healWater;
    public final DoubleValue healSleep;
    public final DoubleValue bleedPerDamage;
    public final IntValue bleedSeconds;
    public final DoubleValue bleedEvery;
    public final DoubleValue legPerDamage;
    public final DoubleValue legDays;
    public final DoubleValue legSpeed;
    public final DoubleValue legJumpDamage;
    public final DoubleValue splintDays;
    public final DoubleValue splintSpeed;
    public final DoubleValue biteChance;
    public final DoubleValue dirtyWound;
    public final DoubleValue dirtyBandage;
    public final DoubleValue feverMinutes;
    public final DoubleValue restMinutes;
    public final DoubleValue feverSpeed;
    public final DoubleValue dressingCures;
    public final DoubleValue poisonChance;

    public final DoubleValue loadFree;
    public final DoubleValue loadMost;
    public final DoubleValue loadSlowest;
    public final DoubleValue loadRun;
    public final DoubleValue loadSinks;

    public final DoubleValue awakeDays;
    public final DoubleValue tiredAt;
    public final DoubleValue noddingAt;
    public final DoubleValue tiredWork;
    public final DoubleValue matRest;
    public final IntValue sleepFood;
    public final IntValue sleepWater;
    public final IntValue noddingEvery;
    public final DoubleValue imagineFrom;
    public final DoubleValue imaginePerMinute;

    public final DoubleValue foodDays;
    public final DoubleValue foodValue;
    public final DoubleValue mostSaturation;
    public final DoubleValue rawIllness;
    public final DoubleValue scurvyDays;
    public final DoubleValue mining;
    public final IntValue hungryAt;
    public final DoubleValue hungrySpeed;
    public final DoubleValue hungryWork;
    public final DoubleValue hurtAt;
    public final DoubleValue hurtSpeed;

    public final DoubleValue hotAbove;
    public final DoubleValue hotMinutes;
    public final DoubleValue hotPlaces;
    public final DoubleValue hotSun;
    public final DoubleValue coolSeconds;
    public final DoubleValue hotSpeed;
    public final IntValue hotDamageSeconds;

    public final IntValue smokeSpace;

    public final DoubleValue monsterHealth;
    public final DoubleValue monsterSpeed;
    public final DoubleValue monsterDamage;
    public final DoubleValue monsterSight;
    public final IntValue creeperFuse;
    public final IntValue noiseSoft;
    public final IntValue noiseHard;
    public final IntValue noiseTree;
    public final DoubleValue bloodSight;
    public final DoubleValue digSeconds;
    public final DoubleValue digHardest;
    public final DoubleValue wolfHunt;

    public final DoubleValue growth;
    public final DoubleValue soilUsedUp;
    public final DoubleValue soilRestDays;
    public final DoubleValue seeds;
    public final DoubleValue shyDistance;
    public final DoubleValue kickChance;
    public final DoubleValue kickDamage;
    public final DoubleValue milkDays;
    public final DoubleValue breedDays;
    public final DoubleValue growUpDays;

    public final DoubleValue fireMinutes;
    public final DoubleValue waysOut;
    public final DoubleValue pace;
    public final IntValue startSearch;

    public final IntValue wakeNearest;
    public final IntValue wakeFarthest;
    public final DoubleValue wakeHealth;
    public final IntValue wakeFood;

    public Hardship(ModConfigSpec.Builder builder) {
        builder.comment("These rules only count where their part is switched on under \"modules\".").push("hardship");

        builder.push("darkness");
        moonless = builder.comment("How bright a night without a moon is, compared to one with a full moon.").defineInRange("moonless", 0.0, 0, 1);
        stumbleChance = builder.comment("Chance per second to stumble when you walk where it is pitch dark,").defineInRange("stumble", 0.1, 0, 1);
        stumbleRunning = builder.comment("and when you run. Nobody stumbles while sneaking.").defineInRange("stumbleRunning", 0.35, 0, 1);
        stumbleDamage = builder.comment("Damage of a fall while walking. Running doubles it.").defineInRange("damage", 1.0, 0, 100);
        torchMinutes = builder.comment("Minutes until a torch has burned down on a wall. A day has 20.").defineInRange("torchMinutes", 20.0, 0.1, 100000);
        torchHandMinutes = builder.comment("Minutes until one has burned down in the hand.").defineInRange("handMinutes", 5.0, 0.1, 100000);
        torchStub = builder.comment("Whoever takes down a torch that has burned for more than this part of its time only gets a stick.").defineInRange("stubAfter", 0.25, 0, 1);
        torchFlickerMinutes = builder.comment("It smokes and crackles for this many minutes before it goes out.").defineInRange("warningMinutes", 2.0, 0, 1000);
        builder.pop();

        builder.push("wounds");
        healSeconds = builder.comment("Seconds to heal half a heart, for somebody who is well.").defineInRange("healSeconds", 75.0, 1, 100000);
        healAtFire = builder.comment("Rest beside a fire heals this many times faster.").defineInRange("healAtFire", 3.0, 1, 100);
        healFood = builder.comment("Nobody heals with less food than this").defineInRange("healFood", 8, 0, 20);
        healWater = builder.comment("or less water than this.").defineInRange("healWater", 6, 0, 20);
        healSleep = builder.comment("A night's sleep heals this much, at the same conditions.").defineInRange("healSleep", 4.0, 0, 20);
        bleedPerDamage = builder.comment("Chance that a cut, bite or arrow bleeds, per point of damage that got through the armour.").defineInRange("bleedPerDamage", 0.1, 0, 1);
        bleedSeconds = builder.comment("Seconds until a wound stops bleeding on its own.").defineInRange("bleedSeconds", 100, 1, 100000);
        bleedEvery = builder.comment("Seconds per half heart lost. More wounds bleed faster.").defineInRange("bleedEvery", 10.0, 0.1, 1000);
        legPerDamage = builder.comment("Chance to break a leg, per point of damage from a fall.").defineInRange("legPerDamage", 0.15, 0, 1);
        legDays = builder.comment("Days until a broken leg heals on its own,").defineInRange("legDays", 3.0, 0.01, 1000);
        legSpeed = builder.comment("walking speed until then,").defineInRange("legSpeed", 0.45, 0.1, 1);
        legJumpDamage = builder.comment("and damage of every jump.").defineInRange("legJumpDamage", 1.0, 0, 100);
        splintDays = builder.comment("Days it takes with a splint,").defineInRange("splintDays", 1.0, 0.01, 1000);
        splintSpeed = builder.comment("and walking speed with one.").defineInRange("splintSpeed", 0.75, 0.1, 1);
        biteChance = builder.comment("Chance that a zombie's bite gets infected.").defineInRange("biteChance", 0.2, 0, 1);
        dirtyWound = builder.comment("Chance that a wound gets infected if nobody bandages it,").defineInRange("dirtyWound", 0.35, 0, 1);
        dirtyBandage = builder.comment("and with a plain bandage. A dressing with herbs keeps it clean.").defineInRange("dirtyBandage", 0.1, 0, 1);
        feverMinutes = builder.comment("Minutes from infection to death without rest.").defineInRange("feverMinutes", 25.0, 0.1, 100000);
        restMinutes = builder.comment("Minutes of rest beside a fire, fed and watered, to get over the worst fever.").defineInRange("restMinutes", 10.0, 0.1, 100000);
        feverSpeed = builder.comment("Walking and working speed with a high fever.").defineInRange("feverSpeed", 0.7, 0.1, 1);
        dressingCures = builder.comment("Part of the fever that a dressing with herbs takes away.").defineInRange("dressingCures", 0.35, 0, 1);
        poisonChance = builder.comment("Chance that the bite of a spider is poisonous.").defineInRange("poisonChance", 0.3, 0, 1);
        builder.pop();

        builder.comment("Everything has a weight, see the data map aeolian:load. A block of stone is 1.").push("burden");
        loadFree = builder.comment("Up to this load nobody feels it.").defineInRange("free", 48.0, 0, 100000);
        loadMost = builder.comment("At this load it can't get slower,").defineInRange("most", 240.0, 1, 100000);
        loadSlowest = builder.comment("which is this walking speed.").defineInRange("slowest", 0.25, 0.05, 1);
        loadRun = builder.comment("Nobody runs with more than this").defineInRange("noRunning", 100.0, 0, 100000);
        loadSinks = builder.comment("or swims with more than this.").defineInRange("sinks", 120.0, 0, 100000);
        builder.pop();

        builder.push("fatigue");
        awakeDays = builder.comment("Days awake until you can't stay awake. Running and heavy loads tire more.").defineInRange("awakeDays", 1.75, 0.01, 1000);
        tiredAt = builder.comment("From this part of that time on you can't run and work slowly,").defineInRange("tiredAt", 0.65, 0, 1);
        noddingAt = builder.comment("and from this part on your eyes fall shut.").defineInRange("noddingAt", 0.85, 0, 1);
        tiredWork = builder.comment("Working speed when tired.").defineInRange("tiredWork", 0.7, 0.05, 1);
        matRest = builder.comment("How tired you still are after a night on straw. A bed takes it all.").defineInRange("matRest", 0.3, 0, 1);
        sleepFood = builder.comment("What a night's sleep costs in food").defineInRange("sleepFood", 5, 0, 20);
        sleepWater = builder.comment("and in water.").defineInRange("sleepWater", 6, 0, 20);
        noddingEvery = builder.comment("Seconds between two moments of sleep at the very end.").defineInRange("noddingEvery", 30, 5, 3600);
        imagineFrom = builder.comment("From this part of that time on you may hear and see things that aren't there.").defineInRange("imagineFrom", 0.6, 0, 1);
        imaginePerMinute = builder.comment("How often, per minute, at the very end. Less often before.").defineInRange("imaginePerMinute", 0.08, 0, 60);
        builder.pop();

        builder.push("hunger");
        foodDays = builder.comment("Days until a full food bar is empty for somebody who does nothing.").defineInRange("foodDays", 1.5, 0.01, 1000);
        foodValue = builder.comment("Food fills this part of what it does in the normal game,").defineInRange("foodValue", 0.6, 0.05, 1);
        mostSaturation = builder.comment("and keeps you full for this much more at most.").defineInRange("mostSaturation", 3.0, 0, 20);
        rawIllness = builder.comment("Chance that raw meat or fish makes ill.").defineInRange("rawIllness", 0.6, 0, 1);
        scurvyDays = builder.comment("Days without fruit or vegetables until scurvy.").defineInRange("scurvyDays", 8.0, 0.1, 1000);
        mining = builder.comment("Working speed of a healthy person, compared to the normal game.").defineInRange("mining", 0.6, 0.05, 1);
        hungryAt = builder.comment("From this much food down you are weak:").defineInRange("weakAt", 6, 0, 20);
        hungrySpeed = builder.comment("this walking speed").defineInRange("weakSpeed", 0.85, 0.05, 1);
        hungryWork = builder.comment("and this working speed.").defineInRange("weakWork", 0.6, 0.05, 1);
        hurtAt = builder.comment("From this much health down you limp").defineInRange("limpAt", 6.0, 0, 20);
        hurtSpeed = builder.comment("at this speed, and can't run.").defineInRange("limpSpeed", 0.8, 0.05, 1);
        builder.pop();

        builder.comment("Heat, in degrees Celsius.").push("heat");
        hotAbove = builder.comment("You get too hot above this.").defineInRange("hotAbove", 36.0, -100, 200);
        hotMinutes = builder.comment("Minutes to heat stroke when it is 10 degrees hotter than that. Twice the difference, half the time.").defineInRange("minutesAt10Above", 5.0, 0.01, 1000);
        hotPlaces = builder.comment("What a jungle has in warmth counts in full, what a savanna or a desert has beyond that only this much. Otherwise their nights would kill as well.").defineInRange("hotPlaces", 0.25, 0, 1);
        hotSun = builder.comment("Degrees it feels hotter in the sun.").defineInRange("sun", 6.0, 0, 100);
        coolSeconds = builder.comment("Seconds to cool down where it isn't too hot. In water it goes five times as fast.").defineInRange("coolSeconds", 90.0, 0.1, 3600);
        hotSpeed = builder.comment("Walking and working speed from half way to a heat stroke.").defineInRange("speed", 0.75, 0.1, 1);
        hotDamageSeconds = builder.comment("Seconds per half heart lost to a heat stroke.").defineInRange("damageSeconds", 3, 1, 3600);
        builder.pop();

        builder.comment("A fire in a closed room uses up the air. Needs the part \"caves\".").push("smoke");
        smokeSpace = builder.comment("Rooms up to this many blocks. 0 switches it off. A hole or a door lets air in.").defineInRange("space", 0, 0, 20000);
        builder.pop();

        builder.push("monsters");
        monsterHealth = builder.comment("How much more health,").defineInRange("health", 0.3, 0, 10);
        monsterSpeed = builder.comment("speed").defineInRange("speed", 0.12, 0, 2);
        monsterDamage = builder.comment("and damage they have. 0.3 is 30% more.").defineInRange("damage", 0.25, 0, 10);
        monsterSight = builder.comment("How much farther they see.").defineInRange("sight", 0.5, 0, 5);
        creeperFuse = builder.comment("Ticks a creeper hisses. 30 is normal.").defineInRange("creeperFuse", 20, 1, 200);
        noiseSoft = builder.comment("Blocks from which monsters hear somebody dig soft ground,").defineInRange("noiseSoft", 10, 0, 64);
        noiseHard = builder.comment("break rock or wood,").defineInRange("noiseHard", 24, 0, 64);
        noiseTree = builder.comment("or fell a tree.").defineInRange("noiseTree", 48, 0, 64);
        bloodSight = builder.comment("They notice somebody who bleeds from this many times as far.").defineInRange("bloodSight", 2.0, 1, 10);
        digSeconds = builder.comment("Seconds a zombie needs to dig through a block, for each point of its hardness. Dirt has 0.5, planks have 2.").defineInRange("digSeconds", 6.0, 0.1, 1000);
        digHardest = builder.comment("It doesn't get through anything harder than this, or anything that needs a pickaxe.").defineInRange("digHardest", 3.0, 0, 100);
        wolfHunt = builder.comment("Blocks from which wild wolves hunt people in winter.").defineInRange("wolfHunt", 20.0, 0, 64);
        builder.pop();

        builder.push("farming");
        growth = builder.comment("Crops and saplings grow at this part of the normal speed.").defineInRange("growth", 0.25, 0.01, 1);
        soilUsedUp = builder.comment("Chance that a harvest uses up the soil below it.").defineInRange("soilUsedUp", 0.35, 0, 1);
        soilRestDays = builder.comment("Days until used up soil is good again on its own. Bone meal and rotten flesh do it at once.").defineInRange("soilRestDays", 12.0, 0.01, 10000);
        seeds = builder.comment("Grass drops seeds at this part of the normal chance.").defineInRange("seeds", 0.2, 0, 1);
        shyDistance = builder.comment("Wild animals run from people who are closer than this and don't sneak.").defineInRange("shyDistance", 9.0, 0, 32);
        kickChance = builder.comment("Chance that a cow, horse or goat kicks back when hit from near.").defineInRange("kickChance", 0.35, 0, 1);
        kickDamage = builder.defineInRange("kickDamage", 4.0, 0, 100);
        milkDays = builder.comment("Days until a cow has milk again.").defineInRange("milkDays", 1.0, 0, 1000);
        breedDays = builder.comment("Days until an animal can have young again.").defineInRange("breedDays", 4.0, 0, 1000);
        growUpDays = builder.comment("Days until young animals are grown up.").defineInRange("growUpDays", 5.0, 0.01, 1000);
        builder.pop();

        builder.comment("When you are new in a new world, the game warns you if you can't survive there: if hardly any way leads to land").push("start");
        fireMinutes = builder.comment("where you stay alive for this many minutes without a fire. 0 switches the warning off.").defineInRange("fireMinutes", 5.0, 0, 20);
        waysOut = builder.comment("It warns if less than this part of all directions leads to such land.").defineInRange("waysOut", 0.25, 0, 1);
        pace = builder.comment("Blocks per second that you get ahead on such a way.").defineInRange("pace", 4.5, 0.5, 20);
        startSearch = builder.comment("A new world that would begin in such a place begins in a forest somewhere else, up to this many blocks away. 0 leaves it where it is.").defineInRange("searchBlocks", 6000, 0, 20000);
        builder.pop();

        builder.push("death");
        wakeNearest = builder.comment("You wake up at least this many blocks from where the world begins,").defineInRange("nearest", 800, 0, 100000);
        wakeFarthest = builder.comment("and at most this many.").defineInRange("farthest", 2000, 1, 100000);
        wakeHealth = builder.comment("Health,").defineInRange("health", 10.0, 1, 20);
        wakeFood = builder.comment("and food and water, when you wake up after death.").defineInRange("food", 11, 0, 20);
        builder.pop();

        builder.pop();
    }
}
