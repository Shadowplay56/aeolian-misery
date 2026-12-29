package dev.aeolian.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.aeolian.body.Warmth;
import dev.aeolian.core.AeolianConfig.Part;
import dev.aeolian.misery.Diet;
import dev.aeolian.misery.Misery;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A full stomach heals as fast as cold and thirst hurt, so nothing would happen for as long as the food lasts. In Misery food gives less. */
@Mixin(FoodData.class)
abstract class FoodDataMixin {
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Ljava/lang/Boolean;booleanValue()Z"))
    private boolean aeolian$healOnlyWhenWell(boolean usual, ServerPlayer player) {
        return usual && Warmth.canHeal(player) && !Misery.isOn(player, Part.WOUNDS);
    }

    @ModifyExpressionValue(method = "eat(Lnet/minecraft/world/food/FoodProperties;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/food/FoodProperties;nutrition()I"))
    private int aeolian$lessNutrition(int usual) {
        return Diet.nutrition(usual);
    }

    @ModifyExpressionValue(method = "eat(Lnet/minecraft/world/food/FoodProperties;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/food/FoodProperties;saturation()F"))
    private float aeolian$lessSaturation(float usual) {
        return Diet.saturation(usual);
    }
}
