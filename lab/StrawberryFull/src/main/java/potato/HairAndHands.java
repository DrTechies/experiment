package potato;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.Random;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;

/** Strand hair on the head and jointed fingers on both hands (third person). */
public class HairAndHands implements ClientModInitializer {
    private static final Identifier WHITE = Identifier.fromNamespaceAndPath("strawberry_mod", "textures/white.png");
    private static boolean longHair = false, slimArms = false;
    private static int hair = 0x2B1D12, skin = 0xB58B6D; // Steve: short dark hair

    @Override
    public void onInitializeClient() {
        loadConfig();
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
            if (entityRenderer instanceof AvatarRenderer avatar) helper.register(new Layer(avatar));
        });
    }

    private static void loadConfig() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("strawberry_hair.properties");
        try {
            if (!Files.exists(file)) {
                try (Writer out = Files.newBufferedWriter(file)) {
                    out.write("# style: short or long. Colours are RRGGBB. Restart the game after editing.\n"
                            + "style=short\nhair=2B1D12\nskin=B58B6D\nslim_arms=false\n");
                }
            }
            Properties p = new Properties();
            try (Reader in = Files.newBufferedReader(file)) { p.load(in); }
            longHair = p.getProperty("style", "short").trim().equalsIgnoreCase("long");
            slimArms = Boolean.parseBoolean(p.getProperty("slim_arms", "false").trim());
            hair = Integer.parseInt(p.getProperty("hair", "2B1D12").trim(), 16);
            skin = Integer.parseInt(p.getProperty("skin", "B58B6D").trim(), 16);
        } catch (IOException | NumberFormatException e) {
            System.err.println("[Strawberry] hair config: " + e.getMessage());
        }
    }

    private static final class Layer extends RenderLayer<AvatarRenderState, PlayerModel> {
        Layer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) { super(parent); }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float limbAngle, float limbDistance) {
            if (state.isInvisible) return;

            pose.pushPose();
            getParentModel().head.translateAndRotate(pose);
            collector.submitCustomGeometry(pose, RenderTypes.armorCutoutNoCull(WHITE), (at, buffer) -> drawHair(at, buffer, light));
            pose.popPose();

            for (int side = -1; side <= 1; side += 2) {
                boolean right = side < 0;
                pose.pushPose();
                (right ? getParentModel().rightArm : getParentModel().leftArm).translateAndRotate(pose);
                collector.submitCustomGeometry(pose, RenderTypes.armorCutoutNoCull(WHITE), (at, buffer) -> drawHand(at, buffer, light, right));
                pose.popPose();
            }
        }
    }

    // all sizes below are in skin pixels; the head spans x -4..4, y -8 (top) .. 0, z -4 (face) .. 4
    private static void drawHair(PoseStack.Pose at, VertexConsumer buffer, int light) {
        Random r = new Random(11);
        // top: many thin strands of slightly different shades and heights
        for (float x = -4.4f; x < 4.3f; x += 0.55f)
            for (float z = -4.4f; z < 4.0f; z += 1.4f)
                box(at, buffer, light, x, -8.5f - r.nextFloat() * 0.6f, z, x + 0.58f, -7.9f, z + 1.6f + r.nextFloat() * 0.4f, shade(hair, r));
        // fringe
        for (float x = -4.3f; x < 4.2f; x += 0.55f)
            box(at, buffer, light, x, -8.4f, -4.45f, x + 0.55f, -6.8f + r.nextFloat() * 0.8f, -4.05f, shade(hair, r));
        float sideEnd = longHair ? 3.5f : -3.8f, backEnd = longHair ? 5.0f : -1.6f;
        for (float z = -3.2f; z < 4.2f; z += 0.55f) {
            float end = z < -1.6f && !longHair ? -5.2f : sideEnd;
            box(at, buffer, light, -4.55f, -8.3f, z, -4.05f, end + r.nextFloat(), z + 0.55f, shade(hair, r));
            box(at, buffer, light, 4.05f, -8.3f, z, 4.55f, end + r.nextFloat(), z + 0.55f, shade(hair, r));
        }
        for (float x = -4.5f; x < 4.4f; x += 0.55f)
            box(at, buffer, light, x, -8.3f, 4.05f, x + 0.56f, backEnd + r.nextFloat() * 1.2f, 4.55f + r.nextFloat() * 0.25f, shade(hair, r));
    }

    /** Four two-part fingers and an angled thumb below the end of the arm. */
    private static void drawHand(PoseStack.Pose at, VertexConsumer buffer, int light, boolean right) {
        float width = slimArms ? 3 : 4;
        float x0 = right ? (slimArms ? -2 : -3) : -1;
        Random r = new Random(5);
        float[] length = {2.0f, 2.4f, 2.6f, 2.2f};
        float finger = width / 4;
        for (int i = 0; i < 4; i++) {
            float z = -1.9f + i * 0.95f;
            float outer = right ? x0 + 0.2f : x0 + width - 1.3f;
            float mid = 10 + length[i] * 0.55f;
            box(at, buffer, light, outer, 9.9f, z, outer + 1.1f, mid, z + Math.max(0.75f, finger - 0.1f), shade(skin, r));
            float tip = right ? outer + 0.25f : outer - 0.25f; // slight curl towards the palm
            box(at, buffer, light, tip, mid, z + 0.05f, tip + 1.0f, 10 + length[i], z + Math.max(0.7f, finger - 0.15f), shade(skin, r));
        }
        float thumb = right ? x0 + width - 0.9f : x0 - 0.1f;
        box(at, buffer, light, thumb, 8.4f, -2.7f, thumb + 1.0f, 11.0f, -1.7f, shade(skin, r));
    }

    private static int shade(int rgb, Random r) {
        float f = 0.82f + r.nextFloat() * 0.34f;
        int red = Math.min(255, (int) (((rgb >> 16) & 255) * f));
        int green = Math.min(255, (int) (((rgb >> 8) & 255) * f));
        int blue = Math.min(255, (int) ((rgb & 255) * f));
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }

    private static void box(PoseStack.Pose at, VertexConsumer b, int light,
                            float x0, float y0, float z0, float x1, float y1, float z1, int color) {
        x0 /= 16; y0 /= 16; z0 /= 16; x1 /= 16; y1 /= 16; z1 /= 16;
        quad(at, b, light, color, 0, -1, 0, new float[] {x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1});
        quad(at, b, light, color, 0, 1, 0, new float[] {x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0});
        quad(at, b, light, color, 0, 0, -1, new float[] {x0, y1, z0, x1, y1, z0, x1, y0, z0, x0, y0, z0});
        quad(at, b, light, color, 0, 0, 1, new float[] {x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1});
        quad(at, b, light, color, -1, 0, 0, new float[] {x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0});
        quad(at, b, light, color, 1, 0, 0, new float[] {x1, y1, z0, x1, y1, z1, x1, y0, z1, x1, y0, z0});
    }

    private static void quad(PoseStack.Pose at, VertexConsumer b, int light, int color, float nx, float ny, float nz, float[] c) {
        Vector3f normal = at.transformNormal(nx, ny, nz, new Vector3f());
        for (int i = 0; i < 4; i++) {
            Vector3f p = at.pose().transformPosition(c[i * 3], c[i * 3 + 1], c[i * 3 + 2], new Vector3f());
            b.addVertex(p.x(), p.y(), p.z(), color, i == 1 || i == 2 ? 1 : 0, i > 1 ? 1 : 0,
                    OverlayTexture.NO_OVERLAY, light, normal.x(), normal.y(), normal.z());
        }
    }
}
