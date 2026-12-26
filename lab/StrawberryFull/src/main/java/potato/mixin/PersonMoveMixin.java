package potato.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Players, zombies, skeletons: breathing, shoulder swing, a bob in each step and a lean when running. */
@Mixin(HumanoidModel.class)
public class PersonMoveMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void strawberry$move(HumanoidRenderState state, CallbackInfo ci) {
        if (state.isCrouching || state.isPassenger || state.isFallFlying || state.swimAmount > 0) return;
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        float speed = Math.min(1.0f, state.walkAnimationSpeed);
        float step = state.walkAnimationPos * 0.6662f;
        float breath = (float) Math.sin(state.ageInTicks * 0.08f);

        model.rightArm.zRot += 0.035f + breath * 0.03f;
        model.leftArm.zRot -= 0.035f + breath * 0.03f;
        model.head.xRot += breath * 0.012f;

        float twist = (float) Math.sin(step) * 0.16f * speed;
        model.body.yRot += twist;
        model.rightArm.z += (float) Math.sin(twist) * 5;
        model.leftArm.z -= (float) Math.sin(twist) * 5;
        float bob = Math.abs((float) Math.cos(step)) * 0.9f * speed;
        model.head.y += bob;
        model.body.y += bob;
        model.rightArm.y += bob;
        model.leftArm.y += bob;

        float lean = Math.max(0, speed - 0.6f) * 0.55f; // only when really running
        model.body.xRot += lean;
        model.rightLeg.z += (float) Math.sin(lean) * 12;
        model.leftLeg.z += (float) Math.sin(lean) * 12;
    }
}
