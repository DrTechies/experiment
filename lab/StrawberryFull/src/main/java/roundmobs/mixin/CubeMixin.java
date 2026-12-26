package roundmobs.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import roundmobs.Rounder;

@Mixin(targets = "net.minecraft.client.model.geom.ModelPart$Cube")
public abstract class CubeMixin {
    @Inject(method = "compile", at = @At("HEAD"), cancellable = true)
    private void roundmobs$compile(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color, CallbackInfo ci) {
        if (Rounder.draw(this, pose, buffer, light, overlay, color)) ci.cancel();
    }
}
