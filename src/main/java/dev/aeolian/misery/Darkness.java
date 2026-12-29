package dev.aeolian.misery;

import dev.aeolian.Aeolian;
import dev.aeolian.core.AeolianConfig;
import dev.aeolian.core.AeolianConfig.Part;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.dimension.DimensionType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Night is as dark as the moon makes it, caves are black, and whoever walks there without a light falls. */
@EventBusSubscriber(modid = Aeolian.MOD_ID)
public final class Darkness {
    private static final int TICKS = 20;
    private static final int STUMBLE_TICKS = 30;
    /** Blocks per tick, squared. */
    private static final double MOVES = 0.002;
    /** What the game leaves of the daylight in the middle of the night. */
    private static final float NIGHT = 0.24F;

    private Darkness() {}

    public static boolean isOn(Level level) {
        return AeolianConfig.enabled(Part.DARKNESS) && AeolianConfig.simulates(level);
    }

    /** How bright this night is, compared to one with a full moon. */
    static double moonlight(Level level, BlockPos pos) {
        double moon = DimensionType.MOON_BRIGHTNESS_PER_PHASE[level.environmentAttributes().getValue(EnvironmentAttributes.MOON_PHASE, pos).index()];
        double least = Misery.numbers().moonless.get();
        return least + (1 - least) * moon;
    }

    /** For the client: daylight as usual, but at night only what the moon gives. */
    public static float daylight(Level level, BlockPos pos, float usual) {
        double day = Math.clamp((usual - NIGHT) / (1 - NIGHT), 0, 1);
        return (float) (usual * (day + (1 - day) * moonlight(level, pos)));
    }

    /** The light to see by, from 0 to 15. */
    static double seen(ServerLevel level, BlockPos pos) {
        double sky = Math.max(0, level.getBrightness(LightLayer.SKY, pos) - level.getSkyDarken());
        return Math.max(level.getBrightness(LightLayer.BLOCK, pos), level.isDarkOutside() ? sky * moonlight(level, pos) : sky);
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % TICKS == 0 && player.isAlive() && Misery.isOn(player, Part.DARKNESS) && isOn(player.level())
                && player.onGround() && player.getKnownMovement().horizontalDistanceSqr() > MOVES) step(player);
    }

    /** One second on the way. */
    static void step(ServerPlayer player) {
        Hardship numbers = Misery.numbers();
        if (player.isDiscrete() || player.hasEffect(MobEffects.NIGHT_VISION) || seen(player.level(), BlockPos.containing(player.getEyePosition())) >= 1) return;
        if (player.getRandom().nextDouble() >= (player.isSprinting() ? numbers.stumbleRunning : numbers.stumbleChance).get()) return;
        float damage = (float) (numbers.stumbleDamage.get() * (player.isSprinting() ? 2 : 1));
        player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, STUMBLE_TICKS, 3, false, false, false));
        player.setSprinting(false);
        player.hurtServer(player.level(), player.level().damageSources().source(Misery.STUMBLED), damage);
        Misery.say(player, "aeolian.dark.stumbled");
        Misery.explain(player, "dark");
    }
}
