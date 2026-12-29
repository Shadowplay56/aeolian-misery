package dev.aeolian.misery;

import dev.aeolian.Aeolian;
import dev.aeolian.body.Warmth;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.core.Climate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The other end of the thermometer: the sun of deserts and summers. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class Heat {
    private static final int TICKS = 20;
    private static final int WATER_COOLS = 5;
    static final double HALF_WAY = 0.5;
    /** The average warmth of a jungle. */
    private static final double JUNGLE = 20;

    private Heat() {}

    /** From 0, cool, to 1, heat stroke. */
    public static double overheating(Player player) {
        return Misery.isOn(player, Part.HEAT) ? player.getData(Misery.OVERHEATING) : 0;
    }

    /** The degrees of a biome that don't count: the game's scale is very steep at its hot end. */
    static double tooMuch(double biome) {
        return Math.max(0, biome - JUNGLE) * (1 - Misery.numbers().hotPlaces.get());
    }

    /** The temperature as somebody feels it who is too hot. Shade and caves are cool. */
    public static double felt(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos eyes = BlockPos.containing(player.getEyePosition());
        Climate.Temperature air = Climate.temperature(level, player.blockPosition());
        double felt = air.total() - tooMuch(air.biome()) + Warmth.clothing(player);
        felt -= AeolianConfig.preset().shelterWarmth.get() * (15 - level.getBrightness(LightLayer.SKY, eyes)) / 15;
        boolean sun = level.isBrightOutside() && !level.isRaining() && level.canSeeSky(eyes);
        return sun ? felt + Misery.numbers().hotSun.get() : felt;
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % TICKS == 0 && player.isAlive() && Misery.isOn(player, Part.HEAT)) tick(player);
    }

    /** One second. */
    static void tick(ServerPlayer player) {
        ServerLevel level = player.level();
        Hardship numbers = Misery.numbers();
        double before = player.getData(Misery.OVERHEATING);
        // The Nether plays by its own rules.
        double tooHot = !AeolianConfig.simulates(level) || player.isInWaterOrRain() || player.hasEffect(MobEffects.FIRE_RESISTANCE) ? 0 : felt(player) - numbers.hotAbove.get();
        if (tooHot <= 0 && before == 0) return;
        double change = tooHot > 0 ? tooHot / 10 / (numbers.hotMinutes.get() * 60) : -(player.isInWaterOrRain() ? WATER_COOLS : 1) / numbers.coolSeconds.get();
        Misery.set(player, Misery.OVERHEATING, before + change);
        double now = player.getData(Misery.OVERHEATING);
        if (before < HALF_WAY && now >= HALF_WAY) {
            Misery.say(player, "aeolian.heat.starts");
            Misery.explain(player, "heat");
        }
        if (now < 1) return;
        if (before < 1) Misery.say(player, "aeolian.heat.stroke");
        if (player.tickCount / TICKS % numbers.hotDamageSeconds.get() == 0) player.hurtServer(level, level.damageSources().source(Misery.HEATED), 1);
    }
}
