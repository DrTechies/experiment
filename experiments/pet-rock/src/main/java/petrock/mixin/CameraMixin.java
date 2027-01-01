package petrock.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import petrock.client.RockClient;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private Vec3 position;
    @Shadow protected abstract void setPosition(Vec3 position);

    @Inject(method = "update", at = @At("TAIL"))
    private void petrock$kneel(DeltaTracker delta, CallbackInfo ci) {
        float depth = RockClient.kneelDepth(delta.getGameTimeDeltaPartialTick(true));
        if (depth > 0) setPosition(position.subtract(0, depth, 0));
    }
}
