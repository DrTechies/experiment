package potato.mixin;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Drops the square vanilla ground splashes; the mod draws its own. */
@Mixin(ParticleEngine.class)
public class RainDotMixin {
    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void strawberry$noSquareRain(ParticleOptions options, double x, double y, double z,
                                         double vx, double vy, double vz, CallbackInfoReturnable<Particle> cir) {
        if (options.getType() == ParticleTypes.RAIN) cir.setReturnValue(null);
    }
}
