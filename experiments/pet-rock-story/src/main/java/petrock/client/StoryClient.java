package petrock.client;

import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import petrock.Hud;
import petrock.Loading;

final class StoryClient {
    private static Hud hud = new Hud("", "", false, 0);
    private static float bars;

    static int look() { return hud.look(); }

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(Hud.TYPE, (payload, context) -> hud = payload);
        ClientPlayNetworking.registerGlobalReceiver(Loading.TYPE, (payload, context) ->
                context.client().gui.setScreen(new LoadingScreen(payload.which())));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("petrock", "story"), (g, delta) -> draw(g));
    }

    private static void draw(GuiGraphicsExtractor g) {
        var font = Minecraft.getInstance().font;
        int w = g.guiWidth(), h = g.guiHeight();
        bars += ((hud.cinema() ? 1 : 0) - bars) * 0.08f;
        int bar = (int) (bars * h * 0.12f);
        if (bar > 0) {
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
        }
        if (!hud.mission().isEmpty()) {
            List<FormattedCharSequence> rows = font.split(Component.literal(hud.mission()), Math.min(190, w / 2));
            g.fill(4, 4, 14 + Math.min(190, w / 2), 22 + rows.size() * 10, 0x70000000);
            g.text(font, "MISSION", 9, 8, 0xFFFFAA00);
            for (int i = 0; i < rows.size(); i++) g.text(font, rows.get(i), 9, 19 + i * 10, 0xFFFFFF55);
        }
        if (!hud.line().isEmpty()) {
            List<FormattedCharSequence> rows = font.split(Component.literal(hud.line()), Math.min(300, w - 40));
            int y = h - (bar > 0 ? bar - 6 : 72) - rows.size() * 10;
            g.fill(w / 2 - 156, y - 4, w / 2 + 156, y + rows.size() * 10 + 2, 0xA0000000);
            for (int i = 0; i < rows.size(); i++) g.centeredText(font, rows.get(i), w / 2, y + i * 10, 0xFFFFFFFF);
        }
    }
}
