package potato.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import potato.HairAndHands;

@Mixin(AvatarRenderer.class)
public class HandMixin {
    @Inject(method = "renderHand", at = @At("TAIL"))
    private void strawberry$fingers(PoseStack pose, SubmitNodeCollector collector, int light, Identifier skin,
                                    ModelPart arm, boolean sleeve, CallbackInfo ci) {
        PlayerModel model = (PlayerModel) ((AvatarRenderer<?>) (Object) this).getModel();
        boolean right = arm == model.rightArm;
        pose.pushPose();
        arm.translateAndRotate(pose);
        // slim arms are a pixel narrower
        HairAndHands.firstPerson(pose, collector, light, skin, right, net.minecraft.client.Minecraft.getInstance()
                .player.getSkin().model().toString().equalsIgnoreCase("slim"));
        pose.popPose();
    }
}
