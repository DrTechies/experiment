package potato.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import potato.PunchClient;

/** Draws the fist back while a hard punch charges. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class ChargeMixin {
    @Inject(method = "renderPlayerArm", at = @At("HEAD"))
    private void strawberry$windUp(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) PoseStack pose) {
        float charge = PunchClient.charge();
        pose.pushPose();
        pose.translate(charge * 0.12f, -charge * 0.08f, charge * 0.3f);
    }

    @Inject(method = "renderPlayerArm", at = @At("RETURN"))
    private void strawberry$windUpDone(CallbackInfo ci, @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) PoseStack pose) {
        pose.popPose();
    }
}
