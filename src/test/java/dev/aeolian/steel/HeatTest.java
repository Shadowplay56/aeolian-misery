package dev.aeolian.steel;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class HeatTest {
    private static Heat after(double seconds) {
        return Heat.after(seconds, 10, 20, 30);
    }

    @Test
    void coolsInThreeSteps() {
        assertEquals(Heat.YELLOW, after(0));
        assertEquals(Heat.YELLOW, after(9.95));
        assertEquals(Heat.CHERRY, after(10));
        assertEquals(Heat.CHERRY, after(19.95));
        assertEquals(Heat.DULL, after(20));
        assertEquals(Heat.DULL, after(29.95));
        assertEquals(Heat.COLD, after(30));
        assertEquals(Heat.COLD, after(500));
    }

    /** Settings can be anything. Cold is cold, even if the time for quenching would go on for longer. */
    @Test
    void coldComesFirst() {
        assertEquals(Heat.COLD, Heat.after(15, 10, 20, 12));
    }
}
