package potato.mixin;

import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cows, pigs, sheep and friends: they breathe, look about and nod as they walk. */
@Mixin(QuadrupedModel.class)
public class BeastMoveMixin {
    @Shadow @Final protected ModelPart head;
    @Shadow @Final protected ModelPart body;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)V", at = @At("TAIL"))
    private void strawberry$move(LivingEntityRenderState state, CallbackInfo ci) {
        float speed = Math.min(1.0f, state.walkAnimationSpeed);
        float step = state.walkAnimationPos * 0.6662f;
        float breath = (float) Math.sin(state.ageInTicks * 0.07f);
        body.y += breath * 0.25f;
        body.zRot += (float) Math.sin(step) * 0.06f * speed;
        head.xRot += (float) Math.sin(step * 2) * 0.14f * speed + breath * 0.04f;
        head.zRot += (float) Math.sin(state.ageInTicks * 0.031f) * 0.07f * (1 - speed);
    }
}
