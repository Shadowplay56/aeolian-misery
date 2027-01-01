package dev.aeolian.steel;

/** The colour of forged steel says how hot it still is, and only cherry-red steel gets hard in water. */
public enum Heat {
    YELLOW, CHERRY, DULL, COLD;

    /** How hot it is this long after it left the anvil, all in seconds. */
    public static Heat after(double seconds, double cherryFrom, double cherryTo, double coldAt) {
        if (seconds >= coldAt) return COLD;
        if (seconds < cherryFrom) return YELLOW;
        return seconds < cherryTo ? CHERRY : DULL;
    }
}
