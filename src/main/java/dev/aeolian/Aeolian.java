package dev.aeolian;

import com.mojang.logging.LogUtils;
import dev.aeolian.animals.Animals;
import dev.aeolian.body.Thirst;
import dev.aeolian.body.Warmth;
import dev.aeolian.caves.Caves;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.ChunkData;
import dev.aeolian.core.Guide;
import dev.aeolian.earlygame.EarlyGame;
import dev.aeolian.earlygame.Iron;
import dev.aeolian.fire.BurntLand;
import dev.aeolian.food.Food;
import dev.aeolian.misery.Misery;
import dev.aeolian.seasons.Seasons;
import dev.aeolian.snow.Snow;
import dev.aeolian.steel.Steel;
import dev.aeolian.water.Puddles;
import dev.aeolian.water.WetWood;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(Aeolian.MOD_ID)
public final class Aeolian {
    public static final String MOD_ID = "aeolian";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Aeolian(IEventBus modBus, ModContainer container) {
        // Its own file, so it never reads the settings of the normal mod.
        container.registerConfig(ModConfig.Type.SERVER, AeolianConfig.SPEC, MOD_ID + "-misery-server.toml");
        ChunkData.TYPES.register(modBus);
        EarlyGame.register(modBus);
        Iron.register(modBus);
        Steel.register(modBus);
        Thirst.register(modBus);
        Seasons.register(modBus);
        Snow.register(modBus);
        Puddles.register(modBus);
        WetWood.register(modBus);
        BurntLand.register(modBus);
        Warmth.register(modBus);
        Food.register(modBus);
        Animals.register(modBus);
        Caves.register(modBus);
        Guide.register(modBus);
        Misery.register(modBus);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
