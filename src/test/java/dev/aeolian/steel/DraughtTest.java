package dev.aeolian.steel;

import static dev.aeolian.steel.Draught.of;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.aeolian.core.Wind;
import dev.aeolian.steel.Draught.Fault;
import org.junit.jupiter.api.Test;

/** Wind(0, s) blows to the south, so an opening that looks north (180) catches it. */
class DraughtTest {
    private static final Draught.Limits LIMITS = new Draught.Limits(0.75, 70, 0.01, 0.2);
    /** A step of the simulated year in days, 12 seconds of the game. */
    private static final double STEP = 0.01;
    private static final double MINUTES_PER_DAY = 20;

    @Test
    void flatLandNeedsStrongWind() {
        assertEquals(Fault.NONE, of(new Wind(0, 0.75), 180, true, true, 0, LIMITS).fault());
        assertEquals(Fault.TOO_LOW, of(new Wind(0, 0.74), 180, true, true, 0, LIMITS).fault());
        assertEquals(Fault.WEAK_WIND, of(new Wind(0, 0.54), 180, true, true, 0, LIMITS).fault());
    }

    @Test
    void aHillHelpsUpToTwentyBlocks() {
        assertEquals(0.65, of(new Wind(0, 0.55), 180, true, true, 10, LIMITS).value(), 1e-9);
        assertEquals(0.75, of(new Wind(0, 0.55), 180, true, true, 20, LIMITS).value(), 1e-9);
        assertEquals(0.75, of(new Wind(0, 0.55), 180, true, true, 90, LIMITS).value(), 1e-9);
        assertEquals(0.55, of(new Wind(0, 0.55), 180, true, true, -30, LIMITS).value(), 1e-9);
    }

    @Test
    void windTooWeakForThisHillIsNotCalledTooLow() {
        assertEquals(Fault.WEAK_WIND, of(new Wind(0, 0.5), 180, true, true, 20, LIMITS).fault());
    }

    @Test
    void theOpeningMustFaceTheWind() {
        assertEquals(Fault.NONE, of(new Wind(70, 0.9), 180, true, true, 0, LIMITS).fault());
        assertEquals(Fault.NONE, of(new Wind(290, 0.9), 180, true, true, 0, LIMITS).fault());
        assertEquals(Fault.WRONG_WAY, of(new Wind(71, 0.9), 180, true, true, 0, LIMITS).fault());
        assertEquals(Fault.WRONG_WAY, of(new Wind(180, 0.9), 180, true, true, 0, LIMITS).fault());
        assertEquals(Fault.NONE, of(new Wind(180, 0.9), 0, true, true, 0, LIMITS).fault(), "north wind, opening to the south");
    }

    @Test
    void theFirstFaultCountsAndNothingBurnsWithIt() {
        Draught noChimney = of(new Wind(180, 0.1), 180, false, false, 0, LIMITS);
        assertEquals(Fault.NO_CHIMNEY, noChimney.fault());
        assertEquals(0, noChimney.value());
        Draught blocked = of(new Wind(180, 0.1), 180, true, false, 0, LIMITS);
        assertEquals(Fault.BLOCKED, blocked.fault());
        assertEquals(0, blocked.value());
        assertEquals(0, of(new Wind(180, 0.9), 180, true, true, 0, LIMITS).value(), "no draught from behind");
    }

    /** 100 seeds over a year. Whenever the wind gets strong enough, the furnace is turned towards it. */
    private static double longestCalm(double height) {
        double longest = 0;
        for (long seed = 0; seed < 100; seed++) {
            double opening = 0;
            double calm = 0;
            double burning = 0;
            for (double day = 0; day < 96; day += STEP) {
                Wind wind = Wind.prevailing(seed, day, 96, 30, 20, 0.6, 0.3);
                if (burning == 0) opening = Math.round((wind.degrees() + 180) / 90) * 90;
                Draught draught = of(wind, opening, true, true, height, LIMITS);
                if (burning < 8) assertTrue(draught.fault() != Fault.WRONG_WAY, "the wind left the opening after " + burning + " minutes, seed " + seed);
                if (wind.strength() + Math.min(height * 0.01, 0.2) >= 0.75) {
                    longest = Math.max(longest, calm);
                    calm = 0;
                    burning += STEP * MINUTES_PER_DAY;
                } else {
                    calm += STEP * MINUTES_PER_DAY;
                    burning = 0;
                }
            }
        }
        return longest;
    }

    @Test
    void nobodyIsLockedOut() {
        double flat = longestCalm(0);
        double hill = longestCalm(20);
        assertTrue(flat <= 52, "longest calm on flat land: " + flat + " minutes");
        assertTrue(hill <= 35, "longest calm on a hill: " + hill + " minutes");
        assertTrue(hill < flat - 10, "a hill should be worth it: " + hill + " and " + flat + " minutes");
    }

    /** Misery: 0.8 and 12 minutes. The longest time in which no batch can be started that succeeds, in minutes, over 100 seeds and a year. */
    private static double longestWaitInMisery(double height) {
        Draught.Limits limits = new Draught.Limits(0.8, 70, 0.01, 0.2);
        int steps = (int) (96 / STEP);
        double stepMinutes = STEP * MINUTES_PER_DAY;
        double longest = 0;
        for (long seed = 0; seed < 100; seed++) {
            Wind[] year = new Wind[steps];
            for (int i = 0; i < steps; i++) year[i] = Wind.prevailing(seed, i * STEP, 96, 30, 20, 0.6, 0.3);
            double wait = 0;
            for (int start = 0; start < steps - 100; start++) {
                double opening = Math.round((year[start].degrees() + 180) / 90) * 90;
                int fired = 0;
                int lull = 0;
                for (int i = start; fired * stepMinutes < 12 && lull * stepMinutes < 1; i++) {
                    if (of(year[i], opening, true, true, height, limits).fault() == Fault.NONE) fired++;
                    else lull++;
                }
                wait = lull * stepMinutes < 1 ? 0 : wait + stepMinutes;
                longest = Math.max(longest, wait);
            }
        }
        return longest;
    }

    @Test
    void steelStaysPossibleInMisery() {
        double flat = longestWaitInMisery(0);
        double hill = longestWaitInMisery(20);
        assertTrue(flat <= 66 && hill <= 49, "longest wait in minutes: flat " + flat + ", hill " + hill);
    }
}
