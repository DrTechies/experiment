package petrock.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import petrock.Loading;

/** Rocky, being silly, while the chapter gets ready. All flat shapes, so it costs almost nothing. */
public class LoadingScreen extends Screen {
    private static final Identifier ROCKY = Identifier.fromNamespaceAndPath("petrock", "textures/gui/rocky.png");
    private static final int STONE = 0xFF7D7D82, DARK = 0xFF55555C, RED = 0xFFD6303C, GOLD = 0xFFFAC832, CREAM = 0xFFF6E7C8, PINK = 0xFFE86A8A;
    private final int which;
    private int age;

    public LoadingScreen(int which) {
        super(Component.literal("Loading"));
        this.which = which;
    }

    @Override
    public void tick() {
        if (++age >= Loading.TICKS) onClose();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    private static float clamp(float v) { return Math.max(0, Math.min(1, v)); }

    private static void box(GuiGraphicsExtractor g, float x, float y, float w, float h, int color) {
        g.fill(Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h), color);
    }

    /** a stone limb from (x, y), hanging at the given angle (0 = straight down) */
    private static void limb(GuiGraphicsExtractor g, float x, float y, float angle, float length, float foot) {
        if (length < 1) return;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().rotate((float) Math.toRadians(angle));
        box(g, -4, 0, 8, length, DARK);
        box(g, -3, 0, 5, length - 1, STONE);
        box(g, foot < 0 ? -4 + foot : -4, length - 3, 8 + Math.abs(foot), 7, DARK);
        g.pose().popMatrix();
    }

