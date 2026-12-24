package com.ps5;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.io.IOException;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Captures all keyboard input while the television is active. */
public final class ConsoleScreen extends Screen {
    private static final Identifier PICTURE = Identifier.fromNamespaceAndPath("ps5mod", "dashboard");
    private static DynamicTexture texture;
    private static int booting = 50;

    private final Menu menu = new Menu(FabricLoader.getInstance().getGameDir().resolve("PlayStation5"));
    private GameRuntime game;
    private boolean paused;
    private boolean dirty = true;
    private int pauseRow;
    private int age;

    public ConsoleScreen() {
        super(Component.literal("PlayMe5"));
    }

    @Override
    public void tick() {
        super.tick();
        if (!PS5Client.powered) {
            booting = 50;
            game = null;
            return;
        }
        if (booting > 0) booting = menu.bootAnimation() ? booting - 1 : 0;
        age++;
        if (game == null) {
            if (age % 20 == 0) {
                menu.scan();
                dirty = true;
            }
            if (age % 3 == 0) dirty = true;
        } else if (!paused) {
            try {
                game.frame();
                if (age % 20 == 0) game.flush();
            } catch (IOException exception) {
                menu.message = exception.getMessage();
                game = null;
                dirty = true;
            }
        }
    }

    private static String keyName(int key) {
        if (key == InputConstants.KEY_UP) return "up";
        if (key == InputConstants.KEY_DOWN) return "down";
        if (key == InputConstants.KEY_LEFT) return "left";
        if (key == InputConstants.KEY_RIGHT) return "right";
        if (key == InputConstants.KEY_RETURN) return "enter";
        int[] digits = {InputConstants.KEY_0, InputConstants.KEY_1, InputConstants.KEY_2,
                InputConstants.KEY_3, InputConstants.KEY_4, InputConstants.KEY_5,
                InputConstants.KEY_6, InputConstants.KEY_7, InputConstants.KEY_8, InputConstants.KEY_9};
        for (int i = 0; i < digits.length; i++) if (key == digits[i]) return Integer.toString(i);
        return null;
    }

    private void saveGame() {
        if (game == null) return;
        try {
            game.flush();
        } catch (IOException exception) {
            menu.message = "Could not save: " + exception.getMessage();
        }
    }

    private void act(Menu.Action action) {
        switch (action.kind()) {
            case PLAY -> {
                try {
                    game = new GameRuntime(action.game());
                    paused = false;
                } catch (IOException exception) {
                    menu.message = exception.getMessage();
                }
            }
            case LEAVE -> minecraft.gui.setScreen(null);
            case POWER_OFF -> {
                PS5Client.powered = false;
                booting = 50;
                minecraft.gui.setScreen(null);
            }
            case RESTART -> {
                game = null;
                paused = false;
                booting = 50;
            }
            default -> { }
        }
        dirty = true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (event.hasControlDown() && key == InputConstants.KEY_G) {
            minecraft.gui.setScreen(null);
            return true;
        }
        if (event.hasControlDown() && key == InputConstants.KEY_E) {
            PS5Client.powered = false;
            booting = 50;
            minecraft.gui.setScreen(null);
            return true;
        }
        String name = keyName(key);
        if (name == null) {
            // The console owns input; don't let unknown keys leak into Minecraft.
            return true;
        }
        if (!PS5Client.powered || booting > 0) return true;
        if (game == null) {
            act(menu.key(name));
        } else if (!paused) {
            game.held.add(name);
        } else if (name.equals("up") || name.equals("down")) {
            pauseRow = 1 - pauseRow;
        } else if (name.equals("enter")) {
            if (pauseRow == 1) {
                saveGame();
                game = null;
                dirty = true;
            }
            paused = false;
        }
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        String name = keyName(event.key());
        if (game != null && name != null) game.held.remove(name);
        return true;
    }

    @Override
    public void onClose() {
        if (game != null) {
            paused = !paused;
            pauseRow = 0;
            game.held.clear();
        } else {
            act(menu.key("back"));
        }
    }

    @Override
    public void removed() {
        saveGame();
        if (minecraft.player != null) minecraft.player.connection.sendCommand("ps5stand");
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // The television draws its own content.
    }

    private void upload() {
        if (texture == null) {
            texture = new DynamicTexture(() -> "PlayMe5 dashboard", Menu.W, Menu.H, true);
            minecraft.getTextureManager().register(PICTURE, texture);
        }
        BufferedImage image = menu.render(age, minecraft.player == null ? "Player"
                : minecraft.player.getName().getString());
        NativeImage pixels = texture.getPixels();
        for (int y = 0; y < Menu.H; y++) {
            for (int x = 0; x < Menu.W; x++) {
                pixels.setPixel(x, y, image.getRGB(x, y));
            }
        }
        texture.upload();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int drawWidth = Math.min(width - 16, (height - 16) * 16 / 9);
        int drawHeight = drawWidth * 9 / 16;
        int x = (width - drawWidth) / 2;
        int y = (height - drawHeight) / 2;
        int middle = width / 2;

        graphics.fill(x - 5, y - 5, x + drawWidth + 5, y + drawHeight + 5, 0xFF050505);
        graphics.fill(x, y, x + drawWidth, y + drawHeight, 0xFF000000);

        if (!PS5Client.powered) {
            graphics.centeredText(font, "Press E to turn on PlayMe5", middle, height / 2, 0xFF9AA7B4);
            return;
        }
        if (booting > 0) {
            graphics.centeredText(font, "P L A Y M E 5", middle, height / 2 - 4, 0xFFFFFFFF);
            return;
        }
        if (game == null) {
            if (dirty) {
                upload();
                dirty = false;
            }
            graphics.blit(RenderPipelines.GUI_TEXTURED, PICTURE,
                    x, y, 0, 0, drawWidth, drawHeight, Menu.W, Menu.H, Menu.W, Menu.H);
            return;
        }

        float scale = drawWidth / 320.0F;
        for (GameRuntime.Draw draw : game.draws) {
            if (draw.text() != null) {
                graphics.text(font, draw.text(), x + (int) (draw.x() * scale),
                        y + (int) (draw.y() * scale), 0xFF000000 | draw.color());
            } else {
                graphics.fill(
                        x + (int) (clamp(draw.x(), 320) * scale),
                        y + (int) (clamp(draw.y(), 180) * scale),
                        x + (int) (clamp(draw.x() + draw.w(), 320) * scale),
                        y + (int) (clamp(draw.y() + draw.h(), 180) * scale),
                        0xFF000000 | draw.color());
            }
        }
        if (paused) {
            graphics.fill(middle - 70, height / 2 - 30, middle + 70, height / 2 + 30, 0xF0000000);
            graphics.centeredText(font, (pauseRow == 0 ? "> " : "") + "Resume",
                    middle, height / 2 - 14, 0xFFFFFFFF);
            graphics.centeredText(font, (pauseRow == 1 ? "> " : "") + "Quit game",
                    middle, height / 2 + 6, 0xFFFFFFFF);
        }
    }

    private static int clamp(int value, int max) {
        return Math.max(0, Math.min(max, value));
    }
}
