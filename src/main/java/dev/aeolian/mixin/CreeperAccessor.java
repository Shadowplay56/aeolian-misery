package dev.aeolian.mixin;

import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** How long a creeper hisses. */
@Mixin(Creeper.class)
public interface CreeperAccessor {
    @Accessor("maxSwell")
    void aeolian$setMaxSwell(int ticks);
}
