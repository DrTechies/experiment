package drawntolife.client;

import drawntolife.DrawPayload;
import drawntolife.Drawing;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** The sketchbook page. */
public class DrawScreen extends Screen {
    private final List<Drawing.Stroke> strokes = new ArrayList<>();
    private Drawing.Stroke current;
    private int color;
    private boolean bridge;
    private int left, top, size, points;

    public DrawScreen() { super(Component.literal("Sketchbook")); }

    @Override
    protected void init() {
        size = Math.max(100, Math.min(height - 70, width - 200));
        left = (width - size) / 2;
        top = 24;
        for (int i = 0; i < Drawing.INK.length; i++) {
            final int ink = i;
            String name = Drawing.INK_NAME[i];
            addRenderableWidget(Button.builder(Component.literal(Character.toUpperCase(name.charAt(0)) + name.substring(1)), b -> color = ink)
                    .bounds(left - 74, top + i * 22, 66, 20).build());
        }
        addRenderableWidget(Button.builder(modeName(), b -> { bridge = !bridge; b.setMessage(modeName()); })
                .bounds(left + size + 8, top, 80, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Undo"), b -> undo()).bounds(left + size + 8, top + 24, 80, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Clear"), b -> { strokes.clear(); points = 0; }).bounds(left + size + 8, top + 48, 80, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Bring to life!"), b -> finish()).bounds(width / 2 - 70, top + size + 8, 140, 20).build());
    }

    private Component modeName() { return Component.literal(bridge ? "Draw: Bridge" : "Draw: Creature"); }

    private void undo() {
        if (!strokes.isEmpty()) points -= strokes.remove(strokes.size() - 1).points().size();
    }

    public void finish() {
        if (!strokes.isEmpty()) ClientPlayNetworking.send(new DrawPayload(bridge, new Drawing(strokes).encode()));
        onClose();
    }

    public void setBridge(boolean value) { bridge = value; }
    public void setColor(int value) { color = value; }

    private int[] canvas(double x, double y) {
        return new int[] {Math.clamp((int) ((x - left) * 100 / size), 0, 99), Math.clamp((int) ((y - top) * 100 / size), 0, 99)};
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.x() >= left && event.x() < left + size && event.y() >= top && event.y() < top + size && points < Drawing.MAX_POINTS) {
            current = new Drawing.Stroke(color, new ArrayList<>());
            current.points().add(canvas(event.x(), event.y()));
            strokes.add(current);
            points++;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (current == null) return super.mouseDragged(event, dx, dy);
        int[] p = canvas(event.x(), event.y()), last = current.points().get(current.points().size() - 1);
        if (Math.abs(p[0] - last[0]) + Math.abs(p[1] - last[1]) >= 3 && points < Drawing.MAX_POINTS) {
            current.points().add(p);
            points++;
        }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        current = null;
        return super.mouseReleased(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        g.fill(left - 3, top - 3, left + size + 3, top + size + 3, 0xFF6B4A2F);
        g.fill(left, top, left + size, top + size, 0xFFF6F1DF);
        for (int y = top + size / 10; y < top + size; y += size / 10) g.fill(left, y, left + size, y + 1, 0xFFD5E2F0);
        int thick = Math.max(2, size / 60);
        for (Drawing.Stroke s : strokes) {
            for (int i = 0; i < s.points().size(); i++) {
                int[] a = s.points().get(i), b = s.points().get(Math.min(i + 1, s.points().size() - 1));
                int steps = Math.max(1, Math.max(Math.abs(b[0] - a[0]), Math.abs(b[1] - a[1])) * size / 100);
                for (int k = 0; k <= steps; k++) {
                    int x = left + (int) ((a[0] + (b[0] - a[0]) * (double) k / steps) * size / 100);
                    int y = top + (int) ((a[1] + (b[1] - a[1]) * (double) k / steps) * size / 100);
                    g.fill(x - thick / 2, y - thick / 2, x + thick, y + thick, Drawing.INK[s.color()]);
                }
            }
        }
        g.centeredText(font, bridge ? "Draw a bridge from the side, left end = your feet" : "Draw a creature, feet at the bottom", width / 2, 8, 0xFFFFFFFF);
        g.fill(left - 82, top + color * 22 + 6, left - 76, top + color * 22 + 14, Drawing.INK[color]);
        super.extractRenderState(g, mouseX, mouseY, partial);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
