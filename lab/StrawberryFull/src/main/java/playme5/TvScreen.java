package playme5;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** While this screen is open, every key goes to the TV instead of Minecraft. */
public class TvScreen extends Screen {
    private static boolean power;
    private List<Games.Game> games = List.of();
    private Psl2 game;
    private boolean paused;
    private int choice, ticks;
    private String error = "";
    private boolean left, right, up, down, action;

    public TvScreen(boolean turnOn) {
        super(Component.literal("PlayMe5"));
        if (turnOn) power = true;
        scan();
    }

    private void scan() {
        games = Games.scan(FabricLoader.getInstance().getGameDir().resolve("PlayStation5/Games"));
        choice = Math.max(0, Math.min(choice, games.size() - 1));
    }

    @Override
    public void tick() {
        ticks++;
        if (game == null && ticks % 20 == 0) scan(); // live check for new games
        if (game != null && !paused && power) {
            game.input("left", left ? 1 : 0); game.input("right", right ? 1 : 0);
            game.input("up", up ? 1 : 0); game.input("down", down ? 1 : 0);
            game.input("action", action ? 1 : 0); game.input("t", ticks);
            game.update();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        int px = Math.max(1, Math.min((width - 40) / Psl2.W, (height - 60) / Psl2.H));
        int w = Psl2.W * px, h = Psl2.H * px, x0 = (width - w) / 2, y0 = (height - h) / 2;
        g.fill(0, 0, width, height, 0xE0101010);
        g.fill(x0 - 6, y0 - 6, x0 + w + 6, y0 + h + 6, 0xFF000000);
        if (!power) {
            g.text(font, "Press E to turn on", x0 + 10, y0 + h / 2, 0xFF888888);
        } else if (game != null) {
            for (int y = 0; y < Psl2.H; y++)
                for (int x = 0; x < Psl2.W; x++)
                    g.fill(x0 + x * px, y0 + y * px, x0 + (x + 1) * px, y0 + (y + 1) * px, game.color(x, y));
            g.text(font, "Score " + (int) game.var("score"), x0 + 4, y0 + 4, 0xFFFFFFFF);
            if (paused) {
                g.fill(x0, y0 + h / 2 - 20, x0 + w, y0 + h / 2 + 20, 0xD0000000);
                g.text(font, "Paused - Enter: resume   Esc: quit game", x0 + 8, y0 + h / 2 - 4, 0xFFFFFFFF);
            }
        } else {
            g.fill(x0, y0, x0 + w, y0 + h, 0xFF0B1E4A);
            g.text(font, "PlayMe5 - Games", x0 + 8, y0 + 8, 0xFFFFFFFF);
            if (games.isEmpty()) g.text(font, "Games: none", x0 + 8, y0 + 26, 0xFFAAAAAA);
            for (int i = 0; i < games.size(); i++) {
                int row = i - Math.max(0, choice - 5);
                if (row >= 0 && row < 7)
                    g.text(font, (i == choice ? "> " : "  ") + games.get(i).title(), x0 + 8, y0 + 26 + row * 11,
                            i == choice ? 0xFFFFE066 : 0xFFCCCCCC);
            }
            g.text(font, error, x0 + 8, y0 + h - 14, 0xFFFF6666);
        }
        g.text(font, "Ctrl+G: leave sofa   Ctrl+E: power off", x0, y0 + h + 12, 0xFFBBBBBB);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (event.hasControlDown() && key == InputConstants.KEY_G) { onClose(); return true; }
        if (event.hasControlDown() && key == InputConstants.KEY_E) { power = false; game = null; return true; }
        if (!power) {
            if (key == InputConstants.KEY_E) power = true;
            return true;
        }
        hold(key, true);
        if (game != null) {
            if (key == InputConstants.KEY_ESCAPE) { if (paused) game = null; else paused = true; }
            else if (key == InputConstants.KEY_RETURN && paused) paused = false;
        } else if (key == InputConstants.KEY_UP) choice = Math.max(0, choice - 1);
        else if (key == InputConstants.KEY_DOWN) choice = Math.max(0, Math.min(games.size() - 1, choice + 1));
        else if (key == InputConstants.KEY_RETURN && !games.isEmpty()) {
            try {
                game = new Psl2(games.get(choice).code());
                paused = false;
                error = "";
            } catch (RuntimeException e) {
                error = e.getMessage();
            }
        }
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        hold(event.key(), false);
        return true;
    }

    private void hold(int key, boolean on) {
        if (key == InputConstants.KEY_LEFT) left = on;
        if (key == InputConstants.KEY_RIGHT) right = on;
        if (key == InputConstants.KEY_UP) up = on;
        if (key == InputConstants.KEY_DOWN) down = on;
        if (key == InputConstants.KEY_RETURN) action = on;
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) client.player.connection.sendCommand("playme5 stand");
        client.gui.setScreen(null);
    }
}
