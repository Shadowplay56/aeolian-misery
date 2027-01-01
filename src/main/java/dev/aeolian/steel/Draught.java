package dev.aeolian.steel;

import dev.aeolian.core.Wind;

/**
 * How well a wind furnace draws, and the one thing that is wrong if it doesn't draw well enough.
 *
 * @param value strength of the wind that reaches the fire plus the bonus of the hill, 0 if none does
 */
public record Draught(double value, Fault fault) {
    /** The first one that applies counts. */
    public enum Fault { NONE, NO_CHIMNEY, BLOCKED, WRONG_WAY, TOO_LOW, WEAK_WIND }

    /**
     * @param needed   draught that steel takes
     * @param opening  degrees the wind may be off the opening
     * @param perBlock bonus for each block above the land around
     * @param most     the highest bonus
     */
    public record Limits(double needed, double opening, double perBlock, double most) {}

    /**
     * @param openingYaw where the opening looks to, as a player's yaw
     * @param free       nothing is in the way of the wind
     * @param height     blocks above the land around
     */
    public static Draught of(Wind wind, double openingYaw, boolean chimney, boolean free, double height, Limits limits) {
        if (!chimney) return new Draught(0, Fault.NO_CHIMNEY);
        if (!free) return new Draught(0, Fault.BLOCKED);
        // The wind's direction is where it blows to, so it comes in when it blows against the way the opening looks.
        double off = Math.abs(Math.IEEEremainder(wind.degrees() - openingYaw - 180, 360));
        if (off > limits.opening) return new Draught(0, Fault.WRONG_WAY);
        double value = wind.strength() + Math.clamp(height * limits.perBlock, 0, limits.most);
        if (value >= limits.needed) return new Draught(value, Fault.NONE);
        return new Draught(value, wind.strength() + limits.most >= limits.needed ? Fault.TOO_LOW : Fault.WEAK_WIND);
    }
}
