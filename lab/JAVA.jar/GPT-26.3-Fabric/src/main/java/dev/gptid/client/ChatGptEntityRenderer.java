package dev.gptid.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.gptid.ChatGptEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

/**
 * Procedural blocky humanoid renderer.
 * Every body part is a black outer cuboid with a slightly inset pure-white
 * cuboid, producing a crisp black outline without a shader or external model.
 */
public final class ChatGptEntityRenderer extends EntityRenderer<ChatGptEntity, ChatGptRenderState> {
    private static final Identifier FACE =
        Identifier.fromNamespaceAndPath("gptid", "textures/entity/chatgpt_face.png");

    public ChatGptEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.22F;
    }

    @Override
    public ChatGptRenderState createRenderState() {
        return new ChatGptRenderState();
    }

    @Override
    public void extractRenderState(ChatGptEntity entity, ChatGptRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.bodyYaw = entity.getYRot();
    }

    @Override
    public void submit(ChatGptRenderState state, PoseStack poseStack,
                       SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(state.bodyYaw));

        // Slight idle float; geometry remains aligned with the entity hitbox.
        float bob = (float)Math.sin(state.ageInTicks * 0.075F) * 0.012F;
        poseStack.translate(0.0F, bob, 0.0F);

        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(), (pose, out) -> {
            // Head, torso, arms, and legs: black silhouette shells.
            box(out, pose.pose(), -0.270F, 1.385F, -0.270F, 0.270F, 1.925F, 0.270F, 0xFF000000);
            box(out, pose.pose(), -0.275F, 0.700F, -0.155F, 0.275F, 1.435F, 0.155F, 0xFF000000);
            box(out, pose.pose(), -0.585F, 0.705F, -0.145F, -0.295F, 1.425F, 0.145F, 0xFF000000);
            box(out, pose.pose(),  0.295F, 0.705F, -0.145F,  0.585F, 1.425F, 0.145F, 0xFF000000);
            box(out, pose.pose(), -0.270F, 0.000F, -0.145F, -0.015F, 0.755F, 0.145F, 0xFF000000);
            box(out, pose.pose(),  0.015F, 0.000F, -0.145F,  0.270F, 0.755F, 0.145F, 0xFF000000);

            // Inset white fills leave a visible black border on every edge.
            box(out, pose.pose(), -0.252F, 1.403F, -0.252F, 0.252F, 1.907F, 0.252F, 0xFFFFFFFF);
            box(out, pose.pose(), -0.257F, 0.718F, -0.137F, 0.257F, 1.417F, 0.137F, 0xFFFFFFFF);
            box(out, pose.pose(), -0.567F, 0.723F, -0.127F, -0.313F, 1.407F, 0.127F, 0xFFFFFFFF);
            box(out, pose.pose(),  0.313F, 0.723F, -0.127F,  0.567F, 1.407F, 0.127F, 0xFFFFFFFF);
            box(out, pose.pose(), -0.252F, 0.018F, -0.127F, -0.033F, 0.737F, 0.127F, 0xFFFFFFFF);
            box(out, pose.pose(),  0.033F, 0.018F, -0.127F,  0.252F, 0.737F, 0.127F, 0xFFFFFFFF);
        });

        // The uploaded 32x32 OpenAI mark is the complete front-facing head panel.
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(FACE), (pose, out) -> {
            texturedQuad(out, pose, -0.252F, 1.403F, -0.253F,
                                0.252F, 1.907F, -0.253F, state.lightCoords);
        });

        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    private static void box(VertexConsumer out, Matrix4f matrix,
                            float x0, float y0, float z0, float x1, float y1, float z1, int color) {
        // Front (-Z), back (+Z), left (-X), right (+X), top (+Y), bottom (-Y).
        quad(out, matrix, color, x0,y0,z0, x1,y0,z0, x1,y1,z0, x0,y1,z0);
        quad(out, matrix, color, x1,y0,z1, x0,y0,z1, x0,y1,z1, x1,y1,z1);
        quad(out, matrix, color, x0,y0,z1, x0,y0,z0, x0,y1,z0, x0,y1,z1);
        quad(out, matrix, color, x1,y0,z0, x1,y0,z1, x1,y1,z1, x1,y1,z0);
        quad(out, matrix, color, x0,y1,z0, x1,y1,z0, x1,y1,z1, x0,y1,z1);
        quad(out, matrix, color, x0,y0,z1, x1,y0,z1, x1,y0,z0, x0,y0,z0);
    }

    private static void quad(VertexConsumer out, Matrix4f matrix, int color,
                             float ax,float ay,float az, float bx,float by,float bz,
                             float cx,float cy,float cz, float dx,float dy,float dz) {
        out.addVertex(matrix, ax, ay, az).setColor(color);
        out.addVertex(matrix, bx, by, bz).setColor(color);
        out.addVertex(matrix, cx, cy, cz).setColor(color);
        out.addVertex(matrix, dx, dy, dz).setColor(color);
    }

    private static void texturedQuad(VertexConsumer out, PoseStack.Pose pose,
                                     float x0, float y0, float z,
                                     float x1, float y1, float ignoredZ, int light) {
        out.addVertex(pose, x0, y0, z).setColor(-1).setUv(0.0F, 1.0F)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 0.0F, -1.0F);
        out.addVertex(pose, x1, y0, z).setColor(-1).setUv(1.0F, 1.0F)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 0.0F, -1.0F);
        out.addVertex(pose, x1, y1, z).setColor(-1).setUv(1.0F, 0.0F)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 0.0F, -1.0F);
        out.addVertex(pose, x0, y1, z).setColor(-1).setUv(0.0F, 0.0F)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 0.0F, -1.0F);
    }
}
