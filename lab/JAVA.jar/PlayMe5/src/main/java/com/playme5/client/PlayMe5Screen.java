package com.playme5.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class PlayMe5Screen extends Screen {
    private final boolean seatedMode;
    private final List<String> games;
    private int selected;
    private String status = "Use UP / DOWN to browse. ENTER selects. ESC goes back.";

    public PlayMe5Screen(boolean seatedMode) {
        super(Component.literal("PlayMe5"));
        this.seatedMode = seatedMode;
        this.games = GameLibrary.scan();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.hasControlDown()
                && (event.key() == InputConstants.KEY_G || event.key() == InputConstants.KEY_E)) {
            this.minecraft.setScreenAndShow(null);
            return true;
        }

        if (event.isEscape()) {
            this.minecraft.setScreenAndShow(null);
            return true;
        }
        if (event.isUp()) {
            selected = Math.max(0, selected - 1);
            return true;
        }
        if (event.isDown()) {
            selected = Math.min(Math.max(0, games.size() - 1), selected + 1);
            return true;
        }
        if (event.isConfirmation()) {
            if (games.isEmpty()) {
                status = "No .psp games found. Add a package to the Games folder and reopen the TV.";
            } else {
                status = "Package selected: " + games.get(selected)
                        + ". The .psp archive is recognised; a game-execution format is not defined yet.";
            }
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, this.width, this.height, 0xEE03060D);
        int left = this.width / 2 - 230;
        int right = this.width / 2 + 230;
        graphics.fill(left, 28, right, this.height - 28, 0xFF101A2A);
        graphics.fill(left + 12, 40, right - 12, 84, 0xFF07101C);
        graphics.centeredText(this.font, Component.literal("PLAYME5"), this.width / 2, 50, 0xFFFFFFFF);
        graphics.centeredText(this.font,
                Component.literal(seatedMode ? "SOFA MODE  •  TV INPUT" : "POWERED ON  •  HOME"),
                this.width / 2, 68, 0xFF8FC9FF);

        graphics.text(this.font, Component.literal("GAMES"), left + 24, 102, 0xFFFFFFFF);
        if (games.isEmpty()) {
            graphics.text(this.font, Component.literal("No games installed."), left + 24, 126, 0xFFB8C7D9);
        } else {
            int row = 0;
            for (int i = 0; i < games.size() && i < 12; i++) {
                int y = 126 + row * 18;
                int color = i == selected ? 0xFF8FC9FF : 0xFFE3EAF4;
                String marker = i == selected ? "> " : "  ";
                graphics.text(this.font, Component.literal(marker + games.get(i)), left + 24, y, color);
                row++;
            }
        }

        graphics.fill(left + 18, this.height - 112, right - 18, this.height - 70, 0xFF08111D);
        graphics.text(this.font, Component.literal(status), left + 26, this.height - 98, 0xFFD3DCE8);
        graphics.centeredText(this.font,
                Component.literal("ARROWS  SELECT   •   ENTER  OPEN   •   ESC  BACK   •   CTRL+G / CTRL+E  EXIT"),
                this.width / 2, this.height - 48, 0xFF8FC9FF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
