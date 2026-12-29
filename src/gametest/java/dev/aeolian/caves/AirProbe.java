package dev.aeolian.caves;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Lets the tests of other packages ask about the air. */
public final class AirProbe {
    private AirProbe() {}

    public static boolean isSmoky(ServerLevel level, BlockPos pos) {
        return Smoke.fills(level, pos);
    }
}
