package dev.aeolian.mixin;

import dev.aeolian.misery.Darkness;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dark is dark: no light of its own in caves, only the moon at night, and no help from the brightness slider. */
@Mixin(LightmapRenderStateExtractor.class)
abstract class LightmapRenderStateExtractorMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "extract", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/state/LightmapRenderState;bossOverlayWorldDarkening:F"))
    private void aeolian$dark(LightmapRenderState state, float partialTicks, CallbackInfo info) {
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null || !Darkness.isOn(level)) return;
        state.brightness = 0;
        state.ambientColor = new Vector3f();
        state.skyFactor = Darkness.daylight(level, minecraft.player.blockPosition(), state.skyFactor);
    }
}
