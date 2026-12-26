package potato;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Random;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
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
    private static boolean auto = true;
    private static final Map<Identifier, Look> LOOKS = new HashMap<>();
    private record Look(boolean longHair, int hair, int skin) {}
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
                    out.write("# auto=true reads hair from your skin. Set false to use style (short or long) and colours (RRGGBB).\n"
                            + "auto=true\nstyle=short\nhair=2B1D12\nskin=B58B6D\nslim_arms=false\n");
                }
            }
            Properties p = new Properties();
            try (Reader in = Files.newBufferedReader(file)) { p.load(in); }
            auto = !p.getProperty("auto", "true").trim().equalsIgnoreCase("false");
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
            Look look = look(state.skin.body().texturePath());
            boolean slim = auto ? String.valueOf(state.skin.model()).equalsIgnoreCase("slim") : slimArms;

            pose.pushPose();
            getParentModel().head.translateAndRotate(pose);
            collector.submitCustomGeometry(pose, RenderTypes.armorCutoutNoCull(WHITE), (at, buffer) -> drawHair(at, buffer, light, look));
            pose.popPose();

            for (int side = -1; side <= 1; side += 2) {
                boolean right = side < 0;
                pose.pushPose();
                (right ? getParentModel().rightArm : getParentModel().leftArm).translateAndRotate(pose);
                collector.submitCustomGeometry(pose, RenderTypes.armorCutoutNoCull(WHITE), (at, buffer) -> drawHand(at, buffer, light, right, slim, look.skin()));
                pose.popPose();
            }
        }
    }

    /** Fingers on the arm you see in first person. The pose must already be that arm's. */
    public static void firstPerson(PoseStack pose, SubmitNodeCollector collector, int light, Identifier skinId,
                                   boolean right, boolean slim) {
        int tone = look(skinId).skin();
        collector.submitCustomGeometry(pose, RenderTypes.armorCutoutNoCull(WHITE),
                (at, buffer) -> drawHand(at, buffer, light, right, auto ? slim : slimArms, tone));
    }

    private static Look look(Identifier id) {
        if (!auto) return new Look(longHair, hair, skin);
        Look known = LOOKS.get(id);
        if (known != null) return known;
        Look found = new Look(longHair, hair, skin);
        try {
            if (Minecraft.getInstance().getTextureManager().getTexture(id) instanceof DynamicTexture loaded
                    && loaded.getPixels() != null) {
                found = read(loaded.getPixels());           // downloaded skins
            } else {
                var resource = Minecraft.getInstance().getResourceManager().getResource(id);
                if (resource.isPresent()) {                 // built-in skins such as Steve
                    try (InputStream in = resource.get().open(); NativeImage image = NativeImage.read(in)) {
                        found = read(image);
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[Strawberry] could not read skin " + id + ": " + e);
        }
        LOOKS.put(id, found);
        return found;
    }

    private static Look read(NativeImage img) {
        if (img.getWidth() < 64 || img.getHeight() < 64) return new Look(longHair, hair, skin);
        // hair colour: top of the head, with the hat layer on top of it
        int top = common(img, 8, 0, 8, 8, -1);
        int hat = common(img, 40, 0, 8, 8, -1);
        int colour = hat >= 0 && covered(img, 40, 0, 8, 8) > 0.5f ? hat : top >= 0 ? top : hair;
        int face = common(img, 9, 12, 6, 4, -1);
        // long hair usually hangs onto the upper back, or fills the bottom of the hat layer
        boolean isLong = like(img, 32, 20, 8, 4, colour) + like(img, 32, 36, 8, 4, colour) > 0.3f
                || like(img, 56, 13, 8, 3, colour) > 0.6f;
        return new Look(isLong, colour, face >= 0 ? face : skin);
    }

    /** Most common colour in an area of the skin, or fallback if it is empty. */
    private static int common(NativeImage img, int x, int y, int w, int h, int fallback) {
        Map<Integer, int[]> groups = new HashMap<>();
        int[] best = null;
        for (int i = x; i < x + w; i++) {
            for (int j = y; j < y + h; j++) {
                int c = img.getPixel(i, j);
                if (c >>> 24 < 128) continue;
                int[] g = groups.computeIfAbsent(c & 0xE0E0E0, k -> new int[4]);
                g[0]++;
                g[1] += c >> 16 & 255;
                g[2] += c >> 8 & 255;
                g[3] += c & 255;
                if (best == null || g[0] > best[0]) best = g;
            }
        }
        return best == null ? fallback : (best[1] / best[0]) << 16 | (best[2] / best[0]) << 8 | best[3] / best[0];
    }

    private static float covered(NativeImage img, int x, int y, int w, int h) {
        int n = 0;
        for (int i = x; i < x + w; i++)
            for (int j = y; j < y + h; j++)
                if (img.getPixel(i, j) >>> 24 >= 128) n++;
        return n / (float) (w * h);
    }

    private static float like(NativeImage img, int x, int y, int w, int h, int colour) {
        int n = 0;
        for (int i = x; i < x + w; i++) {
            for (int j = y; j < y + h; j++) {
                int c = img.getPixel(i, j);
                int d = Math.abs((c >> 16 & 255) - (colour >> 16 & 255)) + Math.abs((c >> 8 & 255) - (colour >> 8 & 255))
                        + Math.abs((c & 255) - (colour & 255));
                if (c >>> 24 >= 128 && d < 60) n++;
            }
        }
        return n / (float) (w * h);
    }

    // all sizes below are in skin pixels; the head spans x -4..4, y -8 (top) .. 0, z -4 (face) .. 4
    private static void drawHair(PoseStack.Pose at, VertexConsumer buffer, int light, Look look) {
        Random r = new Random(11);
        int hair = look.hair();
        boolean longHair = look.longHair();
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
    private static void drawHand(PoseStack.Pose at, VertexConsumer buffer, int light, boolean right, boolean slimArms, int skin) {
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