    /** Rocky centred on (x, y), 64 by 48, with pupils that never quite sit still */
    private void rocky(GuiGraphicsExtractor g, float x, float y, float tilt, float time) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().rotate((float) Math.toRadians(tilt));
        g.blit(RenderPipelines.GUI_TEXTURED, ROCKY, -32, -24, 0, 0, 64, 48, 64, 48);
        for (int eye = -1; eye <= 1; eye += 2) {
            float px = eye * 12 + (float) Math.sin(time * 0.31 + eye) * 3, py = -2 + (float) Math.cos(time * 0.47 + eye * 2) * 3;
            box(g, px - 3, py - 3, 7, 7, 0xFF101012);
        }
        g.pose().popMatrix();
    }

    private static void hat(GuiGraphicsExtractor g, float x, float y) {
        for (int i = 0; i < 6; i++) box(g, x - 15 + i * 2.5f, y - i * 6, 30 - i * 5, 6, i % 2 == 0 ? RED : GOLD);
        box(g, x - 3, y - 39, 6, 6, 0xFFFFFFFF);
    }

    private static void cake(GuiGraphicsExtractor g, float x, float floor, float squash) {
        float h = 30 * (1 - 0.75f * squash), w = 46 * (1 + 0.6f * squash);
        box(g, x - w / 2, floor - h, w, h, CREAM);
        box(g, x - w / 2, floor - h, w, Math.max(3, h * 0.25f), PINK);
        box(g, x - w / 2, floor - h * 0.4f, w, Math.max(2, h * 0.15f), RED);
        if (squash == 0) {
            box(g, x - 2, floor - h - 12, 4, 12, 0xFF6AA8FF);
            box(g, x - 2, floor - h - 18, 4, 6, GOLD);
        } else {
            for (int i = 0; i < 9; i++) box(g, x + (i - 4) * 14 * squash + (i % 3) * 3, floor - 4 - (i * 7 % 5) * 5 * (1 - squash), 5, 5, i % 2 == 0 ? CREAM : PINK);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        float t = age + partial;
        int black = (int) (255 * clamp(t / 20));
        g.fill(0, 0, width, height, black << 24);
        if (t < 20) return;
        float s = t - 20, mid = width / 2f, floor = height * 0.68f;
        box(g, 0, floor, width, 1, 0xFF333338);
        switch (which) {
            case 2 -> cakeShow(g, s, mid, floor);
            case 3 -> bossShow(g, s, mid, floor);
            case 4 -> throwShow(g, s, mid, floor);
            default -> danceShow(g, s, mid, floor);
        }
        g.centeredText(font, "Loading" + ".".repeat(1 + age / 8 % 3), width / 2, (int) floor + 22, 0xFFFFFFFF);
    }

    private void danceShow(GuiGraphicsExtractor g, float s, float mid, float floor) {
        if (s < 80) { // the cartoon walk: 40 degrees one way, 40 the other
            float x = -40 + (mid + 40) * clamp(s / 80);
            int phase = (int) (s / 7) % 2;
            rocky(g, x, floor - 24 - (float) Math.abs(Math.sin(s / 7 * Math.PI)) * 9, phase == 0 ? -40 : 40, s);
            return;
        }
        float d = s - 80, legs = 30 * clamp(d / 20), arms = 28 * clamp((d - 30) / 20);
        float beat = d / 6, hop = d > 55 ? (float) Math.abs(Math.sin(beat)) * 12 : 0, sway = d > 55 ? (float) Math.sin(beat / 2) * 18 : 0;
        float x = mid + sway, y = floor - 24 - legs - hop;
        limb(g, x - 14, y + 20, d > 55 ? (float) Math.sin(beat) * 35 : 0, legs, -5);
        limb(g, x + 14, y + 20, d > 55 ? (float) -Math.sin(beat) * 35 : 0, legs, 5);
        // Rocky's own dance: one arm stirs the soup, the other waves at nobody
        limb(g, x - 28, y + 4, 60 + (float) Math.sin(beat * 2) * 50, arms, 0);
        limb(g, x + 28, y + 4, -140 + (float) Math.sin(beat) * 35, arms, 0);
        float spin = d > 120 && d % 80 < 18 ? (d % 80) / 18 * 360 : (float) Math.sin(beat) * 10;
        rocky(g, x, y, spin, s);
    }

    private void cakeShow(GuiGraphicsExtractor g, float s, float mid, float floor) {
        float cakeY = Math.min(floor, -20 + s * s * 0.25f), squash = clamp((s - 75) / 5);
        float x = mid - 80, y = floor - 24, tilt = 0;
        if (s >= 55 && s < 80) { float k = (s - 55) / 25; x = mid - 80 + 80 * k; y = floor - 24 - (float) Math.sin(k * Math.PI) * 80 - k * 6; tilt = k * 20; }
        else if (s >= 80 && s < 110) { x = mid; y = floor - 30 - (float) Math.abs(Math.sin((s - 80) / 5)) * 14; }
        else if (s >= 110) { x = mid - 46; float chomp = (float) Math.abs(Math.sin((s - 110) / 7)); tilt = chomp * 80; x += chomp * 16; y += chomp * 8; }
        if (s > 40) cake(g, mid, cakeY < floor && s < 60 ? cakeY : floor, squash);
        else cake(g, mid, cakeY, 0);
        rocky(g, x, y, tilt, s);
        hat(g, x + (float) Math.sin(Math.toRadians(tilt)) * 24, y - (float) Math.cos(Math.toRadians(tilt)) * 22);
        if (s > 125) g.centeredText(font, s % 60 < 30 ? "nom?" : "...nom??", (int) mid - 40, (int) floor - 90, 0xFFFFFF55);
    }

    private void bossShow(GuiGraphicsExtractor g, float s, float mid, float floor) {
        float y = floor - 56, stamp = (float) Math.abs(Math.sin(s / 9));
        box(g, mid - 34, y + 14, 68, 42, 0xFF15151B); // suit
        box(g, mid - 12, y + 16, 24, 20, 0xFFF4F4F4);
        rocky(g, mid, y - 6, (float) Math.sin(s / 25) * 4, s);
        box(g, mid - 4, y + 17, 8, 6, RED);
        g.pose().pushMatrix();
        g.pose().translate(mid, y + 22);
        g.pose().rotate((float) Math.sin(s / 6) * 0.25f);
        box(g, -4, 0, 8, 24, RED);
        g.pose().popMatrix();
        box(g, mid - 80, floor - 20, 160, 8, 0xFF7A5230);
        box(g, mid - 72, floor - 12, 8, 12, 0xFF5A3A20);
        box(g, mid + 64, floor - 12, 8, 12, 0xFF5A3A20);
        box(g, mid + 30, floor - 23, 34, 3, 0xFFFFFFFF);
        box(g, mid + 38, floor - 56 + stamp * 28, 18, 8, DARK);
        box(g, mid + 43, floor - 66 + stamp * 28, 8, 12, DARK);
        g.centeredText(font, "Mr. Rocky will see you shortly.", (int) mid, (int) floor - 130, 0xFFFFFF55);
    }

    private void throwShow(GuiGraphicsExtractor g, float s, float mid, float floor) {
        float x = mid - 90, y = floor - 24, tilt = 0, arms = 28 * clamp(s / 20);
        if (s >= 40 && s < 90) { tilt = (float) Math.sin((s - 40) / 3) * 15; g.centeredText(font, "Rocky throws himself.", (int) mid, (int) floor - 110, 0xFFFFFF55); }
        else if (s >= 90 && s < 120) { float k = (s - 90) / 30; x = mid - 90 + (width - 30 - (mid - 90)) * k; y = floor - 24 - k * 70; tilt = k * 720; arms = 0; }
        else if (s >= 120) { float k = clamp((s - 140) / 80); x = width - 30; y = floor - 94 + k * k * 70; tilt = 90; arms = 0;
            if (s < 150) g.centeredText(font, "BONK", width - 60, (int) floor - 130, 0xFFFF5555); }
        limb(g, x - 28, y + 4, 40 + (float) Math.sin(s / 4) * 20, arms, 0);
        limb(g, x + 28, y + 4, -40 - (float) Math.sin(s / 4) * 20, arms, 0);
        rocky(g, x, y, tilt, s);
    }
}
