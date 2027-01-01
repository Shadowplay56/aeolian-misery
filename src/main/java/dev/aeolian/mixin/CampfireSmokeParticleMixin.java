package dev.aeolian.mixin;

import dev.aeolian.core.Wind;
import dev.aeolian.snow.Blizzard;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.CampfireSmokeParticle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Smoke in the open leans with the wind, the more the stronger it blows. */
@Mixin(CampfireSmokeParticle.class)
abstract class CampfireSmokeParticleMixin extends SingleQuadParticle {
    /** Blocks per tick in a storm. Smoke rises by 0.07. */
    @Unique private static final double aeolian$FASTEST = 0.2;
    @Unique private static final double aeolian$GRIP = 0.06;

    private CampfireSmokeParticleMixin(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
        super(level, x, y, z, sprite);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void aeolian$lean(CallbackInfo callback) {
        Wind wind = Blizzard.wind(level);
        if (wind.strength() == 0 || y < level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z))) return;
        xd += (wind.dx() * wind.strength() * aeolian$FASTEST - xd) * aeolian$GRIP;
        zd += (wind.dz() * wind.strength() * aeolian$FASTEST - zd) * aeolian$GRIP;
    }
}
