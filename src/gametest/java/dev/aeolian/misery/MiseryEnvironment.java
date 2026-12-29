package dev.aeolian.misery;

import com.mojang.serialization.MapCodec;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import java.util.List;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;

/** The tests of the normal rules run without Misery. Those of Misery run on their own, between this setup and teardown. */
public final class MiseryEnvironment implements TestEnvironmentDefinition<Difficulty> {
    public static final MiseryEnvironment INSTANCE = new MiseryEnvironment();
    public static final MapCodec<MiseryEnvironment> CODEC = MapCodec.unit(INSTANCE);
    private static final List<Part> PARTS = List.of(Part.DARKNESS, Part.WOUNDS, Part.BURDEN, Part.FATIGUE, Part.HUNGER, Part.HEAT, Part.MONSTERS, Part.FARMING, Part.DEATH, Part.IMAGINATION);

    private MiseryEnvironment() {}

    /** How the test server is outside of the tests of Misery. -Phard asks how the normal rules get along with its numbers. */
    public static void usual() {
        turn(Boolean.getBoolean("aeolian.hard"));
    }

    private static void turn(boolean on) {
        AeolianConfig.usePreset(on ? MiseryDefaults.NAME : "normal");
        for (Part part : PARTS) AeolianConfig.toggle(part).set(on);
        // Loose ceilings always fall on the test server.
        AeolianConfig.preset().collapseChance.set(1.0);
    }

    @Override
    public Difficulty setup(ServerLevel level) {
        Difficulty usual = level.getDifficulty();
        turn(true);
        level.getServer().setDifficulty(Difficulty.HARD, true);
        return usual;
    }

    @Override
    public void teardown(ServerLevel level, Difficulty usual) {
        usual();
        level.getServer().setDifficulty(usual, true);
    }

    @Override
    public MapCodec<MiseryEnvironment> codec() {
        return CODEC;
    }
}
