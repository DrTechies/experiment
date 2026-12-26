package potato.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Removes the flat vanilla rain streaks; snow is left alone. */
@Mixin(WeatherEffectRenderer.class)
public class WeatherMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void strawberry$noFlatRain(ClientLevel level, float partial, Vec3 camera, WeatherRenderState state,
                                       CallbackInfo ci) {
        state.rainColumns.clear();
    }
}
