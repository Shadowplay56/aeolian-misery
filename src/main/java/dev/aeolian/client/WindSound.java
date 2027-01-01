package dev.aeolian.client;

import dev.aeolian.Aeolian;
import dev.aeolian.snow.Blizzard;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jspecify.annotations.Nullable;

/** The wind outside, louder the stronger it blows. In a blizzard it howls. */
@EventBusSubscriber(modid = Aeolian.MOD_ID, value = Dist.CLIENT)
final class WindSound extends AbstractTickableSoundInstance {
    private static final float BLIZZARD = 0.5F;
    private static final float STORM = 0.35F;
    /** A breeze up to this strength makes no sound. */
    private static final float SILENT = 0.2F;
    private static final float CHANGE_PER_TICK = 0.005F;

    private static float everyday;
    private static @Nullable WindSound playing;

    private WindSound() {
        super(SoundEvents.ELYTRA_FLYING, SoundSource.WEATHER, SoundInstance.createUnseededRandom());
        looping = true;
        relative = true;
        volume = 0.01F;
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            everyday = 0;
            return;
        }
        if (minecraft.isPaused()) return;
        Camera camera = minecraft.gameRenderer.getMainCamera();
        // Indoors it fades with the daylight.
        float outside = camera.getFluidInCamera() == FogType.NONE ? level.getBrightness(LightLayer.SKY, BlockPos.containing(camera.position())) / 15F : 0;
        float wind = (float) Math.max(0, Blizzard.wind(level).strength() - SILENT) / (1 - SILENT);
        everyday = Mth.approach(everyday, STORM * wind * outside, CHANGE_PER_TICK);
        // Asks the sound engine, because it also drops sounds by itself, for example when the player turns the weather off.
        if (loudness() > 0 && level.getGameTime() % 20 == 0 && (playing == null || !minecraft.getSoundManager().isActive(playing))) minecraft.getSoundManager().play(playing = new WindSound());
    }

    private static float loudness() {
        return Math.max(everyday, BLIZZARD * BlizzardView.strength);
    }

    @Override
    public void tick() {
        float loudness = loudness();
        if (loudness == 0) {
            stop();
            return;
        }
        double seconds = System.nanoTime() / 1e9;
        float gust = (float) (Math.sin(seconds * 0.9) * 0.5 + Math.sin(seconds * 0.37) * 0.5);
        volume = loudness * (1 + 0.4F * gust);
        pitch = 0.75F + 0.12F * gust;
    }
}
