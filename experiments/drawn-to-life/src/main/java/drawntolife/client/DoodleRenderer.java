package drawntolife.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import drawntolife.Doodle;
import drawntolife.Drawing;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** Draws the sketch itself, standing up like a paper cut-out with shaky lines. */
public class DoodleRenderer extends EntityRenderer<Doodle, DoodleState> {
    private static final Identifier INK = Identifier.fromNamespaceAndPath("drawntolife", "textures/entity/ink.png");
    private static final float HEIGHT = 1.9f;

    public DoodleRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override
    public DoodleState createRenderState() { return new DoodleState(); }

    @Override
    public void extractRenderState(Doodle doodle, DoodleState state, float partial) {
        super.extractRenderState(doodle, state, partial);
        state.drawing = Drawing.decode(doodle.drawing());
        state.walk = doodle.walkAnimation.position(partial);
        state.speed = Math.min(1f, doodle.walkAnimation.speed(partial));
        state.hurt = doodle.hurtTime > 0;
    }

    @Override
    public void submit(DoodleState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, collector, camera);
        if (state.drawing == null || state.drawing.strokes().isEmpty()) return;
        int[] box = state.drawing.bounds();
        float scale = HEIGHT / Math.max(30, Math.max(box[2] - box[0], box[3] - box[1]));
        float centre = (box[0] + box[2]) / 2f;
        // yellow ink glows in the dark
        int light = state.drawing.mainColor() == 4 ? 0x00F000F0 : state.lightCoords;
        pose.pushPose();
        // always turn the paper toward whoever is looking
        double dx = camera.pos.x - state.x, dz = camera.pos.z - state.z;
        double turn = Math.atan2(dx, dz);
        float cos = (float) Math.cos(turn), sin = (float) Math.sin(turn);
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(INK), (matrix, buffer) -> {
            int boil = (int) (state.ageInTicks / 4);
            for (Drawing.Stroke s : state.drawing.strokes()) {
                int color = state.hurt ? 0xFFFF6060 : Drawing.INK[s.color()];
                for (int i = 0; i < s.points().size(); i++) {
                    float[] a = place(state, s.points().get(i), box, centre, scale, boil);
                    float[] b = place(state, s.points().get(Math.min(i + 1, s.points().size() - 1)), box, centre, scale, boil);
                    line(matrix, buffer, a, b, 0.075f, 0f, 0xFFFDFBF2, light, cos, sin);       // paper backing
                    line(matrix, buffer, a, b, 0.038f, 0.006f, color, light, cos, sin);
                    line(matrix, buffer, a, b, 0.038f, -0.006f, color, light, cos, sin);
                }
            }
        });
        pose.popPose();
    }

    private static float[] place(DoodleState state, int[] p, int[] box, float centre, float scale, int boil) {
        float x = (p[0] - centre) * scale, y = (box[3] - p[1]) * scale;
        // the lines shiver like a flip book
        int seed = p[0] * 7919 + p[1] * 104729 + boil * 31;
        x += (float) Math.sin(seed * 12.9898) * 0.018f;
        y += (float) Math.sin(seed * 78.233) * 0.018f;
        // the bottom third swings like legs, left and right out of step
        float leg = Math.max(0, 1 - (box[3] - p[1]) / Math.max(1f, (box[3] - box[1]) * 0.35f));
        double phase = state.walk * 0.9 + (p[0] < centre ? 0 : Math.PI);
        x += (float) Math.sin(phase) * 0.28f * leg * state.speed;
        y += (float) Math.max(0, Math.cos(phase)) * 0.14f * leg * state.speed;
        // gentle breathing
        y *= 1 + (float) Math.sin(state.ageInTicks * 0.12) * 0.025f;
        return new float[] {x, y + 0.06f};
    }

    private static void line(PoseStack.Pose matrix, VertexConsumer buffer, float[] a, float[] b, float w, float z, int color, int light, float cos, float sin) {
        float dx = b[0] - a[0], dy = b[1] - a[1];
        float len = (float) Math.hypot(dx, dy);
        float ux = len < 1e-4f ? 1 : dx / len, uy = len < 1e-4f ? 0 : dy / len;
        float nx = -uy * w, ny = ux * w, ex = ux * w, ey = uy * w;
        float[][] q = {{a[0] - ex + nx, a[1] - ey + ny}, {a[0] - ex - nx, a[1] - ey - ny}, {b[0] + ex - nx, b[1] + ey - ny}, {b[0] + ex + nx, b[1] + ey + ny}};
        for (int i = 0; i < 4; i++) vertex(matrix, buffer, q[i], z, color, light, 1, cos, sin);
        for (int i = 3; i >= 0; i--) vertex(matrix, buffer, q[i], z, color, light, -1, cos, sin);
    }

    private static void vertex(PoseStack.Pose matrix, VertexConsumer buffer, float[] p, float z, int color, int light, int face, float cos, float sin) {
        buffer.addVertex(matrix, p[0] * cos + z * sin, p[1], z * cos - p[0] * sin)
                .setColor((color >> 16) & 255, (color >> 8) & 255, color & 255, 255)
                .setUv(0.5f, 0.5f)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(matrix, 0, 1, 0);
    }
}
