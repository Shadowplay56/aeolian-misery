package dev.aeolian.water;

import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.core.Climate;
import dev.aeolian.core.WorldState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** Where rain gets to. Mud, wet wood and fire all ask here. */
public final class Rain {
    private Rain() {}

    /** Whether rain falls through this block when it rains. Not where it is snow right now. */
    public static boolean fallsThrough(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
        if (chunk == null || chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX() & 15, pos.getZ() & 15) >= pos.getY()) return false;
        return Climate.precipitation(level, pos, level.getBiome(pos).value().getPrecipitationAt(pos, level.getSeaLevel())) == Biome.Precipitation.RAIN;
    }

    /** Whether rain hits the top or a side of this block. A roof that sticks out by one block keeps the sides dry. */
    public static boolean hits(ServerLevel level, BlockPos pos) {
        if (fallsThrough(level, pos.above())) return true;
        for (Direction side : Direction.Plane.HORIZONTAL) if (fallsThrough(level, pos.relative(side))) return true;
        return false;
    }

    /** Whether this block is still wet from the last rain, so that it doesn't burn. */
    public static boolean isWet(ServerLevel level, BlockPos pos) {
        return AeolianConfig.enabled(Part.WATER) && AeolianConfig.simulates(level)
                && WorldState.get(level.getServer()).daysSinceRain() < AeolianConfig.preset().woodDryDays.get() && hits(level, pos);
    }
}
